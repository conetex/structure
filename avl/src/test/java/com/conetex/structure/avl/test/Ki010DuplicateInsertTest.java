package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.AvlTree.AbstractNode;
import com.conetex.structure.avl.AvlTree.AbstractTree;
import com.conetex.structure.avl.AvlTree.Node;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic regression test for KI010 duplicate key insertion during
 * deep successor transplantation when the transplanted successor S=60
 * has an inward right child R=62.
 */
public class Ki010DuplicateInsertTest {

    static final class TestTree<K extends Comparable<K>, V> extends AbstractTree<K, V> {
        TestTree() {
            super();
        }
    }

    static final class HookKey implements Comparable<HookKey> {
        final int value;
        private final AtomicReference<Thread> hookedThread;
        private final AtomicBoolean hookActive;
        private final CountDownLatch pausedAt80Latch;
        private final CountDownLatch resumeFrom80Latch;
        private final AtomicInteger compare80Count;
        private final AtomicInteger compare65Count;
        private final AtomicInteger compare62Count;

        HookKey(
                int value,
                AtomicReference<Thread> hookedThread,
                AtomicBoolean hookActive,
                CountDownLatch pausedAt80Latch,
                CountDownLatch resumeFrom80Latch,
                AtomicInteger compare80Count,
                AtomicInteger compare65Count,
                AtomicInteger compare62Count) {
            this.value = value;
            this.hookedThread = hookedThread;
            this.hookActive = hookActive;
            this.pausedAt80Latch = pausedAt80Latch;
            this.resumeFrom80Latch = resumeFrom80Latch;
            this.compare80Count = compare80Count;
            this.compare65Count = compare65Count;
            this.compare62Count = compare62Count;
        }

        @Override
        public int compareTo(HookKey other) {
            if (hookActive.get() && Thread.currentThread() == hookedThread.get()) {
                if (other.value == 80) {
                    int c = compare80Count.incrementAndGet();
                    if (c == 1) {
                        pausedAt80Latch.countDown();
                        try {
                            if (!resumeFrom80Latch.await(10, TimeUnit.SECONDS)) {
                                throw new AssertionError("Timed out waiting for delete(50) to complete");
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new AssertionError("Interrupted while paused at node 80", e);
                        }
                    }
                } else if (other.value == 65) {
                    compare65Count.incrementAndGet();
                } else if (other.value == 62) {
                    compare62Count.incrementAndGet();
                }
            }
            return Integer.compare(this.value, other.value);
        }

        @Override
        public boolean equals(Object obj) {
            return (obj instanceof HookKey other) && this.value == other.value;
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(this.value);
        }

        @Override
        public String toString() {
            return String.valueOf(this.value);
        }
    }

    static final class TraversalDiagnostics {
        final IdentityHashMap<Node<HookKey, Integer>, Boolean> visitedNodes = new IdentityHashMap<>();
        final List<Integer> inOrderKeys = new ArrayList<>();
        final List<Node<HookKey, Integer>> nodesWithKey60 = new ArrayList<>();
        final Map<Integer, List<Node<HookKey, Integer>>> nodesByKey = new HashMap<>();
        final List<String> cycleErrors = new ArrayList<>();
        final List<String> parentErrors = new ArrayList<>();
        final List<String> duplicateKeyErrors = new ArrayList<>();
        final List<String> bstOrderErrors = new ArrayList<>();
        int computedHeight = 0;
    }

