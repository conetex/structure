package com.conetex.structure.avl.benchmark;

import com.conetex.structure.avl.AvlMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Multi-commit performance harness for AvlTree comparison.
 * This is not a general-purpose microbenchmark.
 * Runs must compare identical source and JVM parameters.
 * JMH would be required for stronger statistical claims.
 *
 * <p>Skipped in a normal {@code mvn test}: the test only runs when {@code benchmark.scenarios}
 * names at least one scenario file. Direct invocation (repository root, PowerShell):</p>
 *
 * <pre>
 * mvn -q test "-Dtest=AvlTreeCommitsPerformanceComparator" "-Dbenchmark.scenarios=benchmark-commits\scenarios\parallel-create.properties"
 * </pre>
 *
 * <p>Several scenarios are comma separated. {@code -Dbenchmark.measurementIterations=N} sets the
 * measurement iterations (default 5). In an IDE run configuration pass the same {@code -D}
 * options as VM options.</p>
 */
public class AvlTreeCommitsPerformanceComparator {

    private static final String PROP_MEASUREMENT_ITERATIONS = "benchmark.measurementIterations";
    private static final String PROP_SCENARIOS = "benchmark.scenarios";

    private static final int DEFAULT_MEASUREMENT_ITERATIONS = 5;

    private static final long MAX_OPERATIONS = 100_000_000L;
    private static final int MAX_ITERATIONS = 100;
    private static final long MAX_BASE_SEED = Long.MAX_VALUE - 4_096L;

    private static final long WORKER_READY_TIMEOUT_SECONDS = 600L;
    private static final long WORKER_COMPLETION_TIMEOUT_SECONDS = 600L;
    private static final long EXECUTOR_SHUTDOWN_TIMEOUT_SECONDS = 30L;

    private static final String INSERT_VALUE = "v0";
    private static final String ALTERNATE_VALUE = "v1";
    private static final String NO_EXCEPTION = "none";
    private static final java.util.concurrent.atomic.AtomicLong LOOKUP_HITS_SINK =
            new java.util.concurrent.atomic.AtomicLong();

    public enum Operation {
        INSERT_OR_REPLACE("insert-or-replace"),
        INSERT_OR_UPDATE("insert-or-update"),
        /** Pure lookups via findInTree; requires a prefilled map, every lookup must hit. */
        FIND("find"),
        /** Fixed mix: 50% findInTree, 50% insert-or-replace, chosen per operation. */
        READ_INSERT("read-insert"),
        /** Fixed random mix: 50% insert-or-replace, 50% delete. */
        INSERT_DELETE("insert-delete");

        private final String profileValue;
        Operation(String profileValue) { this.profileValue = profileValue; }
        public static Operation parse(String raw, Path path) {
            for (Operation operation : values()) {
                if (operation.profileValue.equals(raw)) return operation;
            }
            throw new IllegalArgumentException(
                    "operation must be insert-or-replace, insert-or-update, find, read-insert or insert-delete in " + path);
        }
        @Override public String toString() { return this.profileValue; }
    }
    public static final class Scenario {
        public final String id;
        public final Operation operation;
        public final int threads;
        public final int keyRange;
        public final boolean prefilled;
        public final long operations;
        public final long baseSeed;
        public final long operationsPerJvmWarmupIteration;
        public final int jvmWarmupIterations;
        public final int rounds;
        public final int preconditioningRuns;
        public final double minimumRelevantEffectPercent;

        Scenario(String id, Operation operation, int threads, int keyRange, boolean prefilled, long operations,
                 long baseSeed, long operationsPerJvmWarmupIteration, int jvmWarmupIterations,
                 int rounds, int preconditioningRuns, double minimumRelevantEffectPercent) {
            this.id = id;
            this.operation = operation;
            this.threads = threads;
            this.keyRange = keyRange;
            this.prefilled = prefilled;
            this.operations = operations;
            this.baseSeed = baseSeed;
            this.operationsPerJvmWarmupIteration = operationsPerJvmWarmupIteration;
            this.jvmWarmupIterations = jvmWarmupIterations;
            this.rounds = rounds;
            this.preconditioningRuns = preconditioningRuns;
            this.minimumRelevantEffectPercent = minimumRelevantEffectPercent;
        }

