package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AvlTreePhase4ConcurrencyInterleavingsTest {

    private static final long WAIT_SECONDS = 5;
    private static final long JOIN_SECONDS = 10;

    @AfterEach
    void clearHooks() {
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
        InstrumentedAvlTreeSupport.clearChildPublishedTestHook();
    }

    private static <K extends Comparable<K>, V> InstrumentedAvlTreeSupport.TestNode<K, V> leaf(K key, V value) {
        return new InstrumentedAvlTreeSupport.TestNode<>(null, null, key, value, null, 1);
    }

    private static void assertStrictKeys(
            InstrumentedAvlTreeSupport.TestMap<Integer, String> map,
            int... keys) {
        Set<Integer> expected = new HashSet<>();
        for (int key : keys) expected.add(key);
        int count = AvlTreeValidator.validateStrict(map, expected);
        assertEquals(expected.size(), count);
    }

    private static void await(CountDownLatch latch, String message) throws InterruptedException {
        assertTrue(latch.await(WAIT_SECONDS, TimeUnit.SECONDS), message);
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(JOIN_SECONDS));
        assertFalse(thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    @Test
    void ancestorAndDescendantDeletesOverlapAndRemainSerializable() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten = leaf(10, "value-10");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30, "value-30");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, ten, 20, "value-20", thirty, 2);
        map.rootSentinel.right = twenty;

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> removedTen = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removedTwenty = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();

        twenty.tLockStructureWrite();
        Thread deleteTen = new Thread(() -> {
            ready.countDown();
            try { start.await(); removedTen.set(map.delete(10)); }
            catch (Throwable t) { failure.compareAndSet(null, t); }
        }, "delete-descendant-10");
        Thread deleteTwenty = new Thread(() -> {
            ready.countDown();
            try { start.await(); removedTwenty.set(map.delete(20)); }
            catch (Throwable t) { failure.compareAndSet(null, t); }
        }, "delete-ancestor-20");

        try {
            deleteTen.start();
            deleteTwenty.start();
            await(ready, "both delete workers must reach the synchronization point");
            start.countDown();
            twenty.unlockStructure();
            join(deleteTen);
            join(deleteTwenty);

            assertNull(failure.get(), "delete workers must not throw");
            AvlTree.Node<Integer, String> r10 = removedTen.get();
            AvlTree.Node<Integer, String> r20 = removedTwenty.get();
            if (r10 != null) assertEquals(10, r10.key);
            if (r20 != null) assertEquals(20, r20.key);
            assertTrue(r10 != r20 || (r10 == null && r20 == null));
            assertStrictKeys(map, 30);
        } finally {
            start.countDown();
            if (twenty.isStructureLockedByCurrentThread()) twenty.unlockStructure();
            joinQuietly(deleteTen);
            joinQuietly(deleteTwenty);
        }
    }

    @Test
    void deepSuccessorPathConflictsBetweenTwoDeletes() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty = leaf(30, "value-30");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> sixty = leaf(60, "value-60");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> eighty = leaf(80, "value-80");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> seventy =
                new InstrumentedAvlTreeSupport.TestNode<>(null, sixty, 70, "value-70", eighty, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> fifty =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, thirty, 50, "value-50", seventy, 3);
        map.rootSentinel.right = fifty;

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<Integer, String>> removed50 = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removed70 = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();

        seventy.tLockStructureWrite();
        Thread delete50 = new Thread(() -> {
            ready.countDown();
            try { start.await(); removed50.set(map.delete(50)); }
            catch (Throwable t) { failure.compareAndSet(null, t); }
        }, "delete-target-50-over-successor-path");
        Thread delete70 = new Thread(() -> {
            ready.countDown();
            try { start.await(); removed70.set(map.delete(70)); }
            catch (Throwable t) { failure.compareAndSet(null, t); }
        }, "delete-successor-former-parent-70");

        try {
            delete50.start();
            delete70.start();
            await(ready, "both successor-path delete workers must start");
            start.countDown();
            seventy.unlockStructure();
            join(delete50);
            join(delete70);

            assertNull(failure.get(), "successor-path delete workers must not throw");
            if (removed50.get() != null) assertEquals(50, removed50.get().key);
            if (removed70.get() != null) assertEquals(70, removed70.get().key);
            assertTrue(removed50.get() == null || removed50.get() == fifty);
            assertTrue(removed70.get() == null || removed70.get() == seventy);
            assertStrictKeys(map, 30, 60, 80);
        } finally {
            start.countDown();
            if (seventy.isStructureLockedByCurrentThread()) seventy.unlockStructure();
            joinQuietly(delete50);
            joinQuietly(delete70);
        }
    }

    private static final class GateKey implements Comparable<GateKey> {
        private final int value;
        private final CountDownLatch reached;
        private final CountDownLatch release;
        private final Integer pauseCandidate;

        GateKey(int value) { this(value, null, null, null); }
        GateKey(int value, CountDownLatch reached, CountDownLatch release) {
            this(value, reached, release, value == 100 ? 75 : null);
        }
        GateKey(int value, CountDownLatch reached, CountDownLatch release,
               Integer pauseCandidate) {
            this.value = value;
            this.reached = reached;
            this.release = release;
            this.pauseCandidate = pauseCandidate;
        }

        @Override
        public int compareTo(GateKey other) {
            if (reached != null && pauseCandidate != null && pauseCandidate == other.value) {
                reached.countDown();
                try { release.await(JOIN_SECONDS, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
            return Integer.compare(value, other.value);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof GateKey && value == ((GateKey) other).value;
        }

        @Override
        public int hashCode() { return Integer.hashCode(value); }

        @Override
        public String toString() { return Integer.toString(value); }
    }

    private static InstrumentedAvlTreeSupport.TestNode<GateKey, String> balancedRange(
            int low, int high) {
        if (low > high) return null;
        int middle = (low + high) >>> 1;
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> left = balancedRange(low, middle - 1);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> right = balancedRange(middle + 1, high);
        return new InstrumentedAvlTreeSupport.TestNode<>(null, left,
                new GateKey(middle), "value-" + middle, right,
                Math.max(left == null ? 0 : left.height, right == null ? 0 : right.height) + 1);
    }

    @Test
    void insertOutsideKnownRangeUsesRetainedAnchorThenRetriesAfterDelete() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<GateKey, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> left = balancedRange(1, 15);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> right = balancedRange(60, 90);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> target =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, left,
                        new GateKey(50), "value-50", right, 6);
        map.rootSentinel.right = target;

        CountDownLatch reached75 = new CountDownLatch(1);
        CountDownLatch releaseInsert = new CountDownLatch(1);
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<GateKey, String>> removed = new AtomicReference<>();

        Thread insert = new Thread(() -> {
            try { map.insertOrReplace(new GateKey(100, reached75, releaseInsert), () -> "value-100"); }
            catch (Throwable t) { insertFailure.compareAndSet(null, t); }
        }, "insert-key-100-outside-55-60-range");
        Thread delete = new Thread(() -> {
            try { removed.set(map.delete(new GateKey(50))); }
            catch (Throwable t) { deleteFailure.compareAndSet(null, t); }
        }, "delete-target-50-during-outside-insert");

        try {
            insert.start();
            await(reached75, "insert 100 must retain anchor at old-spine node 75");
            delete.start();
            join(delete);
            assertNull(deleteFailure.get(), "delete must complete");
            assertEquals(50, removed.get().key.value);
            releaseInsert.countDown();
            join(insert);

            assertNull(insertFailure.get(), "insert must retry safely");
            assertNotNull(map.findNodeInTree(new GateKey(100)));
            assertNull(map.findNodeInTree(new GateKey(50)));

            Set<GateKey> expected = new HashSet<>();
            for (int key = 1; key <= 15; key++) expected.add(new GateKey(key));
            expected.add(new GateKey(100));
            for (int key = 60; key <= 90; key++) expected.add(new GateKey(key));
            int count = AvlTreeValidator.validateStrict(map, expected);
            assertEquals(expected.size(), count);
        } finally {
            releaseInsert.countDown();
            joinQuietly(insert);
            joinQuietly(delete);
        }
    }

    @Test
    void deleteOverlapsCompletedRightRotationAndUsesPostRotationTree() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<Integer, String> five = leaf(5, "value-5");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> ten =
                new InstrumentedAvlTreeSupport.TestNode<>(null, five, 10, "value-10", null, 2);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> twenty =
                new InstrumentedAvlTreeSupport.TestNode<>(null, ten, 20, "value-20", null, 3);
        InstrumentedAvlTreeSupport.TestNode<Integer, String> forty = leaf(40, "value-40");
        InstrumentedAvlTreeSupport.TestNode<Integer, String> thirty =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, twenty, 30, "value-30", forty, 4);
        map.rootSentinel.right = thirty;

        CountDownLatch reachedRotation = new CountDownLatch(1);
        CountDownLatch releaseRotation = new CountDownLatch(1);
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removed = new AtomicReference<>();

        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild, innerGrandchild, newRoot, rotatedDown) -> {
                    if ("RIGHT".equals(type) && originalRoot == twenty) {
                        reachedRotation.countDown();
                        try { releaseRotation.await(JOIN_SECONDS, TimeUnit.SECONDS); }
                        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                    }
                });

        Thread insert = new Thread(() -> {
            try {
                thirty.tLockStructureWrite();
                twenty.tLockStructureWrite();
                ten.tLockStructureWrite();
                try {
                    twenty.rotateRightLocked(thirty, twenty, ten);
                } finally {
                    ten.unlockStructure();
                    twenty.unlockStructure();
                    thirty.unlockStructure();
                }
            } catch (Throwable t) { insertFailure.compareAndSet(null, t); }
        }, "right-rotation-overlap");
        Thread delete = new Thread(() -> {
            try { removed.set(map.delete(30)); }
            catch (Throwable t) { deleteFailure.compareAndSet(null, t); }
        }, "delete-30-during-rotation");

        try {
            insert.start();
            await(reachedRotation, "insert must reach a deterministic RIGHT rotation");
            delete.start();
            releaseRotation.countDown();
            join(insert);
            join(delete);

            assertNull(insertFailure.get(), "insert must complete");
            assertNull(deleteFailure.get(), "delete must complete");
            assertEquals(30, removed.get().key);
            assertStrictKeys(map, 5, 10, 20, 40);
        } finally {
            releaseRotation.countDown();
            joinQuietly(insert);
            joinQuietly(delete);
        }
    }

    @Test
    void lookupOfTargetKeyOverlapsTargetRetirement() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<GateKey, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> ten =
                new InstrumentedAvlTreeSupport.TestNode<>(null, null, new GateKey(10), "value-10", null, 1);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> thirty =
                new InstrumentedAvlTreeSupport.TestNode<>(null, null, new GateKey(30), "value-30", null, 1);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> twenty =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, ten, new GateKey(20), "value-20", thirty, 2);
        map.rootSentinel.right = twenty;

        CountDownLatch reachedTarget = new CountDownLatch(1);
        CountDownLatch releaseLookup = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<GateKey, String>> lookupResult = new AtomicReference<>();
        AtomicReference<Throwable> lookupFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();
        AtomicReference<AvlTree.Node<GateKey, String>> removed = new AtomicReference<>();

        Thread lookup = new Thread(() -> {
            try {
                GateKey lookupKey = new GateKey(20, reachedTarget, releaseLookup, 20);
                lookupResult.set(map.findNodeInTree(lookupKey));
            } catch (Throwable t) { lookupFailure.compareAndSet(null, t); }
        }, "lookup-target-20-during-retirement");
        Thread delete = new Thread(() -> {
            try { removed.set(map.delete(new GateKey(20))); }
            catch (Throwable t) { deleteFailure.compareAndSet(null, t); }
        }, "delete-target-20-over-lookup");

        try {
            lookup.start();
            await(reachedTarget, "lookup must pause while comparing against target 20");
            delete.start();
            join(delete);
            assertNull(deleteFailure.get());
            assertEquals(20, removed.get().key.value);
            releaseLookup.countDown();
            join(lookup);

            assertNull(lookupFailure.get(), "lookup must terminate without throwing");
            assertNull(lookupResult.get(), "a lookup resumed after retirement may observe absence, not a retired target");

            Set<GateKey> expected = new HashSet<>();
            expected.add(new GateKey(10));
            expected.add(new GateKey(30));
            int count = AvlTreeValidator.validateStrict(map, expected);
            assertEquals(expected.size(), count);
        } finally {
            releaseLookup.countDown();
            joinQuietly(lookup);
            joinQuietly(delete);
        }
    }

    @Test
    void lookupTraversingDeepSuccessorPathOverlapsTransplant() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<GateKey, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> left = balancedRange(1, 15);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> right = balancedRange(60, 90);
        InstrumentedAvlTreeSupport.TestNode<GateKey, String> target =
                new InstrumentedAvlTreeSupport.TestNode<>(map.rootSentinel, left,
                        new GateKey(50), "value-50", right, 6);
        map.rootSentinel.right = target;

        CountDownLatch reached63 = new CountDownLatch(1);
        CountDownLatch releaseLookup = new CountDownLatch(1);
        AtomicReference<AvlTree.Node<GateKey, String>> lookupResult = new AtomicReference<>();
        AtomicReference<Throwable> lookupFailure = new AtomicReference<>();
        AtomicReference<Throwable> deleteFailure = new AtomicReference<>();

        Thread lookup = new Thread(() -> {
            try {
                GateKey lookupKey = new GateKey(65, reached63, releaseLookup, 63);
                lookupResult.set(map.findNodeInTree(lookupKey));
            } catch (Throwable t) { lookupFailure.compareAndSet(null, t); }
        }, "lookup-65-during-deep-successor-transplant");
        Thread delete = new Thread(() -> {
            try { map.delete(new GateKey(50)); }
            catch (Throwable t) { deleteFailure.compareAndSet(null, t); }
        }, "delete-target-50-over-deep-lookup");

        try {
            lookup.start();
            await(reached63, "lookup must reach old-spine node 63");
            delete.start();
            join(delete);
            assertNull(deleteFailure.get());
            releaseLookup.countDown();
            join(lookup);

            assertNull(lookupFailure.get(), "lookup must terminate without throwing");
            assertNotNull(lookupResult.get(), "key 65 must remain reachable after deleting 50");
            assertEquals(65, lookupResult.get().key.value);

            Set<GateKey> expected = new HashSet<>();
            for (int key = 1; key <= 15; key++) expected.add(new GateKey(key));
            for (int key = 60; key <= 90; key++) expected.add(new GateKey(key));
            int count = AvlTreeValidator.validateStrict(map, expected);
            assertEquals(expected.size(), count);
        } finally {
            releaseLookup.countDown();
            joinQuietly(lookup);
            joinQuietly(delete);
        }
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null) return;
        thread.interrupt();
        try { thread.join(TimeUnit.SECONDS.toMillis(JOIN_SECONDS)); } catch (InterruptedException ignored) {}
    }
}