    @Test
    void concurrentInsertDuringDeepSuccessorTransplantWithInwardChildMustNotCreateDuplicateKey() throws Exception {
        AtomicReference<Thread> hookedThread = new AtomicReference<>();
        AtomicBoolean hookActive = new AtomicBoolean(false);
        CountDownLatch pausedAt80Latch = new CountDownLatch(1);
        CountDownLatch resumeFrom80Latch = new CountDownLatch(1);
        AtomicInteger compare80Count = new AtomicInteger(0);
        AtomicInteger compare65Count = new AtomicInteger(0);
        AtomicInteger compare62Count = new AtomicInteger(0);

        TestTree<HookKey, Integer> tree = new TestTree<>();

        // Level-order insertion builds a strictly balanced AVL tree with zero rotations:
        //                     50 (h=5)
        //              /                    \
        //         20 (h=3)                  80 (h=4)
        //         /      \                 /        \
        //     10(h=2)   30(h=2)        65(h=3)      90(h=3)
        //      /         /             /     \       /    \
        //   5(h=1)    25(h=1)      60(h=2) 70(h=2) 85(h=2) 95(h=1)
        //                             \       \      /
        //                           62(h=1) 75(h=1) 82(h=1)
        int[] initialKeys = {
                50,
                20, 80,
                10, 30, 65, 90,
                5, 25, 60, 70, 85, 95,
                62, 75, 82
        };
        for (int k : initialKeys) {
            HookKey hk = new HookKey(
                    k, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                    compare80Count, compare65Count, compare62Count);
            tree.insertOrReplace(hk, () -> k);
        }

        // Verify initial AVL-valid topology before starting concurrent operations
        assertAvlAndBstValid(tree);

        HookKey key50 = new HookKey(
                50, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                compare80Count, compare65Count, compare62Count);
        HookKey key60 = new HookKey(
                60, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                compare80Count, compare65Count, compare62Count);
        HookKey key62 = new HookKey(
                62, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                compare80Count, compare65Count, compare62Count);
        HookKey key65 = new HookKey(
                65, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                compare80Count, compare65Count, compare62Count);
        HookKey key80 = new HookKey(
                80, hookedThread, hookActive, pausedAt80Latch, resumeFrom80Latch,
                compare80Count, compare65Count, compare62Count);

        Node<HookKey, Integer> originalNode50 = tree.findNodeInTree(key50);
        Node<HookKey, Integer> originalNode60 = tree.findNodeInTree(key60);
        Node<HookKey, Integer> node62 = tree.findNodeInTree(key62);
        Node<HookKey, Integer> node65 = tree.findNodeInTree(key65);
        Node<HookKey, Integer> node80 = tree.findNodeInTree(key80);

        assertNotNull(originalNode50);
        assertNotNull(originalNode60);
        assertNotNull(node62);
        assertNotNull(node65);
        assertNotNull(node80);

        assertSame(originalNode50, tree.getRoot());
        assertSame(node80, originalNode50.right);
        assertSame(node65, node80.left);
        assertSame(originalNode60, node65.left);
        assertSame(node62, originalNode60.right);
        assertEquals(3, originalNode50.left.height);
        assertEquals(4, originalNode50.right.height);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> insertFuture = executor.submit(() -> {
                hookedThread.set(Thread.currentThread());
                hookActive.set(true);
                try {
                    tree.insertOrUpdate(key60, () -> 600, existing -> existing + 1);
                } finally {
                    hookActive.set(false);
                }
            });

            // 1. Wait until insert(60) has stepped from 50 to 80 and paused inside compareTo(80)
            assertTrue(pausedAt80Latch.await(10, TimeUnit.SECONDS),
                    "Insert thread did not pause at node 80");

            // 2. Execute delete(50) on the main thread, transplanting successor 60 to the root
            //    and attaching inward child 62 at 65.left while recording 65.removedLeft = 60.
            Node<HookKey, Integer> deleted50 = tree.delete(key50);
            assertSame(originalNode50, deleted50);
            assertSame(originalNode60, tree.getRoot(), "Original node 60 must replace 50 at root");
            assertSame(node62, node65.left, "Inward child 62 must be transplanted to 65.left");
            assertSame(originalNode60, node65.removedLeft, "65.removedLeft must reference original node 60");

            // 3. Release insert(60) from node 80
            resumeFrom80Latch.countDown();
            insertFuture.get(10, TimeUnit.SECONDS);
        } finally {
            resumeFrom80Latch.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        // Verify that the critical recovery path at 80 (followed by descent 80 -> 65 -> 62) occurred
        assertTrue(compare80Count.get() >= 2,
                "Expected insert(60) to re-compare at node 80 after recovery, but compare80Count=" + compare80Count.get());
        assertTrue(compare65Count.get() >= 1,
                "Expected insert(60) to descend through node 65 after recovering at 80");
        assertTrue(compare62Count.get() >= 1,
                "Expected insert(60) to descend into replacingChild 62 after passing 65");

        // Phase 1: Traverse the entire reachable tree from RootSentinel without stopping at the first BST violation
        TraversalDiagnostics diag = collectReachableTree(tree);
        String diagnosticReport = formatDiagnostics(tree, originalNode60, diag);
        System.out.println(diagnosticReport);

        // Phase 2: Assert structural invariants in order (duplicate / key-60 checks BEFORE BST ordering)
        assertTrue(diag.cycleErrors.isEmpty(),
                "Cycle or DAG sharing detected:\n" + diagnosticReport);

        assertEquals(1, diag.nodesWithKey60.size(),
                "Duplicate Node(60) detected in reachable tree!\n" + diagnosticReport);

        assertTrue(diag.visitedNodes.containsKey(originalNode60),
                "Original Node(60) is no longer reachable!\n" + diagnosticReport);

        assertSame(originalNode60, diag.nodesWithKey60.get(0),
                "Surviving key 60 must retain its original Node identity!\n" + diagnosticReport);

        assertTrue(diag.duplicateKeyErrors.isEmpty(),
                "Distinct reachable nodes share the same key:\n" + diagnosticReport);

        assertTrue(diag.parentErrors.isEmpty(),
                "Reciprocal parent-child link violation:\n" + diagnosticReport);

        assertTrue(diag.bstOrderErrors.isEmpty(),
                "Strict BST ordering violation:\n" + diagnosticReport);

        assertSame(originalNode60, tree.findNodeInTree(key60),
                "findNodeInTree(60) must return original node 60");
        assertEquals(15, diag.inOrderKeys.size(),
                "Tree must contain exactly 15 live keys after deleting 50");
        assertEquals(61, originalNode60.value(),
                "insertOrUpdate(60) must update originalNode60's value from 60 to 61");
    }

