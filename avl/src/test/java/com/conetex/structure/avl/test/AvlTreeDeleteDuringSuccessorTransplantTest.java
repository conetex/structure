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
 * A delete searching the old successor spine must recover when another delete
 * transplants that successor. This is a traversal/transplant interleaving, not
 * a pause inside the transplant's structurally marked critical section.
 */
class AvlTreeDeleteDuringSuccessorTransplantTest {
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
    void deleteOnOldSuccessorSpineRecoversAfterDeepSuccessorTransplant() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Key, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Key, String> left = balancedRange(1, 15);
        InstrumentedAvlTreeSupport.TestNode<Key, String> right = balancedRange(60, 90);
        InstrumentedAvlTreeSupport.TestNode<Key, String> target =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, left,
                        new Key(50), "value-50", right, 6);
        map.rootSentinel.right = target;

        AvlTree.Node<Key, String> successor = map.findNodeInTree(new Key(60));
        AvlTree.Node<Key, String> victim = map.findNodeInTree(new Key(65));
        assertNotNull(successor);
        assertNotNull(victim);

        Gate gate = new Gate();
        AtomicReference<AvlTree.Node<Key, String>> removed = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread deleting65 = new Thread(() -> {
            try { removed.set(map.delete(new Key(65, gate, 63))); }
            catch (Throwable t) { failure.set(t); }
        }, "delete-65-stale-successor-spine");

        try {
            deleting65.start();
            assertTrue(gate.reached.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "delete 65 must reach the old successor spine at node 63");

            // The paused delete has not completed its comparison at 63.
            // Delete 50 moves successor 60 into the root position and invalidates
            // the old search context before the second delete resumes.
            assertSame(target, map.delete(new Key(50)));
            assertSame(successor, map.findNodeInTree(new Key(60)));
            gate.release.countDown();
            join(deleting65);
            assertNull(failure.get(), "resumed delete must complete successfully");
            assertSame(victim, removed.get(), "delete must retire the original key-65 node");
            assertNull(victim.parent);
            assertNull(victim.left);
            assertNull(victim.right);
            assertNull(target.parent);
            assertNull(target.left);
            assertNull(target.right);
            assertNull(map.findNodeInTree(new Key(50)));
            assertNull(map.findNodeInTree(new Key(65)));

            Set<Key> expected = new HashSet<>();
            for (int key = 1; key <= 15; key++) expected.add(new Key(key));
            for (int key = 60; key <= 90; key++) {
                if (key != 65) expected.add(new Key(key));
            }
            assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
        } finally {
            gate.release.countDown();
            deleting65.interrupt();
            deleting65.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
