# Java exercise runner

Build the trusted JDK/JUnit image once with Docker.

```sh
docker build -t learnjava-runner:local runner
```

Start Spring Boot with `APP_RUNNER_ENABLED=true` as an account that can run the Docker CLI. The image and limit default to `APP_RUNNER_IMAGE=learnjava-runner:local` and `APP_RUNNER_CONCURRENCY=2`. The image is built and fetched separately from requests. No submission triggers a pull or a dependency download.

Each run uses a disposable non-root Linux container with no network or host mounts. Its writable filesystem is a small temporary filesystem, and limits apply to CPU, memory, processes, source size, output, and duration. The service also force-removes the named container on error or interruption. The container's own deadline and automatic removal cover interruption of the host client. The backend never compiles or executes a learner submission directly on the host.

A host running this adapter needs access to the Docker daemon. Use a dedicated runner host or equivalent security boundary before accepting submissions from untrusted public users.

The `collectors-to-map` exercise expects a single `Solution.java` with a public `Solution` class and a public static `Map<String, Integer> combine(List<String> names)` method. The curveball additionally checks iteration order.
