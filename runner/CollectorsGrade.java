import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

public final class CollectorsGrade {
    private static final int FAILED = 22;

    public static void main(String[] args) {
        PrintStream originalOut = System.out;
        PrintStream quiet = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(quiet);
        System.setErr(quiet);

        var request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selectClass(Counts.class))
                .enableImplicitConfigurationParameters(false);
        if ("CURVEBALL".equals(args[0])) {
            request.selectors(selectClass(FirstSeenOrder.class));
        }

        var listener = new SummaryGeneratingListener();
        LauncherFactory.create().execute(request.build(), listener);
        var summary = listener.getSummary();

        if (summary.getTestsFoundCount() == 0 || summary.getTotalFailureCount() != 0
                || summary.getTestsSucceededCount() != summary.getTestsFoundCount()) {
            var report = new PrintWriter(originalOut, true);
            report.println("Check the requirements for these cases:");
            for (var failure : summary.getFailures()) {
                report.println("• " + failure.getTestIdentifier().getDisplayName());
            }
            System.exit(FAILED);
        }

        originalOut.printf("Passed %d checks.%n", summary.getTestsSucceededCount());
    }

    private static Map<?, ?> combine(List<String> names) throws ReflectiveOperationException {
        Method method = Class.forName("Solution").getMethod("combine", List.class);
        if (!Modifier.isStatic(method.getModifiers()) || !Map.class.isAssignableFrom(method.getReturnType())) {
            throw new AssertionError("Expected public static Map<String, Integer> combine(List<String> names)");
        }
        Map<?, ?> result = (Map<?, ?>) method.invoke(null, names);
        assertNotNull(result);
        return result;
    }

    static class Counts {
        @Test
        @DisplayName("Count all occurrences when names repeat")
        void repeatedNames() throws ReflectiveOperationException {
            assertEquals(Map.of("Ada", 3, "Lin", 2, "Grace", 1),
                    combine(List.of("Ada", "Lin", "Ada", "Grace", "Lin", "Ada")));
        }

        @Test
        @DisplayName("Return an empty map for an empty input")
        void emptyInput() throws ReflectiveOperationException {
            assertEquals(Map.of(), combine(List.of()));
        }

        @Test
        @DisplayName("Keep differently cased names separate")
        void caseSensitivity() throws ReflectiveOperationException {
            assertEquals(Map.of("Sam", 2, "sam", 1), combine(List.of("Sam", "sam", "Sam")));
        }
    }

    static class FirstSeenOrder {
        @Test
        @DisplayName("Iterate keys in the order they first appeared")
        void preservesOrder() throws ReflectiveOperationException {
            Map<?, ?> result = combine(List.of("Zoe", "Ada", "Quinn", "Ada"));
            assertEquals(Map.of("Zoe", 1, "Ada", 2, "Quinn", 1), result);
            assertEquals(List.of("Zoe", "Ada", "Quinn"), new ArrayList<>(result.keySet()));
        }
    }
}
