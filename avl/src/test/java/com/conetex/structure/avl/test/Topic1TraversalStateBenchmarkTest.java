package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Temporary Topic-1 A/B harness for AvlTree comparison.
 * This is not a general-purpose microbenchmark.
 * Runs must compare identical source and JVM parameters.
 * JMH would be required for stronger statistical claims.
 */
public class Topic1TraversalStateBenchmarkTest {

    private static final String PROP_OPERATIONS = "topic1.operations";
    private static final String PROP_WARMUP_OPERATIONS = "topic1.warmupOperations";
    private static final String PROP_WARMUP_ITERATIONS = "topic1.warmupIterations";
    private static final String PROP_MEASUREMENT_ITERATIONS = "topic1.measurementIterations";
    private static final String PROP_BASE_SEED = "topic1.baseSeed";
    private static final String PROP_SCENARIOS = "topic1.scenarios";

    private static final long DEFAULT_OPERATIONS = 8_000_000L;
    private static final long DEFAULT_WARMUP_OPERATIONS = 2_000_000L;
    private static final int DEFAULT_WARMUP_ITERATIONS = 2;
    private static final int DEFAULT_MEASUREMENT_ITERATIONS = 5;
    private static final long DEFAULT_BASE_SEED = 12_345L;

    private static final long MAX_OPERATIONS = 100_000_000L;
    private static final int MAX_ITERATIONS = 100;
    private static final long MAX_BASE_SEED = Long.MAX_VALUE - 4_096L;

    private static final long WORKER_READY_TIMEOUT_SECONDS = 600L;
    private static final long WORKER_COMPLETION_TIMEOUT_SECONDS = 600L;
    private static final long EXECUTOR_SHUTDOWN_TIMEOUT_SECONDS = 30L;

    private static final String INSERT_VALUE = "v";
    private static final String NO_EXCEPTION = "none";

    private enum Scenario {
        S1_SINGLE_LOW_CONTENTION("S1_SINGLE_LOW_CONTENTION", 1, 6.0d, false),
        S2_PARALLEL_LOW_CONTENTION("S2_PARALLEL_LOW_CONTENTION", 64, 6.0d, false),
        S3_PARALLEL_HIGH_CONTENTION("S3_PARALLEL_HIGH_CONTENTION", 64, 0.1d, false),
        S4_PARALLEL_HIGH_CONTENTION_PREFILLED("S4_PARALLEL_HIGH_CONTENTION_PREFILLED", 64, 0.1d, true);

        private final String id;
        private final int threads;
        private final double keyRangeFactor;
        private final boolean prefilled;

        Scenario(String id, int threads, double keyRangeFactor, boolean prefilled) {
            this.id = id;
            this.threads = threads;
            this.keyRangeFactor = keyRangeFactor;
            this.prefilled = prefilled;
        }
    }

    private record BenchmarkConfig(long operations, long warmupOperations, int warmupIterations,
                                   int measurementIterations, long baseSeed, List<Scenario> scenarios) {

        static BenchmarkConfig fromSystemProperties() {
                long operations = readPositiveLongProperty(
                        PROP_OPERATIONS, DEFAULT_OPERATIONS, MAX_OPERATIONS);
                long warmupOperations = readPositiveLongProperty(
                        PROP_WARMUP_OPERATIONS, DEFAULT_WARMUP_OPERATIONS, MAX_OPERATIONS);
                int warmupIterations = readPositiveIntProperty(
                        PROP_WARMUP_ITERATIONS, DEFAULT_WARMUP_ITERATIONS);
                int measurementIterations = readPositiveIntProperty(
                        PROP_MEASUREMENT_ITERATIONS, DEFAULT_MEASUREMENT_ITERATIONS);
                long baseSeed = readPositiveLongProperty(
                        PROP_BASE_SEED, DEFAULT_BASE_SEED, MAX_BASE_SEED);
                List<Scenario> scenarios = readScenariosProperty();

                return new BenchmarkConfig(
                        operations,
                        warmupOperations,
                        warmupIterations,
                        measurementIterations,
                        baseSeed,
                        scenarios);
            }

            private static List<Scenario> readScenariosProperty() {
                String rawValue = System.getProperty(PROP_SCENARIOS);

                if (rawValue == null || rawValue.trim().isEmpty()) {
                    List<Scenario> allScenarios = new ArrayList<>();
                    Collections.addAll(allScenarios, Scenario.values());
                    return allScenarios;
                }

                List<Scenario> selectedScenarios = new ArrayList<>();

                for (String token : rawValue.split(",", -1)) {
                    String scenarioName = token.trim();

                    if (scenarioName.isEmpty()) {
                        throw new IllegalArgumentException(
                                "Property " + PROP_SCENARIOS
                                        + " contains an empty scenario name: "
                                        + rawValue);
                    }

                    final Scenario scenario;
                    try {
                        scenario = Scenario.valueOf(scenarioName);
                    } catch (IllegalArgumentException invalidScenario) {
                        throw new IllegalArgumentException(
                                "Unknown scenario in property " + PROP_SCENARIOS
                                        + ": " + scenarioName,
                                invalidScenario);
                    }

                    if (selectedScenarios.contains(scenario)) {
                        throw new IllegalArgumentException(
                                "Duplicate scenario in property " + PROP_SCENARIOS
                                        + ": " + scenarioName);
                    }

                    selectedScenarios.add(scenario);
                }

                return selectedScenarios;
            }
        }

