package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end sequential tests for {@link AvlTree.Node#deleteLargestDescendant()}.
 *
 * <p>These tests invoke the production largest-deletion operation. They verify the unlinking,
 * shared repair, detached-node contract, parent reciprocity, recursively computed heights,
 * AVL balance, surviving node identity, and even structural versions after the operation
 * returns. The fixtures are the structural mirrors of the smallest-deletion fixtures where
 * applicable.</p>
 */
class AvlTreeDeleteLargestDescendantTest {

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
    void deletingLargestLeafCanRequireOneSingleRightRotation() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // Structural mirror of the single-LEFT smallest-deletion fixture (key = 100 - key).
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fiftyFive = leaf(55);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixtyFive = leaf(65);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixty =
                node(null, fiftyFive, 60, sixtyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventyFive = leaf(75);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                node(null, sixty, 70, seventyFive, 3);

        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightyThree = leaf(83);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightySeven = leaf(87);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightyFive =
                node(null, eightyThree, 85, eightySeven, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninetyFive = leaf(95);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninety =
                node(null, eightyFive, 90, ninetyFive, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, seventy, 80, ninety, 4);

        assertTreeConsistent(map, null);
        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.resetRotationCounters();
        collectRotations(rotations, repairIds);
        AvlTree.Node<Integer, String> removed;
        try {
            removed = receiver.deleteLargestDescendant();
        } finally {
            clearRepairHooks();
        }

        assertSame(ninetyFive, removed);
        assertDetached(removed, 95, 1);
        assertEquals(List.of("RIGHT:90"), rotations);
        assertEquals(1, repairIds.size());
        assertEquals(1, InstrumentedAvlTreeSupport.getRotateRightLockedCount());
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, seventy, sixty, fiftyFive, sixtyFive,
                seventyFive, ninety, eightyFive, eightyThree, eightySeven);
        assertTreeConsistent(map, removed);
    }

    @Test
    void deletingLargestLeafCanRequireOneLeftRightDoubleRotation() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();

        // Structural mirror of the single-RIGHT_LEFT smallest-deletion fixture.
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixtyFive = leaf(65);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventyFive = leaf(75);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                node(null, sixtyFive, 70, seventyFive, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightySeven = leaf(87);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eightyFive =
                node(null, null, 85, eightySeven, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninetyFive = leaf(95);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ninety =
                node(null, eightyFive, 90, ninetyFive, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, seventy, 80, ninety, 4);

        assertTreeConsistent(map, null);
        List<String> rotations = new ArrayList<>();
        List<Long> repairIds = new ArrayList<>();
        InstrumentedAvlTreeSupport.resetRotationCounters();
        collectRotations(rotations, repairIds);
        AvlTree.Node<Integer, String> removed;
        try {
            removed = receiver.deleteLargestDescendant();
        } finally {
            clearRepairHooks();
        }

        assertSame(ninetyFive, removed);
        assertDetached(removed, 95, 1);
        assertEquals(List.of("LEFT_RIGHT:90"), rotations);
        assertEquals(1, repairIds.size());
        assertEquals(1, InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount());
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, seventy, sixtyFive, seventyFive,
                ninety, eightyFive, eightySeven);
        assertTreeConsistent(map, removed);
    }

    @Test
    void mirroredSmallestAndLargestDeletionsCascadeThroughTheirMirrorRotations() {
        CascadePair pair = mirroredCascadeFixture();

        List<String> smallestRotations = new ArrayList<>();
        List<Long> smallestRepairIds = new ArrayList<>();
        List<String> largestRotations = new ArrayList<>();
        List<Long> largestRepairIds = new ArrayList<>();
        boolean[] collectingLargest = {false};
        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild,
                 innerGrandchild, newLocalRoot, rotatedDown) -> {
                    if (collectingLargest[0]) {
                        largestRotations.add(type + ":" + originalRoot.key);
                        largestRepairIds.add(repairId);
                    } else {
                        smallestRotations.add(type + ":" + originalRoot.key);
                        smallestRepairIds.add(repairId);
                    }
                });
        InstrumentedAvlTreeSupport.resetRotationCounters();

        AvlTree.Node<Integer, String> removedSmallest;
        AvlTree.Node<Integer, String> removedLargest;
        try {
            removedSmallest = pair.originalReceiver.deleteSmallestDescendant();
            collectingLargest[0] = true;
            removedLargest = pair.mirroredReceiver.deleteLargestDescendant();
        } finally {
            clearRepairHooks();
        }

        AvlTree.Node<Integer, String> mirroredSmallest = pair.mirrorOf.get(pair.smallestLeaf);
        assertNotNull(mirroredSmallest);
        assertSame(pair.smallestLeaf, removedSmallest);
        assertSame(mirroredSmallest, removedLargest);
        assertDetached(removedSmallest, 1, 1);
        assertDetached(removedLargest, 99, 1);

        assertEquals(List.of("RIGHT_LEFT:2", "RIGHT_LEFT:5"), smallestRotations);
        assertEquals(List.of("LEFT_RIGHT:98", "LEFT_RIGHT:95"), largestRotations);
        assertEquals(2, smallestRepairIds.size());
        assertEquals(smallestRepairIds.get(0), smallestRepairIds.get(1),
                "both smallest-side rotations must belong to one repair invocation");
        assertEquals(2, largestRepairIds.size());
        assertEquals(largestRepairIds.get(0), largestRepairIds.get(1),
                "both largest-side rotations must belong to one repair invocation");
        assertEquals(2, InstrumentedAvlTreeSupport.getRotateRightLeftLockedCount());
        assertEquals(2, InstrumentedAvlTreeSupport.getRotateLeftRightLockedCount());

        AvlTree.Node<Integer, String> originalLiveRoot = pair.originalMap.getInternalRootForTest();
        AvlTree.Node<Integer, String> mirroredLiveRoot = pair.mirroredMap.getInternalRootForTest();
        assertSame(pair.mirrorOf.get(originalLiveRoot), mirroredLiveRoot,
                "the resulting roots must remain structural mirrors");
        assertMirroredTopology(originalLiveRoot, mirroredLiveRoot, pair.mirrorOf);

        Set<AvlTree.Node<Integer, String>> originalLive =
                assertTreeConsistent(pair.originalMap, removedSmallest);
        Set<AvlTree.Node<Integer, String>> mirroredLive =
                assertTreeConsistent(pair.mirroredMap, removedLargest);
        assertEquals(originalLive.size(), mirroredLive.size());
        for (AvlTree.Node<Integer, String> original : pair.originalNodes) {
            AvlTree.Node<Integer, String> mirrored = pair.mirrorOf.get(original);
            assertNotNull(mirrored);
            if (original == pair.smallestLeaf) {
                assertFalse(originalLive.contains(original), "the removed original node must be absent");
                assertFalse(mirroredLive.contains(mirrored), "the mirrored removed node must be absent");
            } else {
                assertSame(original, pair.originalMap.findNodeInTree(original.key));
                assertSame(mirrored, pair.mirroredMap.findNodeInTree(mirrored.key));
                assertTrue(originalLive.contains(original));
                assertTrue(mirroredLive.contains(mirrored));
            }
        }
    }

    @Test
    void deletingLargestNodeTransplantsItsOnlyLeftChildAndRetainsDetachedHeight() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> replacement = leaf(25);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> candidate =
                node(null, replacement, 30, null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> receiver =
                root(map, ten, 20, candidate, 3);

        assertTreeConsistent(map, null);
        AvlTree.Node<Integer, String> removed = receiver.deleteLargestDescendant();

        assertSame(candidate, removed);
        assertDetached(removed, 30, 2);
        assertSame(ten, receiver.left);
        assertSame(replacement, receiver.right,
                "the sole left child of the maximum replaces the removed node");
        assertSame(receiver, replacement.parent);
        assertSame(receiver, map.getInternalRootForTest());
        assertSameLiveNodes(map, receiver, ten, replacement);
        assertTreeConsistent(map, removed);
    }

    private static CascadePair mirroredCascadeFixture() {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> originalMap =
                new InstrumentedAvlTreeSupport.TestMap<>();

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
                root(originalMap, two, 5, ten, 5);

        List<AvlTree.Node<Integer, String>> originalNodes = List.of(
                one, two, three, four, five, six, seven, eight, nine, ten, eleven, twelve);
        InstrumentedAvlTreeSupport.TestMap<Integer, String> mirroredMap =
                new InstrumentedAvlTreeSupport.TestMap<>();
        Map<AvlTree.Node<Integer, String>, AvlTree.Node<Integer, String>> mirrorOf =
                new IdentityHashMap<>();
        AvlTree.Node<Integer, String> mirroredRoot = mirrorSubtree(
                five, mirroredMap.rootSentinel, mirrorOf);
        mirroredMap.rootSentinel.right = mirroredRoot;

        return new CascadePair(originalMap, five, one, mirroredMap, mirroredRoot,
                mirrorOf, originalNodes);
    }

    private static AvlTree.Node<Integer, String> mirrorSubtree(
            AvlTree.Node<Integer, String> original,
            AvlTree.Node<Integer, String> mirroredParent,
            Map<AvlTree.Node<Integer, String>, AvlTree.Node<Integer, String>> mirrorOf) {
        if (original == null) {
            return null;
        }

        InstrumentedAvlTreeSupport.TestNode<Integer, String> mirrored =
                node(mirroredParent, null, 100 - original.key, null, original.height);
        mirrorOf.put(original, mirrored);
        mirrored.left = mirrorSubtree(original.right, mirrored, mirrorOf);
        mirrored.right = mirrorSubtree(original.left, mirrored, mirrorOf);
        return mirrored;
    }

    private static void assertMirroredTopology(
            AvlTree.Node<Integer, String> original,
            AvlTree.Node<Integer, String> mirrored,
            Map<AvlTree.Node<Integer, String>, AvlTree.Node<Integer, String>> mirrorOf) {
        if (original == null) {
            assertNull(mirrored);
            return;
        }
        assertSame(mirrorOf.get(original), mirrored,
                "each surviving original node must correspond to its mirrored identity");
        assertEquals(Integer.valueOf(100 - original.key), mirrored.key);
        assertMirroredTopology(original.left, mirrored.right, mirrorOf);
        assertMirroredTopology(original.right, mirrored.left, mirrorOf);
    }

    private record CascadePair(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> originalMap,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> originalReceiver,
            InstrumentedAvlTreeSupport.TestNode<Integer, String> smallestLeaf,
            InstrumentedAvlTreeSupport.TestMap<Integer, String> mirroredMap,
            AvlTree.Node<Integer, String> mirroredReceiver,
            Map<AvlTree.Node<Integer, String>, AvlTree.Node<Integer, String>> mirrorOf,
            List<AvlTree.Node<Integer, String>> originalNodes) {
    }
}
