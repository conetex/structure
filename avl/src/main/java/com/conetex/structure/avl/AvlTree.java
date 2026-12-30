package com.conetex.structure.avl;

/**
 * Concurrent AVL tree with stable node identities and optimistic insertion.
 *
 * <p>Insert traverses optimistically, performs one short structurally owned publication commit
 * at an empty edge, and then leaves the insert phase and enters repair. Repair is shared
 * convergence, not the private upward unwind of the insertion that invoked it.</p>
 *
 * <p>A repair invocation may adopt an inconsistency exposed by another publication or rotation,
 * retry the same node, ascend, or descend into an invalid rotation input. Local height equality,
 * local balance, or one completed rotation is not by itself a termination proof.</p>
 *
 * <p>Active repair has priority over optimistic traversal: an invalidated insert snapshot retries
 * or recovers. The narrow insert-side exception is the atomic publication commit that creates the
 * fresh node and therefore the repair obligation.</p>
 *
 * <p>See {@code architecture.md}, {@code locking-at-insert-path.md},
 * {@code locking-protocol.md}, {@code repair-convergence.md}, and {@code known-issues.md}.</p>
 */
public final class AvlTree {

    private static final System.Logger LOGGER = System.getLogger(AvlTree.class.getName());

    private AvlTree() {
    }

    public interface ValueFactory<V> {
        V create();
    }

    public interface ValueUpdate<V> {
        V update(V existingValue);
    }

    public interface Entry<K extends Comparable<K>, V> {

        K key();

        V value();

    }

    public static class MapNode<K extends Comparable<K>, V> extends Node<K, V> {

        public MapNode(Node<K, V> parent, Node<K, V> left, K key, V value, Node<K, V> right, int height) {
            super(parent, left, key, value, right, height);
        }

    }

    public static class MapLeafNode<K extends Comparable<K>, V> extends Node<K, V> {

        public MapLeafNode(Node<K, V> parent, K key, V value) {
            super(parent, null, key, value, null, 1);
        }

    }

    public static class Node<K extends Comparable<K>, V> extends AbstractNode<K, V> {

        private static final System.Logger LOGGER = System.getLogger(Node.class.getName());

        private static final String NOT_LOCKED_MESSAGE = "not locked";

        /*
         * Independent value and structure domains:
         * - nodeValueLock serializes exactly-once atomic value updates;
         * - this monitor coordinates repair admission and ownership-state changes;
         * - writeOwnerThread represents non-reentrant structure ownership beyond monitor exit;
         * - stable ownership leaves structureVersion unchanged;
         * - structureVersion parity is the complete structural-marking state.
         */

        // The volatile reference safely publishes a stable intrinsic monitor; the object is used as a lock.
        @SuppressWarnings("java:S3077")
        private volatile Object nodeValueLock;

        /**
         * Current non-reentrant structure-lock owner thread, if any.
         */
        // Thread is an identity token; volatile provides visibility for the ownership protocol.
        @SuppressWarnings("java:S3077")
        private volatile Thread writeOwnerThread;

        /**
         * Optimistic snapshots expect an even value. Structurally marked mutation periods are
         * represented by odd values. Value updates use {@link #nodeValueLock} independently and
         * never change this version. An even value validates topology stability only; it does not
         * prove AVL balance, height consistency, or completion of repair responsibility.
         *
         * <p>Invariant I2: the version is odd exactly while child pointers of this node are
         * written (publication, rotation) or its {@link #rangeShrinkGeneration} is raised.
         * Height and parent writes need no marking. Plain stable ownership never changes it.</p>
         */
        @SuppressWarnings("java:S3078") // Incremented only by the exclusive structure-lock owner.
        public volatile long structureVersion;

        @SuppressWarnings({"java:S1845", "java:S3078"})
        // Public compatibility field; written only by the structure-lock owner.
        public volatile int height;

        @SuppressWarnings({"java:S3077", "java:S1845"})
        // Volatile publication; public compatibility field, left() is the accessor.
        public volatile Node<K, V> left;

        @SuppressWarnings({"java:S3077", "java:S1845"})
        // Volatile publication; public compatibility field, right() is the accessor.
        public volatile Node<K, V> right;

        @SuppressWarnings("java:S3077")
        public volatile AbstractNode<K, V> parent;

        public Node<K, V> getParent() {
            if (this.parent instanceof RootSentinel) {
                return null;
            }
            if (this.parent instanceof Node<K, V> re) {
                return re;
            }
            return null;
        }

        @SuppressWarnings("java:S3077")
        public volatile Node<K, V> removedLeft;

        @SuppressWarnings("java:S3077")
        public volatile Node<K, V> removedRight;

        /**
         * Changes whenever a completed structural operation shrinks this node's accepted key range,
         * invalidating optimistic recovery anchors that assumed the previous range. Rotations are the
         * increment source and is also incremented for nodes on a successor transplant's old left
         * spine. This is traversal recovery metadata, not repair state.
         */
        @SuppressWarnings("java:S3078") // Incremented only while holding this node's exclusive structure lock.
        public volatile int rangeShrinkGeneration = Integer.MIN_VALUE;

        boolean optimisticSearch(int firstCmp, K keyToFind, int cmp, AbstractTree.OptimisticInsertTraversalState<K, V> state) {
            int insertRetryCount = 0;

            retryInsertAtRoot:
            while (true) {
                // The start node itself is never a search result: traversal always begins at one of
                // its children. A recovered anchor equal to the start node therefore restarts here.
                if (!state.resume || state.current == this) {
                    if (this.parent == null) {
                        // A detached start node has no live subtree; retrying would never converge.
                        throw new IllegalStateException("detached node cannot be a search start");
                    }
                    long rootVersion = AbstractTree.structureVersionOf(this);
                    if ((rootVersion & 1L) != 0L) {
                        AbstractTree.retryRootBusy(++insertRetryCount);
                        continue;
                    }

                    // The root sentinel stores the tree root as its right child, independent of
                    // firstCmp. An extreme-descendant search (keyToFind == null) from a regular node
                    // prefers the firstCmp side and falls back to the opposite child if that side is empty.
                    boolean startIsSentinel = this instanceof AvlTree.RootSentinel<K, V>;
                    boolean firstLeft = !startIsSentinel && firstCmp < 0;
                    Node<K, V> first = firstLeft ? this.left : this.right;
                    if (first == null && keyToFind == null && !startIsSentinel) {
                        firstLeft = !firstLeft;
                        first = firstLeft ? this.left : this.right;
                    }
                    int startRangeShrinkGeneration = this.rangeShrinkGeneration;
                    state.current = first;
                    state.expectedCurrentRangeShrinkGeneration =
                            first == null ? 0 : first.rangeShrinkGeneration;
                    if (AbstractTree.structureVersionOf(this) != rootVersion) {
                        AbstractTree.retryEdgeChanged(++insertRetryCount);
                        continue;
                    }

                    if (state.current == null) {
                        state.rootVersion = rootVersion;
                        return false;
                    }

                    state.expectedParent = this;
                    state.expectedParentVersion = rootVersion;
                    state.expectedParentRangeShrinkGeneration = startRangeShrinkGeneration;
                    state.expectedLeft = firstLeft;
                    state.expectedGrandParent = null;
                    state.expectedGrandParentRangeShrinkGeneration = 0;
                    state.expectedGreatGrandParent = null;
                    state.expectedGreatGrandParentRangeShrinkGeneration = 0;
                }
                state.resume = false;
                while (true) {
                    if (state.current == this) {
                        // A recovery anchor reached the start node; restart from its children.
                        continue retryInsertAtRoot;
                    }
                    long currentVersion = state.current.structureVersion;
                    if ((currentVersion & 1L) != 0L) {
                        AbstractTree.retryNodeBusy(++insertRetryCount);
                        continue;
                    }

                    int currentRangeShrinkGeneration = state.current.rangeShrinkGeneration;

                    if (AbstractTree.structureVersionOf(state.expectedParent) != state.expectedParentVersion) {
                        AbstractTree.retryEdgeChanged(++insertRetryCount);
                        AbstractTree.OptimisticTraversalAnchor<K, V> anchor = AbstractTree.findRecoveryAnchor(
                                state.current, state.expectedCurrentRangeShrinkGeneration,
                                state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration);
                        if (anchor == null) {
                            continue retryInsertAtRoot;
                        }
                        state.current = anchor.current;
                        state.applyRecoveredAnchor(anchor);
                        continue;
                    }

                    if (AbstractTree.isNotExpectedChild(state.expectedParent, state.current, state.expectedLeft)) {
                        AbstractTree.retryEdgeChanged(++insertRetryCount);
                        AbstractTree.OptimisticTraversalAnchor<K, V> anchor = AbstractTree.findRecoveryAnchor(
                                state.current, state.expectedCurrentRangeShrinkGeneration,
                                state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration);
                        if (anchor == null) {
                            continue retryInsertAtRoot;
                        }
                        state.current = anchor.current;
                        state.applyRecoveredAnchor(anchor);
                        continue;
                    }

                    if (keyToFind != null) {
                        cmp = keyToFind.compareTo(state.current.key);
                    }
                    Node<K, V> selectedChild = null;
                    if (cmp < 0) {
                        selectedChild = state.current.left;
                    } else if (cmp > 0) {
                        selectedChild = state.current.right;
                    }
                    int childRangeShrinkGeneration =
                            selectedChild == null ? 0 : selectedChild.rangeShrinkGeneration;

                    // cmp and selectedChild came from an optimistic snapshot of state.current;
                    // this version recheck closes the race before acting on that snapshot.
                    if (state.current.structureVersion != currentVersion) {
                        AbstractTree.retryEdgeChanged(++insertRetryCount);
                        if (state.current.rangeShrinkGeneration == state.expectedCurrentRangeShrinkGeneration) {
                            continue;
                        }
                        AbstractTree.OptimisticTraversalAnchor<K, V> anchor = AbstractTree.findRecoveryAnchor(
                                state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration,
                                null, 0);
                        if (anchor == null) {
                            continue retryInsertAtRoot;
                        }
                        state.current = anchor.current;
                        state.applyRecoveredAnchor(anchor);
                        continue;
                    }

                    if (AbstractTree.structureVersionOf(state.expectedParent) != state.expectedParentVersion) {
                        AbstractTree.retryEdgeChanged(++insertRetryCount);
                        AbstractTree.OptimisticTraversalAnchor<K, V> anchor = AbstractTree.findRecoveryAnchor(
                                state.current, state.expectedCurrentRangeShrinkGeneration,
                                state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration);
                        if (anchor == null) {
                            continue retryInsertAtRoot;
                        }
                        state.current = anchor.current;
                        state.applyRecoveredAnchor(anchor);
                        continue;
                    }

                    if (
                            cmp == 0 // found key
                                    || (keyToFind == null && selectedChild == null) // found smallest/largest
                    ) {
                        state.currentVersion = currentVersion;
                        return true;
                    }

                    if (selectedChild != null) {
                        state.descendToChild(
                                selectedChild,
                                currentVersion,
                                currentRangeShrinkGeneration,
                                cmp < 0,
                                childRangeShrinkGeneration);
                        continue;
                    }

                    state.currentVersion = currentVersion;
                    state.cmp = cmp;
                    return false;
                }
            }
        }

