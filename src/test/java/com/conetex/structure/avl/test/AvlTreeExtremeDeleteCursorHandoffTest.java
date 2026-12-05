package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic tests for the repair-cursor handoff used by extreme-descendant deletion.
 *
 * <p>Each fixture starts as a valid AVL tree. The first public largest-descendant deletion removes
 * a leaf from the selected cursor and starts repair there. A second public largest-descendant
 * deletion then removes that cursor in one of two deterministic lock-winner orders. The deleting
 * operation must repair from the cursor's former parent, and the old repair must safely finish if
 * it observes that the cursor has been retired.</p>
 */
class AvlTreeExtremeDeleteCursorHandoffTest {

    private static final long TIMEOUT_SECONDS = 10;

    @AfterEach
    void clearHooks() {
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
    }

    /**
     * Repair wins the structure-lock race. The old repair owns the receiver/cursor neighborhood
     * while performing a single RIGHT rotation. The concurrent largest-descendant deletion must wait; after
     * the rotation releases ownership, it must walk the updated path and detach the same cursor.
     */
    @Test
    void repairOwnsCursorFirst_largestDeletionWaitsAndUsesPostRotationPath() throws Exception {
        Fixture fixture = pendingCursorFixture(false);
        CountDownLatch repairInsideCursorRotation = new CountDownLatch(1);
        CountDownLatch releaseRepair = new CountDownLatch(1);
        CountDownLatch deleteStarted = new CountDownLatch(1);

        AtomicReference<Throwable> repairFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> firstRemovedLeaf = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> deletedCursor = new AtomicReference<>();
        AtomicBoolean repairOwnedParentAtRotation = new AtomicBoolean();
        AtomicBoolean repairOwnedCursorAtRotation = new AtomicBoolean();
        Thread repairThread = new Thread(() -> runCapturing(
                () -> firstRemovedLeaf.set(fixture.cursor.deleteLargestDescendant()), repairFailure),
                "first-largest-delete-and-repair");
        Thread deleteThread = new Thread(() -> runCapturing(() -> {
            deleteStarted.countDown();
            deletedCursor.set(fixture.root.deleteLargestDescendant());
        }, deleteFailure), "concurrent-largest-delete");

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild, innerGrandchild,
                 newLocalRoot, rotatedDown) -> {
                    if ("RIGHT".equals(type) && originalRoot == fixture.cursor) {
                        repairOwnedParentAtRotation.set(
                                fixture.root.isStructureLockedByCurrentThread());
                        repairOwnedCursorAtRotation.set(
                                fixture.cursor.isStructureLockedByCurrentThread());
                        repairInsideCursorRotation.countDown();
                        awaitLatch(releaseRepair, "release old repair inside cursor rotation");
                    }
                });

        try {
            repairThread.start();
            awaitLatch(repairInsideCursorRotation, "old repair reaches cursor rotation");

            deleteThread.start();
            awaitLatch(deleteStarted, "largest deletion starts");
            awaitStructureLockWait(deleteThread);

            // The delete has reached its stable-lock wait while the repair still owns the cursor
            // neighborhood. Releasing the repair lets it finish the local rotation first.
            releaseRepair.countDown();
            joinOrFail(repairThread);
            joinOrFail(deleteThread);

            assertNull(repairFailure.get(), "old repair must complete without failure");
            assertNull(deleteFailure.get(), "concurrent deletion must complete without failure");
            assertTrue(repairOwnedParentAtRotation.get(),
                    "repair must own the outer parent while rotating the cursor");
            assertTrue(repairOwnedCursorAtRotation.get(),
                    "repair must own the cursor while rotating it");
            assertSame(fixture.deletedLeaf, firstRemovedLeaf.get(),
                    "first largest deletion must remove the cursor's original extreme leaf");
            assertDetached(fixture.deletedLeaf);
            assertSame(fixture.cursor, deletedCursor.get(),
                    "second largest deletion must revalidate the post-rotation path and remove the same cursor");
            assertDetached(fixture.cursor);
            assertTreeConsistent(fixture.map);
        } finally {
            releaseRepair.countDown();
            joinQuietly(repairThread);
            joinQuietly(deleteThread);
        }
    }

    /**
     * Deletion wins the gap before the old repair acquires its first iteration locks. It removes
     * the pending cursor, transplants its only child, and repairs from the former parent. When the
     * old repair resumes, parent == null is the expected retired-cursor terminal condition.
     */
    @Test
    void largestDeletionDetachesCursorFirst_oldRepairEndsAtRetiredCursor() throws Exception {
        CountDownLatch oldRepairAtEntry = new CountDownLatch(1);
        CountDownLatch releaseOldRepair = new CountDownLatch(1);
        Fixture fixture = pendingCursorFixture(true, oldRepairAtEntry, releaseOldRepair);
        AtomicReference<Throwable> oldRepairFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> firstRemovedLeaf = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> deletedCursor = new AtomicReference<>();

        Thread oldRepairThread = new Thread(() -> runCapturing(
                () -> firstRemovedLeaf.set(fixture.cursor.deleteLargestDescendant()), oldRepairFailure),
                "first-largest-delete-before-first-repair-iteration");

        try {
            oldRepairThread.start();
            awaitLatch(oldRepairAtEntry, "old repair reaches its entry hook");

            deletedCursor.set(fixture.root.deleteLargestDescendant());
            assertSame(fixture.cursor, deletedCursor.get(),
                    "second delete must detach the first delete's pending repair cursor");
            assertDetached(fixture.cursor);
            assertTreeConsistent(fixture.map);

            // The deleting operation has already completed repair from the cursor's former parent.
            // Only now does the stale repair invocation attempt to use its original cursor.
            releaseOldRepair.countDown();
            joinOrFail(oldRepairThread);

            assertNull(oldRepairFailure.get(),
                    "old repair must recognize parent == null as a normal terminal state");
            assertSame(fixture.deletedLeaf, firstRemovedLeaf.get(),
                    "first delete must return its removed leaf after the retired-cursor repair ends");
            assertDetached(fixture.deletedLeaf);
            assertTreeConsistent(fixture.map);
        } finally {
            releaseOldRepair.countDown();
            joinQuietly(oldRepairThread);
        }
    }

    private static Fixture pendingCursorFixture(boolean pausingCursor) {
        return pendingCursorFixture(pausingCursor, null, null);
    }

    private static Fixture pendingCursorFixture(
            boolean pausingCursor, CountDownLatch repairAtEntry, CountDownLatch releaseRepair) {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftLeft = leaf(3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftRight = leaf(7);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> left =
                node(null, leftLeft, 5, leftRight, 2);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> cursorLeft =
                node(null, leaf(15), 16, leaf(17), 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> deletedLeaf = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> cursor;
        if (pausingCursor) {
            cursor = new PausingRepairStartNode(
                    null, cursorLeft, 20, deletedLeaf, 3, repairAtEntry, releaseRepair);
        } else {
            cursor = node(null, cursorLeft, 20, deletedLeaf, 3);
        }

        InstrumentedAvlTreeSupport.TestNode<Integer, String> root =
                node(map.rootSentinel, left, 10, cursor, 4);
        map.rootSentinel.right = root;
        return new Fixture(map, root, cursor, deletedLeaf);
    }

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> leaf(int key) {
        return node(null, null, key, null, 1);
    }

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> node(
            AvlTree.Node<Integer, String> parent,
            AvlTree.Node<Integer, String> left,
            int key,
            AvlTree.Node<Integer, String> right,
            int height) {
        return new InstrumentedAvlTreeSupport.TestNode<>(
                parent, left, key, "value-" + key, right, height);
    }

    private static final class PausingRepairStartNode
            extends InstrumentedAvlTreeSupport.TestNode<Integer, String> {
        private final CountDownLatch repairAtEntry;
        private final CountDownLatch releaseRepair;

        private PausingRepairStartNode(
                AvlTree.Node<Integer, String> parent,
                AvlTree.Node<Integer, String> left,
                int key,
                AvlTree.Node<Integer, String> right,
                int height,
                CountDownLatch repairAtEntry,
                CountDownLatch releaseRepair) {
            super(parent, left, key, "value-" + key, right, height);
            this.repairAtEntry = repairAtEntry;
            this.releaseRepair = releaseRepair;
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(AvlTree.Node<Integer, String> current) {
            repairAtEntry.countDown();
            awaitLatch(releaseRepair, "release old repair before its first cursor iteration");
            super.rebalanceRepairWithWriteLocksImpl(current);
        }
    }

    private static void runCapturing(Runnable action, AtomicReference<Throwable> failure) {
        try {
            action.run();
        } catch (Throwable throwable) {
            failure.compareAndSet(null, throwable);
        }
    }

    private static void awaitLatch(CountDownLatch latch, String description) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "timed out waiting for: " + description);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for: " + description, exception);
        }
    }

    /**
     * Wait until the worker is blocked while acquiring a stable structure lock, without sleeps.
     *
     * <p>The acquisition has two observable JVM states. It can be {@code BLOCKED} while trying to
     * enter the node's intrinsic monitor at the beginning of {@code waitForWriteLock()}, because
     * repair holds that monitor for the duration of its local iteration. Once the monitor becomes
     * available, the worker may instead reach {@code Object.wait()} while the logical structure
     * owner is still present, which is reported as {@code WAITING}. Both states prove that the
     * delete worker has reached the intended structure-lock acquisition point.</p>
     */
    private static void awaitStructureLockWait(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            Thread.State state = thread.getState();
            if (state == Thread.State.BLOCKED || state == Thread.State.WAITING) {
                for (StackTraceElement frame : thread.getStackTrace()) {
                    if (frame.getClassName().equals("com.conetex.structure.avl.AvlTree$Node")
                            && frame.getMethodName().equals("waitForWriteLock")) {
                        return;
                    }
                }
            }
            Thread.onSpinWait();
        }
        throw new AssertionError("delete worker did not block in structure-lock acquisition; state="
                + thread.getState() + ", stack=" + java.util.Arrays.toString(thread.getStackTrace()));
    }

    private static void joinOrFail(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertFalse(thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null || !thread.isAlive()) {
            return;
        }
        try {
            thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private static void assertDetached(AvlTree.Node<Integer, String> node) {
        assertNull(node.parent);
        assertNull(node.left);
        assertNull(node.right);
        assertEvenStructureVersion(node);
    }

    private static void assertTreeConsistent(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map) {
        AvlTree.Node<Integer, String> root = map.getInternalRootForTest();
        assertNotNull(root);
        assertSame(map.rootSentinel, map.rootSentinel.parent);
        assertEvenStructureVersion(map.rootSentinel);
        Set<AvlTree.Node<Integer, String>> visited =
                Collections.newSetFromMap(new IdentityHashMap<>());
        assertSubtree(root, map.rootSentinel, null, null, visited);
    }

    private static int assertSubtree(
            AvlTree.Node<Integer, String> node,
            AvlTree.AbstractNode<Integer, String> expectedParent,
            Integer minimum,
            Integer maximum,
            Set<AvlTree.Node<Integer, String>> visited) {
        if (node == null) {
            return 0;
        }
        assertTrue(visited.add(node), "tree must not contain a cycle or shared child reference");
        assertSame(expectedParent, node.parent, "parent link must be reciprocal at " + node.key);
        if (minimum != null) {
            assertTrue(node.key.compareTo(minimum) > 0, "key ordering lower bound at " + node.key);
        }
        if (maximum != null) {
            assertTrue(node.key.compareTo(maximum) < 0, "key ordering upper bound at " + node.key);
        }
        int leftHeight = assertSubtree(node.left, node, minimum, node.key, visited);
        int rightHeight = assertSubtree(node.right, node, node.key, maximum, visited);
        assertTrue(Math.abs(leftHeight - rightHeight) <= 1,
                "AVL balance must hold at key " + node.key);
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        assertEquals(calculatedHeight, node.height,
                "stored height must match recursively computed height at key " + node.key);
        assertEvenStructureVersion(node);
        return calculatedHeight;
    }

    private static void assertEvenStructureVersion(AvlTree.Node<?, ?> node) {
        try {
            java.lang.reflect.Field field = AvlTree.Node.class.getDeclaredField("structureVersion");
            field.setAccessible(true);
            long version = field.getLong(node);
            assertEquals(0L, version & 1L, "structureVersion must be even at key " + node.key);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("could not inspect structureVersion", exception);
        }
    }

    private record Fixture(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> root,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> cursor,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> deletedLeaf) {
    }
}
