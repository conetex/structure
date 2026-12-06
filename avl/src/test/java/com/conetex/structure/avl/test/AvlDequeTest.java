package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlDeque;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AvlDequeTest {

    @Test
    void supportsFifoQueueOperations() {
        AvlDeque<Integer> deque = new AvlDeque<>();
        assertTrue(deque.offer(1));
        assertTrue(deque.offer(2));
        assertTrue(deque.offer(3));

        assertEquals(1, deque.peek());
        assertEquals(1, deque.poll());
        assertEquals(2, deque.remove());
        assertEquals(3, deque.element());
        assertEquals(3, deque.remove());
        assertNull(deque.poll());
        assertThrows(NoSuchElementException.class, deque::remove);
        assertTrue(deque.isEmpty());
    }

    @Test
    void supportsLifoStackOperationsAndBothEnds() {
        AvlDeque<String> deque = new AvlDeque<>();
        deque.push("bottom");
        deque.push("middle");
        deque.push("top");

        assertEquals("top", deque.pop());
        assertEquals("middle", deque.peek());
        assertEquals("bottom", deque.removeLast());
        assertEquals("middle", deque.peek());
        assertFalse(deque.isEmpty());
        assertEquals("middle", deque.remove());
        assertTrue(deque.isEmpty());

        deque.addFirst("first");
        deque.addLast("last");
        assertEquals("first", deque.getFirst());
        assertEquals("last", deque.getLast());
        assertEquals(List.of("first", "last"), new ArrayList<>(deque));
        assertEquals(List.of("last", "first"), descending(deque));
    }

    @Test
    void handlesDuplicatesOccurrenceRemovalAndIteratorRemoval() {
        AvlDeque<String> deque = new AvlDeque<>();
        deque.addAll(List.of("a", "b", "a", "c", "a"));

        assertTrue(deque.removeFirstOccurrence("a"));
        assertTrue(deque.removeLastOccurrence("a"));
        assertEquals(List.of("b", "a", "c"), new ArrayList<>(deque));

        Iterator<String> iterator = deque.iterator();
        assertEquals("b", iterator.next());
        iterator.remove();
        assertEquals(List.of("a", "c"), new ArrayList<>(deque));
        assertFalse(deque.removeFirstOccurrence("missing"));
    }

    @Test
    void endpointRemovalSkipsSequenceGapsCreatedByOccurrenceRemoval() {
        AvlDeque<Integer> deque = new AvlDeque<>();
        deque.addAll(List.of(1, 2, 3));
        assertTrue(deque.removeFirstOccurrence(2));
        assertEquals(1, deque.pollFirst());
        assertEquals(3, deque.pollFirst());
        assertTrue(deque.isEmpty());

        deque.addAll(List.of(4, 5, 6));
        assertTrue(deque.removeLastOccurrence(5));
        assertEquals(6, deque.pollLast());
        assertEquals(4, deque.pollLast());
        assertTrue(deque.isEmpty());
    }

    @Test
    void rejectsNullAndClearResetsDeque() {
        AvlDeque<String> deque = new AvlDeque<>();
        assertThrows(NullPointerException.class, () -> deque.add(null));
        assertThrows(NullPointerException.class, () -> deque.offerFirst(null));
        deque.addAll(List.of("x", "y"));
        deque.clear();
        assertTrue(deque.isEmpty());
        assertNull(deque.peekFirst());
        deque.add("again");
        assertEquals("again", deque.removeFirst());
    }

    @Test
    void concurrentProducersAndConsumersDoNotLoseElements() throws Exception {
        AvlDeque<Integer> deque = new AvlDeque<>();
        int producers = 4;
        int perProducer = 250;
        int total = producers * perProducer;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(producers);
        AtomicInteger consumed = new AtomicInteger();

        List<Thread> threads = new ArrayList<>();
        for (int p = 0; p < producers; p++) {
            final int base = p * perProducer;
            Thread producer = new Thread(() -> {
                await(start);
                for (int i = 0; i < perProducer; i++) {
                    deque.offer(base + i);
                }
                done.countDown();
            });
            threads.add(producer);
            producer.start();
        }

        Thread consumer = new Thread(() -> {
            await(start);
            while (done.getCount() > 0 || !deque.isEmpty()) {
                if (deque.poll() != null) {
                    consumed.incrementAndGet();
                } else {
                    Thread.yield();
                }
            }
        });
        consumer.start();
        start.countDown();

        for (Thread thread : threads) {
            thread.join();
        }
        consumer.join();

        assertEquals(total, consumed.get());
        assertTrue(deque.isEmpty());
    }

    private static List<String> descending(AvlDeque<String> deque) {
        List<String> values = new ArrayList<>();
        deque.descendingIterator().forEachRemaining(values::add);
        return values;
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
