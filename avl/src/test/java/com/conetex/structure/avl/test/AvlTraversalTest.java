package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import com.conetex.structure.avl.AvlTraversal;
import com.conetex.structure.avl.AvlTree;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the stackless {@link AvlTraversal} against recursive and value-based references.
 */
class AvlTraversalTest {

    private static void reference(AvlTree.Node<Integer, Integer> node, AvlTraversal.Order order, List<Integer> out) {
        if (node == null) {
            return;
        }
        switch (order) {
            case PRE_ORDER -> {
                out.add(node.key);
                reference(node.left, order, out);
                reference(node.right, order, out);
            }
            case IN_ORDER -> {
                reference(node.left, order, out);
                out.add(node.key);
                reference(node.right, order, out);
            }
            case REVERSE_ORDER -> {
                reference(node.right, order, out);
                out.add(node.key);
                reference(node.left, order, out);
            }
            case POST_ORDER -> {
                reference(node.left, order, out);
                reference(node.right, order, out);
                out.add(node.key);
            }
        }
    }

    private static List<Integer> drain(Iterator<Integer> it) {
        List<Integer> result = new ArrayList<>();
        while (it.hasNext()) {
            result.add(it.next());
        }
        return result;
    }

    private static Iterator<Integer> newIterator(AvlTraversal.Order order, AvlTree.Node<Integer, Integer> root) {
        return switch (order) {
            case IN_ORDER -> new AvlTraversal.InOrderSetIterator<>(root);
            case REVERSE_ORDER -> new AvlTraversal.ReverseSetIterator<>(root);
            case PRE_ORDER -> new AvlTraversal.PreOrderSetIterator<>(root);
            case POST_ORDER -> new AvlTraversal.PostOrderSetIterator<>(root);
        };
    }

    private static void assertAllOrders(AvlSet<Integer> set) {
        for (AvlTraversal.Order order : AvlTraversal.Order.values()) {
            List<Integer> expected = new ArrayList<>();
            reference(set.getRoot(), order, expected);
            assertEquals(expected, drain(newIterator(order, set.getRoot())), order.name());
        }
        List<Integer> expectedInOrder = new ArrayList<>();
        reference(set.getRoot(), AvlTraversal.Order.IN_ORDER, expectedInOrder);
        assertEquals(expectedInOrder, drain(set.iterator()));
        List<Integer> expectedReverseOrder = new ArrayList<>();
        reference(set.getRoot(), AvlTraversal.Order.REVERSE_ORDER, expectedReverseOrder);
        assertEquals(expectedReverseOrder, drain(set.reverseIterator()));
        assertEquals(expectedReverseOrder, drain(set.reverseIterable().iterator()));
    }

    @Test
    void setUsesNewIteratorsAndThrowsAfterExhaustion() {
        AvlSet<Integer> set = new AvlSet<>();
        set.add(2);
        set.add(1);
        set.add(3);

        Iterator<Integer> ascending = set.iterator();
        Iterator<Integer> descending = set.reverseIterator();
        Iterator<Integer> iterable = set.reverseIterable().iterator();
        assertInstanceOf(AvlTraversal.InOrderSetIterator.class, ascending);
        assertInstanceOf(AvlTraversal.ReverseSetIterator.class, descending);
        assertInstanceOf(AvlTraversal.ReverseSetIterator.class, iterable);
        assertEquals(List.of(1, 2, 3), drain(ascending));
        assertEquals(List.of(3, 2, 1), drain(descending));
        assertEquals(List.of(3, 2, 1), drain(iterable));
        assertThrows(NoSuchElementException.class, ascending::next);
        assertThrows(NoSuchElementException.class, descending::next);
        assertThrows(NoSuchElementException.class, iterable::next);
    }

    @Test
    void emptyTree() {
        AvlSet<Integer> set = new AvlSet<>();
        assertAllOrders(set);
        Iterator<Integer> it = new AvlTraversal.InOrderSetIterator<>(set.getRoot());
        assertFalse(it.hasNext());
        assertThrows(NoSuchElementException.class, it::next);
    }

    @Test
    void singleNode() {
        AvlSet<Integer> set = new AvlSet<>();
        set.add(1);
        assertAllOrders(set);
    }

    @Test
    void ascendingAndDescendingInserts() {
        AvlSet<Integer> asc = new AvlSet<>();
        AvlSet<Integer> desc = new AvlSet<>();
        for (int i = 0; i < 100; i++) {
            asc.add(i);
            desc.add(100 - i);
        }
        assertAllOrders(asc);
        assertAllOrders(desc);
    }

    @Test
    void randomTreesIncludingDeletes() {
        Random random = new Random(42);
        for (int round = 0; round < 50; round++) {
            AvlSet<Integer> set = new AvlSet<>();
            int n = random.nextInt(200);
            for (int i = 0; i < n; i++) {
                set.add(random.nextInt(500));
            }
            assertAllOrders(set);
            for (int i = 0; i < n / 2; i++) {
                set.deleteFromTree(random.nextInt(500));
            }
            assertAllOrders(set);
        }
    }

    @Test
    void mapIteratorsMatchExpectedOrders() {
        AvlMap<Integer, String> map = new AvlMap<>();
        Random random = new Random(7);
        java.util.SortedSet<Integer> expectedKeys = new java.util.TreeSet<>();
        for (int i = 0; i < 300; i++) {
            int k = random.nextInt(1000);
            map.insertOrReplace(k, "v" + k);
            expectedKeys.add(k);
        }
        Iterator<AvlTree.Entry<Integer, String>> it = map.iterator();
        assertInstanceOf(AvlTraversal.InOrderMapIterator.class, it);
        List<Integer> actualInOrder = new ArrayList<>();
        it.forEachRemaining(entry -> actualInOrder.add(entry.key()));
        assertEquals(new ArrayList<>(expectedKeys), actualInOrder);

        List<Integer> expectedReverseOrder = new ArrayList<>(expectedKeys);
        java.util.Collections.reverse(expectedReverseOrder);
        it = map.reverseIterator();
        assertInstanceOf(AvlTraversal.ReverseMapIterator.class, it);
        List<Integer> actualReverseOrder = new ArrayList<>();
        it.forEachRemaining(entry -> actualReverseOrder.add(entry.key()));
        assertEquals(expectedReverseOrder, actualReverseOrder);
        assertFalse(it.hasNext());
        assertThrows(NoSuchElementException.class, it::next);
        assertInstanceOf(AvlTraversal.ReverseMapIterator.class, map.reverseIterable().iterator());
    }


}


