package com.miophas.atlas;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import java.io.PrintWriter;
import java.nio.file.*;
import java.util.Arrays;
import org.junit.platform.launcher.core.*;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

/** Runs the tests without Gradle (lab/quick.sh test). Gradle does not see it as a test. */
public final class QuickTests {
    public static void main(String[] names) throws Exception {
        var root = Path.of("src/test/java"); long from = System.nanoTime();
        try (var files = Files.walk(root)) {
            var all = files.map(f -> root.relativize(f).toString()).filter(f -> f.endsWith("Test.java")).map(f -> f.substring(0, f.length() - 5).replace('/', '.'))
                .filter(c -> names.length == 0 || Arrays.stream(names).anyMatch(c::endsWith)).map(c -> selectClass(c)).toList();
            var sum = new SummaryGeneratingListener();
            LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(all).configurationParameter("junit.jupiter.execution.parallel.enabled", "true").configurationParameter("junit.jupiter.execution.parallel.mode.default", "concurrent").build(), sum);
            var s = sum.getSummary(); s.printFailuresTo(new PrintWriter(System.out), 6);
            System.out.printf("%d tests, %d failed, %.1f s%n", s.getTestsFoundCount(), s.getTestsFailedCount(), (System.nanoTime() - from) / 1e9);
            System.exit(s.getTestsFailedCount() > 0 || s.getTestsFoundCount() == 0 ? 1 : 0);
        }
    }
}
