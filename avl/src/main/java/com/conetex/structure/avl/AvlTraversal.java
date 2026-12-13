package com.conetex.structure.avl;

import java.util.*;
import java.util.function.Consumer;

public class AvlTraversal {

    private static final class EntryChainItem<K extends Comparable<K>, V> {

        private final AvlTree.AbstractNode<K, V> entry;
        private EntryChainItem<K, V> next;

        private EntryChainItem(AvlTree.AbstractNode<K, V> entry) {
            this.entry = entry;
        }

        private EntryChainItem(AvlTree.AbstractNode<K, V> entry, EntryChainItem<K, V> next) {
            this.entry = entry;
            this.next = next;
        }

    }

    static abstract class AbstractNodeIterator<K extends Comparable<K>, V> {

        EntryChainItem<K, V> stack;

        AbstractNodeIterator() {
        }

        /**
         * Returns {@code true} if the reverse-order iterator has more elements to yield.
         *
         * <p>This method inspects the iterator's internal stack to determine whether
         * there are remaining nodes to traverse in reverse in-order sequence.
         *
         * <p>Note: the result reflects the iterator's current state and may change if
         * the underlying tree is modified concurrently. The iterator's methods are not
         * safe for concurrent modification without external synchronization.
         *
         * @return {@code true} if there is at least one more element available, {@code false} otherwise
         */
        public final boolean hasNext() {
            return this.stack != null;
        }

    }


    // InOrder Node iterator (yields AbstractNode<K,V>) — no imports, full qualified types
    private static class InOrderNodeIterator<K extends Comparable<K>, V> extends AbstractNodeIterator<K,V> {

        InOrderNodeIterator(AvlTree.AbstractNode<K,V> root) {
            pushLeft(root);
        }

        private void pushLeft(AvlTree.AbstractNode<K,V> node) {
            while (node != null) {
                super.stack = new EntryChainItem<>(node, super.stack);
                node = node.left();
            }
        }

        /**
         * Returns the next node in in-order traversal and advances the iterator.
         *
         * <p>If the iterator has no more elements this method returns {@code null}
         * (the implementation does not throw {@code NoSuchElementException}).
         *
         * <p>The returned object implements {@link AvlTree.Entry} and provides access
         * to the node's key and entry. The iterator's internal stack is advanced so
         * subsequent calls continue the traversal.
         *
         * <p>Note: the result reflects the iterator's state at the time of the call
         * and may become invalid if the underlying tree is modified concurrently.
         *
         * @return the next {@code Entry<K,V>} in ascending (in-order) order, or {@code null} if none
         */
        public AvlTree.Entry<K,V> nextNode() {
            if (hasNext()) {
                AvlTree.AbstractNode<K,V> node = super.stack.entry;
                super.stack = super.stack.next;
                pushLeft(node.right());
                return node;
            }
            //throw new NoSuchElementException();
            return null;
        }

    }

    /**
     * Iterator over set elements in ascending order.
     *
     * @param <K> element type
     */
    public static class InOrderSetIterator<K extends Comparable<K>> extends InOrderNodeIterator<K, K> implements Iterator<K> {

        public InOrderSetIterator(AvlTree.AbstractNode<K, K> root) {
            super(root);
        }

        /**
         * Returns the next key in ascending order.
         *
         * @return the next key
         */
        @Override
        public K next() {
            AvlTree.Entry<K,K> node = super.nextNode();
            return node.key();
        }
    }

    /**
     * Iterator over map entries in ascending key order.
     *
     * @param <K> key type
     * @param <V> entry type
     */
    static class InOrderMapIterator<K extends Comparable<K>, V> extends InOrderNodeIterator<K, V> implements Iterator<AvlTree.Entry<K,V>> {

        InOrderMapIterator(AvlTree.Node<K, V> root) {
            super(root);
        }

        /**
         * Returns the next map entry (key/entry pair) in ascending key order.
         *
         * @return the next entry
         */
        @Override
        public AvlTree.Entry<K, V> next() {
            return super.nextNode();
        }
    }

    static class ReverseNodeIterator<K extends Comparable<K>, V> extends AbstractNodeIterator<K, V> {

        ReverseNodeIterator(AvlTree.AbstractNode<K, V> root) {
            pushRight(root);
        }

        private void pushRight(AvlTree.AbstractNode<K, V> node) {
            while (node != null) {
                super.stack = new EntryChainItem<>(node, super.stack);
                node = node.right();
            }
        }

