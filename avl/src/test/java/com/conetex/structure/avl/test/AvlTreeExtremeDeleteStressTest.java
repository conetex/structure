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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bounded, reproducible stress coverage for extreme-descendant deletion racing with insert and
 * optimistic tree-level lookup. This is intentionally much smaller than the legacy, unbounded
 * concurrency experiments elsewhere in the test tree.
 */
class AvlTreeExtremeDeleteStressTest {

    private static final int WORKERS = 6;
    private static final int OPERATIONS_PER_WORKER = 300;
    private static final int MAX_KEY_EXCLUSIVE = 81;
    private static final long TIMEOUT_SECONDS = 30;
    private static final long[] SEEDS = {0x4D595DF4D0F33173L, 0x1234ABCD5678EF90L};

    @Test
    void boundedSeededInsertExtremeDeleteAndLookupStressPreservesQuiescentTree() throws Exception {
        for (long seed : SEEDS) {
            runSeed(seed);
        }
    }

    private static void runSeed(long seed) throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        map.insertOrReplace(0, "receiver");
        AvlTree.Node<Integer, String> receiver = map.findNodeInTree(0);
        assertNotNull(receiver);
        for (int key = 1; key < 41; key++) {
            map.insertOrReplace(key, "initial-" + key);
        }

        Set<AvlTree.Node<Integer, String>> removedIdentities = Collections.synchronizedSet(
                Collections.newSetFromMap(new IdentityHashMap<>()));
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch ready = new CountDownLatch(WORKERS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(WORKERS);
        ExecutorService executor = Executors.newFixedThreadPool(WORKERS);

        submit(executor, ready, start, done, failures, () -> {
            SplittableRandom random = new SplittableRandom(seed ^ 0x11L);
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                int key = 1 + random.nextInt(MAX_KEY_EXCLUSIVE - 1);
                map.insertOrReplace(key, "insert-a-" + seed + "-" + i);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            SplittableRandom random = new SplittableRandom(seed ^ 0x22L);
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                int key = 1 + random.nextInt(MAX_KEY_EXCLUSIVE - 1);
                map.insertOrReplace(key, "insert-b-" + seed + "-" + i);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                recordRemoval(receiver.deleteSmallestDescendant(), removedIdentities);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                recordRemoval(receiver.deleteLargestDescendant(), removedIdentities);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            SplittableRandom random = new SplittableRandom(seed ^ 0x55L);
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                int key = random.nextInt(MAX_KEY_EXCLUSIVE);
                map.findNodeInTree(key);
                map.findInTree(key);
            }
        });
        submit(executor, ready, start, done, failures, () -> {
            SplittableRandom random = new SplittableRandom(seed ^ 0x66L);
            for (int i = 0; i < OPERATIONS_PER_WORKER; i++) {
                int key = random.nextInt(MAX_KEY_EXCLUSIVE);
                map.findNodeInTree(key);
                map.findInTree(key);
            }
        });

        boolean completed = false;
        boolean terminated;
        try {
            assertTrue(ready.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "workers did not reach the start barrier; seed=" + seed);
            start.countDown();
            completed = done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor, completed ? 5 : 0, TimeUnit.SECONDS);
        }

        assertTrue(completed, "bounded stress run timed out; seed=" + seed);
        assertTrue(terminated, "worker threads did not terminate; seed=" + seed);
        assertTrue(failures.isEmpty(),
                () -> "worker failed for seed=" + seed + ": " + failures.get(0));

        assertSame(receiver, map.findNodeInTree(0),
                "the receiver is never a deletion candidate; seed=" + seed);
        AvlTreeValidator.validateTree(map);
        Set<AvlTree.Node<Integer, String>> reachable =
                Collections.newSetFromMap(new IdentityHashMap<>());
        verifyLiveTree(map.getRoot(), map.rootSentinel, null, null, reachable, seed);
        synchronized (removedIdentities) {
            for (AvlTree.Node<Integer, String> removed : removedIdentities) {
                assertFalse(reachable.contains(removed),
                        "a detached node identity reappeared in the live tree; seed=" + seed);
                assertNull(removed.parent, "removed node retains a parent; seed=" + seed);
                assertNull(removed.left, "removed node retains a left child; seed=" + seed);
                assertNull(removed.right, "removed node retains a right child; seed=" + seed);
            }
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
            Set<AvlTree.Node<Integer, String>> removedIdentities) {
        if (removed == null) {
            return;
        }
        synchronized (removedIdentities) {
            if (!removedIdentities.add(removed)) {
                throw new AssertionError("the same node identity was returned by two deletions: "
                        + removed.key);
            }
        }
        if (removed.parent != null || removed.left != null || removed.right != null) {
            throw new AssertionError("delete returned a node that is not fully detached: " + removed.key);
        }
    }

    private static int verifyLiveTree(
            AvlTree.Node<Integer, String> node,
            AvlTree.Node<Integer, String> expectedParent,
            Integer minimum,
            Integer maximum,
            Set<AvlTree.Node<Integer, String>> visited,
            long seed) {
        if (node == null) {
            return 0;
        }
        assertTrue(visited.add(node), "cycle or duplicate child reference at key " + node.key +
                "; seed=" + seed);
        assertSame(expectedParent, node.parent,
                "parent/child reciprocity failed at key " + node.key + "; seed=" + seed);
        if (minimum != null) {
            assertTrue(node.key > minimum, "BST lower bound failed at key " + node.key + "; seed=" + seed);
        }
        if (maximum != null) {
            assertTrue(node.key < maximum, "BST upper bound failed at key " + node.key + "; seed=" + seed);
        }
        int leftHeight = verifyLiveTree(node.left, node, minimum, node.key, visited, seed);
        int rightHeight = verifyLiveTree(node.right, node, node.key, maximum, visited, seed);
        assertTrue(Math.abs(leftHeight - rightHeight) <= 1,
                "AVL balance failed at key " + node.key + "; seed=" + seed);
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        assertEquals(calculatedHeight, node.height,
                "stored height failed at key " + node.key + "; seed=" + seed);
        return calculatedHeight;
    }
}
