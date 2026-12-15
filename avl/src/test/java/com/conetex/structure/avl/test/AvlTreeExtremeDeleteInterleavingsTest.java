package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic interleavings for extreme-descendant deletion against other public tree operations.
 *
 * <p>These tests deliberately use latches and existing test hooks instead of sleeps. They cover
 * insert/delete contention on an extreme path (insert publishes first; insert publishes below the
 * candidate; delete commits first and the insert recovers from its retired target; insert into the
 * released position before the delete's repair), deletion during a real rotation using a nested
 * receiver, overlapping deletes on one receiver, opposite-end deletes, and optimistic tree-level
 * lookups in the unlink-to-repair interval. Direct {@code Node.find} and live iterators remain
 * outside the supported concurrent contract and are handled separately by Task 4.3.</p>
 */
class AvlTreeExtremeDeleteInterleavingsTest {

    private static final long TIMEOUT_SECONDS = 10;
    private static final Field STRUCTURE_VERSION_FIELD = structureVersionField();

    private static Field structureVersionField() {
        try {
            Field field = AvlTree.Node.class.getDeclaredField("structureVersion");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @AfterEach
    void clearHooks() {
        InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
    }

    @Test
    void deleteWaitsForInsertOnExtremePathAndRemovesThePublishedNewMinimum() throws Exception {
        DeepPathFixture fixture = deepPathFixture();
        CountDownLatch insertedLeafPublished = new CountDownLatch(1);
        CountDownLatch releaseInsert = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<?, ?>> insertedNode = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removedNode = new AtomicReference<>();
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(node -> {
            if (Integer.valueOf(5).equals(node.key)) {
                insertedNode.set(node);
                insertedLeafPublished.countDown();
                awaitLatch(releaseInsert, "release insertion after publishing key 5");
            }
        });

        Thread insertThread = new Thread(() -> runCapturing(
                () -> fixture.map.insertOrReplace(5, () -> "value-5"), insertFailure),
                "insert-new-smallest-on-delete-path");
        Thread deleteThread = new Thread(() -> runCapturing(
                () -> removedNode.set(fixture.receiver.deleteSmallestDescendant()), deleteFailure),
                "delete-smallest-while-insert-publishes");

        try {
            insertThread.start();
            awaitLatch(insertedLeafPublished, "insert publishes key 5 below the old minimum");

            deleteThread.start();
            awaitStructureLockWait(deleteThread);

            // Insert still holds node 10 structurally marked; the delete's optimistic search spins
            // on it. Releasing publication ends the mark; the delete must then see the extended
            // extreme path and remove the newly published minimum node.
            releaseInsert.countDown();
            joinOrFail(insertThread);
            joinOrFail(deleteThread);

            assertNull(insertFailure.get(), "concurrent insert must complete");
            assertNull(deleteFailure.get(), "concurrent delete must complete");
            assertSame(insertedNode.get(), removedNode.get(),
                    "delete must re-read the extreme edge after waiting and remove the inserted minimum");
            assertDetached(insertedNode.get());
            assertNull(fixture.map.findNodeInTree(5), "the inserted key was removed by the overlapping delete");
            assertSame(fixture.minimumBeforeInsert, fixture.map.findNodeInTree(10),
                    "the former minimum remains reachable with the same identity");
            assertTreeConsistent(fixture.map);
        } finally {
            releaseInsert.countDown();
            joinQuietly(insertThread);
            joinQuietly(deleteThread);
        }
    }

    @Test
    void nestedReceiverDeleteWaitsForRotationAndUsesItsPostRotationParent() throws Exception {
        RotationFixture fixture = rotationFixture();
        CountDownLatch firstDeleteInsideRotation = new CountDownLatch(1);
        CountDownLatch releaseFirstDelete = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> firstRemoved = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> nestedRemoved = new AtomicReference<>();
        AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        AtomicReference<Throwable> nestedFailure = new AtomicReference<>();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild, innerGrandchild,
                 newLocalRoot, rotatedDown) -> {
                    if ("LEFT".equals(type) && originalRoot == fixture.rotatedNode) {
                        assertSame(fixture.receiver, outerParent,
                                "the first delete must rotate under the outer receiver");
                        assertSame(fixture.newParent, newLocalRoot,
                                "the expected new parent must be published before the callback");
                        firstDeleteInsideRotation.countDown();
                        awaitLatch(releaseFirstDelete, "release first delete after nested node rotates");
                    }
                });

        Thread firstDeleteThread = new Thread(() -> runCapturing(
                () -> firstRemoved.set(fixture.receiver.deleteSmallestDescendant()), firstFailure),
                "outer-smallest-delete-that-rotates");
        Thread nestedDeleteThread = new Thread(() -> runCapturing(
                () -> nestedRemoved.set(fixture.rotatedNode.deleteLargestDescendant()), nestedFailure),
                "nested-largest-delete-during-rotation");

        try {
            firstDeleteThread.start();
            awaitLatch(firstDeleteInsideRotation, "outer delete reaches a LEFT rotation");

            // The nested receiver's parent has changed from the outer receiver to newParent.
            // Its delete must wait for the in-flight rotation locks and then proceed from the
            // post-rotation parent/child relationship.
            assertSame(fixture.newParent, fixture.rotatedNode.parent);
            nestedDeleteThread.start();
            awaitStructureLockWait(nestedDeleteThread);

            releaseFirstDelete.countDown();
            joinOrFail(firstDeleteThread);
            joinOrFail(nestedDeleteThread);

            assertNull(firstFailure.get(), "outer delete and its rotation must complete");
            assertNull(nestedFailure.get(), "nested delete must complete after the rotation");
            assertSame(fixture.originalMinimum, firstRemoved.get());
            assertSame(fixture.transferredLeaf, nestedRemoved.get(),
                    "nested receiver must use the child transferred by the completed rotation");
            assertDetached(fixture.originalMinimum);
            assertDetached(fixture.transferredLeaf);
            assertSame(fixture.newParent, fixture.rotatedNode.parent,
                    "nested receiver retains its post-rotation parent");
            assertTreeConsistent(fixture.map);
        } finally {
            releaseFirstDelete.countDown();
            joinQuietly(firstDeleteThread);
            joinQuietly(nestedDeleteThread);
        }
    }

    /**
     * Insert publishes a child below the deletion candidate (on its inward side) and pauses while
     * the candidate is still structurally marked. The delete must wait, then remove the candidate
     * and transplant the freshly published child into the candidate's former position.
     */
    @Test
    void deleteWaitsForInsertBelowCandidateAndTransplantsThePublishedChild() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver = root(map, candidate, 20, right, 2);
        CountDownLatch childPublished = new CountDownLatch(1);
        CountDownLatch releaseInsert = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<?, ?>> insertedNode = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removedNode = new AtomicReference<>();
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(node -> {
            if (Integer.valueOf(15).equals(node.key)) {
                insertedNode.set(node);
                childPublished.countDown();
                awaitLatch(releaseInsert, "release insertion after publishing key 15 below the candidate");
            }
        });

        Thread insertThread = new Thread(() -> runCapturing(
                () -> map.insertOrReplace(15, () -> "value-15"), insertFailure),
                "insert-inward-child-of-candidate");
        Thread deleteThread = new Thread(() -> runCapturing(
                () -> removedNode.set(receiver.deleteSmallestDescendant()), deleteFailure),
                "delete-smallest-while-child-is-published");

        try {
            insertThread.start();
            awaitLatch(childPublished, "insert publishes key 15 as right child of candidate 10");
            assertSame(candidate, insertedNode.get().parent);

            deleteThread.start();
            awaitStructureLockWait(deleteThread);

            releaseInsert.countDown();
            joinOrFail(insertThread);
            joinOrFail(deleteThread);

            assertNull(insertFailure.get(), "concurrent insert must complete");
            assertNull(deleteFailure.get(), "concurrent delete must complete");
            assertSame(candidate, removedNode.get(),
                    "the candidate stays the minimum; the inserted node is larger");
            assertDetached(candidate);
            assertSame(insertedNode.get(), receiver.left,
                    "the published child must be transplanted into the candidate's position");
            assertSame(receiver, insertedNode.get().parent);
            assertNull(map.findNodeInTree(10));
            assertSame(insertedNode.get(), map.findNodeInTree(15));
            assertTreeConsistent(map);
        } finally {
            releaseInsert.countDown();
            joinQuietly(insertThread);
            joinQuietly(deleteThread);
        }
    }

    /**
     * Delete holds its commit locks (parent and candidate structurally marked) while an insert
     * targets the candidate's empty child slot. The insert must wait, observe that its former
     * target has been retired, recover and publish below the candidate's former parent.
     */
    @Test
    void insertWaitsForDeleteCommitAndRecoversFromTheRetiredTarget() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right = leaf(30);
        CountDownLatch insideCommit = new CountDownLatch(1);
        CountDownLatch releaseCommit = new CountDownLatch(1);
        PausingExtractNode receiver = new PausingExtractNode(
                map.rootSentinel, candidate, 20, right, 2, insideCommit, releaseCommit);
        map.rootSentinel.right = receiver;
        AtomicReference<AvlTree.Node<Integer, String>> removedNode = new AtomicReference<>();
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        Thread deleteThread = new Thread(() -> runCapturing(
                () -> removedNode.set(receiver.deleteSmallestDescendant()), deleteFailure),
                "delete-smallest-paused-inside-commit");
        Thread insertThread = new Thread(() -> runCapturing(
                () -> map.insertOrReplace(5, () -> "value-5"), insertFailure),
                "insert-below-candidate-during-delete-commit");

        try {
            deleteThread.start();
            awaitLatch(insideCommit, "delete owns parent and candidate inside its commit");
            assertTrue(receiver.ownedParentAtPause, "delete must own the parent during extraction");
            assertTrue(receiver.ownedCandidateAtPause, "delete must own the candidate during extraction");

            insertThread.start();
            awaitStructureLockWait(insertThread);

            releaseCommit.countDown();
            joinOrFail(deleteThread);
            joinOrFail(insertThread);

            assertNull(deleteFailure.get(), "delete must complete");
            assertNull(insertFailure.get(), "insert must recover from its retired target");
            assertSame(candidate, removedNode.get());
            assertDetached(candidate);
            AvlTree.Node<Integer, String> inserted = map.findNodeInTree(5);
            assertTrue(inserted != null, "the inserted key must be reachable");
            assertSame(inserted, receiver.left,
                    "insert must publish below the candidate's former parent");
            assertSame(receiver, inserted.parent);
            assertTreeConsistent(map);
        } finally {
            releaseCommit.countDown();
            joinQuietly(deleteThread);
            joinQuietly(insertThread);
        }
    }

    /**
     * Delete has unlinked its candidate and released all locks but not yet started repair. An
     * insert into the released position must succeed immediately; the delayed repair then runs
     * on the topology that already contains the inserted node.
     */
    @Test
    void insertIntoReleasedPositionBeforeDeleteRepairKeepsBothResults() throws Exception {
        PausingRepairFixture fixture = pausingRepairFixture();
        CountDownLatch repairReached = new CountDownLatch(1);
        CountDownLatch releaseRepair = new CountDownLatch(1);
        fixture.receiver.configureFirstRepairPause(repairReached, releaseRepair);
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        Thread deleteThread = new Thread(() -> runCapturing(
                () -> removed.set(fixture.receiver.deleteSmallestDescendant()), deleteFailure),
                "delete-smallest-paused-before-repair");

        try {
            deleteThread.start();
            awaitLatch(repairReached, "delete unlinked its candidate and paused before repair");
            assertNull(fixture.receiver.left, "the candidate's position has been released");

            // Runs on the test thread: it must not wait for the paused (lock-free) repair.
            fixture.map.insertOrReplace(5, () -> "value-5");
            AvlTree.Node<Integer, String> inserted = fixture.map.findNodeInTree(5);
            assertSame(inserted, fixture.receiver.left);

            releaseRepair.countDown();
            joinOrFail(deleteThread);

            assertNull(deleteFailure.get());
            assertSame(fixture.leftLeaf, removed.get());
            assertDetached(fixture.leftLeaf);
            assertSame(inserted, fixture.map.findNodeInTree(5));
            assertNull(fixture.map.findNodeInTree(10));
            assertTreeConsistent(fixture.map);
        } finally {
            releaseRepair.countDown();
            joinQuietly(deleteThread);
        }
    }

    @Test
    void twoSmallestDeletesOnTheSameReceiverCommitDistinctSuccessiveExtremes() throws Exception {
        PausingRepairFixture fixture = pausingRepairFixture();
        CountDownLatch firstRepairReached = new CountDownLatch(1);
        CountDownLatch releaseFirstRepair = new CountDownLatch(1);
        fixture.receiver.configureFirstRepairPause(firstRepairReached, releaseFirstRepair);
        AtomicReference<AvlTree.Node<Integer, String>> firstRemoved = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> secondRemoved = new AtomicReference<>();
        AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        AtomicReference<Throwable> secondFailure = new AtomicReference<>();

        Thread firstDeleteThread = new Thread(() -> runCapturing(
                () -> firstRemoved.set(fixture.receiver.deleteSmallestDescendant()), firstFailure),
                "first-smallest-delete-same-receiver");
        Thread secondDeleteThread = new Thread(() -> runCapturing(
                () -> secondRemoved.set(fixture.receiver.deleteSmallestDescendant()), secondFailure),
                "second-smallest-delete-same-receiver");

        try {
            firstDeleteThread.start();
            awaitLatch(firstRepairReached, "first delete unlinks its candidate before repair");

            // The first operation has released all unlink locks but has not started repair. The
            // second public delete must see the current topology and choose the remaining minimum.
            secondDeleteThread.start();
            joinOrFail(secondDeleteThread);
            releaseFirstRepair.countDown();
            joinOrFail(firstDeleteThread);

            assertNull(firstFailure.get());
            assertNull(secondFailure.get());
            assertSame(fixture.leftLeaf, firstRemoved.get());
            assertSame(fixture.rightLeaf, secondRemoved.get(),
                    "after the left subtree becomes empty, smallest falls back to the right subtree");
            assertDetached(fixture.leftLeaf);
            assertDetached(fixture.rightLeaf);
            assertNull(fixture.receiver.left);
            assertNull(fixture.receiver.right);
            assertTreeConsistent(fixture.map);
        } finally {
            releaseFirstRepair.countDown();
            joinQuietly(firstDeleteThread);
            joinQuietly(secondDeleteThread);
        }
    }

    @Test
    void oppositeEndDeletesOnTheSameReceiverCommitDistinctCandidates() throws Exception {
        PausingRepairFixture fixture = pausingRepairFixture();
        CountDownLatch firstRepairReached = new CountDownLatch(1);
        CountDownLatch releaseFirstRepair = new CountDownLatch(1);
        fixture.receiver.configureFirstRepairPause(firstRepairReached, releaseFirstRepair);
        AtomicReference<AvlTree.Node<Integer, String>> firstRemoved = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> secondRemoved = new AtomicReference<>();
        AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        AtomicReference<Throwable> secondFailure = new AtomicReference<>();

        Thread smallestThread = new Thread(() -> runCapturing(
                () -> firstRemoved.set(fixture.receiver.deleteSmallestDescendant()), firstFailure),
                "smallest-delete-same-receiver");
        Thread largestThread = new Thread(() -> runCapturing(
                () -> secondRemoved.set(fixture.receiver.deleteLargestDescendant()), secondFailure),
                "largest-delete-same-receiver");

        try {
            smallestThread.start();
            awaitLatch(firstRepairReached, "smallest delete unlinks before repair");

            largestThread.start();
            joinOrFail(largestThread);
            releaseFirstRepair.countDown();
            joinOrFail(smallestThread);

            assertNull(firstFailure.get());
            assertNull(secondFailure.get());
            assertSame(fixture.leftLeaf, firstRemoved.get());
            assertSame(fixture.rightLeaf, secondRemoved.get());
            assertDetached(fixture.leftLeaf);
            assertDetached(fixture.rightLeaf);
            assertNull(fixture.receiver.left);
            assertNull(fixture.receiver.right);
            assertTreeConsistent(fixture.map);
        } finally {
            releaseFirstRepair.countDown();
            joinQuietly(smallestThread);
            joinQuietly(largestThread);
        }
    }

    @Test
    void optimisticTreeLookupsObserveDetachedCandidateBeforeDeleteReturns() throws Exception {
        PausingRepairFixture fixture = pausingRepairFixture();
        CountDownLatch repairReached = new CountDownLatch(1);
        CountDownLatch releaseRepair = new CountDownLatch(1);
        fixture.receiver.configureFirstRepairPause(repairReached, releaseRepair);
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        Thread deleteThread = new Thread(() -> runCapturing(
                () -> removed.set(fixture.receiver.deleteSmallestDescendant()), deleteFailure),
                "delete-overlapping-optimistic-lookups");

        try {
            deleteThread.start();
            awaitLatch(repairReached, "delete has detached candidate and reached repair handoff");

            assertSame(fixture.leftLeaf, removedCandidateReference(fixture));
            assertNull(fixture.map.findNodeInTree(fixture.leftLeaf.key),
                    "optimistic lookup must not return a node already detached from the tree");
            assertNull(fixture.map.findInTree(fixture.leftLeaf.key));
            assertSame(fixture.receiver, fixture.map.findNodeInTree(fixture.receiver.key));
            assertEquals("value-30", fixture.map.findInTree(30));
            assertTreeConsistent(fixture.map);

            releaseRepair.countDown();
            joinOrFail(deleteThread);
            assertNull(deleteFailure.get());
            assertSame(fixture.leftLeaf, removed.get());
            assertDetached(fixture.leftLeaf);
        } finally {
            releaseRepair.countDown();
            joinQuietly(deleteThread);
        }
    }

    private static AvlTree.Node<Integer, String> removedCandidateReference(PausingRepairFixture fixture) {
        assertNull(fixture.leftLeaf.parent,
                "the pause is after unlink, so the former candidate must already be detached");
        assertNull(fixture.leftLeaf.left);
        assertNull(fixture.leftLeaf.right);
        return fixture.leftLeaf;
    }

    private static DeepPathFixture deepPathFixture() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> minimum = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty = node(null, minimum, 20, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> forty = leaf(40);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = node(null, twenty, 30, forty, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixty = leaf(60);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eighty = leaf(80);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy = node(null, sixty, 70, eighty, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, thirty, 50, seventy, 4);
        return new DeepPathFixture(map, receiver, minimum);
    }

    private static RotationFixture rotationFixture() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> originalMinimum = leaf(5);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> transferredLeaf = leaf(13);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventeen = leaf(17);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> newParent =
                node(null, transferredLeaf, 15, seventeen, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> rotatedNode =
                node(null, originalMinimum, 10, newParent, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twentyFive = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirtyFive = leaf(35);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fortyFive = leaf(45);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> forty =
                node(null, thirtyFive, 40, fortyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                node(null, twentyFive, 30, forty, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, rotatedNode, 20, thirty, 4);
        return new RotationFixture(map, receiver, rotatedNode, newParent,
                originalMinimum, transferredLeaf);
    }

    private static PausingRepairFixture pausingRepairFixture() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> left = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right = leaf(30);
        PausingRepairNode receiver = new PausingRepairNode(
                map.rootSentinel, left, 20, "value-20", right, 2);
        map.rootSentinel.right = receiver;
        return new PausingRepairFixture(map, receiver, left, right);
    }

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> root(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            AvlTree.Node<Integer, String> left,
            int key,
            AvlTree.Node<Integer, String> right,
            int height) {
        InstrumentedAvlTreeSupport.TestNode<Integer, String> root =
                node(map.rootSentinel, left, key, right, height);
        map.rootSentinel.right = root;
        return root;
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

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> leaf(int key) {
        return node(null, null, key, null, 1);
    }

    private static void assertDetached(AvlTree.Node<?, ?> node) {
        assertNull(node.parent);
        assertNull(node.left);
        assertNull(node.right);
        assertEvenStructureVersion(node);
    }

    private static void assertTreeConsistent(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map) {
        AvlTree.Node<Integer, String> root = map.getInternalRootForTest();
        assertTrue(root != null, "these tests retain a live receiver");
        assertSame(map.rootSentinel, map.rootSentinel.parent);
        assertEvenStructureVersion(map.rootSentinel);
        Set<AvlTree.Node<Integer, String>> visited =
                Collections.newSetFromMap(new IdentityHashMap<>());
        assertSubtree(root, map.rootSentinel, null, null, visited);
        AvlTreeValidator.validateTree(map);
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
        assertTrue(visited.add(node), "tree must not contain a cycle or shared node");
        assertSame(expectedParent, node.parent, "parent pointer must be reciprocal at key " + node.key);
        if (minimum != null) {
            assertTrue(node.key.compareTo(minimum) > 0, "BST lower bound at key " + node.key);
        }
        if (maximum != null) {
            assertTrue(node.key.compareTo(maximum) < 0, "BST upper bound at key " + node.key);
        }
        int leftHeight = assertSubtree(node.left, node, minimum, node.key, visited);
        int rightHeight = assertSubtree(node.right, node, node.key, maximum, visited);
        assertTrue(Math.abs(leftHeight - rightHeight) <= 1,
                "AVL balance must hold at key " + node.key);
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        assertEquals(calculatedHeight, node.height,
                "stored height must match calculated height at key " + node.key);
        assertEvenStructureVersion(node);
        return calculatedHeight;
    }

    private static void assertEvenStructureVersion(AvlTree.Node<?, ?> node) {
        try {
            assertEquals(0L, STRUCTURE_VERSION_FIELD.getLong(node) & 1L,
                    "structureVersion must be even at key " + node.key);
        } catch (IllegalAccessException exception) {
            throw new AssertionError("could not inspect structureVersion", exception);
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
     * Wait until the worker is held back by the structure owner: either spinning in the optimistic
     * search's {@code retryBackoff()} on a structurally marked node, or blocked in
     * {@code waitForWriteLock()} at its commit.
     */
    private static void awaitStructureLockWait(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            for (StackTraceElement frame : thread.getStackTrace()) {
                if (frame.getClassName().equals("com.conetex.structure.avl.AvlTree$Node")
                        && (frame.getMethodName().equals("waitForWriteLock")
                        || frame.getMethodName().equals("retryBackoff"))) {
                    return;
                }
            }
            Thread.onSpinWait();
        }
        throw new AssertionError("worker did not wait for the structure owner; state="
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

    /**
     * Pauses the first extreme-descendant extraction while the deleting thread owns and marks both
     * this parent and the candidate.
     */
    private static final class PausingExtractNode
            extends InstrumentedAvlTreeSupport.TestNode<Integer, String> {
        private final AtomicBoolean pauseFirstExtract = new AtomicBoolean(true);
        private final CountDownLatch insideCommit;
        private final CountDownLatch releaseCommit;
        private volatile boolean ownedParentAtPause;
        private volatile boolean ownedCandidateAtPause;

        private PausingExtractNode(
                AvlTree.Node<Integer, String> parent,
                AvlTree.Node<Integer, String> left,
                int key,
                AvlTree.Node<Integer, String> right,
                int height,
                CountDownLatch insideCommit,
                CountDownLatch releaseCommit) {
            super(parent, left, key, "value-" + key, right, height);
            this.insideCommit = insideCommit;
            this.releaseCommit = releaseCommit;
        }

        @Override
        protected void extractExtremeChildLocked(
                AvlTree.Node<Integer, String> nodeToBeReplacedByExtracted,
                AvlTree.Node<Integer, String> childToExtract) {
            if (pauseFirstExtract.compareAndSet(true, false)) {
                ownedParentAtPause = isStructureLockedByCurrentThread();
                ownedCandidateAtPause = childToExtract.isStructureLockedByCurrentThread();
                insideCommit.countDown();
                awaitLatch(releaseCommit, "release delete inside its extraction commit");
            }
            super.extractExtremeChildLocked(nodeToBeReplacedByExtracted, childToExtract);
        }
    }

    private static final class PausingRepairNode
            extends InstrumentedAvlTreeSupport.TestNode<Integer, String> {
        private final AtomicBoolean pauseFirstRepair = new AtomicBoolean(true);
        private volatile CountDownLatch repairReached;
        private volatile CountDownLatch releaseRepair;

        private PausingRepairNode(
                AvlTree.Node<Integer, String> parent,
                AvlTree.Node<Integer, String> left,
                int key,
                String value,
                AvlTree.Node<Integer, String> right,
                int height) {
            super(parent, left, key, value, right, height);
        }

        private void configureFirstRepairPause(CountDownLatch repairReached, CountDownLatch releaseRepair) {
            this.repairReached = repairReached;
            this.releaseRepair = releaseRepair;
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(AvlTree.Node<Integer, String> current) {
            if (pauseFirstRepair.compareAndSet(true, false)) {
                repairReached.countDown();
                awaitLatch(releaseRepair, "release the first repair after structural unlink");
            }
            super.rebalanceRepairWithWriteLocksImpl(current);
        }
    }

    private record DeepPathFixture(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> minimumBeforeInsert) {
    }

    private record RotationFixture(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rotatedNode,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> newParent,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> originalMinimum,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> transferredLeaf) {
    }

    private record PausingRepairFixture(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            PausingRepairNode receiver,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> leftLeaf,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rightLeaf) {
    }
}
