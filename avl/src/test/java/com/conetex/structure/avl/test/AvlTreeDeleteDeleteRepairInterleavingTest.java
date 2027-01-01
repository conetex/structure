package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two arbitrary-key deletions with overlapping post-unlink repair phases.
 */
class AvlTreeDeleteDeleteRepairInterleavingTest {
    private static final long TIMEOUT_SECONDS = 10;

    /**
     * Pause before the first repair acquires locks, never inside a rotation.
     */
    private static final class RepairGateNode extends InstrumentedAvlTreeSupport.TestNode<Integer, String> {
        final CountDownLatch firstRepairEntered = new CountDownLatch(1);
        final CountDownLatch releaseFirstRepair = new CountDownLatch(1);
        final CountDownLatch secondRepairEntered = new CountDownLatch(1);
        final AtomicBoolean first = new AtomicBoolean(true);

        RepairGateNode(AvlTree.Node<Integer, String> parent,
                       AvlTree.Node<Integer, String> left,
                       AvlTree.Node<Integer, String> right) {
            super(parent, left, 20, "value-20", right, 2);
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(AvlTree.Node<Integer, String> current) {
            if (first.compareAndSet(true, false)) {
                firstRepairEntered.countDown();
                await(releaseFirstRepair, "first delete repair was not released");
            } else {
                secondRepairEntered.countDown();
            }
            super.rebalanceRepairWithWriteLocksImpl(current);
        }
    }

    private static void await(CountDownLatch latch, String message) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), message);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertFalse(thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    @Test
    void secondDeleteReachesRepairWhileFirstDeleteIsPausedAfterUnlink() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(null, null, 10, "value-10", null, 1);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(null, null, 30, "value-30", null, 1);
        RepairGateNode root = new RepairGateNode(map.rootSentinel, left, right);
        map.rootSentinel.right = root;

        AtomicReference<AvlTree.Node<Integer, String>> removedLeft = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removedRight = new AtomicReference<>();
        AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        AtomicReference<Throwable> secondFailure = new AtomicReference<>();
        Thread first = new Thread(() -> {
            try {
                removedLeft.set(map.delete(10));
            } catch (Throwable t) {
                firstFailure.set(t);
            }
        }, "delete-key-10-before-repair");
        Thread second = new Thread(() -> {
            try {
                removedRight.set(map.delete(30));
            } catch (Throwable t) {
                secondFailure.set(t);
            }
        }, "delete-key-30-during-first-repair");

        try {
            first.start();
            await(root.firstRepairEntered, "first delete must unlink 10 and enter repair");
            assertNull(map.findNodeInTree(10), "first unlink must already be visible");
            second.start();
            await(root.secondRepairEntered, "second delete must enter repair independently");
            // Both deletes have reached the repair entry point. The first is
            // parked before taking repair locks; the second may now finish.
            join(second);
            root.releaseFirstRepair.countDown();
            join(first);

            assertNull(firstFailure.get());
            assertNull(secondFailure.get());
            assertSame(left, removedLeft.get());
            assertSame(right, removedRight.get());
            for (AvlTree.Node<?, ?> retired : new AvlTree.Node[]{left, right}) {
                assertNull(retired.parent);
                assertNull(retired.left);
                assertNull(retired.right);
            }
            assertEquals(1, AvlTreeValidator.validateStrict(map, Set.of(20)));
        } finally {
            root.releaseFirstRepair.countDown();
            first.interrupt();
            second.interrupt();
            first.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            second.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
