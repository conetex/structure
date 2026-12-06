package com.conetex.structure.avl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Concurrent AVL-backed set. Single-element removal is supported; bulk deletion remains unsupported.
 *
 * <p>Iteration, {@code size()} and {@code toArray} operate on a non-atomic traversal and
 * reflect the tree at the time of traversal.</p>
 */
public class AvlSet<K extends Comparable<K>> extends AvlTraversal.TreeSnapshotable<K, K>
        implements Iterable<K>,
        Set<K> {

    public AvlSet() {
    }

    protected AvlSet(AvlTree.RootSentinel<K, K> rootSentinel) {
        super(rootSentinel);
    }

    public void insertIntoTree(K keyToInsert) {
        if (keyToInsert == null) {
            return;
        }
        //super.insertNEW(keyToInsert, (lr) -> keyToInsert, existing -> existing);
        super.insertOrReplace(keyToInsert, () -> keyToInsert);
    }

    /**
     * Returns an iterator that iterates over the elements in descending (reverse in-order) order.
     *
     * @return an iterator for reverse-order traversal of keys
     */
    public Iterator<K> reverseIterator() {
        return new AvlTraversal.ReverseSetIterator<>(this.getRoot());
    }

    public Iterable<K> reverseIterable() {
        return () -> new AvlTraversal.ReverseSetIterator<>(this.getRoot());
    }

    @Override
    public boolean isEmpty() {
        return this.getRoot() == null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean contains(Object o) {
        if (o == null) {
            return false;
        }
        try {
            return this.findNodeInTree((K) o) != null;
        } catch (ClassCastException e) {
            return false;
        }
    }

    @Override
    public Iterator<K> iterator() {
        Iterator<AvlTree.Entry<K, K>> entries = super.inOrderSnapshot().iterator();
        return new Iterator<>() {

            @Override
            public boolean hasNext() {
                return entries.hasNext();
            }

            @Override
            public K next() {
                AvlTree.Entry<K, K> entry = entries.next();
                if (entry == null) {
                    return null;
                }
                return entry.key();
            }

        };
    }

    private List<K> toList() {
        List<K> keys = new ArrayList<>();
        for (K key : this) {
            keys.add(key);
        }
        return keys;
    }

    @Override
    public Object[] toArray() {
        return this.toList().toArray();
    }

    @Override
    public <T> T[] toArray(T[] ts) {
        return this.toList().toArray(ts);
    }

    /**
     * Adds the key if absent. The presence check and the insertion are not one atomic step;
     * under concurrent adds of the same key more than one caller may observe {@code true}.
     *
     * @throws NullPointerException if {@code k} is null
     */
    @Override
    public boolean add(K k) {
        if (k == null) {
            throw new NullPointerException();
        }
        if (this.findNodeInTree(k) != null) {
            return false;
        }
        super.insertOrReplace(k, () -> k);
        return true;
    }

    @Override
    public boolean remove(Object o) {
        if (o == null) {
            return false;
        }
        try {
            @SuppressWarnings("unchecked")
            K key = (K) o;
            return super.delete(key) != null;
        } catch (ClassCastException e) {
            return false;
        }
    }

    @Override
    public boolean containsAll(Collection<?> collection) {
        for (Object o : collection) {
            if (!this.contains(o)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean addAll(Collection<? extends K> collection) {
        boolean changed = false;
        for (K k : collection) {
            changed |= this.add(k);
        }
        return changed;
    }

    @Override
    public boolean retainAll(Collection<?> collection) {
        throw new UnsupportedOperationException("delete is not implemented yet");
    }

    @Override
    public boolean removeAll(Collection<?> collection) {
        throw new UnsupportedOperationException("delete is not implemented yet");
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException("delete is not implemented yet");
    }

    public void deleteFromTree(K keyToDelete) {
        if (keyToDelete == null) {
            return;
        }
        super.delete(keyToDelete);
    }


}