    private record TimedRun(long executedOps, long elapsedNanos) {
    }

    // @Test TODO why does this still exist?
    void runTopic1TraversalStateBenchmark() throws Exception {
        BenchmarkConfig config = BenchmarkConfig.fromSystemProperties();

        for (Scenario scenario : config.scenarios) {
            for (int i = 1; i <= config.warmupIterations; i++) {
                runWarmupIteration(config, scenario);
            }
            for (int i = 1; i <= config.measurementIterations; i++) {
                runMeasuredIteration(config, scenario, i);
            }
        }
    }

    /**
     * Simple smoke test: calling {@link #runTopic1TraversalStateBenchmark()} must not throw any
     * exception. System properties are overridden with minimal values so the run stays fast;
     * they are restored afterwards regardless of outcome.
     */
    @Test
    void runTopic1TraversalStateBenchmarkSmokeTest() throws Exception {
        Map<String, String> previousProperties = new HashMap<>();
        Map<String, String> overrides = new HashMap<>();
        overrides.put(PROP_OPERATIONS, "100");
        overrides.put(PROP_WARMUP_OPERATIONS, "50");
        overrides.put(PROP_WARMUP_ITERATIONS, "1");
        overrides.put(PROP_MEASUREMENT_ITERATIONS, "1");
        overrides.put(PROP_SCENARIOS, Scenario.S1_SINGLE_LOW_CONTENTION.name());

        for (Map.Entry<String, String> override : overrides.entrySet()) {
            previousProperties.put(override.getKey(), System.getProperty(override.getKey()));
            System.setProperty(override.getKey(), override.getValue());
        }

        try {
            new Topic1TraversalStateBenchmarkTest().runTopic1TraversalStateBenchmark();
            // expected result: reaching this point without an exception
        } finally {
            for (Map.Entry<String, String> previous : previousProperties.entrySet()) {
                if (previous.getValue() == null) {
                    System.clearProperty(previous.getKey());
                } else {
                    System.setProperty(previous.getKey(), previous.getValue());
                }
            }
        }
    }

    private void runWarmupIteration(BenchmarkConfig config, Scenario scenario) throws Exception {
        AvlMap<Integer, String> map = new AvlMap<>();
        int keyRange = calculateKeyRange(config.warmupOperations, scenario.keyRangeFactor);
        if (scenario.prefilled) {
            prefillAndValidate(map, keyRange);
        }
        executeTimedInserts(map, scenario.threads, config.warmupOperations, keyRange, config.baseSeed);
    }

    private void runMeasuredIteration(BenchmarkConfig config, Scenario scenario, int iteration) throws Exception {
        long requestedOps = config.operations;
        int keyRange = calculateKeyRange(requestedOps, scenario.keyRangeFactor);
        int prefillSize = scenario.prefilled ? keyRange : 0;

        long executedOps = -1L;
        long elapsedNanos = -1L;
        double opsPerSecond = 0.0d;
        int finalSize = -1;
        boolean invariantOk = false;
        boolean timeout = false;
        String exception = NO_EXCEPTION;

        Throwable failure = null;

        AvlMap<Integer, String> map = new AvlMap<>();
        try {
            if (scenario.prefilled) {
                prefillAndValidate(map, keyRange);
            }

            TimedRun timedRun = executeTimedInserts(map, scenario.threads, requestedOps, keyRange, config.baseSeed);
            executedOps = timedRun.executedOps;
            elapsedNanos = timedRun.elapsedNanos;
            opsPerSecond = calculateOpsPerSecond(executedOps, elapsedNanos);

            finalSize = map.size();
            validateFinalSizeBounds(scenario, executedOps, keyRange, finalSize);

            AvlTreeValidator.validateTree(map);
            invariantOk = true;
        } catch (Throwable throwable) {
            failure = throwable;
            timeout = isTimeoutFailure(throwable);
            exception = exceptionToken(throwable);
        }

        printBenchmarkLine(
                scenario.id,
                iteration,
                scenario.threads,
                requestedOps,
                executedOps,
                keyRange,
                prefillSize,
                elapsedNanos,
//                elapsedNanos / 1_000_000_000.0d,
                opsPerSecond,
//                executedOps > 0L ? (double) elapsedNanos / executedOps : Double.NaN,
                finalSize,
                invariantOk,
                timeout,
                exception
        );

        if (failure != null) {
            rethrowFailure(failure);
        }
    }