        /**
         * Publishes an already constructed leaf on the selected empty child edge.
         * Caller holds structurally marked ownership of this node and has validated the edge.
         * Does not acquire/release locks or propagate heights.
         */
        protected void publishChildLocked(Node<K, V> inserted, boolean leftSide) {
            if (leftSide) {
                this.left = inserted;
            } else {
                this.right = inserted;
            }
        }

        /**
         * Cuts {@code childToExtract} (a direct child of this node with at most one child) out of
         * its position by transplanting its only child, if any.
         *
         * <p>Caller holds marked structure ownership of this node and of {@code childToExtract}.
         * If {@code nodeToBeReplacedByExtracted} is non-null (replace mode), the caller
         * additionally holds stable ownership of that node and of its parent; both are marked here
         * while the extracted node takes over the replaced node's position, subtrees and stored
         * height. The replaced node is fully detached afterward. The direct-neighbor case (the
         * extracted node is a direct child of the replaced node) is handled by the caller, so this
         * node is never {@code nodeToBeReplacedByExtracted}.</p>
         */
        protected void extractExtremeChildLocked(Node<K, V> nodeToBeReplacedByExtracted, Node<K, V> childToExtract) {
            extractExtremeChildLocked(nodeToBeReplacedByExtracted, childToExtract, false);
        }

        // In deep replacement mode the caller retains target marks until spine invalidation ends.
        private void extractExtremeChildLocked(Node<K, V> nodeToBeReplacedByExtracted,
                                               Node<K, V> childToExtract, boolean targetAlreadyMarked) {
            boolean extractLeft = childToExtract == this.left;
            Node<K, V> replacingChild;
            if (childToExtract.left == null) {
                replacingChild = childToExtract.right;
            } else {
                if (childToExtract.right != null) {
                    throw new IllegalStateException("left and right are BOTH not null");
                }
                replacingChild = childToExtract.left;
            }

            // Cut childToExtract from this node; its only child takes over the edge.
            if (replacingChild == null) {
                if (extractLeft) {
                    this.removedLeft = this.left;
                    this.left = null;
                } else {
                    this.removedRight = this.right;
                    this.right = null;
                }
            } else {
                replacingChild.lockStructureStable();
                try {
                    replacingChild.lockedMarkStructureOn();
                    try {
                        if (extractLeft) {
                            this.removedLeft = this.left;
                            this.left = replacingChild;
                        } else {
                            this.removedRight = this.right;
                            this.right = replacingChild;
                        }
                        replacingChild.parent = this;
                    } finally {
                        replacingChild.lockedMarkStructureOff();
                    }
                } finally {
                    replacingChild.unlockStructure();
                }
            }
            childToExtract.left = null;
            childToExtract.right = null;

            if (nodeToBeReplacedByExtracted == null) {
                childToExtract.parent = null;
                return;
            }

            // Replace mode: childToExtract takes over the position of nodeToBeReplacedByExtracted.
            Node<K, V> targetParent = (Node<K, V>) nodeToBeReplacedByExtracted.parent;
            if (!targetAlreadyMarked) {
                targetParent.lockedMarkStructureOn();
                nodeToBeReplacedByExtracted.lockedMarkStructureOn();
            }
            try {
                Node<K, V> targetLeft = nodeToBeReplacedByExtracted.left;
                Node<K, V> targetRight = nodeToBeReplacedByExtracted.right;
                childToExtract.left = targetLeft;
                if (targetLeft != null) {
                    targetLeft.parent = childToExtract;
                }
                childToExtract.right = targetRight;
                if (targetRight != null) {
                    targetRight.parent = childToExtract;
                }
                if (targetParent.left == nodeToBeReplacedByExtracted) {
                    targetParent.left = childToExtract;
                } else {
                    targetParent.right = childToExtract;
                }
                childToExtract.parent = targetParent;
                childToExtract.height = nodeToBeReplacedByExtracted.height;

                nodeToBeReplacedByExtracted.left = null;
                nodeToBeReplacedByExtracted.right = null;
                nodeToBeReplacedByExtracted.parent = null;

                // The bound of this node's accepted range moved from the target key to the
                // extracted key.
                this.lockedIncrementRangeShrinkGeneration();
            } finally {
                if (!targetAlreadyMarked) {
                    nodeToBeReplacedByExtracted.lockedMarkStructureOff();
                    targetParent.lockedMarkStructureOff();
                }
            }
        }

        public int height() {
            return height;
        }

        @Override
        public AbstractNode<K, V> right() {
            return this.right;
        }

        @Override
        public AbstractNode<K, V> left() {
            return this.left;
        }

        public int recursiveSize() {
            if (this.left == null) {
                if (this.right == null) {
                    return 1;
                }
                return this.right.recursiveSize() + 1;
            }
            if (this.right == null) {
                return this.left.recursiveSize() + 1;
            }
            return this.left.recursiveSize() + this.right.recursiveSize() + 1;
        }

        /**
         * Waits until the current thread can acquire non-reentrant exclusive structure ownership.
         *
         * <p>Acquisition waits for any current structure owner. If {@code markStructure} is true,
         * acquisition immediately starts a structural mutation window by incrementing
         * {@link #structureVersion} from even to odd. Otherwise, the ownership stabilizes the node
         * for inspection and height repair without invalidating optimistic traversal.</p>
         *
         * <p>Interruption does not abort acquisition. Interrupt status is restored after ownership
         * has been obtained.</p>
         *
         * @param markStructure whether acquisition immediately starts a structural mutation window
         * @throws IllegalMonitorStateException if the current thread already owns this structure lock
         */
        @SuppressWarnings("java:S2142") // Interrupt status is restored after acquisition (see below).
        private void waitForWriteLock(boolean markStructure) {
            Thread current = Thread.currentThread();
            boolean interrupted = false;
            synchronized (this) {

                if (this.writeOwnerThread == current) {
                    throw new IllegalMonitorStateException(
                            "current thread already owns the structure lock");
                }
                while (this.writeOwnerThread != null) {
                    try {
                        this.wait();
                    } catch (InterruptedException e) {
                        interrupted = true;
                    }
                }

                this.writeOwnerThread = current;
                if (markStructure) {
                    this.structureVersion++;
                }
            }
            if (interrupted) {
                current.interrupt();
            }
        }

        /**
         * Tests whether the current thread owns this node's structure lock.
         *
         * <p>This is an ownership query, not a general locked-state query: it returns {@code false}
         * when another thread owns the structure lock.</p>
         *
         * @return {@code true} if the current thread is the structure owner
         */
        public boolean isStructureLockedByCurrentThread() {
            return this.writeOwnerThread == Thread.currentThread();
        }

        /**
         * Tests whether the current thread owns this node's structure lock and has an active
         * structural mutation mark (odd {@link #structureVersion}). Used to verify invariant I2.
         */
        public boolean structureIsNotMarkedByCurrentThread() {
            return this.writeOwnerThread != Thread.currentThread()
                    || (this.structureVersion & 1L) == 0L;
        }

        /**
         * Acquires non-reentrant exclusive structure ownership and immediately marks mutation.
         *
         * <p>Acquisition starts an odd {@link #structureVersion} period. Release returns the
         * version to even. Other structure owners are excluded. Value updates on
         * {@link #nodeValueLock} may overlap this ownership. Interruption does not cancel
         * acquisition.</p>
         */
        public void tLockStructureWrite() {
            this.waitForWriteLock(true);
        }

        /**
         * Acquires non-reentrant exclusive structure ownership without marking a mutation.
         *
         * <p>This stabilizes links and height metadata for repair inspection while leaving
         * {@link #structureVersion} unchanged. Before changing topology, the owner must call
         * {@link #lockedMarkStructureOn()}.</p>
         */
        private void lockStructureStable() {
            this.waitForWriteLock(false);
        }

        /**
         * Promotes stable structure ownership to a structurally marked mutation window.
         *
         * <p>The caller must own the structure lock and marking must currently be inactive.
         * Incrementing {@link #structureVersion} publishes an odd version so optimistic traversals
         * reject the mutation window.</p>
         */
        private void lockedMarkStructureOn() {
            if (this.writeOwnerThread != Thread.currentThread()) {
                throw new IllegalMonitorStateException(
                        "current thread does not own the structure lock");
            }
            if ((this.structureVersion & 1L) != 0L) {
                throw new IllegalStateException(
                        "structure mutation is already marked");
            }
            this.structureVersion++;
        }

        /**
         * Ends a structural mutation window while retaining stable structure ownership.
         *
         * <p>The caller must own the structure lock and marking must be active. Incrementing
         * {@link #structureVersion} restores even parity while stable ownership remains held.
         * No separate marking flag exists.</p>
         */
        private void lockedMarkStructureOff() {
            if (this.writeOwnerThread != Thread.currentThread()) {
                throw new IllegalMonitorStateException(
                        "current thread does not own the structure lock");
            }
            if ((this.structureVersion & 1L) == 0L) {
                throw new IllegalStateException(
                        "structure mutation is not marked");
            }
            this.structureVersion++;
        }

        /**
         * Invalidates optimistic traversal anchors whose accepted key range shrinks.
         */
        private void lockedIncrementRangeShrinkGeneration() {
            if (this.writeOwnerThread != Thread.currentThread()) {
                throw new IllegalMonitorStateException(
                        "current thread does not own the structure lock");
            }
            if ((this.structureVersion & 1L) == 0L) {
                throw new IllegalStateException(
                        "range-shrink invalidation requires an I2 structure mark");
            }
            this.rangeShrinkGeneration++;
        }

        /**
         * Releases the current thread's exclusive structure ownership.
         *
         * <p>If {@link #structureVersion} is odd, release increments it to restore even parity
         * before clearing ownership and waking waiters. No separate marking flag is maintained.</p>
         *
         * @throws IllegalMonitorStateException if the current thread is not the structure owner
         */
        public void unlockStructure() {
            synchronized (this) {
                if (this.writeOwnerThread != Thread.currentThread()) {
                    throw new IllegalMonitorStateException("current thread does not own the structure lock");
                }
                if ((this.structureVersion & 1L) != 0L) {
                    this.structureVersion++;
                }
                this.writeOwnerThread = null;
                this.notifyAll();
            }
        }

        /**
         * Returns the lazily initialized monitor that serializes atomic updates of this node's
         * value. The volatile fast path avoids the node monitor after initialization; the first
         * initializer uses the node monitor to publish one stable lock identity.
         *
         * <p>This short first-use synchronization is the documented KI-AVL-002 exception to strict
         * value/structure separation. The user callback never executes under this monitor.</p>
         */
        private Object valueUpdateLock() {
            Object lock = this.nodeValueLock;
            if (lock != null) {
                return lock;
            }
            synchronized (this) {
                lock = this.nodeValueLock;
                if (lock == null) {
                    lock = new Object();
                    this.nodeValueLock = lock;
                }
                return lock;
            }
        }

