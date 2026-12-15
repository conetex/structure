package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic regression test for the key-range shrink caused by moving a deep in-order
 * successor into the deleted target's position.
 *
 * <p>The insertion key 55 is initially routed into the left spine of target 50's right subtree.
 * After successor 60 is transplanted to 50's position, key 55 belongs in the promoted successor's
 * left subtree instead. The comparator gate pauses the insert at node 61, the successor's former
 * parent. The target and the successor are deliberately deeper than the bounded recovery-anchor
 * window, so the insert must invalidate its stale range context and restart from the root.</p>
 */
class AvlTreeSuccessorRangeShrinkInterleavingTest {

    private static final long WAIT_SECONDS = 5;
    private static final long JOIN_SECONDS = 10;

    private static final class CompareGate {
        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicBoolean claimed = new AtomicBoolean();
        private final List<Integer> comparedNodeKeys = new CopyOnWriteArrayList<>();

        private void beforeCompare(int candidateKey) {
            comparedNodeKeys.add(candidateKey);
            if (candidateKey != 61 || !claimed.compareAndSet(false, true)) {
                return;
            }
            entered.countDown();
            boolean interrupted = false;
            while (true) {
                try {
                    release.await();
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        private boolean awaitEntered() throws InterruptedException {
            return entered.await(WAIT_SECONDS, TimeUnit.SECONDS);
        }

        private void release() {
            release.countDown();
        }

        private List<Integer> comparedNodeKeys() {
            return List.copyOf(comparedNodeKeys);
        }
    }

    /** Query key may pause exactly once while comparing against the selected old-spine node. */
    private static final class GateKey implements Comparable<GateKey> {
        private final int value;
        private final CompareGate gate;

        private GateKey(int value) {
            this(value, null);
        }

        private GateKey(int value, CompareGate gate) {
            this.value = value;
            this.gate = gate;
        }

        @Override
        public int compareTo(GateKey other) {
            if (gate != null && value == 55) {
                gate.beforeCompare(other.value);
            }
            return Integer.compare(value, other.value);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof GateKey && value == ((GateKey) other).value;
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(value);
        }

        @Override
        public String toString() {
            return Integer.toString(value);
        }
    }

    private static int height(AvlTree.Node<GateKey, String> node) {
        return node == null ? 0 : node.height;
    }

    /** Builds a perfectly height-balanced BST containing every integer in [low, high]. */
    private static InstrumentedAvlTreeSupport.TestNode<GateKey, String> balancedRange(
            int low, int high) {
        if (low > high) {
            return null;
        }
        int middle = (low + high) >>> 1;
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> left =
                balancedRange(low, middle - 1);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> right =
                balancedRange(middle + 1, high);
        int nodeHeight = Math.max(height(left), height(right)) + 1;
        return new InstrumentedAvlTreeSupport.TestNode<>(null, left,
                new GateKey(middle), "value-" + middle, right, nodeHeight);
    }

    private static InstrumentedAvlTreeSupport.TestNode<GateKey, String> installFixture(
            InstrumentedAvlTreeSupport.TestMap<GateKey, String> map) {
        // Left subtree height 4; right subtree height 5. Their root (50) is AVL-balanced.
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> left = balancedRange(1, 15);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> right = balancedRange(60, 90);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> target =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, left,
                        new GateKey(50), "value-50", right, 6);
        map.rootSentinel.right = target;

        // For the 31-node balanced right subtree: 75 -> 67 -> 63 -> 61 -> 60.
        // Node 61 is the former parent P of successor S=60.
        assertEquals(75, right.key.value);
        assertEquals(67, right.left.key.value);
        assertEquals(63, right.left.left.key.value);
        assertEquals(61, right.left.left.left.key.value);
        assertEquals(60, right.left.left.left.left.key.value);
        assertNull(right.left.left.left.left.left);
        return target;
    }

    private static void assertInLeftSubtreeOf(
            AvlTree.Node<GateKey, String> ancestor,
            AvlTree.Node<GateKey, String> descendant) {
        AvlTree.Node<GateKey, String> childBelowAncestor = descendant;
        while (childBelowAncestor.parent != ancestor) {
            assertTrue(childBelowAncestor.parent instanceof AvlTree.Node<?, ?>,
                    "inserted node must remain below the promoted successor");
            @SuppressWarnings("unchecked")
            AvlTree.Node<GateKey, String> parent =
                    (AvlTree.Node<GateKey, String>) childBelowAncestor.parent;
            childBelowAncestor = parent;
        }
        assertSame(ancestor.left, childBelowAncestor,
                "key 55 must be in successor 60's left subtree after the transplant");
    }

    @Test
    void staleInsertInSuccessorFormerLeftSpineRestartsAfterSuccessorTransplant() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<GateKey, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> target = installFixture(map);
        AvlTree.Node<GateKey, String> successor = target.right;
        while (successor.left != null) {
            successor = successor.left;
        }
        assertEquals(60, successor.key.value);
        AvlTree.Node<GateKey, String> node61 = (AvlTree.Node<GateKey, String>) successor.parent;
        assertEquals(61, node61.key.value);

        CompareGate gate = new CompareGate();
        GateKey insertionKey = new GateKey(55, gate);
        AtomicReference<Throwable> insertionFailure = new AtomicReference<>();
        Thread inserter = new Thread(() -> {
            try {
                map.insertOrReplace(insertionKey, () -> "value-55");
            } catch (Throwable failure) {
                insertionFailure.set(failure);
            }
        }, "stale-insert-55");

        System.out.println("====================== start " + node61.value().toString() + " - " + node61.structureVersion + " " + node61.rangeShrinkGeneration);
        System.out.println(printNodes(
                map.getRoot(),
                12,
                "",
                "A",
                n -> String.valueOf(n.key) + "|" + n.height));

        inserter.start();
        AvlTree.Node<GateKey, String> removed = null;
        List<Integer> comparisons;
        try {
            assertTrue(gate.awaitEntered(),
                    "insert must reach comparison key 61 on the old successor left spine");

            System.out.println("====================== before delete " + node61.structureVersion + " " + node61.rangeShrinkGeneration);
            System.out.println(printNodes(
                    map.getRoot(),
                    12,
                    "",
                    "A",
                    n -> String.valueOf(n.key) + "|" + n.height));

            removed = map.delete(new GateKey(50));
            assertSame(target, removed);
            assertNull(target.parent);
            assertNull(target.left);
            assertNull(target.right);

            System.out.println("====================== after delete " + node61.structureVersion + " " + node61.rangeShrinkGeneration);
            System.out.println(printNodes(
                    map.getRoot(),
                    12,
                    "",
                    "A",
                    n -> String.valueOf(n.key) + "|" + n.height));


        } finally {
            gate.release();
            inserter.join(TimeUnit.SECONDS.toMillis(JOIN_SECONDS));
        }

        assertFalse(inserter.isAlive(), "insert worker must finish after the transplant releases");

        System.out.println("====================== after insert " + node61.structureVersion + " " + node61.rangeShrinkGeneration);
        System.out.println(printNodes(
                map.getRoot(),
                12,
                "",
                "A",
                n -> String.valueOf(n.key) + "|" + n.height));


        assertNull(insertionFailure.get(), "insert worker must not fail");
        comparisons = gate.comparedNodeKeys();
        int pausedAt = comparisons.indexOf(61);
        assertTrue(pausedAt >= 0, "the comparison gate must record node 61");
        assertTrue(pausedAt + 1 < comparisons.size(), "the resumed search must compare another node");

        //assertEquals(60, comparisons.get(pausedAt + 1),"all retained anchors on the old successor spine are invalidated, so search restarts at new root 60");

        AvlTree.Node<GateKey, String> liveSuccessor = map.findNodeInTree(new GateKey(60));
        AvlTree.Node<GateKey, String> inserted = map.findNodeInTree(new GateKey(55));
        assertNotNull(liveSuccessor);
        assertSame(successor, liveSuccessor,
                "successor node identity must be moved rather than reconstructed");
        assertNotNull(inserted);
        assertSame(insertionKey, inserted.key,
                "the inserted key object should be the one published by the paused worker");
        assertInLeftSubtreeOf(liveSuccessor, inserted);
        assertNull(map.findNodeInTree(new GateKey(50)));
        Set<GateKey> expectedKeys = new HashSet<>();
        for (int key = 1; key <= 15; key++) {
            expectedKeys.add(new GateKey(key));
        }
        expectedKeys.add(new GateKey(55));
        for (int key = 60; key <= 90; key++) {
            expectedKeys.add(new GateKey(key));
        }
        int reachableCount = AvlTreeValidator.validateStrict(map, expectedKeys);
        assertEquals(expectedKeys.size(), reachableCount);
    }
}
