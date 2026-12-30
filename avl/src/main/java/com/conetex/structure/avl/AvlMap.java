package com.conetex.structure.avl;

import java.util.*;

/**
 * Concurrent AVL-backed map. Single-key removal is supported; bulk clearing remains unsupported.
 *
 * <p>{@code keySet()} is a live view; {@code values()} and {@code entrySet()} are unmodifiable
 * snapshots. The tree must not be structurally modified during iteration, {@code size()}, or
 * snapshot creation; callers must provide external synchronization.</p>
 */
public class AvlMap<K extends Comparable<K>, V> extends AvlTree.AbstractTree<K, V>
        implements Iterable<AvlTree.Entry<K, V>>
        , Map<K, V> {

    private final Set<K> keySetView = new KeySetView();

    public AvlMap() {
    }

    protected AvlMap(AvlTree.RootSentinel<K, V> rootSentinel) {
        super(rootSentinel);
    }

    public void insertOrReplace(K keyToInsert, V valueToInsert) {
        this.insertOrReplace(keyToInsert, () -> valueToInsert);
    }

    @Override
    public void insertOrReplace(K keyToInsert, AvlTree.ValueFactory<V> valueFactory) {
        if (keyToInsert == null) {
            return;
        }
        super.insertOrReplace(keyToInsert, valueFactory);
    }

    @Override
    public void insertOrUpdate(K keyToInsert, AvlTree.ValueFactory<V> valueFactory,
                               AvlTree.ValueUpdate<V> valueUpdate) {
        if (keyToInsert == null) {
            return;
        }
        super.insertOrUpdate(keyToInsert, valueFactory, valueUpdate);
    }

    public void insertIntoTree(K keyToInsert, V valueToInsert) {
        this.insertOrReplace(keyToInsert, valueToInsert);
    }

    public void insertIntoTree(K keyToInsert, AvlTree.ValueFactory<V> valueFactory,
                               AvlTree.ValueUpdate<V> valueUpdate) {
        this.insertOrUpdate(keyToInsert, valueFactory, valueUpdate);
    }

    /**
     * Returns a live in-order iterator over the current root.
     *
     * <p>The iterator does not pin nodes or validate concurrent structural changes. External
     * synchronization is required when iterating while the tree is structurally modified.</p>
     */
    @Override
    public Iterator<AvlTree.Entry<K, V>> iterator() {
        return new AvlTraversal.InOrderMapIterator<>(this.getRoot());
    }

    /**
     * Returns an iterable that creates live reverse in-order iterators over the current root.
     * The iterators do not validate concurrent structural changes; external synchronization is
     * required while the tree is structurally modified.
     *
     * @return an iterable for reverse-order traversal of entries
     */
    public Iterable<AvlTree.Entry<K, V>> reverseIterable() {
        return this::reverseIterator;
    }

    /**
     * Returns a live reverse in-order iterator over the current root.
     *
     * <p>The iterator does not pin nodes or validate concurrent structural changes. External
     * synchronization is required when iterating while the tree is structurally modified.</p>
     */
    public Iterator<AvlTree.Entry<K, V>> reverseIterator() {
        return new AvlTraversal.ReverseMapIterator<>(this.getRoot());
    }

    public void deleteFromTree(K keyToDelete) {
        if (keyToDelete == null) {
            return;
        }
        super.delete(keyToDelete);
    }

    @Override
    public boolean isEmpty() {
        return this.getRoot() == null;
    }

    @Override
    public int size() {
        int count = 0;
        Iterator<AvlTree.Entry<K, V>> iterator = this.iterator();
        while (count < Integer.MAX_VALUE && iterator.hasNext()) {
            iterator.next();
            count++;
        }
        return count;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean containsKey(Object o) {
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
    public boolean containsValue(Object o) {
        for (AvlTree.Entry<K, V> entry : this) {
            if (Objects.equals(o, entry.value())) {
                return true;
            }
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public V get(Object o) {
        if (o == null) {
            return null;
        }
        try {
            return this.findInTree((K) o);
        } catch (ClassCastException e) {
            return null;
        }
    }

    /**
     * Associates the value with the key and returns the previous value, or {@code null}.
     *
     * @throws NullPointerException if {@code k} is null
     */
    @Override
    public V put(K k, V v) {
        Objects.requireNonNull(k, "key must not be null");
        Object[] previous = new Object[1];
        super.insertOrUpdate(k, () -> v, existing -> {
            previous[0] = existing;
            return v;
        });
        @SuppressWarnings("unchecked")
        V result = (V) previous[0];
        return result;
    }

    @Override
    public V remove(Object o) {
        AvlTree.Node<K, V> removed = this.removeNode(o);
        return removed == null ? null : removed.value;
    }

    private AvlTree.Node<K, V> removeNode(Object o) {
        if (o == null) {
            return null;
        }
        try {
            @SuppressWarnings("unchecked")
            K key = (K) o;
            return super.delete(key);
        } catch (ClassCastException e) {
            return null;
        }
    }

    @Override
    public void putAll(Map<? extends K, ? extends V> map) {
        for (Entry<? extends K, ? extends V> e : map.entrySet()) {
            this.put(e.getKey(), e.getValue());
        }
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException("delete is not implemented yet");
    }

    /**
     * Returns a cached live view of the keys in ascending order. Direct removal updates this map;
     * adding, iterator removal and bulk removal are unsupported. Iteration requires a tree that
     * is not being structurally modified.
     */
    @Override
    public Set<K> keySet() {
        return this.keySetView;
    }

    private final class KeySetView extends AbstractSet<K> {

        @Override
        public int size() {
            return AvlMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AvlMap.this.isEmpty();
        }

        @Override
        public boolean contains(Object key) {
            return AvlMap.this.containsKey(key);
        }

        @Override
        public boolean remove(Object key) {
            return AvlMap.this.removeNode(key) != null;
        }

        @Override
        public void clear() {
            AvlMap.this.clear();
        }

        @Override
        public boolean removeAll(Collection<?> collection) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean retainAll(Collection<?> collection) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean removeIf(java.util.function.Predicate<? super K> filter) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Iterator<K> iterator() {
            Iterator<AvlTree.Entry<K, V>> entries = AvlMap.this.iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return entries.hasNext();
                }

                @Override
                public K next() {
                    return entries.next().key();
                }
            };
        }
    }

    /**
     * Unmodifiable snapshot of the values in ascending key order.
     */
    @Override
    public Collection<V> values() {
        List<V> values = new ArrayList<>();
        for (AvlTree.Entry<K, V> entry : this) {
            values.add(entry.value());
        }
        return Collections.unmodifiableList(values);
    }

    /**
     * Immutable map entry that is ordered by its key, so entries can be stored in an {@link AvlSet}.
     * Equality follows the {@link Entry} contract (key and value), ordering uses the key only.
     */
    private record ComparableEntry<K extends Comparable<K>, V>(K key, V value)
            implements Entry<K, V>, Comparable<ComparableEntry<K, V>> {

        @Override
        public K getKey() {
            return this.key;
        }

        @Override
        public V getValue() {
            return this.value;
        }

        @Override
        public V setValue(V value) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int compareTo(ComparableEntry<K, V> other) {
            return this.key.compareTo(other.key);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Map.Entry<?, ?> e
                    && Objects.equals(this.key, e.getKey())
                    && Objects.equals(this.value, e.getValue());
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(this.key) ^ Objects.hashCode(this.value);
        }

        @Override
        public String toString() {
            return this.key + "=" + this.value;
        }
    }

    /**
     * Unmodifiable snapshot of the entries in ascending key order. {@code contains(Object)} on the
     * result only recognizes entries of this snapshot type; foreign {@link Entry} instances yield false.
     */
    @Override
    public Set<Entry<K, V>> entrySet() {
        AvlSet<ComparableEntry<K, V>> entries = new AvlSet<>();
        for (AvlTree.Entry<K, V> entry : this) {
            entries.add(new ComparableEntry<>(entry.key(), entry.value()));
        }
        return Collections.unmodifiableSet(entries);
    }

}

