package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AvlCollectionDeleteIntegrationTest {

    @Test
    void mapRemoveReturnsPreviousValueAndDeletesTheEntry() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.put(20, "twenty");
        map.put(10, "ten");
        map.put(30, "thirty");

        assertEquals("twenty", map.remove(20));
        assertFalse(map.containsKey(20));
        assertEquals("ten", map.get(10));
        assertEquals("thirty", map.get(30));
        assertNull(map.remove(20));
        assertNull(map.remove(null));
        assertNull(map.remove("not an integer"));
    }

    @Test
    void mapRemoveOfNullValuedEntryStillDeletesIt() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.put(7, null);

        assertNull(map.remove(7));
        assertFalse(map.containsKey(7));
    }

    @Test
    void setRemoveReportsWhetherAnElementWasPresent() {
        AvlSet<Integer> set = new AvlSet<>();
        set.add(20);
        set.add(10);
        set.add(30);

        assertTrue(set.remove(20));
        assertFalse(set.contains(20));
        assertTrue(set.contains(10));
        assertTrue(set.contains(30));
        assertFalse(set.remove(20));
        assertFalse(set.remove(null));
        assertFalse(set.remove("not an integer"));
    }

    @Test
    void collectionSpecificDeleteEntryPointsUseTheSameTreeDelete() {
        AvlMap<Integer, String> map = new AvlMap<>();
        map.put(1, "one");
        map.deleteFromTree(1);
        assertFalse(map.containsKey(1));

        AvlSet<Integer> set = new AvlSet<>();
        set.add(1);
        set.deleteFromTree(1);
        assertFalse(set.contains(1));
    }
}
