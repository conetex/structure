package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;

class AvlTreeLocalRebalanceHookTest {
    @org.junit.jupiter.api.Test
    void callbacksRunOutsideIterationMonitorsAndOnlyForTestTrees() {
        try {

            int[] calls = {0};
            InstrumentedAvlTreeSupport.setLocalRebalanceCompletedTestHook((current, parent, next, direction) -> {
                if (Thread.holdsLock(current) || Thread.holdsLock(parent)) throw new AssertionError("locks retained");
                calls[0]++;
            });
            var map = new InstrumentedAvlTreeSupport.TestMap<Integer, String>();
            for (int i = 0; i < 200; i++) map.insertIntoTree(i, "v" + i);
            AvlTreeValidator.validateTree(map);
            if (calls[0] == 0) throw new AssertionError("no callbacks");
            int before = calls[0];
            var ordinary = new AvlMap<Integer, String>();
            for (int i = 0; i < 200; i++) ordinary.insertIntoTree(i, "v" + i);
            AvlTreeValidator.validateTree(ordinary);
            if (calls[0] != before) throw new AssertionError("production callback");
            InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        } finally {
            InstrumentedAvlTreeSupport.clearLocalRebalanceCompletedTestHook();
        }
    }
}
