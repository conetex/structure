package com.conetex.structure.avl.benchmark;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import com.conetex.structure.avl.AvlTree;

import java.util.IdentityHashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;

public class AvlTreeValidator {



    /**
     * Validates an AvlTree tree for key ordering,
     * stored heights, and AVL balance.
     */
    public static <K extends Comparable<K>, V> int validateTree(AvlTree.AbstractTree<K, V> abstractTree) {
        return validateNode(abstractTree.getRoot(), null, null);
    }

    /**
     * Strict quiescent validation used by structural deletion tests.
     * This validator throws on the first useful diagnostic; it never reports errors and succeeds.
     */
    public static <K extends Comparable<K>, V> int validateStrict(
            AvlTree.AbstractTree<K, V> tree) {
        return validateStrict(tree, null);
    }

    public static <K extends Comparable<K>, V> int validateStrict(
            AvlTree.AbstractTree<K, V> tree, Set<K> expectedKeys) {
        IdentityHashMap<AvlTree.Node<K, V>, Boolean> identities = new IdentityHashMap<>();
        HashSet<K> reachableKeys = new HashSet<>();

        AvlTree.RootSentinel<K, V> sentinel = tree.rootSentinel;
        if (sentinel.parent != sentinel) {
            throw new AssertionError("root sentinel parent is not the sentinel itself");
        }
        if (sentinel.left != null) {
            throw new AssertionError("root sentinel.left must remain null");
        }

        AvlTree.Node<K, V> root = sentinel.right;
        if (root == null) {
            if (!identities.isEmpty()) {
                throw new AssertionError("reachable identities exist in an empty tree");
            }
            if (expectedKeys != null && !expectedKeys.isEmpty()) {
                throw new AssertionError("empty tree does not contain expected keys: " + expectedKeys);
            }
            return 0;
        }

        if (root.parent != sentinel) {
            throw new AssertionError("root key " + root.key
                    + " is not linked reciprocally to the root sentinel");
        }

        StrictValidationResult result = validateStrictNode(root, sentinel, null, null,
                identities, reachableKeys);

        if (expectedKeys != null && !reachableKeys.equals(expectedKeys)) {
            throw new AssertionError("reachable key set mismatch: expected=" + expectedKeys
                    + ", actual=" + reachableKeys);
        }
        return result.count;
    }

    private record StrictValidationResult(int height, int count) { }

    private static <K extends Comparable<K>, V> StrictValidationResult validateStrictNode(
            AvlTree.Node<K, V> node,
            AvlTree.AbstractNode<K, V> expectedParent,
            K lowerExclusive,
            K upperExclusive,
            IdentityHashMap<AvlTree.Node<K, V>, Boolean> identities,
            HashSet<K> reachableKeys) {
        if (node == null) {
            return new StrictValidationResult(0, 0);
        }
        if (identities.put(node, Boolean.TRUE) != null) {
            throw new AssertionError("cycle or repeated node identity at key " + node.key);
        }
        if (node.parent != expectedParent) {
            throw new AssertionError("node key " + node.key
                    + " has parent " + node.parent + " instead of expected " + expectedParent);
        }

        K key = node.key;
        if (lowerExclusive != null && key.compareTo(lowerExclusive) <= 0) {
            throw new AssertionError("BST violation: key " + key
                    + " is not greater than lower bound " + lowerExclusive);
        }
        if (upperExclusive != null && key.compareTo(upperExclusive) >= 0) {
            throw new AssertionError("BST violation: key " + key
                    + " is not lower than upper bound " + upperExclusive);
        }
        if (!reachableKeys.add(key)) {
            throw new AssertionError("duplicate key " + key);
        }

        if (node.left != null && node.left.parent != node) {
            throw new AssertionError("left edge is not reciprocal at key " + key);
        }
        if (node.right != null && node.right.parent != node) {
            throw new AssertionError("right edge is not reciprocal at key " + key);
        }

        StrictValidationResult left = validateStrictNode(node.left, node, lowerExclusive, key,
                identities, reachableKeys);
        StrictValidationResult right = validateStrictNode(node.right, node, key, upperExclusive,
                identities, reachableKeys);

        int balance = left.height - right.height;
        if (balance < -1 || balance > 1) {
            throw new AssertionError("AVL balance violation at key " + key
                    + ": leftHeight=" + left.height + ", rightHeight=" + right.height);
        }
        int recomputedHeight = Math.max(left.height, right.height) + 1;
        if (node.height != recomputedHeight) {
            throw new AssertionError("stored-height mismatch at key " + key
                    + ": stored=" + node.height + ", recomputed=" + recomputedHeight);
        }
        return new StrictValidationResult(recomputedHeight, left.count + right.count + 1);
    }




