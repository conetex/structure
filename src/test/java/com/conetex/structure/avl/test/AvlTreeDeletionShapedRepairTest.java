package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Focused tests for the existing repair loop after a deletion-shaped height reduction.
 *
 * <p>The fixtures represent the tree immediately after an extreme leaf has been unlinked:
 * the removed leaf is absent, while the former parent's and ancestors' stored heights still
 * contain their pre-removal values. No production deletion method is involved.</p>
 */
class AvlTreeDeletionShapedRepairTest {

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> node(
            AvlTree.Node<Integer, String> left,
            int key,
            AvlTree.Node<Integer, String> right,
            int storedHeight) {
        return new InstrumentedAvlTreeSupport.TestNode<>(
                null, left, key, "value-" + key, right, storedHeight);
    }

    private static InstrumentedAvlTreeSupport.TestNode<Integer, String> leaf(int key) {
        return node(null, key, null, 1);
    }

    private static int height(AvlTree.Node<Integer, String> node) {
        return node == null ? 0 : node.height;
    }

    @Test
    void unchangedHeightButInvalidBalanceCanCascadeThroughTwoHigherRotations() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // This is the live shape after deleting the former leaf 1 from:
        //       5
        //      / \
        //     2   10
        //    / \
        //   1   4
        //      /
        //     3
        // The removed leaf is already absent, but node 2 retains its old height 3.
        InstrumentedAvlTreeSupport.TestNode<Integer, String> three = leaf(3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> four = node(three, 4, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> two = node(null, 2, four, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> eight = leaf(8);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> nine = node(eight, 9, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> six = leaf(6);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seven = node(six, 7, nine, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twelve = leaf(12);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eleven = node(null, 11, twelve, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = node(seven, 10, eleven, 4);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = node(two, 5, ten, 5);
        five.parent = map.rootSentinel;
        map.rootSentinel.right = five;

        // Node 2's recomputed height is still 3, exactly its stored height, but its balance is -2.
        assertEquals(3, two.height);
        assertEquals(3, Math.max(height(two.left), height(two.right)) + 1);
        assertEquals(-2, height(two.left) - height(two.right));

        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.setConservativeRepair(false);
        InstrumentedAvlTreeSupport.resetRotationCounters();
        try {
            InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                    (type, repairId, outerParent, originalRoot, heavyChild,
                     innerGrandchild, newLocalRoot, rotatedDown) -> {
                        rotations.add(type + ":" + originalRoot.key);
                        repairIds.add(repairId);
                    });

            // Repair starts at the removed leaf's former parent, node 2.
            two.rebalanceRepairWithWriteLocksImpl(two);
        } finally {
            InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        }

        assertEquals(List.of("RIGHT_LEFT:2", "RIGHT_LEFT:5"), rotations,
                "the first rotation must reduce node 2's subtree and the second must repair node 5");
        assertEquals(2, InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());
        assertEquals(2, repairIds.size());
        assertEquals(repairIds.get(0), repairIds.get(1),
                "both rotations must belong to the same repair invocation");
        assertSame(seven, map.getInternalRootForTest(),
                "the second rotation must promote node 7 to the tree root");
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void balancedUnchangedAncestorIsTheRunLevelEarlyExitPointAfterHeightDecrease() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // The omitted leaf 1 was the left child of node 2. Node 2 therefore still stores
        // its pre-delete height 2, while its post-delete height is 1.
        InstrumentedAvlTreeSupport.TestNode<Integer, String> formerParent =
                node(null, 2, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = leaf(5);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> four = node(null, 4, five, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> three = node(formerParent, 3, four, 3);
        three.parent = map.rootSentinel;
        map.rootSentinel.right = three;

        List<String> continuations = new ArrayList<>();
        InstrumentedAvlTreeSupport.setConservativeRepair(false);
        try {
            InstrumentedAvlTreeSupport.setRepairContinuationSelectedTestHook(
                    (previous, next, direction) -> continuations.add(
                            previous.key + "->" + (next == null ? "null" : next.key)));

            formerParent.rebalanceRepairWithWriteLocksImpl(formerParent);
        } finally {
            InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        }

        assertEquals(List.of("2->3", "3->null"), continuations,
                "repair must ascend from the shortened node and stop at the balanced, unchanged-height ancestor");
        assertEquals(1, formerParent.height);
        assertEquals(3, three.height,
                "the ancestor keeps its old height because its other subtree still determines the height");
        AvlTreeValidator.validateTree(map);
    }
}
