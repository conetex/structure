package com.conetex.structure.avl;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Stackless tree traversal: a Morris-free parent-pointer iterator.
 *
 * <p>No chain, stack or other auxiliary data structure is used. The iterator only knows
 * <ol>
 *   <li>the {@link Order} of the traversal,</li>
 *   <li>the node it currently visits and</li>
 *   <li>the node it visited before (i.e. the direction it arrived from).</li>
 * </ol>
 * Together with {@code left}, {@code right} and {@link AvlTree.Node#getParent()} this is enough to
 * decide which node is the next one. The tree is not modified during traversal (unlike Morris
 * traversal, which temporarily rewires child pointers).
 *
 * <p>Assumptions: the tree is quiescent while iterating, the iterator is started at the root of
 * the tree ({@code getParent()} of the root is {@code null}, which ends the traversal) and the
 * parent pointers are consistent.
 */
public final class AvlTraversal {

    private AvlTraversal() {
    }

    /**
     * Kind of traversal.
     */
    public enum Order {
        /** left, node, right (ascending keys). */
        IN_ORDER,
        /** right, node, left (descending keys). */
        REVERSE_ORDER,
        /** node, left, right. */
        PRE_ORDER,
        /** left, right, node. */
        POST_ORDER
    }

    /**
     * Core iterator. State: order, current node ({@code node}) and the node visited before it
     * ({@code previous}). {@code next} is the already computed node to be returned by the next call.
     */
    static class NodeIterator<K extends Comparable<K>, V> {

        private final Order order;
        private AvlTree.Node<K, V> node;
        private AvlTree.Node<K, V> previous;
        private AvlTree.Node<K, V> next;

        NodeIterator(Order order, AvlTree.Node<K, V> root) {
            this.order = java.util.Objects.requireNonNull(order, "order");
            this.node = root;
            this.previous = null; // arrive at the root "from above"
            this.next = this.advance();
        }

        public final boolean hasNext() {
            return this.next != null;
        }

        /**
         * Returns the next node and advances the iterator, or {@code null} if there is none.
         */
        final AvlTree.Node<K, V> nextNode() {
            AvlTree.Node<K, V> result = this.next;
            if (result != null) {
                this.next = this.advance();
            }
            return result;
        }

        final AvlTree.Node<K, V> nextNodeOrThrow() {
            AvlTree.Node<K, V> result = this.nextNode();
            if (result == null) {
                throw new NoSuchElementException();
            }
            return result;
        }

        /**
         * Moves until a node is to be emitted and returns it; returns {@code null} at the end.
         * After each move {@code previous} is the node just left and {@code node} the target.
         */
        private AvlTree.Node<K, V> advance() {
            boolean reverse = this.order == Order.REVERSE_ORDER;
            boolean pre = this.order == Order.PRE_ORDER;
            boolean post = this.order == Order.POST_ORDER;
            while (this.node != null) {
                AvlTree.Node<K, V> current = this.node;
                AvlTree.Node<K, V> parent = current.getParent();
                AvlTree.Node<K, V> first = reverse ? current.right : current.left;
                AvlTree.Node<K, V> second = reverse ? current.left : current.right;
                AvlTree.Node<K, V> afterFirst = second != null ? second : parent;
                boolean emit;
                AvlTree.Node<K, V> target;
                if (this.previous == parent) {
                    // arrived from above
                    if (pre) {
                        emit = true;
                        target = first != null ? first : afterFirst;
                    } else if (post) {
                        emit = first == null && second == null;
                        target = first != null ? first : afterFirst;
                    } else if (first != null) {
                        emit = false;
                        target = first;
                    } else {
                        emit = true;
                        target = afterFirst;
                    }
                } else if (this.previous == first) {
                    // arrived from the first child
                    emit = post ? second == null : !pre;
                    target = afterFirst;
                } else {
                    // arrived from the second child
                    emit = post;
                    target = parent;
                }
                this.previous = current;
                this.node = target;
                if (emit) {
                    return current;
                }
            }
            return null;
        }
    }

    /**
     * Iterator over set elements (keys).
     */
    public static class SetIterator<K extends Comparable<K>> extends NodeIterator<K, K> implements Iterator<K> {

        protected SetIterator(Order order, AvlTree.Node<K, K> root) {
            super(order, root);
        }

        @Override
        public K next() {
            return super.nextNodeOrThrow().key;
        }
    }

    /**
     * Iterator over map entries.
     */
    public static class MapIterator<K extends Comparable<K>, V> extends NodeIterator<K, V>
            implements Iterator<AvlTree.Entry<K, V>> {

        protected MapIterator(Order order, AvlTree.Node<K, V> root) {
            super(order, root);
        }

        @Override
        public AvlTree.Entry<K, V> next() {
            return super.nextNodeOrThrow();
        }
    }

    /** Keys in ascending order. */
    public static class InOrderSetIterator<K extends Comparable<K>> extends SetIterator<K> {
        public InOrderSetIterator(AvlTree.Node<K, K> root) {
            super(Order.IN_ORDER, root);
        }
    }

    /** Keys in descending order. */
    public static class ReverseSetIterator<K extends Comparable<K>> extends SetIterator<K> {
        public ReverseSetIterator(AvlTree.Node<K, K> root) {
            super(Order.REVERSE_ORDER, root);
        }
    }

    /** Keys in pre-order. */
    public static class PreOrderSetIterator<K extends Comparable<K>> extends SetIterator<K> {
        public PreOrderSetIterator(AvlTree.Node<K, K> root) {
            super(Order.PRE_ORDER, root);
        }
    }

    /** Keys in post-order. */
    public static class PostOrderSetIterator<K extends Comparable<K>> extends SetIterator<K> {
        public PostOrderSetIterator(AvlTree.Node<K, K> root) {
            super(Order.POST_ORDER, root);
        }
    }

    /** Entries in ascending key order. */
    public static class InOrderMapIterator<K extends Comparable<K>, V> extends MapIterator<K, V> {
        public InOrderMapIterator(AvlTree.Node<K, V> root) {
            super(Order.IN_ORDER, root);
        }
    }

    /** Entries in descending key order. */
    public static class ReverseMapIterator<K extends Comparable<K>, V> extends MapIterator<K, V> {
        public ReverseMapIterator(AvlTree.Node<K, V> root) {
            super(Order.REVERSE_ORDER, root);
        }
    }

    /** Entries in pre-order. */
    public static class PreOrderMapIterator<K extends Comparable<K>, V> extends MapIterator<K, V> {
        public PreOrderMapIterator(AvlTree.Node<K, V> root) {
            super(Order.PRE_ORDER, root);
        }
    }

    /** Entries in post-order. */
    public static class PostOrderMapIterator<K extends Comparable<K>, V> extends MapIterator<K, V> {
        public PostOrderMapIterator(AvlTree.Node<K, V> root) {
            super(Order.POST_ORDER, root);
        }
    }

}