        /**
         * Applies one exactly-once read-modify-write update to this node's value.
         */
        private void updateValue(ValueUpdate<V> valueUpdate) {
            synchronized (this.valueUpdateLock()) {
                this.value = valueUpdate.update(this.value);
            }
        }

        private static int heightOf(Node<?, ?> node) {
            return node == null ? 0 : node.height;
        }

        private static boolean hasOutstandingRepair(Node<?, ?> node) {
            int leftHeight = heightOf(node.left);
            int rightHeight = heightOf(node.right);
            int actualHeight = Math.max(leftHeight, rightHeight) + 1;
            int balance = leftHeight - rightHeight;
            return actualHeight != node.height || balance > 1 || balance < -1;
        }

        private static void retryBackoff(int retryCount) {
            if ((retryCount & 63) == 0) {
                Thread.yield();
            } else {
                Thread.onSpinWait();
            }
        }

        public void recalculateHeightLocked() {
            this.height = Math.max(heightOf(this.left), heightOf(this.right)) + 1;
        }

        protected Node(Node<K, V> parent, Node<K, V> left, K key, V value, Node<K, V> right, int height) {
            super(key, value);
            this.parent = parent;
            this.left = left;
            if (left != null) {
                left.parent = this;
            }
            this.right = right;
            if (right != null) {
                right.parent = this;
            }
            this.height = height;
        }

        static <K extends Comparable<K>, V> Node<K, V> create(Node<K, V> parent, K keyToInsert, ValueFactory<V> valueFactory) {
            return parent.createChildNode(keyToInsert, valueFactory.create());
        }

        /**
         * Constructs an unattached leaf whose parent is this node.
         * The caller publishes the returned node under its existing lock protocol.
         * Overrides must preserve parent, key, value, null children and height 1.
         * The value factory has already been evaluated exactly once by create().
         */
        protected Node<K, V> createChildNode(K key, V value) {
            return new Node<>(this, null, key, value, null, 1);
        }

        /**
         * Crosses the publication-to-repair phase boundary.
         *
         * <p>The fresh node was unreachable before publication and cannot already be blocked by
         * another insert. This wrapper releases publication ownership retained on the parent and
         * starts shared convergence at the fresh node. Repair may later adopt obligations caused by
         * other concurrent operations.</p>
         */
        public void rebalanceRepairWithWriteLocks(Node<K, V> current) {
            // TODO visibility cleanup:
            // public only for cross-module test instrumentation;
            // replace with a narrower supported access design.
            // Publication path: the fresh leaf is trivially consistent, so repair starts at the
            // parent whose structure lock this thread still holds. Otherwise start at the given node.
            Node<K, V> start = current;
            if (current.parent instanceof Node<K, V> parentNode
                    && parentNode.isStructureLockedByCurrentThread()) {
                start = parentNode;
            }
            rebalanceRepairWithWriteLocksParentUnlock(current);
            rebalanceRepairWithWriteLocksImpl(start);
        }

        protected void rebalanceRepairWithWriteLocksParentUnlock(Node<K, V> current) {
            if (current.parent instanceof Node<K, V> parentNode) {
                if (parentNode.isStructureLockedByCurrentThread()) {
                    parentNode.unlockStructure();
                }
            }
        }

        /**
         * Converges the live tree toward valid AVL state after publication.
         *
         * <p>Loop invariant: {@code current} identifies a live repair obligation. Each iteration
         * must discharge that obligation or transfer it by ascending, retrying the same node, or
         * descending into an invalid rotation input. The obligation need not originate from the
         * insertion that started this invocation.</p>
         *
         * <p>Repair stops when the cursor moves above the root sentinel or continuation selection
         * returns no target. Local height equality or balance is sufficient only together with the
         * run conditions: the run has already changed something, the previous iteration ascended
         * to this node, and no obligation was deferred (descent to an invalid rotation input, or
         * retry after a rotation). A deferred obligation forces the run to continue to the root.</p>
         */
        public void rebalanceRepairWithWriteLocksImpl(Node<K, V> current) {
            boolean earlyExit = earlyRepairExitAllowed();
            boolean changed = false;
            boolean ascended = false;
            boolean deferred = false;
            int guard = 0;
            while (current != null && !current.isOverRoot()) {
                if (guard > 100_000) {
                    LOGGER.log(System.Logger.Level.WARNING,
                            "AVL repair did not converge for key " + current.key);
                }
                if (++guard > 1_000_000) {
                    throw new IllegalStateException("AVL repair did not converge for key " + current.key);
                }
                Node<K, V> previousRepairTarget = current;
                LocalRepairResult<K, V> result = repairLocalIteration(current);
                Node<K, V> next = result.nextToBalance();
                if (earlyExit) {
                    deferred |= result.obligationDeferred();
                    if (deferred) {
                        if (next == null) {
                            next = result.previousParent();
                        }
                    } else if (result.consistentUnchanged() && changed && ascended) {
                        next = null;
                    }
                }
                changed |= !result.consistentUnchanged();
                ascended = next != null && next == result.previousParent();
                current = next;
                repairContinuationSelected(previousRepairTarget, current);
            }
        }

        /**
         * Test extension point invoked after continuation selection and lock release.
         */
        protected void repairContinuationSelected(
                Node<K, V> previousRepairTarget, Node<K, V> nextRepairTarget) {
            // production no-op
        }

        /**
         * Result after all iteration locks are released. The first component is a repair-responsibility
         * target: null completes, the same node retries, a descendant adopts invalid-input work,
         * and a parent continues convergence upward. {@code consistentUnchanged} reports that the
         * iteration found the node consistent and wrote nothing; {@code obligationDeferred}
         * reports a duty postponed by descending or by retrying after a rotation.
         */
        protected record LocalRepairResult<A extends Comparable<A>, B>(
                Node<A, B> nextToBalance, Node<A, B> previousParent,
                boolean localRebalanceExecuted,
                boolean consistentUnchanged, boolean obligationDeferred) {
        }

        /**
         * Test extension point: {@code false} disables early repair termination.
         */
        protected boolean earlyRepairExitAllowed() {
            return true;
        }

        /**
         * Executes one repair iteration, retrying acquisition when the live relation changes.
         * Returns after ownership and monitors are released; the target identifies where the
         * outstanding repair obligation continues.
         */
        protected LocalRepairResult<K, V> repairLocalIteration(
                Node<K, V> current) {
            while (true) {
                AbstractNode<K, V> observedParent = current.parent;
                if (observedParent == null) {
                    // A concurrent extreme-descendant deletion may retire this repair cursor
                    // between iterations. That unlinker starts its own repair at this node's
                    // former parent, taking over the live subtree's height/balance obligation.
                    // The retired cursor has no live parent edge to follow, so this run ends here.
                    return new LocalRepairResult<>(null, null, false, false, false);
                }
                if (!(observedParent instanceof Node<?, ?>)) {
                    throw new IllegalStateException("repair cursor has a non-AVL parent: " + current.key);
                }
                Node<K, V> parentNode = (Node<K, V>) observedParent;
                LocalRepairResult<K, V> result = repairLocalIterationWithParentMonitor(current, parentNode);
                if (result != null) {
                    return result;
                }
            }
        }

        /**
         * Executes one repair attempt while holding {@code parent}'s intrinsic monitor.
         *
         * @return the completed iteration result, or {@code null} when the live relation changed
         * and the caller must derive a new parent and retry
         */
        private static <A extends Comparable<A>, B> LocalRepairResult<A, B> repairLocalIterationWithParentMonitor(
                Node<A, B> current, final Node<A, B> parentNode) {
            synchronized (parentNode) {
                assert Thread.holdsLock(parentNode);
                if (!parentNode.isStructureLockedByCurrentThread()) {
                    parentNode.lockStructureStable();
                }
                try {
                    if (current.parent != parentNode || isNoDirectChild(parentNode, current)) {
                        return null;
                    }
                    return repairLocalIterationWithParentAndCurrentMonitors(current, parentNode);
                } finally {
                    parentNode.unlockStructure();
                }
            }
        }

        /**
         * Executes the repair body while holding both {@code parent}'s and {@code current}'s
         * intrinsic monitors. Explicit stable structure ownership and structural marking
         * remain governed by the node's logical structure-ownership protocol.
         *
         * @return the completed iteration result, or {@code null} when the live relation changed
         * and the caller must retry
         */
        private static <A extends Comparable<A>, B> LocalRepairResult<A, B> repairLocalIterationWithParentAndCurrentMonitors(
                final Node<A, B> current, Node<A, B> parent) {
            assert Thread.holdsLock(parent);
            Node<A, B> currentNode = current;
            synchronized (currentNode) {
                assert Thread.holdsLock(currentNode);
                current.lockStructureStable();
                try {
                    if (current.parent != parent || isNoDirectChild(parent, current)) {
                        LOGGER.log(System.Logger.Level.WARNING,
                                "this can not happen since parent is locked - but looks like it can");
                        return null;
                    }
                    int computedCurrentHeight = Math.max(heightOf(current.left), heightOf(current.right)) + 1;
                    int computedCurrentBalance = heightOf(current.left) - heightOf(current.right);
                    // This skips local rebalance only. Returning the parent transfers the
                    // outstanding repair obligation upward; it does not terminate repair globally.
                    if (computedCurrentHeight < 3 ||
                            (
                                    computedCurrentHeight == current.height
                                            && !(computedCurrentBalance > 1 || computedCurrentBalance < -1)
                            )
                    ) {
                        boolean unchanged = computedCurrentHeight == current.height;
                        if (!unchanged) {
                            current.recalculateHeightLocked();
                        }
                        return new LocalRepairResult<>(parent, parent, false, unchanged, false);
                    }
                    Node<A, B> invalidRotationInput = lockChildrenAndRebalance(parent, current);
                    Node<A, B> nextRepairTarget;
                    if (invalidRotationInput != null) {
                        // Invalid rotation input: transfer responsibility downward and repair it first.
                        nextRepairTarget = invalidRotationInput;
                    } else if (hasOutstandingRepair(current)) {
                        nextRepairTarget = current;
                    } else {
                        Node<A, B> liveParentAfterLocalRepair = (Node<A, B>) current.parent;
                        if (hasOutstandingRepair(liveParentAfterLocalRepair)) {
                            nextRepairTarget = liveParentAfterLocalRepair;
                        } else if (liveParentAfterLocalRepair == parent) {
                            nextRepairTarget = null;
                        } else if (hasOutstandingRepair(parent)) {
                            nextRepairTarget = parent;
                        } else {
                            nextRepairTarget = null;
                        }
                    }
                    boolean rotated = current.parent != parent;
                    boolean obligationDeferred = invalidRotationInput != null
                            || (rotated && nextRepairTarget == current);
                    return new LocalRepairResult<>(nextRepairTarget,
                            parent, true, false, obligationDeferred);
                } finally {
                    current.unlockStructure();
                }
            }
        }

