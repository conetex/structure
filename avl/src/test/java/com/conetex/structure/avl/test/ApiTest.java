package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlDeque;
import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Executable examples for the collection API. Each example starts with its own collection. */
class ApiTest {
    @Test
    void mapPutGetAndRemove() {
        Map<Integer, String> names = new AvlMap<>();
        assertTrue(names.isEmpty());
        assertNull(names.put(7, "Ada"));
        assertEquals("Ada", names.get(7));
        assertEquals("Ada", names.put(7, "Grace"));
        assertTrue(names.containsKey(7));
        assertTrue(names.containsValue("Grace"));
        assertEquals(1, names.size());
        assertEquals("Grace", names.remove(7));
        assertNull(names.get(7));
        assertThrows(NullPointerException.class, () -> names.put(null, "Ada"));
    }

    @Test
    void setAddContainsAndRemove() {
        Set<Integer> ids = new AvlSet<>();
        assertTrue(ids.isEmpty());
        assertTrue(ids.add(7));
        assertFalse(ids.add(7));
        assertTrue(ids.contains(7));
        assertEquals(1, ids.size());
        assertTrue(ids.remove(7));
        assertFalse(ids.remove(7));
        assertThrows(NullPointerException.class, () -> ids.add(null));
    }

    @Test
    void dequeAsQueueAndStack() {
        Deque<String> tasks = new AvlDeque<>();
        assertTrue(tasks.offer("first"));
        assertTrue(tasks.add("second"));
        assertEquals("first", tasks.peek());
        assertEquals("first", tasks.element());
        assertEquals("first", tasks.poll());
        assertEquals("second", tasks.remove());
        assertNull(tasks.poll());
        assertNull(tasks.peek());
        assertThrows(NoSuchElementException.class, tasks::element);
        assertThrows(NoSuchElementException.class, tasks::remove);

        tasks.push("older");
        tasks.push("newer");
        assertEquals("newer", tasks.pop());
        assertEquals("older", tasks.pop());
        assertThrows(NoSuchElementException.class, tasks::pop);
        assertThrows(NullPointerException.class, () -> tasks.offer(null));
    }

    @Test
    void dequeAtBothEnds() {
        Deque<String> tasks = new AvlDeque<>();
        tasks.addFirst("urgent");
        tasks.addLast("routine");
        assertTrue(tasks.offerFirst("now"));
        assertTrue(tasks.offerLast("later"));
        assertEquals("now", tasks.getFirst());
        assertEquals("later", tasks.getLast());
        assertEquals("now", tasks.peekFirst());
        assertEquals("later", tasks.peekLast());
        assertEquals("now", tasks.removeFirst());
        assertEquals("later", tasks.removeLast());
        assertEquals("urgent", tasks.pollFirst());
        assertEquals("routine", tasks.pollLast());
        assertNull(tasks.pollFirst());
        assertNull(tasks.pollLast());
        assertNull(tasks.peekFirst());
        assertNull(tasks.peekLast());
        assertThrows(NoSuchElementException.class, tasks::getFirst);
        assertThrows(NoSuchElementException.class, tasks::getLast);
        assertThrows(NoSuchElementException.class, tasks::removeFirst);
        assertThrows(NoSuchElementException.class, tasks::removeLast);
    }

    @Test
    void mapBulkCopyAndReadOnlySnapshots() {
        Map<Integer, String> names = new AvlMap<>();
        names.putAll(Map.of(2, "Grace", 1, "Ada"));
        var keys = names.keySet();
        var values = names.values();
        var entries = names.entrySet();
        assertIterableEquals(List.of(1, 2), keys);
        assertIterableEquals(List.of("Ada", "Grace"), values);
        assertIterableEquals(List.of(Map.entry(1, "Ada"), Map.entry(2, "Grace")), entries);
        names.put(3, "Linus");
        assertEquals(2, keys.size());
        assertEquals(2, values.size());
        assertEquals(2, entries.size());
        assertFalse(entries.contains(Map.entry(1, "Ada")));
        assertThrows(UnsupportedOperationException.class, () -> keys.remove(1));
        assertThrows(UnsupportedOperationException.class, () -> values.remove("Ada"));
        assertThrows(UnsupportedOperationException.class, () -> entries.iterator().next().setValue("new"));
        assertThrows(UnsupportedOperationException.class, names::clear);
        assertThrows(UnsupportedOperationException.class, () -> names.replaceAll((key, value) -> "new"));
    }

