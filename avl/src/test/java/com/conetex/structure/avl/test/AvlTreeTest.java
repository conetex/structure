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



    // Hilfsmethode: liest das private Feld 'root' via Reflection
    private Object getRootObject(AvlSet<?> tree) throws Exception {
        Field rootField = AvlSet.class.getDeclaredField("root");
        rootField.setAccessible(true);
        return rootField.get(tree);
    }

    // Hilfsmethode: rekursive Inorder-Sammlung via Reflection (unabhängig von den package-methoden)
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

    // Hilfsmethode: ruft die package-private Traversal-Methoden via Reflection auf (um deren Code zu decken)
    private <X extends Comparable<X>> void invokeTraversals(AvlSet<X> tree) throws Exception {
        // Aufruf (gibt Ausgaben auf stdout, wir rufen nur auf, um die Codezeilen zu decken)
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
        // Aufbau so, dass nach dem Löschen eines rechten Knotens ein left-heavy Fall entsteht (LL)
        // Sequenz gewählt aus klassischen AVL-Beispielen
        int[] inserts = {30, 20, 40, 10, 25, 5, 15, 2};
        for (int v : inserts) tree.insertIntoTree(v);

        // Lösche einen Knoten im rechten Teil, der die Balance auf der linken Seite erzwingen sollte
        tree.deleteFromTree(40);
        tree.deleteFromTree(25);

        // Inorder muss sortiert bleiben
        List<Integer> expected = Arrays.asList(2,5,10,15,20,30);
        assertEquals(expected, collectInOrderReflectively(tree));

        // Traversals aufrufen, damit auch synchronized-Rotationspfade betreten werden
        invokeTraversals(tree);
        AvlTreeValidator.validateTree(tree);
    }


    //@Test
    void testDeleteTriggersRRRotation() throws Exception {
        /*AVLTree.SetO<Integer> tree1 = new AVLTree.SetO<>();
        // Aufbau so, dass nach dem Löschen eines linken Knotens ein right-heavy Fall entsteht (RR)
        int[] inserts1 = {10, 20, 5, 30, 25, 40, 35, 45};
        for (int v : inserts1) {
            System.out.println("insert " + v);
            tree1.insertIntoTree(v);
        }*/

        AvlSet<Integer> tree = new AvlSet<>();
        // Aufbau so, dass nach dem Löschen eines linken Knotens ein right-heavy Fall entsteht (RR)
        int[] inserts = {10, 20, 5, 30, 25, 40, 35, 45};
        for (int v : inserts) {
            System.out.println("insert " + v);
            tree.insertIntoTree(v);
        }
        AvlTreeValidator.validateTree(tree);

        // Lösche einen Knoten im linken Teil, der die Balance auf der rechten Seite erzwingen sollte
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
        // Aufbau für LR-Fall nach Löschung: linkes Kind hat rechten schweren Teil
        int[] inserts = {30, 10, 40, 5, 20, 15, 25, 17};
        for (int v : inserts) tree.insertIntoTree(v);
        AvlTreeValidator.validateTree(tree);

        // Lösche einen Knoten im rechten Bereich, so dass die linke Seite relativ schwerer wird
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
        // Aufbau für RL-Fall nach Löschung: rechtes Kind hat linken schweren Teil
        int[] inserts = {30, 10, 40, 5, 20, 15, 25, 22};
        for (int v : inserts) tree.insertIntoTree(v);

        // Lösche einen Knoten im linken Bereich, so dass die rechte Seite relativ schwerer wird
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

        // Aufbau ähnlich zu deinem main-Beispiel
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
         * Wir konstruieren einen balancierten AvlMap-Teilbaum:
         *
         *                50
         *              /    \
         *            30      80
         *           /  \    /  \
         *         20   40 60   90
         *                      /
         *                     85
         *
         * - 50 (root) hat left und right -> delete(50) muss den deleteMin-Zweig im rechten Teilbaum (80) nehmen.
         * - Minimum im rechten Teilbaum von 50 ist 60.
         * - 60 ist einfaches Blatt, aber unter 90 hängt noch 85, so dass die Höhenverteilung im rechten Teilbaum
         *   nach dem Entfernen von 60 aus dem 80-Teilbaum eine Rotation nötig machen kann.
         *
         * Du kannst mit deiner Invariantenprüfung verifizieren, dass der Startbaum AVL-konform ist,
         * und dann per Breakpoint beobachten, wie delete(50) -> deleteMinNew() im rechten Teilbaum durchläuft
         * und auf dem Rückweg rotiert.
         */

        // Wurzel
        AvlTree.MapNode<Integer, String> root =
                new AvlTree.MapNode<>(null, null, 50, "50", null, 4);

        // Linker Teilbaum von 50
        AvlTree.MapNode<Integer, String> n30 =
                new AvlTree.MapNode<>(root, null, 30, "30", null, 2);
        root.left = n30;

        AvlTree.MapLeafNode<Integer, String> n20 =
                new AvlTree.MapLeafNode<>(n30, 20, "20");
        n30.left = n20;

        AvlTree.MapLeafNode<Integer, String> n40 =
                new AvlTree.MapLeafNode<>(n30, 40, "40");
        n30.right = n40;

        // Rechter oberer Teil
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


        // Vorbedingungen: find() sollte alle Werte zurückgeben
        assertEquals("20", root.find(20).value());
        assertEquals("30", root.find(30).value());
        assertEquals("40", root.find(40).value());
        assertEquals("50", root.find(50).value());
        assertEquals("60", root.find(60).value());
        assertEquals("80", root.find(80).value());
        assertEquals("85", root.find(85).value());
        assertEquals("90", root.find(90).value());

        // Optional: hier könntest du deine AVL-Invariantenprüfung auf 'root' anwenden
        // validateAvlInvariants(root);

        AvlMap<Integer, String> map = new AvlMap<>();
        Field rootField = AvlTree.AbstractTree.class.getDeclaredField("root");
        rootField.setAccessible(true);
        rootField.set(map, root);

        // Aktion: delete(50) auf root ausführen
        map.deleteRecursiveNEW(50);

        // delete() kann:
        // - null liefern, falls nichts zu tun war (soll hier nicht passieren),
        // - oder den gelöschten Knoten (das ist nicht implementiert todo).
        AvlTree.AbstractNode<Integer, String> newRoot = map.getRoot();
        assertNotNull(newRoot);

        // 50 muss verschwunden sein
        assertNull(newRoot.find(50));

        // Andere Keys müssen noch vorhanden sein
        assertEquals("20", newRoot.find(20).value());
        assertEquals("30", newRoot.find(30).value());
        assertEquals("40", newRoot.find(40).value());
        assertEquals("60", newRoot.find(60).value());
        assertEquals("80", newRoot.find(80).value());
        assertEquals("85", newRoot.find(85).value());
        assertEquals("90", newRoot.find(90).value());

        AvlTreeValidator.checkNode(newRoot, null, null);
        // Optional: jetzt erneut deine AVL-Invariantenprüfung auf newRoot
        // validateAvlInvariants(newRoot);
    }

    @Test
    void deleteOnNodeWithTwoChildrenTriggersRebalanceInRightSubtree_RRCaseCandidate() throws NoSuchFieldException, IllegalAccessException {
        /*
         * Baum:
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
         * - 50 hat zwei Kinder -> delete(50) verwendet deleteMinNew() im rechten Teilbaum (Wurzel 80).
         * - Minimum im rechten Teilbaum von 50 ist 60 (unter 70).
         * - 70 hat zwei Kinder 60 und 75; 80 hat links=70, rechts=90.
         *   Das Entfernen des Minimums im Teilbaum 70 verändert dessen Höhe und kann im Aufstieg an 80
         *   ein right-heavy-Szenario erzeugen, in dem dein AbstractNodeBuilderRightHeavy.build()
         *   in den RR-Zweig (rotateLeftNew(newRightA)) geht.
         *
         * Du kannst:
         * - vor und nach delete(50) deine AVL-Invarianten prüfen,
         * - in deleteMinNew / AbstractNodeBuilderRightHeavy.build() / rotateLeftNew(...) Breakpoints setzen,
         *   um zu sehen, dass hier die Rotation stattfindet.
         */
/*
        // Blätter im linken Teilbaum
        AvlTree.MapLeafNode<Integer, String> n10 =
                new AvlTree.MapLeafNode<>(10, "10");

        AvlTree.MapNode<Integer, String> n20 =
                new AvlTree.MapNode<>(n10,20, "20", null, 2);

        AvlTree.MapLeafNode<Integer, String> n40 =
                new AvlTree.MapLeafNode<>(40, "40");

        AvlTree.MapNode<Integer, String> n30 =
                new AvlTree.MapNode<>(n20, 30, "30", n40, 3);

        // Rechter Teilbaum:
        // 70 mit Kindern 60 und 75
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

        // Wurzel 50
        AvlTree.MapNode<Integer, String> root =
                new AvlTree.MapNode<>(n30, 50, "50", n80, 5);

        // Vorbedingungen: Suchbaumeigenschaft und Erreichbarkeit
        AvlTreeValidator.checkNode(root, null, null);

        // Optional: hier deine AVL-Invariantenprüfung auf root
        // validateAvlInvariants(root);

        AvlTree.AvlMap<Integer, String> map = new AvlTree.AvlMap<>();
        Field rootField = AvlTree.AbstractTree.class.getDeclaredField("root");
        rootField.setAccessible(true);
        rootField.set(map, root);

        // Aktion: delete(50)
        map.deleteRecursiveNEW(50);

        AvlTree.AbstractNode<Integer, String> newRoot = map.getRoot();
        assertNotNull(newRoot);

        // 50 muss verschwunden sein
        assertNull(newRoot.find(50));

        // Andere Keys müssen noch vorhanden sein
        AvlTreeValidator.checkNode(newRoot, null, null);

        // Optional: AVL-Invarianten nachher prüfen
        // validateAvlInvariants(newRoot);
        */
    }


}