        /**
         * Local snapshot rebalance entry.
         * Preconditions: the caller owns the structure locks of {@code parent} and {@code current}.
         * Acquires direct-child locks for non-null {@code left}/{@code right}, delegates balance
         * decisions to the five-argument overload, and releases only child locks acquired here.
         * Ownership of {@code parent}/{@code current} locks remains with the caller.
         */
        private static <K extends Comparable<K>, V> Node<K, V> lockChildrenAndRebalance(Node<K, V> parent, Node<K, V> current) {

            Node<K, V> left = current.left;
            Node<K, V> right = current.right;

            if (left == null) {
                if (right == null) {
                    current.recalculateHeightLocked();
                    return null;
                } else {
                    synchronized (right) {
                        right.lockStructureStable();
                        try {
                            return rebalanceWithLockedChildren(parent, current, null, right);
                        } finally {
                            right.unlockStructure();
                        }
                    }
                }
            } else {
                synchronized (left) {
                    left.lockStructureStable();
                    if (right == null) {
                        try {
                            return rebalanceWithLockedChildren(parent, current, left, null);
                        } finally {
                            left.unlockStructure();
                        }
                    } else {
                        synchronized (right) {
                            right.lockStructureStable();
                            try {
                                return rebalanceWithLockedChildren(parent, current, left, right);
                            } finally {
                                right.unlockStructure();
                                left.unlockStructure();
                            }
                        }
                    }
                }
            }
        }

        /**
         * Local rebalance decision with pre-locked neighborhood.
         * Expected structure-locked inputs: {@code parent}, {@code current}, and each non-null supplied
         * direct child ({@code left}, {@code right}).
         * Chooses and invokes local rebalance action without acquiring or releasing
         * {@code parent}/{@code current}/{@code left}/{@code right} locks.
         * Descendant locks required by heavy rebalance helpers are handled in those helpers.
         */
        private static <K extends Comparable<K>, V> Node<K, V> rebalanceWithLockedChildren(
                Node<K, V> parent, Node<K, V> current,
                Node<K, V> left, Node<K, V> right) {
            int leftHeight = heightOf(left);
            int rightHeight = heightOf(right);
            int balance = leftHeight - rightHeight;

            if (balance > 1) {
                int ll = heightOf(left.left);
                int lr = heightOf(left.right);
                if (ll - lr > 1 || ll - lr < -1
                        || Math.max(ll, lr) + 1 != left.height
                ) {
                    // Concurrent work can leave the heavy child temporarily invalid. Rotating
                    // through it is undefined; transfer repair responsibility downward first.
                    return left;
                }
                return rebalanceLeftHeavyLocked(parent, current, left);
            } else if (balance < -1) {
                int rl = heightOf(right.left);
                int rr = heightOf(right.right);
                if (rl - rr > 1 || rl - rr < -1
                        || Math.max(rl, rr) + 1 != right.height
                ) {
                    // Concurrent work can leave the heavy child temporarily invalid. Rotating
                    // through it is undefined; transfer repair responsibility downward first.
                    return right;
                }
                return rebalanceRightHeavyLocked(parent, current, right);
            }
            // Only the no-rotation outcome writes the height here. Rotations recalculate the nodes
            // they move. A descent must leave this height stale: writing it would make current look
            // consistent on its revisit, and the change would never be propagated to its parent.
            current.height = Math.max(leftHeight, rightHeight) + 1;
            return null;
        }

        protected static <K extends Comparable<K>, V> boolean isNoDirectChild(Node<K, V> parent, Node<K, V> child) {
            if (!parent.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            return parent.left != child && parent.right != child;
        }

        /**
         * Left-heavy local rebalance.
         * Expected locked inputs: {@code parent}, {@code current}, and heavy-side child {@code left}.
         * Acquires and releases additional descendant locks ({@code left.left}/{@code left.right}
         * and, for double rotation, {@code left.right.left}/{@code left.right.right}) needed to
         * select and perform single or double rotation.
         * Rotation calls do not release these locks; caller retains parent/current/left ownership.
         */
        private static <K extends Comparable<K>, V> Node<K, V> rebalanceLeftHeavyLocked(
                Node<K, V> parent, Node<K, V> current, Node<K, V> left) {

            Node<K, V> leftLeft = left.left;
            Node<K, V> leftRight = left.right;

            if (leftLeft == null) {
                if (leftRight == null) {
                    return rebalanceLeftHeavyLockedImpl1(parent, current, left, null, null);
                } else {
                    synchronized (leftRight) {
                        leftRight.lockStructureStable();
                        try {
                            return rebalanceLeftHeavyLockedImpl1(parent, current, left, null, leftRight);
                        } finally {
                            leftRight.unlockStructure();
                        }
                    }
                }
            } else {
                synchronized (leftLeft) {
                    leftLeft.lockStructureStable();
                    if (leftRight == null) {
                        try {
                            return rebalanceLeftHeavyLockedImpl1(parent, current, left, leftLeft, null);
                        } finally {
                            leftLeft.unlockStructure();
                        }
                    } else {
                        synchronized (leftRight) {
                            leftRight.lockStructureStable();
                            try {
                                return rebalanceLeftHeavyLockedImpl1(parent, current, left, leftLeft, leftRight);
                            } finally {
                                leftRight.unlockStructure();
                                leftLeft.unlockStructure();
                            }
                        }
                    }
                }
            }
        }

        private static <K extends Comparable<K>, V> Node<K, V> rebalanceLeftHeavyLockedImpl1(Node<K, V> parent, Node<K, V> current, Node<K, V> left, Node<K, V> leftLeft, Node<K, V> leftRight) {
            int ll2 = heightOf(leftLeft);
            int lr2 = heightOf(leftRight);
                /*
The following check is limited to balance, because:
for a node with correct balance but a too small stored height,
the choice between single and double rotation uses heightOf(rightLeft) > heightOf(rightRight), i.e. the heights of the children, not the height of the heavy child itself. The decision is therefore unaffected.
After the rotation, rotateLeftLocked calls right.recalculateHeightLocked() anyway, which corrects the stale height.
A too small height makes the balance in rebalanceWithLockedChildren look less extreme. At worst, a necessary rotation is skipped - conservative, not dangerous.
Descending for these cases would therefore be unnecessary work.
                */
            if (ll2 - lr2 > 1 || ll2 - lr2 < -1) {
                return left;
            }
            if (lr2 > ll2) {
                Node<K, V> innerLeft = leftRight.left;
                Node<K, V> innerRight = leftRight.right;
                if (innerLeft == null) {
                    if (innerRight == null) {
                        return rebalanceLeftHeavyLockedImpl2(parent, current, left, leftRight);
                    } else {
                        synchronized (innerRight) {
                            innerRight.lockStructureStable();
                            try {
                                return rebalanceLeftHeavyLockedImpl2(parent, current, left, leftRight);
                            } finally {
                                innerRight.unlockStructure();
                            }
                        }
                    }
                } else {
                    synchronized (innerLeft) {
                        innerLeft.lockStructureStable();
                        if (innerRight == null) {
                            try {
                                return rebalanceLeftHeavyLockedImpl2(parent, current, left, leftRight);
                            } finally {
                                innerLeft.unlockStructure();
                            }
                        } else {
                            synchronized (innerRight) {
                                innerRight.lockStructureStable();
                                try {
                                    return rebalanceLeftHeavyLockedImpl2(parent, current, left, leftRight);
                                } finally {
                                    innerRight.unlockStructure();
                                    innerLeft.unlockStructure();
                                }
                            }
                        }
                    }
                }
            }
            parent.lockedMarkStructureOn();
            current.lockedMarkStructureOn();
            left.lockedMarkStructureOn();
            current.rotateRightLocked(parent, current, left);
            left.lockedMarkStructureOff();
            current.lockedMarkStructureOff();
            parent.lockedMarkStructureOff();
            return null;
        }

        private static <K extends Comparable<K>, V> Node<K, V> rebalanceLeftHeavyLockedImpl2(Node<K, V> parent, Node<K, V> current, Node<K, V> left, Node<K, V> leftRight) {
            // Additionally checks stored height here: the inner
            // grandchild is the pivot and its subtrees are
            // redistributed onto current and the heavy child, so a
            // stale height can misplace them.
            int gl = heightOf(leftRight.left);
            int gr = heightOf(leftRight.right);
            if (gl - gr > 1 || gl - gr < -1 || Math.max(gl, gr) + 1 != leftRight.height) {
                return leftRight;
            }

            parent.lockedMarkStructureOn();
            current.lockedMarkStructureOn();
            left.lockedMarkStructureOn();
            leftRight.lockedMarkStructureOn();
            current.rotateLeftRightLocked(parent, current, left, leftRight);
            leftRight.lockedMarkStructureOff();
            left.lockedMarkStructureOff();
            current.lockedMarkStructureOff();
            parent.lockedMarkStructureOff();
            return null;
        }

        /**
         * Right-heavy local rebalance.
         * Expected locked inputs: {@code parent}, {@code current}, and heavy-side child {@code right}.
         * Acquires and releases additional descendant locks ({@code right.left}/{@code right.right}
         * and, for double rotation, {@code right.left.left}/{@code right.left.right}) needed to
         * select and perform single or double rotation.
         * Rotation calls do not release these locks; caller retains parent/current/right ownership.
         */
        private static <K extends Comparable<K>, V> Node<K, V> rebalanceRightHeavyLocked(Node<K, V> parent, Node<K, V> current, Node<K, V> right) {
            Node<K, V> rightLeft = right.left;
            Node<K, V> rightRight = right.right;
            if (rightLeft == null) {
                if (rightRight == null) {
                    return rebalanceRightHeavyLockedImp1(parent, current, right, null, null);
                } else {
                    synchronized (rightRight) {
                        rightRight.lockStructureStable();
                        try {
                            return rebalanceRightHeavyLockedImp1(parent, current, right, null, rightRight);
                        } finally {
                            rightRight.unlockStructure();
                        }
                    }
                }
            } else {
                synchronized (rightLeft) {
                    rightLeft.lockStructureStable();
                    if (rightRight == null) {
                        try {
                            return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, null);
                        } finally {
                            rightLeft.unlockStructure();
                        }
                    } else {
                        synchronized (rightRight) {
                            rightRight.lockStructureStable();
                            try {
                                return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, rightRight);
                            } finally {
                                rightRight.unlockStructure();
                                rightLeft.unlockStructure();
                            }
                        }
                    }
                }
            }
        }

