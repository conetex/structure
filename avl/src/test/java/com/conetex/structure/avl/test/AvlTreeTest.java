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



    // Helper method: reads the private 'root' field via reflection
    private Object getRootObject(AvlSet<?> tree) throws Exception {
        Field rootField = AvlSet.class.getDeclaredField("root");
        rootField.setAccessible(true);
        return rootField.get(tree);
    }

    // Helper method: recursively collects in-order via reflection (independent of package methods)
    private <D extends Comparable<D>> List<D> collectInOrderReflectively(AvlSet<D> tree) throws Exception {
        AvlTree.AbstractNode<D,D> root = tree.getRoot();
        List<D> out = new ArrayList<>();
        if (root == null) return out;

        collectInOrderNode(root, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private <D extends Comparable<D>> void collectInOrderNode(AvlTree.AbstractNode<D,D> nodeObj, List<D> out) throws Exception {
        if (nodeObj == null) return;
        AvlTree.AbstractNode<D,D> left = nodeObj.left();
        AvlTree.AbstractNode<D,D> right = nodeObj.right();
        D data = nodeObj.key;


        if (left != null) collectInOrderNode(left, out);

        out.add(data);

        if (right != null) collectInOrderNode(right, out);
    }

    // Helper method: invokes package-private traversal methods via reflection (to cover their code)
    private <X extends Comparable<X>> void invokeTraversals(AvlSet<X> tree) throws Exception {
        // Invocation (prints to stdout; called only to cover these lines of code)
        printPreOrder(tree.getRoot());
        System.out.println(" - preOrder");

        printInOrder(tree.getRoot());        System.out.println(" - inOrder");

        Iterator<X> i = tree.iterator();
        while(i.hasNext()){
            System.out.print( i.next() + "; ");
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
    void testLLRotation() throws Exception {
        AvlSet<Integer> tree = new AvlSet<>();
        // Insert 3,2,1 -> LL case -> right rotation
        tree.insertIntoTree(3);
        tree.insertIntoTree(2);
        tree.insertIntoTree(1);

        List<Integer> expected = Arrays.asList(1,2,3);
        List<Integer> actual = collectInOrderReflectively(tree);
        assertEquals(expected, actual);

        // Traversal methods aufrufen (Coverage)
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }

    @Test
    void testRRRotation() throws Exception {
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
    void testLRRotation() throws Exception {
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
    void testRLRotation() throws Exception {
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
    void testDuplicateInsertReplaces() throws Exception {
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
        Integer key = Integer.valueOf(42);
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
        Integer key = Integer.valueOf(42);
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

    //@Test
    void testDeleteTriggersLLRotation() throws Exception {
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


    //@Test
    void testDeleteTriggersRRRotation() throws Exception {
        /*AVLTree.SetO<Integer> tree1 = new AVLTree.SetO<>();
        // Build the tree so deleting a left-side node creates a right-heavy case (RR)
        int[] inserts1 = {10, 20, 5, 30, 25, 40, 35, 45};
        for (int v : inserts1) {
            System.out.println("insert " + v);
            tree1.insertIntoTree(v);
        }*/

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


    //@Test
    void testDeleteTriggersLRRotation() throws Exception {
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

    //@Test
    void testDeleteTriggersRLRotation() throws Exception {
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

    //@Test
    void testDeleteLeafAndOneChildAndTwoChildren() throws Exception {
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

    //@Test
    void testDeleteRootAndComplexCase() throws Exception {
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
    void smokeTest() throws Exception {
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


    @SuppressWarnings("unchecked")
    private static <K extends Comparable<K>, V> void setRoot(AvlMap<K, V> map,
                                                             AvlTree.Node<K, V> root) {
        try {
            Class<?> abstractTreeClass = AvlTree.AbstractTree.class;
            Field rootField = abstractTreeClass.getDeclaredField("root");
            rootField.setAccessible(true);
            rootField.set(map, root);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Unable to set root via reflection", e);
        }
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

        // Root
        AvlTree.MapNode<Integer, String> root =
                new AvlTree.MapNode<>(null, null, 50, "50", null, 4);

        // Left subtree of 50
        AvlTree.MapNode<Integer, String> n30 =
                new AvlTree.MapNode<>(root, null, 30, "30", null, 2);
        root.left = n30;

        AvlTree.MapLeafNode<Integer, String> n20 =
                new AvlTree.MapLeafNode<>(n30, 20, "20");
        n30.left = n20;

        AvlTree.MapLeafNode<Integer, String> n40 =
                new AvlTree.MapLeafNode<>(n30, 40, "40");
        n30.right = n40;

        // Upper part of the right subtree
        AvlTree.MapNode<Integer, String> n80 =
                new AvlTree.MapNode<>(root, null, 80, "80", null, 3);
        root.right = n80;

        AvlTree.MapLeafNode<Integer, String> n60 =
                new AvlTree.MapLeafNode<>(n80, 60, "60");
        n80.left = n60;

        AvlTree.MapNode<Integer, String> n90 =
                new AvlTree.MapNode<>(n80, null, 90, "90", null, 2);
        n80.right = n90;

        AvlTree.MapLeafNode<Integer, String> n85 =
                new AvlTree.MapLeafNode<>(n90, 85, "85");
        n90.left = n85;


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
        Field rootField = AvlTree.AbstractTree.class.getDeclaredField("root");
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

    @Test
    void deleteOnNodeWithTwoChildrenTriggersRebalanceInRightSubtree_RRCaseCandidate() throws NoSuchFieldException, IllegalAccessException {
        /*
         * Tree:
         *
         *              50
         *            /    \
         *          30      80
         *         /  \    /  \
         *       20   40  70   90
         *      /        /  \    \
         *     10       60   75   100
         *                     \
         *                     77
         *
         * - 50 has two children -> delete(50) uses deleteMinNew() in the right subtree (root 80).
         * - The minimum in the right subtree of 50 is 60 (below 70).
         * - 70 has two children, 60 and 75; 80 has left=70 and right=90.
         *   Removing the minimum from the 70 subtree changes its height and may create a
         *   right-heavy case while unwinding at 80, causing AbstractNodeBuilderRightHeavy.build()
         *   to take the RR branch (rotateLeftNew(newRightA)).
         *
         * You can:
         * - check the AVL invariants before and after delete(50),
         * - set breakpoints in deleteMinNew / AbstractNodeBuilderRightHeavy.build() / rotateLeftNew(...)
         *   to observe the rotation.
         */
/*
        // Leaves in the left subtree
        AvlTree.MapLeafNode<Integer, String> n10 =
                new AvlTree.MapLeafNode<>(10, "10");

        AvlTree.MapNode<Integer, String> n20 =
                new AvlTree.MapNode<>(n10,20, "20", null, 2);

        AvlTree.MapLeafNode<Integer, String> n40 =
                new AvlTree.MapLeafNode<>(40, "40");

        AvlTree.MapNode<Integer, String> n30 =
                new AvlTree.MapNode<>(n20, 30, "30", n40, 3);

        // Right subtree:
        // 70 with children 60 and 75
        AvlTree.MapLeafNode<Integer, String> n60 =
                new AvlTree.MapLeafNode<>(60, "60");

        AvlTree.MapLeafNode<Integer, String> n77 =
                new AvlTree.MapLeafNode<>(77, "77");

        AvlTree.MapNode<Integer, String> n75 =
                new AvlTree.MapNode<>(null,75, "75", n77, 2);

        AvlTree.MapNode<Integer, String> n70 =
                new AvlTree.MapNode<>(n60, 70, "70", n75, 3);

        AvlTree.MapLeafNode<Integer, String> n100 =
                new AvlTree.MapLeafNode<>(100, "100");

        AvlTree.MapNode<Integer, String> n90 =
                new AvlTree.MapNode<>(null, 90, "90", n100, 2);

        AvlTree.MapNode<Integer, String> n80 =
                new AvlTree.MapNode<>(n70, 80, "80", n90, 4);

        // Root 50
        AvlTree.MapNode<Integer, String> root =
                new AvlTree.MapNode<>(n30, 50, "50", n80, 5);

        // Preconditions: binary search tree property and reachability
        AvlTreeValidator.checkNode(root, null, null);

        // Optional: apply your AVL invariant check to root here
        // validateAvlInvariants(root);

        AvlTree.AvlMap<Integer, String> map = new AvlTree.AvlMap<>();
        Field rootField = AvlTree.AbstractTree.class.getDeclaredField("root");
        rootField.setAccessible(true);
        rootField.set(map, root);

        // Action: delete(50)
        map.deleteRecursiveNEW(50);

        AvlTree.AbstractNode<Integer, String> newRoot = map.getRoot();
        assertNotNull(newRoot);

        // 50 must be gone
        assertNull(newRoot.find(50));

        // The other keys must still be present
        AvlTreeValidator.checkNode(newRoot, null, null);

        // Optional: check the AVL invariants afterward
        // validateAvlInvariants(newRoot);
        */
    }


}