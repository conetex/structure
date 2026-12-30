package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AvlTreeChildPublicationHookTest {
    @org.junit.jupiter.api.Test
    void publicationCallbacksPreserveStateAndExistingEmptyRootContract() {
        try {
            List<Integer> seen = new ArrayList<>();
            InstrumentedAvlTreeSupport.setChildPublishedTestHook(n -> {
                var parent = (AvlTree.Node<?, ?>) n.parent;
                if (parent.left != n && parent.right != n) throw new AssertionError("not published");
                if (n.height != 1 || n.left != null || n.right != null) throw new AssertionError("not fresh leaf");
                seen.add((Integer) n.key);
            });
            var map = new InstrumentedAvlTreeSupport.TestMap<Integer, String>();
            for (int key : new int[]{20, 10, 30, 5, 15, 25, 35}) map.insertIntoTree(key, "v" + key);
            List<Integer> expected = List.of(10, 30, 5, 15, 25, 35);
            if (!seen.equals(expected)) throw new AssertionError(seen.toString());
            map.insertIntoTree(10, "updated");
            if (!seen.equals(expected)) throw new AssertionError("update callback");
            AvlTreeValidator.validateTree(map);
            AvlMap<Integer, String> ordinary = new AvlMap<>();
            ordinary.insertIntoTree(1, "a");
            ordinary.insertIntoTree(2, "b");
            if (!seen.equals(expected)) throw new AssertionError("production callback");
            InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
            assertEquals("a", ordinary.get(1));
        } finally {
            InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
        }
    }
}