        private static <K extends Comparable<K>, V> Node<K, V> rebalanceRightHeavyLockedImp1(Node<K, V> parent, Node<K, V> current, Node<K, V> right, Node<K, V> rightLeft, Node<K, V> rightRight) {
            // Balance only: a stale (too small) stored height on the heavy
            // child does not affect the single/double decision, which reads
            // the children's heights, and recalculateHeightLocked() fixes it
            // during the rotation. A balance violation, however, makes the
            // rotation undefined.
            int rl2 = heightOf(rightLeft);
            int rr2 = heightOf(rightRight);
            if (rl2 - rr2 > 1 || rl2 - rr2 < -1) {
                return right;
            }
            if (rl2 > rr2) {

                Node<K, V> innerLeft = rightLeft.left;
                Node<K, V> innerRight = rightLeft.right;

                if (innerLeft == null) {
                    if (innerRight == null) {
                        return rebalanceRightHeavyLockedImp2(parent, current, right, rightLeft);
                    } else {
                        synchronized (innerRight) {
                            innerRight.lockStructureStable();
                            try {
                                return rebalanceRightHeavyLockedImp2(parent, current, right, rightLeft);
                            } finally {
                                innerRight.unlockStructure();
                            }
                        }
                    }
                } else {
                    synchronized (innerLeft) {
                        innerLeft.lockStructureStable();
                        if (innerRight == null) {
                            try {
                                return rebalanceRightHeavyLockedImp2(parent, current, right, rightLeft);
                            } finally {
                                innerLeft.unlockStructure();
                            }
                        } else {
                            synchronized (innerRight) {
                                innerRight.lockStructureStable();
                                try {
                                    return rebalanceRightHeavyLockedImp2(parent, current, right, rightLeft);
                                } finally {
                                    innerRight.unlockStructure();
                                    innerLeft.unlockStructure();
                                }
                            }
                        }
                    }
                }
            }
            parent.lockedMarkStructureOn();
            current.lockedMarkStructureOn();
            right.lockedMarkStructureOn();
            current.rotateLeftLocked(parent, current, right);
            right.lockedMarkStructureOff();
            current.lockedMarkStructureOff();
            parent.lockedMarkStructureOff();
            return null;
        }

        private static <K extends Comparable<K>, V> Node<K, V> rebalanceRightHeavyLockedImp2(Node<K, V> parent, Node<K, V> current, Node<K, V> right, Node<K, V> rightLeft) {
            // Additionally checks stored height here: the inner
            // grandchild is the pivot and its subtrees are
            // redistributed onto current and the heavy child, so a
            // stale height can misplace them.
            int gl = heightOf(rightLeft.left);
            int gr = heightOf(rightLeft.right);
            if (gl - gr > 1 || gl - gr < -1 || Math.max(gl, gr) + 1 != rightLeft.height) {
                return rightLeft;
            }

            parent.lockedMarkStructureOn();
            current.lockedMarkStructureOn();
            right.lockedMarkStructureOn();
            rightLeft.lockedMarkStructureOn();
            current.rotateRightLeftLocked(parent, current, right, rightLeft);
            rightLeft.lockedMarkStructureOff();
            right.lockedMarkStructureOff();
            current.lockedMarkStructureOff();
            parent.lockedMarkStructureOff();
            return null;
        }