    private static void assertAvlAndBstValid(TestTree<HookKey, Integer> tree) {
        TraversalDiagnostics diag = collectReachableTree(tree);
        assertTrue(diag.cycleErrors.isEmpty(), () -> "Initial cycle errors: " + diag.cycleErrors);
        assertTrue(diag.parentErrors.isEmpty(), () -> "Initial parent errors: " + diag.parentErrors);
        assertTrue(diag.duplicateKeyErrors.isEmpty(), () -> "Initial duplicate keys: " + diag.duplicateKeyErrors);
        assertTrue(diag.bstOrderErrors.isEmpty(), () -> "Initial BST errors: " + diag.bstOrderErrors);
        assertEquals(5, diag.computedHeight);
        assertEquals(16, diag.inOrderKeys.size());
    }

    private static TraversalDiagnostics collectReachableTree(TestTree<HookKey, Integer> tree) {
        TraversalDiagnostics diag = new TraversalDiagnostics();
        diag.computedHeight = collectSubtree(
                tree.rootSentinel, tree.getRoot(),
                Integer.MIN_VALUE, Integer.MAX_VALUE,
                diag);
        return diag;
    }

    private static int collectSubtree(
            AbstractNode<HookKey, Integer> expectedParent,
            Node<HookKey, Integer> current,
            int minKey,
            int maxKey,
            TraversalDiagnostics diag) {
        if (current == null) {
            return 0;
        }
        if (diag.visitedNodes.put(current, Boolean.TRUE) != null) {
            diag.cycleErrors.add("Cycle or shared DAG reference at " + describeNode(current));
            return 0;
        }
        if (current.parent != expectedParent) {
            diag.parentErrors.add("Parent mismatch at " + describeNode(current)
                    + ": expectedParent=" + describeAbstractNode(expectedParent)
                    + ", actualParent=" + describeAbstractNode(current.parent));
        }

        int k = current.key.value;
        int lh = collectSubtree(current, current.left, minKey, k - 1, diag);

        diag.inOrderKeys.add(k);
        if (k == 60) {
            diag.nodesWithKey60.add(current);
        }
        List<Node<HookKey, Integer>> listForKey =
                diag.nodesByKey.computeIfAbsent(k, ignored -> new ArrayList<>());
        listForKey.add(current);
        if (listForKey.size() > 1) {
            diag.duplicateKeyErrors.add("Duplicate key " + k + " on distinct nodes: "
                    + describeNode(listForKey.get(0)) + " and " + describeNode(current));
        }
        if (k < minKey || k > maxKey) {
            diag.bstOrderErrors.add("BST ordering violation at " + describeNode(current)
                    + " (expected key within [" + minKey + ", " + maxKey + "])");
        }

        int rh = collectSubtree(current, current.right, k + 1, maxKey, diag);
        return Math.max(lh, rh) + 1;
    }

    private static String formatDiagnostics(
            TestTree<HookKey, Integer> tree,
            Node<HookKey, Integer> originalNode60,
            TraversalDiagnostics diag) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== KI010 DUPLICATE INSERTION DIAGNOSTICS ===\n");
        sb.append("Reachable node count         : ").append(diag.visitedNodes.size()).append('\n');
        sb.append("In-order reachable keys      : ").append(diag.inOrderKeys).append('\n');
        sb.append("Reachable nodes with key 60  : ").append(diag.nodesWithKey60.size()).append('\n');
        sb.append("Original Node(60) identity   : ").append(describeNode(originalNode60)).append('\n');
        for (int i = 0; i < diag.nodesWithKey60.size(); i++) {
            Node<HookKey, Integer> n = diag.nodesWithKey60.get(i);
            String role = (n == originalNode60) ? "ORIGINAL" : "DUPLICATE";
            sb.append("  Node(60) #").append(i + 1).append(" [").append(role).append("] : ")
                    .append(describeNode(n)).append('\n');
        }
        if (!diag.duplicateKeyErrors.isEmpty()) {
            sb.append("Duplicate key errors         : ").append(diag.duplicateKeyErrors).append('\n');
        }
        if (!diag.bstOrderErrors.isEmpty()) {
            sb.append("BST ordering errors          : ").append(diag.bstOrderErrors).append('\n');
        }
        if (!diag.parentErrors.isEmpty()) {
            sb.append("Parent-child link errors     : ").append(diag.parentErrors).append('\n');
        }
        sb.append("=============================================");
        return sb.toString();
    }

    private static String describeNode(Node<HookKey, Integer> node) {
        if (node == null) {
            return "null";
        }
        return String.format(
                "Node@%s(key=%s, val=%s, h=%d, parent=%s, left=%s, right=%s)",
                Integer.toHexString(System.identityHashCode(node)),
                node.key,
                node.value(),
                node.height,
                describeAbstractNode(node.parent),
                node.left == null ? "null" : String.valueOf(node.left.key),
                node.right == null ? "null" : String.valueOf(node.right.key));
    }

    private static String describeAbstractNode(AbstractNode<HookKey, Integer> node) {
        if (node == null) {
            return "null";
        }
        if (node instanceof AvlTree.RootSentinel<?, ?>) {
            return "RootSentinel@" + Integer.toHexString(System.identityHashCode(node));
        }
        return String.valueOf(node.key());
    }
}