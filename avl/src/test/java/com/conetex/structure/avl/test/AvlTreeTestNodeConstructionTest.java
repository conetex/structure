package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AvlTreeTestNodeConstructionTest {
    @Test
    void ordinaryTreesStillConstructOrdinaryNodes() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.insertIntoTree(2, "two");
        map.insertIntoTree(1, "one");
        assertEquals(AvlTree.RootSentinel.class, map.rootSentinel.getClass());
        assertEquals(AvlTree.Node.class, map.getRoot().getClass());
        assertEquals(AvlTree.Node.class, map.getRoot().left.getClass());
        AvlTreeValidator.validateTree(map);
    }

    @Test
    void instrumentedMapConstructsTestNodesAcrossRotations() {
        int[][] shapes = {{1, 2, 3}, {3, 2, 1}, {3, 1, 2}, {1, 3, 2}};
        for (int[] shape : shapes) {
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                    new InstrumentedAvlTreeSupport.TestMap<>();
            assertSame(map.rootSentinel, map.rootSentinel.parent);
            assertInstanceOf(InstrumentedAvlTreeSupport.TestRootSentinel.class, map.rootSentinel);
            AtomicInteger factoryCalls = new AtomicInteger();
            for (int key : shape) {
                map.insertIntoTree(key, () -> {
                    factoryCalls.incrementAndGet();
                    return "value-" + key;
                }, existing -> {
                    throw new AssertionError("Unexpected update");
                });
            }
            assertEquals(3, factoryCalls.get());
            assertTestNodes(map.getRoot(), map.rootSentinel);
            assertEquals(3, map.size());
            AvlTreeValidator.validateTree(map);
        }
    }

    @Test
    void instrumentedSetConstructsTestNodes() {
        InstrumentedAvlTreeSupport.TestSet<Integer> set =
                new InstrumentedAvlTreeSupport.TestSet<>();
        for (int key : new int[]{3, 1, 2, 4, 5}) set.insertIntoTree(key);
        assertTestNodes(set.getRoot(), set.rootSentinel);
        assertEquals(5, set.size());
        AvlTreeValidator.validateTree(set);
    }

    private static <K extends Comparable<K>, V> void assertTestNodes(
            AvlTree.Node<K, V> node, AvlTree.Node<K, V> parent) {
        if (node == null) return;
        assertInstanceOf(InstrumentedAvlTreeSupport.TestNode.class, node);
        assertSame(parent, node.parent);
        assertTestNodes(node.left, node);
        assertTestNodes(node.right, node);
    }
}