    @Test
    void mapDefaultMethodsInSingleThreadedCode() {
        Map<String, String> names = new AvlMap<>();
        assertEquals("unknown", names.getOrDefault("a", "unknown"));
        assertNull(names.putIfAbsent("a", "Ada"));
        assertEquals("Ada", names.putIfAbsent("a", "ignored"));
        assertEquals("Grace", names.computeIfAbsent("g", key -> "Grace"));
        assertEquals("Ada!", names.computeIfPresent("a", (key, value) -> value + "!"));
        assertEquals("Ada!?", names.compute("a", (key, value) -> value + "?"));
        assertEquals("Ada!?+", names.merge("a", "+", String::concat));
        assertTrue(names.replace("a", "Ada!?+", "Ada"));
        assertEquals("Grace", names.replace("g", "Grace Hopper"));
        var labels = new ArrayList<String>();
        names.forEach((key, value) -> labels.add(key + "=" + value));
        assertEquals(List.of("a=Ada", "g=Grace Hopper"), labels);
        assertTrue(names.remove("g", "Grace Hopper"));
    }

    @Test
    void setBulkQueriesAndTraversal() {
        AvlSet<Integer> ids = new AvlSet<>();
        assertTrue(ids.addAll(List.of(3, 1, 2, 2)));
        assertTrue(ids.containsAll(List.of(1, 3)));
        Iterable<Integer> forward = ids::iterator;
        assertIterableEquals(List.of(1, 2, 3), forward);
        Iterable<Integer> reverse = ids::reverseIterator;
        assertIterableEquals(List.of(3, 2, 1), reverse);
        assertIterableEquals(List.of(3, 2, 1), ids.reverseIterable());
        var visited = new ArrayList<Integer>();
        ids.forEach(visited::add);// TODO after changing to addAll stackOverflow
        assertEquals(List.of(1, 2, 3), visited);
        assertEquals(3L, ids.stream().count());// TODO after changing to size stackOverflow
        assertEquals(3L, ids.parallelStream().count());
        assertTrue(ids.spliterator().tryAdvance(key -> assertTrue(ids.contains(key))));
        assertThrows(UnsupportedOperationException.class, () -> ids.removeAll(List.of(1)));
        assertThrows(UnsupportedOperationException.class, () -> ids.retainAll(List.of(1)));
        assertThrows(UnsupportedOperationException.class, () -> ids.removeIf(key -> key == 1));
        assertThrows(UnsupportedOperationException.class, ids::clear);
    }

    @Test
    @Disabled("AvlSet.toArray recurses via new ArrayList<>(this); enable after fixing toList")
    void setArrayConversions() {
        Set<Integer> ids = new AvlSet<>();
        ids.addAll(List.of(3, 1, 2));
        assertArrayEquals(new Object[]{1, 2, 3}, ids.toArray());
        assertArrayEquals(new Integer[]{1, 2, 3}, ids.toArray(new Integer[0]));
        assertArrayEquals(new Integer[]{1, 2, 3}, ids.toArray(Integer[]::new));
    }

    @Test
    void dequeIterationAndOccurrenceRemoval() {
        Deque<String> tasks = new AvlDeque<>();
        assertTrue(tasks.addAll(List.of("repeat", "middle", "repeat", "last")));
        assertEquals(4, tasks.size());
        assertTrue(tasks.contains("middle"));
        assertTrue(tasks.containsAll(List.of("middle", "last")));
        assertTrue(tasks.removeFirstOccurrence("repeat"));
        assertEquals("middle", tasks.getFirst());
        tasks.addFirst("repeat");
        assertTrue(tasks.removeLastOccurrence("repeat"));
        assertIterableEquals(List.of("repeat", "middle", "last"), tasks);
        var forward = tasks.iterator();
        assertEquals("repeat", forward.next());
        forward.remove();
        Iterable<String> descending = tasks::descendingIterator;
        assertIterableEquals(List.of("last", "middle"), descending);
        assertTrue(tasks.remove("last"));
        assertIterableEquals(List.of("middle"), tasks);
    }

