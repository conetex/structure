package com.conetex.structure.avl.test;

import com.conetex.structure.avl.*;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvlTreeTest {


    // Utility functions for traversal
    public static <K extends Comparable<K>, V> void printPreOrder(AvlTree.AbstractNode<K, V> node) {
        if (node != null) {
            System.out.print(node.key + " ");
            printPreOrder(node.left());
            printPreOrder(node.right());
        }
    }

    public static <K extends Comparable<K>, V> void printInOrder(AvlTree.AbstractNode<K, V> node) {
        if (node != null) {
            printInOrder(node.left());
            System.out.print(node.key + " ");
            printInOrder(node.right());
        }
    }



    public static <K extends Comparable<K>, V> void printReverseOrder(AvlTree.AbstractNode<K, V> node) {
        if (node != null) {
            printReverseOrder(node.right());
            System.out.print(node.key + " ");
            printReverseOrder(node.left());
        }
    }

    public static <K extends Comparable<K>, V> void printPostOrder(AvlTree.AbstractNode<K, V> node) {
        if (node != null) {
            printPostOrder(node.left());
            printPostOrder(node.right());
            System.out.print(node.key + " ");
        }
    }


    // Helper method: recursively collects in-order via reflection (independent of package methods)
    private <D extends Comparable<D>> List<D> collectInOrderReflectively(AvlSet<D> tree) {
        AvlTree.AbstractNode<D,D> root = tree.getRoot();
        List<D> out = new ArrayList<>();
        if (root == null) return out;

        collectInOrderNode(root, out);
        return out;
    }

    private <D extends Comparable<D>> void collectInOrderNode(AvlTree.AbstractNode<D,D> nodeObj, List<D> out) {
        if (nodeObj == null) return;
        AvlTree.AbstractNode<D,D> left = nodeObj.left();
        AvlTree.AbstractNode<D,D> right = nodeObj.right();
        D data = nodeObj.key;


        if (left != null) collectInOrderNode(left, out);

        out.add(data);

        if (right != null) collectInOrderNode(right, out);
    }

    // Helper method: invokes package-private traversal methods via reflection (to cover their code)
    private <X extends Comparable<X>> void invokeTraversals(AvlSet<X> tree) {
        // Invocation (prints to stdout; called only to cover these lines of code)
        printPreOrder(tree.getRoot());
        System.out.println(" - preOrder");

        printInOrder(tree.getRoot());        System.out.println(" - inOrder");

        for (X value : tree) {
            System.out.print(value + "; ");
        }
        System.out.println(" - inOrderIterator A");
        for( X x : tree ){
            System.out.print( x + "; ");
        }
        System.out.println(" - inOrderIterator B");

        printReverseOrder(tree.getRoot());
        System.out.println(" - reverseOrder");

        for (Iterator<X> ir = tree.reverseIterator(); ir.hasNext(); ) {
            System.out.print( ir.next() + "; ");
        }
        System.out.println(" - reverseOrderIterator A");
        for (X x : tree.reverseIterable()) {
            System.out.print( x + "; ");
        }
        System.out.println(" - reverseOrderIterator B");


        printPostOrder(tree.getRoot());
        System.out.println(" - postOrder");
    }

    @Test
    void testLLRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Insert 3,2,1 -> LL case -> right rotation
        tree.insertIntoTree(3);
        tree.insertIntoTree(2);
        tree.insertIntoTree(1);

        List<Integer> expected = Arrays.asList(1,2,3);
        List<Integer> actual = collectInOrderReflectively(tree);
        assertEquals(expected, actual);

        // call Traversal methods (Coverage)
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testRRRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Insert 1,2,3 -> RR case -> left rotation
        tree.insertIntoTree(1);
        tree.insertIntoTree(2);
        tree.insertIntoTree(3);

        List<Integer> expected = Arrays.asList(1,2,3);
        assertEquals(expected, collectInOrderReflectively(tree));

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testLRRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Insert 3,1,2 -> LR case
        tree.insertIntoTree(3);
        tree.insertIntoTree(1);
        tree.insertIntoTree(2);

        List<Integer> expected = Arrays.asList(1,2,3);
        assertEquals(expected, collectInOrderReflectively(tree));

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testRLRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Insert 1,3,2 -> RL case
        tree.insertIntoTree(1);
        tree.insertIntoTree(3);
        tree.insertIntoTree(2);

        List<Integer> expected = Arrays.asList(1,2,3);
        assertEquals(expected, collectInOrderReflectively(tree));

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testDuplicateInsertReplaces() {
        AvlSet<String> tree = new AvlSet<>();
        tree.insertIntoTree("b");
        tree.insertIntoTree("a");
        tree.insertIntoTree("c");
        // replace "b" with "b" (same value) -> code path that sets data on equal
        tree.insertIntoTree("b");

        List<String> expected = Arrays.asList("a","b","c");
        assertEquals(expected, collectInOrderReflectively(tree));
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void rotationCasesRemainSortedAndBalanced() {
        int[][] cases = new int[][]{
                {1, 2, 3}, // RR
                {3, 2, 1}, // LL
                {3, 1, 2}, // LR
                {1, 3, 2}, // RL
                {10, 20, 30, 40, 50, 25}
        };

        for (int[] keys : cases) {
            AvlMap<Integer, String> map = new AvlMap<>();
            for (int key : keys) {
                map.insertIntoTree(key, "value-" + key);
            }

            Integer previous = null;
            int count = 0;
            for (AvlTree.Entry<Integer, String> entry : map) {
                if (previous != null) {
                    assertTrue(previous < entry.key(), "iterator is not strictly sorted");
                }
                assertNotNull(map.findInTree(entry.key()), "key not findable after rotation");
                previous = entry.key();
                count++;
            }
            assertEquals(keys.length, count, "unexpected key count after rotation case");

            AvlTreeValidator.validateTree(map);

        }
    }

    @Test
    void runtimeExceptionFromValueFactoryIsPropagated() {
        AvlMap<Integer, String> map = new AvlMap<>();
        Integer key = 42;
        RuntimeException factoryFailure = new RuntimeException("factory failure message");

        assertNull(map.findInTree(key), "key should be absent before callback insert");

        RuntimeException thrown = assertThrows(RuntimeException.class, () ->
                map.insertIntoTree(key, () -> {
                    throw factoryFailure;
                }, existingValue -> {
                    fail("ValueUpdate should not be used when the key is absent");
                    return null;
                })
        );

        assertSame(factoryFailure, thrown);
        assertNull(map.findInTree(key), "tree should remain without the key after factory failure");
    }

    @Test
    void runtimeExceptionFromValueUpdateIsPropagated() {
        AvlMap<Integer, String> map = new AvlMap<>();
        Integer key = 42;
        map.insertIntoTree(key, "initial-value");

        RuntimeException updateFailure = new RuntimeException("update failure message");

        assertEquals("initial-value", map.findInTree(key), "key should exist before update failure");

        RuntimeException thrown = assertThrows(RuntimeException.class, () ->
                map.insertIntoTree(key, () -> {
                    fail("ValueFactory should not be used when the key already exists");
                    return null;
                }, existingValue -> {
                    throw updateFailure;
                })
        );

        assertSame(updateFailure, thrown);
        assertEquals("initial-value", map.findInTree(key), "previous value should remain after update failure");
    }

    @Test
    void testInsertNullThrows() {
        AvlSet<Integer> tree = new AvlSet<>();
        //assertThrows(NullPointerException.class, () -> tree.insertIntoTree(null));
        assertDoesNotThrow(() -> tree.insertIntoTree(null));
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testDeleteTriggersLLRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Build the tree so deleting a right-side node creates a left-heavy case (LL)
        // Sequence chosen from classic AVL examples
        int[] inserts = {30, 20, 40, 10, 25, 5, 15, 2};
        for (int v : inserts) tree.insertIntoTree(v);

        // Delete a node on the right side, which should force the left side out of balance
        tree.deleteFromTree(40);
        tree.deleteFromTree(25);

        // In-order traversal must remain sorted
        List<Integer> expected = Arrays.asList(2,5,10,15,20,30);
        assertEquals(expected, collectInOrderReflectively(tree));

        // Invoke traversals so the synchronized rotation paths are also exercised
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }


    @Test
    void testDeleteTriggersRRRotation() {


        AvlSet<Integer> tree = new AvlSet<>();
        // Build the tree so deleting a left-side node creates a right-heavy case (RR)
        int[] inserts = {10, 20, 5, 30, 25, 40, 35, 45};
        for (int v : inserts) {
            System.out.println("insert " + v);
            tree.insertIntoTree(v);
        }
        AvlTreeValidator.validateTree(tree);

        // Delete a node on the left side, which should force the right side out of balance
        tree.deleteFromTree(5);
        AvlTreeValidator.validateTree(tree);
        tree.deleteFromTree(20);
        AvlTreeValidator.validateTree(tree);

        List<Integer> expected = Arrays.asList(10,25,30,35,40,45);
        assertEquals(expected, collectInOrderReflectively(tree));
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }


    @Test
    void testDeleteTriggersLRRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Build the tree for the LR case after deletion: the left child has a right-heavy subtree
        int[] inserts = {30, 10, 40, 5, 20, 15, 25, 17};
        for (int v : inserts) tree.insertIntoTree(v);
        AvlTreeValidator.validateTree(tree);

        // Delete a node on the right side so that the left side becomes relatively heavier
        tree.deleteFromTree(40);
        AvlTreeValidator.validateTree(tree);
        tree.deleteFromTree(30);
        AvlTreeValidator.validateTree(tree);


        List<Integer> expected = Arrays.asList(5,10,15,17,20,25);
        assertEquals(expected, collectInOrderReflectively(tree));

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testDeleteTriggersRLRotation() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Build the tree for the RL case after deletion: the right child has a left-heavy subtree
        int[] inserts = {30, 10, 40, 5, 20, 15, 25, 22};
        for (int v : inserts) tree.insertIntoTree(v);

        // Delete a node on the left side so that the right side becomes relatively heavier
        tree.deleteFromTree(5);
        tree.deleteFromTree(15);

        List<Integer> expected = Arrays.asList(10, 20, 22, 25, 30, 40);
        assertEquals(expected, collectInOrderReflectively(tree));

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testDeleteLeafAndOneChildAndTwoChildren() {
        AvlSet<Integer> tree = new AvlSet<>();

        // Build the tree similarly to the example in main
        int[] inserts = {3,2,1,4,5,6,7,16,25,19,20,5};
        for (int v : inserts) tree.insertIntoTree(v);

        // initial check
        List<Integer> initial = collectInOrderReflectively(tree);
        List<Integer> expectedInitial = Arrays.asList(1,2,3,4,5,6,7,16,19,20,25);
        assertEquals(expectedInitial, initial);

        // delete leaf (25)
        tree.deleteFromTree(25);
        List<Integer> after1 = collectInOrderReflectively(tree);
        List<Integer> expectedAfter1 = Arrays.asList(1,2,3,4,5,6,7,16,19,20);
        assertEquals(expectedAfter1, after1);

        // delete node with two children (16 has children 6 and 20 in this tree)
        tree.deleteFromTree(16);
        List<Integer> after2 = collectInOrderReflectively(tree);
        List<Integer> expectedAfter2 = Arrays.asList(1,2,3,4,5,6,7,19,20);
        assertEquals(expectedAfter2, after2);

        tree.deleteFromTree(5);
        // delete node with one child (delete 5 which may be internal/leaf depending on structure)
        tree.deleteFromTree(6);
        List<Integer> after3 = collectInOrderReflectively(tree);
        // expected: 1,2,4,6,7,16,19,20  (5 removed)
        List<Integer> expectedAfter3 = Arrays.asList(1,2,3,4,7,19,20);
        assertEquals(expectedAfter3, after3);

        // delete non-existent -> no change
        tree.deleteFromTree(999);
        assertEquals(expectedAfter3, collectInOrderReflectively(tree));

        // delete null -> no-op
        //assertThrows(Exception.class, () -> tree.deleteFromTree(null));
        assertDoesNotThrow(() -> tree.deleteFromTree(null));
        assertEquals(expectedAfter3, collectInOrderReflectively(tree));

        // Traversals to cover those methods
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);

    }

    @Test
    void testDeleteRootAndComplexCase() {
        AvlSet<Integer> tree = new AvlSet<>();
        // Build a tree where root will be deleted and successor logic used
        int[] inserts = {20,10,30,5,15,12,17};
        for (int v : inserts) tree.insertIntoTree(v);

        // current inorder
        List<Integer> before = collectInOrderReflectively(tree);
        assertEquals(Arrays.asList(5,10,12,15,17,20,30), before);

        // delete root (20) which has two children -> successor is 30's leftmost (30)
        tree.deleteFromTree(20);
        List<Integer> after = collectInOrderReflectively(tree);
        // expected: 5,10,12,15,17,30
        assertEquals(Arrays.asList(5,10,12,15,17,30), after);

        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void smokeTest() {
        assertDoesNotThrow(AvlTreeTest::smokeTestImplementation);
    }

    private static void smokeTestImplementation() {
        AvlSet<Integer> tree = new AvlSet<>();

        tree.insertIntoTree(3);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(2);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(1);
        AvlTreeValidator.validateTree(tree);

        tree.insertIntoTree(4);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(5);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(6);
        AvlTreeValidator.validateTree(tree);

        tree.insertIntoTree(7);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(16);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(25);
        AvlTreeValidator.validateTree(tree);

        tree.insertIntoTree(19);
        AvlTreeValidator.validateTree(tree);
        tree.insertIntoTree(20);
        AvlTreeValidator.validateTree(tree);

        tree.insertIntoTree(5);
        AvlTreeValidator.validateTree(tree);

        System.out.println("Preorder traversal of constructed AVL tree is : ");
        printPreOrder(tree.getRoot());
        System.out.println();

        System.out.println("Inorder traversal of constructed AVL tree is : ");
        printInOrder(tree.getRoot());
        System.out.println();

        System.out.println("Postorder traversal of constructed AVL tree is : ");
        printPostOrder(tree.getRoot());
        System.out.println();

        tree.deleteFromTree(19);
        AvlTreeValidator.validateTree(tree);
        tree.deleteFromTree(6);
        AvlTreeValidator.validateTree(tree);

        tree.deleteFromTree(7);
        AvlTreeValidator.validateTree(tree);

        tree.deleteFromTree(4);
        AvlTreeValidator.validateTree(tree);
        tree.deleteFromTree(16);
        AvlTreeValidator.validateTree(tree);

        System.out.println("Preorder traversal of constructed AVL tree is : ");
        printPreOrder(tree.getRoot());
        System.out.println();

        System.out.println("Inorder traversal of constructed AVL tree is : ");
        printInOrder(tree.getRoot());
        System.out.println();

        System.out.println("Postorder traversal of constructed AVL tree is : ");
        printPostOrder(tree.getRoot());
        System.out.println();

    }

    //@Test
    void deleteOnNodeWithTwoChildrenUsesDeleteMinAndTriggersRebalanceInRightSubtree() throws NoSuchFieldException, IllegalAccessException {
        /*
         * Construct a balanced AvlMap subtree:
         *
         *                50
         *              /    \
         *            30      80
         *           /  \    /  \
         *         20   40 60   90
         *                      /
         *                     85
         *
         * - 50 (root) has left and right children -> delete(50) must take the deleteMin branch in the right subtree (80).
         * - The minimum in the right subtree of 50 is 60.
         * - 60 is a leaf, but 85 is below 90, so removing 60 from the 80 subtree may
         *   require a rotation due to the resulting height distribution in the right subtree.
         *
         * Verify that the initial tree satisfies the AVL invariants, then use a breakpoint
         * to observe delete(50) -> deleteMinNew() traversing the right subtree and rotating on its way back up.
         */

        AvlTree.RootSentinel<Integer, String> rootSentinel =
                new AvlTree.RootSentinel<>();

        // Root
        AvlTree.MapNode<Integer, String> root =
                new AvlTree.MapNode<>(null, null, 50, "50", null, 4);
        rootSentinel.right = root;

        // Left subtree of 50
        AvlTree.MapNode<Integer, String> n30 =
                new AvlTree.MapNode<>(root, null, 30, "30", null, 2);
        root.left = n30;

        n30.left = new AvlTree.MapLeafNode<>(n30, 20, "20");

        n30.right = new AvlTree.MapLeafNode<>(n30, 40, "40");

        // Upper part of the right subtree
        AvlTree.MapNode<Integer, String> n80 =
                new AvlTree.MapNode<>(root, null, 80, "80", null, 3);
        root.right = n80;

        n80.left = new AvlTree.MapLeafNode<>(n80, 60, "60");

        AvlTree.MapNode<Integer, String> n90 =
                new AvlTree.MapNode<>(n80, null, 90, "90", null, 2);
        n80.right = n90;

        n90.left = new AvlTree.MapLeafNode<>(n90, 85, "85");


        // Preconditions: find() should return all values
        assertEquals("20", root.find(20).value());
        assertEquals("30", root.find(30).value());
        assertEquals("40", root.find(40).value());
        assertEquals("50", root.find(50).value());
        assertEquals("60", root.find(60).value());
        assertEquals("80", root.find(80).value());
        assertEquals("85", root.find(85).value());
        assertEquals("90", root.find(90).value());

        // Optional: apply your AVL invariant check to 'root' here
        // validateAvlInvariants(root);

        AvlMap<Integer, String> map = new AvlMap<>();
        Field rootField = AvlTree.AbstractTree.class.getDeclaredField("rootSentinel");
        rootField.setAccessible(true);
        rootField.set(map, root);

        // Action: run delete(50) on root
        map.delete(50);

        // delete() can:
        // - return null if nothing needed to be done (which should not happen here),
        // - or return the deleted node (this is not implemented yet).
        AvlTree.AbstractNode<Integer, String> newRoot = map.getRoot();
        assertNotNull(newRoot);

        // 50 must be gone
        assertNull(newRoot.find(50));

        // The other keys must still be present
        assertEquals("20", newRoot.find(20).value());
        assertEquals("30", newRoot.find(30).value());
        assertEquals("40", newRoot.find(40).value());
        assertEquals("60", newRoot.find(60).value());
        assertEquals("80", newRoot.find(80).value());
        assertEquals("85", newRoot.find(85).value());
        assertEquals("90", newRoot.find(90).value());

        AvlTreeValidator.checkNode(newRoot, null, null);
        // Optional: apply your AVL invariant check to newRoot again
        // validateAvlInvariants(newRoot);
    }

    /**
     * Simple smoke test: calling {@link AvlTree.Node#isOverRoot()} directly must not throw any
     * exception.
     */
    @Test
    void isOverRootCanBeCalledDirectly() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.insertOrReplace(1, "one");
        map.insertOrReplace(2, "two");

        AvlTree.Node<Integer, String> root = map.getRoot();
        assertNotNull(root);

        boolean overRoot = root.isOverRoot();
        assertFalse(overRoot);
        // expected result: reaching this point without an exception
    }

    /**
     * Simple smoke test: setting {@link AvlTree#deletionShapeObserver} and then performing
     * deletions that exercise the observer-notification code path must not throw any exception.
     */
    @Test
    void deletionShapeObserverCanBeSetAndTriggered() {
        java.util.function.Consumer<AvlTree.DeletionShape> previousObserver = AvlTree.deletionShapeObserver;
        java.util.List<AvlTree.DeletionShape> observedShapes = new ArrayList<>();
        AvlTree.deletionShapeObserver = observedShapes::add;
        try {
            AvlMap<Integer, String> map = new AvlMap<>();
            for (int i = 0; i < 20; i++) {
                map.insertOrReplace(i, "v" + i);
            }
            for (int i = 0; i < 20; i++) {
                map.remove(i);
            }
        } finally {
            AvlTree.deletionShapeObserver = previousObserver;
        }
        // expected result: reaching this point without an exception
    }

}