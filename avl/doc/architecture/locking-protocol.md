
  ## AvlTree2mfr2 locking protocol

  Start with [avl-tree-architecture.md](architecture.md). Repair semantics: [repair-convergence.md](repair-convergence.md). Constraints: [../KIs/known-issues.md](../KIs/known-issues.md).

  ### Status

  This document describes the accepted **Option A** protocol after cleanup of the rejected lexical-ownership experiment, updated for branch 011:

  - Production paths acquire only stable ownership.
  - Production paths mark structure explicitly, and only around child-pointer writes (invariant I2, see [ADR](../ADRs/ADR002-structural-marking-only-for-pointer-writes.md)).

  ### Synchronization domains

  Each node has two independent domains:
  - **Value domain:** nodeValueLock serializes updates of the same node value.
  - **Structure domain:** the node's intrinsic monitor coordinates explicit non-reentrant structure ownership through writeOwnerThread, wait(), and notifyAll().
  Value update and structural repair/rotation may overlap on the same node because they use independent synchronization domains. Extreme-descendant deletion adds structural retirement without changing node keys or moving values between objects: the detached object keeps its identity and payload, but it is no longer a live tree member. The value lock is not a node-lifetime pin. Tree-level optimistic lookups have snapshot semantics; a returned node reference may be detached by the time its caller uses it.

  ### Why repair still uses outer `synchronized(node)` blocks

  The outer `synchronized(parent)` and `synchronized(current)` blocks are a **performance workaround**. They do not provide a second correctness guarantee and have no separate algorithmic responsibility.

  Without them, many repair threads repeatedly reach `lockStructureStable()` and use the expensive `wait()` / `notifyAll()` path. Removing the outer blocks passed correctness tests but caused a large `parallel-create` regression, so they were restored.

  ```text
  synchronized(node)
      reduce how often repair contenders reach the expensive wait path

  lockStructureStable(node) / unlockStructure(node)
      current structural ownership mechanism
  ```

  Do not describe the outer monitor as "admission control". Its only established reason for remaining is measured performance.

  ### Structure ownership states
  UNOWNED
    ├─ lockStructureStable() → STABLE\_EXCLUSIVE, version remains even
    └─ lockStructureWrite()  → STRUCTURAL\_MUTATION, version becomes odd
  STABLE\_EXCLUSIVE
    └─ lockedMarkStructureOn() → STRUCTURAL\_MUTATION, even → odd
  STRUCTURAL\_MUTATION
    ├─ lockedMarkStructureOff() → STABLE\_EXCLUSIVE, odd → even
    └─ unlockStructure()        → UNOWNED, odd → even
  STABLE\_EXCLUSIVE
    └─ unlockStructure() → UNOWNED
  Structure ownership is non-reentrant. Nested acquisition by the current owner fails fast.
  structureVersion parity is the only structural-marking state. No separate marking flag exists.
  Since branch 011, production code acquires only `lockStructureStable()` and enters STRUCTURAL\_MUTATION exclusively via `lockedMarkStructureOn()` around child-pointer writes. `lockStructureWrite()` has no production caller; it is retained for test support (`RotationStressTreeSupport`).

  ### Repair protocol

  ```text
  synchronized(parent)          performance workaround
  → lockStructureStable(parent) structural ownership
  → synchronized(current)       performance workaround
  → lockStructureStable(current)
  → validate relation
  → fast path: height correction only, no marking
  → otherwise: synchronized + lockStructureStable(children, grandchildren, pivot children)
  → validate rotation inputs; descend if invalid (no marking)
  → rotation only: mark parent, current, heavy child (+pivot) → rotate → mark off
  → calculate continuation (incl. early stop) under stable ownership
  → unlock descendants, current, and parent
  → exit monitors
  ```

  Correctness currently comes from explicit structural ownership. The outer monitors remain only because removing them made repair enter the expensive ownership wait path more often and caused a large `parallel-create` regression.

  The rejected Stage 3 experiment removed explicit stable ownership while explicit writers could still retain ownership beyond monitor exit. Repair then encountered already-odd nodes, threw `structure mutation is already marked`, and stalled.

  ### Extreme-descendant unlink protocol

  `Node.deleteSmallestDescendant()` and `Node.deleteLargestDescendant()` use the same structural ownership protocol with mirrored path directions. They do not acquire a tree-wide gate.

  ```text
  observe receiver.parent
  → lock receiver parent
  → revalidate receiver/parent edge before locking receiver
  → lock receiver
  → follow and lock the selected extreme path top-down
  → lock the optional inward replacement child
  → revalidate each reciprocal edge after acquisition
  → mark former parent → replace its child pointer → update replacement.parent → mark off
  → if replacement exists: mark candidate → clear candidate's inward child pointer → mark off
  → candidate.parent = null
  → unlock every acquired node in reverse order
  → start shared repair at the candidate's former parent
  ```

  The receiver's parent is acquired before the receiver because a rotation may move the receiver between the initial parent read and lock acquisition. The relationship is checked while holding the observed parent and before waiting for the receiver. If it changed, the operation releases and retries. The rest of the path is locked top-down, with each relation checked after the potentially blocking child acquisition.

  The former parent is the writer of the live edge that removes the candidate. Its child-pointer replacement is enclosed by that parent's I2 mark window. If an inward replacement exists, changing the candidate's own child pointer is a separate I2-marked write on the candidate. Updating `replacement.parent` accompanies the former parent's marked child-pointer change; setting `candidate.parent = null` does not itself require I2 marking because `parent` is not a child pointer. The candidate's key, value, and stored height are retained; after commit its three topology links are null.

  All unlink locks are released before repair begins. The operation passes the candidate's former parent to `rebalanceRepairWithWriteLocksImpl`, including when the stored height there is unchanged. The local balance may still have become invalid. If an older repair had selected the candidate as its next cursor, the unlinker's repair at the former parent takes over the live-tree obligation; the older cursor observes `parent == null` and terminates. This handoff is scoped to the one-child extreme-removal shape and must not be generalized to arbitrary deletion.

  The documented overlap for extreme-descendant operations is with inserts and other extreme-descendant deletions. Arbitrary-key deletion is implemented with the same node-local ownership discipline, but its additional concurrent schedules remain under validation. The tree-level `findNodeInTree` / `findInTree` APIs may overlap as optimistic snapshot lookups, but do not pin node lifetime. Direct `Node.find` and live `AvlMap` iterators still require external synchronization with structural mutation. `AvlMap.remove` and `AvlMap.clear` remain unsupported; these node-level operations do not make the map a fully deletable map.

  ### Arbitrary-key delete protocol

  `AbstractTree.delete(K)` reuses `optimisticSearch()` and then validates the found target's
  observed parent/child relation under stable structure ownership. Its lock order is top-down:

  ```text
  observed target parent
  → target
  → target.left, then target.right (when present)
  → descend target.right's left spine, locking each successor-path node
  → lock successor.right (when present)
  ```

  The target-parent edge is revalidated before waiting for the target lock and again after
  acquisition. Every potentially blocking child acquisition is followed by reciprocal
  parent/child validation. A stale target or successor path causes release and retry rather than
  continuing with an obsolete relationship. No tree-wide structural-operation gate is used.

  A leaf/one-child delete replaces the target edge at its former parent. For two children, the
  in-order successor is the minimum of `target.right`, inclusive of that subtree root. The
  successor receives the target's subtrees first, is attached at the target's former parent second,
