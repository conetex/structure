package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deterministic arbitrary-key delete/delete interleaving (not extreme-descendant APIs).
 */
class AvlTreeDeleteInterleavingTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "interleaving gate not reached");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertFalse(thread.isAlive(), "worker did not finish: " + thread.getName());
    }

    private static void run(Runnable operation, AtomicReference<Throwable> failure) {
        try {
            operation.run();
        } catch (Throwable t) {
            failure.compareAndSet(null, t);
        }
    }

    private static void validate(InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
                                 Integer... keys) {
        Set<Integer> expected = Set.of(keys);
        assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
    }

    private static void detached(AvlTree.Node<Integer, String> node) {
        assertNotNull(node);
        assertNull(node.parent);
        assertNull(node.left);
        assertNull(node.right);
    }

    @Test
    void twoDeletesOfSameKeyRemoveExactlyOneNode() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{20, 10, 30, 5, 15, 25, 35})
            map.insertOrReplace(key, "value-" + key);
        AvlTree.Node<Integer, String> original = map.findNodeInTree(20);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> first = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> second = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread a = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            first.set(map.delete(20));
        }, failure), "delete-20-a");
        Thread b = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            second.set(map.delete(20));
        }, failure), "delete-20-b");
        try {
            a.start();
            b.start();
            await(ready);
            start.countDown();
            join(a);
            join(b);
            assertNull(failure.get());
            assertTrue((first.get() == original && second.get() == null)
                            || (second.get() == original && first.get() == null),
                    "exactly one deletion must retire the original node");
            detached(original);
            validate(map, 5, 10, 15, 25, 30, 35);
        } finally {
            start.countDown();
            a.interrupt();
            b.interrupt();
            a.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            b.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }

    @Test
    void overlappingAncestorAndSuccessorDeletesPreserveRemainingKeys() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{50, 30, 70, 20, 40, 60, 80, 55, 65, 75, 85})
            map.insertOrReplace(key, "value-" + key);
        AvlTree.Node<Integer, String> target = map.findNodeInTree(50);
        AvlTree.Node<Integer, String> successor = map.findNodeInTree(55);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> removedTarget = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removedSuccessor = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread a = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            removedTarget.set(map.delete(50));
        }, failure), "delete-target-50");
        Thread b = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            removedSuccessor.set(map.delete(55));
        }, failure), "delete-successor-55");
        try {
            a.start();
            b.start();
            await(ready);
            start.countDown();
            join(a);
            join(b);
            assertNull(failure.get());
            assertSame(target, removedTarget.get());
            assertSame(successor, removedSuccessor.get());
            detached(target);
            detached(successor);
            validate(map, 20, 30, 40, 60, 65, 70, 75, 80, 85);
        } finally {
            start.countDown();
            a.interrupt();
            b.interrupt();
            a.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            b.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
