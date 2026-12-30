package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Starts deletion while insertion repair is paused at a completed rotation.
 * A rotation hook can retain structural locks, so this test does not require
 * deletion repair to progress before the insertion releases its checkpoint.
 */
class AvlTreeInsertDeleteRepairInterleavingTest {
    private static final long WAIT_SECONDS = 10;

    @AfterEach
    void clearHooks() {
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(WAIT_SECONDS, TimeUnit.SECONDS), "repair checkpoint not reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        assertFalse(thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    @Test
    void deleteStartsWhileInsertRepairHasCompletedLocalRightRotation() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{30, 20, 40, 10, 25, 35, 50, 5}) {
            map.insertOrReplace(key, "value-" + key);
        }

        CountDownLatch rotationReached = new CountDownLatch(1);
        CountDownLatch releaseRotation = new CountDownLatch(1);
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();
        AvlTree.Node<Integer, String> original50 = map.findNodeInTree(50);
        assertNotNull(original50);

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild,
                 innerGrandchild, newRoot, rotatedDown) -> {
                    if ("RIGHT".equals(type) && Integer.valueOf(10).equals(originalRoot.key)) {
                        rotationReached.countDown();
                        await(releaseRotation);
                    }
                });

        Thread insert = new Thread(() -> {
            try {
                map.insertOrReplace(2, () -> "value-2");
            } catch (Throwable t) {
                insertFailure.compareAndSet(null, t);
            }
        }, "insert-2-repair");
        Thread delete = new Thread(() -> {
            try {
                removed.set(map.delete(50));
            } catch (Throwable t) {
                deleteFailure.compareAndSet(null, t);
            }
        }, "delete-50-during-insert-repair");

        try {
            insert.start();
            await(rotationReached);
            delete.start();
            // The rotation hook may still hold structural locks needed by the
            // deletion. Release it before requiring deletion repair progress.
            releaseRotation.countDown();
            join(insert);
            join(delete);
            assertNull(insertFailure.get(), "insertion repair must complete");
            assertNull(deleteFailure.get(), "deletion must complete");
            assertSame(original50, removed.get());
            assertNull(original50.parent);
            assertNull(original50.left);
            assertNull(original50.right);
            Set<Integer> expected = Set.of(2, 5, 10, 20, 25, 30, 35, 40);
            assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
        } finally {
            releaseRotation.countDown();
            insert.interrupt();
            delete.interrupt();
            insert.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
            delete.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
        }
    }
}
