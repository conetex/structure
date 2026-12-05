package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic checks for optimistic tree-level traversal while extreme deletion retires nodes.
 *
 * <p>The query key blocks inside {@code compareTo}, after optimistic traversal has validated the
 * current-to-parent edge but before it performs the final version rechecks. A concurrent delete
 * then retires the sampled node (and, in one test, its immediate parent) before the traversal is
 * allowed to continue. This places the reader on the exact stale-snapshot boundary without adding
 * production-only test hooks.</p>
 */
class AvlTreeOptimisticTraversalRetirementTest {

    private static final long TIMEOUT_SECONDS = 10;

    @Test
    void findNodeDoesNotReturnCandidateRetiredAfterItsSnapshotWasRead() throws Exception {
        Fixture fixture = fixture();
        CountDownLatch comparedAtCandidate = new CountDownLatch(1);
        CountDownLatch releaseComparison = new CountDownLatch(1);
        SearchKey query = SearchKey.blocking(20, 20, comparedAtCandidate, releaseComparison);
        AtomicReference<AvlTree.Node<SearchKey, String>> found = new AtomicReference<>();
        AtomicReference<Throwable> findFailure = new AtomicReference<>();

        Thread finder = new Thread(() -> runCapturing(
                () -> found.set(fixture.map.findNodeInTree(query)), findFailure),
                "find-node-paused-on-retiring-candidate");
        try {
            finder.start();
            await(comparedAtCandidate, "find compares its query with candidate 20");

            AvlTree.Node<SearchKey, String> removed = fixture.receiver.deleteSmallestDescendant();
            assertSame(fixture.minimum, removed,
                    "the deletion must retire the node currently sampled by the optimistic search");
            assertDetached(fixture.minimum);

            releaseComparison.countDown();
            join(finder);

            assertNull(findFailure.get(), "optimistic lookup must recover without failure");
            assertNull(found.get(), "the stale snapshot must not return the retired candidate");
            assertSame(fixture.receiver, fixture.map.findNodeInTree(key(50)));
            validateTree(fixture.map);
        } finally {
            releaseComparison.countDown();
            joinQuietly(finder);
        }
    }

    @Test
    void findInTreeFallsBackPastTwoRetiredRecoveryCandidates() throws Exception {
        Fixture fixture = fixture();
        CountDownLatch comparedAtCandidate = new CountDownLatch(1);
        CountDownLatch releaseComparison = new CountDownLatch(1);
        SearchKey query = SearchKey.blocking(20, 20, comparedAtCandidate, releaseComparison);
        AtomicReference<String> foundValue = new AtomicReference<>();
        AtomicReference<Throwable> findFailure = new AtomicReference<>();

        Thread finder = new Thread(() -> runCapturing(
                () -> foundValue.set(fixture.map.findInTree(query)), findFailure),
                "find-value-paused-below-two-retired-anchors");
        try {
            finder.start();
            await(comparedAtCandidate, "find compares its query with candidate 20");

            AvlTree.Node<SearchKey, String> firstRemoved = fixture.receiver.deleteSmallestDescendant();
            AvlTree.Node<SearchKey, String> secondRemoved = fixture.receiver.deleteSmallestDescendant();
            assertSame(fixture.minimum, firstRemoved,
                    "the first delete must retire the current traversal node");
            assertSame(fixture.formerParent, secondRemoved,
                    "the second delete must retire the first immediate recovery candidate");
            assertDetached(fixture.minimum);
            assertDetached(fixture.formerParent);
            assertSame(fixture.replacement, fixture.receiver.left,
                    "the former parent's surviving right child must be transplanted into its position");

            releaseComparison.countDown();
            join(finder);

            assertNull(findFailure.get(), "optimistic lookup must recover through the higher live anchor");
            assertNull(foundValue.get(),
                    "lookup must resume from the live receiver and report the retired key as absent");
            assertSame(fixture.rightRoot, fixture.map.findNodeInTree(key(70)),
                    "the unaffected right subtree must remain searchable after recovery");
            validateTree(fixture.map);
        } finally {
            releaseComparison.countDown();
            joinQuietly(finder);
        }
    }

    @Test
    void insertSearchRestartsFromLiveAncestorWhenCurrentAndParentAnchorsAreRetired() throws Exception {
        Fixture fixture = fixture();
        CountDownLatch comparedAtCandidate = new CountDownLatch(1);
        CountDownLatch releaseComparison = new CountDownLatch(1);
        SearchKey insertedKey = SearchKey.blocking(20, 20, comparedAtCandidate, releaseComparison);
        AtomicReference<Throwable> insertFailure = new AtomicReference<>();

        Thread inserter = new Thread(() -> runCapturing(
                () -> fixture.map.insertOrReplace(insertedKey, () -> "value-20"), insertFailure),
                "insert-paused-below-two-retired-anchors");
        try {
            inserter.start();
            await(comparedAtCandidate, "insert search compares its key with candidate 20");

            AvlTree.Node<SearchKey, String> firstRemoved = fixture.receiver.deleteSmallestDescendant();
            AvlTree.Node<SearchKey, String> secondRemoved = fixture.receiver.deleteSmallestDescendant();
            assertSame(fixture.minimum, firstRemoved);
            assertSame(fixture.formerParent, secondRemoved);

            releaseComparison.countDown();
            join(inserter);

            assertNull(insertFailure.get(), "shared optimistic search must recover without failing publication");
            AvlTree.Node<SearchKey, String> inserted = fixture.map.findNodeInTree(key(20));
            assertTrue(inserted != null, "inserted key must be reachable after recovery");
            assertEquals("value-20", fixture.map.findInTree(key(20)));
            assertSame(fixture.rightRoot, fixture.map.findNodeInTree(key(70)));
            validateTree(fixture.map);
        } finally {
            releaseComparison.countDown();
            joinQuietly(inserter);
        }
    }

