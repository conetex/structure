package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.HashSet;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bounded and reproducible mixed insert/delete/lookup stress.
 * Each writer owns a disjoint key range, so final membership is deterministic
 * regardless of scheduling. Readers deliberately inspect keys being modified.
 */
public class AvlTreeMixedOperationsStressTest {
    private static final int WRITERS = 4;
    private static final int KEYS_PER_WRITER = 32;
    private static final int ROUNDS = 256;
    private static final long TIMEOUT_SECONDS = 20;

    @Test
    void mixedWritersAndReadersPreserveExactKeysAndAvlInvariants() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        // An existing tree ensures deletes, inserts and lookups all encounter
        // structural changes rather than just independent empty-tree inserts.
        for (int key = 0; key < WRITERS * KEYS_PER_WRITER; key++) {
            map.insertOrReplace(key, "initial-" + key);
        }

        CountDownLatch ready = new CountDownLatch(WRITERS + 2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread[] workers = new Thread[WRITERS + 2];

        for (int lane = 0; lane < WRITERS; lane++) {
            final int owner = lane;
            workers[lane] = new Thread(() -> {
                ready.countDown();
                try {
                    await(start);
                    for (int round = 0; round < ROUNDS; round++) {
                        // Fixed odd stride traverses all 32 keys, regardless
                        // of JVM, platform, timing, or thread interleaving.
                        int offset = (round * 13 + owner * 7) % KEYS_PER_WRITER;
                        int key = owner * KEYS_PER_WRITER + offset;
                        if (((round / KEYS_PER_WRITER) & 1) == 0) {
                            AvlTree.Node<Integer, String> removed = map.delete(key);
                            if(removed == null){
                                System.out.println("hi! i am node '" + map.get(key) + "'. why am i not deleted?");
                            }
                            assertNotNull(removed, "writer must remove its own present key " + key);
                        } else {
                            map.insertOrReplace(key, () -> "round-" + roundValue(key));
                        }
                        map.findNodeInTree(owner * KEYS_PER_WRITER
                                + ((offset + 1) % KEYS_PER_WRITER));
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                }
            }, "mixed-writer-" + lane);
        }
        for (int reader = 0; reader < 2; reader++) {
            final int readerId = reader;
            workers[WRITERS + reader] = new Thread(() -> {
                ready.countDown();
                try {
                    await(start);
                    for (int round = 0; round < ROUNDS * 3; round++) {
                        int key = (round * 29 + readerId * 17)
                                % (WRITERS * KEYS_PER_WRITER);
                        map.findNodeInTree(key);
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                }
            }, "mixed-reader-" + reader);
        }

        try {
            for (Thread worker : workers) worker.start();
            await(ready);
            start.countDown();
            for (Thread worker : workers) {
                worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
                assertFalse(worker.isAlive(), "worker did not terminate: " + worker.getName());
            }
            Throwable operationFailure = failure.get();
            if (operationFailure != null) {
                // The validator traverses mutable structure without taking a
                // consistent snapshot. Run it only after all workers terminate.
                // Keep the original failure primary; validation is diagnostic.
                try {
                    AvlTreeValidator.validateTree(map);
                    System.err.println("Post-failure validateTree: PASSED");
                } catch (Throwable validationFailure) {
                    operationFailure.addSuppressed(validationFailure);
                    System.err.println("Post-failure validateTree: FAILED");
                    validationFailure.printStackTrace(System.err);
                }
                throw new AssertionError("Concurrent operation failed; post-failure tree validation completed", operationFailure);
            }

            Set<Integer> expected = new HashSet<>();
            for (int key = 0; key < WRITERS * KEYS_PER_WRITER; key++) expected.add(key);
            // Eight complete 32-key sweeps alternate deletion and reinsertion.
            // All initially present keys must therefore be present again.
            assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
        } finally {
            start.countDown();
            for (Thread worker : workers) {
                if (worker.isAlive()) worker.interrupt();
            }
            for (Thread worker : workers) worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }



    /**
     * Reproduces the parallel-create-delete benchmark workload outside run.ps1:
     * same half-prefill, disjoint congruence-class partitions, per-worker seeded
     * random plan, and 50/50 insert/delete decisions subject to membership.
     * The default values mirror parallel-create-delete.properties.
     * Override -Davl.mixedRepro.operations=100000 for a short diagnostic run.
     */
    @Test
    public void benchmarkEquivalentInsertDeleteReportsFirstFalseNegative() throws Exception {
        final int threads = 16;
        final int keyRange = 200_000;
        final long totalOps = Long.getLong("avl.mixedRepro.operations", 16_000_000L);
        final long seed = 12345L;
        assertTrue(totalOps > 0 && totalOps <= 16_000_000L, "invalid diagnostic operations");

        AvlMap<Integer, String> map = new AvlMap<>();
        boolean[] expected = new boolean[keyRange];
        for (int key = 0; key < keyRange; key++) {
            if (((key / threads) & 1) == 0) {
                map.insertIntoTree(key, "v0");
                expected[key] = true;
            }
        }
        int[][] plans = new int[threads][];
        for (int worker = 0; worker < threads; worker++) {
            long workerOps = totalOps / threads + (worker < totalOps % threads ? 1 : 0);
            plans[worker] = benchmarkPlan(keyRange, worker, threads, workerOps, seed, expected);
        }
        // The plan is complete before any worker starts; each key belongs to one worker.
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicInteger completed = new AtomicInteger();
        Thread[] workers = new Thread[threads];
        for (int lane = 0; lane < threads; lane++) {
            final int owner = lane;
            workers[lane] = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    int[] plan = plans[owner];
                    for (int i = 0; i < plan.length && failure.get() == null; i++) {
                        int encoded = plan[i];
                        if (encoded >= 0) {
                            map.insertIntoTree(encoded, "v0");
                        } else {
                            int key = ~encoded;
                            if (map.remove(key) == null) {
                                String after = map.get(key);
                                throw new AssertionError("BENCHMARK_REPRO_DELETE_MISS worker=" + owner
                                        + " opIndex=" + i + " key=" + key
                                        + " immediateGet=" + after);
                            }
                        }
                    }
                    completed.incrementAndGet();
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                }
            }, "benchmark-repro-" + lane);
        }
        for (Thread t : workers) t.start();
        assertTrue(ready.await(30, TimeUnit.SECONDS), "workers did not become ready");
        start.countDown();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(180);
        for (Thread t : workers) {
            long remaining = deadline - System.nanoTime();
            if (remaining > 0) t.join(TimeUnit.NANOSECONDS.toMillis(remaining) + 1);
        }
        for (Thread t : workers) {
            if (t.isAlive()) t.interrupt();
        }
        for (Thread t : workers) t.join(1_000);
        for (Thread t : workers) {
            assertFalse(t.isAlive(), "worker did not terminate: " + t.getName());
        }
        Throwable error = failure.get();
        if (error != null) {
            // Only inspect the tree after workers have stopped, never concurrently.
            try {
                AvlTreeValidator.validateTree(map);
            } catch (Throwable validationError) {
                error.addSuppressed(validationError);
            }
            throw new AssertionError("Benchmark-equivalent mixed workload failed", error);
        }
        for (Thread t : workers) assertFalse(t.isAlive(), "worker did not terminate: " + t.getName());
        assertEquals(threads, completed.get());
        Set<Integer> expectedKeys = new HashSet<>();
        for (int key = 0; key < expected.length; key++) {
            if (expected[key]) expectedKeys.add(key);
        }
        assertEquals(expectedKeys.size(), AvlTreeValidator.validateStrict(map, expectedKeys));
    }

    /** Same random key-plan construction as the benchmark's insert-delete worker. */
    private static int[] benchmarkPlan(int keyRange, int workerIndex, int workerCount,
                                       long workerOps, long seed, boolean[] expected) {
        assertTrue(workerOps <= Integer.MAX_VALUE);
        int slots = (keyRange - 1 - workerIndex) / workerCount + 1;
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
                expected[key] = false;
            } else {
                int j = random.nextInt(na);
                int key = absent[j];
                absent[j] = absent[--na];
                present[np++] = key;
                plan[i] = key;
                expected[key] = true;
            }
        }
        return plan;
    }

    private static String roundValue(int key) {
        return "replacement-" + key;
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "start barrier timed out");
    }
}
