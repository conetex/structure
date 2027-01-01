package com.conetex.structure.avl.test;

import com.conetex.structure.avl.AvlMap;
import com.conetex.structure.avl.AvlSet;
import com.conetex.structure.avl.AvlTree;
import com.conetex.structure.avl.AvlTreePrinter;

import java.util.concurrent.atomic.AtomicInteger;

import static com.conetex.structure.avl.AvlTreePrinter.printNodes;

/**
 * Test-source-only node construction scaffold. Rotation callbacks and their repair IDs live entirely in test sources.
 */
public final class InstrumentedAvlTreeSupport {
    private static final AtomicInteger rotateLeftLockedCount = new AtomicInteger();
    private static final AtomicInteger rotateRightLockedCount = new AtomicInteger();
    private static final AtomicInteger rotateLeftRightLockedCount = new AtomicInteger();
    private static final AtomicInteger rotateRightLeftLockedCount = new AtomicInteger();
    // Test mode: when true, repairWithWriteLocks() will return immediately without repairing
    private static volatile boolean skipRepair = false;
    private static volatile boolean conservativeRepair;

    public static void setConservativeRepair(boolean conservative) {
        conservativeRepair = conservative;
    }

    public static void resetRotationCounters() {
        rotateLeftLockedCount.set(0);
        rotateRightLockedCount.set(0);
        rotateLeftRightLockedCount.set(0);
        rotateRightLeftLockedCount.set(0);
    }

    public static int getRotateLeftLockedCount() {
        return rotateLeftLockedCount.get();
    }

    public static int getRotateRightLockedCount() {
        return rotateRightLockedCount.get();
    }

    public static int getRotateLeftRightLockedCount() {
        return rotateLeftRightLockedCount.get();
    }

    public static int getRotateRightLeftLockedCount() {
        return rotateRightLeftLockedCount.get();
    }

    private InstrumentedAvlTreeSupport() {
    }

    // Test utilities for building unbalanced trees
    public static void setSkipRepair(boolean skip) {
        skipRepair = skip;
    }

    public static boolean getSkipRepair() {
        return skipRepair;
    }

    @FunctionalInterface
    public interface RotationCompletedTestHook {
        void afterRotation(String rotationType, long repairId,
                           AvlTree.Node<?, ?> outerParent, AvlTree.Node<?, ?> originalRoot,
                           AvlTree.Node<?, ?> heavyChild, AvlTree.Node<?, ?> innerGrandchild,
                           AvlTree.Node<?, ?> newLocalRoot, AvlTree.Node<?, ?> rotatedDown);
    }

    private static volatile RotationCompletedTestHook rotationCompletedTestHook;
    private static final java.util.concurrent.atomic.AtomicLong REPAIR_ID_SEQUENCE =
            new java.util.concurrent.atomic.AtomicLong();
    private static final ThreadLocal<Long> ACTIVE_REPAIR_ID =
            ThreadLocal.withInitial(() -> 0L);

    public static void setRotationCompletedTestHook(RotationCompletedTestHook hook) {
        rotationCompletedTestHook = hook;
    }

    public static void clearRotationCompletedTestHook() {
        rotationCompletedTestHook = null;
    }

    private static void notifyRotation(String type,
                                       AvlTree.Node<?, ?> parent, AvlTree.Node<?, ?> current,
                                       AvlTree.Node<?, ?> heavy, AvlTree.Node<?, ?> inner,
                                       AvlTree.Node<?, ?> newRoot, AvlTree.Node<?, ?> down) {
        RotationCompletedTestHook hook = rotationCompletedTestHook;
        if (hook != null) hook.afterRotation(type, ACTIVE_REPAIR_ID.get(),
                parent, current, heavy, inner, newRoot, down);
    }

    @FunctionalInterface
    public interface ChildPublishedTestHook {
        void afterChildPublished(AvlTree.Node<?, ?> insertedNode);
    }