    private static Fixture fixture() {
        InstrumentedAvlTreeSupport.TestMap<SearchKey, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> minimum =
                node(null, null, 20, null, 1);
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> replacement =
                node(null, null, 35, null, 1);
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> formerParent =
                node(null, minimum, 30, replacement, 2);
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> rightLeaf =
                node(null, null, 80, null, 1);
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> rightRoot =
                node(null, null, 70, rightLeaf, 2);
        InstrumentedAvlTreeSupport.TestNode<SearchKey, String> receiver =
                node(map.rootSentinel, formerParent, 50, rightRoot, 3);
        map.rootSentinel.right = receiver;
        return new Fixture(map, receiver, minimum, formerParent, replacement, rightRoot);
    }

    private static InstrumentedAvlTreeSupport.TestNode<SearchKey, String> node(
            AvlTree.Node<SearchKey, String> parent,
            AvlTree.Node<SearchKey, String> left,
            int key,
            AvlTree.Node<SearchKey, String> right,
            int height) {
        return new InstrumentedAvlTreeSupport.TestNode<>(
                parent, left, key(key), "value-" + key, right, height);
    }

    private static SearchKey key(int value) {
        return new SearchKey(value, null, null, null);
    }

    private static void validateTree(InstrumentedAvlTreeSupport.TestMap<SearchKey, String> map) {
        AvlTreeValidator.validateTree(map);
        AvlTree.Node<SearchKey, String> root = map.getInternalRootForTest();
        assertSame(map.rootSentinel, root.parent);
        assertReciprocal(root);
    }

    private static void assertReciprocal(AvlTree.Node<SearchKey, String> node) {
        if (node.left != null) {
            assertSame(node, node.left.parent, "left child must point back to its parent");
            assertReciprocal(node.left);
        }
        if (node.right != null) {
            assertSame(node, node.right.parent, "right child must point back to its parent");
            assertReciprocal(node.right);
        }
    }

    private static void assertDetached(AvlTree.Node<?, ?> node) {
        assertNull(node.parent);
        assertNull(node.left);
        assertNull(node.right);
    }

    private static void runCapturing(Runnable action, AtomicReference<Throwable> failure) {
        try {
            action.run();
        } catch (Throwable throwable) {
            failure.compareAndSet(null, throwable);
        }
    }

    private static void await(CountDownLatch latch, String description) throws InterruptedException {
        assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                "timed out waiting for: " + description);
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertTrue(!thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null || !thread.isAlive()) return;
        try {
            thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private record Fixture(
            InstrumentedAvlTreeSupport.TestMap<SearchKey, String> map,
            InstrumentedAvlTreeSupport.TestNode<SearchKey, String> receiver,
            InstrumentedAvlTreeSupport.TestNode<SearchKey, String> minimum,
            InstrumentedAvlTreeSupport.TestNode<SearchKey, String> formerParent,
            InstrumentedAvlTreeSupport.TestNode<SearchKey, String> replacement,
            InstrumentedAvlTreeSupport.TestNode<SearchKey, String> rightRoot) {
    }

    private static final class SearchKey implements Comparable<SearchKey> {
        private final int value;
        private final Integer pauseWhenComparingTo;
        private final CountDownLatch comparisonReached;
        private final CountDownLatch releaseComparison;
        private final AtomicBoolean paused = new AtomicBoolean();

        private SearchKey(
                int value,
                Integer pauseWhenComparingTo,
                CountDownLatch comparisonReached,
                CountDownLatch releaseComparison) {
            this.value = value;
            this.pauseWhenComparingTo = pauseWhenComparingTo;
            this.comparisonReached = comparisonReached;
            this.releaseComparison = releaseComparison;
        }

        private static SearchKey blocking(
                int value,
                int pauseWhenComparingTo,
                CountDownLatch comparisonReached,
                CountDownLatch releaseComparison) {
            return new SearchKey(value, pauseWhenComparingTo, comparisonReached, releaseComparison);
        }

        @Override
        public int compareTo(SearchKey other) {
            if (pauseWhenComparingTo != null
                    && other.value == pauseWhenComparingTo
                    && paused.compareAndSet(false, true)) {
                comparisonReached.countDown();
                try {
                    if (!releaseComparison.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                        throw new AssertionError("timed out waiting to release blocked key comparison");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("interrupted while key comparison was blocked", exception);
                }
            }
            return Integer.compare(this.value, other.value);
        }

        @Override
        public String toString() {
            return Integer.toString(value);
        }
    }
}
