package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bounded, time-based stress coverage for extreme-descendant deletion racing with insert and
 * optimistic tree-level lookup.
 *
 * <p>Phase 1 (sequential): keys {@code 0..40} are inserted and the receiver is selected (root
 * sentinel or the root after prefill). Phase 2 (parallel): all workers start at one barrier and run until a shared deadline, so inserts,
 * smallest/largest deletions and lookups overlap for the whole run instead of finishing after a few
 * hundred operations. The run length per seed is configurable with
 * {@code -Davl.extremeDeleteStress.millis=<ms>} (default {@value #DEFAULT_RUN_MILLIS}).</p>
 *
 * <p>The test asserts that real overlap happened: inserts and both delete directions must have
 * committed operations, and successful deletions must have been observed while insert workers were
 * active. Key choice is seeded; thread scheduling is not. Deterministic insert/delete interleavings
 * are covered by {@link AvlTreeExtremeDeleteInterleavingsTest}.</p>
 */
class AvlTreeExtremeDeleteStressTest {

    private static final int INSERT_WORKERS = 2;
    private static final int LOOKUP_WORKERS = 2;
    private static final int WORKERS = INSERT_WORKERS + 2 + LOOKUP_WORKERS;
    private static final int MAX_KEY_EXCLUSIVE = 81;
    private static final long DEFAULT_RUN_MILLIS = 1_500;
    private static final long RUN_MILLIS =
            Long.getLong("avl.extremeDeleteStress.millis", DEFAULT_RUN_MILLIS);
    private static final long TIMEOUT_SECONDS = 30 + TimeUnit.MILLISECONDS.toSeconds(RUN_MILLIS);
    private static final long[] SEEDS = {0x4D595DF4D0F33173L, 0x1234ABCD5678EF90L};
    private static final int MAX_TRACKED_REMOVALS = 200_000;

    /**
     * Deque scenario: the root sentinel is the receiver, so every live node is a deletion
     * candidate (global minimum / maximum).
     */
    @Test
    void sentinelReceiverInsertExtremeDeleteAndLookupStressPreservesQuiescentTree() throws Exception {
        for (long seed : SEEDS) {
            runSeed(seed, true);
        }
    }

    /**
     * Nested-receiver scenario: the root after prefill is the receiver. Concurrent rotations move
     * it and change its subtree, which exercises the ancestry validation of the delete commit.
     */
    @Test
    void nestedReceiverInsertExtremeDeleteAndLookupStressPreservesQuiescentTree() throws Exception {
        for (long seed : SEEDS) {
            runSeed(seed, false);
        }
    }

    private static void runSeed(long seed, boolean sentinelReceiver) throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key = 0; key < 41; key++) {
            map.insertOrReplace(key, "initial-" + key);
        }
        // Note: key 0 is the minimum and therefore a leaf after prefill; it must not be used as
        // receiver, because it has no strict descendants and every deletion would return null.
        AvlTree.Node<Integer, String> receiver = sentinelReceiver ? map.rootSentinel : map.getRoot();
        assertNotNull(receiver);
        String scenario = (sentinelReceiver ? "sentinel" : "nested(key=" + receiver.key + ")")
                + ", seed=" + seed;
        Set<AvlTree.Node<Integer, String>> removedIdentities = Collections.synchronizedSet(
                Collections.newSetFromMap(new IdentityHashMap<>()));
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        Counters counters = new Counters();
        CountDownLatch ready = new CountDownLatch(WORKERS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(WORKERS);
        // Written before start.countDown(); the latch publishes it to all workers.
        long[] deadline = new long[1];
        ExecutorService executor = Executors.newFixedThreadPool(WORKERS);

        // Insert workers count as active from the start barrier until they pass the deadline.
        counters.activeInserters.set(INSERT_WORKERS);
        for (int worker = 0; worker < INSERT_WORKERS; worker++) {
            long workerSeed = seed ^ (0x11L * (worker + 1));
            String prefix = "insert-" + worker + "-" + seed + "-";
            submit(executor, ready, start, done, failures, () -> {
                try {
                    SplittableRandom random = new SplittableRandom(workerSeed);
                    long i = 0;
                    while (System.nanoTime() < deadline[0]) {
                        int key = 1 + random.nextInt(MAX_KEY_EXCLUSIVE - 1);
                        map.insertOrReplace(key, prefix + i++);
                        counters.inserts.incrementAndGet();
                    }
                } finally {
                    counters.activeInserters.decrementAndGet();
                }
            });
        }
        submit(executor, ready, start, done, failures, () -> {
            while (System.nanoTime() < deadline[0]) {
                recordRemoval(receiver.deleteSmallestDescendant(), removedIdentities,
                        counters, counters.smallestDeletes);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            while (System.nanoTime() < deadline[0]) {
                recordRemoval(receiver.deleteLargestDescendant(), removedIdentities,
                        counters, counters.largestDeletes);
            }
        });
        for (int worker = 0; worker < LOOKUP_WORKERS; worker++) {
            long workerSeed = seed ^ (0x55L * (worker + 1));
            submit(executor, ready, start, done, failures, () -> {
                SplittableRandom random = new SplittableRandom(workerSeed);
                while (System.nanoTime() < deadline[0]) {
                    int key = random.nextInt(MAX_KEY_EXCLUSIVE);
                    map.findNodeInTree(key);
                    map.findInTree(key);
                    counters.lookups.incrementAndGet();
                }
            });
        }

        boolean completed = false;
        boolean terminated;
        try {
            assertTrue(ready.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "workers did not reach the start barrier; " + scenario);
            deadline[0] = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(RUN_MILLIS);
            start.countDown();
            completed = done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor, completed ? 5 : 0, TimeUnit.SECONDS);
        }

        assertTrue(completed, "time-bounded stress run did not finish; " + scenario + ", " + counters);
        assertTrue(terminated, "worker threads did not terminate; " + scenario);
        assertTrue(failures.isEmpty(),
                () -> "worker failed for " + scenario + ": " + failures.get(0));

        // Overlap evidence: phase 2 did not degenerate into a sequential or no-op run.
        assertTrue(counters.inserts.get() > 0, "no insert committed; " + scenario + ", " + counters);
        assertTrue(counters.smallestDeletes.get() > 0,
                "no smallest deletion committed; " + scenario + ", " + counters);
        assertTrue(counters.largestDeletes.get() > 0,
                "no largest deletion committed; " + scenario + ", " + counters);
        assertTrue(counters.deletesWhileInserting.get() > 0,
                "no deletion committed while insert workers were active; " + scenario + ", " + counters);

        if (!sentinelReceiver) {
            assertSame(receiver, map.findNodeInTree(receiver.key),
                    "the receiver is never its own deletion candidate; " + scenario);
        }
        AvlTreeValidator.validateTree(map);
        Set<AvlTree.Node<Integer, String>> reachable =
                Collections.newSetFromMap(new IdentityHashMap<>());
        verifyLiveTree(map.getRoot(), map.rootSentinel, null, null, reachable, scenario);
        synchronized (removedIdentities) {
            for (AvlTree.Node<Integer, String> removed : removedIdentities) {
                assertFalse(reachable.contains(removed),
                        "a detached node identity reappeared in the live tree; " + scenario);
                assertNull(removed.parent, "removed node retains a parent; " + scenario);
                assertNull(removed.left, "removed node retains a left child; " + scenario);
                assertNull(removed.right, "removed node retains a right child; " + scenario);
            }
        }
        System.out.println("AvlTreeExtremeDeleteStressTest " + scenario + " runMillis=" + RUN_MILLIS
                + " " + counters);
    }

    private static final class Counters {
        final AtomicInteger activeInserters = new AtomicInteger();
        final AtomicLong inserts = new AtomicLong();
        final AtomicLong smallestDeletes = new AtomicLong();
        final AtomicLong largestDeletes = new AtomicLong();
        final AtomicLong emptyDeletes = new AtomicLong();
        final AtomicLong deletesWhileInserting = new AtomicLong();
        final AtomicLong lookups = new AtomicLong();

        @Override
        public String toString() {
            return "inserts=" + inserts + ", smallestDeletes=" + smallestDeletes
                    + ", largestDeletes=" + largestDeletes + ", emptyDeletes=" + emptyDeletes
                    + ", deletesWhileInserting=" + deletesWhileInserting + ", lookups=" + lookups;
        }
    }

    private static void submit(
            ExecutorService executor,
            CountDownLatch ready,
            CountDownLatch start,
            CountDownLatch done,
            List<Throwable> failures,
            Runnable work) {
        executor.submit(() -> {
            ready.countDown();
            try {
                if (!start.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    throw new AssertionError("start barrier timed out");
                }
                work.run();
            } catch (Throwable failure) {
                failures.add(failure);
            } finally {
                done.countDown();
            }
        });
    }

    private static void recordRemoval(
            AvlTree.Node<Integer, String> removed,
            Set<AvlTree.Node<Integer, String>> removedIdentities,
            Counters counters,
            AtomicLong directionCounter) {
        if (removed == null) {
            counters.emptyDeletes.incrementAndGet();
            return;
        }
        directionCounter.incrementAndGet();
        if (counters.activeInserters.get() > 0) {
            counters.deletesWhileInserting.incrementAndGet();
        }
        if (removed.parent != null || removed.left != null || removed.right != null) {
            throw new AssertionError("delete returned a node that is not fully detached: " + removed.key);
        }
        synchronized (removedIdentities) {
            // Bounded memory: identity tracking (duplicate-return / reappearance checks) covers
            // the first MAX_TRACKED_REMOVALS removals; all removals are counted.
            if (removedIdentities.size() >= MAX_TRACKED_REMOVALS) {
                return;
            }
            if (!removedIdentities.add(removed)) {
                throw new AssertionError("the same node identity was returned by two deletions: "
                        + removed.key);
            }
        }
    }

    private static int verifyLiveTree(
            AvlTree.Node<Integer, String> node,
            AvlTree.Node<Integer, String> expectedParent,
            Integer minimum,
            Integer maximum,
            Set<AvlTree.Node<Integer, String>> visited,
            String scenario) {
        if (node == null) {
            return 0;
        }
        assertTrue(visited.add(node), "cycle or duplicate child reference at key " + node.key +
                "; " + scenario);
        assertSame(expectedParent, node.parent,
                "parent/child reciprocity failed at key " + node.key + "; " + scenario);
        if (minimum != null) {
            assertTrue(node.key > minimum, "BST lower bound failed at key " + node.key + "; " + scenario);
        }
        if (maximum != null) {
            assertTrue(node.key < maximum, "BST upper bound failed at key " + node.key + "; " + scenario);
        }
        int leftHeight = verifyLiveTree(node.left, node, minimum, node.key, visited, scenario);
        int rightHeight = verifyLiveTree(node.right, node, node.key, maximum, visited, scenario);
        assertTrue(Math.abs(leftHeight - rightHeight) <= 1,
                "AVL balance failed at key " + node.key + "; " + scenario);
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        assertEquals(calculatedHeight, node.height,
                "stored height failed at key " + node.key + "; " + scenario);
        return calculatedHeight;
    }
}