    private static volatile ChildPublishedTestHook childPublishedTestHook;

    public static void setChildPublishedTestHook(ChildPublishedTestHook hook) {
        childPublishedTestHook = hook;
    }

    public static void clearChildPublishedTestHook() {
        childPublishedTestHook = null;
    }

    @FunctionalInterface
    public interface LocalRebalanceCompletedTestHook {
        void afterLocalRebalance(
                AvlTree.Node<?, ?> current,
                AvlTree.Node<?, ?> previousParent,
                AvlTree.Node<?, ?> nextToBalance,
                int incomingRepairDirection);
    }

    private static volatile LocalRebalanceCompletedTestHook localRebalanceCompletedTestHook;

    public static void setLocalRebalanceCompletedTestHook(LocalRebalanceCompletedTestHook hook) {
        localRebalanceCompletedTestHook = hook;
    }

    public static void clearLocalRebalanceCompletedTestHook() {
        localRebalanceCompletedTestHook = null;
    }

    @FunctionalInterface
    public interface RepairContinuationSelectedTestHook {
        void afterContinuationSelected(AvlTree.Node<?, ?> previousCurrent,
                                       AvlTree.Node<?, ?> nextCurrent, int nextIncomingRepairDirection);
    }

    private static volatile RepairContinuationSelectedTestHook repairContinuationSelectedTestHook;
    private static final ThreadLocal<Integer> TEST_REPAIR_DIRECTION = ThreadLocal.withInitial(() -> 0);

    public static void setRepairContinuationSelectedTestHook(RepairContinuationSelectedTestHook hook) {
        repairContinuationSelectedTestHook = hook;
    }

    public static void clearRepairContinuationSelectedTestHook() {
        repairContinuationSelectedTestHook = null;
        TEST_REPAIR_DIRECTION.remove();
    }

    private static <K extends Comparable<K>, V> int testRepairDirection(
            AvlTree.Node<K, V> current, AvlTree.Node<K, V> next,
            boolean descending, int incoming) {
        if (descending) return 0;
        if (next != null) {
            if (next.left == current) return -1;
            if (next.right == current) return 1;
            if (next == current) return 0;
        }
        return incoming;
    }

    // Debug mode for rotate operations (controlled by AVL_TREE_DEBUG env variable)
    public static final boolean DEBUG_ROTATE = Boolean.parseBoolean(System.getenv("AVL_TREE_DEBUG"));