    @Test
    void dequeCollectionOperations() {
        Deque<String> tasks = new AvlDeque<>();
        tasks.addAll(List.of("keep", "drop", "later"));
        assertTrue(tasks.removeAll(List.of("drop")));
        assertTrue(tasks.removeIf("later"::equals));
        tasks.offer("discard");
        assertTrue(tasks.retainAll(Set.of("keep")));
        assertArrayEquals(new Object[]{"keep"}, tasks.toArray());
        assertArrayEquals(new String[]{"keep"}, tasks.toArray(new String[0]));
        assertArrayEquals(new String[]{"keep"}, tasks.toArray(String[]::new));
        var visited = new ArrayList<>(tasks);
        assertEquals(List.of("keep"), visited);
        assertEquals(List.of("keep"), tasks.stream().toList());
        assertEquals(1L, tasks.parallelStream().count());
        assertTrue(tasks.spliterator().tryAdvance(value -> assertEquals("keep", value)));
        tasks.clear();
    }

    @Test
    void mapTreeSpecificOperationsAndOrderedTraversal() {
        AvlMap<Integer, String> names = new AvlMap<>();
        names.insertOrReplace(3, "C");
        names.insertOrReplace(1, () -> "A");
        names.insertOrUpdate(2, () -> "B", old -> old + "!");
        names.insertOrUpdate(2, () -> "unused", old -> old + "!");
        names.insertIntoTree(4, "D");
        names.insertIntoTree(4, () -> "unused", old -> old + "!");
        assertEquals("B!", names.findInTree(2));
        assertEquals("D!", names.get(4));
        names.deleteFromTree(4);
        assertFalse(names.containsKey(4));
        var ascending = new ArrayList<Integer>();
        names.iterator().forEachRemaining(entry -> ascending.add(entry.key()));
        assertEquals(List.of(1, 2, 3), ascending);
        var keys = new ArrayList<Integer>();
        names.forEach(entry -> keys.add(entry.key()));
        assertEquals(ascending, keys);
        assertTrue(names.spliterator().tryAdvance(entry -> assertEquals(Integer.valueOf(1), entry.key())));
        var descending = new ArrayList<Integer>();
        names.reverseIterator().forEachRemaining(entry -> descending.add(entry.key()));
        assertEquals(List.of(3, 2, 1), descending);
        descending.clear();
        for (var entry : names.reverseIterable()) {
            descending.add(entry.key());
        }
        assertEquals(List.of(3, 2, 1), descending);
    }

    @Test
    void setTreeSpecificInsertAndDelete() {
        AvlSet<Integer> ids = new AvlSet<>();
        ids.insertIntoTree(7);
        assertEquals(Integer.valueOf(7), ids.findInTree(7));
        ids.deleteFromTree(7);
        assertFalse(ids.contains(7));
    }

    @Test
    @SuppressWarnings("deprecation")
    void inheritedTreeOperationsForDiagnosticsAndMigration() {
        var map = new AvlMap<Integer, String>();
        map.insert(1, () -> "Ada", old -> old + "!");
        assertEquals(Integer.valueOf(1), map.getRoot().key());
        assertEquals("Ada", map.findNodeInTree(1).value());
        assertEquals("Ada", map.delete(1).value());

        var set = new AvlSet<Integer>();
        set.insertOrReplace(1, () -> 1);
        set.insertOrUpdate(1, () -> 1, old -> old);
        set.insert(2, () -> 2, old -> old);
        assertEquals(Integer.valueOf(1), set.getRoot().key());
        assertEquals(Integer.valueOf(2), set.findNodeInTree(2).key());
        assertEquals(Integer.valueOf(2), set.delete(2).key());
    }
}
