package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Contract tests for the node-level extreme-descendant deletion operations.
 *
 * <p>The production API is introduced in Phase 2/3. These tests intentionally target the
 * agreed API before its implementation and must not be run until those methods exist.</p>
 */
class AvlTreeExtremeDescendantContractTest {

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

    private static void assertDetached(AvlTree.Node<Integer, String> removed, int key) {
        assertEquals(key, removed.key);
        assertNull(removed.parent, "removed node must not retain a parent link");
        assertNull(removed.left, "removed node must not retain a left child link");
        assertNull(removed.right, "removed node must not retain a right child link");
        assertEquals("value-" + key, removed.value(), "the removed node keeps its value");
    }

    @Test
    void leafReceiverHasNoStrictDescendantAndBothOperationsAreNoOps() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, null, 20, null, 1);

        assertNull(receiver.deleteSmallestDescendant());
        assertNull(receiver.deleteLargestDescendant());

        assertSame(receiver, map.getInternalRootForTest());
        assertSame(receiver, map.findNodeInTree(20));
        assertEquals(1, receiver.recursiveSize());
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void smallestUsesOnlyLeftSubtreeAndCanRemoveItsDirectChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> onlyChild = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, onlyChild, 20, null, 2);

        AvlTree.Node<Integer, String> removed = receiver.deleteSmallestDescendant();

        assertSame(onlyChild, removed);
        assertDetached(onlyChild, 10);
        assertNull(receiver.left);
        assertSame(receiver, map.findNodeInTree(20));
        assertNull(map.findNodeInTree(10));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void smallestIsReplacedByRightSubtree() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> onlyChild = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> toDelete =
                root(map, null, 20, onlyChild, 2);

        System.out.println( "----------------------------------" );
        System.out.println( printNodes(map.rootSentinel.right, 7, "", "A", n -> String.valueOf(n.key) + "|" + n.height) );
        System.out.println( "----------------------------------" );
        AvlTree.Node<Integer, String> removed = map.rootSentinel.deleteSmallestDescendant();
        System.out.println( printNodes(map.rootSentinel.right, 7, "", "A", n -> String.valueOf(n.key) + "|" + n.height) );

        assertSame(toDelete, removed);
        assertDetached(toDelete, 20);
        assertNull(toDelete.right);
        assertSame(onlyChild, map.findNodeInTree(30));
        assertNull(map.findNodeInTree(20));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void largestUsesOnlyRightSubtreeAndCanRemoveItsDirectChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> onlyChild = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, null, 20, onlyChild, 2);

        AvlTree.Node<Integer, String> removed = receiver.deleteLargestDescendant();

        assertSame(onlyChild, removed);
        assertDetached(onlyChild, 30);
        assertNull(receiver.right);
        assertSame(receiver, map.findNodeInTree(20));
        assertNull(map.findNodeInTree(30));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void largestFallsBackToOnlyLeftSubtreeAndFindsItsRightmostNode() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> onlyChild = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, onlyChild, 20, null, 2);

        AvlTree.Node<Integer, String> removed = receiver.deleteLargestDescendant();

        assertSame(onlyChild, removed);
        assertDetached(onlyChild, 10);
        assertNull(receiver.left);
        assertSame(receiver, map.findNodeInTree(20));
        assertNull(map.findNodeInTree(10));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void smallestAndLargestSelectOppositeSubtreesWhenBothExist() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> left = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, left, 20, right, 2);

        AvlTree.Node<Integer, String> removedSmallest = receiver.deleteSmallestDescendant();
        AvlTree.Node<Integer, String> removedLargest = receiver.deleteLargestDescendant();

        assertSame(left, removedSmallest);
        assertSame(right, removedLargest);
        assertDetached(left, 10);
        assertDetached(right, 30);
        assertNull(receiver.left);
        assertNull(receiver.right);
        assertSame(receiver, map.findNodeInTree(20));
        assertEquals(1, receiver.height());
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void smallestAndLargestCanTraverseMoreThanOneEdgeAndPreserveReceiverIdentity() {
        DeepFixture fixture = deepFixture();

        AvlTree.Node<Integer, String> removedSmallest =
                fixture.receiver.deleteSmallestDescendant();
        AvlTree.Node<Integer, String> removedLargest =
                fixture.receiver.deleteLargestDescendant();

        assertSame(fixture.smallest, removedSmallest);
        assertSame(fixture.largest, removedLargest);
        assertDetached(fixture.smallest, 10);
        assertDetached(fixture.largest, 90);
        assertSame(fixture.receiver, fixture.map.findNodeInTree(50));
        for (AvlTree.Node<Integer, String> survivor : fixture.survivors()) {
            assertSame(survivor, fixture.map.findNodeInTree(survivor.key));
        }
        assertNull(fixture.map.findNodeInTree(10));
        assertNull(fixture.map.findNodeInTree(90));
        AvlTreeValidator.validateTree(fixture.map);
    }

    @Test
    void operationOnNonRootReceiverPreservesItsAncestorsAndSibling() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> smallest = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> innerRight = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                node(null, smallest, 20, innerRight, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> outerRight = leaf(60);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> outerRoot =
                root(map, receiver, 40, outerRight, 3);

        AvlTree.Node<Integer, String> removed = receiver.deleteSmallestDescendant();

        assertSame(smallest, removed);
        assertDetached(smallest, 10);
        assertSame(receiver, outerRoot.left);
        assertSame(outerRoot, receiver.parent);
        assertSame(innerRight, receiver.right);
        assertSame(outerRight, outerRoot.right);
        assertSame(receiver, map.findNodeInTree(20));
        assertSame(outerRoot, map.findNodeInTree(40));
        AvlTreeValidator.validateTree(map);
    }


    @Test
    void detachedReceiversAreRejected() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, candidate, 20, null, 2);

        AvlTree.Node<Integer, String> detached = receiver.deleteSmallestDescendant();
        assertSame(candidate, detached);
        assertDetached(detached, 10);
        assertThrows(IllegalStateException.class, detached::deleteSmallestDescendant);
        assertThrows(IllegalStateException.class, detached::deleteLargestDescendant);

        assertSame(receiver, map.getInternalRootForTest());
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void rootSentinelOnEmptyTreeReturnsNull() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        assertNull(map.rootSentinel.deleteSmallestDescendant());
        assertNull(map.rootSentinel.deleteLargestDescendant());
        assertNull(map.getInternalRootForTest());
    }

    @Test
    void rootSentinelRemovesGlobalExtremesLikeADeque() {
        DeepFixture fixture = deepFixture();

        AvlTree.Node<Integer, String> first = fixture.map.rootSentinel.deleteSmallestDescendant();
        AvlTree.Node<Integer, String> last = fixture.map.rootSentinel.deleteLargestDescendant();

        assertSame(fixture.smallest, first);
        assertSame(fixture.largest, last);
        assertDetached(fixture.smallest, 10);
        assertDetached(fixture.largest, 90);
        assertSame(fixture.receiver, fixture.map.getInternalRootForTest());
        AvlTreeValidator.validateTree(fixture.map);
    }

    @Test
    void rootSentinelRemovesTheRootWhenItIsTheExtreme() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> onlyChild = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> toDelete =
                root(map, onlyChild, 20, null, 2);

        AvlTree.Node<Integer, String> removed = map.rootSentinel.deleteLargestDescendant();

        assertSame(toDelete, removed);
        assertDetached(toDelete, 20);
        assertSame(onlyChild, map.getInternalRootForTest());
        assertSame(map.rootSentinel, onlyChild.parent);
        AvlTreeValidator.validateTree(map);

        assertSame(onlyChild, map.rootSentinel.deleteSmallestDescendant());
        assertDetached(onlyChild, 10);
        assertNull(map.getInternalRootForTest());
    }

    @Test
    void smallestTransplantsItsOnlyRightChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> replacement = leaf(15);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate =
                node(null, null, 10, replacement, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> right = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, candidate, 20, right, 3);

        AvlTree.Node<Integer, String> removed = receiver.deleteSmallestDescendant();

        assertSame(candidate, removed);
        assertDetached(candidate, 10);
        assertSame(replacement, receiver.left);
        assertSame(receiver, replacement.parent);
        assertEquals(2, candidate.height(),
                "detaching the candidate must preserve its pre-removal stored height");
        assertSame(right, receiver.right);
        assertSame(receiver, map.findNodeInTree(20));
        assertSame(replacement, map.findNodeInTree(15));
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void largestTransplantsItsOnlyLeftChild() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> left = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> replacement = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate =
                node(null, replacement, 30, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, left, 20, candidate, 3);

        AvlTree.Node<Integer, String> removed = receiver.deleteLargestDescendant();

        assertSame(candidate, removed);
        assertDetached(candidate, 30);
        assertSame(left, receiver.left);
        assertSame(replacement, receiver.right);
        assertSame(receiver, replacement.parent);
        assertEquals(2, candidate.height(),
                "detaching the candidate must preserve its pre-removal stored height");
        assertSame(receiver, map.findNodeInTree(20));
        assertSame(replacement, map.findNodeInTree(25));
        AvlTreeValidator.validateTree(map);
    }


    private static DeepFixture deepFixture() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        InstrumentedAvlTreeSupport.TestNode<Integer, String> smallest = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftOther = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftMiddle =
                node(null, smallest, 20, leftOther, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftBranchRight = leaf(40);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> leftBranch =
                node(null, leftMiddle, 30, leftBranchRight, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> largest = leaf(90);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> rightMiddleLeft = leaf(75);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> rightMiddle =
                node(null, rightMiddleLeft, 80, largest, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> rightBranchLeft = leaf(60);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> rightBranch =
                node(null, rightBranchLeft, 70, rightMiddle, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, leftBranch, 50, rightBranch, 4);

        return new DeepFixture(map, receiver, smallest, largest,
                leftOther, leftMiddle, leftBranch, rightMiddle, rightBranch,
                leftBranchRight, rightBranchLeft, rightMiddleLeft);
    }

    private record DeepFixture(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> smallest,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> largest,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> leftOther,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> leftMiddle,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> leftBranch,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rightMiddle,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rightBranch,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> leftBranchRight,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rightBranchLeft,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> rightMiddleLeft) {
        private java.util.List<AvlTree.Node<Integer, String>> survivors() {
            return java.util.List.of(receiver, leftOther, leftMiddle, leftBranch,
                    rightMiddle, rightBranch, leftBranchRight, rightBranchLeft, rightMiddleLeft);
        }
    }
}