    public static class TestNode<K extends Comparable<K>, V>
            extends AvlTree.Node<K, V> {
        public TestNode(AvlTree.Node<K, V> parent,
                        AvlTree.Node<K, V> left, K key, V value,
                        AvlTree.Node<K, V> right, int height) {
            super(parent, left, key, value, right, height);
        }

        @Override
        protected boolean earlyRepairExitAllowed() {
            return !conservativeRepair;
        }

        @Override
        public void rebalanceRepairWithWriteLocks(AvlTree.Node<K, V> current) {
            if (skipRepair) {
                // Keeps the former skip-repair semantics: a second-child publication still
                // updates the publication target's own height without propagating it.
                if (this.left != null && this.right != null) {
                    this.recalculateHeightLocked();
                }
                super.rebalanceRepairWithWriteLocksParentUnlock(current);
                return;
            }
            super.rebalanceRepairWithWriteLocks(current);
        }

        private static void assertStructureMarkedI2(AvlTree.Node<?, ?>... nodes) {
            for (AvlTree.Node<?, ?> node : nodes) {
                if (node.structureIsNotMarkedByCurrentThread()) {
                    throw new AssertionError("I2 violated: child pointers of node " + node.key
                            + " rewritten without structural mark");
                }
            }
        }

        public void setHeightForTest(int height) {
            this.height = height;
        }

        @Override
        protected void publishChildLocked(AvlTree.Node<K, V> inserted, boolean leftSide) {
            assertStructureMarkedI2(this);
            super.publishChildLocked(inserted, leftSide);
            ChildPublishedTestHook hook = childPublishedTestHook;
            if (hook != null) hook.afterChildPublished(inserted);
        }

        @Override
        protected AvlTree.Node<K, V> createChildNode(K key, V value) {
            return new TestNode<>(this, null, key, value, null, 1);
        }

        protected int selectRepairContinuationDirection(
                AvlTree.Node<K, V> current, AvlTree.Node<K, V> next,
                boolean descending, int incoming) {
            int selected = testRepairDirection(current, next, descending, incoming);
            RepairContinuationSelectedTestHook hook = repairContinuationSelectedTestHook;
            if (hook != null) hook.afterContinuationSelected(current, next, selected);
            return selected;
        }

        @Override
        protected void repairContinuationSelected(
                AvlTree.Node<K, V> previousCurrent, AvlTree.Node<K, V> nextCurrent) {
            int selected = testRepairDirection(previousCurrent, nextCurrent, false,
                    TEST_REPAIR_DIRECTION.get());
            TEST_REPAIR_DIRECTION.set(selected);
            RepairContinuationSelectedTestHook hook = repairContinuationSelectedTestHook;
            if (hook != null) hook.afterContinuationSelected(previousCurrent, nextCurrent, selected);
        }

        @Override
        protected LocalRepairResult<K, V> repairLocalIteration(
                AvlTree.Node<K, V> current) {
            LocalRepairResult<K, V> step = super.repairLocalIteration(current);
            LocalRebalanceCompletedTestHook hook = localRebalanceCompletedTestHook;
            if (step.localRebalanceExecuted() && hook != null) {
                hook.afterLocalRebalance(current, step.previousParent(),
                        step.nextToBalance(), TEST_REPAIR_DIRECTION.get());
            }
            return step;
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(
                AvlTree.Node<K, V> current) {
            long previous = ACTIVE_REPAIR_ID.get();
            boolean identify = rotationCompletedTestHook != null;
            if (identify) ACTIVE_REPAIR_ID.set(REPAIR_ID_SEQUENCE.incrementAndGet());
            try {
                super.rebalanceRepairWithWriteLocksImpl(current);
            } finally {
                if (identify) {
                    if (previous == 0L) ACTIVE_REPAIR_ID.remove();
                    else ACTIVE_REPAIR_ID.set(previous);
                }
            }
        }

        /**
         * Helper method to print tree state during rotations in debug mode
         */
        private static <K extends Comparable<K>, V> void debugPrintRotation(String rotationType, AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTreePrinter.KeyStringProvider<K, V> keyStringProvider) {
            if (!DEBUG_ROTATE) {
                return;
            }
            AvlTree.Node<K, V> root = parent;
            while (root.parent instanceof AvlTree.Node<K, V> p && p != p.parent) {
                root = p;
            }
            System.out.println("------------------- " + rotationType + " " + current.key);
            System.out.println(printNodes(root, 9, "", "A", keyStringProvider));
        }


        @Override
        public AvlTree.Node<K, V> rotateLeftLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> right) {
            assertStructureMarkedI2(parent, current, right);
            AvlTree.Node<K, V> result = super.rotateLeftLocked(parent, current, right);
            debugPrintRotation("rotateLeft", parent, current, n -> n.key + "|" + n.height);
            rotateLeftLockedCount.incrementAndGet();
            notifyRotation("LEFT", parent, current, right, null, right, current);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateRightLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> left) {
            assertStructureMarkedI2(parent, current, left);
            AvlTree.Node<K, V> result = super.rotateRightLocked(parent, current, left);
            debugPrintRotation("rotateRight", parent, current, n -> n.key + "|" + n.height);
            rotateRightLockedCount.incrementAndGet();
            notifyRotation("RIGHT", parent, current, left, null, left, current);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateLeftRightLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> left, AvlTree.Node<K, V> leftRight) {
            assertStructureMarkedI2(parent, current, left, leftRight);
            AvlTree.Node<K, V> result = super.rotateLeftRightLocked(parent, current, left, leftRight);
            debugPrintRotation("rotateLeftRight", current, current, n -> n.key + "|" + n.height);
            rotateLeftRightLockedCount.incrementAndGet();
            notifyRotation("LEFT_RIGHT", parent, current, left, leftRight, leftRight, left);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateRightLeftLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> right, AvlTree.Node<K, V> rightLeft) {
            assertStructureMarkedI2(parent, current, right, rightLeft);
            AvlTree.Node<K, V> result = super.rotateRightLeftLocked(parent, current, right, rightLeft);
            debugPrintRotation("rotateRightLeft", parent, current, n -> n.key + "|" + n.height);
            rotateRightLeftLockedCount.incrementAndGet();
            notifyRotation("RIGHT_LEFT", parent, current, right, rightLeft, rightLeft, right);
            return result;
        }
    }

