package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import com.conetex.structure.avl.AvlTraversal;
import com.conetex.structure.avl.AvlTree;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Simple smoke tests for {@link AvlTraversal} members that otherwise have no caller anywhere in
 * the codebase. Expected result: calling these methods does not throw any exception.
 */
class AvlTraversalSmokeTest {

    /**
     * Simple smoke test: constructing an {@link AvlTraversal.InOrderSetIterator} and draining it
     * must not throw any exception.
     */
    @Test
    void inOrderSetIteratorCanBeConstructedAndDrained() {
        AvlSet<Integer> set = new AvlSet<>();
        set.add(3);
        set.add(1);
        set.add(2);

        AvlTree.AbstractNode<Integer, Integer> root = set.getRoot();
        Iterator<Integer> iterator = new AvlTraversal.InOrderSetIterator<>(root);

        while (iterator.hasNext()) {
            iterator.next();
        }
        // expected result: reaching this point without an exception
    }

    /**
     * Simple smoke test: calling {@code AvlTraversal.TreeSnapshotable#reverseOrderSnapshot()} and
     * iterating over the resulting snapshot must not throw any exception.
     *
     * <p>The method is package-private in the main module's {@code com.conetex.structure.avl}
     * package, which is a different module than this test; reflection is used because the test
     * module cannot declare classes in that package (split package across modules).</p>
     */
    @Test
    @SuppressWarnings("unchecked")
    void reverseOrderSnapshotCanBeCreatedAndIterated() throws Exception {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.insertOrReplace(1, "one");
        map.insertOrReplace(2, "two");
        map.insertOrReplace(3, "three");

        Method reverseOrderSnapshot = AvlTraversal.TreeSnapshotable.class.getDeclaredMethod("reverseOrderSnapshot");
        reverseOrderSnapshot.setAccessible(true);
        Iterable<AvlTree.Entry<Integer, String>> snapshot =
                (Iterable<AvlTree.Entry<Integer, String>>) reverseOrderSnapshot.invoke(map);

        for (AvlTree.Entry<Integer, String> entry : snapshot) {
            assertNotNull(entry);
        }
        // expected result: reaching this point without an exception
    }

}