        /**
         * Replaces one direct child reference under caller-controlled rotation locking.
         * The caller must own {@code parent}'s structure lock; {@code oldChild} and {@code newChild} are expected
         * to participate in the caller-controlled locked rotation set.
         * Replaces exactly the matching direct child reference and updates {@code newChild.parent}.
         * Performs no lock acquisition or release.
         */
        private static <K extends Comparable<K>, V> void replaceChildLocked(Node<K, V> parent, Node<K, V> oldChild, Node<K, V> newChild) {
            if (!parent.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            if (parent.left == oldChild) {
                parent.left = newChild;
            } else if (parent.right == oldChild) {
                parent.right = newChild;
            } else {
                throw new IllegalStateException("AVL rotation parent/child link changed while locked");
            }
            if (!newChild.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            newChild.parent = parent;
        }

        @Override
        public boolean isOverRoot() {
            return this.parent == this;
        }

        public boolean isDirectChild(Node<?, ?> parent) {
            return this.parent == parent
                    && (parent.left == this || parent.right == this)
                    ;
        }

        @Override
        public int compareThisKeyTo(K keyToInsert) {
            return keyToInsert.compareTo(this.key);
        }

        /**
         * Removes and returns the smallest strict descendant of this node, then repairs the AVL
         * tree before returning.
         *
         * <p>The receiver is preserved. The candidate is the leftmost node in the receiver's left
         * subtree, if present; otherwise it is the leftmost node in the right subtree. Such a node
         * has no left child and can therefore be removed by transplanting its right child, if any,
         * into its former position.</p>
         *
         * <p>On the root sentinel this removes the smallest node of the whole tree (deque
         * {@code pollFirst} semantics).</p>
         *
         * @return the detached node, retaining its key, value and stored height; or {@code null}
         * when this node has no strict descendants
         * @throws IllegalStateException if this node is already detached
         */
        public Node<K, V> deleteSmallestDescendant() {
            return deleteExtremeDescendantImp(true);
        }

        /**
         * Removes and returns the largest strict descendant of this node, then repairs the AVL
         * tree before returning.
         *
         * <p>The receiver is preserved. The candidate is the rightmost node in the receiver's
         * right subtree, if present; otherwise it is the rightmost node in the left subtree. Such
         * a node has no right child and can therefore be removed by transplanting its left child,
         * if any, into its former position.</p>
         *
         * <p>On the root sentinel this removes the largest node of the whole tree (deque
         * {@code pollLast} semantics).</p>
         *
         * @return the detached node, retaining its key, value and stored height; or {@code null}
         * when this node has no strict descendants
         * @throws IllegalStateException if this node is already detached
         */
        public Node<K, V> deleteLargestDescendant() {
            return deleteExtremeDescendantImp(false);
        }

        public Node<K, V> deleteExtremeDescendantImp(boolean smallest) {
            this.lockStructureStable();
            ExtremeDeletionCommit<K, V> commit;
            try {
                commit = deleteExtremeDescendantLocked(smallest);
            } finally {
                this.unlockStructure();
            }
            if (commit == null) {
                return null;
            }
            // Committed. Repair always starts at the former parent: even an unchanged stored
            // height may hide a new balance violation.
            commit.formerParent.rebalanceRepairWithWriteLocksImpl(commit.formerParent);
            return commit.removed;
        }

        /**
         * Upper bound for the unlocked ancestry hint walk; far above any reachable AVL height.
         */
        private static final int MAX_ANCESTRY_STEPS = 128;

        /**
         * Optimistic extreme-descendant deletion.
         *
         * <p>Search: {@link #optimisticSearch} starts at the preferred child of this receiver
         * (left for smallest, right for largest; the opposite child if that side is empty) and never
         * returns the receiver itself. A detached receiver is rejected instead of retried.</p>
         *
         * <p>Commit, strictly top-down: lock the observed parent, confirm the reciprocal edge under
         * that lock, only then lock the candidate. Any mismatch releases all locks and retries;
         * waiting for the candidate before the edge is confirmed could invert the lock order
         * against a concurrent repair. The candidate's only possible child (inward side) is locked
         * by {@link #extractExtremeChildLocked}. All locks are released before shared repair starts
         * at the former parent.</p>
         *
         * <p>The root sentinel is a valid receiver: its only child is the tree root, so the
         * operation removes the global minimum or maximum (deque head/tail). When the removed node
         * was the root itself, its replacement becomes the new root and the repair loop ends
         * immediately at the sentinel.</p>
         */
        // Called only for deep two-child replacement. 'this' (sideRoot), target and
        // target parent are already stable-owned by the deletion thread.
        private ExtremeDeletionCommit<K, V> transplantExtremeWithStableSpine(
                Node<K, V> target, boolean smallest) {
            java.util.ArrayList<Node<K, V>> owned = new java.util.ArrayList<>();
            java.util.ArrayList<Node<K, V>> spine = new java.util.ArrayList<>();
            Node<K, V> spineParent = this;
            spine.add(this);
            try {
                Node<K, V> extreme;
                while (true) {
                    Node<K, V> next = smallest ? spineParent.left : spineParent.right;
                    if (next == null) {
                        throw new IllegalStateException("deep extraction path unexpectedly has no extreme child");
                    }
                    next.lockStructureStable();
                    owned.add(next);
                    if (next.parent != spineParent || (smallest ? spineParent.left : spineParent.right) != next) {
                        throw new IllegalStateException("extraction spine changed under stable ownership");
                    }
                    Node<K, V> outward = smallest ? next.left : next.right;
                    if (outward == null) {
                        extreme = next;
                        break;
                    }
                    spine.add(next);
                    spineParent = next;
                }
                Node<K, V> targetParent = (Node<K, V>) target.parent;
                // Keep the mutation barrier active until all historical spine ranges
                // have been invalidated. Each intermediate node is marked only briefly.
                spineParent.lockedMarkStructureOn();
                try {
                    extreme.lockedMarkStructureOn();
                    try {
                        targetParent.lockedMarkStructureOn();
                        try {
                            target.lockedMarkStructureOn();
                            try {
                                spineParent.extractExtremeChildLocked(target, extreme, true);
                                // The immediate extreme parent was invalidated by extraction.
                                // Invalidate all earlier spine nodes from top to bottom.
                                for (Node<K, V> node : spine) {
                                    if (node != spineParent) {
                                        node.lockedMarkStructureOn();
                                        try {
                                            node.lockedIncrementRangeShrinkGeneration();
                                        } finally {
                                            node.lockedMarkStructureOff();
                                        }
                                    }
                                }
                            } finally {
                                target.lockedMarkStructureOff();
                            }
                        } finally {
                            targetParent.lockedMarkStructureOff();
                        }
                    } finally {
                        extreme.lockedMarkStructureOff();
                    }
                } finally {
                    spineParent.lockedMarkStructureOff();
                }
                return new ExtremeDeletionCommit<>(extreme, spineParent);
            } finally {
                for (int i = owned.size() - 1; i >= 0; i--) {
                    owned.get(i).unlockStructure();
                }
            }
        }

        private ExtremeDeletionCommit<K, V> deleteExtremeDescendantLocked(boolean smallest) {
            int retryCount = 0;
            int dir = smallest ? -1 : 1;
            AbstractTree.OptimisticInsertTraversalState<K, V> state = new AbstractTree.OptimisticInsertTraversalState<>();

            while (true) {
                if (!this.optimisticSearch(dir, null, dir, state)) {
                    // The receiver has no strict descendants.
                    return null;
                }
                Node<K, V> candidate = state.current;

                AbstractNode<K, V> observedParent = candidate.parent;
                if (!(observedParent instanceof Node<?, ?>)) {
                    // Candidate retired concurrently.
                    AbstractTree.retryAfterPublicationValidation(++retryCount);
                    state.resume = false;
                    continue;
                }
                Node<K, V> candidateParent = (Node<K, V>) observedParent;

                if (this != candidateParent) {
                    candidateParent.lockStructureStable();
                }
                try {
                    // A changed candidate.parent requires the old parent's lock, so this check is
                    // stable while candidateParent is owned.
                    if (candidate.parent != candidateParent || isNoDirectChild(candidateParent, candidate)) {
                        AbstractTree.retryAfterPublicationValidation(++retryCount);
                        // Resume at the candidate: the optimistic search revalidates its edge and
                        // recovers through the captured anchors.
                        state.resume = true;
                        continue;
                    }
                    if (!this.isAncestorOrSelfOf(candidateParent)) {
                        // A rotation at or above the receiver moved the candidate out of its subtree.
                        AbstractTree.retryAfterPublicationValidation(++retryCount);
                        state.resume = false;
                        continue;
                    }
                    candidate.lockStructureStable();
                    try {
                        Node<K, V> outwardChild = smallest ? candidate.left : candidate.right;
                        if (outwardChild != null) {
                            // A publication added an outward child after the search: descend further.
                            AbstractTree.retryAfterPublicationValidation(++retryCount);
                            state.resume = true;
                            continue;
                        }

                        // I2: both child-pointer owners are marked during the unlinking.
                        candidateParent.lockedMarkStructureOn();
                        candidate.lockedMarkStructureOn();
                        try {
                            candidateParent.extractExtremeChildLocked(null, candidate);
                        } finally {
                            candidate.lockedMarkStructureOff();
                            candidateParent.lockedMarkStructureOff();
                        }
                    } finally {
                        candidate.unlockStructure();
                    }
                } finally {
                    if (this != candidateParent) {
                        candidateParent.unlockStructure();
                    }
                }

                return new ExtremeDeletionCommit<>(candidate, candidateParent);
            }
        }

        /**
         * Unlocked, bounded parent-pointer walk from {@code node} towards the root. Returns
         * {@code true} if this node is reached. Used as a commit guard while {@code node} is
         * structure-locked; a transient rotation cycle or a too long walk yields {@code false}
         * and thereby a retry, never a wrong positive.
         */
        private boolean isAncestorOrSelfOf(Node<K, V> node) {
            AbstractNode<K, V> cursor = node;
            for (int i = 0; i < MAX_ANCESTRY_STEPS; i++) {
                if (cursor == this) {
                    return true;
                }
                if (!(cursor instanceof Node<?, ?>) || cursor instanceof RootSentinel<?, ?>) {
                    return false;
                }
                AbstractNode<K, V> next = ((Node<K, V>) cursor).parent;
                if (next == cursor) {
                    return false;
                }
                cursor = next;
            }
            return false;
        }

        /**
         * Carries the former parent forward so shared repair can start there.
         */
        private record ExtremeDeletionCommit<K extends Comparable<K>, V>(
                Node<K, V> removed, Node<K, V> formerParent) {
        }

        /**
         * Legacy recursive lookup from this node.
         *
         * <p>This method does not validate structural versions or reciprocal parent/child links
         * across recursive steps. Do not use it concurrently with structural mutation; use the
         * tree-level {@link AbstractTree#findNodeInTree(Comparable)} or
         * {@link AbstractTree#findInTree(Comparable)} methods for optimistic concurrent lookup.</p>
         */
        @Override
        public Node<K, V> find(K keyToFind) {
            int cmp = keyToFind.compareTo(this.key);
            if (cmp < 0) {
                // go left
                Node<K, V> oldLeft;
                synchronized (this) {
                    if (this.left == null) {
                        return null;
                    }
                    oldLeft = this.left;
                }
                if (oldLeft == null) {
                    return null;// todo this.left might is a blocker
                } else {
                    return oldLeft.find(keyToFind);
                }
            }
            if (cmp > 0) {
                // go right
                Node<K, V> oldRight;
                synchronized (this) {
                    if (this.right == null) {
                        return null;
                    }
                    oldRight = this.right;
                }
                if (oldRight == null) {
                    return null;// todo this.left might is a blocker
                } else {
                    return oldRight.find(keyToFind);
                }
            }
            return this;
        }

        /**
         * rotateLeftNEW
         * Left rotation returns the new root r
         *
         * <pre>
         *     this                r
         *     /  \              /  \
         *    x    r    ==>   this   y
         *        / \         /  \
         *      rl   y       x    rl
         * </pre>
         * <p>
         * Lock contract: {@code parent}, {@code current}, and {@code right} must be structure-locked.
         * Optional transfer subtree {@code right.left} must be structure-locked when non-null.
         * Invariant I2: {@code parent}, {@code current}, and {@code right} must be structurally
         * marked, because their child pointers change.
         * Rewires parent/child pointers and recalculates affected heights.
         * Performs no lock acquisition or release; caller retains lock ownership after return.
         */
        public Node<K, V> rotateLeftLocked(Node<K, V> parent, Node<K, V> current, Node<K, V> right) {
            if (!right.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            Node<K, V> rightLeft = right.left;
            if (!current.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            current.right = rightLeft;
            if (rightLeft != null) {
                if (!rightLeft.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                rightLeft.parent = current;
            }
            right.left = current;
            current.parent = right;
            replaceChildLocked(parent, current, right);

            current.lockedIncrementRangeShrinkGeneration();

            current.recalculateHeightLocked();
            right.recalculateHeightLocked();

            return right;
        }

        /**
         * rotateRightNEW
         * Right rotation returns the new root l
         *
         * <pre>
         *         this                l
         *         /  \               / \
         *        l    y     ==>     x  this
         *       / \                    /  \
         *      x   lr                lr    y
         * </pre>
         * <p>
         * Lock contract: {@code parent}, {@code current}, and {@code left} must be structure-locked.
         * Optional transfer subtree {@code left.right} must be structure-locked when non-null.
         * Invariant I2: {@code parent}, {@code current}, and {@code left} must be structurally
         * marked, because their child pointers change.
         * Rewires parent/child pointers and recalculates affected heights.
         * Performs no lock acquisition or release; caller retains lock ownership after return.
         */
        public Node<K, V> rotateRightLocked(Node<K, V> parent, Node<K, V> current, Node<K, V> left) {
            if (!left.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            Node<K, V> leftRight = left.right;
            if (!current.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            current.left = leftRight;
            if (leftRight != null) {
                if (!leftRight.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                leftRight.parent = current;
            }
            left.right = current;
            current.parent = left;
            replaceChildLocked(parent, current, left);

            current.lockedIncrementRangeShrinkGeneration();

            current.recalculateHeightLocked();
            left.recalculateHeightLocked();

            return left;
        }

        /**
         * Lock contract: {@code parent}, {@code current}, {@code left}, and {@code leftRight}
         * must be structure-locked.
         * Invariant I2: {@code parent}, {@code current}, {@code left}, and {@code leftRight}
         * must be structurally marked.
         * Optional middle transfer subtrees {@code leftRight.left} and {@code leftRight.right}
         * must be structure-locked when non-null.
         * Rewires parent/child pointers and recalculates affected heights.
         * Performs no lock acquisition or release; caller retains lock ownership after return.
         */
        public Node<K, V> rotateLeftRightLocked(Node<K, V> parent, Node<K, V> current, Node<K, V> left, Node<K, V> leftRight) {
            if (!leftRight.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            Node<K, V> middleLeft = leftRight.left;
            Node<K, V> middleRight = leftRight.right;

            if (!left.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            left.right = middleLeft;
            if (middleLeft != null) {
                if (!middleLeft.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                middleLeft.parent = left;
            }
            if (!current.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            current.left = middleRight;
            if (middleRight != null) {
                if (!middleRight.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                middleRight.parent = current;
            }

            leftRight.left = left;
            left.parent = leftRight;

            left.lockedIncrementRangeShrinkGeneration();

            leftRight.right = current;
            current.parent = leftRight;

            replaceChildLocked(parent, current, leftRight);

            current.lockedIncrementRangeShrinkGeneration();

            left.recalculateHeightLocked();
            current.recalculateHeightLocked();
            leftRight.recalculateHeightLocked();

            return leftRight;
        }

        /**
         * Lock contract: {@code parent}, {@code current}, {@code right}, and {@code rightLeft}
         * must be structure-locked.
         * Invariant I2: {@code parent}, {@code current}, {@code right}, and {@code rightLeft}
         * must be structurally marked.
         * Optional middle transfer subtrees {@code rightLeft.left} and {@code rightLeft.right}
         * must be structure-locked when non-null.
         * Rewires parent/child pointers and recalculates affected heights.
         * Performs no lock acquisition or release; caller retains lock ownership after return.
         */
        public Node<K, V> rotateRightLeftLocked(Node<K, V> parent, Node<K, V> current, Node<K, V> right, Node<K, V> rightLeft) {
            if (!rightLeft.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            Node<K, V> middleLeft = rightLeft.left;
            Node<K, V> middleRight = rightLeft.right;

            if (!current.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            current.right = middleLeft;
            if (middleLeft != null) {
                if (!middleLeft.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                middleLeft.parent = current;
            }
            if (!right.isStructureLockedByCurrentThread()) {
                LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
            }
            right.left = middleRight;
            if (middleRight != null) {
                if (!middleRight.isStructureLockedByCurrentThread()) {
                    LOGGER.log(System.Logger.Level.WARNING, NOT_LOCKED_MESSAGE);
                }
                middleRight.parent = right;
            }

            rightLeft.left = current;
            current.parent = rightLeft;
            rightLeft.right = right;
            right.parent = rightLeft;

            right.lockedIncrementRangeShrinkGeneration();

            replaceChildLocked(parent, current, rightLeft);

            current.lockedIncrementRangeShrinkGeneration();

            current.recalculateHeightLocked();
            right.recalculateHeightLocked();
            rightLeft.recalculateHeightLocked();

            return rightLeft;
        }

    }

    public abstract static class AbstractNode<K extends Comparable<K>, V> implements Entry<K, V> {

        @SuppressWarnings("java:S1845") // Public compatibility field; key() is the supported accessor.
        public final K key;
        @SuppressWarnings("java:S3077")
        // Reference updates are synchronized; mutable value internals remain caller-owned.
        volatile V value;

        public abstract boolean isOverRoot();

        public abstract int compareThisKeyTo(K keyToInsert);

        private AbstractNode(K key, V value) {
            this.key = key;
            this.value = value;
        }

        public abstract int height();

        public abstract AbstractNode<K, V> right();

        public abstract AbstractNode<K, V> left();

        @Override
        public K key() {
            return this.key;
        }

        @Override
        public V value() {
            return this.value;
        }

        public abstract Node<K, V> find(K keyToFind);

    }

    public static class RootSentinel<K extends Comparable<K>, V> extends Node<K, V> {

        public RootSentinel() {
            super(null, null, null, null, null, 1);
        }

        @Override
        public int compareThisKeyTo(K keyToInsert) {
            return 1;
        }

        public int recursiveSize() { // TODO use TreeIterable.size() instead of this
            if (this.right == null) {
                return 0;
            }
            return this.right.recursiveSize();
        }

    }

    /**
     * Diagnostic hook, normally null. Enable only in a separate, untimed workload pass.
     */
    public enum DeletionShape {
        LEAF, ONE_CHILD, DIRECT_SUCCESSOR, DEEP_SUCCESSOR,
        DIRECT_PREDECESSOR, DEEP_PREDECESSOR
    }

    public static final java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<DeletionShape>>
            deletionShapeObserver = new java.util.concurrent.atomic.AtomicReference<>();

    public abstract static class AbstractTree<K extends Comparable<K>, V> {

        public final RootSentinel<K, V> rootSentinel;

        public AbstractTree() {
            this(new RootSentinel<>());
        }

        /**
         * Supplies a fresh, empty sentinel without calling overridable methods.
         */
        protected AbstractTree(RootSentinel<K, V> RootSentinel) {
            if (RootSentinel == null || RootSentinel.parent != null
                    || RootSentinel.left != null || RootSentinel.right != null
                    || RootSentinel.key != null || RootSentinel.value != null
                    || RootSentinel.height != 1) {
                throw new IllegalArgumentException("Expected a fresh, empty root sentinel");
            }
            RootSentinel.parent = RootSentinel;
            this.rootSentinel = RootSentinel;
        }

        public Node<K, V> getRoot() {
            return this.rootSentinel.right;
        }

        /**
         * @deprecated use {@link #insertOrUpdate(Comparable, ValueFactory, ValueUpdate)}
         */
        @Deprecated(since = "0.0.3")
        @SuppressWarnings("java:S1133") // Retained for source compatibility with existing callers.
        public void insert(K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {
            this.insertOrUpdate(keyToInsert, valueFactory, valueUpdate);
        }

        public void insertOrReplace(K keyToInsert, ValueFactory<V> valueFactory) {
            insertOptimistically(keyToInsert, valueFactory, null);
        }

        public void insertOrUpdate(K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {
            if (valueUpdate == null) {
                throw new IllegalArgumentException("valueUpdate must not be null");
            }
            insertOptimistically(keyToInsert, valueFactory, valueUpdate);
        }

        private void insertOptimistically(K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {
            /*
             * Search phase: see optimisticSearch. Publication commit: at an empty edge, insert briefly
             * acquires marked ownership, revalidates, and publishes the fresh node. This is the only
             * insert-side structural commit and the narrow exception to repair priority; it ends the
             * insert phase and creates the repair obligation. Existing-key replacement is
             * last-write-wins and lock-free with respect to value state; atomic update is serialized
             * by the lazy node value lock.
             */
            int insertRetryCount = 0;
            OptimisticInsertTraversalState<K, V> state = new OptimisticInsertTraversalState<>();

            while (true) {
                if (optimisticSearch(keyToInsert, state)) {
                    // key found
                    if (valueUpdate == null) {
                        state.current.value = valueFactory.create();
                    } else {
                        state.current.updateValue(valueUpdate);
                    }
                    return;
                }
                long currentVersion = state.currentVersion;
                int cmp = state.cmp;

                if (state.current == null) {
                    // subtree is empty
                    synchronized (this.rootSentinel) {
                        ((Node<K, V>) this.rootSentinel).lockStructureStable();
                        try {
                            if (structureVersionOf(this.rootSentinel) != state.rootVersion || this.rootSentinel.right != null) {
                                retryAfterPublicationValidation(++insertRetryCount);
                                continue;
                            }
                            Node<K, V> first = Node.create(this.rootSentinel, keyToInsert, valueFactory);
                            ((Node<K, V>) this.rootSentinel).lockedMarkStructureOn();
                            this.rootSentinel.right = first;
                            this.rootSentinel.recalculateHeightLocked();
                            return;
                        } finally {
                            this.rootSentinel.unlockStructure();
                        }
                    }
                }

                // Publication retries resume the descent at the (recovered) state unless a restart at the root is needed.
                state.resume = true;
                {
                    Node<K, V> recoveredTraversalTarget;
                    state.current.lockStructureStable();
                    recoveredTraversalTarget = state.current;
                    try {
                        if (state.current.structureVersion != currentVersion) {
                            retryAfterPublicationValidation(++insertRetryCount);
                            if (state.current.rangeShrinkGeneration == state.expectedCurrentRangeShrinkGeneration) {
                                continue;
                            }
                            OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
                                    state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                    state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                    state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration,
                                    null, 0);
                            if (anchor == null) {
                                state.resume = false;
                                continue;
                            }
                            // In both recovery branches below, state.current is still the structure-owned node.
                            // recoveredTraversalTarget carries the next traversal cursor; finally unlocks state.current first, then applies that handoff.
                            recoveredTraversalTarget = anchor.current;
                            state.applyRecoveredAnchor(anchor);
                            continue;
                        }
                        if (structureVersionOf(state.expectedParent) != state.expectedParentVersion
                                || isNotExpectedChild(state.expectedParent, state.current, state.expectedLeft)) {
                            retryAfterPublicationValidation(++insertRetryCount);
                            OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
                                    state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                    state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                    state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration,
                                    null, 0);
                            if (anchor == null) {
                                state.resume = false;
                                continue;
                            }
                            recoveredTraversalTarget = anchor.current;
                            state.applyRecoveredAnchor(anchor);
                            continue;
                        }

                        Node<K, V> actualChild = cmp < 0 ? state.current.left : state.current.right;
                        if (actualChild != null) {
                            retryAfterPublicationValidation(++insertRetryCount);
                            continue;
                        }


                        if (cmp < 0) {
                            if (state.current.removedLeft != null && state.current.removedLeft.parent != null) {
                                int cmpWithRemoved = keyToInsert.compareTo(state.current.removedLeft.key);
                                if (cmpWithRemoved <= 0) {
                                    state.resume = false;
                                    continue;
                                }
                            }
                        } else {
                            if (state.current.removedRight != null && state.current.removedRight.parent != null) {
                                int cmpWithRemoved = keyToInsert.compareTo(state.current.removedRight.key);
                                if (cmpWithRemoved >= 0) {
                                    state.resume = false;
                                    continue;
                                }
                            }
                        }

                        Node<K, V> inserted = Node.create(state.current, keyToInsert, valueFactory);
                        state.current.lockedMarkStructureOn();
                        if (cmp < 0) {
                            state.current.publishChildLocked(inserted, true);
                            state.current.removedLeft = null;
                        } else {
                            state.current.publishChildLocked(inserted, false);
                            state.current.removedRight = null;
                        }
                        state.current.lockedMarkStructureOff();

                        // Phase boundary: the fresh node is now reachable and the insert phase
                        // becomes repair. No other insert could have reached this node before publication.
                        // Repair starts whenever the target's height changes: always for a first child,
                        // and for a second child when an in-flight repair already raised the other
                        // child's stored height. Updating the height here without repair would drop
                        // the obligation towards the target's parent.
                        boolean targetHeightChanges =
                                Math.max(Node.heightOf(state.current.left), Node.heightOf(state.current.right)) + 1
                                        != state.current.height;
                        if (targetHeightChanges) {
                            state.current.rebalanceRepairWithWriteLocks(inserted);
                        }
                        return;
                        // Ownership contract: unlock the originally locked state.current, then hand traversal
                        // over via recoveredTraversalTarget (either that original node or a recovered node).
                    } finally {
                        if (state.current.isStructureLockedByCurrentThread()) {
                            state.current.unlockStructure();
                        }
                        state.current = recoveredTraversalTarget;
                    }
                }
            }
        }

        /**
         * Shared optimistic search phase of insert and find: optimistic descent from the root
         * sentinel (or from the recovered anchor in {@code state}) without structure ownership.
         *
         * <p>Active marked repair takes precedence during descent: the search owns no structure lock
         * and retries or recovers when versions, relations, or range-shrink generations invalidate its
         * snapshot.</p>
         *
         * <p>Result: {@code true} if the key was found; {@code state.current} is then the node
         * holding the key. {@code false} if the key is absent; {@code state} then describes the
         * validated empty edge (current node, its version, comparison result) so that insert can
         * publish there, and {@code state.current == null} means the tree is empty. The search never
         * publishes, updates values, or repairs; those are the caller's responsibility.</p>
         */
        private boolean optimisticSearch(K keyToFind, OptimisticInsertTraversalState<K, V> state) {
            return this.rootSentinel.optimisticSearch(1, keyToFind, 0, state);
        }

        private static final class OptimisticInsertTraversalState<K extends Comparable<K>, V> {
            private Node<K, V> current;
            private int expectedCurrentRangeShrinkGeneration;
            private Node<K, V> expectedParent;
            private long expectedParentVersion;
            private int expectedParentRangeShrinkGeneration;
            private boolean expectedLeft;
            private Node<K, V> expectedGrandParent;
            private int expectedGrandParentRangeShrinkGeneration;
            private Node<K, V> expectedGreatGrandParent;
            private int expectedGreatGrandParentRangeShrinkGeneration;

            // search outcome / resume control
            private boolean resume;
            private long rootVersion;
            private long currentVersion;
            private int cmp;

            private void descendToChild(
                    Node<K, V> child,
                    long currentVersion,
                    int currentRangeShrinkGeneration,
                    boolean childIsLeft,
                    int childRangeShrinkGeneration) {
                expectedGreatGrandParent = expectedGrandParent;
                expectedGreatGrandParentRangeShrinkGeneration = expectedGrandParentRangeShrinkGeneration;
                expectedGrandParent = expectedParent;
                expectedGrandParentRangeShrinkGeneration = expectedParentRangeShrinkGeneration;
                expectedParent = current;
                expectedParentVersion = currentVersion;
                expectedParentRangeShrinkGeneration = currentRangeShrinkGeneration;
                expectedLeft = childIsLeft;
                current = child;
                expectedCurrentRangeShrinkGeneration = childRangeShrinkGeneration;
            }

            private void applyRecoveredAnchor(
                    OptimisticTraversalAnchor<K, V> anchor) {
                expectedParent = anchor.parent;
                expectedParentVersion = anchor.parentVersion;
                expectedCurrentRangeShrinkGeneration = anchor.currentRangeShrinkGeneration;
                expectedParentRangeShrinkGeneration = anchor.parentRangeShrinkGeneration;
                expectedLeft = anchor.currentIsLeft;
                // Recovery re-anchors traversal at parent/current, so older ancestor candidates are no longer valid.
                // Their generation values stay unchanged because they are ignored while the candidate reference is null.
                expectedGrandParent = null;
                expectedGreatGrandParent = null;
            }
        }

        /**
         * Deletes and returns the node holding {@code keyToDelete}, or {@code null} if absent.
         * The returned node is detached and retains its key, value and pre-delete stored height.
         */
        public Node<K, V> delete(K keyToDelete) {
            if (keyToDelete == null) {
                return null;
            }

            OptimisticInsertTraversalState<K, V> state =
                    new OptimisticInsertTraversalState<>();
            if (!optimisticSearch(keyToDelete, state)) {
                diagnoseDeleteMiss(keyToDelete, state, "initial-negative");
                return null;
            }
            int retryCount = 0;
            while (true) {
                if (retryCount > 0) {
                    Node.retryBackoff(retryCount);
                }

                Node<K, V> candidate = state.current;
                AbstractNode<K, V> observedParent = candidate.parent;
                if (!(observedParent instanceof Node<?, ?>)) {
                    // The found node was detached concurrently. The key is final, so only a fresh
                    // search can reveal a node that holds it now.
                    state.resume = false;
                    if (!optimisticSearch(keyToDelete, state)) {
                        diagnoseDeleteMiss(keyToDelete, state, "retired-candidate-negative");
                        return null;
                    }
                    retryCount++;
                    continue;
                }
                Node<K, V> candidateParent = (Node<K, V>) observedParent;
                Node<K, V> repairStartPoint;
                DeletionShape committedShape;
                candidateParent.lockStructureStable();
                try {
                    // A changed candidate.parent requires the old parent's lock, so this check is
                    // stable while candidateParent is owned.
                    if (candidate.parent != candidateParent || !candidate.isDirectChild(candidateParent)) {
                        AbstractTree.retryAfterPublicationValidation(++retryCount);
                        continue;
                    }

                    candidate.lockStructureStable();
                    try {
                        if (candidate.left == null || candidate.right == null) {
                            // 0/1 child: the only child (if any) takes over the edge. Its parent
                            // write is covered by the candidate's lock (old parent).
                            Node<K, V> child = candidate.left != null ? candidate.left : candidate.right;
                            candidateParent.lockedMarkStructureOn();
                            candidate.lockedMarkStructureOn();
                            try {
                                if (candidateParent.left == candidate) {
                                    candidateParent.left = child;
                                } else {
                                    candidateParent.right = child;
                                }
                                if (child != null) {
                                    child.parent = candidateParent;
                                }
                                candidate.left = null;
                                candidate.right = null;
                                candidate.parent = null;
                            } finally {
                                candidate.lockedMarkStructureOff();
                                candidateParent.lockedMarkStructureOff();
                            }
                            repairStartPoint = candidateParent;
                            committedShape = child == null ? DeletionShape.LEAF : DeletionShape.ONE_CHILD;
                        } else {
                            // 2 children: replaced by the successor, or by the predecessor if the
                            // left subtree is strictly higher. Both children are stable while the
                            // candidate is owned.
                            boolean smallest = candidate.left.height <= candidate.right.height;
                            Node<K, V> sideRoot = smallest ? candidate.right : candidate.left;
                            sideRoot.lockStructureStable();
                            try {
                                Node<K, V> inner = smallest ? sideRoot.left : sideRoot.right;
                                if (inner == null) {
                                    // Direct neighbor: sideRoot itself replaces the candidate.
                                    Node<K, V> other = smallest ? candidate.left : candidate.right;
                                    candidateParent.lockedMarkStructureOn();
                                    candidate.lockedMarkStructureOn();
                                    sideRoot.lockedMarkStructureOn();
                                    try {
                                        if (smallest) {
                                            sideRoot.left = other;
                                        } else {
                                            sideRoot.right = other;
                                        }
                                        other.parent = sideRoot;
                                        if (candidateParent.left == candidate) {
                                            candidateParent.left = sideRoot;
                                        } else {
                                            candidateParent.right = sideRoot;
                                        }
                                        sideRoot.parent = candidateParent;
                                        sideRoot.height = candidate.height;
                                        candidate.left = null;
                                        candidate.right = null;
                                        candidate.parent = null;
                                    } finally {
                                        sideRoot.lockedMarkStructureOff();
                                        candidate.lockedMarkStructureOff();
                                        candidateParent.lockedMarkStructureOff();
                                    }
                                    repairStartPoint = sideRoot;
                                    committedShape = smallest ? DeletionShape.DIRECT_SUCCESSOR
                                            : DeletionShape.DIRECT_PREDECESSOR;
                                } else {
                                    // Deeper neighbor: sideRoot must be unlocked here, it may become
                                    // the extracted node's parent and is locked again by the search path.
                                    Node.ExtremeDeletionCommit<K, V> commit =
                                            sideRoot.transplantExtremeWithStableSpine(candidate, smallest);
                                    repairStartPoint = commit.formerParent;
                                    committedShape = smallest ? DeletionShape.DEEP_SUCCESSOR
                                            : DeletionShape.DEEP_PREDECESSOR;
                                }
                            } finally {
                                sideRoot.unlockStructure();
                            }
                        }
                    } finally {
                        candidate.unlockStructure();
                    }

                } finally {
                    candidateParent.unlockStructure();
                }
                // Only successful, committed deletions are classified. No classification
                // happens during optimistic search or a failed/retried attempt.
                java.util.function.Consumer<DeletionShape> observer = deletionShapeObserver.get();
                if (observer != null) observer.accept(committedShape);
                // All locks are released before shared repair starts.
                repairStartPoint.rebalanceRepairWithWriteLocksImpl(repairStartPoint);
                return candidate;
            }

        }

        private static final java.util.concurrent.atomic.AtomicBoolean deleteNegativeDiagnosticEmitted =
                new java.util.concurrent.atomic.AtomicBoolean();

        /**
         * Diagnostic-only second search on a reported delete miss. Does not alter the result.
         * Captures the first negative delete result for any key. A positive
         * second lookup is evidence of an unstable negative observation,
         * not a captured interleaving. Intended only for temporary diagnostics.
         */
        private void diagnoseDeleteMiss(K key, OptimisticInsertTraversalState<K, V> state,
                                        String branch) {
            if (!Boolean.getBoolean("avl.enableDeleteDiagnostics")) {
                return;
            }
            // Capture the first negative Delete result for any key, without JVM flags.
            // Only one thread performs the extra search and emits a diagnostic line.
            if (!deleteNegativeDiagnosticEmitted.compareAndSet(false, true)) return;
            Node<K, V> parent = state.expectedParent;
            Node<K, V> current = state.current;
            long parentVersion = parent == null ? -1 : parent.structureVersion;
            int parentRsg = parent == null ? 0 : parent.rangeShrinkGeneration;
            long currentVersion = current == null ? -1 : current.structureVersion;
            int currentRsg = current == null ? 0 : current.rangeShrinkGeneration;
            Node<K, V> second = findNodeInTree(key);
            LOGGER.log(System.Logger.Level.WARNING, "AVL_DELETE_NEGATIVE key=" + key
                    + " branch=" + branch
                    + " thread=" + Thread.currentThread().getName()
                    + " parentKey=" + (parent == null ? "null" : parent.key)
                    + " expectedParentVersion=" + state.expectedParentVersion
                    + " observedParentVersion=" + parentVersion
                    + " expectedParentRsg=" + state.expectedParentRangeShrinkGeneration
                    + " observedParentRsg=" + parentRsg
                    + " currentKey=" + (current == null ? "null" : current.key)
                    + " currentVersion=" + currentVersion
                    + " currentRsg=" + currentRsg
                    + " secondSearch=" + (second == null ? "NOT_FOUND" : "FOUND")
                    + " secondIdentity=" + (second == null ? "null" : System.identityHashCode(second)));
        }

        private static boolean isNotExpectedChild(Node<?, ?> parent, Node<?, ?> child, boolean expectedLeft) {
            return child.parent != parent || (expectedLeft ? parent.left != child : parent.right != child);
        }

        private static long structureVersionOf(Node<?, ?> node) {
            return node.structureVersion;
        }

        private record OptimisticTraversalAnchor<K extends Comparable<K>, V>(Node<K, V> current, Node<K, V> parent,
                                                                             long parentVersion,
                                                                             int currentRangeShrinkGeneration,
                                                                             int parentRangeShrinkGeneration,
                                                                             boolean currentIsLeft) {
        }

        private static <K extends Comparable<K>, V> OptimisticTraversalAnchor<K, V> tryCreateRecoveryAnchor(
                Node<K, V> candidate, int expectedRangeShrinkGeneration) {
            if (candidate == null || candidate instanceof RootSentinel<?, ?>) {
                return null;
            }

            // A retired extreme-delete candidate has parent == null and cannot be a recovery root.
            // If this read races with unlink and still observes the former parent, the marked
            // former-parent child-pointer write is detected by the version and reciprocal-edge
            // checks below.

            long candidateVersion = candidate.structureVersion;
            AbstractNode<K, V> observedParent = candidate.parent;
            if ((candidateVersion & 1L) != 0L
                    || candidate.rangeShrinkGeneration != expectedRangeShrinkGeneration
                    || !(observedParent instanceof Node<?, ?>)) {
                return null;
            }

            Node<K, V> parent = (Node<K, V>) observedParent;
            long parentVersion = parent.structureVersion;
            if ((parentVersion & 1L) != 0L) {
                return null;
            }

            int parentRangeShrinkGeneration = parent.rangeShrinkGeneration;
            boolean currentIsLeft = parent.left == candidate;
            if ((!currentIsLeft && parent.right != candidate)
                    || candidate.parent != parent
                    || candidate.structureVersion != candidateVersion
                    || candidate.rangeShrinkGeneration != expectedRangeShrinkGeneration
                    || parent.structureVersion != parentVersion) {
                return null;
            }

            return new OptimisticTraversalAnchor<>(candidate, parent, parentVersion,
                    expectedRangeShrinkGeneration, parentRangeShrinkGeneration, currentIsLeft);
        }

        private static <K extends Comparable<K>, V> OptimisticTraversalAnchor<K, V> findRecoveryAnchor(
                Node<K, V> candidate1, int candidate1RangeShrinkGeneration,
                Node<K, V> candidate2, int candidate2RangeShrinkGeneration,
                Node<K, V> candidate3, int candidate3RangeShrinkGeneration,
                Node<K, V> candidate4, int candidate4RangeShrinkGeneration) {
            OptimisticTraversalAnchor<K, V> anchor =
                    tryCreateRecoveryAnchor(candidate1, candidate1RangeShrinkGeneration);
            if (anchor == null) {
                anchor = tryCreateRecoveryAnchor(candidate2, candidate2RangeShrinkGeneration);
            }
            if (anchor == null) {
                anchor = tryCreateRecoveryAnchor(candidate3, candidate3RangeShrinkGeneration);
            }
            if (anchor == null) {
                anchor = tryCreateRecoveryAnchor(candidate4, candidate4RangeShrinkGeneration);
            }
            return anchor;
        }

        private static void retryRootBusy(int insertRetryCount) {
            Node.retryBackoff(insertRetryCount);
        }

        private static void retryNodeBusy(int insertRetryCount) {
            Node.retryBackoff(insertRetryCount);
        }

        private static void retryEdgeChanged(int insertRetryCount) {
            Node.retryBackoff(insertRetryCount);
        }

        private static void retryAfterPublicationValidation(int insertRetryCount) {
            Node.retryBackoff(insertRetryCount);
        }

        /**
         * Returns the value for {@code keyToFind}, or {@code null} when the key is absent.
         *
         * <p>This uses the optimistic tree-level traversal. If an extreme-descendant unlink
         * overlaps the lookup, the result is based on a validated snapshot: a lookup that observes
         * the completed unlink will not return the retired node, while a lookup whose final
         * validation precedes the unlink may still return that node's value. The lookup does not
         * pin a node or guarantee that a returned node remains attached after the call.</p>
         */
        public V findInTree(K keyToFind) {
            Node<K, V> node = findNodeInTree(keyToFind);
            return node == null ? null : node.value;
        }

        /**
         * Returns the node holding {@code keyToFind}, or {@code null}. Distinguishes an absent key
         * from a present key with a {@code null} value.
         *
         * <p>This uses optimistic snapshot semantics. A concurrent extreme-descendant unlink is
         * detected through the former parent's structural version and the reciprocal
         * parent/child relation. Recovery rejects a detached anchor and tries the next validated
         * ancestor, restarting from the root if no anchor remains usable. A node returned from a
         * snapshot validated before an overlapping unlink may be detached by the time the caller
         * uses it; this method does not pin node lifetime.</p>
         */
        public Node<K, V> findNodeInTree(K keyToFind) {
            OptimisticInsertTraversalState<K, V> state = new OptimisticInsertTraversalState<>();
            return optimisticSearch(keyToFind, state) ? state.current : null;
        }

    }

}