        public static Scenario load(String filename) {
            Path path = Path.of(filename);
            String name = path.getFileName().toString();
            if (!name.endsWith(".properties")) throw new IllegalArgumentException("Expected .properties: " + path);
            String id = name.substring(0, name.length() - 11);
            if (!id.matches("[A-Za-z0-9][A-Za-z0-9_-]*")) throw new IllegalArgumentException("Invalid scenario filename: " + name);
            Properties props = new Properties() {
                @Override public synchronized Object put(Object key, Object value) {
                    if (containsKey(key)) throw new IllegalArgumentException("Duplicate property " + key + " in " + path);
                    return super.put(key, value);
                }
            };
            try (java.io.PushbackReader reader = new java.io.PushbackReader(Files.newBufferedReader(path, StandardCharsets.UTF_8), 1)) {
                int first = reader.read();
                if (first != -1 && first != 0xFEFF) reader.unread(first);
                props.load(reader);
            } catch (IOException ex) {
                throw new IllegalArgumentException("Cannot read " + path, ex);
            }
            Set<String> required = Set.of("operation", "threads", "keyRange", "prefilled", "operations", "baseSeed",
                    "operationsPerJvmWarmupIteration", "jvmWarmupIterations", "rounds", "preconditioningRuns", "minimumRelevantEffectPercent");
            if (!props.stringPropertyNames().equals(required))
                throw new IllegalArgumentException("Expected exactly " + required + " in " + path);
            Operation operation = Operation.parse(props.getProperty("operation").trim(), path);
            int threads = positiveInt(props, "threads", 1024, path);
            int keyRange = positiveInt(props, "keyRange", Integer.MAX_VALUE, path);
            String rawPrefilled = props.getProperty("prefilled").trim();
            if (!rawPrefilled.equals("true") && !rawPrefilled.equals("false"))
                throw new IllegalArgumentException("prefilled must be true or false in " + path);
            if ((operation == Operation.FIND || operation == Operation.INSERT_DELETE) && !rawPrefilled.equals("true"))
                throw new IllegalArgumentException("operation find or insert-delete requires prefilled=true in " + path);
            if (operation == Operation.INSERT_DELETE && (long) keyRange < 2L * threads) {
                throw new IllegalArgumentException("insert-delete requires keyRange >= 2 * threads in " + path);
            }
            long operations = positiveLong(props, "operations", MAX_OPERATIONS, path);
            long baseSeed = positiveLong(props, "baseSeed", MAX_BASE_SEED, path);
            long warmupOps = positiveLong(props, "operationsPerJvmWarmupIteration", MAX_OPERATIONS, path);
            int warmupIterations = positiveInt(props, "jvmWarmupIterations", MAX_ITERATIONS, path);
            int rounds = positiveInt(props, "rounds", MAX_ITERATIONS, path);
            if (rounds < 2) throw new IllegalArgumentException("rounds must be in [2," + MAX_ITERATIONS + "] in " + path);
            int preconditioningRuns = nonNegativeInt(props, "preconditioningRuns", 10, path);
            double minimumRelevantEffectPercent = positiveDouble(props, "minimumRelevantEffectPercent", 100.0d, path);
            return new Scenario(id, operation, threads, keyRange, Boolean.parseBoolean(rawPrefilled), operations,
                    baseSeed, warmupOps, warmupIterations, rounds, preconditioningRuns, minimumRelevantEffectPercent);
        }

        private static int positiveInt(Properties props, String key, int max, Path path) {
            try {
                int value = Integer.parseInt(props.getProperty(key).trim());
                if (value < 1 || value > max) throw new NumberFormatException();
                return value;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(key + " must be in [1," + max + "] in " + path, ex);
            }
        }
        private static long positiveLong(Properties props, String key, long max, Path path) {
            try {
                long value = Long.parseLong(props.getProperty(key).trim());
                if (value < 1 || value > max) throw new NumberFormatException();
                return value;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(key + " must be in [1," + max + "] in " + path, ex);
            }
        }
        private static double positiveDouble(Properties props, String key, double max, Path path) {
            try {
                double value = Double.parseDouble(props.getProperty(key).trim());
                if (!Double.isFinite(value) || value <= 0.0d || value > max) throw new NumberFormatException();
                return value;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(key + " must be in (0," + max + "] in " + path, ex);
            }
        }
        private static int nonNegativeInt(Properties props, String key, int max, Path path) {
            try {
                int value = Integer.parseInt(props.getProperty(key).trim());
                if (value < 0 || value > max) throw new NumberFormatException();
                return value;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(key + " must be in [0," + max + "] in " + path, ex);
            }
        }
    }

    private static final class BenchmarkConfig {
        private final int measurementIterations;
        private final List<Scenario> scenarios;