    public static class TestRootSentinel<K extends Comparable<K>, V>
            extends AvlTree.RootSentinel<K, V> {
        public TestRootSentinel() {
            super();
        }

        @Override
        protected boolean earlyRepairExitAllowed() {
            return !conservativeRepair;
        }

        private static void assertStructureMarkedI2(AvlTree.Node<?, ?>... nodes) {
            for (AvlTree.Node<?, ?> node : nodes) {
                if (node.structureIsNotMarkedByCurrentThread()) {
                    throw new AssertionError("I2 violated: child pointers of node " + node.key
                            + " rewritten without structural mark");
                }
            }
        }

        public void setHeightForTest(int height) {
            this.height = height;
        }

        @Override
        protected void publishChildLocked(AvlTree.Node<K, V> inserted, boolean leftSide) {
            assertStructureMarkedI2(this);
            super.publishChildLocked(inserted, leftSide);
            ChildPublishedTestHook hook = childPublishedTestHook;
            if (hook != null) hook.afterChildPublished(inserted);
        }

        @Override
        protected AvlTree.Node<K, V> createChildNode(K key, V value) {
            return new TestNode<>(this, null, key, value, null, 1);
        }

        protected int selectRepairContinuationDirection(
                AvlTree.Node<K, V> current, AvlTree.Node<K, V> next,
                boolean descending, int incoming) {
            int selected = testRepairDirection(current, next, descending, incoming);
            RepairContinuationSelectedTestHook hook = repairContinuationSelectedTestHook;
            if (hook != null) hook.afterContinuationSelected(current, next, selected);
            return selected;
        }

        @Override
        protected void repairContinuationSelected(
                AvlTree.Node<K, V> previousCurrent, AvlTree.Node<K, V> nextCurrent) {
            int selected = testRepairDirection(previousCurrent, nextCurrent, false,
                    TEST_REPAIR_DIRECTION.get());
            TEST_REPAIR_DIRECTION.set(selected);
            RepairContinuationSelectedTestHook hook = repairContinuationSelectedTestHook;
            if (hook != null) hook.afterContinuationSelected(previousCurrent, nextCurrent, selected);
        }

        @Override
        protected LocalRepairResult<K, V> repairLocalIteration(
                AvlTree.Node<K, V> current) {
            LocalRepairResult<K, V> step = super.repairLocalIteration(current);
            LocalRebalanceCompletedTestHook hook = localRebalanceCompletedTestHook;
            if (step.localRebalanceExecuted() && hook != null) {
                hook.afterLocalRebalance(current, step.previousParent(),
                        step.nextToBalance(), TEST_REPAIR_DIRECTION.get());
            }
            return step;
        }

        @Override
        public void rebalanceRepairWithWriteLocks(
                AvlTree.Node<K, V> current) {
            if (skipRepair) {
                super.rebalanceRepairWithWriteLocksParentUnlock(current);
                return;
            }
            super.rebalanceRepairWithWriteLocks(current);
        }

        @Override
        public void rebalanceRepairWithWriteLocksImpl(
                AvlTree.Node<K, V> current) {
            long previous = ACTIVE_REPAIR_ID.get();
            boolean identify = rotationCompletedTestHook != null;
            if (identify) ACTIVE_REPAIR_ID.set(REPAIR_ID_SEQUENCE.incrementAndGet());
            try {
                super.rebalanceRepairWithWriteLocksImpl(current);
            } finally {
                if (identify) {
                    if (previous == 0L) ACTIVE_REPAIR_ID.remove();
                    else ACTIVE_REPAIR_ID.set(previous);
                }
            }
        }

        @Override
        public AvlTree.Node<K, V> rotateLeftLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> right) {
            assertStructureMarkedI2(parent, current, right);
            AvlTree.Node<K, V> result = super.rotateLeftLocked(parent, current, right);
            rotateLeftLockedCount.incrementAndGet();
            notifyRotation("LEFT", parent, current, right, null, right, current);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateRightLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> left) {
            assertStructureMarkedI2(parent, current, left);
            AvlTree.Node<K, V> result = super.rotateRightLocked(parent, current, left);
            rotateRightLockedCount.incrementAndGet();
            notifyRotation("RIGHT", parent, current, left, null, left, current);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateLeftRightLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> left, AvlTree.Node<K, V> leftRight) {
            assertStructureMarkedI2(parent, current, left, leftRight);
            AvlTree.Node<K, V> result = super.rotateLeftRightLocked(parent, current, left, leftRight);
            rotateLeftRightLockedCount.incrementAndGet();
            notifyRotation("LEFT_RIGHT", parent, current, left, leftRight, leftRight, left);
            return result;
        }

