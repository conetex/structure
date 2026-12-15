package com.conetex.structure.avl;

import java.math.BigInteger;
import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Thread-safe double-ended queue backed by the project's concurrent AVL map.
 *
 * <p>Elements are assigned unique, monotonically ordered sequence keys. The first and last
 * sequence keys represent the two deque ends. {@link #offer(Object)}, {@link #poll()} and
 * {@link #peek()} provide FIFO queue behavior; {@link #push(Object)}, {@link #pop()} and
 * {@link #peek()} provide LIFO stack behavior.</p>
 *
 * <p>All public operations that inspect or modify the deque are synchronized on this instance.
 * In particular, reading an end element and deleting its AVL entry are one atomic operation
 * relative to other operations on this deque. Iterators traverse a snapshot; their
 * {@link Iterator#remove()} removes the corresponding entry if it is still present.</p>
 *
 * <p>{@code null} elements are not supported, as required by the {@link Deque} contract.</p>
 *
 * @param <E> element type
 */
public final class AvlDeque<E> extends AbstractCollection<E> implements Deque<E> {

    private final AvlMap<BigInteger, E> entries = new AvlMap<>();
    private BigInteger firstSequence = BigInteger.ZERO;
    private BigInteger lastSequence = BigInteger.ZERO;
    private boolean empty = true;

    private static <E> E requireElement(E element) {
        return Objects.requireNonNull(element, "null elements are not supported");
    }

    private synchronized void insertAtFirst(E element) {
        requireElement(element);
        BigInteger sequence = this.empty ? BigInteger.ZERO : this.firstSequence.subtract(BigInteger.ONE);
        this.entries.put(sequence, element);
        this.firstSequence = sequence;
        if (this.empty) {
            this.lastSequence = sequence;
            this.empty = false;
        }
    }

    private synchronized void insertAtLast(E element) {
        requireElement(element);
        BigInteger sequence = this.empty ? BigInteger.ZERO : this.lastSequence.add(BigInteger.ONE);
        this.entries.put(sequence, element);
        this.lastSequence = sequence;
        if (this.empty) {
            this.firstSequence = sequence;
            this.empty = false;
        }
    }

    private synchronized E removeAtFirst() {
        if (this.empty) {
            return null;
        }
        E value = this.entries.remove(this.firstSequence);
        this.refreshBounds();
        return value;
    }

    private synchronized E removeAtLast() {
        if (this.empty) {
            return null;
        }
        E value = this.entries.remove(this.lastSequence);
        this.refreshBounds();
        return value;
    }

    private synchronized E peekAtFirst() {
        return this.empty ? null : this.entries.get(this.firstSequence);
    }

    private synchronized E peekAtLast() {
        return this.empty ? null : this.entries.get(this.lastSequence);
    }

    @Override
    public synchronized void addFirst(E element) {
        this.insertAtFirst(element);
    }

    @Override
    public synchronized void addLast(E element) {
        this.insertAtLast(element);
    }

    @Override
    public synchronized boolean offerFirst(E element) {
        this.insertAtFirst(element);
        return true;
    }

    @Override
    public synchronized boolean offerLast(E element) {
        this.insertAtLast(element);
        return true;
    }

    @Override
    public synchronized E removeFirst() {
        E value = this.removeAtFirst();
        if (value == null) {
            throw new NoSuchElementException();
        }
        return value;
    }

    @Override
    public synchronized E removeLast() {
        E value = this.removeAtLast();
        if (value == null) {
            throw new NoSuchElementException();
        }
        return value;
    }

    @Override
    public synchronized E pollFirst() {
        return this.removeAtFirst();
    }

    @Override
    public synchronized E pollLast() {
        return this.removeAtLast();
    }

    @Override
    public synchronized E getFirst() {
        E value = this.peekAtFirst();
        if (value == null) {
            throw new NoSuchElementException();
        }
        return value;
    }

    @Override
    public synchronized E getLast() {
        E value = this.peekAtLast();
        if (value == null) {
            throw new NoSuchElementException();
        }
        return value;
    }

    @Override
    public synchronized E peekFirst() {
        return this.peekAtFirst();
    }

    @Override
    public synchronized E peekLast() {
        return this.peekAtLast();
    }

    @Override
    public synchronized boolean removeFirstOccurrence(Object value) {
        for (Map.Entry<BigInteger, E> entry : this.snapshotEntries(false)) {
            if (Objects.equals(value, entry.getValue())) {
                this.entries.remove(entry.getKey());
                this.refreshBounds();
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized boolean removeLastOccurrence(Object value) {
        for (Map.Entry<BigInteger, E> entry : this.snapshotEntries(true)) {
            if (Objects.equals(value, entry.getValue())) {
                this.entries.remove(entry.getKey());
                this.refreshBounds();
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized boolean add(E element) {
        this.insertAtLast(element);
        return true;
    }

    @Override
    public synchronized boolean offer(E element) {
        this.insertAtLast(element);
        return true;
    }

    @Override
    public synchronized E remove() {
        return this.removeFirst();
    }

    @Override
    public synchronized E poll() {
        return this.removeAtFirst();
    }

    @Override
    public synchronized E element() {
        return this.getFirst();
    }

    @Override
    public synchronized E peek() {
        return this.peekAtFirst();
    }

    @Override
    public synchronized void push(E element) {
        this.insertAtFirst(element);
    }

    @Override
    public synchronized E pop() {
        return this.removeFirst();
    }

    @Override
    public synchronized boolean remove(Object value) {
        return this.removeFirstOccurrence(value);
    }

    @Override
    public synchronized boolean contains(Object value) {
        for (Map.Entry<BigInteger, E> entry : this.snapshotEntries(false)) {
            if (Objects.equals(value, entry.getValue())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized int size() {
        return this.entries.size();
    }

    @Override
    public synchronized boolean isEmpty() {
        return this.empty;
    }

    @Override
    public synchronized void clear() {
        for (Map.Entry<BigInteger, E> entry : this.snapshotEntries(false)) {
            this.entries.remove(entry.getKey());
        }
        this.empty = true;
        this.firstSequence = BigInteger.ZERO;
        this.lastSequence = BigInteger.ZERO;
    }

    @Override
    public synchronized Iterator<E> iterator() {
        return new SnapshotIterator(this.snapshotEntries(false));
    }

    @Override
    public synchronized Iterator<E> descendingIterator() {
        return new SnapshotIterator(this.snapshotEntries(true));
    }

    private List<Map.Entry<BigInteger, E>> snapshotEntries(boolean descending) {
        List<Map.Entry<BigInteger, E>> snapshot = new ArrayList<>();
        Iterator<AvlTree.Entry<BigInteger, E>> iterator = descending
                ? this.entries.reverseIterator() : this.entries.iterator();
        while (iterator.hasNext()) {
            AvlTree.Entry<BigInteger, E> entry = iterator.next();
            snapshot.add(Map.entry(entry.key(), entry.value()));
        }
        return snapshot;
    }

    private void refreshBounds() {
        Iterator<AvlTree.Entry<BigInteger, E>> first = this.entries.iterator();
        if (!first.hasNext()) {
            this.empty = true;
            this.firstSequence = BigInteger.ZERO;
            this.lastSequence = BigInteger.ZERO;
            return;
        }
        this.firstSequence = first.next().key();
        Iterator<AvlTree.Entry<BigInteger, E>> last = this.entries.reverseIterator();
        this.lastSequence = last.next().key();
        this.empty = false;
    }

    private final class SnapshotIterator implements Iterator<E> {
        private final List<Map.Entry<BigInteger, E>> snapshot;
        private int index;
        private Map.Entry<BigInteger, E> lastReturned;
        private boolean canRemove;

        private SnapshotIterator(List<Map.Entry<BigInteger, E>> snapshot) {
            this.snapshot = snapshot;
        }

        @Override
        public boolean hasNext() {
            return this.index < this.snapshot.size();
        }

        @Override
        public E next() {
            if (!this.hasNext()) {
                throw new NoSuchElementException();
            }
            this.lastReturned = this.snapshot.get(this.index++);
            this.canRemove = true;
            return this.lastReturned.getValue();
        }

        @Override
        public void remove() {
            if (!this.canRemove) {
                throw new IllegalStateException();
            }
            synchronized (AvlDeque.this) {
                AvlDeque.this.entries.remove(this.lastReturned.getKey());
                AvlDeque.this.refreshBounds();
            }
            this.canRemove = false;
        }
    }
}