    public static <K extends Comparable<K>> int size(AvlSet<K> tree) {
        return tree.size();
    }

    public static <K extends Comparable<K>> int size(AvlMap<K, ?> tree) {
        return tree.size();
    }

    /**
     * Rekursive Hilfsmethode, die streng über den generischen Typ K typisiert ist.
     */
    public static <K extends Comparable<K>, V> int checkNode(AvlTree.AbstractNode<K, V> node, K min, K max) {
        if (node == null) {
            return 0;
        }

        K key = node.key();

        // 1. Sortierung prüfen (Knoten müssen strikt zwischen min und max liegen)
        if (min != null && key.compareTo(min) <= 0) {
            throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht größer als das erlaubte Minimum " + min);
        }
        if (max != null && key.compareTo(max) >= 0) {
            throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht kleiner als das erlaubte Maximum " + max);
        }

        // 2. Rekursion für linken und rechten Teilbaum
        int leftHeight = checkNode(node.left(), min, key);
        int rightHeight = checkNode(node.right(), key, max);

        // 3. AVL-Balance-Invariante prüfen (|h_left - h_right| <= 1)
        int diff = Math.abs(leftHeight - rightHeight);
        if (diff > 1) {
            throw new RuntimeException("AVL-Balance-Fehler bei Knoten " + key + ": Linke Höhe = " + leftHeight + ", Rechte Höhe = " + rightHeight);
        }

        // 4. Sanity Check für die im Knoten gespeicherte Höhe (optional, aber extrem hilfreich)
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        if (calculatedHeight != node.height()) {
            throw new RuntimeException("Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + node.height());
        }

        return calculatedHeight;
    }

    static <K extends Comparable<K>, V> int checkNodeNoExec(AvlTree.Node<K, V> node, K min, K max) {
        if (node == null) {
            return 0;
        }

        K key = node.key();

        // 1. Sortierung prüfen (Knoten müssen strikt zwischen min und max liegen)
        if (min != null && key.compareTo(min) <= 0) {
            System.err.println("Sortierfehler: Key " + key + " ist nicht größer als das erlaubte Minimum " + min);
        }
        if (max != null && key.compareTo(max) >= 0) {
            System.err.println("Sortierfehler: Key " + key + " ist nicht kleiner als das erlaubte Maximum " + max);
        }

        AvlTree.Node<K, V> nodeL = node.left() instanceof AvlTree.Node<K, V> ? (AvlTree.Node<K, V>)node.left() : null;
        AvlTree.Node<K, V> nodeR = node.right() instanceof AvlTree.Node<K, V> ? (AvlTree.Node<K, V>)node.right() : null;

        // 2. Rekursion für linken und rechten Teilbaum
        int leftHeight = checkNodeNoExec(nodeL, min, key);
        int rightHeight = checkNodeNoExec(nodeR, key, max);

        if(leftHeight == 0 || rightHeight == 0){
            return 0;
        }

        // 3. AVL-Balance-Invariante prüfen (|h_left - h_right| <= 1)
        int diff = Math.abs(leftHeight - rightHeight);
        if (diff > 1) {
            System.err.println("AVL-Balance-Fehler bei Knoten " + key + ": Linke Höhe = " + leftHeight + ", Rechte Höhe = " + rightHeight);
        }

        // 4. Sanity Check für die im Knoten gespeicherte Höhe (optional, aber extrem hilfreich)
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        if (calculatedHeight != node.height()) {
            System.err.println("Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + node.height());
        }

        return calculatedHeight;
    }

    public static <K extends Comparable<K>, V> int validateNode(AvlTree.AbstractNode<K, V> node, K min, K max, boolean skipBalance) {
        try {

            if (node == null) {
                return 0;
            }

            AvlTree.AbstractNode<K, V> left;
            AvlTree.AbstractNode<K, V> right;
            K key;
            int storedHeight;
            left = node.left();
            right = node.right();
            key = node.key;
            storedHeight = node.height();

            boolean skipBalanceChilds = false;

            // todo this does not work for old Node implementations
            /*
            if (node instanceof AvlTree.Node<K, V> thiz) {
                if (thiz.blockedByBalance.get() > 0) {
                    System.err.println("found blocker: Key " + key + " thiz.blockedByBalance.get() " + thiz.blockedByBalance.get());
                }
                if (thiz.blockedByInsert.get() > 0) {
                    System.err.println("found blocker: Key " + key + " thiz.blockedByInsert.get() " + thiz.blockedByInsert.get());
                }
            }
            */

            if (left != null && key != null &&  left.compareThisKeyTo(key) <= 0) {
                System.err.println("Sortierfehler: Key " + key + " ist nicht größer als left.key " + left.key);
            }
            if (right != null && key != null &&  right.compareThisKeyTo(key) >= 0) {
                System.err.println("Sortierfehler: Key " + key + " ist nicht kleiner als right.key " + right.key);
            }

            if (min != null && key.compareTo(min) <= 0) {
                System.err.println("Sortierfehler: Key " + key + " ist nicht größer als das erlaubte Minimum " + min);
            }
            if (max != null && key.compareTo(max) >= 0) {
                System.err.println("Sortierfehler: Key " + key + " ist nicht kleiner als das erlaubte Maximum " + max);
            }

            int leftHeightN = left != null ? left.height() : 0;
            int rightHeightN = right != null ? right.height() : 0;

            int leftHeight = left != null ? validateNode(left, min, key, false) : 0;
            int rightHeight = right != null ? validateNode(right, key, max, false) : 0;
            int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
            int diff = Math.abs(leftHeight - rightHeight);

            if (!skipBalanceChilds && diff > 1) {
                System.err.println("AVL-Balance-Fehler bei Knoten " + key + ": Linke Höhe = " + leftHeight + ", Rechte Höhe = " + rightHeight);
            }
            if (!skipBalanceChilds && calculatedHeight != storedHeight) {
                //System.err.println("Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + storedHeight);
                System.err.println("Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + storedHeight + " (stored) -> Linke Höhe = " + leftHeight + " (" + leftHeightN + " stored), Rechte Höhe = " + rightHeight + " (" + rightHeightN + " stored)");
            }

            int leftHeightS = left != null ? left.height() : 0;
            int rightHeightS = right != null ? right.height() : 0;
            int calculatedHeightS = Math.max(leftHeightS, rightHeightS) + 1;
            int diffS = Math.abs(leftHeightS - rightHeightS);
            if (!skipBalance && diffS > 1) {
                System.err.println("2 AVL-Balance-Fehler bei Knoten " + key + ": Linke Höhe = " + leftHeight + ", Rechte Höhe = " + rightHeight);
            }
            if (!skipBalance && calculatedHeightS != storedHeight) {
                //System.err.println("2 Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + storedHeight);
                System.err.println("2 Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + storedHeight + " (stored) -> Linke Höhe = " + leftHeight + " (" + leftHeightS + " stored), Rechte Höhe = " + rightHeight + " (" + rightHeightS + " stored)");
            }

            return skipBalanceChilds ? storedHeight : calculatedHeight;
        } catch (Exception e) {
            System.err.println("schau an " + e.getMessage());
            throw e;
        }
    }

    // TODO: merge this "into" validateNode(AvlTree.AbstractNode<K, V> node, K min, K max, boolean skipBalance)
    // by just saying: return validateNode(node, min, max, false)
    // for different System.err vrs throw behaviour we might add a additional field to it (like boolean throw) ?
    public static <K extends Comparable<K>, V> int validateNode(AvlTree.AbstractNode<K, V> node, K min, K max) {
        try {
            if (node == null) {
                return 0;
            }

            AvlTree.AbstractNode<K, V> left;
            AvlTree.AbstractNode<K, V> right;
            K key;
            int storedHeight;
            left = node.left();
            right = node.right();
            key = node.key;
            storedHeight = node.height();


            if (left != null && left.key != null && key.compareTo(left.key) <= 0) {
                throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht größer als left.key " + left.key);
            }
            if (right != null && right.key != null && key.compareTo(right.key) >= 0) {
                throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht kleiner als right.key " + right.key);
            }

            if (min != null && key.compareTo(min) <= 0) {
                throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht größer als das erlaubte Minimum " + min);
            }
            if (max != null && key.compareTo(max) >= 0) {
                throw new RuntimeException("Sortierfehler: Key " + key + " ist nicht kleiner als das erlaubte Maximum " + max);
            }
            int leftHeightN = left != null ? left.height() : 0;
            int rightHeightN =  right != null ? right.height() : 0;

            int leftHeight = validateNode(left, min, key);
            int rightHeight = validateNode(right, key, max);
            int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
            int diff = Math.abs(leftHeight - rightHeight);

            if (calculatedHeight != storedHeight) {
                throw new RuntimeException("Knoten-Metrik 'height' ist inkonsistent bei Key " + key + ": " + calculatedHeight + "!=" + storedHeight + " (stored) -> Linke Höhe = " + leftHeight + " (" + leftHeightN + " stored), Rechte Höhe = " + rightHeight + " (" + rightHeightN + " stored)");
            }
            if (diff > 1) {
                throw new RuntimeException("AVL-Balance-Fehler bei Knoten " + key + "(" + node.height() + ") : Linke Höhe = " + leftHeight + " (" + leftHeightN + " stored), Rechte Höhe = " + rightHeight + " (" + rightHeightN + " stored)");
            }

            return calculatedHeight;
        } catch (Exception e) {
            throw e;
        }
    }

    /**
     * Validates tree structure and counts balance errors (instead of printing them).
     * Used for test verification after repair operations.
     *
     * @param min minimum allowed key (or null)
     * @param max maximum allowed key (or null)
     * @param skipBalance if true, skip balance validation
     * @param errorCounter AtomicInteger to increment on each error found
     * @return calculated height of this subtree
     */
    public static <K extends Comparable<K>, V> int validateNodeCountingErrors(AvlTree.AbstractNode<K,V> thiz, K min, K max, boolean skipBalance, AtomicInteger errorCounter, boolean printErrors) {
        AvlTree.AbstractNode<K, V> left = thiz.left();
        AvlTree.AbstractNode<K, V> right = thiz.right();
        K key = thiz.key;
        int storedHeight = thiz.height();

        if (left != null && key != null && left.compareThisKeyTo(key) <= 0) {
            errorCounter.incrementAndGet();
        }
        if (right != null && key != null && right.compareThisKeyTo(key) >= 0) {
            errorCounter.incrementAndGet();
        }
        if (min != null && key.compareTo(min) <= 0) {
            errorCounter.incrementAndGet();
        }
        if (max != null && key.compareTo(max) >= 0) {
            errorCounter.incrementAndGet();
        }

        int leftHeight = left != null ? validateNodeCountingErrors(left, min, key, false, errorCounter, printErrors) : 0;
        int rightHeight = right != null ? validateNodeCountingErrors(right, key, max, false, errorCounter, printErrors) : 0;
        int calculatedHeight = Math.max(leftHeight, rightHeight) + 1;
        int diff = Math.abs(leftHeight - rightHeight);

        if (!skipBalance && diff > 1) {

            if(printErrors) System.out.println((leftHeight == 0 || rightHeight == 0 ? "leaf " : "") + "balance at k " + key + ", min " + min + ", max " + max + ", h " + thiz.height() + ", lh " + leftHeight + ", rh " + rightHeight);
            errorCounter.incrementAndGet();
        }
        if (!skipBalance && calculatedHeight != storedHeight) {
            errorCounter.incrementAndGet();
        }

        return calculatedHeight;
    }
}
