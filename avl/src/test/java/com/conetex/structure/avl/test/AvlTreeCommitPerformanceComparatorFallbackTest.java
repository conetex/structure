package com.conetex.structure.avl.test;

import com.conetex.structure.avl.benchmark.AvlTreeCommitsPerformanceComparatorTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class AvlTreeCommitPerformanceComparatorFallbackTest {

    @Test
    void directInvocationUsesFallbackOnlyForMissingOrBlankProfile(@TempDir Path tempDir) throws Exception {
        String oldScenarios = System.getProperty("benchmark.scenarios");
        String oldIterations = System.getProperty("benchmark.measurementIterations");
        try {
            System.setProperty("benchmark.measurementIterations", "1");
            System.clearProperty("benchmark.scenarios");
            AvlTreeCommitsPerformanceComparatorTest benchmark = new AvlTreeCommitsPerformanceComparatorTest();
            benchmark.runTraversalStateBenchmark();

            System.setProperty("benchmark.scenarios", "  ");
            benchmark.runTraversalStateBenchmark();

            System.setProperty("benchmark.scenarios", tempDir.resolve("missing.properties").toString());
            assertThrows(IllegalArgumentException.class, benchmark::runTraversalStateBenchmark);

            System.clearProperty("benchmark.scenarios");
            assertThrows(IllegalArgumentException.class, () -> AvlTreeCommitsPerformanceComparatorTest.main(new String[0]));
        } finally {
            restoreProperty("benchmark.scenarios", oldScenarios);
            restoreProperty("benchmark.measurementIterations", oldIterations);
        }
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }
}