        @Override
        public AvlTree.Node<K, V> rotateRightLeftLocked(AvlTree.Node<K, V> parent, AvlTree.Node<K, V> current, AvlTree.Node<K, V> right, AvlTree.Node<K, V> rightLeft) {
            assertStructureMarkedI2(parent, current, right, rightLeft);
            AvlTree.Node<K, V> result = super.rotateRightLeftLocked(parent, current, right, rightLeft);
            rotateRightLeftLockedCount.incrementAndGet();
            notifyRotation("RIGHT_LEFT", parent, current, right, rightLeft, rightLeft, right);
            return result;
        }
    }


    public static class TestMap<K extends Comparable<K>, V>
            extends AvlMap<K, V> {
        public TestMap() {
            this(new TestRootSentinel<>());
        }

        protected TestMap(AvlTree.RootSentinel<K, V> rootSentinel) {
            super(rootSentinel);
        }

        // Test helper: expose internal root node for testing/traversal
        public AvlTree.Node<K, V> getInternalRootForTest() {
            return super.getRoot();
        }

        // Starts the production repair path for an internal test node.
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static <K extends Comparable<K>, V> void repairNodeForTest(AvlTree.AbstractNode<K, V> node) {
            if (node == null) return;
            if (node instanceof AvlTree.Node n) {

                if (n.parent instanceof AvlTree.Node p) {
                    // Start repair through the node's current parent, matching production repair entry semantics.
                    p.rebalanceRepairWithWriteLocks(n);
                    return;
                }

                if (n.parent == null) {
                    throw new IllegalArgumentException(
                            "Expected AvlTree.Node, got node.parent null");
                }

                throw new IllegalArgumentException(
                        "Expected AvlTree.Node, got node.parent "
                                + n.parent.getClass().getName());

            }

            throw new IllegalArgumentException(
                    "Expected AvlTree.Node, got "
                            + node.getClass().getName());

        }
    }

    public static class TestSet<K extends Comparable<K>>
            extends AvlSet<K> {
        public TestSet() {
            super(new TestRootSentinel<>());
        }
    }
}
