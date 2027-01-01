package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AvlTreeRotationHookTest {
    @org.junit.jupiter.api.Test
    void callbacksPreserveRotationStateAndProductionIsolation() {
        try {
            Set<String> types = new HashSet<>();
            Set<Long> ids = new HashSet<>();
            int[] calls = {0};
            InstrumentedAvlTreeSupport.setRotationCompletedTestHook((type, id, parent, original, heavy, inner, root, down) -> {
                if (id <= 0 || !ids.add(id)) throw new AssertionError("repair id");
                if (root.parent != parent || (parent.left != root && parent.right != root))
                    throw new AssertionError("structure");
                for (AvlTree.Node<?, ?> n : new AvlTree.Node<?, ?>[]{root, down, heavy, inner}) {
                    if (n != null && n.height != Math.max(n.left == null ? 0 : n.left.height, n.right == null ? 0 : n.right.height) + 1)
                        throw new AssertionError("height");
                }
                types.add(type);
                calls[0]++;
            });
            for (int[] shape : new int[][]{{1, 2, 3}, {3, 2, 1}, {3, 1, 2}, {1, 3, 2}}) {
                InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
                for (int key : shape) map.insertIntoTree(key, "v" + key);
                AvlTreeValidator.validateTree(map);
            }

            if (calls[0] != 4 || types.size() != 4)
                throw new AssertionError("coverage: calls=" + calls[0] + ", types=" + types);
            AvlMap<Integer, String> ordinary = new AvlMap<>();
            for (int key : new int[]{1, 2, 3}) ordinary.insertIntoTree(key, "v" + key);
            if (calls[0] != 4) throw new AssertionError("production callback");
            assertEquals(3, ordinary.size());
            InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        } finally {
            InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        }
    }
}