        private BenchmarkConfig(int measurementIterations, List<Scenario> scenarios) {
            this.measurementIterations = measurementIterations;
            this.scenarios = scenarios;
        }

        static BenchmarkConfig fromSystemProperties(boolean allowDefaultScenario) {
            int measurementIterations = readPositiveIntProperty(
                    PROP_MEASUREMENT_ITERATIONS, DEFAULT_MEASUREMENT_ITERATIONS, MAX_ITERATIONS);
            if (System.getProperty("benchmark.operations") != null
                    || System.getProperty("benchmark.warmupOperations") != null
                    || System.getProperty("benchmark.operationsPerWarmupIteration") != null
                    || System.getProperty("benchmark.warmupIterations") != null
                    || System.getProperty("benchmark.baseSeed") != null) {
                throw new IllegalArgumentException("Workload, JVM preparation, sampling and seed belong in scenario profiles");
            }
            return new BenchmarkConfig(measurementIterations, readScenariosProperty(allowDefaultScenario));
        }

        private static List<Scenario> readScenariosProperty(boolean allowDefaultScenario) {
            String raw = System.getProperty(PROP_SCENARIOS);
            if (raw == null || raw.isBlank()) {
                if (allowDefaultScenario) {
                    return List.of(new Scenario("built-in-debug", Operation.INSERT_OR_REPLACE, 2, 400, false, 1_600,
                            12_345, 10, 1, 4, 1, 5.0d));
                }
                throw new IllegalArgumentException("benchmark.scenarios requires .properties paths");
            }
            List<Scenario> scenarios = new ArrayList<>();
            Set<String> names = new HashSet<>();
            for (String filename : raw.split(",", -1)) {
                if (filename.isBlank()) throw new IllegalArgumentException("Empty scenario path");
                Scenario scenario = Scenario.load(filename.trim());
                if (!names.add(scenario.id.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("Duplicate scenario name: " + scenario.id);
                scenarios.add(scenario);
            }
            return scenarios;
        }
    }

    /** Worker-local counters; no shared counter writes in the timed hot path. */
    private static final class WorkerResult {
        final long executedOps;
        final long insertAttempts;
        final long deleteAttempts;
        final long successfulDeletes;

        WorkerResult(long executedOps, long insertAttempts, long deleteAttempts, long successfulDeletes) {
            this.executedOps = executedOps;
            this.insertAttempts = insertAttempts;
            this.deleteAttempts = deleteAttempts;
            this.successfulDeletes = successfulDeletes;
        }
    }

    private static final class TimedRun {
        private final long executedOps;
        private final long elapsedNanos;
        private final long insertAttempts;
        private final long deleteAttempts;
        private final long successfulDeletes;

        private TimedRun(long executedOps, long elapsedNanos,
                         long insertAttempts, long deleteAttempts, long successfulDeletes) {
            this.executedOps = executedOps;
            this.elapsedNanos = elapsedNanos;
            this.insertAttempts = insertAttempts;
            this.deleteAttempts = deleteAttempts;
            this.successfulDeletes = successfulDeletes;
        }
    }

    public static void main(String[] args) {
        BenchmarkConfig config=BenchmarkConfig.fromSystemProperties(false);
        for (Scenario scenario:config.scenarios) {
            System.out.printf(Locale.ROOT,
                    "BENCHMARK_CONFIG scenario=%s operation=%s threads=%d keyRange=%d prefilled=%s operations=%d baseSeed=%d operationsPerJvmWarmupIteration=%d jvmWarmupIterations=%d rounds=%d preconditioningRuns=%d minimumRelevantEffectPercent=%.6f measurementIterations=%d%n",
                    scenario.id,scenario.operation,scenario.threads,scenario.keyRange,scenario.prefilled,
                    scenario.operations,scenario.baseSeed,scenario.operationsPerJvmWarmupIteration,scenario.jvmWarmupIterations,scenario.rounds,scenario.preconditioningRuns,scenario.minimumRelevantEffectPercent,config.measurementIterations);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = PROP_SCENARIOS, matches = ".*\\S.*")
    public void runTraversalStateBenchmark() throws Exception {
        BenchmarkConfig config = BenchmarkConfig.fromSystemProperties(true);

        for (Scenario scenario : config.scenarios) {
            System.out.printf(
                    Locale.ROOT,
                    "BENCHMARK_CONFIG scenario=%s operation=%s threads=%d keyRange=%d prefilled=%s operations=%d baseSeed=%d operationsPerJvmWarmupIteration=%d jvmWarmupIterations=%d rounds=%d preconditioningRuns=%d minimumRelevantEffectPercent=%.6f measurementIterations=%d%n",
                    scenario.id,
                    scenario.operation,
                    scenario.threads,
                    scenario.keyRange,
                    scenario.prefilled,
                    scenario.operations,
                    scenario.baseSeed,
                    scenario.operationsPerJvmWarmupIteration,
                    scenario.jvmWarmupIterations,
                    scenario.rounds,
                    scenario.preconditioningRuns,
                    scenario.minimumRelevantEffectPercent,
                    config.measurementIterations
            );
            for (int i = 1; i <= scenario.jvmWarmupIterations; i++) {
                runWarmupIteration(config, scenario);
            }
            for (int i = 1; i <= config.measurementIterations; i++) {
                runMeasuredIteration(config, scenario, i);
            }
        }
    }

    private void runWarmupIteration(BenchmarkConfig config, Scenario scenario) throws Exception {
        AvlMap<Integer, String> map = new AvlMap<>();
        int keyRange = scenario.keyRange;
        if (scenario.prefilled) {
            prefillAndValidate(map, keyRange, scenario.operation, scenario.threads);
        }
        executeTimedInserts(map, scenario.operation, scenario.threads, scenario.operationsPerJvmWarmupIteration, keyRange, scenario.baseSeed);
    }

    private void runMeasuredIteration(BenchmarkConfig config, Scenario scenario, int iteration) throws Exception {
        long requestedOps = scenario.operations;
        int keyRange = scenario.keyRange;
        int prefillSize = scenario.prefilled
                ? (scenario.operation == Operation.INSERT_DELETE ? insertDeletePrefillSize(keyRange, scenario.threads) : keyRange)
                : 0;

        long executedOps = -1L;
        long elapsedNanos = -1L;
        long insertAttempts = -1L;
        long deleteAttempts = -1L;
        long successfulDeletes = -1L;
        double opsPerSecond = 0.0d;
        int finalSize = -1;
        boolean invariantOk = false;
        boolean timeout = false;
        String exception = NO_EXCEPTION;

        Throwable failure = null;

        AvlMap<Integer, String> map = new AvlMap<>();
        try {
            if (scenario.prefilled) {
                prefillAndValidate(map, keyRange, scenario.operation, scenario.threads);
            }

            TimedRun timedRun = executeTimedInserts(map, scenario.operation, scenario.threads, requestedOps, keyRange, scenario.baseSeed);
            executedOps = timedRun.executedOps;
            elapsedNanos = timedRun.elapsedNanos;
            insertAttempts = timedRun.insertAttempts;
            deleteAttempts = timedRun.deleteAttempts;
            successfulDeletes = timedRun.successfulDeletes;
            opsPerSecond = calculateOpsPerSecond(executedOps, elapsedNanos);

            finalSize = map.size();
            validateFinalSizeBounds(scenario, executedOps, keyRange, finalSize);
            if (scenario.operation == Operation.INSERT_DELETE) {
                if (insertAttempts + deleteAttempts != executedOps) { throw new IllegalStateException("Insert/delete workload counters inconsistent"); }
                long expectedFinal = (long) prefillSize + insertAttempts - deleteAttempts;
                if (successfulDeletes == deleteAttempts && finalSize != expectedFinal) {
                    throw new IllegalStateException("Final membership mismatch: expected " + expectedFinal + " but was " + finalSize);
                }
            }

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

        // Separate prefix keeps the existing BENCHMARK_BENCH parser and CSV schema unchanged.
        if (scenario.operation == Operation.INSERT_DELETE) {
            System.out.printf(Locale.ROOT,
                    "BENCHMARK_WORKLOAD scenario=%s iteration=%d insertAttempts=%d deleteAttempts=%d successfulDeletes=%d failedDeletes=%d finalSize=%d%n",
                    scenario.id, iteration, insertAttempts, deleteAttempts, successfulDeletes, deleteAttempts - successfulDeletes, finalSize);
        }
        if (failure != null) {
            rethrowFailure(failure);
        }
    }

    private static TimedRun executeTimedInserts(
            AvlMap<Integer, String> map,
            Operation operation,
            int threadCount,
            long requestedOps,
            int keyRange,
            long baseSeed
    ) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<WorkerResult>> futures = new ArrayList<>(threadCount);

        Throwable failure = null;
        long executedOps = 0L;
        long insertAttempts = 0L;
        long deleteAttempts = 0L;
        long successfulDeletes = 0L;
        long elapsedNanos = -1L;

        try {
            for (int workerIndex = 0; workerIndex < threadCount; workerIndex++) {
                final int currentWorkerIndex = workerIndex;
                final long workerOps = operationsForWorker(requestedOps, threadCount, currentWorkerIndex);
                futures.add(executor.submit(() -> runWorker(map, operation, keyRange, baseSeed, currentWorkerIndex, threadCount, workerOps, readyLatch, startLatch)));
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

            for (Future<WorkerResult> future : futures) {
                long remainingNanos = deadlineNanos - System.nanoTime();
                if (remainingNanos <= 0L) {
                    remainingNanos = 1L;
                }
                try {
                    WorkerResult result = future.get(remainingNanos, TimeUnit.NANOSECONDS);
                    executedOps += result.executedOps;
                    insertAttempts += result.insertAttempts;
                    deleteAttempts += result.deleteAttempts;
                    successfulDeletes += result.successfulDeletes;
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
            if (operation == Operation.INSERT_DELETE &&
                    (insertAttempts + deleteAttempts != executedOps || successfulDeletes > deleteAttempts)) {
                throw new IllegalStateException("Insert/delete workload counters inconsistent");
            }
        } catch (Throwable throwable) {
            failure = throwable;
        } finally {
            startLatch.countDown();
            if (failure != null) {
                for (Future<WorkerResult> future : futures) {
                    future.cancel(true);
                }
            }
            try {
                boolean terminated = shutdownAndAwaitTermination(executor, EXECUTOR_SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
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

        return new TimedRun(executedOps, elapsedNanos,
                insertAttempts, deleteAttempts, successfulDeletes);
    }

    private static final long FORCED_SHUTDOWN_WAIT_SECONDS = 30;

    /**
     * Gracefully shuts down an executor, then interrupts its workers and waits again if needed.
     * Returns false when workers remain active; callers must not inspect shared test state then.
     */
    public static boolean shutdownAndAwaitTermination(
            ExecutorService executor, long timeout, TimeUnit unit) throws InterruptedException {
        executor.shutdown();
        try {
            if (executor.awaitTermination(timeout, unit)) {
                return true;
            }
            executor.shutdownNow();
            return executor.awaitTermination(FORCED_SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            try {
                if (!executor.awaitTermination(FORCED_SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                    interrupted.addSuppressed(new IllegalStateException("Executor workers remain active after interruption"));
                }
            } catch (InterruptedException interruptedAgain) {
                interrupted.addSuppressed(interruptedAgain);
            }
            Thread.currentThread().interrupt();
            throw interrupted;
        }
    }

    private static WorkerResult runWorker(
            AvlMap<Integer, String> map,
            Operation operation,
            int keyRange,
            long baseSeed,
            int workerIndex,
            int workerCount,
            long workerOps,
            CountDownLatch readyLatch,
            CountDownLatch startLatch
    ) throws Exception {
        // Build the complete per-worker schedule before the timed start barrier.
        // Only this worker uses its congruence class of keys, avoiding same-key races.
        int[] planned = operation == Operation.INSERT_DELETE
                ? plannedInsertDeleteKeys(keyRange, workerIndex, workerCount, workerOps, baseSeed)
                : null;
        readyLatch.countDown();
        try {
            startLatch.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw interrupted;
        }

        SplittableRandom random = new SplittableRandom(baseSeed + workerIndex);
        long hits = 0L;
        long insertAttempts = 0L;
        long deleteAttempts = 0L;
        long successfulDeletes = 0L;
        for (long op = 0L; op < workerOps; op++) {
            int key = planned == null ? random.nextInt(keyRange) : planned[(int) op];
            switch (operation) {
                case INSERT_OR_REPLACE -> map.insertIntoTree(key, INSERT_VALUE);
                case INSERT_OR_UPDATE -> map.insertIntoTree(
                        key,
                        () -> INSERT_VALUE,
                        existing -> INSERT_VALUE.equals(existing) ? ALTERNATE_VALUE : INSERT_VALUE);
                case FIND -> {
                    if (map.findInTree(key) != null) hits++;
                }
                case READ_INSERT -> {
                    if (random.nextBoolean()) {
                        if (map.findInTree(key) != null) hits++;
                    } else {
                        map.insertIntoTree(key, INSERT_VALUE);
                    }
                }
                case INSERT_DELETE -> {
                    if (key >= 0) {
                        insertAttempts++;
                        map.insertIntoTree(key, INSERT_VALUE);
                    } else {
                        deleteAttempts++;
                        // Negative bitwise-complement encoding denotes a planned delete.
                        int deleteKey = ~key;
                        if (map.remove(deleteKey) != null) { successfulDeletes++; }
                    }
                }
            }
        }
        // Consume the lookup results so they cannot be optimized away; on a fully prefilled map
        // every pure lookup must hit.
        LOOKUP_HITS_SINK.addAndGet(hits);
        if (operation == Operation.FIND && hits != workerOps) {
            throw new IllegalStateException("Lookup misses on prefilled map: hits=" + hits + " of " + workerOps);
        }
        return new WorkerResult(workerOps, insertAttempts, deleteAttempts, successfulDeletes);
    }

    private static int insertDeletePrefillSize(int keyRange, int workerCount) {
        int total = 0;
        for (int worker = 0; worker < workerCount; worker++) {
            int count = (keyRange - 1 - worker) / workerCount + 1;
            total += (count + 1) / 2;
        }
        return total;
    }

    /** A deterministic random sequence of successful inserts/deletes for a disjoint worker partition.
     * Each worker starts with alternating local slots present and absent. No per-key shared locks
     * or map membership probes occur inside the measured operation loop.
     */
    private static int[] plannedInsertDeleteKeys(int keyRange, int workerIndex, int workerCount,
                                                  long workerOps, long seed) {
        if (workerOps > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("insert-delete worker operation count exceeds array limit");
        }
        int slots = (keyRange - 1 - workerIndex) / workerCount + 1;
        if (slots < 2) throw new IllegalArgumentException("insert-delete requires at least two keys per worker");
        int[] present = new int[slots];
        int[] absent = new int[slots];
        int np = 0, na = 0;
        for (int i = 0; i < slots; i++) {
            int key = workerIndex + i * workerCount;
            if ((i & 1) == 0) present[np++] = key;
            else absent[na++] = key;
        }
        int[] plan = new int[(int) workerOps];
        SplittableRandom random = new SplittableRandom(seed + workerIndex);
        for (int i = 0; i < plan.length; i++) {
            boolean delete = np > 0 && (na == 0 || random.nextBoolean());
            if (delete) {
                int j = random.nextInt(np);
                int key = present[j];
                present[j] = present[--np];
                absent[na++] = key;
                plan[i] = ~key;
            } else {
                int j = random.nextInt(na);
                int key = absent[j];
                absent[j] = absent[--na];
                present[np++] = key;
                plan[i] = key;
            }
        }
        return plan;
    }

    private static void prefillAndValidate(AvlMap<Integer, String> map, int keyRange,
                                           Operation operation, int workerCount) {
        for (int key = 0; key < keyRange; key++) {
            if (operation != Operation.INSERT_DELETE || ((key / workerCount) & 1) == 0) {
                map.insertIntoTree(key, INSERT_VALUE);
            }
        }
        int prefilledSize = map.size();
        int expected = operation == Operation.INSERT_DELETE
                ? insertDeletePrefillSize(keyRange, workerCount) : keyRange;
        if (prefilledSize != expected) {
            throw new IllegalStateException("Prefill size mismatch: expected " + expected + " but was " + prefilledSize);
        }
        AvlTreeValidator.validateTree(map);
    }

    private static void validateFinalSizeBounds(Scenario scenario, long executedOps, int keyRange, int finalSize) {
        int minSize;
        int maxSize;
        if (scenario.operation == Operation.INSERT_DELETE) {
            // Inserts and deletes race; exact final membership is not predetermined.
            // The tree must remain within its fixed key domain.
            minSize = 0;
            maxSize = keyRange;
        } else if (scenario.prefilled) {
            minSize = keyRange;
            maxSize = keyRange;
        } else {
            minSize = 1;
            maxSize = (int) Math.min(executedOps, (long) keyRange);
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
                "BENCHMARK_BENCH scenario=%s iteration=%d threads=%d requestedOps=%d executedOps=%d keyRange=%d prefillSize=%d elapsedNanos=%d elapsedSeconds=%.9f opsPerSecond=%.3f nanosPerOp=%.3f finalSize=%d invariantOk=%s timeout=%s exception=%s",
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
                Boolean.toString(invariantOk),
                Boolean.toString(timeout),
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

    private static int readPositiveIntProperty(String propertyName, int defaultValue, int maxValue) {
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
        if (value <= 0 || value > maxValue) {
            throw new IllegalArgumentException("Property '" + propertyName + "' must be in range 1.." + maxValue + " but was " + value);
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
