package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end sequential tests for {@link AvlTree.Node#deleteSmallestDescendant()}.
 *
 * <p>Unlike {@link AvlTreeDeletionShapedRepairTest}, these tests invoke the production deletion
 * operation. They verify the unlink, shared repair, detached-node contract, parent reciprocity,
 * recursively computed heights, AVL balance, surviving node identity, and even structural
 * versions once the operation has returned.</p>
 *
 * <p>For this direction, every affected ancestor loses height through its left child. Therefore
 * the relevant local rotations are a single left rotation and a right-left double rotation.
 * The mirror direction covers the corresponding right and left-right cases.</p>
 */
class AvlTreeDeleteSmallestDescendantTest {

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

    private static void collectRotations(List<String> rotations, List<Long> repairIds) {
        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild,
                 innerGrandchild, newLocalRoot, rotatedDown) -> {
                    rotations.add(type + ":" + originalRoot.key);
                    repairIds.add(repairId);
                });
    }

    private static void clearRepairHooks() {
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        InstrumentedAvlTreeSupport.clearRepairContinuationSelectedTestHook();
        InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        InstrumentedAvlTreeSupport.setConservativeRepair(false);
    }

    private static void assertDetached(
            AvlTree.Node<Integer, String> removed, int expectedKey, int expectedHeight) {
        assertEquals(Integer.valueOf(expectedKey), removed.key);
        assertEquals("value-" + expectedKey, removed.value());
        assertEquals(expectedHeight, removed.height,
                "the detached node retains its stored height from immediately before unlink");
        assertNull(removed.parent, "detached node must not retain a parent link");
        assertNull(removed.left, "detached node must not retain a left child link");
        assertNull(removed.right, "detached node must not retain a right child link");
    }

    private static void assertEvenStructureVersion(AvlTree.Node<?, ?> node) {
        try {
            long version = STRUCTURE_VERSION_FIELD.getLong(node);
            assertEquals(0L, version & 1L,
                    "structureVersion must be even after quiescence for node " + node.key);
        } catch (IllegalAccessException exception) {
            throw new AssertionError("could not inspect structureVersion", exception);
        }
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
        assertSame(expectedParent, node.parent,
                "parent pointer must be reciprocal for key " + node.key);
        if (minimum != null) {
            assertTrue(node.key.compareTo(minimum) > 0,
                    "key " + node.key + " must be greater than lower bound " + minimum);
        }
        if (maximum != null) {
            assertTrue(node.key.compareTo(maximum) < 0,
                    "key " + node.key + " must be less than upper bound " + maximum);
        }

        int leftHeight = assertSubtree(node.left, node, minimum, node.key, visited);
        int rightHeight = assertSubtree(node.right, node, node.key, maximum, visited);
        assertTrue(Math.abs(leftHeight - rightHeight) <= 1,
                "AVL balance must hold at key " + node.key);
        int computedHeight = Math.max(leftHeight, rightHeight) + 1;
        assertEquals(computedHeight, node.height,
                "stored height must match recursively computed height at key " + node.key);
        assertEvenStructureVersion(node);
        return computedHeight;
    }

    private static Set<AvlTree.Node<Integer, String>> assertTreeConsistent(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            AvlTree.Node<Integer, String> detached) {
        AvlTree.Node<Integer, String> root = map.getInternalRootForTest();
        assertNotNull(root, "these fixtures retain a live receiver/root");
        assertSame(map.rootSentinel, map.rootSentinel.parent,
                "root sentinel remains self-parented");
        assertEvenStructureVersion(map.rootSentinel);

        Set<AvlTree.Node<Integer, String>> visited =
                Collections.newSetFromMap(new IdentityHashMap<>());
        assertSubtree(root, map.rootSentinel, null, null, visited);
        AvlTreeValidator.validateTree(map);

        if (detached != null) {
            assertFalse(visited.contains(detached), "removed node must not remain reachable");
            assertEvenStructureVersion(detached);
        }
        return visited;
    }

    @SafeVarargs
    private static void assertSameLiveNodes(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            AvlTree.Node<Integer, String>... expectedNodes) {
        for (AvlTree.Node<Integer, String> expected : expectedNodes) {
            assertSame(expected, map.findNodeInTree(expected.key),
                    "surviving key " + expected.key + " must retain its node identity");
        }
    }

    @Test
    void deletingSmallestLeafCanRequireOneSingleLeftRotation() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = leaf(5);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirteen = leaf(13);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventeen = leaf(17);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifteen =
                node(null, thirteen, 15, seventeen, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten =
                node(null, five, 10, fifteen, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> twentyFive = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirtyFive = leaf(35);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fortyFive = leaf(45);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> forty =
                node(null, thirtyFive, 40, fortyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                node(null, twentyFive, 30, forty, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, ten, 20, thirty, 4);

        System.out.println( printNodes(map.rootSentinel.right, 7, "", "A", n -> String.valueOf(n.key) + "|" + n.height) );
        System.out.println( "----------------------------------" );


        assertTreeConsistent(map, null);
        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.resetRotationCounters();
        collectRotations(rotations, repairIds);
        AvlTree.Node<Integer, String> removed;
        try {
            removed = receiver.deleteSmallestDescendant();
        } finally {
            clearRepairHooks();
        }

        assertSame(five, removed);
        assertDetached(removed, 5, 1);


        System.out.println( printNodes(map.rootSentinel.right, 7, "", "A", n -> String.valueOf(n.key) + "|" + n.height) );

        assertEquals(List.of("LEFT:10"), rotations);
        assertEquals(1, repairIds.size());
        assertEquals(1, InstrumentedAvlTreeSupport.getRotateLeftLockedCount());
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, ten, fifteen, thirteen, seventeen,
                thirty, twentyFive, forty, thirtyFive, fortyFive);
        assertTreeConsistent(map, removed);
    }

    @Test
    void deletingSmallestLeafCanRequireOneRightLeftDoubleRotation() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = leaf(5);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirteen = leaf(13);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifteen =
                node(null, thirteen, 15, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten =
                node(null, five, 10, fifteen, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twentyFive = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirtyFive = leaf(35);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                node(null, twentyFive, 30, thirtyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, ten, 20, thirty, 4);

        assertTreeConsistent(map, null);
        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.resetRotationCounters();
        collectRotations(rotations, repairIds);
        AvlTree.Node<Integer, String> removed;
        try {
            removed = receiver.deleteSmallestDescendant();
        } finally {
            clearRepairHooks();
        }

        assertSame(five, removed);
        assertDetached(removed, 5, 1);
        assertEquals(List.of("RIGHT_LEFT:10"), rotations);
        assertEquals(1, repairIds.size());
        assertEquals(1, InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, ten, thirteen, fifteen, thirty,
                twentyFive, thirtyFive);
        assertTreeConsistent(map, removed);
    }

    @Test
    void deletingSmallestLeafCanCascadeThroughTwoRightLeftRotationsInOneRepair() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // This is the valid AVL tree used by the repair proof, now with the actual removable
        // minimum leaf 1 present. Deleting it first makes node 2 right-heavy; its rotation then
        // reduces the left subtree of node 5, which makes node 5 right-heavy as well.
        InstrumentedAvlTreeSupport.TestNode<Integer, String> one = leaf(1);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> three = leaf(3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> four =
                node(null, three, 4, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> two =
                node(null, one, 2, four, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> eight = leaf(8);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> nine =
                node(null, eight, 9, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> six = leaf(6);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seven =
                node(null, six, 7, nine, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twelve = leaf(12);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eleven =
                node(null, null, 11, twelve, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten =
                node(null, seven, 10, eleven, 4);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> five =
                root(map, two, 5, ten, 5);

        assertTreeConsistent(map, null);
        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.resetRotationCounters();
        collectRotations(rotations, repairIds);
        AvlTree.Node<Integer, String> removed;
        try {
            removed = five.deleteSmallestDescendant();
        } finally {
            clearRepairHooks();
        }

        assertSame(one, removed);
        assertDetached(removed, 1, 1);
        assertEquals(List.of("RIGHT_LEFT:2", "RIGHT_LEFT:5"), rotations);
        assertEquals(2, repairIds.size());
        assertEquals(repairIds.get(0), repairIds.get(1),
                "both ancestor rotations must occur in the same repair invocation");
        assertEquals(2, InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());
        assertSame(seven, map.getInternalRootForTest(),
                "the second rotation promotes node 7 to the live tree root");
        assertSameLiveNodes(map, five, two, three, four, six, seven, eight, nine,
                ten, eleven, twelve);
        assertTreeConsistent(map, removed);
    }

    @Test
    void deletingSmallestNodeTransplantsItsOnlyRightChildAndRetainsDetachedHeight() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> replacement = leaf(15);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate =
                node(null, null, 10, replacement, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, candidate, 20, thirty, 3);

        assertTreeConsistent(map, null);
        AvlTree.Node<Integer, String> removed = receiver.deleteSmallestDescendant();

        assertSame(candidate, removed);
        assertDetached(removed, 10, 2);
        assertSame(replacement, receiver.left,
                "the sole right child of the minimum replaces the removed node");
        assertSame(receiver, replacement.parent);
        assertSame(thirty, receiver.right);
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, replacement, thirty);
        assertTreeConsistent(map, removed);
    }
}