        /**
         * Returns the next node in reverse in-order traversal and advances the iterator.
         *
         * <p>If the iterator has no more elements this method returns {@code null}
         * (the implementation does not throw {@code NoSuchElementException}).
         *
         * <p>The returned entry is the internal {@code AbstractNode<K,V>} representing
         * the next element; callers can use {@code key()} and {@code entry()} on the
         * returned node. The iterator's internal stack is advanced so subsequent calls
         * continue the reverse traversal.
         *
         * <p>Note: the result reflects the iterator's state at the time of the call
         * and may become invalid if the underlying tree is modified concurrently.
         *
         * @return the next {@code AbstractNode<K,V>} in descending (reverse in-order) order, or {@code null} if none
         */
        public AvlTree.AbstractNode<K, V> nextNode() {
            if (!hasNext()) {
                //throw new NoSuchElementException();
                return null;
            }
            AvlTree.AbstractNode<K, V> node = super.stack.entry;
            super.stack = super.stack.next;
            pushRight(node.left());
            return node;
        }

    }

    /**
     * Iterator over set elements in descending order.
     *
     * @param <K> element type
     */
    static class ReverseSetIterator<K extends Comparable<K>> extends ReverseNodeIterator<K, K> implements Iterator<K> {

        ReverseSetIterator(AvlTree.AbstractNode<K, K> root) {
            super(root);
        }

        /**
         * Returns the next key in descending order.
         *
         * @return the next key
         */
        @Override
        public K next() {
            AvlTree.AbstractNode<K, K> node = super.nextNode();
            return node.key;
        }
    }



    /**
     * Iterator over map entries in descending key order.
     *
     * @param <K> key type
     * @param <V> entry type
     */
    static class ReverseMapIterator<K extends Comparable<K>, V> extends ReverseNodeIterator<K, V> implements Iterator<AvlTree.Entry<K,V>> {

        ReverseMapIterator(AvlTree.AbstractNode<K, V> root) {
            super(root);
        }

        /**
         * Returns the next map entry (key/entry pair) in descending key order.
         *
         * @return the next entry
         */
        @Override
        public AvlTree.Entry<K, V> next() {
            return super.nextNode();
        }
    }

    static final class Snapshot<K extends Comparable<K>, V> implements Iterable<AvlTree.Entry<K, V>> {

        private EntryChainItem<K, V> first;
        private EntryChainItem<K, V> last;
        private int size;

        void add(AvlTree.AbstractNode<K, V> entry) {
            EntryChainItem<K, V> newEntry = new EntryChainItem<>(entry);
            if (this.first == null) {
                this.first = newEntry;
            } else {
                this.last.next = newEntry;
            }
            this.last = newEntry;
            this.size++;
        }

        private int size() {
            return this.size;
        }

        @Override
        public Iterator<AvlTree.Entry<K, V>> iterator() {
            return new Iterator<>() {

                private EntryChainItem<K, V> next = Snapshot.this.first;

                @Override
                public boolean hasNext() {
                    return this.next != null;
                }

                @Override
                public AvlTree.Entry<K, V> next() {
                    if (this.next == null) {
                        return null;
                    }
                    AvlTree.Entry<K, V> result = this.next.entry;
                    this.next = this.next.next;
                    return result;
                }

            };
        }

    }

    public static class TreeSnapshotable<K extends Comparable<K>, V> extends AvlTree.AbstractTree<K, V> {

        public TreeSnapshotable() {
        }

        protected TreeSnapshotable(AvlTree.RootSentinel<K, V> rootSentinel) {
            super(rootSentinel);
        }

        public int size() {
            return this.inOrderSnapshot().size();
        }

        Snapshot<K, V> reverseOrderSnapshot() {
            Snapshot<K, V> entries = new Snapshot<>();
            reverseOrder(super.rootSentinel.right, entries);
            return entries;
        }

        void reverseOrder(AvlTree.AbstractNode<K,V> node, Snapshot<K, V> entries) {
            if (node == null) {
                return;
            }
            reverseOrder(node.right(), entries);
            entries.add(node);
            reverseOrder(node.left(), entries);
        }

        Snapshot<K, V> inOrderSnapshot() {
            Snapshot<K, V> entries = new Snapshot<>();
            inOrder(super.rootSentinel.right, entries);
            return entries;
        }

        private void inOrder(AvlTree.AbstractNode<K, V> node, Snapshot<K, V> entries) {
            if (node == null) {
                return;
            }
            inOrder(node.left(), entries);
            entries.add(node);
            inOrder(node.right(), entries);
        }

        public static <K extends Comparable<K>, V> AvlTree.AbstractNode<K, V> inOrder(AvlTree.AbstractNode<K, V> node, K stopAtKey, Consumer<AvlTree.AbstractNode<K, V>> consumer) {
            if (node == null) {
                return null;
            }
            if (node.key.equals(stopAtKey)) {
                consumer.accept(node);
                return node;
            }
            AvlTree.AbstractNode<K, V> re = inOrder(node.left(), stopAtKey, consumer);
            if (re != null) {
                return re;
            }
            return inOrder(node.right(), stopAtKey, consumer);
        }

    }

}
