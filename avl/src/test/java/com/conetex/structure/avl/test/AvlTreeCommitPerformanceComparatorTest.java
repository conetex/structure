package com.conetex.structure.avl.test;

import com.conetex.structure.avl.benchmark.AvlTreeCommitsPerformanceComparatorTest;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class AvlTreeCommitPerformanceComparatorTest {
    private static final String PROFILE =
            """
                    operation=insert-or-update
                    threads=3
                            keyRange=4000
                            prefilled=true
                            operations=40000
                            baseSeed=12345
                            operationsPerJvmWarmupIteration=10000
                            jvmWarmupIterations=2
                            rounds=8
                            preconditioningRuns=1
                            minimumRelevantEffectPercent=5
                    """;

    @Test
    void validatesCompleteBenchmarkProfile() throws Exception {
        Path dir = Files.createTempDirectory("benchmark-profile-test-");
        try {
            Path good = write(dir, "custom", PROFILE);
            var scenario = AvlTreeCommitsPerformanceComparatorTest.Scenario.load(good.toString());
            check(scenario.id.equals("custom"), "name");
            check(scenario.operation == AvlTreeCommitsPerformanceComparatorTest.Operation.INSERT_OR_UPDATE, "operation");
            check(scenario.threads == 3 && scenario.keyRange == 4000 && scenario.prefilled, "workload");
            check(scenario.operations == 40000 && scenario.baseSeed == 12345, "operations and seed");
            check(scenario.operationsPerJvmWarmupIteration == 10000 && scenario.jvmWarmupIterations == 2, "JVM warmup");
            check(scenario.rounds == 8 && scenario.preconditioningRuns == 1, "sampling and preconditioning");
            check(
                    scenario.minimumRelevantEffectPercent == 5.0d,
                    "minimum relevant effect"
            );

            Path bom = write(dir, "bom", "\uFEFF" + PROFILE);
            check(AvlTreeCommitsPerformanceComparatorTest.Scenario.load(bom.toString()).rounds == 8, "UTF-8 BOM");

            rejects(write(dir, "missing-operation", PROFILE.replace("operation=insert-or-update\n", "")));
            rejects(write(dir, "invalid-operation", PROFILE.replace("insert-or-update", "update")));
            check(AvlTreeCommitsPerformanceComparatorTest.Scenario.load(write(dir, "find",
                    PROFILE.replace("insert-or-update", "find")).toString()).operation
                    == AvlTreeCommitsPerformanceComparatorTest.Operation.FIND, "find operation");
            check(AvlTreeCommitsPerformanceComparatorTest.Scenario.load(write(dir, "mix",
                    PROFILE.replace("insert-or-update", "read-insert").replace("prefilled=true", "prefilled=false")).toString()).operation
                    == AvlTreeCommitsPerformanceComparatorTest.Operation.READ_INSERT, "read-insert operation");
            rejects(write(dir, "find-not-prefilled",
                    PROFILE.replace("insert-or-update", "find").replace("prefilled=true", "prefilled=false")));
            rejects(write(dir, "missing-rounds", PROFILE.replace("rounds=8\n", "")));
            rejects(write(dir, "unknown", PROFILE + "extra=1\n"));
            rejects(write(dir, "duplicate", PROFILE + "rounds=9\n"));
            rejects(write(dir, "rounds-one", PROFILE.replace("rounds=8", "rounds=1")));
            rejects(write(dir, "rounds-high", PROFILE.replace("rounds=8", "rounds=101")));
            rejects(write(dir, "preconditioning-negative", PROFILE.replace("preconditioningRuns=1", "preconditioningRuns=-1")));
            rejects(write(dir, "preconditioning-high", PROFILE.replace("preconditioningRuns=1", "preconditioningRuns=11")));
            rejects(write(dir, "warmup-zero", PROFILE.replace("jvmWarmupIterations=2", "jvmWarmupIterations=0")));
            rejects(write(dir, "warmup-ops-zero", PROFILE.replace("operationsPerJvmWarmupIteration=10000", "operationsPerJvmWarmupIteration=0")));
            rejects(write(dir, "seed-zero", PROFILE.replace("baseSeed=12345", "baseSeed=0")));
            rejects(write(
                    dir,
                    "mre-missing",
                    PROFILE.replace("minimumRelevantEffectPercent=5\n", "")
            ));

            rejects(write(
                    dir,
                    "mre-zero",
                    PROFILE.replace(
                            "minimumRelevantEffectPercent=5",
                            "minimumRelevantEffectPercent=0"
                    )
            ));

            rejects(write(
                    dir,
                    "mre-negative",
                    PROFILE.replace(
                            "minimumRelevantEffectPercent=5",
                            "minimumRelevantEffectPercent=-1"
                    )
            ));

            rejects(write(
                    dir,
                    "mre-nan",
                    PROFILE.replace(
                            "minimumRelevantEffectPercent=5",
                            "minimumRelevantEffectPercent=NaN"
                    )
            ));

            rejects(write(
                    dir,
                    "mre-too-high",
                    PROFILE.replace(
                            "minimumRelevantEffectPercent=5",
                            "minimumRelevantEffectPercent=101"
                    )
            ));
            rejects(dir.resolve("missing.properties"));
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static Path write(Path dir, String name, String text) throws Exception {
        Path file = dir.resolve(name + ".properties");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    private static void rejects(Path file) {
        try {
            AvlTreeCommitsPerformanceComparatorTest.Scenario.load(file.toString());
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid profile to be rejected: " + file);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
