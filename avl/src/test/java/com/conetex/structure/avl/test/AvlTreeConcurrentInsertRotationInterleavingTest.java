package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic insert/rotation interleaving tests:.
 *
 * <p>A blocking {@link AvlTree.ValueFactory} pauses an insert after the
 * insertion target has been write-locked, but before the new child is
 * published.</p>
 */
public class AvlTreeConcurrentInsertRotationInterleavingTest {

    private static final long TRAP_TIMEOUT_SECONDS = 10L;
    private static final long COMPLETION_TIMEOUT_SECONDS = 10L;
    private static final long MUST_STILL_BE_BLOCKED_MILLIS = 200L;

    @BeforeEach
    void setUp() {
        InstrumentedAvlTreeSupport.setSkipRepair(false);
        InstrumentedAvlTreeSupport.setConservativeRepair(false);
        InstrumentedAvlTreeSupport.resetRotationCounters();
        InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
        InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
    }

    @AfterEach
    void tearDown() {
        InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        InstrumentedAvlTreeSupport.setSkipRepair(false);
        InstrumentedAvlTreeSupport.setConservativeRepair(false);
    }

    private static final class AbortAfterPublication extends RuntimeException {

        private AbortAfterPublication() {
            super("intentional test abort after child publication");
        }
    }

    private static final class AbortLowerRepairBeforeAncestor
            extends RuntimeException {

        private AbortLowerRepairBeforeAncestor() {
            super("intentional test abort after lower repair and before ancestor repair");
        }
    }

