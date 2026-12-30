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
 * Deterministic arbitrary-key insert/delete interleaving.
 */
class AvlTreeInsertDeleteInterleavingTest {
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
    void deleteAfterInsertPublicationRemovesTheNewNode() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{20, 10, 30}) map.insertOrReplace(key, "value-" + key);
        CountDownLatch published = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<?, ?>> inserted = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        InstrumentedAvlTreeSupport.setChildPublishedTestHook(node -> {
            if (Integer.valueOf(15).equals(node.key)) {
                inserted.set(node);
                published.countDown();
                await(release);
            }
        });
        Thread inserter = new Thread(() -> run(() ->
                map.insertOrReplace(15, () -> "value-15"), failure), "insert-15");
        Thread deleter = new Thread(() -> run(() ->
                removed.set(map.delete(15)), failure), "delete-15");
        try {
            inserter.start();
            await(published);
            deleter.start();
            release.countDown();
            join(inserter);
            join(deleter);
            assertNull(failure.get());
            assertSame(inserted.get(), removed.get());
            detached(removed.get());
            validate(map, 10, 20, 30);
        } finally {
            release.countDown();
            InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
            inserter.interrupt();
            deleter.interrupt();
            inserter.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            deleter.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }

    @Test
    void insertIntoPositionFreedByDeletePreservesNewNodeIdentity() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map = new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{20, 10, 30}) map.insertOrReplace(key, "value-" + key);
        AvlTree.Node<Integer, String> old = map.findNodeInTree(10);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread deleter = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            removed.set(map.delete(10));
        }, failure), "delete-old-10");
        Thread inserter = new Thread(() -> run(() -> {
            ready.countDown();
            await(start);
            map.insertOrReplace(10, () -> "replacement-10");
        }, failure), "insert-replacement-10");
        try {
            deleter.start();
            inserter.start();
            await(ready);
            start.countDown();
            join(deleter);
            join(inserter);
            assertNull(failure.get());
            assertSame(old, removed.get());
            detached(old);
            // An insert that linearizes before the delete may itself be removed.
            // If the key remains, it must be a fresh, live node, never the retired one.
            AvlTree.Node<Integer, String> live = map.findNodeInTree(10);
            assertNotSame(old, live);
            if (live == null) validate(map, 20, 30);
            else validate(map, 10, 20, 30);
        } finally {
            start.countDown();
            deleter.interrupt();
            inserter.interrupt();
            deleter.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            inserter.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
