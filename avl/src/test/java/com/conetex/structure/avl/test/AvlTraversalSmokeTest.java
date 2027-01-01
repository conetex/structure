package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlSet;
import com.conetex.structure.avl.AvlTraversal;
import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTree;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Smoke tests for the stackless traversal iterators.
 */
class AvlTraversalSmokeTest {

    /**
     * Draining an {@link AvlTraversal.InOrderSetIterator} succeeds; calling next after exhaustion throws.
     */
    @Test
    void inOrderSetIteratorCanBeConstructedAndDrained() {
        AvlSet<Integer> set = new AvlSet<>();
        set.add(3);
        set.add(1);
        set.add(2);

        AvlTree.Node<Integer, Integer> root = set.getRoot();
        Iterator<Integer> iterator = new AvlTraversal.InOrderSetIterator<>(root);

        while (iterator.hasNext()) {
            iterator.next();
        }
        assertThrows(NoSuchElementException.class, iterator::next);
    }

    /**
     * The new reverse map iterator returns map entries in descending key order.
     */
    @Test
    void reverseMapIteratorReturnsEntriesInDescendingOrder() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.insertOrReplace(1, "one");
        map.insertOrReplace(2, "two");
        map.insertOrReplace(3, "three");

        List<Integer> keys = new ArrayList<>();
        Iterator<AvlTree.Entry<Integer, String>> iterator = new AvlTraversal.ReverseMapIterator<>(map.getRoot());
        iterator.forEachRemaining(entry -> keys.add(entry.key()));

        assertEquals(List.of(3, 2, 1), keys);
    }

}