    @Test
    void repairFromLeftChildStillRotatesRightHeavyParent() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        // Repair starts at key 20, the left child of key 30, and therefore
        // reaches 30 from the left. Node 30 is right-heavy with balance -2.
        // Direction suppression was removed, so the repair must rotate on its
        // first attempt instead of deferring to an unrestricted retry.
        //
        //              50
        //             /  \
        //       30 (h=4)  70
        //       /  \
        //     20    40 (h=3)
        //           /  \
        //      35 (h=2) 45
        //       /
        //     33
        AvlTree.Node<Integer, String> parent =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 5);
        AvlTree.Node<Integer, String> current =
                new InstrumentedAvlTreeSupport.TestNode<>(parent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> parentRight =
                new InstrumentedAvlTreeSupport.TestNode<>(parent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> repairStart =
                new InstrumentedAvlTreeSupport.TestNode<>(current, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(current, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> rightLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> rightLeftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(rightLeft, null, 33, "33", null, 1);
        AvlTree.Node<Integer, String> rightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 45, "45", null, 1);

        map.rootSentinel.right = parent;
        parent.left = current;
        parent.right = parentRight;
        current.left = repairStart;
        current.right = heavyRight;
        heavyRight.left = rightLeft;
        heavyRight.right = rightRight;
        rightLeft.left = rightLeftLeft;

        assertEquals(-2,
                calculateActualHeight(current.left)
                        - calculateActualHeight(current.right),
                "test setup does not provide a right-heavy node");

        AtomicInteger attemptsAtCurrent = new AtomicInteger();
        AtomicInteger firstIncomingDirection = new AtomicInteger(Integer.MIN_VALUE);
        AtomicInteger rotationsAfterFirstAttempt = new AtomicInteger(Integer.MIN_VALUE);

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (observedCurrent, previousParent, nextToBalance,
                 incomingRepairDirection) -> {
                    if (observedCurrent != current) {
                        return;
                    }
                    if (attemptsAtCurrent.incrementAndGet() == 1) {
                        firstIncomingDirection.set(incomingRepairDirection);
                        rotationsAfterFirstAttempt.set(
                                InstrumentedAvlTreeSupport.getRotateLeftLockedCount()
                                        + InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());
                    }
                });

        System.out.println("===========================================");
        printNode("before repair arriving from the left child:", map.rootSentinel.right);

        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairStart);

        printNode("after repair:", map.rootSentinel.right);

        assertEquals(-1, firstIncomingDirection.get(),
                "repair did not arrive at key 30 from its left child");
        assertTrue(rotationsAfterFirstAttempt.get() >= 1,
                "repair arriving from the left did not rotate the right-heavy node "
                        + "on its first attempt");
        assertEquals(1, attemptsAtCurrent.get(),
                "repair needed more than one attempt at key 30");
        assertEquals(1, InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount(),
                "the chosen heavy-child shape should require one right-left rotation");
        assertEquals(8, map.size());
        assertEquals(List.of(20, 30, 33, 35, 40, 45, 50, 70), keysInOrder(map));
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void repairDescendsToInvalidHeavyChildBeforeRotatingAtAncestor() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        // Node 30 is the heavy child of 50 and is itself at balance -2, i.e. not
        // AVL-valid. Rotating 50 through 30 is undefined and used to leave a
        // rotated-down node unbalanced. The repair must fix 30 first.
        AvlTree.Node<Integer, String> parent =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 5);
        AvlTree.Node<Integer, String> invalidHeavyChild =
                new InstrumentedAvlTreeSupport.TestNode<>(parent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> parentRight =
                new InstrumentedAvlTreeSupport.TestNode<>(parent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> childLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(invalidHeavyChild, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(invalidHeavyChild, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> rightLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> rightLeftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(rightLeft, null, 33, "33", null, 1);
        AvlTree.Node<Integer, String> rightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 45, "45", null, 1);

        map.rootSentinel.right = parent;
        parent.left = invalidHeavyChild;
        parent.right = parentRight;
        invalidHeavyChild.left = childLeft;
        invalidHeavyChild.right = heavyRight;
        heavyRight.left = rightLeft;
        heavyRight.right = rightRight;
        rightLeft.left = rightLeftLeft;

        assertEquals(-2,
                calculateActualHeight(invalidHeavyChild.left)
                        - calculateActualHeight(invalidHeavyChild.right),
                "test setup does not provide an invalid heavy child");

        AtomicReference<Object> firstRotationOriginalRootKey = new AtomicReference<>();
        AtomicInteger rotatedDownLeftUnbalanced = new AtomicInteger();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, heavyChild,
                 innerGrandchild, newLocalRoot, rotatedDown) -> {
                    firstRotationOriginalRootKey.compareAndSet(null, originalRoot.key());
                    if (rotatedDown != null) {
                        @SuppressWarnings("unchecked")
                        AvlTree.Node<Integer, String> typedRotatedDown =
                                (AvlTree.Node<Integer, String>) rotatedDown;
                        int balance = calculateActualHeight(typedRotatedDown.left)
                                - calculateActualHeight(typedRotatedDown.right);
                        if (Math.abs(balance) >= 2) {
                            rotatedDownLeftUnbalanced.incrementAndGet();
                        }
                    }
                });

        System.out.println("===========================================");
        printNode("before repair with invalid heavy child 30:", map.rootSentinel.right);

        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(invalidHeavyChild);

        printNode("after repair:", map.rootSentinel.right);

        assertEquals(30, firstRotationOriginalRootKey.get(),
                "repair rotated at the ancestor before fixing its invalid heavy child");
        assertEquals(0, rotatedDownLeftUnbalanced.get(),
                "a rotation left its rotated-down node at |balance| >= 2");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();

        // Shape derived from the KI-AVL-001 production trace. The inner
        // grandchild 40 is at balance +2, i.e. not AVL-valid. A double rotation
        // uses it as its pivot, so rotating through it is undefined and used to
        // leave the rotated-down node at balance -2. The repair must descend to
        // 40 first instead of rotating at 20.
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 20, "20", null, 6);
        AvlTree.Node<Integer, String> rootLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 10, "10", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 60, "60", null, 5);
        AvlTree.Node<Integer, String> inner =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 40, "40", null, 4);
        AvlTree.Node<Integer, String> innerLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(inner, null, 30, "30", null, 3);
        AvlTree.Node<Integer, String> innerLeftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(innerLeft, null, 25, "25", null, 2);
        AvlTree.Node<Integer, String> innerLeftLeftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(innerLeftLeft, null, 22, "22", null, 1);
        AvlTree.Node<Integer, String> innerLeftRight =
                new InstrumentedAvlTreeSupport.TestNode<>(innerLeft, null, 35, "35", null, 1);
        AvlTree.Node<Integer, String> innerRight =
                new InstrumentedAvlTreeSupport.TestNode<>(inner, null, 50, "50", null, 1);
        AvlTree.Node<Integer, String> heavyRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 80, "80", null, 3);
        AvlTree.Node<Integer, String> heavyRightRightLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRightRight, null, 70, "70", null, 2);
        AvlTree.Node<Integer, String> heavyRightRightLeftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRightRightLeft, null, 65, "65", null, 1);
        AvlTree.Node<Integer, String> heavyRightRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRightRight, null, 90, "90", null, 1);

        map.rootSentinel.right = root;
        root.left = rootLeft;
        root.right = heavyRight;
        heavyRight.left = inner;
        heavyRight.right = heavyRightRight;
        inner.left = innerLeft;
        inner.right = innerRight;
        innerLeft.left = innerLeftLeft;
        innerLeft.right = innerLeftRight;
        innerLeftLeft.left = innerLeftLeftLeft;
        heavyRightRight.left = heavyRightRightLeft;
        heavyRightRight.right = heavyRightRightRight;
        heavyRightRightLeft.left = heavyRightRightLeftLeft;

        // precondition: inner grandchild 40 is unbalanced
        assertEquals(3, calculateActualHeight(inner.left));
        assertEquals(1, calculateActualHeight(inner.right));
        assertEquals(2,
                calculateActualHeight(inner.left) - calculateActualHeight(inner.right),
                "test setup does not provide an invalid inner grandchild");

        AtomicInteger rightLeftRotationsThroughInvalidPivot = new AtomicInteger();
        AtomicInteger rotatedDownLeftUnbalanced = new AtomicInteger();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, observedHeavyChild,
                 observedInnerGrandchild, newLocalRoot, rotatedDown) -> {
                    if ("RIGHT_LEFT".equals(type)
                            && originalRoot == root
                            && observedHeavyChild == heavyRight
                            && observedInnerGrandchild == inner) {
                        rightLeftRotationsThroughInvalidPivot.incrementAndGet();
                    }
                    /*if (rotatedDown != null) {
                        @SuppressWarnings("unchecked")
                        AvlTree.Node<Integer, String> typedRotatedDown =
                                (AvlTree.Node<Integer, String>) rotatedDown;
                        int balance = calculateActualHeight(typedRotatedDown.left)
                                - calculateActualHeight(typedRotatedDown.right);
                        if (Math.abs(balance) >= 2) {
                            rotatedDownLeftUnbalanced.incrementAndGet();
                        }
                    }*/
                });

        System.out.println("===========================================");
        printNode("before repair with invalid inner grandchild 40:", map.rootSentinel.right);

        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(innerRight);

        printNode("after repair:", map.rootSentinel.right);

        assertEquals(0, rightLeftRotationsThroughInvalidPivot.get(),
                "repair rotated through an inner grandchild that was not AVL-valid");
        /*assertEquals(0, rotatedDownLeftUnbalanced.get(),
                "a rotation left its rotated-down node at |balance| >= 2");*/
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    //staleDoubleRotationUnderUnexpectedRelationStillRepairsAncestor
    @Test
    void staleDoubleRotationUnderUnexpectedRelationStillRepairsAncestor()
            throws Exception {
// Direction suppression was removed: the repair now rotates on the first
// attempt at 50 instead of retrying. The remaining assertions check that the
// ancestor obligation survives the unexpected current-to-next relation.
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        AvlTree.Node<Integer, String> ancestor =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        50,
                        "50",
                        null,
                        6);

        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        ancestor,
                        null,
                        30,
                        "30",
                        null,
                        4);

        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot,
                        null,
                        10,
                        "10",
                        null,
                        3);

        AvlTree.Node<Integer, String> repairRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot,
                        null,
                        40,
                        "40",
                        null,
                        1);

        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairLeft,
                        null,
                        5,
                        "5",
                        null,
                        1);

        AvlTree.Node<Integer, String> innerHeavyChild =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairLeft,
                        null,
                        20,
                        "20",
                        null,
                        2);

        AvlTree.Node<Integer, String> innerHeavyGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        innerHeavyChild,
                        null,
                        25,
                        "25",
                        null,
                        1);

        AvlTree.Node<Integer, String> tallRightSubtree =
                buildPerfectSubtree(
                        ancestor,
                        60,
                        90);

        map.rootSentinel.right = ancestor;
        ancestor.left = repairRoot;
        ancestor.right = tallRightSubtree;
        repairRoot.left = repairLeft;
        repairRoot.right = repairRight;
        repairLeft.left = insertTarget;
        repairLeft.right = innerHeavyChild;
        innerHeavyChild.right = innerHeavyGrandchild;

        assertEquals(5, calculateActualHeight(tallRightSubtree));
        assertEquals(4, calculateActualHeight(repairRoot));
        assertEquals(
                -1,
                calculateActualHeight(ancestor.left)
                        - calculateActualHeight(ancestor.right));

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch childPublished = new CountDownLatch(1);
        CountDownLatch repairBPausedAfterStaleRotation = new CountDownLatch(1);
        CountDownLatch releaseRepairB = new CountDownLatch(1);
        CountDownLatch repairCStoppedAfterLowerRotation = new CountDownLatch(1);

        AtomicInteger factoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();
        AtomicInteger observedStaleDoubleRotations = new AtomicInteger();
        AtomicInteger observedLowerRightRotations = new AtomicInteger();
        AtomicInteger observedAncestorBalance = new AtomicInteger(Integer.MIN_VALUE);

        AtomicInteger ancestorAttemptCount = new AtomicInteger();
        AtomicInteger firstAncestorIncomingDirection =
                new AtomicInteger(Integer.MIN_VALUE);
        AtomicInteger secondAncestorIncomingDirection =
                new AtomicInteger(Integer.MIN_VALUE);
        AtomicInteger firstAttemptLeftRotationCount =
                new AtomicInteger(Integer.MIN_VALUE);
        AtomicInteger secondAttemptLeftRotationCount =
                new AtomicInteger(Integer.MIN_VALUE);

        ExecutorService executor = Executors.newFixedThreadPool(3);

        Future<?> insertFuture = null;
        Future<?> repairBFuture = null;
        Future<?> repairCFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (!Integer.valueOf(2).equals(insertedNode.key())) {
                return;
            }

            childPublished.countDown();

            printNode(
                    "key 2 is visible; insert A aborts before its own repair:",
                    map.rootSentinel.right);

            throw new AbortAfterPublication();
        });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (
                        current,
                        previousParent,
                        nextToBalance,
                        incomingRepairDirection
                ) -> {
                    /* Repair B: stale left-right rotation at 30. */
                    if (Integer.valueOf(30).equals(current.key())
                            && previousParent == ancestor
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(20).equals(current.parent.key())
                            && ancestor.left == current.parent
                            && InstrumentedAvlTreeSupport
                            .getRotateLeftRightLockedCount() >= 1) {

                        int staleRotationObservation =
                                observedStaleDoubleRotations.incrementAndGet();

                        System.out.println(
                                "STALE_RELATION_HOOK"
                                        + " current=" + current.key()
                                        + " currentParent="
                                        + (current.parent == null
                                        ? "<no-node>"
                                        : current.parent.key())
                                        + " previousParent="
                                        + (previousParent == null
                                        ? "<no-node>"
                                        : previousParent.key())
                                        + " nextToBalance="
                                        + (nextToBalance == null
                                        ? "<no-node>"
                                        : nextToBalance.key())
                                        + " incomingDirection="
                                        + incomingRepairDirection
                                        + " leftRightRotations="
                                        + InstrumentedAvlTreeSupport
                                        .getRotateLeftRightLockedCount());

                        /*
                         * Open the latch before diagnostic assertions. If an assertion fails,
                         * the main thread retrieves the actual repairFuture exception.
                         */
                        repairBPausedAfterStaleRotation.countDown();

                        assertEquals(
                                1,
                                staleRotationObservation,
                                "stale double rotation was observed more than once");

                        assertEquals(
                                ancestor,
                                nextToBalance,
                                "repair B did not select ancestor 50 as continuation");

                        assertTrue(
                                current != nextToBalance.left
                                        && current != nextToBalance.right
                                        && current != nextToBalance,
                                "test did not create the unexpected current-to-next relation");

                        assertEquals(
                                -1,
                                incomingRepairDirection,
                                "unexpected incoming direction before ancestor retry");

                        printNode(
                                "repair B selected ancestor 50 from an unexpected "
                                        + "relation and is paused:",
                                map.rootSentinel.right);

                        awaitOrFail(
                                releaseRepairB,
                                "repair B release after stale rotation");

                        return;
                    }

                    /* Repair C: repair the lower path, then abort before 50. */
                    if (Integer.valueOf(10).equals(current.key())
                            && previousParent != null
                            && Integer.valueOf(20).equals(previousParent.key())
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(5).equals(current.parent.key())
                            && InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1) {

                        assertEquals(
                                1,
                                observedLowerRightRotations.incrementAndGet(),
                                "lower right rotation was observed more than once");

                        int ancestorBalance =
                                calculateActualHeight(ancestor.left)
                                        - calculateActualHeight(ancestor.right);

                        observedAncestorBalance.set(ancestorBalance);
                        repairCStoppedAfterLowerRotation.countDown();

                        if (ancestorBalance != -2) {
                            throw new AssertionError(
                                    "repair C did not expose ancestor balance -2; "
                                            + "actual=" + ancestorBalance);
                        }

                        throw new AbortLowerRepairBeforeAncestor();
                    }

                    if (!Integer.valueOf(50).equals(current.key())) {
                        return;
                    }

                    int attempt = ancestorAttemptCount.incrementAndGet();
                    int leftRotationCount =
                            InstrumentedAvlTreeSupport.getRotateLeftLockedCount();

                    if (attempt == 1) {
                        firstAncestorIncomingDirection.set(
                                incomingRepairDirection);
                        firstAttemptLeftRotationCount.set(leftRotationCount);

                        assertEquals(
                                -1,
                                incomingRepairDirection,
                                "unexpected relation did not carry stale direction -1");


                        printNode(
                                "first ancestor attempt kept stale direction -1, "
                                        + "suppressed left rotation, and selected retry:",
                                map.rootSentinel.right);
                    } else if (attempt == 2) {
                        secondAncestorIncomingDirection.set(
                                incomingRepairDirection);
                        secondAttemptLeftRotationCount.set(leftRotationCount);

                        assertEquals(
                                0,
                                incomingRepairDirection,
                                "retry did not reset direction to unrestricted 0");

                        assertTrue(
                                leftRotationCount >= 1,
                                "unrestricted retry did not perform the left rotation");

                        printNode(
                                "second ancestor attempt retried unrestricted and "
                                        + "performed the required left rotation:",
                                map.rootSentinel.right);
                    }
                });

        System.out.println("===========================================");
        printNode(
                "before testing stale direction on unexpected repair relation:",
                map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            2,
                            () -> {
                                assertEquals(
                                        1,
                                        factoryCalls.incrementAndGet());

                                factoryEntered.countDown();

                                awaitOrFail(
                                        releaseFactory,
                                        "insert A factory release");

                                return "2";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();
                                throw new AssertionError(
                                        "insert A unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    factoryEntered.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert A did not reach the ValueFactory trap");

            assertFalse(
                    insertFuture.isDone(),
                    "insert A completed before the factory was released");

            assertNull(
                    insertTarget.left,
                    "key 2 was published before the factory release");

            repairBFuture = executor.submit(() ->
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(innerHeavyGrandchild));

            Future<?> repairBToCheck = repairBFuture;

            assertThrows(
                    TimeoutException.class,
                    () -> repairBToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "repair B unexpectedly completed while node 5 was write-locked");

            releaseFactory.countDown();

            assertTrue(
                    childPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "key 2 was not published");

            final Future<?> insertFutureFinal = insertFuture;
            ExecutionException insertFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> insertFutureFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));

            assertTrue(
                    insertFailure.getCause() instanceof AbortAfterPublication,
                    "unexpected insert A failure: " + insertFailure.getCause());

            boolean repairBReachedPause =
                    repairBPausedAfterStaleRotation.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            if (!repairBReachedPause && repairBFuture.isDone()) {
                final Future<?> repairBFutureFinal = repairBFuture;

                repairBFutureFinal.get(
                        COMPLETION_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS);

                throw new AssertionError(
                        "repair B completed normally without reaching the "
                                + "post-stale-rotation pause");
            }

            assertTrue(
                    repairBReachedPause,
                    "repair B remained active but did not reach the "
                            + "post-stale-rotation pause");

            if (repairBFuture.isDone()) {
                final Future<?> repairBFutureFinal = repairBFuture;

                repairBFutureFinal.get(
                        COMPLETION_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS);

                throw new AssertionError(
                        "repair B completed normally instead of remaining "
                                + "paused after the stale rotation");
            }

            AvlTree.Node<Integer, String> insertedTwo = insertTarget.left;

            repairCFuture = executor.submit(() ->
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(insertedTwo));

            assertTrue(
                    repairCStoppedAfterLowerRotation.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "repair C did not stop after lower-path repair");

            Future<?> repairCFutureFinal = repairCFuture;
            ExecutionException repairCFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> repairCFutureFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));

            assertTrue(
                    repairCFailure.getCause()
                            instanceof AbortLowerRepairBeforeAncestor,
                    "unexpected repair C failure: " + repairCFailure.getCause());

            assertEquals(-2, observedAncestorBalance.get());

            releaseRepairB.countDown();

            repairBFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            releaseRepairB.countDown();

            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }
            if (repairBFuture != null && !repairBFuture.isDone()) {
                repairBFuture.cancel(true);
            }
            if (repairCFuture != null && !repairCFuture.isDone()) {
                repairCFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "stale-direction test workers did not terminate");
        }

        printNode(
                "after stale direction was recovered by unrestricted retry:",
                map.rootSentinel.right);

        assertEquals(1, factoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(1, observedStaleDoubleRotations.get());
        assertEquals(1, observedLowerRightRotations.get());
        assertEquals(-2, observedAncestorBalance.get());


        assertEquals(-1, firstAncestorIncomingDirection.get());

        assertEquals(39, map.size());

        List<Integer> expectedKeys = new ArrayList<>(39);
        expectedKeys.addAll(List.of(2, 5, 10, 20, 25, 30, 40, 50));
        for (int key = 60; key <= 90; key++) {
            expectedKeys.add(key);
        }

        assertEquals(expectedKeys, keysInOrder(map));
        assertEquals("2", map.findInTree(2));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());
        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());
        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }



    @Test
    void staleDoubleRotationStillPropagatesRepairToUnbalancedAncestor()
            throws Exception {

        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                         50 (h=6)
        //                        /        \
        //                  30 (h=4)       perfect subtree (h=5)
        //                  /  \
        //            10 (h=3)  40 (h=1)
        //            /  \
        //        5 (h=1) 20 (h=2)
        //                    \
        //                    25 (h=1)
        //
        // Insert A publishes key 2 and is intentionally aborted before its own
        // repair. Repair B is already waiting and therefore performs the stale
        // left-right rotation at 30. Repair B then pauses, after lock release,
        // before continuing to ancestor 50.
        //
        // While B is paused, Repair C starts at key 2 and repairs the lower path.
        // C performs the required right rotation at 10. Its post-rebalance hook
        // then aborts C before C can continue to ancestor 50. At that exact point:
        //
        //     actual height(50.left)  = 3
        //     actual height(50.right) = 5
        //     actual balance(50)      = -2
        //
        // Finally B is released. B must carry its already selected continuation
        // to ancestor 50 and repair the newly exposed ancestor imbalance.

        AvlTree.Node<Integer, String> ancestor =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        50,
                        "50",
                        null,
                        6);

        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        ancestor,
                        null,
                        30,
                        "30",
                        null,
                        4);

        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot,
                        null,
                        10,
                        "10",
                        null,
                        3);

        AvlTree.Node<Integer, String> repairRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot,
                        null,
                        40,
                        "40",
                        null,
                        1);

        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairLeft,
                        null,
                        5,
                        "5",
                        null,
                        1);

        AvlTree.Node<Integer, String> innerHeavyChild =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairLeft,
                        null,
                        20,
                        "20",
                        null,
                        2);

        AvlTree.Node<Integer, String> innerHeavyGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        innerHeavyChild,
                        null,
                        25,
                        "25",
                        null,
                        1);

        AvlTree.Node<Integer, String> tallRightSubtree =
                buildPerfectSubtree(
                        ancestor,
                        60,
                        90);

        map.rootSentinel.right = ancestor;
        ancestor.left = repairRoot;
        ancestor.right = tallRightSubtree;
        repairRoot.left = repairLeft;
        repairRoot.right = repairRight;
        repairLeft.left = insertTarget;
        repairLeft.right = innerHeavyChild;
        innerHeavyChild.right = innerHeavyGrandchild;

        assertEquals(5, calculateActualHeight(tallRightSubtree));
        assertEquals(4, calculateActualHeight(repairRoot));
        assertEquals(
                -1,
                calculateActualHeight(ancestor.left)
                        - calculateActualHeight(ancestor.right));

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch childPublished = new CountDownLatch(1);
        CountDownLatch repairBPausedAfterStaleRotation = new CountDownLatch(1);
        CountDownLatch releaseRepairB = new CountDownLatch(1);
        CountDownLatch repairCStoppedAfterLowerRotation = new CountDownLatch(1);

        AtomicInteger factoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();
        AtomicInteger observedStaleDoubleRotations = new AtomicInteger();
        AtomicInteger observedLowerRightRotations = new AtomicInteger();
        AtomicInteger observedAncestorBalance = new AtomicInteger(Integer.MIN_VALUE);

        ExecutorService executor = Executors.newFixedThreadPool(3);

        Future<?> insertFuture = null;
        Future<?> repairBFuture = null;
        Future<?> repairCFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (!Integer.valueOf(2).equals(insertedNode.key())) {
                return;
            }

            childPublished.countDown();

            printNode(
                    "key 2 is visible, but insert A is aborted before height "
                            + "propagation and repair:",
                    map.rootSentinel.right);

            throw new AbortAfterPublication();
        });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (
                        current,
                        previousParent,
                        nextToBalance,
                        incomingRepairDirection
                ) -> {
                    /*
                     * Repair B: stale left-right rotation at 30.
                     * After rotation, current 30 is below key 20 and B has already
                     * chosen its continuation, but has not started that iteration.
                     */
                    if (Integer.valueOf(30).equals(current.key())
                            && previousParent == ancestor
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(20).equals(current.parent.key())
                            && ancestor.left == current.parent
                            && InstrumentedAvlTreeSupport
                            .getRotateLeftRightLockedCount() >= 1) {

                        assertEquals(
                                1,
                                observedStaleDoubleRotations.incrementAndGet(),
                                "stale double rotation was observed more than once");

                        printNode(
                                "repair B completed the stale left-right rotation "
                                        + "and is paused before ancestor repair:",
                                map.rootSentinel.right);

                        repairBPausedAfterStaleRotation.countDown();

                        awaitOrFail(
                                releaseRepairB,
                                "repair B release after stale rotation");

                        return;
                    }

                    /*
                     * Repair C: right rotation at 10 repairs the lower path.
                     * Stop C after lock release, before C can continue to 20/50.
                     */
                    if (Integer.valueOf(10).equals(current.key())
                            && previousParent != null
                            && Integer.valueOf(20).equals(previousParent.key())
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(5).equals(current.parent.key())
                            && InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1) {

                        assertEquals(
                                1,
                                observedLowerRightRotations.incrementAndGet(),
                                "lower right rotation was observed more than once");

                        int ancestorBalance =
                                calculateActualHeight(ancestor.left)
                                        - calculateActualHeight(ancestor.right);

                        observedAncestorBalance.set(ancestorBalance);

                        printNode(
                                "repair C repaired the lower path; ancestor 50 is "
                                        + "now intentionally left for repair B, "
                                        + "balance=" + ancestorBalance + ":",
                                map.rootSentinel.right);

                        repairCStoppedAfterLowerRotation.countDown();

                        if (ancestorBalance != -2) {
                            throw new AssertionError(
                                    "repair C did not expose the expected ancestor "
                                            + "balance -2; actual=" + ancestorBalance);
                        }

                        throw new AbortLowerRepairBeforeAncestor();
                    }
                });

        System.out.println("===========================================");

        printNode(
                "before stale rotation and controlled lower repair:",
                map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            2,
                            () -> {
                                assertEquals(
                                        1,
                                        factoryCalls.incrementAndGet());

                                factoryEntered.countDown();

                                awaitOrFail(
                                        releaseFactory,
                                        "insert A factory release");

                                return "2";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "insert A unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    factoryEntered.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert A did not reach the ValueFactory trap");

            assertFalse(
                    insertFuture.isDone(),
                    "insert A completed before the factory was released");

            assertNull(
                    insertTarget.left,
                    "key 2 was published before the factory release");

            repairBFuture = executor.submit(() ->
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairRoot));

            Future<?> repairBToCheck = repairBFuture;

            assertThrows(
                    TimeoutException.class,
                    () -> repairBToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "repair B unexpectedly completed while node 5 was write-locked");

            releaseFactory.countDown();

            assertTrue(
                    childPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "key 2 was not published");

            Future<?> insertFutureFinal = insertFuture;
            ExecutionException insertFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> insertFutureFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));

            assertTrue(
                    insertFailure.getCause() instanceof AbortAfterPublication,
                    "unexpected insert A failure: "
                            + insertFailure.getCause());

            assertEquals(
                    2,
                    insertTarget.left.key(),
                    "key 2 was not visible after insert A abort");

            assertTrue(
                    repairBPausedAfterStaleRotation.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "repair B did not reach the post-stale-rotation pause");

            assertFalse(
                    repairBFuture.isDone(),
                    "repair B completed while its post-rotation hook was blocked");

            AvlTree.Node<Integer, String> insertedTwo = insertTarget.left;

            repairCFuture = executor.submit(() ->
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(insertedTwo));

            assertTrue(
                    repairCStoppedAfterLowerRotation.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "repair C did not reach the controlled stop after lower repair");

            Future<?> repairCFutureFinal = repairCFuture;
            ExecutionException repairCFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> repairCFutureFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));

            assertTrue(
                    repairCFailure.getCause()
                            instanceof AbortLowerRepairBeforeAncestor,
                    "unexpected repair C failure: "
                            + repairCFailure.getCause());

            assertEquals(
                    -2,
                    observedAncestorBalance.get(),
                    "repair C did not expose ancestor balance -2");

            assertFalse(
                    repairBFuture.isDone(),
                    "repair B completed before being released to repair ancestor 50");

            releaseRepairB.countDown();

            repairBFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            releaseRepairB.countDown();

            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }

            if (repairBFuture != null && !repairBFuture.isDone()) {
                repairBFuture.cancel(true);
            }

            if (repairCFuture != null && !repairCFuture.isDone()) {
                repairCFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "three-repair test workers did not terminate");
        }

        printNode(
                "after repair B resumed and handled ancestor 50:",
                map.rootSentinel.right);

        assertEquals(1, factoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(1, observedStaleDoubleRotations.get());
        assertEquals(1, observedLowerRightRotations.get());
        assertEquals(-2, observedAncestorBalance.get());

        assertTrue(
                InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount() >= 1,
                "expected the stale left-right double rotation");

        assertTrue(
                InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1,
                "expected the lower right rotation from repair C");

        assertEquals(39, map.size());

        List<Integer> expectedKeys = new ArrayList<>(39);
        expectedKeys.addAll(List.of(2, 5, 10, 20, 25, 30, 40, 50));
        for (int key = 60; key <= 90; key++) {
            expectedKeys.add(key);
        }

        assertEquals(expectedKeys, keysInOrder(map));
        assertEquals("2", map.findInTree(2));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());

        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());

        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);

        AvlTreeValidator.validateTree(map);
    }



    private static AvlTree.Node<Integer, String> buildPerfectSubtree(
            AvlTree.Node<Integer, String> parent,
            int minimumKey,
            int maximumKey
    ) {
        if (minimumKey > maximumKey) {
            return null;
        }

        int middleKey = (minimumKey + maximumKey) >>> 1;

        AvlTree.Node<Integer, String> node =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        parent,
                        null,
                        middleKey,
                        String.valueOf(middleKey),
                        null,
                        1);

        node.left = buildPerfectSubtree(
                node,
                minimumKey,
                middleKey - 1);

        node.right = buildPerfectSubtree(
                node,
                middleKey + 1,
                maximumKey);

        node.height = Math.max(
                storedHeight(node.left),
                storedHeight(node.right)
        ) + 1;

        return node;
    }

    @Test
    void waitingRepairUsesStaleHeightForDoubleRotationClassification()
            throws Exception {

        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 30 (h=4)
        //                /  \
        //          10 (h=3)  40 (h=1)
        //          /  \
        //      5 (h=1) 20 (h=2)
        //                  \
        //                  25 (h=1)
        //
        // Based on the stored heights, repairing 30 requires a left-right
        // double rotation because the stored height of node 20 is greater than
        // the stored height of node 5.
        //
        // Insert A pauses in the ValueFactory while holding node 5's write lock.
        // Repair B starts at 30, locks 30 and 10, and then waits for node 5.
        // Insert A is released and publishes key 2 below node 5.
        //
        // Key 2 is structurally visible at this point, but the increased height
        // of node 5 has not yet been propagated. Repair B therefore classifies
        // the heavy child using the stale stored height of node 5 and selects a
        // left-right double rotation.
        //
        // The test characterizes this behavior by recording the parent of the
        // rotated-down node 30:
        //   parent 20 -> stale-height left-right double rotation
        //
        // Subsequent tests verify that the resulting repair obligations are
        // still propagated and completed correctly.

        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        30,
                        "30",
                        null,
                        4);

        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        10,
                        "10",
                        null,
                        3);

        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        40,
                        "40",
                        null,
                        1);

        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        5,
                        "5",
                        null,
                        1);

        AvlTree.Node<Integer, String> leftRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        20,
                        "20",
                        null,
                        2);

        AvlTree.Node<Integer, String> leftRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        leftRight,
                        null,
                        25,
                        "25",
                        null,
                        1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = insertTarget;
        left.right = leftRight;
        leftRight.right = leftRightRight;

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch rootRebalanceCompleted = new CountDownLatch(1);

        AtomicInteger factoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();
        AtomicInteger observedRotatedDownParentKey =
                new AtomicInteger(Integer.MIN_VALUE);
        AtomicInteger observedRootRebalanceCalls = new AtomicInteger();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<?> insertFuture = null;
        Future<?> repairFuture = null;

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (
                        current,
                        previousParent,
                        nextToBalance,
                        incomingRepairDirection
                ) -> {
                    if (!Integer.valueOf(30).equals(current.key())) {
                        return;
                    }

                    if (previousParent != map.rootSentinel) {
                        return;
                    }

                    if (current.parent == previousParent) {
                        return;
                    }

                    assertEquals(
                            1,
                            observedRootRebalanceCalls.incrementAndGet(),
                            "root rebalance was observed more than once");

                    observedRotatedDownParentKey.set(
                            (Integer) current.parent.key());

                    printNode(
                            "root rebalance completed after the waiting insert "
                                    + "changed the heavy-child shape:",
                            map.rootSentinel.right);

                    rootRebalanceCompleted.countDown();
                });

        System.out.println("===========================================");

        printNode(
                "before a waiting insert changes double-rotation classification:",
                map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            2,
                            () -> {
                                assertEquals(
                                        1,
                                        factoryCalls.incrementAndGet());

                                factoryEntered.countDown();

                                awaitOrFail(
                                        releaseFactory,
                                        "classification-changing insert release");

                                return "2";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "classification-changing insert "
                                                + "unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    factoryEntered.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert did not reach the ValueFactory trap");

            assertFalse(
                    insertFuture.isDone(),
                    "insert completed before the factory was released");

            assertNull(
                    insertTarget.left,
                    "key 2 was published before the factory release");

            repairFuture = executor.submit(() ->
                    InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(root));

            Future<?> repairFutureToCheck = repairFuture;

            assertThrows(
                    TimeoutException.class,
                    () -> repairFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "repair unexpectedly completed while node 5 was write-locked");

            assertEquals(
                    0,
                    InstrumentedAvlTreeSupport.getRotateRightLockedCount(),
                    "right rotation occurred before the insert was released");

            assertEquals(
                    0,
                    InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount(),
                    "left-right rotation occurred before the insert was released");

            releaseFactory.countDown();

            assertTrue(
                    rootRebalanceCompleted.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "root repair did not complete a rotation");

            insertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);

            repairFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();

            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }

            if (repairFuture != null && !repairFuture.isDone()) {
                repairFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "rotation-classification test workers did not terminate");
        }

        printNode(
                "after the repair reevaluated the current heavy-child shape:",
                map.rootSentinel.right);

        assertEquals(1, factoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(1, observedRootRebalanceCalls.get());

        assertEquals(
                20,
                observedRotatedDownParentKey.get(),
                "stale stored height should select the left-right rotation");

        assertEquals(
                1,
                InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount(),
                "expected exactly one stale left-right rotation");

        assertTrue(
                InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1,
                "expected the insert repair to perform the later lower right rotation");

        assertEquals(7, map.size());

        assertEquals(
                List.of(2, 5, 10, 20, 25, 30, 40),
                keysInOrder(map));

        assertEquals("2", map.findInTree(2));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());

        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());

        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);

        AvlTreeValidator.validateTree(map);
    }


    @Test
    void repairContinuesCorrectlyAfterForeignLeftRotationChangesAncestorPath()
            throws Exception {
        // pre-broken start tree, relies on heal-on-pass
        InstrumentedAvlTreeSupport.setConservativeRepair(true);

        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //          30 (h=4)
        //         /  \
        //   10 (h=1)  50 (h=3)
        //             /  \
        //       40 (h=1)  60 (h=2)
        //                     \
        //                     70 (h=1)
        //
        // Insert A publishes 75 below 70 and pauses before its repair.
        // Insert B publishes 35 below 40 and performs a left rotation at 30.
        // Repair B then pauses after the rotation and after lock release, but
        // before applying its continuation decision. Insert A repairs through
        // the already changed ancestor path while B remains paused.

        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        30,
                        "30",
                        null,
                        4);

        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        10,
                        "10",
                        null,
                        1);

        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        50,
                        "50",
                        null,
                        3);

        AvlTree.Node<Integer, String> secondInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        right,
                        null,
                        40,
                        "40",
                        null,
                        1);

        AvlTree.Node<Integer, String> rightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        right,
                        null,
                        60,
                        "60",
                        null,
                        2);

        AvlTree.Node<Integer, String> firstInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        rightRight,
                        null,
                        70,
                        "70",
                        null,
                        1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        right.left = secondInsertTarget;
        right.right = rightRight;
        rightRight.right = firstInsertTarget;

        CountDownLatch firstChildPublished =
                new CountDownLatch(1);

        CountDownLatch releaseFirstRepair =
                new CountDownLatch(1);

        CountDownLatch secondChildPublished =
                new CountDownLatch(1);

        CountDownLatch foreignRotationCompleted =
                new CountDownLatch(1);

        CountDownLatch releaseRotatingRepair =
                new CountDownLatch(1);

        AtomicInteger firstFactoryCalls =
                new AtomicInteger();

        AtomicInteger secondFactoryCalls =
                new AtomicInteger();

        AtomicInteger unexpectedUpdateCalls =
                new AtomicInteger();

        AtomicInteger postRotationHookCalls =
                new AtomicInteger();

        AtomicInteger observedIncomingDirection =
                new AtomicInteger(Integer.MIN_VALUE);

        AtomicInteger observedNextToBalanceKey =
                new AtomicInteger(Integer.MIN_VALUE);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        Future<?> firstInsertFuture = null;
        Future<?> secondInsertFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (Integer.valueOf(75).equals(insertedNode.key())) {
                firstChildPublished.countDown();

                printNode(
                        "insert A published 75 and is paused before repair:",
                        map.rootSentinel.right);

                awaitOrFail(
                        releaseFirstRepair,
                        "insert A repair release");
            } else if (Integer.valueOf(35).equals(insertedNode.key())) {
                secondChildPublished.countDown();

                printNode(
                        "insert B published 35 and starts the foreign repair:",
                        map.rootSentinel.right);
            }
        });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (
                        current,
                        previousParent,
                        nextToBalance,
                        incomingRepairDirection
                ) -> {
                    /*
                     * rotateLeftLocked(...) changes the root edge conventionally:
                     *
                     * Before rotation:
                     *     previousParent -> current(30)
                     *                         \
                     *                         right(50)
                     *
                     * After rotation:
                     *     previousParent -> right(50)
                     *                       /
                     *                 current(30)
                     */
                    if (!Integer.valueOf(30).equals(current.key())) {
                        return;
                    }

                    if (previousParent != map.rootSentinel) {
                        return;
                    }

                    if (current.parent == previousParent) {
                        return;
                    }

                    if (!Integer.valueOf(50).equals(current.parent.key())) {
                        return;
                    }

                    if (map.rootSentinel.right == current) {
                        return;
                    }

                    if (!Integer.valueOf(50).equals(map.rootSentinel.right.key())) {
                        return;
                    }

                    if (map.rootSentinel.right != current.parent) {
                        return;
                    }

                    if (InstrumentedAvlTreeSupport.getRotateLeftLockedCount() < 1) {
                        return;
                    }

                    assertEquals(
                            1,
                            postRotationHookCalls.incrementAndGet(),
                            "post-rotation hook ran more than once for the root rotation");

                    assertEquals(
                            map.rootSentinel,
                            previousParent,
                            "unexpected previous parent for rotated key 30");

                    assertEquals(
                            30,
                            current.key(),
                            "rotated-down current node should still contain key 30");

                    assertEquals(
                            50,
                            current.parent.key(),
                            "rotated-down key 30 should now be below key 50");

                    assertEquals(
                            current.parent,
                            map.rootSentinel.right,
                            "key 50 should be the new root node");

                    observedIncomingDirection.set(
                            incomingRepairDirection);

                    observedNextToBalanceKey.set(
                            nextToBalance == null || nextToBalance.key() == null
                                    ? Integer.MIN_VALUE
                                    : (Integer) nextToBalance.key());

                    printNode(
                            "foreign left rotation completed; repair B is paused "
                                    + "before its continuation decision is applied:",
                            map.rootSentinel.right);

                    foreignRotationCompleted.countDown();

                    awaitOrFail(
                            releaseRotatingRepair,
                            "foreign left-rotating repair release");
                });

        System.out.println("===========================================");

        printNode(
                "before foreign left rotation changes insert A's ancestor path:",
                map.rootSentinel.right);

        try {
            firstInsertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            75,
                            () -> {
                                assertEquals(
                                        1,
                                        firstFactoryCalls.incrementAndGet());

                                return "75";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "insert A unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    firstChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert A did not publish key 75");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed before its repair was released");

            assertEquals(
                    75,
                    firstInsertTarget.right.key(),
                    "key 75 was not published below key 70");

            secondInsertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            35,
                            () -> {
                                assertEquals(
                                        1,
                                        secondFactoryCalls.incrementAndGet());

                                return "35";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "insert B unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    secondChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert B did not publish key 35");

            assertEquals(
                    35,
                    secondInsertTarget.left.key(),
                    "key 35 was not published below key 40");

            boolean foreignRotationObserved =
                    foreignRotationCompleted.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            if (!foreignRotationObserved && secondInsertFuture.isDone()) {
                secondInsertFuture.get(
                        COMPLETION_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS);

                throw new AssertionError(
                        "insert B completed normally without reaching the "
                                + "expected post-left-rotation hook");
            }

            assertTrue(
                    foreignRotationObserved,
                    "insert B remained active but did not reach the "
                            + "expected post-left-rotation hook");

            assertFalse(
                    secondInsertFuture.isDone(),
                    "insert B completed while its post-left-rotation hook was blocked");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed before being released");

            releaseFirstRepair.countDown();

            firstInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);

            printNode(
                    "insert A completed repair on the changed ancestor path "
                            + "while repair B remained paused:",
                    map.rootSentinel.right);

            assertEquals(
                    50,
                    map.rootSentinel.right.key(),
                    "insert A invalidated the foreign left rotation");

            assertEquals(
                    1,
                    postRotationHookCalls.get(),
                    "expected exactly one observed foreign left rotation");

            System.out.println(
                    "post-left-rotation diagnostic: incomingRepairDirection="
                            + observedIncomingDirection.get()
                            + ", nextToBalanceKey="
                            + observedNextToBalanceKey.get());

            releaseRotatingRepair.countDown();

            secondInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFirstRepair.countDown();
            releaseRotatingRepair.countDown();

            if (firstInsertFuture != null
                    && !firstInsertFuture.isDone()) {

                firstInsertFuture.cancel(true);
            }

            if (secondInsertFuture != null
                    && !secondInsertFuture.isDone()) {

                secondInsertFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "foreign-left-rotation test workers did not terminate");
        }

        printNode(
                "after both repairs completed on the changed ancestor path:",
                map.rootSentinel.right);

        assertEquals(1, firstFactoryCalls.get());
        assertEquals(1, secondFactoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(1, postRotationHookCalls.get());

        assertTrue(
                InstrumentedAvlTreeSupport.getRotateLeftLockedCount() >= 1,
                "expected at least one left rotation");

        assertEquals(8, map.size());

        assertEquals(
                List.of(10, 30, 35, 40, 50, 60, 70, 75),
                keysInOrder(map));

        assertEquals("35", map.findInTree(35));
        assertEquals("75", map.findInTree(75));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());

        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());

        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);

        AvlTreeValidator.validateTree(map);
    }

    @Test
    void repairContinuesCorrectlyAfterForeignRotationChangesAncestorPath()
            throws Exception {
        // pre-broken start tree, relies on heal-on-pass
        InstrumentedAvlTreeSupport.setConservativeRepair(true);

        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 50 (h=4)
        //                /  \
        //          30 (h=3)  70 (h=1)
        //          /  \
        //    20 (h=2)  40 (h=1)
        //    /
        //  10 (h=1)
        //
        // Insert A publishes 5 below 10 and pauses before its repair.
        //
        // Insert B publishes 45 below 40 and performs a right rotation at 50:
        //
        //                 30
        //                /  \
        //              20    50
        //             /     /  \
        //           10     40   70
        //          /         \
        //         5          45
        //
        // Repair B pauses after the rotation, after lock release, but before its
        // next repair iteration. Insert A then repairs through the changed path.

        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        50,
                        "50",
                        null,
                        4);

        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        30,
                        "30",
                        null,
                        3);

        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        70,
                        "70",
                        null,
                        1);

        AvlTree.Node<Integer, String> leftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        20,
                        "20",
                        null,
                        2);

        AvlTree.Node<Integer, String> secondInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        40,
                        "40",
                        null,
                        1);

        AvlTree.Node<Integer, String> firstInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        leftLeft,
                        null,
                        10,
                        "10",
                        null,
                        1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = leftLeft;
        left.right = secondInsertTarget;
        leftLeft.left = firstInsertTarget;

        CountDownLatch firstChildPublished =
                new CountDownLatch(1);

        CountDownLatch releaseFirstRepair =
                new CountDownLatch(1);

        CountDownLatch secondChildPublished =
                new CountDownLatch(1);

        CountDownLatch foreignRotationCompleted =
                new CountDownLatch(1);

        CountDownLatch releaseRotatingRepair =
                new CountDownLatch(1);

        AtomicInteger firstFactoryCalls =
                new AtomicInteger();

        AtomicInteger secondFactoryCalls =
                new AtomicInteger();

        AtomicInteger unexpectedUpdateCalls =
                new AtomicInteger();

        AtomicInteger postRotationHookCalls =
                new AtomicInteger();

        AtomicInteger observedIncomingDirection =
                new AtomicInteger(Integer.MIN_VALUE);

        AtomicInteger observedNextToBalanceKey =
                new AtomicInteger(Integer.MIN_VALUE);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        Future<?> firstInsertFuture = null;
        Future<?> secondInsertFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (Integer.valueOf(5).equals(insertedNode.key())) {
                firstChildPublished.countDown();

                printNode(
                        "insert A published 5 and is paused before repair:",
                        map.rootSentinel.right);

                awaitOrFail(
                        releaseFirstRepair,
                        "insert A repair release");
            } else if (Integer.valueOf(45).equals(insertedNode.key())) {
                secondChildPublished.countDown();

                printNode(
                        "insert B published 45 and starts the foreign repair:",
                        map.rootSentinel.right);
            }
        });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (
                        current,
                        previousParent,
                        nextToBalance,
                        incomingRepairDirection
                ) -> {

                    System.out.println(
                            "LOCAL_REBALANCE_HOOK"
                                    + " current=" + current.key()
                                    + " previousParent="
                                    + (previousParent == null
                                    ? "<no-node>"
                                    : previousParent.key() == null
                                    ? "<rootSentinel>"
                                    : previousParent.key())
                                    + " currentParent="
                                    + (current.parent == null
                                    ? "<no-node>"
                                    : current.parent.key() == null
                                    ? "<rootSentinel>"
                                    : current.parent.key())
                                    + " nextToBalance="
                                    + (nextToBalance == null
                                    ? "<no-node>"
                                    : nextToBalance.key() == null
                                    ? "<rootSentinel>"
                                    : nextToBalance.key())
                                    + " incomingDirection="
                                    + incomingRepairDirection
                                    + " rightRotations="
                                    + InstrumentedAvlTreeSupport
                                    .getRotateRightLockedCount());

                    /*
                     * Active rotateRightLocked(...) changes node identities conventionally:
                     *
                     * Before rotation:
                     *     previousParent -> current(50)
                     *                       /
                     *                     left(30)
                     *
                     * After rotation:
                     *     previousParent -> left(30)
                     *                       \
                     *                       current(50)
                     *
                     * Therefore current still contains key 50, but its parent changed
                     * from rootSentinel to the node containing key 30.
                     */
                    if (!Integer.valueOf(50).equals(current.key())) {
                        return;
                    }

                    if (previousParent != map.rootSentinel) {
                        return;
                    }

                    if (current.parent == previousParent) {
                        return;
                    }

                    if (!Integer.valueOf(30).equals(current.parent.key())) {
                        return;
                    }

                    if (map.rootSentinel.right == current) {
                        return;
                    }

                    if (!Integer.valueOf(30).equals(map.rootSentinel.right.key())) {
                        return;
                    }

                    if (map.rootSentinel.right != current.parent) {
                        return;
                    }

                    if (InstrumentedAvlTreeSupport.getRotateRightLockedCount() < 1) {
                        return;
                    }

                    assertEquals(
                            1,
                            postRotationHookCalls.incrementAndGet(),
                            "post-rotation hook ran more than once for the root rotation");

                    assertEquals(
                            map.rootSentinel,
                            previousParent,
                            "unexpected previous parent for rotated key 50");

                    assertEquals(
                            50,
                            current.key(),
                            "rotated-down current node should still contain key 50");

                    assertEquals(
                            30,
                            current.parent.key(),
                            "rotated-down key 50 should now be below key 30");

                    assertEquals(
                            current.parent,
                            map.rootSentinel.right,
                            "key 30 should be the new root node");

                    assertEquals(
                            30,
                            map.rootSentinel.right.key(),
                            "foreign rotation did not install key 30 as root");


                    observedIncomingDirection.set(
                            incomingRepairDirection);

                    observedNextToBalanceKey.set(
                            nextToBalance == null || nextToBalance.key() == null
                                    ? Integer.MIN_VALUE
                                    : (Integer) nextToBalance.key());

                    printNode(
                            "foreign rotation completed; repair B is paused "
                                    + "before its continuation decision is applied:",
                            map.rootSentinel.right);

                    foreignRotationCompleted.countDown();

                    awaitOrFail(
                            releaseRotatingRepair,
                            "foreign rotating repair release");
                });

        System.out.println("===========================================");

        printNode(
                "before foreign rotation changes insert A's ancestor path:",
                map.rootSentinel.right);

        try {
            firstInsertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            5,
                            () -> {
                                assertEquals(
                                        1,
                                        firstFactoryCalls.incrementAndGet());

                                return "5";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "insert A unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    firstChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert A did not publish key 5");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed before its repair was released");

            assertEquals(
                    5,
                    firstInsertTarget.left.key(),
                    "key 5 was not published below key 10");

            secondInsertFuture = executor.submit(() ->
                    map.insertIntoTree(
                            45,
                            () -> {
                                assertEquals(
                                        1,
                                        secondFactoryCalls.incrementAndGet());

                                return "45";
                            },
                            existing -> {
                                unexpectedUpdateCalls.incrementAndGet();

                                throw new AssertionError(
                                        "insert B unexpectedly used ValueUpdate");
                            }));

            assertTrue(
                    secondChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert B did not publish key 45");

            assertEquals(
                    45,
                    secondInsertTarget.right.key(),
                    "key 45 was not published below key 40");

            System.out.println(
                    "before waiting for foreign rotation:"
                            + " secondDone=" + secondInsertFuture.isDone()
                            + ", rightRotations="
                            + InstrumentedAvlTreeSupport.getRotateRightLockedCount());

            printNode(
                    "tree before waiting for foreign rotation:",
                    map.rootSentinel.right);

            boolean foreignRotationObserved =
                    foreignRotationCompleted.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            if (!foreignRotationObserved && secondInsertFuture.isDone()) {
                secondInsertFuture.get(
                        COMPLETION_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS);

                throw new AssertionError(
                        "insert B completed normally without reaching the "
                                + "expected post-rotation hook");
            }

            assertTrue(
                    foreignRotationObserved,
                    "insert B remained active but did not reach the "
                            + "expected post-rotation hook");

            assertFalse(
                    secondInsertFuture.isDone(),
                    "insert B completed while its post-rotation hook was blocked");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed before being released");

            /*
             * The foreign rotation is complete and its locks are released.
             * Insert A now starts its repair using the changed ancestor path,
             * while insert B remains paused before its next repair iteration.
             */
            releaseFirstRepair.countDown();

            firstInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);

            printNode(
                    "insert A completed repair on the changed ancestor path "
                            + "while repair B remained paused:",
                    map.rootSentinel.right);

            assertEquals(
                    30,
                    map.rootSentinel.right.key(),
                    "insert A invalidated the foreign rotation");

            assertEquals(
                    1,
                    postRotationHookCalls.get(),
                    "expected exactly one observed foreign rotation");

            /*
             * Do not require a specific nextToBalance value here. The hook records
             * the value for diagnostics, while final correctness is established
             * from the complete tree invariants.
             */
            System.out.println(
                    "post-rotation diagnostic: incomingRepairDirection="
                            + observedIncomingDirection.get()
                            + ", nextToBalanceKey="
                            + observedNextToBalanceKey.get());

            releaseRotatingRepair.countDown();

            secondInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFirstRepair.countDown();
            releaseRotatingRepair.countDown();

            if (firstInsertFuture != null
                    && !firstInsertFuture.isDone()) {

                firstInsertFuture.cancel(true);
            }

            if (secondInsertFuture != null
                    && !secondInsertFuture.isDone()) {

                secondInsertFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "foreign-rotation test workers did not terminate");
        }

        printNode(
                "after both repairs completed on the changed ancestor path:",
                map.rootSentinel.right);

        assertEquals(1, firstFactoryCalls.get());
        assertEquals(1, secondFactoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(1, postRotationHookCalls.get());

        assertTrue(
                InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1,
                "expected at least one right rotation");

        assertEquals(8, map.size());

        assertEquals(
                List.of(5, 10, 20, 30, 40, 45, 50, 70),
                keysInOrder(map));

        assertEquals("5", map.findInTree(5));
        assertEquals("45", map.findInTree(45));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());

        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());

        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);

        AvlTreeValidator.validateTree(map);
    }

    @Test
    void repairDoesNotLosePublishedHeightIncreaseBeforePropagation() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 40 (h=3)
        //                /  \
        //          20 (h=2)  50 (h=1)
        //          /  \
        //    10 (h=1)  30 (h=1)
        //
        // Insert A publishes 5 below 10 and pauses before propagating heights:
        //
        // stored:  10=1, 20=2, 40=3
        // actual:  10=2, 20=3, 40=4
        //
        // Insert B then publishes 35 below 30 and starts a foreign repair on
        // the same ancestor path. That repair initially encounters a mixture
        // of current structure and not-yet-propagated stored heights.

        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel,
                        null,
                        40,
                        "40",
                        null,
                        3);

        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        20,
                        "20",
                        null,
                        2);

        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        root,
                        null,
                        50,
                        "50",
                        null,
                        1);

        AvlTree.Node<Integer, String> firstInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        10,
                        "10",
                        null,
                        1);

        AvlTree.Node<Integer, String> secondInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        left,
                        null,
                        30,
                        "30",
                        null,
                        1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = firstInsertTarget;
        left.right = secondInsertTarget;

        CountDownLatch firstChildPublished = new CountDownLatch(1);
        CountDownLatch releaseFirstRepair = new CountDownLatch(1);
        CountDownLatch secondChildPublished = new CountDownLatch(1);

        AtomicInteger firstFactoryCalls = new AtomicInteger();
        AtomicInteger secondFactoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<?> firstInsertFuture = null;
        Future<?> secondInsertFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (Integer.valueOf(5).equals(insertedNode.key())) {
                firstChildPublished.countDown();

                printNode(
                        "insert A published 5, but stored heights are not propagated:",
                        map.rootSentinel.right);

                awaitOrFail(
                        releaseFirstRepair,
                        "insert A height-propagation release");
            } else if (Integer.valueOf(35).equals(insertedNode.key())) {
                secondChildPublished.countDown();

                printNode(
                        "insert B published 35 and starts a foreign repair:",
                        map.rootSentinel.right);
            }
        });

        System.out.println("===========================================");
        printNode(
                "before published height increase:",
                map.rootSentinel.right);

        try {
            firstInsertFuture = executor.submit(() -> map.insertIntoTree(
                    5,
                    () -> {
                        assertEquals(1, firstFactoryCalls.incrementAndGet());
                        return "5";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError(
                                "insert A unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    firstChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert A did not publish key 5");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed before height propagation was released");

            assertEquals(
                    5,
                    firstInsertTarget.left.key(),
                    "key 5 was not published below key 10");

            /*
             * The important diagnostic window:
             *
             * The new node is structurally visible, but its height increase has
             * not yet been propagated through 10, 20, and 40.
             */
            assertEquals(
                    1,
                    firstInsertTarget.height(),
                    "stored height of key 10 changed before repair");

            assertEquals(
                    2,
                    calculateActualHeight(firstInsertTarget),
                    "actual height of key 10 should include published key 5");

            assertEquals(
                    2,
                    left.height(),
                    "stored height of key 20 changed before repair");

            assertEquals(
                    3,
                    calculateActualHeight(left),
                    "actual height of key 20 should include published key 5");

            assertEquals(
                    3,
                    root.height(),
                    "stored height of key 40 changed before repair");

            assertEquals(
                    4,
                    calculateActualHeight(root),
                    "actual height of key 40 should include published key 5");

            int storedRootBalance =
                    storedHeight(root.left) - storedHeight(root.right);

            int actualRootBalance =
                    calculateActualHeight(root.left)
                            - calculateActualHeight(root.right);

            assertEquals(
                    1,
                    storedRootBalance,
                    "stored heights should still make root 40 appear balanced");

            assertEquals(
                    2,
                    actualRootBalance,
                    "visible structure should already make root 40 left-heavy");

            secondInsertFuture = executor.submit(() -> map.insertIntoTree(
                    35,
                    () -> {
                        assertEquals(1, secondFactoryCalls.incrementAndGet());
                        return "35";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError(
                                "insert B unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    secondChildPublished.await(
                            TRAP_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "insert B did not publish key 35");

            assertEquals(
                    35,
                    secondInsertTarget.right.key(),
                    "key 35 was not published below key 30");

            /*
             * Insert B has started its normal repair. The repair eventually needs
             * key 10 while insert A still holds key 10's write lock.
             */
            Future<?> secondFutureToCheck = secondInsertFuture;

            assertThrows(
                    TimeoutException.class,
                    () -> secondFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "foreign repair unexpectedly completed while the original "
                            + "height increase had not been propagated");

            assertFalse(
                    firstInsertFuture.isDone(),
                    "insert A completed while its publication hook was blocked");

            printNode(
                    "foreign repair is active while stored and actual heights differ:",
                    map.rootSentinel.right);

            releaseFirstRepair.countDown();

            firstInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);

            secondInsertFuture.get(
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } finally {
            releaseFirstRepair.countDown();

            if (firstInsertFuture != null && !firstInsertFuture.isDone()) {
                firstInsertFuture.cancel(true);
            }

            if (secondInsertFuture != null && !secondInsertFuture.isDone()) {
                secondInsertFuture.cancel(true);
            }

            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);

            assertTrue(
                    terminated,
                    "height-propagation test workers did not terminate");
        }

        printNode(
                "after both repairs propagated all visible height increases:",
                map.rootSentinel.right);

        assertEquals(1, firstFactoryCalls.get());
        assertEquals(1, secondFactoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());

        assertEquals(7, map.size());

        assertEquals(
                List.of(5, 10, 20, 30, 35, 40, 50),
                keysInOrder(map));

        assertEquals("5", map.findInTree(5));
        assertEquals("35", map.findInTree(35));

        assertStoredHeightsMatchActualHeights(
                map.getInternalRootForTest());

        assertNoBalanceFactorTwo(
                map.getInternalRootForTest());

        assertParentLinks(
                map.getInternalRootForTest(),
                map.rootSentinel);

        AvlTreeValidator.validateTree(map);
    }

    @Test
    void rightRotationWaitsForInsertPausedInLeftChildFactory() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //        30 (h=3)
        //       /
        //     20 (h=2)   <- insert target for key 25
        //     /
        //   10 (h=1)     <- repair starts here and needs 20 for rotation
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 30, "30", null, 3);
        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 20, "20", null, 2);
        AvlTree.Node<Integer, String> repairStart =
                new InstrumentedAvlTreeSupport.TestNode<>(insertTarget, null, 10, "10", null, 1);
        map.rootSentinel.right = root;
        root.left = insertTarget;
        insertTarget.left = repairStart;

        runInsertFactoryTrapScenario(
                map,
                25,
                "25",
                repairStart,
                List.of(10, 20, 25, 30));
    }

    @Test
    void leftRotationWaitsForInsertPausedInRightChildFactory() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //   10 (h=3)
        //      \
        //      20 (h=2)  <- insert target for key 15
        //         \
        //         30     <- repair starts here and needs 20 for rotation
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 10, "10", null, 3);
        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 20, "20", null, 2);
        AvlTree.Node<Integer, String> repairStart =
                new InstrumentedAvlTreeSupport.TestNode<>(insertTarget, null, 30, "30", null, 1);
        map.rootSentinel.right = root;
        root.right = insertTarget;
        insertTarget.right = repairStart;

        runInsertFactoryTrapScenario(
                map,
                15,
                "15",
                repairStart,
                List.of(10, 15, 20, 30));
    }

    @Test
    void leftRightRotationWaitsForInsertPausedInInnerGrandchildFactory() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //        30 (h=3)             <- double-rotation root
        //       /
        //     10 (h=2)
        //       \
        //       20 (h=1)              <- insert target for key 15
        //
        // Repair at 30 requires a left-right rotation. The rotation needs the
        // write-locked inner grandchild 20 and must therefore wait until the
        // trapped ValueFactory returns and publishes key 15.
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 30, "30", null, 3);
        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 10, "10", null, 2);
        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 20, "20", null, 1);

        map.rootSentinel.right = root;
        root.left = left;
        left.right = insertTarget;

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch repairStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> insertFuture = null;
        Future<?> repairFuture = null;

        System.out.println("===========================================");
        printNode("before left-right rotation:", map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() -> map.insertIntoTree(
                    15,
                    () -> {
                        factoryEntered.countDown();
                        printNode(
                                "factory entered: inner grandchild 20 is write-locked; key 15 is not published:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseFactory, "factory release");
                        return "15";
                    },
                    existing -> existing));

            assertTrue(
                    factoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert did not reach ValueFactory trap");
            assertFalse(insertFuture.isDone(), "insert completed while its factory was trapped");
            assertNull(insertTarget.left, "key 15 was published before ValueFactory returned");

            repairFuture = executor.submit(() -> {
                repairStarted.countDown();
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(root);
            });

            assertTrue(
                    repairStarted.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "repair task did not start");

            Future<?> repairFutureToCheck = repairFuture;
            assertThrows(
                    TimeoutException.class,
                    () -> repairFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "left-right repair unexpectedly completed while inner grandchild was write-locked");
            printNode(
                    "left-right repair is blocked on the write-locked inner grandchild:",
                    map.rootSentinel.right);

            releaseFactory.countDown();
            insertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            repairFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }
            if (repairFuture != null && !repairFuture.isDone()) {
                repairFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "left-right interleaving workers did not terminate");
        }

        printNode("after left-right rotation:", map.rootSentinel.right);
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertEquals(4, map.size());
        assertEquals(List.of(10, 15, 20, 30), keysInOrder(map));
        assertEquals("15", map.findInTree(15));
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void rightLeftRotationWaitsForInsertPausedInInnerGrandchildFactory() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //   10 (h=3)                  <- double-rotation root
        //      \
        //      30 (h=2)
        //      /
        //    20 (h=1)                 <- insert target for key 25
        //
        // Repair at 10 requires a right-left rotation. The rotation needs the
        // write-locked inner grandchild 20 and must therefore wait until the
        // trapped ValueFactory returns and publishes key 25.
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 10, "10", null, 3);
        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 30, "30", null, 2);
        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(right, null, 20, "20", null, 1);

        map.rootSentinel.right = root;
        root.right = right;
        right.left = insertTarget;

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch repairStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> insertFuture = null;
        Future<?> repairFuture = null;

        System.out.println("===========================================");
        printNode("before right-left rotation:", map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() -> map.insertIntoTree(
                    25,
                    () -> {
                        factoryEntered.countDown();
                        printNode(
                                "factory entered: inner grandchild 20 is write-locked; key 25 is not published:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseFactory, "factory release");
                        return "25";
                    },
                    existing -> existing));

            assertTrue(
                    factoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert did not reach ValueFactory trap");
            assertFalse(insertFuture.isDone(), "insert completed while its factory was trapped");
            assertNull(insertTarget.right, "key 25 was published before ValueFactory returned");

            repairFuture = executor.submit(() -> {
                repairStarted.countDown();
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(root);
            });

            assertTrue(
                    repairStarted.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "repair task did not start");

            Future<?> repairFutureToCheck = repairFuture;
            assertThrows(
                    TimeoutException.class,
                    () -> repairFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "right-left repair unexpectedly completed while inner grandchild was write-locked");
            printNode(
                    "right-left repair is blocked on the write-locked inner grandchild:",
                    map.rootSentinel.right);

            releaseFactory.countDown();
            insertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            repairFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }
            if (repairFuture != null && !repairFuture.isDone()) {
                repairFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "right-left interleaving workers did not terminate");
        }

        printNode("after right-left rotation:", map.rootSentinel.right);
        //assertEquals(20, map.rootSentinel.right.key(), "right-left rotation did not produce expected root");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertEquals(4, map.size());
        assertEquals(List.of(10, 20, 25, 30), keysInOrder(map));
        assertEquals("25", map.findInTree(25));
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void upperRotationCompletesWhileInsertIsPausedBelowRotationLockSet() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 50 (h=4)  <- upper rotation root
        //                /  \
        //          30 (h=3)  70
        //          /  \
        //    20 (h=2)  40          <- repair starts here and ascends to 50
        //    /
        //  10 (h=1)                <- insert target for key 5; not in the
        //                              immediate lock set of the rotation at 50
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 30, "30", null, 3);
        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> leftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 20, "20", null, 2);
        AvlTree.Node<Integer, String> repairStart =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 40, "40", null, 1);
        AvlTree.Node<Integer, String> insertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(leftLeft, null, 10, "10", null, 1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = leftLeft;
        left.right = repairStart;
        leftLeft.left = insertTarget;

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch repairStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> insertFuture = null;
        Future<?> repairFuture = null;

        System.out.println("===========================================");
        printNode("before:", map.rootSentinel.right);

        try {
            insertFuture = executor.submit(() -> map.insertIntoTree(
                    5,
                    () -> {
                        factoryEntered.countDown();
                        printNode(
                                "factory entered: insert target 10 is write-locked; key 5 is not published:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseFactory, "factory release");
                        return "5";
                    },
                    existing -> existing));

            assertTrue(
                    factoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert did not reach ValueFactory trap");
            assertFalse(insertFuture.isDone(), "insert completed while its factory was trapped");
            assertNull(insertTarget.left, "new child was published before ValueFactory returned");

            repairFuture = executor.submit(() -> {
                repairStarted.countDown();
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairStart);
            });

            assertTrue(
                    repairStarted.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "repair task did not start");

            // Unlike the first two tests, this repair must be able to finish:
            // the upper rotation does not require the write-locked node 10.
            repairFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertFalse(insertFuture.isDone(), "insert completed before the factory was released");
            assertNull(insertTarget.left, "new child was published while ValueFactory was blocked");
            assertEquals(30, map.rootSentinel.right.key(), "upper right rotation did not complete");
            printNode(
                    "upper rotation completed while factory is still paused; key 5 is not published:",
                    map.rootSentinel.right);

            releaseFactory.countDown();
            insertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }
            if (repairFuture != null && !repairFuture.isDone()) {
                repairFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "interleaving workers did not terminate");
        }

        printNode("after insert publication and its repair:", map.rootSentinel.right);
        assertEquals(7, map.size());
        assertEquals(List.of(5, 10, 20, 30, 40, 50, 70), keysInOrder(map));
        assertEquals("5", map.findInTree(5));
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void secondInsertRepairsAndRotatesAbovePausedFirstInsert() throws Exception {
        // pre-broken start tree, relies on heal-on-pass
        InstrumentedAvlTreeSupport.setConservativeRepair(true);
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 50 (h=4)
        //                /  \
        //          30 (h=3)  70
        //          /  \
        //    20 (h=2)  40          <- insert B adds 45 below this node
        //    /
        //  10 (h=1)                <- insert A is paused here before adding 5
        //
        // Insert B publishes 45 and its normal repair rotates 50 to the right.
        // Insert A then publishes 5 and runs its own normal repair on the
        // already rotated tree.
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 30, "30", null, 3);
        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> leftLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 20, "20", null, 2);
        AvlTree.Node<Integer, String> secondInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 40, "40", null, 1);
        AvlTree.Node<Integer, String> firstInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(leftLeft, null, 10, "10", null, 1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = leftLeft;
        left.right = secondInsertTarget;
        leftLeft.left = firstInsertTarget;

        CountDownLatch firstFactoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFirstFactory = new CountDownLatch(1);
        CountDownLatch secondFactoryEntered = new CountDownLatch(1);
        AtomicInteger firstFactoryCalls = new AtomicInteger();
        AtomicInteger secondFactoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> firstInsertFuture = null;
        Future<?> secondInsertFuture = null;

        System.out.println("===========================================");
        printNode("before two overlapping inserts:", map.rootSentinel.right);

        try {
            firstInsertFuture = executor.submit(() -> map.insertIntoTree(
                    5,
                    () -> {
                        assertEquals(1, firstFactoryCalls.incrementAndGet());
                        firstFactoryEntered.countDown();
                        printNode(
                                "insert A factory entered: target 10 is write-locked; key 5 is not published:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseFirstFactory, "first factory release");
                        return "5";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError("insert A unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    firstFactoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert A did not reach its ValueFactory trap");
            assertFalse(firstInsertFuture.isDone(), "insert A completed while its factory was trapped");
            assertNull(firstInsertTarget.left, "key 5 was published before insert A factory returned");

            secondInsertFuture = executor.submit(() -> map.insertIntoTree(
                    45,
                    () -> {
                        assertEquals(1, secondFactoryCalls.incrementAndGet());
                        secondFactoryEntered.countDown();
                        return "45";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError("insert B unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    secondFactoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert B did not invoke its ValueFactory");
            secondInsertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertFalse(firstInsertFuture.isDone(), "insert A completed before its factory was released");
            assertNull(firstInsertTarget.left, "key 5 was published while insert A factory was blocked");
            assertEquals("45", map.findInTree(45));
            assertEquals(30, map.rootSentinel.right.key(),
                    "insert B did not complete the expected upper right rotation");
            printNode(
                    "insert B published 45 and completed its repair while insert A is still paused:",
                    map.rootSentinel.right);

            releaseFirstFactory.countDown();
            firstInsertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFirstFactory.countDown();
            if (firstInsertFuture != null && !firstInsertFuture.isDone()) {
                firstInsertFuture.cancel(true);
            }
            if (secondInsertFuture != null && !secondInsertFuture.isDone()) {
                secondInsertFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "overlapping insert workers did not terminate");
        }

        printNode("after both inserts and both normal repairs:", map.rootSentinel.right);
        assertEquals(1, firstFactoryCalls.get());
        assertEquals(1, secondFactoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(8, map.size());
        assertEquals(List.of(5, 10, 20, 30, 40, 45, 50, 70), keysInOrder(map));
        assertEquals("5", map.findInTree(5));
        assertEquals("45", map.findInTree(45));
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void publishedInsertsRunOverlappingRepairsOnSameAncestorPath() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        //                 40 (h=3)
        //                /  \
        //          20 (h=2)  50 (h=1)
        //          /  \
        //    10 (h=1)  30 (h=1)
        //
        // Insert A publishes 5 below 10 and pauses before repair while still
        // holding 10's write lock. Insert B publishes 35 below 30. Because 35
        // is 30's only child, B starts a normal repair. The new right-side
        // height propagates through 20 and makes 40 left-heavy. Repair B reaches the unbalanced ancestor path and blocks while acquiring
        // node 10, which is still write-locked by insert A. After A is released,
        // both repair paths may produce any valid AVL-equivalent final shape.
        // Releasing A starts A's repair while B is already active on the same
        // ancestor path.
        AvlTree.Node<Integer, String> root =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> left =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 20, "20", null, 2);
        AvlTree.Node<Integer, String> right =
                new InstrumentedAvlTreeSupport.TestNode<>(root, null, 50, "50", null, 1);
        AvlTree.Node<Integer, String> firstInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 10, "10", null, 1);
        AvlTree.Node<Integer, String> secondInsertTarget =
                new InstrumentedAvlTreeSupport.TestNode<>(left, null, 30, "30", null, 1);

        map.rootSentinel.right = root;
        root.left = left;
        root.right = right;
        left.left = firstInsertTarget;
        left.right = secondInsertTarget;

        CountDownLatch firstChildPublished = new CountDownLatch(1);
        CountDownLatch releaseFirstAfterPublication = new CountDownLatch(1);
        CountDownLatch secondChildPublished = new CountDownLatch(1);
        AtomicInteger firstFactoryCalls = new AtomicInteger();
        AtomicInteger secondFactoryCalls = new AtomicInteger();
        AtomicInteger unexpectedUpdateCalls = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> firstInsertFuture = null;
        Future<?> secondInsertFuture = null;

        InstrumentedAvlTreeSupport.setChildPublishedTestHook(insertedNode -> {
            if (Integer.valueOf(5).equals(insertedNode.key())) {
                firstChildPublished.countDown();
                printNode(
                        "insert A published 5 and is paused before repair; parent 10 remains write-locked:",
                        map.rootSentinel.right);
                awaitOrFail(releaseFirstAfterPublication, "insert A repair release");
            } else if (Integer.valueOf(35).equals(insertedNode.key())) {
                secondChildPublished.countDown();
                printNode(
                        "insert B published 35 and is about to start repair while insert A is paused:",
                        map.rootSentinel.right);
            }
        });

        System.out.println("===========================================");
        printNode("before published inserts with overlapping repairs:", map.rootSentinel.right);

        try {
            firstInsertFuture = executor.submit(() -> map.insertIntoTree(
                    5,
                    () -> {
                        assertEquals(1, firstFactoryCalls.incrementAndGet());
                        return "5";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError("insert A unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    firstChildPublished.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert A did not publish key 5");
            assertFalse(firstInsertFuture.isDone(), "insert A completed before its repair was released");
            assertEquals(5, firstInsertTarget.left.key(), "key 5 was not published below key 10");

            secondInsertFuture = executor.submit(() -> map.insertIntoTree(
                    35,
                    () -> {
                        assertEquals(1, secondFactoryCalls.incrementAndGet());
                        return "35";
                    },
                    existing -> {
                        unexpectedUpdateCalls.incrementAndGet();
                        throw new AssertionError("insert B unexpectedly used ValueUpdate");
                    }));

            assertTrue(
                    secondChildPublished.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert B did not publish key 35");
            assertEquals(35, secondInsertTarget.right.key(), "key 35 was not published below key 30");

            Future<?> secondFutureToCheck = secondInsertFuture;
            assertThrows(
                    TimeoutException.class,
                    () -> secondFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "insert B unexpectedly completed while its repair needed A's write-locked node 10");
            assertFalse(firstInsertFuture.isDone(), "insert A completed while its hook was still blocked");
            printNode(
                    "both children are published; insert B repair is active and blocked on node 10:",
                    map.rootSentinel.right);

            releaseFirstAfterPublication.countDown();
            firstInsertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            secondInsertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFirstAfterPublication.countDown();
            if (firstInsertFuture != null && !firstInsertFuture.isDone()) {
                firstInsertFuture.cancel(true);
            }
            if (secondInsertFuture != null && !secondInsertFuture.isDone()) {
                secondInsertFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "overlapping repair workers did not terminate");
        }

        printNode("after both published inserts and overlapping normal repairs:", map.rootSentinel.right);
        assertEquals(1, firstFactoryCalls.get());
        assertEquals(1, secondFactoryCalls.get());
        assertEquals(0, unexpectedUpdateCalls.get());
        assertEquals(7, map.size());
        assertEquals(List.of(5, 10, 20, 30, 35, 40, 50), keysInOrder(map));
        assertEquals("5", map.findInTree(5));
        assertEquals("35", map.findInTree(35));
        assertFalse(
                Integer.valueOf(40).equals(map.rootSentinel.right.key()),
                "unbalanced original root 40 remained unchanged"
        );
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    private static void runInsertFactoryTrapScenario(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            int insertedKey,
            String insertedValue,
            AvlTree.Node<Integer, String> repairStart,
            List<Integer> expectedKeys
    ) throws Exception {
        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        CountDownLatch repairStarted = new CountDownLatch(1);
        System.out.println("===========================================");
        printNode("before:", map.rootSentinel.right);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> insertFuture = null;
        Future<?> repairFuture = null;
        try {
            insertFuture = executor.submit(() -> map.insertIntoTree(
                    insertedKey,
                    () -> {
                        factoryEntered.countDown();
                        printNode(
                                "factory entered: insert target is write-locked; new child is not published:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseFactory, "factory release");
                        return insertedValue;
                    },
                    existing -> existing));

            assertTrue(
                    factoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert did not reach ValueFactory trap");

            repairFuture = executor.submit(() -> {
                repairStarted.countDown();
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairStart);
            });

            assertTrue(
                    repairStarted.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "repair task did not start");

            Future<?> repairFutureToCheck = repairFuture;
            assertThrows(
                    TimeoutException.class,
                    () -> repairFutureToCheck.get(
                            MUST_STILL_BE_BLOCKED_MILLIS,
                            TimeUnit.MILLISECONDS),
                    "repair unexpectedly completed while the insert target was write-locked");
            printNode(
                    "repair is blocked because its rotation needs the write-locked insert target:",
                    map.rootSentinel.right);

            releaseFactory.countDown();
            insertFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            repairFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            if (insertFuture != null && !insertFuture.isDone()) {
                insertFuture.cancel(true);
            }
            if (repairFuture != null && !repairFuture.isDone()) {
                repairFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor,
                    COMPLETION_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
            assertTrue(terminated, "interleaving workers did not terminate");
        }

        printNode("after:", map.rootSentinel.right);
        assertEquals(expectedKeys.size(), map.size());
        assertEquals(expectedKeys, keysInOrder(map));
        assertEquals(insertedValue, map.findInTree(insertedKey));
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    private static void printNode(String info, AvlTree.AbstractNode<?, ?> node) {
        String nullNodeRepresentationToUse = "";
        String hiddenSubtreeRepresentationToUse = "A";
        int maxDepth = 9;
        System.out.println(info);
        System.out.println(printNodes(
                node,
                maxDepth,
                nullNodeRepresentationToUse,
                hiddenSubtreeRepresentationToUse,
                n -> String.valueOf(n.key) + "|" + n.height));
    }

    private static void awaitOrFail(CountDownLatch latch, String description) {
        try {
            if (!latch.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("timed out while waiting for " + description);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for " + description, interrupted);
        }
    }

    private static List<Integer> keysInOrder(AvlMap<Integer, String> map) {
        List<Integer> keys = new ArrayList<>();
        for (AvlTree.Entry<Integer, String> entry : map) {
            keys.add(entry.key());
        }
        return keys;
    }

    @Test
    void currentStoredHeightDoesNotHideUnbalancedMovedOuterParentFromPausedRepair()
            throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        AvlTree.Node<Integer, String> outerParent =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> outerRight =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> innerGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> innerLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(innerGrandchild, null, 33, "33", null, 1);
        AvlTree.Node<Integer, String> heavyRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 42, "42", null, 1);

        map.rootSentinel.right = outerParent;
        outerParent.left = repairRoot;
        outerParent.right = outerRight;
        repairRoot.left = repairLeft;
        repairRoot.right = heavyRight;
        heavyRight.left = innerGrandchild;
        innerGrandchild.left = innerLeft;
        heavyRight.right = heavyRightRight;

        CountDownLatch repairAPausedAfterSelectingOuterParent = new CountDownLatch(1);
        CountDownLatch releaseRepairA = new CountDownLatch(1);
        CountDownLatch repairBPausedAfterMovingOuterParent = new CountDownLatch(1);
        CountDownLatch releaseRepairB = new CountDownLatch(1);
        AtomicReference<Thread> repairAThread = new AtomicReference<>();
        AtomicReference<Thread> repairBThread = new AtomicReference<>();
        AtomicReference<Thread> repairCThread = new AtomicReference<>();
        AtomicInteger observedInitialRightLeftRotation = new AtomicInteger();
        AtomicInteger observedForeignRightRotation = new AtomicInteger();
        AtomicInteger repairCStoppedBeforeMovedOuterParent = new AtomicInteger();
        AtomicInteger repairAAttemptsAtMovedOuterParent = new AtomicInteger();
        AtomicInteger movedOuterParentBalanceBeforeRepairA =
                new AtomicInteger(Integer.MIN_VALUE);

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, heavyChild,
                 observedInnerGrandchild, newLocalRoot, rotatedDown) -> {
                    if ("RIGHT_LEFT".equals(type)
                            && Thread.currentThread() == repairAThread.get()
                            && previousParent == outerParent
                            && originalRoot == repairRoot) {
                        observedInitialRightLeftRotation.incrementAndGet();
                    }
                });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (current, previousParent, nextToBalance, incomingDirection) -> {
                    if (Thread.currentThread() == repairAThread.get()
                            && current == repairRoot
                            && previousParent == outerParent) {
                        assertEquals(
                                outerParent,
                                nextToBalance,
                                "repair A did not select outer parent 50");
                        repairAPausedAfterSelectingOuterParent.countDown();
                        awaitOrFail(
                                releaseRepairA,
                                "repair A release after moved outer parent regrew");
                        return;
                    }

                    if (Thread.currentThread() == repairBThread.get()
                            && current == outerParent
                            && previousParent == map.rootSentinel
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(35).equals(current.parent.key())
                            && map.rootSentinel.right == current.parent
                            && InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1) {
                        assertEquals(
                                1,
                                observedForeignRightRotation.incrementAndGet(),
                                "foreign right rotation was observed more than once");
                        repairBPausedAfterMovingOuterParent.countDown();
                        printNode(
                                "repair B moved and balanced selected outer parent 50:",
                                map.rootSentinel.right);
                        awaitOrFail(
                                releaseRepairB,
                                "repair B release after repair C regrew moved parent");
                        return;
                    }

                    if (Thread.currentThread() == repairAThread.get()
                            && current == outerParent) {
                        repairAAttemptsAtMovedOuterParent.incrementAndGet();
                    }
                });

        InstrumentedAvlTreeSupport.setRepairContinuationSelectedTestHook(
                (previousCurrent, nextCurrent, incomingDirection) -> {
                    if (Thread.currentThread() == repairCThread.get()
                            && nextCurrent == outerParent) {
                        int balance =
                                calculateActualHeight(outerParent.left)
                                        - calculateActualHeight(outerParent.right);
                        movedOuterParentBalanceBeforeRepairA.set(balance);
                        repairCStoppedBeforeMovedOuterParent.incrementAndGet();
                        printNode(
                                "repair C regrew moved outer parent 50 and stopped before 50, balance="
                                        + balance + ":",
                                map.rootSentinel.right);
                        throw new AbortLowerRepairBeforeAncestor();
                    }
                });

        ExecutorService executor = Executors.newFixedThreadPool(3);
        Future<?> repairAFuture = null;
        Future<?> repairBFuture = null;
        Future<?> repairCFuture = null;
        try {
            System.out.println("===========================================");
            printNode(
                    "before three-repair moved-parent interleaving:",
                    map.rootSentinel.right);

            repairAFuture = executor.submit(() -> {
                repairAThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairRoot);
            });
            awaitOrFail(
                    repairAPausedAfterSelectingOuterParent,
                    "repair A pause after selecting outer parent");
            assertFalse(repairAFuture.isDone());

            repairBFuture = executor.submit(() -> {
                repairBThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(outerParent);
            });
            awaitOrFail(
                    repairBPausedAfterMovingOuterParent,
                    "repair B pause after moving outer parent");
            assertFalse(repairBFuture.isDone());
            assertEquals(35, map.rootSentinel.right.key());
            assertEquals(35, outerParent.parent.key());
            assertEquals(1,
                    calculateActualHeight(outerParent.left)
                            - calculateActualHeight(outerParent.right),
                    "repair B did not leave the moved outer parent AVL-valid");

            AvlTree.Node<Integer, String> inserted37 =
                    new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 37, "37", null, 1);
            AvlTree.Node<Integer, String> inserted45 =
                    new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 45, "45", null, 1);
            AvlTree.Node<Integer, String> inserted47 =
                    new InstrumentedAvlTreeSupport.TestNode<>(inserted45, null, 47, "47", null, 1);
            heavyRight.left = inserted37;
            heavyRight.right = inserted45;
            inserted45.right = inserted47;

            printNode(
                    "repairs A and B are paused; balanced subtree 37-40-45-47 grows "
                            + "moved node 50's left side:",
                    map.rootSentinel.right);

            repairCFuture = executor.submit(() -> {
                repairCThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(inserted47);
            });

            final Future<?> repairCFinal = repairCFuture;
            ExecutionException repairCFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> repairCFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));
            assertTrue(
                    repairCFailure.getCause() instanceof AbortLowerRepairBeforeAncestor,
                    "repair C did not stop before moved outer parent 50");
            assertEquals(1, repairCStoppedBeforeMovedOuterParent.get());
            assertEquals(
                    2,
                    movedOuterParentBalanceBeforeRepairA.get(),
                    "repair C did not expose moved outer parent balance +2");
            assertEquals(35, outerParent.parent.key());
            assertEquals(
                    4,
                    calculateActualHeight(outerParent),
                    "unexpected actual height of moved outer parent before repair A resumes");
            assertEquals(
                    3,
                    outerParent.height(),
                    "repair C unexpectedly propagated the new height into outer parent 50");

            // Controlled state injection matching the real load-test symptom:
            // balance +2 with storedHeight == actualHeight. The concurrent steps
            // above establish the moved and structurally unbalanced node; only the
            // already-derived aggregate height is synchronized here. This isolates
            // whether a current stored height can make the paused repair overlook
            // the node's still-invalid child balance.
            outerParent.height = calculateActualHeight(outerParent);
            assertEquals(4, outerParent.height());
            assertEquals(
                    2,
                    calculateActualHeight(outerParent.left)
                            - calculateActualHeight(outerParent.right));
            printNode(
                    "before repair A resumes, moved outer parent 50 has current "
                            + "stored height and balance +2:",
                    map.rootSentinel.right);

            releaseRepairA.countDown();
            repairAFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            printNode(
                    "repair A resumed after moved outer parent became unbalanced:",
                    map.rootSentinel.right);

            releaseRepairB.countDown();
            repairBFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseRepairA.countDown();
            releaseRepairB.countDown();
            if (repairAFuture != null && !repairAFuture.isDone()) {
                repairAFuture.cancel(true);
            }
            if (repairBFuture != null && !repairBFuture.isDone()) {
                repairBFuture.cancel(true);
            }
            if (repairCFuture != null && !repairCFuture.isDone()) {
                repairCFuture.cancel(true);
            }
            boolean terminated =
                    ExecutorTestSupport.shutdownAndAwaitTermination(
                            executor,
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS);
            assertTrue(terminated, "three-repair moved-parent workers did not terminate");
        }

        printNode(
                "after all three repairs completed:",
                map.rootSentinel.right);
        assertEquals(1, observedInitialRightLeftRotation.get());
        assertEquals(1, observedForeignRightRotation.get());
        assertEquals(1, repairCStoppedBeforeMovedOuterParent.get());
        assertTrue(
                repairAAttemptsAtMovedOuterParent.get() >= 1,
                "repair A did not take over the moved and newly unbalanced outer parent");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void foreignRotationCanMoveAndBalanceSelectedOuterParentBeforePausedRepairResumes()
            throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // Node 40 needs its right child 45: a rotation may only turn through a
        // heavy child that is itself AVL-valid. Without 45, node 40 has balance
        // +2 and the repair correctly descends to it instead of rotating.
        AvlTree.Node<Integer, String> outerParent =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> outerRight =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> innerGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> innerLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(innerGrandchild, null, 33, "33", null, 1);
        AvlTree.Node<Integer, String> heavyRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 45, "45", null, 1);

        map.rootSentinel.right = outerParent;
        outerParent.left = repairRoot;
        outerParent.right = outerRight;
        repairRoot.left = repairLeft;
        repairRoot.right = heavyRight;
        heavyRight.left = innerGrandchild;
        heavyRight.right = heavyRightRight;
        innerGrandchild.left = innerLeft;

        HookObserver observer = new HookObserver(
                "repairA: current==30, previousParent==50 | repairB: current==50 moved below 35");

        CountDownLatch repairAPausedAfterSelectingOuterParent = new CountDownLatch(1);
        CountDownLatch releaseRepairA = new CountDownLatch(1);
        CountDownLatch foreignRotationCompleted = new CountDownLatch(1);
        CountDownLatch releaseRepairB = new CountDownLatch(1);
        AtomicReference<Thread> repairAThread = new AtomicReference<>();
        AtomicReference<Thread> repairBThread = new AtomicReference<>();
        AtomicInteger observedInitialRightLeftRotation = new AtomicInteger();
        AtomicInteger observedForeignRightRotation = new AtomicInteger();
        AtomicInteger repairAAttemptsAtMovedOuterParent = new AtomicInteger();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, heavyChild,
                 observedInnerGrandchild, newLocalRoot, rotatedDown) -> {
                    if ("RIGHT_LEFT".equals(type)
                            && Thread.currentThread() == repairAThread.get()
                            && previousParent == outerParent
                            && originalRoot == repairRoot) {
                        observedInitialRightLeftRotation.incrementAndGet();
                    }
                });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (current, previousParent, nextToBalance, incomingDirection) -> {
                    observer.record("thread=" + Thread.currentThread().getName()
                            + " isA=" + (Thread.currentThread() == repairAThread.get())
                            + " isB=" + (Thread.currentThread() == repairBThread.get())
                            + " current=" + current.key()
                            + " prevParent=" + (previousParent == null ? "null" : previousParent.key())
                            + " curParent=" + (current.parent == null ? "null" : current.parent.key())
                            + " next=" + (nextToBalance == null ? "null" : nextToBalance.key())
                            + " dir=" + incomingDirection
                            + " rightRot=" + InstrumentedAvlTreeSupport.getRotateRightLockedCount());

                    if (Thread.currentThread() == repairAThread.get()
                            && current == repairRoot
                            && previousParent == outerParent) {
                        try {
                            assertEquals(outerParent, nextToBalance,
                                    "repair A did not select the outer parent");
                        } catch (Throwable failure) {
                            observer.recordMatchFailure("next=" + (nextToBalance == null
                                    ? "null" : nextToBalance.key()), failure);
                            throw failure;
                        }
                        repairAPausedAfterSelectingOuterParent.countDown();
                        awaitOrFail(releaseRepairA,
                                "repair A release after outer parent was moved");
                        return;
                    }

                    if (Thread.currentThread() == repairBThread.get()
                            && current == outerParent
                            && previousParent == map.rootSentinel
                            && current.parent != previousParent
                            && current.parent != null
                            && Integer.valueOf(35).equals(current.parent.key())
                            && map.rootSentinel.right == current.parent
                            && InstrumentedAvlTreeSupport.getRotateRightLockedCount() >= 1) {
                        assertEquals(1, observedForeignRightRotation.incrementAndGet(),
                                "foreign right rotation was observed more than once");
                        foreignRotationCompleted.countDown();
                        printNode("repair B moved selected outer parent 50 below 35:",
                                map.rootSentinel.right);
                        awaitOrFail(releaseRepairB,
                                "repair B release after moving outer parent");
                        return;
                    }

                    if (Thread.currentThread() == repairAThread.get()
                            && current == outerParent) {
                        repairAAttemptsAtMovedOuterParent.incrementAndGet();
                    }
                });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> repairAFuture = null;
        Future<?> repairBFuture = null;
        try {
            System.out.println("===========================================");
            printNode("before repair A selects outer parent 50:", map.rootSentinel.right);

            repairAFuture = executor.submit(() -> {
                repairAThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairRoot);
            });

            observer.awaitOrExplain(repairAPausedAfterSelectingOuterParent,
                    "repair A pause after selecting outer parent");
            assertFalse(repairAFuture.isDone());
            assertEquals(35, outerParent.left.key());

            repairBFuture = executor.submit(() -> {
                repairBThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(outerParent);
            });

            observer.awaitOrExplain(foreignRotationCompleted,
                    "repair B foreign right rotation at outer parent");
            assertFalse(repairBFuture.isDone());
            assertEquals(35, map.rootSentinel.right.key());
            assertEquals(35, outerParent.parent.key());

            releaseRepairA.countDown();
            repairAFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            printNode("repair A resumed after selected outer parent moved:",
                    map.rootSentinel.right);

            releaseRepairB.countDown();
            repairBFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseRepairA.countDown();
            releaseRepairB.countDown();
            if (repairAFuture != null && !repairAFuture.isDone()) {
                repairAFuture.cancel(true);
            }
            if (repairBFuture != null && !repairBFuture.isDone()) {
                repairBFuture.cancel(true);
            }
            boolean terminated = ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor, COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertTrue(terminated, "moved-outer-parent workers did not terminate");
        }

        printNode("after both repairs completed with moved outer parent:",
                map.rootSentinel.right);
        assertEquals(1, observedInitialRightLeftRotation.get());
        assertEquals(1, observedForeignRightRotation.get());
        assertEquals(0, repairAAttemptsAtMovedOuterParent.get(),
                "repair A unexpectedly rebalanced outer parent 50 after repair B "
                        + "had already moved and balanced it");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }


    @Test
    void concurrentGrowthAfterRightLeftRotationStillRepairsOuterParent() throws Exception {
        HookObserver repairAObserver = new HookObserver(
                "localRebalance on repairA thread with current==30 and previousParent==50");

        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        AvlTree.Node<Integer, String> outerParent =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> outerRight =
                new InstrumentedAvlTreeSupport.TestNode<>(outerParent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(repairRoot, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> innerGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> heavyRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(heavyRight, null, 45, "45", null, 1);
        AvlTree.Node<Integer, String> innerLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(innerGrandchild, null, 33, "33", null, 1);

        map.rootSentinel.right = outerParent;
        outerParent.left = repairRoot;
        outerParent.right = outerRight;
        repairRoot.left = repairLeft;
        repairRoot.right = heavyRight;
        heavyRight.left = innerGrandchild;
        innerGrandchild.left = innerLeft;
        heavyRight.right = heavyRightRight;

        CountDownLatch repairAPausedAfterRotation = new CountDownLatch(1);
        CountDownLatch releaseRepairA = new CountDownLatch(1);
        AtomicInteger observedRightLeftRotations = new AtomicInteger();
        AtomicInteger repairAAttemptsAtOuterParent = new AtomicInteger();
        AtomicInteger repairBStoppedBeforeOuterParent = new AtomicInteger();
        AtomicReference<Thread> repairAThread = new AtomicReference<>();
        AtomicReference<Thread> repairBThread = new AtomicReference<>();

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (current, previousParent, nextToBalance, incomingDirection) -> {
                    repairAObserver.record(
                            "thread=" + Thread.currentThread().getName()
                                    + " isRepairA=" + (Thread.currentThread() == repairAThread.get())
                                    + " current=" + current.key()
                                    + " previousParent=" + (previousParent == null
                                    ? "null" : previousParent.key())
                                    + " currentParent=" + (current.parent == null
                                    ? "null" : current.parent.key())
                                    + " nextToBalance=" + (nextToBalance == null
                                    ? "null" : nextToBalance.key())
                                    + " direction=" + incomingDirection);
                    if (Thread.currentThread() == repairAThread.get()
                            && current == repairRoot
                            && previousParent == outerParent) {
                        try {
                            assertEquals(
                                    outerParent,
                                    nextToBalance,
                                    "repair A did not select the outer parent");
                        } catch (Throwable failure) {
                            repairAObserver.recordMatchFailure(
                                    "nextToBalance=" + (nextToBalance == null
                                            ? "null" : nextToBalance.key()),
                                    failure);
                            throw failure;
                        }
                        repairAPausedAfterRotation.countDown();
                        awaitOrFail(
                                releaseRepairA,
                                "repair A release after concurrent lower growth");
                    }
                    if (Thread.currentThread() == repairAThread.get()
                            && current == outerParent) {
                        repairAAttemptsAtOuterParent.incrementAndGet();
                    }
                    if (Thread.currentThread() == repairAThread.get()
                            && current == outerParent) {
                        repairAAttemptsAtOuterParent.incrementAndGet();
                    }
                });

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, heavyChild,
                 observedInnerGrandchild, newLocalRoot, rotatedDown) -> {
                    if ("RIGHT_LEFT".equals(type)
                            && previousParent == outerParent
                            && originalRoot == repairRoot) {
                        observedRightLeftRotations.incrementAndGet();
                    }
                });

        InstrumentedAvlTreeSupport.setRepairContinuationSelectedTestHook(
                (previousCurrent, nextCurrent, incomingDirection) -> {
                    if (Thread.currentThread() == repairBThread.get()
                            && nextCurrent == outerParent) {
                        repairBStoppedBeforeOuterParent.incrementAndGet();
                        throw new AbortLowerRepairBeforeAncestor();
                    }
                });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> repairAFuture = null;
        Future<?> repairBFuture = null;
        try {
            System.out.println("===========================================");
            printNode(
                    "before paused right-left repair and concurrent lower growth:",
                    map.rootSentinel.right);

            repairAFuture = executor.submit(() -> {
                repairAThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairRoot);
            });

            repairAObserver.awaitOrExplain(
                    repairAPausedAfterRotation,
                    "repair A pause after right-left rotation");

            assertEquals(35, outerParent.left.key());

            AvlTree.Node<Integer, String> insertedTen =
                    new InstrumentedAvlTreeSupport.TestNode<>(repairLeft, null, 10, "10", null, 1);
            repairLeft.left = insertedTen;

            printNode(
                    "repair A is paused; key 10 grows the new local root's left side:",
                    map.rootSentinel.right);

            repairBFuture = executor.submit(() -> {
                repairBThread.set(Thread.currentThread());
                InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(insertedTen);
            });

            final Future<?> repairBFinal = repairBFuture;
            ExecutionException repairBFailure =
                    assertThrows(
                            ExecutionException.class,
                            () -> repairBFinal.get(
                                    COMPLETION_TIMEOUT_SECONDS,
                                    TimeUnit.SECONDS));
            assertTrue(
                    repairBFailure.getCause()
                            instanceof AbortLowerRepairBeforeAncestor,
                    "repair B did not stop before repairing the outer parent");

            printNode(
                    "repair B propagated/rotated below 50 and stopped before 50:",
                    map.rootSentinel.right);

            releaseRepairA.countDown();
            repairAFuture.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            printNode(
                    "repair A resumed and repaired the current outer-parent state:",
                    map.rootSentinel.right);
        }
        finally {
            releaseRepairA.countDown();
            executor.shutdownNow();
            assertTrue(
                    executor.awaitTermination(
                            COMPLETION_TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "executor did not terminate");
        }

        assertEquals(1, observedRightLeftRotations.get());
        assertEquals(1, repairBStoppedBeforeOuterParent.get());
        assertTrue(
                repairAAttemptsAtOuterParent.get() >= 1,
                "repair A never attempted the outer parent after repair B stopped");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void rightLeftRotationBelowOuterParentContinuesRepairToOuterParent() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // Real-trace shape reduced to a deterministic local tree:
        //
        //             50 (outer parent, h=4)
        //            /  \
        //      30 (h=4)  70 (h=1)
        //      /  \
        //    20    40 (h=3)
        //          /  \
        //    35 (h=2)  45
        //        /
        //      33
        //
        // Node 40 needs its right child 45: a rotation may only turn through a
        // heavy child that is itself AVL-valid. Without 45, node 40 has balance
        // +2 and the repair correctly descends to it instead of rotating.
        //
        // Repairing 30 performs a right-left rotation below 50. The resulting
        // local root 35 has height 3, so unchanged outer parent 50 is left-heavy
        // by two levels and must be taken over by the same repair.
        AvlTree.Node<Integer, String> outerParent =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        map.rootSentinel, null, 50, "50", null, 4);
        AvlTree.Node<Integer, String> repairRoot =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        outerParent, null, 30, "30", null, 4);
        AvlTree.Node<Integer, String> outerRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        outerParent, null, 70, "70", null, 1);
        AvlTree.Node<Integer, String> repairLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot, null, 20, "20", null, 1);
        AvlTree.Node<Integer, String> heavyRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        repairRoot, null, 40, "40", null, 3);
        AvlTree.Node<Integer, String> innerGrandchild =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        heavyRight, null, 35, "35", null, 2);
        AvlTree.Node<Integer, String> innerLeft =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        innerGrandchild, null, 33, "33", null, 1);
        AvlTree.Node<Integer, String> heavyRightRight =
                new InstrumentedAvlTreeSupport.TestNode<>(
                        heavyRight, null, 45, "45", null, 1);

        map.rootSentinel.right = outerParent;
        outerParent.left = repairRoot;
        outerParent.right = outerRight;
        repairRoot.left = repairLeft;
        repairRoot.right = heavyRight;
        heavyRight.left = innerGrandchild;
        heavyRight.right = heavyRightRight;
        innerGrandchild.left = innerLeft;

        AtomicInteger observedRightLeftRotations = new AtomicInteger();
        AtomicInteger observedOuterParentAttempts = new AtomicInteger();
        AtomicReference<AvlTree.Node<Integer, String>> observedNewLocalRoot =
                new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> observedRotatedDown =
                new AtomicReference<>();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, previousParent, originalRoot, heavyChild,
                 observedInnerGrandchild, newLocalRoot, rotatedDown) -> {
                    if (!"RIGHT_LEFT".equals(type)
                            || previousParent != outerParent
                            || originalRoot != repairRoot) {
                        return;
                    }
                    assertEquals(1, observedRightLeftRotations.incrementAndGet());
                    assertTrue(repairId > 0L, "rotation has no active repair id");
                    assertEquals(heavyRight, heavyChild);
                    assertEquals(innerGrandchild, observedInnerGrandchild);
                    @SuppressWarnings("unchecked")
                    AvlTree.Node<Integer, String> typedNewLocalRoot =
                            (AvlTree.Node<Integer, String>) newLocalRoot;
                    @SuppressWarnings("unchecked")
                    AvlTree.Node<Integer, String> typedRotatedDown =
                            (AvlTree.Node<Integer, String>) rotatedDown;
                    observedNewLocalRoot.set(typedNewLocalRoot);
                    observedRotatedDown.set(typedRotatedDown);
                });

        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (current, previousParent, nextToBalance, incomingDirection) -> {
                    if (current == repairRoot && previousParent == outerParent) {
                        assertEquals(
                                outerParent,
                                nextToBalance,
                                "right-left repair did not select the outer parent");
                    }
                    if (current == outerParent) {
                        observedOuterParentAttempts.incrementAndGet();
                    }
                });

        System.out.println("===========================================");
        printNode(
                "before right-left rotation below an unchanged outer parent:",
                map.rootSentinel.right);

        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(repairRoot);

        printNode(
                "after right-left rotation and outer-parent continuation:",
                map.rootSentinel.right);

        assertEquals(1, observedRightLeftRotations.get());
        assertNotNull(observedNewLocalRoot.get());
        assertNotNull(observedRotatedDown.get());
        assertEquals(35, observedNewLocalRoot.get().key());
        assertEquals(40, observedRotatedDown.get().key());
        assertTrue(
                observedOuterParentAttempts.get() >= 1,
                "repair never attempted the outer parent after the rotation");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }
    @Test
    void rightLeftRotationReportsRotatedDownNodeAndActiveRepair() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        AtomicReference<AvlTree.Node<Integer, String>> rotatedDownRef = new AtomicReference<>();
        AtomicInteger balanceAtCompletion = new AtomicInteger(Integer.MIN_VALUE);
        AtomicLong repairIdAtCompletion = new AtomicLong(Long.MIN_VALUE);

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild,
                 innerGrandchild, newLocalRoot, rotatedDown) -> {
                    if (!"RIGHT_LEFT".equals(type)) {
                        return;
                    }
                    @SuppressWarnings("unchecked")
                    AvlTree.Node<Integer, String> typed =
                            (AvlTree.Node<Integer, String>) rotatedDown;
                    rotatedDownRef.set(typed);
                    balanceAtCompletion.set(
                            calculateActualHeight(typed.left) - calculateActualHeight(typed.right));
                    repairIdAtCompletion.set(repairId);
                });

        map.insertIntoTree(10, "10");
        map.insertIntoTree(30, "30");
        map.insertIntoTree(20, "20");

        AvlTree.Node<Integer, String> rotatedDown = rotatedDownRef.get();
        assertNotNull(rotatedDown, "expected a completed right-left rotation");
        assertTrue(repairIdAtCompletion.get() > 0L, "rotation must retain the active repair id");
        assertEquals(30, rotatedDown.key(), "right-heavy child must be the rotated-down node");
        assertEquals(calculateActualHeight(rotatedDown.left) - calculateActualHeight(rotatedDown.right),
                balanceAtCompletion.get(), "hook must expose the immediate post-rotation balance");
        assertStoredHeightsMatchActualHeights(map.rootSentinel.right);
        assertNoBalanceFactorTwo(map.rootSentinel.right);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void secondChildPublicationWithRaisedSiblingHeightStartsRepair() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // 50/3 [30/2 [20/2 [10/1], -], 70/2 [60/1, -]]; 30 is stale (child 20 already has h=2)
        AvlTree.Node<Integer, String> n50 = testNode(map.rootSentinel, 50, 3);
        AvlTree.Node<Integer, String> n30 = testNode(n50, 30, 2);
        AvlTree.Node<Integer, String> n70 = testNode(n50, 70, 2);
        AvlTree.Node<Integer, String> n20 = testNode(n30, 20, 2);
        AvlTree.Node<Integer, String> n10 = testNode(n20, 10, 1);
        AvlTree.Node<Integer, String> n60 = testNode(n70, 60, 1);
        map.rootSentinel.right = n50;
        n50.left = n30;
        n50.right = n70;
        n30.left = n20;
        n20.left = n10;
        n70.left = n60;

        map.insertIntoTree(40, "40");

        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void descentLeavesStaleCurrentHeightForRevisit() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // 20/2 [-, 40/2 [30/1, 50/2 [-, 60/1]]]; 40 is an invalid heavy child (stored 2, computed 3)
        AvlTree.Node<Integer, String> n20 = testNode(map.rootSentinel, 20, 2);
        AvlTree.Node<Integer, String> n40 = testNode(n20, 40, 2);
        AvlTree.Node<Integer, String> n30 = testNode(n40, 30, 1);
        AvlTree.Node<Integer, String> n50 = testNode(n40, 50, 2);
        AvlTree.Node<Integer, String> n60 = testNode(n50, 60, 1);
        map.rootSentinel.right = n20;
        n20.right = n40;
        n40.left = n30;
        n40.right = n50;
        n50.right = n60;

        List<Integer> heightAtDescent = Collections.synchronizedList(new ArrayList<>());
        InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook(
                (current, previousParent, nextToBalance, incoming) -> {
                    if (current == n20 && nextToBalance == n40) {
                        heightAtDescent.add(n20.height());
                    }
                });

        InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(n20);

        assertEquals(List.of(2), heightAtDescent, "descent must leave the stale height of 20 untouched");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void repairStopsAtAbsorbingParentOfTarget() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // 50/4 [30/3 [20/1, 40/2 [35/1, 45/1]], 70/2 [60/1, 80/1]]
        AvlTree.Node<Integer, String> n50 = testNode(map.rootSentinel, 50, 4);
        AvlTree.Node<Integer, String> n30 = testNode(n50, 30, 3);
        AvlTree.Node<Integer, String> n70 = testNode(n50, 70, 2);
        AvlTree.Node<Integer, String> n20 = testNode(n30, 20, 1);
        AvlTree.Node<Integer, String> n40 = testNode(n30, 40, 2);
        AvlTree.Node<Integer, String> n35 = testNode(n40, 35, 1);
        AvlTree.Node<Integer, String> n45 = testNode(n40, 45, 1);
        AvlTree.Node<Integer, String> n60 = testNode(n70, 60, 1);
        AvlTree.Node<Integer, String> n80 = testNode(n70, 80, 1);
        map.rootSentinel.right = n50;
        n50.left = n30;
        n50.right = n70;
        n30.left = n20;
        n30.right = n40;
        n40.left = n35;
        n40.right = n45;
        n70.left = n60;
        n70.right = n80;

        AtomicReference<AvlTree.Node<?, ?>> lastPrevious = new AtomicReference<>();
        AtomicReference<AvlTree.Node<?, ?>> lastNext = new AtomicReference<>();
        AtomicInteger iterationsAt50 = new AtomicInteger();
        InstrumentedAvlTreeSupport.setRepairContinuationSelectedTestHook(
                (previousCurrent, nextCurrent, direction) -> {
                    lastPrevious.set(previousCurrent);
                    lastNext.set(nextCurrent);
                    if (previousCurrent == n50) {
                        iterationsAt50.incrementAndGet();
                    }
                });

        map.insertIntoTree(10, "10");

        assertEquals(n30, lastPrevious.get(), "repair must end at 30");
        assertNull(lastNext.get(), "repair must stop at 30");
        assertEquals(0, iterationsAt50.get(), "repair must not iterate at 50");
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void sequentialInsertsUseAtMostOneRotationPerRepair() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        ConcurrentHashMap<Long, AtomicInteger> rotationsPerRepair = new ConcurrentHashMap<>();
        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild, innerGrandchild,
                        newLocalRoot, rotatedDown) ->
                        rotationsPerRepair.computeIfAbsent(repairId, id -> new AtomicInteger())
                                .incrementAndGet());

        for (int i = 1; i <= 2000; i++) {
            map.insertIntoTree(i, "v" + i);
        }

        int max = rotationsPerRepair.values().stream().mapToInt(AtomicInteger::get).max().orElse(0);
        assertTrue(max <= 1, "at most one rotation per repair expected, but saw " + max);
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void valueFactoryDoesNotBlockTraversalThroughTarget() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // 50/2 [-, 60/1]; insert A targets the empty left edge of 50 and traps in its factory.
        AvlTree.Node<Integer, String> n50 = testNode(map.rootSentinel, 50, 2);
        AvlTree.Node<Integer, String> n60 = testNode(n50, 60, 1);
        map.rootSentinel.right = n50;
        n50.right = n60;

        CountDownLatch factoryEntered = new CountDownLatch(1);
        CountDownLatch releaseFactory = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Future<?> insertA = null;
        try {
            insertA = executor.submit(() -> map.insertIntoTree(
                    40,
                    () -> {
                        factoryEntered.countDown();
                        awaitOrFail(releaseFactory, "factory release");
                        return "40";
                    },
                    existing -> {
                        throw new AssertionError("unexpected ValueUpdate");
                    }));
            assertTrue(factoryEntered.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert A did not reach its ValueFactory trap");

            // Replacing 60 traverses through the owned target 50; ownership alone must not block it.
            executor.submit(() -> map.insertIntoTree(60, "60b"))
                    .get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertFalse(insertA.isDone(), "insert A completed while its factory was trapped");
            assertNull(n50.left, "key 40 was published while its factory was trapped");
            assertEquals("60b", map.findInTree(60));

            releaseFactory.countDown();
            insertA.get(COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFactory.countDown();
            if (insertA != null && !insertA.isDone()) {
                insertA.cancel(true);
            }
            assertTrue(ExecutorTestSupport.shutdownAndAwaitTermination(
                    executor, COMPLETION_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "insert workers did not terminate");
        }

        assertEquals(List.of(40, 50, 60), keysInOrder(map));
        assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
        assertNoBalanceFactorTwo(map.getInternalRootForTest());
        assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
        AvlTreeValidator.validateTree(map);
    }

    private static AvlTree.Node<Integer, String> testNode(
            AvlTree.Node<Integer, String> parent, int key, int height
    ) {
        return new InstrumentedAvlTreeSupport.TestNode<>(parent, null, key, "" + key, null, height);
    }

    private static void assertParentLinks(
            AvlTree.Node<Integer, String> node,
            AvlTree.AbstractNode<Integer, String> expectedParent
    ) {
        if (node == null) {
            return;
        }

        assertEquals(expectedParent, node.parent, "unexpected parent for key " + node.key());
        assertParentLinks(node.left, node);
        assertParentLinks(node.right, node);
    }

    private static int storedHeight(
            AvlTree.Node<Integer, String> node
    ) {
        return node == null ? 0 : node.height();
    }

    private static int calculateActualHeight(
            AvlTree.Node<Integer, String> node
    ) {
        if (node == null) {
            return 0;
        }

        return Math.max(
                calculateActualHeight(node.left),
                calculateActualHeight(node.right)
        ) + 1;
    }

    private static void assertStoredHeightsMatchActualHeights(
            AvlTree.Node<Integer, String> node
    ) {
        if (node == null) {
            return;
        }

        int actualHeight = calculateActualHeight(node);

        assertEquals(
                actualHeight,
                node.height(),
                "stored height differs from actual height at key " + node.key());

        assertStoredHeightsMatchActualHeights(node.left);
        assertStoredHeightsMatchActualHeights(node.right);
    }

    private static void assertNoBalanceFactorTwo(
            AvlTree.Node<Integer, String> node
    ) {
        if (node == null) {
            return;
        }

        int leftHeight = calculateActualHeight(node.left);
        int rightHeight = calculateActualHeight(node.right);
        int balance = leftHeight - rightHeight;

        assertTrue(
                Math.abs(balance) <= 1,
                "AVL balance error at key "
                        + node.key()
                        + ": left height = "
                        + leftHeight
                        + ", right height = "
                        + rightHeight);

        assertNoBalanceFactorTwo(node.left);
        assertNoBalanceFactorTwo(node.right);
    }

    /**
     * Records every hook invocation so a timeout can report what was observed
     * instead of the expected condition. Without this, a hook that no longer
     * fires because the implementation changed is indistinguishable from a
     * deadlock.
     */
    private static final class HookObserver {

        private final String expectation;
        private final List<String> observations =
                Collections.synchronizedList(new ArrayList<>());

        private HookObserver(String expectation) {
            this.expectation = expectation;
        }

        private void record(String observation) {
            observations.add(observation);
        }

        private void recordMatchFailure(String detail, Throwable failure) {
            observations.add("MATCHED but threw: " + detail
                    + " -> " + failure.getClass().getSimpleName()
                    + ": " + failure.getMessage());
        }

        private void awaitOrExplain(CountDownLatch latch, String description) {
            try {
                if (latch.await(TRAP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    return;
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError(
                        "interrupted while waiting for " + description, interrupted);
            }

            StringBuilder message = new StringBuilder();
            message.append("timed out while waiting for ").append(description);
            message.append("\n  expected hook condition: ").append(expectation);
            synchronized (observations) {
                if (observations.isEmpty()) {
                    message.append("\n  the hook was NEVER invoked - the code path"
                            + " this test characterizes may no longer exist");
                } else {
                    message.append("\n  hook was invoked ")
                            .append(observations.size())
                            .append(" time(s), but never matched. observed:");
                    int limit = Math.min(observations.size(), 20);
                    for (int i = 0; i < limit; i++) {
                        message.append("\n    ").append(observations.get(i));
                    }
                    if (observations.size() > limit) {
                        message.append("\n    ... (")
                                .append(observations.size() - limit)
                                .append(" more)");
                    }
                }
            }
            throw new AssertionError(message.toString());
        }
    }

}
