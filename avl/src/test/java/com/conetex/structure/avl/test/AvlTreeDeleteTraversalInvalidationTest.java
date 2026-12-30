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
 * Delete must not report an existing key absent after a concurrent rotation
 * invalidates its optimistic traversal snapshot.
 * This isolates one plausible mechanism; it is not yet a reproduction of the
 * intermittent mixed-stress failure.
 */
class AvlTreeDeleteTraversalInvalidationTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static final class Key implements Comparable<Key> {
        final int value;
        final int pauseAt;
        final CountDownLatch compared;
        final CountDownLatch release;
        final AtomicBoolean paused = new AtomicBoolean();

        Key(int value) {
            this(value, Integer.MIN_VALUE, null, null);
        }

        Key(int value, int pauseAt, CountDownLatch compared, CountDownLatch release) {
            this.value = value;
            this.pauseAt = pauseAt;
            this.compared = compared;
            this.release = release;
        }

        @Override
        public int compareTo(Key other) {
            if (other.value == pauseAt && paused.compareAndSet(false, true)) {
                compared.countDown();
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
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "checkpoint timed out");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    @Test
    void deleteOfSurvivingKeyRecoversAfterOtherDeleteRotatesItsSearchPath() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Key, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        for (int key : new int[]{30, 20, 40, 10, 25}) {
            map.insertOrReplace(new Key(key), "value-" + key);
        }
        AvlTree.Node<Key, String> survivor = map.findNodeInTree(new Key(25));
        AvlTree.Node<Key, String> removedByOther = map.findNodeInTree(new Key(40));
        assertNotNull(survivor);
        assertNotNull(removedByOther);
        CountDownLatch compared = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Key, String>> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread deleting25 = new Thread(() -> {
            try {
                result.set(map.delete(new Key(25, 30, compared, release)));
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "delete-surviving-25");
        try {
            deleting25.start();
            await(compared);
            // Removing the right child makes 30 left-heavy and rotates 20
            // above 30. Key 25 remains present throughout this operation.
            assertSame(removedByOther, map.delete(new Key(40)));
            assertSame(survivor, map.findNodeInTree(new Key(25)));
            assertEquals(20, map.getRoot().key.value,
                    "fixture must actually rotate the root before resuming delete");
            release.countDown();
            deleting25.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            assertFalse(deleting25.isAlive(), "delete did not terminate");
            assertNull(failure.get());
            assertSame(survivor, result.get(),
                    "delete must not report the continuously present key absent");
            assertNull(survivor.parent);
            assertNull(survivor.left);
            assertNull(survivor.right);
            assertEquals(3, AvlTreeValidator.validateStrict(map,
                    Set.of(new Key(10), new Key(20), new Key(30))));
        } finally {
            release.countDown();
            deleting25.interrupt();
            deleting25.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