    private static TimedRun executeTimedInserts(
            AvlMap<Integer, String> map,
            int threadCount,
            long requestedOps,
            int keyRange,
            long baseSeed
    ) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>(threadCount);

        Throwable failure = null;
        long executedOps = 0L;
        long elapsedNanos = -1L;

        try {
            for (int workerIndex = 0; workerIndex < threadCount; workerIndex++) {
                final int currentWorkerIndex = workerIndex;
                final long workerOps = operationsForWorker(requestedOps, threadCount, currentWorkerIndex);
                futures.add(executor.submit(() -> runWorker(map, keyRange, baseSeed, currentWorkerIndex, workerOps, readyLatch, startLatch)));
            }

            boolean allReady;
            try {
                allReady = readyLatch.await(WORKER_READY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw interrupted;
            }

            if (!allReady) {
                throw new TimeoutException("Timed out while waiting for workers at start barrier");
            }

            long startNanos = System.nanoTime();
            startLatch.countDown();

            long deadlineNanos = startNanos + TimeUnit.SECONDS.toNanos(WORKER_COMPLETION_TIMEOUT_SECONDS);
            Throwable workerFailure = null;

            for (Future<Long> future : futures) {
                long remainingNanos = deadlineNanos - System.nanoTime();
                if (remainingNanos <= 0L) {
                    remainingNanos = 1L;
                }
                try {
                    executedOps += future.get(remainingNanos, TimeUnit.NANOSECONDS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    if (workerFailure == null) {
                        workerFailure = interrupted;
                    } else {
                        workerFailure.addSuppressed(interrupted);
                    }
                } catch (TimeoutException timeoutException) {
                    if (workerFailure == null) {
                        workerFailure = timeoutException;
                    } else {
                        workerFailure.addSuppressed(timeoutException);
                    }
                } catch (ExecutionException executionException) {
                    Throwable workerCause = executionException.getCause() != null ? executionException.getCause() : executionException;
                    if (workerFailure == null) {
                        workerFailure = workerCause;
                    } else {
                        workerFailure.addSuppressed(workerCause);
                    }
                }
            }

            elapsedNanos = System.nanoTime() - startNanos;

            if (workerFailure != null) {
                if (workerFailure instanceof Exception) {
                    throw (Exception) workerFailure;
                }
                if (workerFailure instanceof Error) {
                    throw (Error) workerFailure;
                }
                throw new RuntimeException(workerFailure);
            }

            if (executedOps != requestedOps) {
                throw new IllegalStateException("Executed operations mismatch: expected " + requestedOps + " but was " + executedOps);
            }
        } catch (Throwable throwable) {
            failure = throwable;
        } finally {
            startLatch.countDown();
            if (failure != null) {
                for (Future<Long> future : futures) {
                    future.cancel(true);
                }
            }
            try {
                boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(executor, EXECUTOR_SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (!terminated) {
                    IllegalStateException terminationFailure = new IllegalStateException("Benchmark workers remain active after shutdown");
                    if (failure == null) {
                        failure = terminationFailure;
                    } else {
                        failure.addSuppressed(terminationFailure);
                    }
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                if (failure == null) {
                    failure = interrupted;
                } else {
                    failure.addSuppressed(interrupted);
                }
            }
        }

        if (failure != null) {
            rethrowFailure(failure);
        }

        return new TimedRun(executedOps, elapsedNanos);
    }

    private static long runWorker(
            AvlMap<Integer, String> map,
            int keyRange,
            long baseSeed,
            int workerIndex,
            long workerOps,
            CountDownLatch readyLatch,
            CountDownLatch startLatch
    ) throws Exception {
        readyLatch.countDown();
        try {
            startLatch.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw interrupted;
        }

        SplittableRandom random = new SplittableRandom(baseSeed + workerIndex);
        for (long op = 0L; op < workerOps; op++) {
            int key = random.nextInt(keyRange);
            map.insertIntoTree(key, INSERT_VALUE);
        }
        return workerOps;
    }

    private static void prefillAndValidate(AvlMap<Integer, String> map, int keyRange) {
        for (int key = 0; key < keyRange; key++) {
            map.insertIntoTree(key, INSERT_VALUE);
        }
        int prefilledSize = map.size();
        if (prefilledSize != keyRange) {
            throw new IllegalStateException("Prefill size mismatch: expected " + keyRange + " but was " + prefilledSize);
        }
        AvlTreeValidator.validateTree(map);
    }

    private static void validateFinalSizeBounds(Scenario scenario, long executedOps, int keyRange, int finalSize) {
        int minSize;
        int maxSize;
        if (scenario.prefilled) {
            minSize = keyRange;
            maxSize = keyRange;
        } else {
            minSize = 1;
            maxSize = (int) Math.min(executedOps, keyRange);
        }
        if (finalSize < minSize || finalSize > maxSize) {
            throw new IllegalStateException(
                    "Final size out of bounds: size=" + finalSize + ", expected [" + minSize + "," + maxSize + "]"
            );
        }
    }

    private static long operationsForWorker(long totalOperations, int threadCount, int workerIndex) {
        long baseOperations = totalOperations / threadCount;
        long remainder = totalOperations % threadCount;
        return baseOperations + (workerIndex < remainder ? 1L : 0L);
    }

    private static int calculateKeyRange(long operations, double keyRangeFactor) {
        double rawRange = operations * keyRangeFactor;
        if (!Double.isFinite(rawRange) || rawRange <= 0.0d) {
            throw new IllegalArgumentException("Invalid key range factor/result: operations=" + operations + ", factor=" + keyRangeFactor);
        }
        long keyRange = (long) rawRange;
        if (keyRange == 0L) {
            keyRange = 1L;
        }
        if (keyRange > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Calculated key range is too large: " + keyRange + " > " + Integer.MAX_VALUE);
        }
        return (int) keyRange;
    }

    private static double calculateOpsPerSecond(long executedOps, long elapsedNanos) {
        if (executedOps <= 0L || elapsedNanos <= 0L) {
            return 0.0d;
        }
        return executedOps * 1_000_000_000.0d / elapsedNanos;
    }

    private static boolean isTimeoutFailure(Throwable throwable) {
        if (throwable == null) {
            return false;
        }
        if (throwable instanceof TimeoutException) {
            return true;
        }
        Throwable cause = throwable.getCause();
        if (cause != null && cause != throwable && isTimeoutFailure(cause)) {
            return true;
        }
        for (Throwable suppressed : throwable.getSuppressed()) {
            if (isTimeoutFailure(suppressed)) {
                return true;
            }
        }
        return false;
    }

    private static String exceptionToken(Throwable throwable) {
        if (throwable == null) {
            return NO_EXCEPTION;
        }
        return throwable.getClass().getSimpleName();
    }

    private static void printBenchmarkLine(
            String scenario,
            int iteration,
            int threads,
            long requestedOps,
            long executedOps,
            int keyRange,
            int prefillSize,
            long elapsedNanos,
            double opsPerSecond,
            int finalSize,
            boolean invariantOk,
            boolean timeout,
            String exception
    ) {
        String line = String.format(
                Locale.ROOT,
                "TOPIC1_BENCH scenario=%s iteration=%d threads=%d requestedOps=%d executedOps=%d keyRange=%d prefillSize=%d elapsedNanos=%d elapsedSeconds=%.9f opsPerSecond=%.3f nanosPerOp=%.3f finalSize=%d invariantOk=%s timeout=%s exception=%s",
                scenario,
                iteration,
                threads,
                requestedOps,
                executedOps,
                keyRange,
                prefillSize,
                elapsedNanos,
                elapsedNanos / 1_000_000_000.0d,
                opsPerSecond,
                executedOps > 0L ? (double) elapsedNanos / executedOps : Double.NaN,
                finalSize,
                invariantOk,
                timeout,
                exception
        );
        System.out.println(line);
    }

    private static long readPositiveLongProperty(String propertyName, long defaultValue, long maxValue) {
        String raw = System.getProperty(propertyName);
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        String normalized = raw.trim().replace("_", "");
        final long value;
        try {
            value = Long.parseLong(normalized);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Property '" + propertyName + "' must be a positive long but was '" + raw + "'", ex);
        }
        if (value <= 0L || value > maxValue) {
            throw new IllegalArgumentException("Property '" + propertyName + "' must be in range 1.." + maxValue + " but was " + value);
        }
        return value;
    }

    private static int readPositiveIntProperty(String propertyName, int defaultValue) {
        String raw = System.getProperty(propertyName);
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        String normalized = raw.trim().replace("_", "");
        final int value;
        try {
            value = Integer.parseInt(normalized);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Property '" + propertyName + "' must be a positive integer but was '" + raw + "'", ex);
        }
        if (value <= 0 || value > Topic1TraversalStateBenchmarkTest.MAX_ITERATIONS) {
            throw new IllegalArgumentException("Property '" + propertyName + "' must be in range 1.." + Topic1TraversalStateBenchmarkTest.MAX_ITERATIONS + " but was " + value);
        }
        return value;
    }

    private static void rethrowFailure(Throwable failure) throws Exception {
        if (failure instanceof Exception) {
            throw (Exception) failure;
        }
        if (failure instanceof Error) {
            throw (Error) failure;
        }
        throw new RuntimeException(failure);
    }
}
