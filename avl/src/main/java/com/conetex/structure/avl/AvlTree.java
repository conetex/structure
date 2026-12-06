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

        /*
         * Independent value and structure domains:
         * - nodeValueLock serializes exactly-once atomic value updates;
         * - this monitor coordinates repair admission and ownership-state changes;
         * - writeOwnerThread represents non-reentrant structure ownership beyond monitor exit;
         * - stable ownership leaves structureVersion unchanged;
         * - structureVersion parity is the complete structural-marking state.
         */

        private volatile Object nodeValueLock;

        /**
         * Current non-reentrant structure-lock owner thread, if any.
         */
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
        private volatile long structureVersion;

        public volatile int height;
        public volatile Node<K, V> left;
        public volatile Node<K, V> right;
        public volatile AbstractNode<K, V> parent;

        /**
         * Changes whenever a completed structural operation shrinks this node's accepted key range,
         * invalidating optimistic recovery anchors that assumed the previous range. Rotations are the
         * increment source and is also incremented for nodes on a successor transplant's old left
         * spine. This is traversal recovery metadata, not repair state.
         */
        private volatile int rangeShrinkGeneration = Integer.MIN_VALUE;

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
            if(this.left == null){
                if(this.right == null){
                    return 1;
                }
                return this.right.recursiveSize() + 1;
            }
            if(this.right == null){
                return this.left.recursiveSize() + 1;
            }
            return this.left.recursiveSize() + this.right.recursiveSize() + 1;
        }

        /**
         * Waits until the current thread can acquire non-reentrant exclusive structure ownership.
         *
         * <p>Acquisition waits for any current structure owner. If {@code markStructure} is true,
         * acquisition immediately starts a structural mutation window by incrementing
         * {@link #structureVersion} from even to odd. Otherwise the ownership stabilizes the node
         * for inspection and height repair without invalidating optimistic traversal.</p>
         *
         * <p>Interruption does not abort acquisition. Interrupt status is restored after ownership
         * has been obtained.</p>
         *
         * @param markStructure whether acquisition immediately starts a structural mutation window
         * @throws IllegalMonitorStateException if the current thread already owns this structure lock
         */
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
        public boolean isStructureMarkedByCurrentThread() {
            return this.writeOwnerThread == Thread.currentThread()
                    && (this.structureVersion & 1L) != 0L;
        }

        /**
         * Acquires non-reentrant exclusive structure ownership and immediately marks mutation.
         *
         * <p>Acquisition starts an odd {@link #structureVersion} period. Release returns the
         * version to even. Other structure owners are excluded. Value updates on
         * {@link #nodeValueLock} may overlap this ownership. Interruption does not cancel
         * acquisition.</p>
         */
        public void lockStructureWrite() {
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

        /** Invalidates optimistic traversal anchors whose accepted key range shrinks. */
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
            this.height =
                    Math.max(heightOf(this.left), heightOf(this.right)) + 1;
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
                    System.err.println("AVL repair did not converge for key " + current.key);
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
                @SuppressWarnings("unchecked")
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
                Node<A, B> current, Node<A, B> parent) {
            synchronized (parent) {
                assert Thread.holdsLock(parent);
                if (!parent.isStructureLockedByCurrentThread()) {
                    parent.lockStructureStable();
                }
                try {
                    if (current.parent != parent || !isDirectChild(parent, current)) {
                        return null;
                    }
                    return repairLocalIterationWithParentAndCurrentMonitors(current, parent);
                } finally {
                    parent.unlockStructure();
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
                Node<A, B> current, Node<A, B> parent) {
            assert Thread.holdsLock(parent);
            synchronized (current) {
                assert Thread.holdsLock(current);
                current.lockStructureStable();
                try {
                    if (current.parent != parent || !isDirectChild(parent, current)) {
                        System.err.println("this can not happen since parent is locked - but looks like it can");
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
                            return rebalanceWithLockedChildren(parent, current, left, right);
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
                            return rebalanceWithLockedChildren(parent, current, left, right);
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
                // not needed. helps it for performance?
                /*if (lr > ll) {
                    Node<K, V> innerGrandchild = left.right;
                    int gl = heightOf(innerGrandchild.left);
                    int gr = heightOf(innerGrandchild.right);
                    if (gl - gr > 1 || gl - gr < -1
                            || Math.max(gl, gr) + 1 != innerGrandchild.height) {
                        return innerGrandchild;
                    },
                }*/
                Node<K, V> invalidRotationInput = rebalanceLeftHeavyLocked(parent, current, left);
                if (invalidRotationInput != null) {
                    return invalidRotationInput;
                }
                return null;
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
                // not needed. helps it for performance?
                /*if (rl > rr) {
                    Node<K, V> innerGrandchild = right.left;
                    int gl = heightOf(innerGrandchild.left);
                    int gr = heightOf(innerGrandchild.right);
                    if (gl - gr > 1 || gl - gr < -1
                            || Math.max(gl, gr) + 1 != innerGrandchild.height) {
                        return innerGrandchild;
                    }
                }*/
                Node<K, V> invalidRotationInput = rebalanceRightHeavyLocked(parent, current, right);
                if (invalidRotationInput != null) {
                    return invalidRotationInput;
                }
                return null;
            }
            // Only the no-rotation outcome writes the height here. Rotations recalculate the nodes
            // they move. A descent must leave this height stale: writing it would make current look
            // consistent on its revisit, and the change would never be propagated to its parent.
            current.height = Math.max(leftHeight, rightHeight) + 1;
            return null;
        }

        protected static <K extends Comparable<K>, V> boolean isDirectChild(Node<K, V> parent, Node<K, V> child) {
            if (!parent.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            return parent.left == child || parent.right == child;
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
                    return rebalanceLeftHeavyLockedImpl1(parent, current, left, leftLeft, leftRight);
                } else {
                    synchronized (leftRight) {
                        leftRight.lockStructureStable();
                        try {
                            return rebalanceLeftHeavyLockedImpl1(parent, current, left, leftLeft, leftRight);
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
                            return rebalanceLeftHeavyLockedImpl1(parent, current, left, leftLeft, leftRight);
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
            if (ll2 - lr2 > 1 || ll2 - lr2 < -1
                // do not check height:        || Math.max(ll2, lr2) + 1 != left.height
            ) {
                //System.err.println("HEAVY-RECHECK-L left=" + left.key
                //        + " ll=" + ll2 + " lr=" + lr2 + " h=" + left.height);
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
                //System.err.println("RECHECK-WOULD-DESCEND-L leftRight=" + leftRight.key
                //        + " gl=" + gl + " gr=" + gr + " h=" + leftRight.height);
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
                    return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, rightRight);
                } else {
                    synchronized (rightRight){
                    rightRight.lockStructureStable();
                    try {
                        return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, rightRight);
                    } finally {
                        rightRight.unlockStructure();
                    }}
                }
            } else {
                synchronized (rightLeft){
                rightLeft.lockStructureStable();
                if (rightRight == null) {
                    try {
                        return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, rightRight);
                    } finally {
                        rightLeft.unlockStructure();
                    }
                } else {synchronized (rightRight){
                    rightRight.lockStructureStable();
                    try {
                        return rebalanceRightHeavyLockedImp1(parent, current, right, rightLeft, rightRight);
                    } finally {
                        rightRight.unlockStructure();
                        rightLeft.unlockStructure();
                    }
                }}}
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
            if (rl2 - rr2 > 1 || rl2 - rr2 < -1
                // do not check height:        || Math.max(rl2, rr2) + 1 != right.height
            ) {
                //System.err.println("HEAVY-RECHECK-R right=" + right.key
                //        + " rl=" + rl2 + " rr=" + rr2 + " h=" + right.height);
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
//                            System.err.println("RECHECK-WOULD-DESCEND-R rightLeft=" + rightLeft.key
//                                    + " gl=" + gl + " gr=" + gr + " h=" + rightLeft.height);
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
                System.err.println("not locked");
            }
            if (parent.left == oldChild) {
                parent.left = newChild;
            } else if (parent.right == oldChild) {
                parent.right = newChild;
            } else {
                throw new IllegalStateException("AVL rotation parent/child link changed while locked");
            }
            if (!newChild.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            newChild.parent = parent;
        }


        /// /////////////////////////////////////////////////

        @Override
        public boolean isOverRoot() {
            return this.parent == this;
        }

        @Override
        public int compareThisKeyTo(K keyToInsert) {
            return keyToInsert.compareTo(this.key);
        }


        public int deleteRecursiveNEW(Assigment<K, V> unblockParent, K keyToDelete) {
            return 1;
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
         * @return the detached node, retaining its key, value and stored height; or {@code null}
         *         when this node has no strict descendants
         * @throws IllegalStateException if this node is the root sentinel or is already detached
         */
        public Node<K, V> deleteSmallestDescendant() {
            return deleteExtremeDescendant(true);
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
         * @return the detached node, retaining its key, value and stored height; or {@code null}
         *         when this node has no strict descendants
         * @throws IllegalStateException if this node is the root sentinel or is already detached
         */
        public Node<K, V> deleteLargestDescendant() {
            return deleteExtremeDescendant(false);
        }

        /**
         * Shared mutation/repair handoff for both extreme-descendant directions.
         *
         * <p>The unlink helper releases every mutation lock before this method starts shared repair
         * at the candidate's former parent. Repair is invoked even when that parent's stored height
         * is unchanged, because its balance may have become invalid.</p>
         */
        private Node<K, V> deleteExtremeDescendant(boolean smallest) {
            ExtremeDeletionCommit<K, V> commit =
                    replaceNodeToDeleteByExtremeDescendant(smallest, null);
            if (commit == null) {
                return null;
            }
            Node<K, V> repairStart = commit.formerParent();
            repairStart.rebalanceRepairWithWriteLocksImpl(repairStart);
            return commit.removed();
        }

        /** Carries the former parent forward so shared repair can start there. */
        private record ExtremeDeletionCommit<K extends Comparable<K>, V>(
                Node<K, V> removed, Node<K, V> formerParent) {
        }

        /**
         * Performs an extreme-descendant deletion using the existing top-down locking protocol.
         *
         * <p>When {@code nodeToDelete} is {@code null}, this preserves the original 015 behavior:
         * it detaches the selected strict extreme descendant and returns that node with its former
         * parent as the repair start. When non-null, the receiver must be {@code nodeToDelete};
         * the smallest node in its right subtree (including the immediate right child) replaces it.
         * The successor is never detached: its target subtrees are installed first, it is pasted
         * at the target's former position, and only then is it cut from its old parent.</p>
         *
         * <p>All path and replacement nodes are acquired top-down and their reciprocal relations
         * are revalidated after potentially blocking acquisitions. Mutation locks are released
         * before the caller starts shared repair.</p>
         */
        private ExtremeDeletionCommit<K, V> replaceNodeToDeleteByExtremeDescendant(
                boolean smallest, Node<K, V> nodeToDelete) {
            if (this instanceof RootSentinel<?, ?>) {
                throw new IllegalStateException("root sentinel cannot delete a descendant");
            }

            int retryCount = 0;
            retry:
            while (true) {
                if (retryCount > 0) {
                    retryBackoff(retryCount);
                }

                java.util.ArrayList<Node<K, V>> lockedNodes = new java.util.ArrayList<>();
                try {
                    AbstractNode<K, V> observedParent = this.parent;
                    if (!(observedParent instanceof Node<?, ?>)) {
                        if (nodeToDelete != null) {
                            return null;
                        }
                        throw new IllegalStateException("detached node cannot delete a descendant");
                    }
                    @SuppressWarnings("unchecked")
                    Node<K, V> receiverParent = (Node<K, V>) observedParent;

                    lockStableAndRemember(receiverParent, lockedNodes);

                    // Validate before acquiring the receiver: a rotation may have made the
                    // observed parent a descendant, in which case waiting for this node would
                    // invert the current top-down lock order.
                    if (this.parent != receiverParent) {
                        if (this.parent == null && nodeToDelete != null) {
                            return null;
                        }
                        if (this.parent == null) {
                            throw new IllegalStateException("detached node cannot delete a descendant");
                        }
                        retryCount++;
                        continue retry;
                    }
                    if (!isDirectChild(receiverParent, this)) {
                        throw new IllegalStateException("receiver/parent links are not reciprocal");
                    }

                    lockStableAndRemember(this, lockedNodes);
                    if (this.parent != receiverParent || !isDirectChild(receiverParent, this)) {
                        if (this.parent == null && nodeToDelete != null) {
                            return null;
                        }
                        if (this.parent == null) {
                            throw new IllegalStateException("detached node cannot delete a descendant");
                        }
                        retryCount++;
                        continue retry;
                    }

                    Node<K, V> candidateParent = this;
                    if (nodeToDelete != null) {
                        if (nodeToDelete != this || this.left == null || this.right == null) {
                            return null;
                        }
                        // Lock the target's left subtree as well as the successor path.
                        lockStableAndRemember(this.left, lockedNodes);
                        if (this.left.parent != this || this.left != nodeToDelete.left) {
                            retryCount++;
                            continue retry;
                        }
                    }
                    Node<K, V> candidate = nodeToDelete != null
                            ? this.right
                            : (smallest
                                    ? (this.left != null ? this.left : this.right)
                                    : (this.right != null ? this.right : this.left));
                    if (candidate == null) {
                        return null;
                    }

                    // Keep every ancestor locked while acquiring the next node on the selected
                    // extreme path. This prevents a rotation or unlink from changing the path.
                    while (true) {
                        lockStableAndRemember(candidate, lockedNodes);
                        if (candidate.parent != candidateParent
                                || !isDirectChild(candidateParent, candidate)) {
                            throw new IllegalStateException(
                                    "extreme-descendant path is not reciprocal");
                        }

                        Node<K, V> next = nodeToDelete != null
                                ? candidate.left
                                : (smallest ? candidate.left : candidate.right);
                        if (next == null) {
                            break;
                        }
                        candidateParent = candidate;
                        candidate = next;
                    }

                    // The selected extreme has no outward child. Its only possible child is the
                    // replacement on the inward side (right for minimum, left for maximum).
                    Node<K, V> outwardChild = smallest ? candidate.left : candidate.right;
                    if (outwardChild != null
                            || candidate.parent != candidateParent
                            || !isDirectChild(candidateParent, candidate)) {
                        throw new IllegalStateException(
                                "extreme-descendant candidate changed while locked");
                    }
                    Node<K, V> replacement = smallest ? candidate.right : candidate.left;
                    if (replacement != null) {
                        lockStableAndRemember(replacement, lockedNodes);
                        Node<K, V> currentReplacement = smallest ? candidate.right : candidate.left;
                        if (currentReplacement != replacement || replacement.parent != candidate) {
                            throw new IllegalStateException(
                                    "extreme-descendant replacement link is not reciprocal");
                        }
                    }

                    boolean candidateWasLeft = candidateParent.left == candidate;
                    if (!candidateWasLeft && candidateParent.right != candidate) {
                        throw new IllegalStateException(
                                "candidate is no longer a child of its former parent");
                    }

                    if (nodeToDelete != null) {
                        Node<K, V> successor = candidate;
                        Node<K, V> successorParent = candidateParent;
                        Node<K, V> target = nodeToDelete;
                        Node<K, V> targetParent = receiverParent;
                        boolean directSuccessor = successorParent == target;

                        // Snapshot the old successor left spine before rewiring. After the cut,
                        // following left links from target.right no longer reaches successor:
                        // the final link has been replaced by successor's optional right child.
                        java.util.ArrayList<Node<K, V>> oldSuccessorLeftSpine = new java.util.ArrayList<>();
                        if (!directSuccessor) {
                            Node<K, V> spineNode = target.right;
                            while (spineNode != successor) {
                                if (spineNode == null) {
                                    throw new IllegalStateException(
                                            "successor is not reachable on the old right-subtree left spine");
                                }
                                oldSuccessorLeftSpine.add(spineNode);
                                spineNode = spineNode.left;
                            }
                        }

                        java.util.ArrayList<Node<K, V>> markedOwners = new java.util.ArrayList<>();
                        markDeleteOwner(targetParent, markedOwners);
                        markDeleteOwner(target, markedOwners);
                        markDeleteOwner(successor, markedOwners);
                        if (!directSuccessor) {
                            markDeleteOwner(successorParent, markedOwners);
                        }
                        // Every node whose accepted key range shrinks must be I2-marked
                        // before the transplant commit starts.
                        for (Node<K, V> spineNode : oldSuccessorLeftSpine) {
                            markDeleteOwner(spineNode, markedOwners);
                        }
                        try {
                            successor.left = target.left;
                            target.left.parent = successor;
                            if (!directSuccessor) {
                                successor.right = target.right;
                                target.right.parent = successor;
                            }

                            if (targetParent.left == target) {
                                targetParent.left = successor;
                            } else if (targetParent.right == target) {
                                targetParent.right = successor;
                            } else {
                                throw new IllegalStateException("target/parent edge changed while locked");
                            }
                            successor.parent = targetParent;

                            if (!directSuccessor) {
                                if (successorParent.left != successor) {
                                    throw new IllegalStateException(
                                            "successor is not a left child of its former parent");
                                }
                                successorParent.left = replacement;
                                if (replacement != null) {
                                    replacement.parent = successorParent;
                                }
                            }

                            // Invalidate the captured old left spine while every node is
                            // still locked and structurally marked (I2).
                            for (Node<K, V> spineNode : oldSuccessorLeftSpine) {
                                spineNode.lockedIncrementRangeShrinkGeneration();
                            }
                            successor.height = target.height;
                            target.parent = null;
                            target.left = null;
                            target.right = null;
                            Node<K, V> repairStart = directSuccessor ? successor : successorParent;
                            return new ExtremeDeletionCommit<>(target, repairStart);
                        } finally {
                            for (int i = markedOwners.size() - 1; i >= 0; i--) {
                                markedOwners.get(i).lockedMarkStructureOff();
                            }
                        }
                    }

                    // I2: mark the former parent only while replacing its child pointer. The
                    // replacement's parent link is updated under the same ownership window.
                    candidateParent.lockedMarkStructureOn();
                    try {
                        if (candidateWasLeft) {
                            candidateParent.left = replacement;
                        } else {
                            candidateParent.right = replacement;
                        }
                        if (replacement != null) {
                            replacement.parent = candidateParent;
                        }
                    } finally {
                        candidateParent.lockedMarkStructureOff();
                    }

                    // I2: clearing the candidate's only possible child pointer is a separate
                    // structural write and receives its own minimal mark window.
                    if (replacement != null) {
                        candidate.lockedMarkStructureOn();
                        try {
                            if (smallest) {
                                candidate.right = null;
                            } else {
                                candidate.left = null;
                            }
                        } finally {
                            candidate.lockedMarkStructureOff();
                        }
                    }
                    candidate.parent = null;

                    // Deliberately retain candidate.height and its key/value. The former parent
                    // is returned internally for the shared repair phase.
                    return new ExtremeDeletionCommit<>(candidate, candidateParent);
                } finally {
                    for (int i = lockedNodes.size() - 1; i >= 0; i--) {
                        Node<K, V> lockedNode = lockedNodes.get(i);
                        if (lockedNode.isStructureLockedByCurrentThread()) {
                            lockedNode.unlockStructure();
                        }
                    }
                }
            }
        }

        private static <K extends Comparable<K>, V> void lockStableAndRemember(
                Node<K, V> node, java.util.ArrayList<Node<K, V>> lockedNodes) {
            if (node.isStructureLockedByCurrentThread()) {
                throw new IllegalStateException("delete cannot acquire a structure lock it already owns");
            }
            node.lockStructureStable();
            lockedNodes.add(node);
        }

        private static <K extends Comparable<K>, V> void markDeleteOwner(
                Node<K, V> node, java.util.ArrayList<Node<K, V>> markedOwners) {
            if (!markedOwners.contains(node)) {
                node.lockedMarkStructureOn();
                markedOwners.add(node);
            }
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
                Node<K, V> oldLeft = null;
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
                Node<K, V> oldRight = null;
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
                System.err.println("not locked");
            }
            Node<K, V> rightLeft = right.left;
            if (!current.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            current.right = rightLeft;
            if (rightLeft != null) {
                if (!rightLeft.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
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
                System.err.println("not locked");
            }
            Node<K, V> leftRight = left.right;
            if (!current.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            current.left = leftRight;
            if (leftRight != null) {
                if (!leftRight.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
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
                System.err.println("not locked");
            }
            Node<K, V> middleLeft = leftRight.left;
            Node<K, V> middleRight = leftRight.right;

            if (!left.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            left.right = middleLeft;
            if (middleLeft != null) {
                if (!middleLeft.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
                }
                middleLeft.parent = left;
            }
            if (!current.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            current.left = middleRight;
            if (middleRight != null) {
                if (!middleRight.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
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
                System.err.println("not locked");
            }
            Node<K, V> middleLeft = rightLeft.left;
            Node<K, V> middleRight = rightLeft.right;

            if (!current.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            current.right = middleLeft;
            if (middleLeft != null) {
                if (!middleLeft.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
                }
                middleLeft.parent = current;
            }
            if (!right.isStructureLockedByCurrentThread()) {
                System.err.println("not locked");
            }
            right.left = middleRight;
            if (middleRight != null) {
                if (!middleRight.isStructureLockedByCurrentThread()) {
                    System.err.println("not locked");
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

////////////////////////////////////////////////////
    }

    public static abstract class AbstractNode<K extends Comparable<K>, V> implements Entry<K, V> {

        public final K key;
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

    @FunctionalInterface
    interface Assigment<K extends Comparable<K>, V> {
        void assign(Node<K, V> newNode);
    }

    public static class RootSentinel<K extends Comparable<K>, V> extends Node<K, V> {

        protected RootSentinel(Node<K, V> parent, Node<K, V> left, K key, V value, Node<K, V> right, int height) {
            super(parent, left, key, value, right, height);
        }

        //public int insertRecursiveNEW2(String path, NodeBlocker<K, V> blocker, OperationInt makeThisParentsChild, K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {

        //    return 0;
        //}

        @Override
        public int compareThisKeyTo(K keyToInsert) {
            return 1;
        }

        public int recursiveSize() { // TODO use TreeIterable.size() instead of this
            if(this.right == null){
                return 0;
            }
            return this.right.recursiveSize();
        }

    }

    public static abstract class AbstractTree<K extends Comparable<K>, V> {

        public volatile RootSentinel<K, V> rootSentinel;

        public AbstractTree() {
            this(new RootSentinel<>(null, null, null, null, null, 1));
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

        public void insertOrReplace(K keyToInsert, ValueFactory<V> valueFactory) {
            insertOptimistically(keyToInsert, valueFactory, null);
        }

        public void insertOrUpdate(K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {
            if (valueUpdate == null) {
                throw new IllegalArgumentException("valueUpdate must not be null");
            }
            insertOptimistically(keyToInsert, valueFactory, valueUpdate);
        }

        /**
         * Deletes and returns the node holding {@code keyToDelete}, or {@code null} if absent.
         * The returned node is detached and retains its key, value and pre-delete stored height.
         */
        public Node<K, V> delete(K keyToDelete) {
            if (keyToDelete == null) {
                return null;
            }

            int retryCount = 0;
            while (true) {
                if (retryCount > 0) {
                    Node.retryBackoff(retryCount);
                }
                OptimisticInsertTraversalState<K, V> state =
                        new OptimisticInsertTraversalState<>();
                if (!optimisticSearch(keyToDelete, state)) {
                    return null;
                }

                Node<K, V> target = state.current;
                if (target.left != null && target.right != null) {
                    Node.ExtremeDeletionCommit<K, V> commit =
                            target.replaceNodeToDeleteByExtremeDescendant(true, target);
                    if (commit == null) {
                        retryCount++;
                        continue;
                    }
                    Node<K, V> repairStart = commit.formerParent();
                    repairStart.rebalanceRepairWithWriteLocksImpl(repairStart);
                    return commit.removed();
                }

                Node<K, V> observedParent = state.expectedParent;
                boolean expectedLeft = state.expectedLeft;

                java.util.ArrayList<Node<K, V>> lockedNodes = new java.util.ArrayList<>();
                Node<K, V> repairStart = null;
                Node<K, V> removed = null;
                boolean commitCompleted = false;
                try {
                    if (!(observedParent instanceof Node<?, ?>)) {
                        retryCount++;
                        continue;
                    }

                    lockStableAndRememberDelete(observedParent, lockedNodes);
                    if (target.parent != observedParent
                            || !isExpectedChild(observedParent, target, expectedLeft)) {
                        retryCount++;
                        continue;
                    }

                    lockStableAndRememberDelete(target, lockedNodes);
                    if (target.parent != observedParent
                            || !isExpectedChild(observedParent, target, expectedLeft)
                            || target.parent == null) {
                        retryCount++;
                        continue;
                    }

                    if (target.left != null) {
                        Node<K, V> left = target.left;
                        lockStableAndRememberDelete(left, lockedNodes);
                        if (left.parent != target || target.left != left) {
                            retryCount++;
                            continue;
                        }
                    }
                    if (target.right != null) {
                        Node<K, V> right = target.right;
                        lockStableAndRememberDelete(right, lockedNodes);
                        if (right.parent != target || target.right != right) {
                            retryCount++;
                            continue;
                        }
                    }

                    if (target.left != null && target.right != null) {
                        // The optimistic snapshot saw at most one child, but the topology changed
                        // before locking. Release this lock set and retry through the shared
                        // extreme-replacement operation; never fall back to a second transplant.
                        retryCount++;
                        continue;
                    }
                    Node<K, V> survivingChild = target.left != null
                            ? target.left : target.right;
                    repairStart = observedParent;
                    commitAtMostOneChildDelete(target, observedParent, survivingChild,
                            expectedLeft);
                    removed = target;
                    commitCompleted = true;
                    return removed;
                } finally {
                    for (int i = lockedNodes.size() - 1; i >= 0; i--) {
                        Node<K, V> lockedNode = lockedNodes.get(i);
                        if (lockedNode.isStructureLockedByCurrentThread()) {
                            lockedNode.unlockStructure();
                        }
                    }
                    if (commitCompleted) {
                        repairStart.rebalanceRepairWithWriteLocksImpl(repairStart);
                    }
                }
            }
        }

        private static <K extends Comparable<K>, V> void lockStableAndRememberDelete(
                Node<K, V> node, java.util.ArrayList<Node<K, V>> lockedNodes) {
            if (node.isStructureLockedByCurrentThread()) {
                throw new IllegalStateException("delete cannot acquire a structure lock it already owns");
            }
            node.lockStructureStable();
            lockedNodes.add(node);
        }

        private void commitAtMostOneChildDelete(
                Node<K, V> target, Node<K, V> formerParent,
                Node<K, V> survivingChild, boolean targetWasLeft) {
            java.util.ArrayList<Node<K, V>> markedOwners = new java.util.ArrayList<>();
            markDeleteOwner(formerParent, markedOwners);
            if (survivingChild != null) {
                markDeleteOwner(target, markedOwners);
            }
            try {
                if (targetWasLeft) {
                    formerParent.left = survivingChild;
                } else {
                    formerParent.right = survivingChild;
                }
                if (survivingChild != null) {
                    survivingChild.parent = formerParent;
                    if (target.left == survivingChild) {
                        target.left = null;
                    } else {
                        target.right = null;
                    }
                }
                target.parent = null;
            } finally {
                for (int i = markedOwners.size() - 1; i >= 0; i--) {
                    markedOwners.get(i).lockedMarkStructureOff();
                }
            }
        }

        private static <K extends Comparable<K>, V> void markDeleteOwner(
                Node<K, V> node, java.util.ArrayList<Node<K, V>> markedOwners) {
            if (!markedOwners.contains(node)) {
                node.lockedMarkStructureOn();
                markedOwners.add(node);
            }
        }

        private static boolean isDirectChild(Node<?, ?> parent, Node<?, ?> child) {
            return child.parent == parent
                    && (parent.left == child || parent.right == child);
        }

        /**
         * @deprecated use {@link #insertOrUpdate(Comparable, ValueFactory, ValueUpdate)}
         */
        @Deprecated
        public void insert(K keyToInsert, ValueFactory<V> valueFactory, ValueUpdate<V> valueUpdate) {
            this.insertOrUpdate(keyToInsert, valueFactory, valueUpdate);
        }

        private static boolean isExpectedChild(Node<?, ?> parent, Node<?, ?> child, boolean expectedLeft) {
            return child.parent == parent && (expectedLeft ? parent.left == child : parent.right == child);
        }

        private static long structureVersionOf(Node<?, ?> node) {
            return node.structureVersion;
        }

        private static final class OptimisticTraversalAnchor<K extends Comparable<K>, V> {
            private final Node<K, V> current;
            private final Node<K, V> parent;
            private final long parentVersion;
            private final int currentRangeShrinkGeneration;
            private final int parentRangeShrinkGeneration;
            private final boolean currentIsLeft;

            private OptimisticTraversalAnchor(Node<K, V> current, Node<K, V> parent, long parentVersion,
                                              int currentRangeShrinkGeneration, int parentRangeShrinkGeneration, boolean currentIsLeft) {
                this.current = current;
                this.parent = parent;
                this.parentVersion = parentVersion;
                this.currentRangeShrinkGeneration = currentRangeShrinkGeneration;
                this.parentRangeShrinkGeneration = parentRangeShrinkGeneration;
                this.currentIsLeft = currentIsLeft;
            }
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
            int insertRetryCount = 0;

            retryInsertAtRoot:
            while (true) {
                if (!state.resume) {
                long rootVersion = structureVersionOf(this.rootSentinel);
                if ((rootVersion & 1L) != 0L) {
                    retryRootBusy(++insertRetryCount);
                    continue;
                }

                state.current = this.rootSentinel.right;
                state.expectedCurrentRangeShrinkGeneration =
                        state.current == null ? 0 : state.current.rangeShrinkGeneration;
                if (structureVersionOf(this.rootSentinel) != rootVersion) {
                    retryEdgeChanged(++insertRetryCount);
                    continue;
                }

                if (state.current == null) {
                    state.rootVersion = rootVersion;
                    return false;
                }

                state.expectedParent = this.rootSentinel;
                state.expectedParentVersion = rootVersion;
                state.expectedParentRangeShrinkGeneration = 0;
                state.expectedLeft = false;
                state.expectedGrandParent = null;
                state.expectedGrandParentRangeShrinkGeneration = 0;
                state.expectedGreatGrandParent = null;
                state.expectedGreatGrandParentRangeShrinkGeneration = 0;
                }
                state.resume = false;
                while (true) {
                    long currentVersion = state.current.structureVersion;
                    if ((currentVersion & 1L) != 0L) {
                        retryNodeBusy(++insertRetryCount);
                        continue;
                    }

                    int currentRangeShrinkGeneration = state.current.rangeShrinkGeneration;

                    if (structureVersionOf(state.expectedParent) != state.expectedParentVersion) {
                        retryEdgeChanged(++insertRetryCount);
                        OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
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

                    if (!isExpectedChild(state.expectedParent, state.current, state.expectedLeft)) {
                        retryEdgeChanged(++insertRetryCount);
                        OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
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

                    int cmp = keyToFind.compareTo(state.current.key);
                    Node<K, V> selectedChild = cmp < 0 ? state.current.left : cmp > 0 ? state.current.right : null;
                    int childRangeShrinkGeneration =
                            selectedChild == null ? 0 : selectedChild.rangeShrinkGeneration;

                    // cmp and selectedChild came from an optimistic snapshot of state.current;
                    // this version recheck closes the race before acting on that snapshot.
                    if (state.current.structureVersion != currentVersion) {
                        retryEdgeChanged(++insertRetryCount);
                        if (state.current.rangeShrinkGeneration == state.expectedCurrentRangeShrinkGeneration) {
                            continue;
                        }
                        OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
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

                    if (structureVersionOf(state.expectedParent) != state.expectedParentVersion) {
                        retryEdgeChanged(++insertRetryCount);
                        OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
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

                    if (cmp == 0) {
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

            retryInsertAtRoot:
            while (true) {
                if (optimisticSearch(keyToInsert, state)) {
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
                    synchronized (this.rootSentinel){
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
                    }}
                }

                // Publication retries resume the descent at the (recovered) state unless a restart at the root is needed.
                state.resume = true;
                {
                    Node<K, V> recoveredTraversalTarget = null;
                    //try {
                        //synchronized (state.current) {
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
                                    continue retryInsertAtRoot;
                                }
                                // In both recovery branches below, state.current is still the structure-owned node.
                                // recoveredTraversalTarget carries the next traversal cursor; finally unlocks state.current first, then applies that handoff.
                                recoveredTraversalTarget = anchor.current;
                                state.applyRecoveredAnchor(anchor);
                                continue;
                            }
                            if (structureVersionOf(state.expectedParent) != state.expectedParentVersion
                                    || !isExpectedChild(state.expectedParent, state.current, state.expectedLeft)) {
                                retryAfterPublicationValidation(++insertRetryCount);
                                OptimisticTraversalAnchor<K, V> anchor = findRecoveryAnchor(
                                        state.expectedParent, state.expectedParentRangeShrinkGeneration,
                                        state.expectedGrandParent, state.expectedGrandParentRangeShrinkGeneration,
                                        state.expectedGreatGrandParent, state.expectedGreatGrandParentRangeShrinkGeneration,
                                        null, 0);
                                if (anchor == null) {
                                    state.resume = false;
                                    continue retryInsertAtRoot;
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

                            Node<K, V> inserted = Node.create(state.current, keyToInsert, valueFactory);
                            state.current.lockedMarkStructureOn();
                            if (cmp < 0) {
                                state.current.publishChildLocked(inserted, true);
                            } else {
                                state.current.publishChildLocked(inserted, false);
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
                        //}
                    //}finally {

                    //}
                }
            }
        }

        // hand over hand

        public int deleteRecursiveNEW(K keyToDelete) {
            this.rootSentinel.deleteRecursiveNEW((theSuccessor) -> {
                synchronized (this) {
                }
            }, keyToDelete);
            return 0;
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
