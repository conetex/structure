package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A rotation changes the successor spine after deletion's optimistic comparison,
 * but before delete acquires the structural locks for extraction.
 */
class Ki010RotationBeforeExtractionTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static final class Gate {
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicBoolean once = new AtomicBoolean();
    }

    private record Key(int value, Gate gate) implements Comparable<Key> {
        Key(int value) {
            this(value, null);
        }

        @Override
        public int compareTo(Key other) {
            if (gate != null && other.value == 50 && gate.once.compareAndSet(false, true)) {
                gate.reached.countDown();
                try {
                    if (!gate.release.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                        throw new AssertionError("comparison pause timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(e);
                }
            }
            return Integer.compare(value, other.value);
        }

        @Override
        public String toString() {
            return Integer.toString(value);
        }
    }

    private static InstrumentedAvlTreeSupport.TestNode<Key, String> balanced(int low, int high) {
        if (low > high) return null;
        int mid = (low + high) >>> 1;
        var left = balanced(low, mid - 1);
        var right = balanced(mid + 1, high);
        return new InstrumentedAvlTreeSupport.TestNode<>(null, left, new Key(mid),
                "v" + mid, right, 1 + Math.max(left == null ? 0 : left.height,
                right == null ? 0 : right.height));
    }

    private static int validate(AvlTree.Node<Key, String> node,
                                AvlTree.AbstractNode<Key, String> expectedParent,
                                int lower, int upper, Set<Integer> keys) {
        if (node == null) return 0;
        int key = node.key.value;
        assertTrue(key > lower && key < upper, "BST range invalid at " + key);
        assertTrue(keys.add(key), "duplicate key " + key);
        assertSame(expectedParent, node.parent, "wrong parent at " + key);
        int lh = validate(node.left, node, lower, key, keys);
        int rh = validate(node.right, node, key, upper, keys);
        assertEquals(1 + Math.max(lh, rh), node.height, "stored height at " + key);
        assertTrue(Math.abs(lh - rh) <= 1, "AVL imbalance at " + key);
        return 1 + Math.max(lh, rh);
    }

    @Test
    void rotationBeforeSuccessorSpineAcquisitionUsesCurrentTopology() throws Exception {
        var map = new InstrumentedAvlTreeSupport.TestMap<Key, String>();
        var left = balanced(1, 15);
        var right = balanced(60, 90);
        var target = new InstrumentedAvlTreeSupport.TestNode<>(
                map.rootSentinel, left, new Key(50), "v50", right, 6);
        map.rootSentinel.right = target;
        var original60 = map.findNodeInTree(new Key(60));
        assertNotNull(original60);
        Gate gate = new Gate();
        AtomicReference<AvlTree.Node<Key, String>> deleted = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicInteger spineRotations = new AtomicInteger();
        InstrumentedAvlTreeSupport.setRotationCompletedTestHook((type, id, outer, current,
                                                                 heavy, inner, newRoot, down) -> {
            if (current != null && current.key != null &&
                    ((Key) current.key).value >= 60 && ((Key) current.key).value <= 90)
                spineRotations.incrementAndGet();
        });
        Thread deleting = new Thread(() -> {
            try {
                deleted.set(map.delete(new Key(50, gate)));
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "ki010-delete-50");
        try {
            deleting.start();
            assertTrue(gate.reached.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "delete did not reach compare(50) before acquiring extraction locks");
            // Two descending insertions below the old minimum create a left-left
            // imbalance at 60. Repair must rotate that node before deletion resumes.
            map.insertIntoTree(new Key(59), "v59");
            map.insertIntoTree(new Key(58), "v58");
            assertTrue(spineRotations.get() > 0,
                    "fixture did not rotate the successor spine before extraction");
        } finally {
            gate.release.countDown();
            deleting.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        }
        assertFalse(deleting.isAlive(), "delete did not finish");
        assertNull(failure.get(), "delete failed after rotation");
        assertSame(target, deleted.get(), "wrong deleted node identity");
        assertNull(target.parent);
        assertSame(original60, map.findNodeInTree(new Key(60)), "original 60 lost");
        assertNotNull(map.findNodeInTree(new Key(59)), "inserted 59 lost");
        assertNotNull(map.findNodeInTree(new Key(58)), "inserted 58 lost");
        assertNull(map.findNodeInTree(new Key(50)), "deleted 50 still found");
        Set<Integer> keys = new HashSet<>();
        validate(map.getInternalRootForTest(), map.rootSentinel,
                Integer.MIN_VALUE, Integer.MAX_VALUE, keys);
        assertEquals(48, keys.size(), "unexpected membership after inserts and delete");
    }
}
