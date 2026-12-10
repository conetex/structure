package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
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
class AvlTreeMixedOperationsStressTest {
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

    private static String roundValue(int key) {
        return "replacement-" + key;
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "start barrier timed out");
    }
}
