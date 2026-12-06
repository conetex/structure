package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Contract tests for deletion of an arbitrary key from the AVL tree.
 *
 * <p>The production API is introduced in merge 016. These tests describe its intended contract:
 * delete returns the detached node, or {@code null} if the key is absent.</p>
 */
class AvlTreeDeleteAnyNodeContractTest {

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

    private static void assertDetached(AvlTree.Node<Integer, String> removed, int key, int oldHeight) {
        assertEquals(key, removed.key);
        assertEquals("value-" + key, removed.value());
        assertEquals(oldHeight, removed.height(), "detached node retains its old stored height");
        assertNull(removed.parent);
        assertNull(removed.left);
        assertNull(removed.right);
    }

    @Test
    void deletingAbsentKeyIsANoOp() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                root(map, ten, 20, thirty, 2);

        assertNull(map.delete(25));

        assertSame(twenty, map.getInternalRootForTest());
        assertSame(ten, map.findNodeInTree(10));
        assertSame(twenty, map.findNodeInTree(20));
        assertSame(thirty, map.findNodeInTree(30));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingLeafBelowRootDetachesOnlyTheTarget() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                root(map, ten, 20, thirty, 2);

        AvlTree.Node<Integer, String> removed = map.delete(10);

        assertSame(ten, removed);
        assertDetached(removed, 10, 1);
        assertSame(twenty, map.getInternalRootForTest());
        assertNull(twenty.left);
        assertSame(thirty, twenty.right);
        assertSame(twenty, map.findNodeInTree(20));
        assertNull(map.findNodeInTree(10));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingRootLeafMakesTreeEmpty() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                root(map, null, 20, null, 1);

        AvlTree.Node<Integer, String> removed = map.delete(20);

        assertSame(twenty, removed);
        assertDetached(removed, 20, 1);
        assertNull(map.getInternalRootForTest());
        assertNull(map.findNodeInTree(20));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingNodeWithOnlyLeftChildTransplantsThatChildSubtree() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twentyFive = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                node(null, ten, 20, twentyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> targetThirty =
                node(null, twenty, 30, null, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixty = leaf(60);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eighty = leaf(80);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                node(null, sixty, 70, eighty, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifty =
                root(map, targetThirty, 50, seventy, 4);

        AvlTree.Node<Integer, String> removed = map.delete(30);

        assertSame(targetThirty, removed);
        assertDetached(removed, 30, 3);
        assertSame(twenty, fifty.left);
        assertSame(ten, twenty.left);
        assertSame(twentyFive, twenty.right);
        assertSame(fifty, twenty.parent);
        assertSame(twenty, map.findNodeInTree(20));
        assertSame(ten, map.findNodeInTree(10));
        assertSame(twentyFive, map.findNodeInTree(25));
        assertNull(map.findNodeInTree(30));
        assertSame(seventy, map.findNodeInTree(70));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingNodeWithOnlyRightChildTransplantsThatChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eighty = leaf(80);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                node(null, null, 70, eighty, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifty =
                root(map, thirty, 50, seventy, 3);

        AvlTree.Node<Integer, String> removed = map.delete(70);

        assertSame(seventy, removed);
        assertDetached(removed, 70, 2);
        assertSame(eighty, fifty.right);
        assertSame(fifty, eighty.parent);
        assertSame(thirty, fifty.left);
        assertNull(map.findNodeInTree(70));
        assertSame(eighty, map.findNodeInTree(80));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingRootWithOneChildPromotesTheExistingChildIdentity() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                root(map, ten, 20, null, 2);

        AvlTree.Node<Integer, String> removed = map.delete(20);

        assertSame(twenty, removed);
        assertDetached(removed, 20, 2);
        assertSame(ten, map.getInternalRootForTest());
        assertSame(map.rootSentinel, ten.parent);
        assertSame(ten, map.findNodeInTree(10));
        assertNull(map.findNodeInTree(20));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingTwoChildNodeWithDirectSuccessorPromotesSuccessorIdentity() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = leaf(5);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirtyFive = leaf(35);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                node(null, null, 30, thirtyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                root(map, five, 20, thirty, 3);

        AvlTree.Node<Integer, String> removed = map.delete(20);

        assertSame(twenty, removed);
        assertDetached(removed, 20, 3);
        assertSame(thirty, map.getInternalRootForTest());
        assertSame(five, thirty.left);
        assertSame(thirtyFive, thirty.right);
        assertSame(thirty, thirtyFive.parent);
        assertSame(map.rootSentinel, thirty.parent);
        assertNull(map.findNodeInTree(20));
        assertSame(five, map.findNodeInTree(5));
        assertSame(thirty, map.findNodeInTree(30));
        assertSame(thirtyFive, map.findNodeInTree(35));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void deletingTwoChildNodeWithDeeperSuccessorTransplantsItsRightChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty = leaf(20);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirtyFive = leaf(35);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fortyFive = leaf(45);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> forty =
                node(null, thirtyFive, 40, fortyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                node(null, twenty, 30, forty, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixtyFive = leaf(65);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixty =
                node(null, null, 60, sixtyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventyFive = leaf(75);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                node(null, sixty, 70, seventyFive, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightyFive = leaf(85);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninetyFive = leaf(95);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninety =
                node(null, eightyFive, 90, ninetyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eighty =
                node(null, seventy, 80, ninety, 4);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifty =
                root(map, thirty, 50, eighty, 5);

        AvlTree.Node<Integer, String> removed = map.delete(50);

        assertSame(fifty, removed);
        assertDetached(removed, 50, 5);
        assertSame(sixty, map.getInternalRootForTest(),
                "the in-order successor node itself must be moved into the target position");
        assertSame(thirty, sixty.left);
        assertSame(eighty, sixty.right);
        assertSame(sixty, thirty.parent);
        assertSame(sixty, eighty.parent);
        assertSame(seventy, eighty.left);
        assertSame(ninety, eighty.right);
        assertSame(sixtyFive, seventy.left,
                "the successor's only child must replace it at its former position");
        assertSame(seventyFive, seventy.right);
        assertSame(seventy, eighty.left);
        assertSame(map.rootSentinel, sixty.parent);
        assertNull(map.findNodeInTree(50));
        assertSame(sixty, map.findNodeInTree(60));
        assertSame(sixtyFive, map.findNodeInTree(65));
        assertSame(seventy, map.findNodeInTree(70));
        assertSame(eighty, map.findNodeInTree(80));
        AvlTreeValidator.validateTree(map);
    }
}
