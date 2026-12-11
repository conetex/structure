package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two two-child deletes share the same right subtree. The second changes
 * sideRoot while the first is paused before taking extraction-path ownership.
 * This tests revalidation, not simultaneous lock ownership.
 */
class Ki010OverlappingDeepDeletesTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static final class Gate {
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicBoolean claimed = new AtomicBoolean();
    }

    private static final class Key implements Comparable<Key> {
        final int value;
        final Gate gate;
        final int pauseAt;

        Key(int value) { this(value, null, Integer.MIN_VALUE); }

        Key(int value, Gate gate, int pauseAt) {
            this.value = value;
            this.gate = gate;
            this.pauseAt = pauseAt;
        }

        @Override public int compareTo(Key other) {
            if (gate != null && other.value == pauseAt && gate.claimed.compareAndSet(false, true)) {
                gate.reached.countDown();
                try {
                    if (!gate.release.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                        throw new AssertionError("delete comparison gate timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(e);
                }
            }
            return Integer.compare(value, other.value);
        }

        @Override public boolean equals(Object other) {
            return other instanceof Key && value == ((Key) other).value;
        }

        @Override public int hashCode() { return Integer.hashCode(value); }
        @Override public String toString() { return Integer.toString(value); }
    }

    private static InstrumentedAvlTreeSupport.TestNode<Key, String> balancedRange(int low, int high) {
        if (low > high) return null;
        int middle = (low + high) >>> 1;
        InstrumentedAvlTreeSupport.TestNode<Key, String> left = balancedRange(low, middle - 1);
        InstrumentedAvlTreeSupport.TestNode<Key, String> right = balancedRange(middle + 1, high);
        int height = Math.max(left == null ? 0 : left.height, right == null ? 0 : right.height) + 1;
        return new InstrumentedAvlTreeSupport.TestNode<>(null, left, new Key(middle),
                "value-" + middle, right, height);
    }

    private static void join(Thread worker) throws InterruptedException {
        worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertFalse(worker.isAlive(), "delete worker failed to terminate");
    }

    @Test
    void deepDeletesSharingSideRootUseUpdatedTopology() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Key, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        var left = balancedRange(1, 15);
        var right = balancedRange(60, 90);
        var target = new InstrumentedAvlTreeSupport.TestNode<Key, String>(
                map.rootSentinel, left, new Key(50), "value-50", right, 6);
        map.rootSentinel.right = target;
        AvlTree.Node<Key, String> sideRoot = map.findNodeInTree(new Key(75));
        AvlTree.Node<Key, String> original60 = map.findNodeInTree(new Key(60));
        assertNotNull(sideRoot);
        assertNotNull(original60);
        assertNotNull(sideRoot.left);
        assertNotNull(sideRoot.right);

        Gate gate = new Gate();
        AtomicReference<AvlTree.Node<Key, String>> firstResult = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread deleting50 = new Thread(() -> {
            try { firstResult.set(map.delete(new Key(50, gate, 50))); }
            catch (Throwable t) { failure.set(t); }
        }, "ki010-delete-50-after-side-root-change");
        try {
            deleting50.start();
            assertTrue(gate.reached.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "delete(50) did not pause at its target comparison");
            // Delete the sideRoot itself using a separate deep successor transplant.
            assertSame(sideRoot, map.delete(new Key(75)),
                    "second deletion did not retire the original sideRoot");
            assertNull(sideRoot.parent);
            gate.release.countDown();
            join(deleting50);
            assertNull(failure.get(), "delete(50) failed after sideRoot replacement");
            assertSame(target, firstResult.get(), "delete(50) returned wrong identity");
            assertNull(target.parent);
            assertNull(target.left);
            assertNull(target.right);
            assertSame(original60, map.findNodeInTree(new Key(60)));
            assertNull(map.findNodeInTree(new Key(50)));
            assertNull(map.findNodeInTree(new Key(75)));
            Set<Key> expected = new HashSet<>();
            for (int k = 1; k <= 15; k++) expected.add(new Key(k));
            for (int k = 60; k <= 90; k++) if (k != 75) expected.add(new Key(k));
            assertEquals(45, expected.size());
            assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
        } finally {
            gate.release.countDown();
            deleting50.interrupt();
            deleting50.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
