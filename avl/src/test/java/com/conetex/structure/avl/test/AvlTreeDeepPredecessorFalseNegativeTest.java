package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression for KI010: a search already inside the old predecessor spine must
 * not report the promoted predecessor key absent after deep transplantation.
 */
class AvlTreeDeepPredecessorFalseNegativeTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static final class Key implements Comparable<Key> {
        final int value;
        final CountDownLatch reached;
        final CountDownLatch release;
        final AtomicBoolean once = new AtomicBoolean();

        Key(int value) {
            this(value, null, null);
        }

        Key(int value, CountDownLatch reached, CountDownLatch release) {
            this.value = value;
            this.reached = reached;
            this.release = release;
        }

        @Override
        public int compareTo(Key other) {
            if (reached != null && other.value == 20 && once.compareAndSet(false, true)) {
                reached.countDown();
                await(release);
            }
            return Integer.compare(value, other.value);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key && value == ((Key) other).value;
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(value);
        }

        @Override
        public String toString() {
            return Integer.toString(value);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "interleaving checkpoint timed out");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    @Test
    void deleteOfPromotedPredecessorMustNotReturnNullFromOldSpine() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Key, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        Set<Key> initial = Set.of(new Key(80), new Key(70), new Key(60),
                new Key(50), new Key(40), new Key(35), new Key(30),
                new Key(20), new Key(15), new Key(10), new Key(5));
        for (int key : new int[]{50, 70, 20, 80, 60, 35, 10, 40, 30, 15, 5}) {
            map.insertOrReplace(new Key(key), "value-" + key);
        }
        assertEquals(initial.size(), AvlTreeValidator.validateStrict(map, initial));
        AvlTree.Node<Key, String> predecessor = map.findNodeInTree(new Key(40));
        AvlTree.Node<Key, String> target = map.findNodeInTree(new Key(50));
        assertNotNull(predecessor);
        assertNotNull(target);

        CountDownLatch at20 = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Key, String>> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread searchAndDelete = new Thread(() -> {
            try {
                result.set(map.delete(new Key(40, at20, release)));
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "delete-promoted-predecessor-40");
        try {
            searchAndDelete.start();
            await(at20);
            // Search has reached node 20 on the old 50 -> 20 -> 35 -> 40
            // path. Deleting 50 moves node 40 above 20, while 20 remains
            // locally attached and its own child pointers need not change.
            assertSame(target, map.delete(new Key(50)));
            assertSame(predecessor, map.findNodeInTree(new Key(40)));
            assertSame(predecessor, map.getRoot(),
                    "fixture must promote the deep predecessor into the former root position");
            release.countDown();
            searchAndDelete.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            assertFalse(searchAndDelete.isAlive(), "search/delete worker did not terminate");
            assertNull(failure.get());
            assertSame(predecessor, result.get(),
                    "delete(40) must not return null after predecessor 40 moved above its old search path");
            assertEquals(initial.size() - 2, AvlTreeValidator.validateStrict(map,
                    Set.of(new Key(80), new Key(70), new Key(60), new Key(35),
                            new Key(30), new Key(20), new Key(15), new Key(10), new Key(5))));
        } finally {
            release.countDown();
            searchAndDelete.interrupt();
            searchAndDelete.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