and if it is deeper, is then cut from
  its former parent's left edge before the target's left and right subtrees are attached beneath it.
  The successor's optional right child is reconnected at its former position during the final cut.
The target is detached
  without copying key or value data.

  I2 marking spans the complete pointer commit. The marked owners include the target's former
  parent and target, the successor, the successor's former parent when distinct, and each node on
  the old successor left spine whose `rangeShrinkGeneration` is incremented. The direct-successor
  case does not have a deeper spine. Parent-field changes do not independently require I2 marking.
  The successor receives the target's stored height before the commit ends.

  All mutation locks are released in reverse acquisition order before repair starts. Repair begins
  at the target's former parent for a leaf/one-child case, the successor's former parent for a deep
  successor, and the successor itself for a direct successor. The detached target retains its key,
  value, and pre-delete stored height, with all three topology links cleared.

  The deterministic validation currently demonstrates the key-range restart for an insert in the
  interval between target and successor, plus deterministic same-key, ancestor/descendant,
successor-path, delete-vs-insert, delete-vs-rotation, and optimistic lookup interleavings recorded
in `AvlTreePhase4ConcurrencyInterleavingsTest`. The owner also reports 127 passing tests in
`AvlTreeConcurrencyDeleteStressTest`. These are exercised schedules, not proof of every possible
concurrent execution; KI005 remains open for broader guarantees and API/iterator scope.

  ### Structural marking

  Rotations, publications, extreme-descendant unlinks, and arbitrary-key delete commits use the explicit-owner methods `lockedMarkStructureOn()` and `lockedMarkStructureOff()`.
  These require writeOwnerThread == Thread.currentThread() and validate version parity.
  Invariant I2: a node is marked exactly while its child pointers are written or its rangeShrinkGeneration is raised. Heights and parent fields need no marking. Test nodes verify the marks before every rotation, publication, and extreme-descendant unlink (`isStructureMarkedByCurrentThread()`).
  The transient monitorMarkStructureOn/Off() experiment has been removed. Monitor ownership alone is not a sufficient structural-ownership contract in the hybrid protocol.
  lockedMarkStructureOff() remains intentional. It ends optimistic-traversal invalidation immediately after topology mutation while stable ownership remains held for post-rebalance continuation analysis.

  ### Optimistic insertion

  Insertion traverses without locks and validates:
  - even and unchanged structureVersion;
  - parent-child direction and reverse parent relation;
  - rangeShrinkGeneration for recovery anchors.
  Before child publication it acquires lockStructureStable(). It repeats target-version (unchanged), parent, relation, and empty-edge validation, and runs the value factory once. Only the child-pointer write is marked.

  ### Value update

  Existing-key updates synchronize only on nodeValueLock:synchronized (node.nodeValueLock) {
      node.value = valueUpdate.update(node.value);
  }
  This preserves exactly-once callback execution and prevents lost updates while remaining independent from structure ownership.

  ### Waiting and release

  writeOwnerThread represents non-lexical ownership. The intrinsic node monitor provides atomic owner transitions and the waiter set.
  notifyAll() remains required by the current predicate-loop protocol. Clearing writeOwnerThread does not wake waiters. Replacing notifyAll() would require a deliberate waiter-queue redesign.
  Interruption does not cancel acquisition. Interrupt status is restored after ownership has been obtained.

  ### Current state and long-term simplification direction

  Retain for now:
  - the outer repair monitors as a measured performance workaround;
  - `lockStructureStable()`;
  - `lockStructureWrite()` (test support only since branch 011);
  - `unlockStructure()`;
  - `writeOwnerThread`;
  - `structureVersion` and `rangeShrinkGeneration`;
  - `notifyAll()`;
  - explicit descendant structure locks.

  This is not the desired final locking shape. The longer-term goal is to return to one simple intrinsic-lock model where possible, without hand-over-hand ownership transfer and without separate read-lock machinery. If ownership no longer needs to outlive a lexical `synchronized` scope, most `lock...()` / `try` / `finally` / `unlock...()` scaffolding can disappear.

  Progress toward that goal already includes:

  1. migration away from `ReentrantLock`;
  2. removal of the obsolete read locks;
  3. repair correctness after KI001;
  4. version-silent ownership by default, with marking only around pointer writes (branch 011).

  Further simplification must preserve KI001 convergence behavior and first prove that the remaining ownership handoff is unnecessary. Until then, document the outer `synchronized(...)` scopes honestly as a performance workaround, not as an independent lock responsibility.

  ### Why mutation marking ends before repair ownership

  Odd structureVersion parity announces that topology may be changing. Once links and affected heights are published consistently, keeping the version odd would make optimistic inserts reject a stable topology for longer than necessary.
  Repair nevertheless retains stable exclusive ownership while selecting continuation. This prevents another structural writer from changing the inspected neighborhood before the remaining repair obligation is classified.

  ```text
  stable ownership acquired
          |
  mark odd -> mutate topology -> mark even
                                   |
                                   v
                       continuation analysis
                                   |
                           release ownership
  ```

  Marking and ownership deliberately have different lifetimes: marking protects optimistic readers from mutation; ownership protects repair's post-mutation reasoning from other writers.

  ### Why structure ownership is non-reentrant

  Every acquisition has one release scope and one responsibility for restoring even parity. Reentrancy would obscure whether a nested caller inherited stable or marked ownership, which call must end mutation marking, and which call may finally wake waiters. Failing fast makes ownership mistakes visible instead of converting them into parity or release bugs.

  ### Why notifyAll() is used

  Waiters share one monitor and recheck the predicate writeOwnerThread == null. They are not classified by operation type, node role, or acquisition mode. Clearing the owner field does not wake any waiter, and notify() could repeatedly wake a thread that cannot make useful progress while leaving other eligible waiters asleep. notifyAll() wakes the predicate wait set; each thread then competes and revalidates normally.

  ### Why interruption does not cancel acquisition

  The current protocol treats structure acquisition as part of an operation that must reach a cleanup-safe ownership boundary. An interrupt observed while waiting is remembered, acquisition continues, and interrupt status is restored after ownership is obtained. This avoids introducing a partially cancelled acquisition path into publication or repair cleanup. Changing this policy requires an explicit cancellation contract for every caller.

## KI010: delayed sequential extraction-spine invalidation (2026-12-11)

This section supersedes the earlier arbitrary-key deletion statement that all old-spine nodes stay I2-marked for the entire commit. The deep extraction path is acquired with `lockStructureStable()` top-down, validating each child relation; intermediate nodes retain even versions during acquisition. The target parent, target, extreme and extreme's former parent are the critical marked nodes. The transplant occurs while they remain marked. Then each other old-spine node is individually marked, its `rangeShrinkGeneration` incremented, and unmarked. Only after every required increment do the critical markings end and all stable locks release. Direct-successor deletion has no deeper extraction spine. The predecessor direction is symmetric.

I2 continues to mean odd version during child-pointer writes **or** RSG increments; stable ownership alone does not mark a node. The operation is a sequence of node-local steps, not one atomic multi-node mark. The existing shared repair starts after mutation locks release. Temporary test-only global hooks introduced to observe contention were removed before the final focused regression run.
