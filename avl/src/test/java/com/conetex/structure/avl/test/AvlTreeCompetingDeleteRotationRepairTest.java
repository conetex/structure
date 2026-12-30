package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.benchmark.AvlTreeValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two delete repairs rotate in sibling subtrees and converge at a common ancestor.
 */
class AvlTreeCompetingDeleteRotationRepairTest {
    private static final long TIMEOUT_SECONDS = 10;

    private static class Node extends InstrumentedAvlTreeSupport.TestNode<Integer, String> {
        Node(AvlTree.Node<Integer, String> left, int key,
             AvlTree.Node<Integer, String> right, int height) {
            super(null, left, key, "value-" + key, right, height);
        }
    }

    private static final class GatedNode extends Node {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicBoolean once = new AtomicBoolean();

        GatedNode(AvlTree.Node<Integer, String> left,
                  AvlTree.Node<Integer, String> right) {
            super(left, 20, right, 3);
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(AvlTree.Node<Integer, String> current) {
            if (Thread.currentThread().getName().equals("delete-30")
                    && once.compareAndSet(false, true)) {
                entered.countDown();
                await(release);
            }
            super.rebalanceRepairWithWriteLocksImpl(current);
        }
    }

    /**
     * Restore reciprocal parent links for the manually assembled fixture.
     */
    private static void linkParents(AvlTree.Node<Integer, String> parent,
                                    AvlTree.Node<Integer, String> node) {
        if (node == null) return;
        node.parent = parent;
        linkParents(node, node.left);
        linkParents(node, node.right);
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "repair checkpoint timed out");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    private static void join(Thread thread) throws InterruptedException {
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        assertFalse(thread.isAlive(), "worker did not terminate: " + thread.getName());
    }

    @AfterEach
    void clearHooks() {
        InstrumentedAvlTreeSupport.clearRotationCompletedTestHook();
    }

    @Test
    void twoDeletesRotateSiblingSubtreesBeforeRepairsConverge() throws Exception {
        InstrumentedAvlTreeSupport.TestMap<Integer, String> map =
                new InstrumentedAvlTreeSupport.TestMap<>();
        GatedNode left = new GatedNode(new Node(new Node(null, 5, null, 1), 10,
                new Node(null, 15, null, 1), 2),
                new Node(null, 30, null, 1));
        Node right = new Node(new Node(new Node(null, 60, null, 1), 70,
                new Node(null, 75, null, 1), 2), 80,
                new Node(null, 90, null, 1), 3);
        Node root = new Node(left, 50, right, 4);
        map.rootSentinel.right = root;
        linkParents(map.rootSentinel, root);
        // Fail immediately if the fixture itself violates the tree contract.
        Set<Integer> initialKeys = Set.of(5, 10, 15, 20, 30, 50, 60, 70, 75, 80, 90);
        assertEquals(initialKeys.size(), AvlTreeValidator.validateStrict(map, initialKeys));

        AvlTree.Node<Integer, String> old30 = map.findNodeInTree(30);
        AvlTree.Node<Integer, String> old90 = map.findNodeInTree(90);
        assertNotNull(old30);
        assertNotNull(old90);
        AtomicBoolean rotatedLeft = new AtomicBoolean();
        AtomicBoolean rotatedRight = new AtomicBoolean();
        InstrumentedAvlTreeSupport.setRotationCompletedTestHook(
                (type, repairId, outerParent, originalRoot, heavyChild,
                 innerGrandchild, newLocalRoot, rotatedDown) -> {
                    if ("RIGHT".equals(type) && Integer.valueOf(20).equals(originalRoot.key))
                        rotatedLeft.set(true);
                    if ("RIGHT".equals(type) && Integer.valueOf(80).equals(originalRoot.key))
                        rotatedRight.set(true);
                });
        AtomicReference<AvlTree.Node<Integer, String>> removed30 = new AtomicReference<>();
        AtomicReference<AvlTree.Node<Integer, String>> removed90 = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread first = new Thread(() -> {
            try {
                removed30.set(map.delete(30));
            } catch (Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "delete-30");
        Thread second = new Thread(() -> {
            try {
                removed90.set(map.delete(90));
            } catch (Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "delete-90");
        try {
            first.start();
            await(left.entered);
            second.start();
            join(second);
            assertTrue(rotatedRight.get(), "delete 90 must rotate subtree rooted at 80");
            left.release.countDown();
            join(first);
            assertNull(failure.get());
            assertTrue(rotatedLeft.get(), "delete 30 must rotate subtree rooted at 20");
            assertSame(old30, removed30.get());
            assertSame(old90, removed90.get());
            for (AvlTree.Node<?, ?> removed : new AvlTree.Node[]{old30, old90}) {
                assertNull(removed.parent);
                assertNull(removed.left);
                assertNull(removed.right);
            }
            Set<Integer> expected = Set.of(5, 10, 15, 20, 50, 60, 70, 75, 80);
            assertEquals(expected.size(), AvlTreeValidator.validateStrict(map, expected));
        } finally {
            left.release.countDown();
            first.interrupt();
            second.interrupt();
            first.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            second.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }
}
