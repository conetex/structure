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
 * Regression for KI010: a search already inside the old successor spine must
 * not report the promoted successor key absent after deep transplantation.
 */
class AvlTreeDeepSuccessorFalseNegativeTest {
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
            if (reached != null && other.value == 80 && once.compareAndSet(false, true)) {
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
    void deleteOfPromotedSuccessorMustNotReturnNullFromOldSpine() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Key, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        Set<Key> initial = Set.of(new Key(20), new Key(30), new Key(40),
                new Key(50), new Key(60), new Key(65), new Key(70),
                new Key(80), new Key(85), new Key(90), new Key(95));
        for (int key : new int[]{50, 30, 80, 20, 40, 65, 90, 60, 70, 85, 95}) {
            map.insertOrReplace(new Key(key), "value-" + key);
        }
        assertEquals(initial.size(), AvlTreeValidator.validateStrict(map, initial));
        AvlTree.Node<Key, String> successor = map.findNodeInTree(new Key(60));
        AvlTree.Node<Key, String> target = map.findNodeInTree(new Key(50));
        assertNotNull(successor);
        assertNotNull(target);

        CountDownLatch at80 = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Key, String>> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread searchAndDelete = new Thread(() -> {
            try {
                result.set(map.delete(new Key(60, at80, release)));
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "delete-promoted-successor-60");
        try {
            searchAndDelete.start();
            await(at80);
            // Search has reached node 80 on the old 50 -> 80 -> 65 -> 60
            // path. Deleting 50 moves node 60 above 80, while 80 remains
            // locally attached and its own child pointers need not change.
            assertSame(target, map.delete(new Key(50)));
            assertSame(successor, map.findNodeInTree(new Key(60)));
            release.countDown();
            searchAndDelete.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            assertFalse(searchAndDelete.isAlive(), "search/delete worker did not terminate");
            assertNull(failure.get());
            assertSame(successor, result.get(),
                    "delete(60) must not return null after successor 60 moved above its old search path");
            assertEquals(initial.size() - 2, AvlTreeValidator.validateStrict(map,
                    Set.of(new Key(20), new Key(30), new Key(40), new Key(65),
                            new Key(70), new Key(80), new Key(85), new Key(90), new Key(95))));
        } finally {
            release.countDown();
            searchAndDelete.interrupt();
            searchAndDelete.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
