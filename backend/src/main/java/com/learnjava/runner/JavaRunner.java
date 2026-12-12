package com.learnjava.runner;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class JavaRunner {
    private static final Logger LOG = LoggerFactory.getLogger(JavaRunner.class);
    private static final Set<String> VARIANTS = Set.of("GUIDED", "BLANK", "CURVEBALL");
    private static final int MAX_SOURCE_BYTES = 24 * 1024;
    private static final int MAX_OUTPUT_BYTES = 8 * 1024;
    private static final byte[] EMPTY = new byte[0];

    private final boolean enabled;
    private final String image;
    private final Semaphore slots;

    public JavaRunner(
            @Value("${app.runner.enabled:false}") boolean enabled,
            @Value("${app.runner.image:learnjava-runner:local}") String image,
            @Value("${app.runner.concurrency:2}") int concurrency) {
        if (image.isBlank() || image.startsWith("-") || concurrency < 1) {
            throw new IllegalArgumentException("Runner requires an image and at least one execution slot");
        }
        this.enabled = enabled;
        this.image = image;
        this.slots = new Semaphore(concurrency);
    }

    public Result run(String topicId, String variant, String source) {
        if (!"collectors-to-map".equals(topicId) || variant == null || !VARIANTS.contains(variant)) {
            return new Result("UNAVAILABLE", "This exercise has no Java runner.");
        }
        if (source == null || source.isBlank()) {
            return new Result("COMPILE_ERROR", "Enter a Java solution before running it.");
        }
        byte[] code = source.getBytes(StandardCharsets.UTF_8);
        if (code.length > MAX_SOURCE_BYTES) {
            return new Result("COMPILE_ERROR", "The source must be 24 KiB or smaller.");
        }
        if (!enabled) {
            return new Result("UNAVAILABLE", "Java execution is disabled on this server.");
        }
        if (!slots.tryAcquire()) {
            return new Result("BUSY", "The Java runner is busy. Try again in a moment.");
        }

        String container = "learnjava-run-" + UUID.randomUUID();
        try {
            CommandResult create = command(List.of("docker", "create", "--rm", "--interactive",
                    "--name", container, "--label", "com.learnjava.runner=true", "--pull=never", "--init",
                    "--network=none", "--read-only", "--cap-drop=ALL", "--security-opt=no-new-privileges",
                    "--memory=256m", "--memory-swap=256m", "--cpus=0.5", "--pids-limit=64",
                    "--log-driver=none", "--user=65532:65532",
                    "--tmpfs", "/work:rw,noexec,nosuid,nodev,size=16m,mode=1777", image, variant), EMPTY, 5);
            if (create.exitCode() != 0) {
                LOG.warn("Could not create Java runner container (exit {})", create.exitCode());
                return unavailable();
            }
            CommandResult run = command(List.of("docker", "start", "--attach", "--interactive", container), code, 9);
            return grade(run, "CURVEBALL".equals(variant) ? 4 : 3);
        } catch (IOException error) {
            LOG.warn("Could not communicate with the Java runner", error);
            return unavailable();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return new Result("UNAVAILABLE", "The Java run was interrupted.");
        } finally {
            try {
                remove(container);
            } finally {
                slots.release();
            }
        }
    }

    private Result grade(CommandResult result, int expectedChecks) {
        if (result.timedOut() || result.exitCode() == 124 || result.exitCode() == 137) {
            return new Result("TIMEOUT", "The run exceeded its time or memory limit.");
        }
        if (result.truncated()) {
            return new Result("FAIL", "The run exceeded the 8 KiB output limit.");
        }

        String output = result.output().strip();
        return switch (result.exitCode()) {
            case 0 -> output.equals("Passed " + expectedChecks + " checks.")
                    ? new Result("PASS", output)
                    : new Result("FAIL", "The solution exited before JUnit finished.");
            case 21 -> new Result("COMPILE_ERROR", output.isEmpty() ? "Compilation failed." : output);
            case 22 -> new Result("FAIL", output.isEmpty() ? "JUnit checks failed." : output);
            case 1, 125, 126, 127 -> unavailable();
            default -> new Result("FAIL", "The solution stopped before JUnit finished.");
        };
    }

    private Result unavailable() {
        return new Result("UNAVAILABLE", "The isolated Java runner is unavailable. Try again later.");
    }

    private void remove(String container) {
        // Cleanup should run even when an interrupted HTTP request triggered it.
        boolean interrupted = Thread.interrupted();
        try {
            CommandResult result = command(List.of("docker", "rm", "--force", container), EMPTY, 3);
            if (result.exitCode() != 0 && !result.output().contains("No such container")) {
                LOG.warn("Could not confirm removal of Java runner container {}", container);
            }
        } catch (IOException error) {
            LOG.warn("Could not remove Java runner container {}", container, error);
        } catch (InterruptedException error) {
            interrupted = true;
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private CommandResult command(List<String> arguments, byte[] input, int timeoutSeconds)
            throws IOException, InterruptedException {
        Process process = new ProcessBuilder(arguments).redirectErrorStream(true).start();
        AtomicReference<byte[]> captured = new AtomicReference<>(EMPTY);
        Thread reader = Thread.startVirtualThread(() -> readOutput(process, captured));
        Thread writer = Thread.startVirtualThread(() -> sendInput(process, input));
        try {
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                return new CommandResult(-1, "", true, false);
            }
            reader.join(1000);
            byte[] output = captured.get();
            return new CommandResult(process.exitValue(),
                    new String(output, 0, Math.min(output.length, MAX_OUTPUT_BYTES), StandardCharsets.UTF_8),
                    false, output.length > MAX_OUTPUT_BYTES);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
            reader.interrupt();
            writer.interrupt();
        }
    }

    private void readOutput(Process process, AtomicReference<byte[]> captured) {
        try (InputStream stream = process.getInputStream()) {
            byte[] output = stream.readNBytes(MAX_OUTPUT_BYTES + 1);
            captured.set(output);
            if (output.length > MAX_OUTPUT_BYTES) {
                process.destroyForcibly();
            }
        } catch (IOException ignored) {
            // The process may have been killed by its deadline.
        }
    }

    private void sendInput(Process process, byte[] input) {
        try (OutputStream stream = process.getOutputStream()) {
            stream.write(input);
        } catch (IOException ignored) {
            // The process may exit before consuming stdin. Its exit status is handled above.
        }
    }

    public record Result(String status, String output) {}

    private record CommandResult(int exitCode, String output, boolean timedOut, boolean truncated) {}
}
