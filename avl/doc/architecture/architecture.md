## Concurrent AVL tree architecture

This is the entry point for `AvlTree`. It states the global model and delegates mechanisms and rationale to specialized
documents.

### Insert lifecycle (three phases)

- **Optimistic descent:** insert and find read volatile topology without structure ownership. Both use the same search
  phase (`optimisticSearch`), which ends either at the node holding the key or at the validated empty edge where the key
  would be published. Find stops after the search phase and performs no publication or repair.
- **Publication commit:** at an empty edge, insert acquires stable, version-silent ownership of the target and
  revalidates. It creates the value exactly once, marks the target only while writing the child pointer, and publishes
  one fresh leaf.
- **Repair convergence:** if the target's height changed, the operation leaves the insert phase. It repairs from the
  target upward and discharges or transfers repair responsibility.

### Deletion lifecycles

#### Extreme-descendant deletion lifecycle

`AvlTree.Node` also exposes `deleteSmallestDescendant()` and `deleteLargestDescendant()`. These are deliberately
narrower than arbitrary-key deletion: each removes one **strict descendant** of the receiver, and the selected extreme
has at most one child. They do not implement `Map.remove`, `Map.clear`, or general `delete(key)`; those APIs remain
unsupported/incomplete.

A successful operation follows this sequence:

1. Reject a root sentinel or an already detached receiver. If the receiver has no strict descendant, return `null`
   without mutation or repair.
2. Acquire stable structure ownership top-down: receiver's parent, receiver, the selected extreme path, and the
   candidate's optional inward replacement child. Revalidate every parent/child relation after a potentially blocking
   acquisition. If the sampled receiver-parent relation became stale before the receiver lock is acquired, release and
   retry rather than acquiring out of order.
3. Replace the candidate's edge at its former parent with its only possible child (right child for the minimum, left
   child for the maximum). Do not copy keys or values between nodes.
4. Mark the former parent only around its child-pointer write (I2); if the candidate's inward child pointer is cleared,
   mark the candidate around that child-pointer write as well. Update reciprocal parent links while the corresponding
   stable ownership is held, then set the candidate's `parent` to `null`.
5. Retain the detached node's key, value, and pre-removal stored height; clear its parent and child links. Release all
   mutation locks in reverse acquisition order.
6. Start the shared repair algorithm at the candidate's former parent, after the unlink locks have been released. Repair
   is invoked even if that parent's stored height is numerically unchanged, because its balance may have become invalid.
   Return the detached node only after repair completes.

The structural unlink is protected by node-local ownership and I2 marking; there is no per-tree structural-operation
gate. The supported overlap target for these two node operations includes ordinary inserts, other extreme-descendant
deletions, and optimistic tree-level `findNodeInTree` / `findInTree` lookups. Those lookups are snapshot-based and do
not pin a returned node's lifetime. Direct recursive `Node.find` and live iterators of `AvlMap` and `AvlSet` are not
safe to use concurrently with structural mutation; see [optimistic lookup](optimistic-traversal.md) and
[collection traversal](value-semantics.md#collection-traversal-and-views). The delete protocol below describes
arbitrary-key deletion separately from these node operations.

Active repair generally has priority over optimistic insert: invalidated traversal retries or recovers. Insert
publication is the narrow insert-side exception because it creates a fresh node and therefore a repair obligation.
Extreme-descendant deletion is a separate, top-down structural commit protected by node-local ownership; it creates its
repair obligation at the candidate's former parent after the unlink locks are released.

#### Arbitrary-key deletion lifecycle

`AbstractTree.delete(K)` is the tree-level arbitrary-key deletion primitive. It reuses
`optimisticSearch()`; a missing key (and a null key) returns `null` without mutation. A successful
call returns the detached target node after the shared repair handoff has completed. The detached
node retains its key, value, and pre-delete stored height; its `parent`, `left`, and `right`
references are cleared.

The operation validates the target's observed parent edge under stable structure ownership and
retries the optimistic search if that edge changed. It locks from the target's parent to the target,
then the target's child roots, and, for a two-child target, follows the left spine of the right
subtree top-down to the inclusive in-order successor. The successor is the minimum of
`target.right`, so it may be the direct right child. Node identity is preserved: the successor
object is transplanted; its key and value are not copied into the target.

For a leaf or one-child target, the former parent's child edge is replaced directly. For a
two-child target, the successor's target subtrees are installed first, it is pasted at the target's former parent
second, and it is cut from its old position last. This sequence runs inside the fully locked,
I2-marked commit. The combined
pointer commit is protected by I2 marks on every child-pointer owner. A deep successor transplant
also increments `rangeShrinkGeneration` on the old left spine from `target.right` through the
successor's former parent, excluding the successor.

All mutation locks are released before repair starts. The repair seed is the target's former
parent for a leaf/one-child deletion, the successor's former parent for a deeper successor, and
the successor itself for a direct successor. The shared repair convergence algorithm is reused;
there is no delete-specific repair loop and no tree-wide structural gate.

This primitive does not wire `AvlMap.remove`, `AvlMap.clear`, or bulk collection-removal APIs.
The concurrency validation includes deterministic successor-range restart and the owner-reported
127-test `AvlTreeConcurrencyDeleteStressTest` run (0 failures/errors/skips). It does not constitute a
full-suite run or a proof of all possible interleaving. The validation also covers
same-key delete overlap. Other delete-vs-delete combinations, delete-vs-rotation schedules, and
optimistic lookup overlap during the transplant remain explicit validation work.

### Shared repair convergence

Repair is not the private upward unwind of one insertion. Concurrent publications and rotations may expose temporarily
invalid nodes. A repair iteration must complete, ascend, retry, or transfer responsibility downward.

A run stops at the first consistent, unchanged ancestor, provided that:

- it has already changed something;
- it ascended to that node;
- it deferred no obligation.

A deferred obligation (descent to an invalid rotation input, or a retry after a rotation) makes the run continue to the
root. See [repair-convergence.md](repair-convergence.md) for the full continuation and termination model.

### Invariants

**Always required**

- ownership is released by its owner;
- completed mutation windows leave `structureVersion` even;
- **I2:** `structureVersion` is odd exactly while the node's child pointers are written or its `rangeShrinkGeneration`
  is raised;
- **I4:** whoever writes a node's height or child pointers checks that node's parent under lock or continues there;
- every repair obligation is completed or explicitly transferred.

**Temporarily allowed during convergence**

- stored height may lag a concurrent publication;
- a reachable node may be unbalanced;
- a heavy child or inner grandchild may be an invalid rotation input;
- repair invocations may discover overlapping work.

**Required after quiescence**

- stored and recursively computed heights agree;
- balance is in `[-1, 1]`;
- parent/child links in the live tree are bidirectionally consistent;
- every successfully removed extreme candidate or arbitrary-delete target is detached (`parent`, `left`, and `right` are
  `null`) while retaining its key, value, and former stored height;
- structural mutation versions are even.

### Mechanism boundaries

- `structureVersion` validates topology snapshots; it does not prove balance or repair completion. Stable ownership
  never changes it (I2).
- `rangeShrinkGeneration` invalidates optimistic recovery anchors whose accepted key range shrank; rotations and deep
  in-order-successor transplants increment it for affected nodes. It is not repair state.
- intrinsic node monitors make ownership transitions atomic and host the waiters; the outer `synchronized` blocks in
  repair are a measured performance workaround.
- `writeOwnerThread` is explicit non-reentrant structure ownership.
- `nodeValueLock` serializes atomic value updates.

### Documentation map

- [tree-structure.md](tree-structure.md): root sentinel, stable node identity, parent links, rotations, and
  detached-node lifecycle.
- [optimistic-traversal.md](optimistic-traversal.md): snapshot validation, recovery anchors, generations, and relation
  revalidation.
- [repair-convergence.md](repair-convergence.md): repair start, responsibility transfer, downward repair, and
  termination.
- [value-semantics.md](value-semantics.md): replacement, atomic update, value/structure overlap, and mixed ordering.
- [locking-at-insert-path.md](locking-at-insert-path.md): locks along the insert lifecycle.
- [locking-protocol.md](locking-protocol.md): ownership states, marking, waiting, and release.
- [locking-interleaving.puml](locking-interleaving.puml): selected synchronization interleaving.
- [../KIs/known-issues.md](../KIs/known-issues.md): central Known Issues index.
- [../ADRs/architecture-decision-records.md](../ADRs/architecture-decision-records.md): architecture decisions.

## KI010 implementation correction (2026-12-11)

The earlier arbitrary-key deletion paragraph describing a fully I2-marked old spine is superseded. For deep
successor/predecessor transplantation, the writer acquires stable structural ownership top-down along the complete
straight extraction path, leaving intermediate spine nodes unmarked during acquisition. The target, target parent,
extreme node and its former parent remain structurally marked during transplantation and the subsequent sequential
invalidation. Each other affected spine node is marked briefly, has `rangeShrinkGeneration` incremented, and is unmarked
before proceeding to the next node. Critical markings and all stable ownership are released only after the invalidation
pass; shared AVL repair begins afterward. No simultaneous whole-spine marking occurs.

The original KI010 successor/predecessor false negatives and inward-child duplicate insertion passed their targeted
regressions after the correction. Additional rotation-before-extraction, overlapping deep-delete, and bounded
mixed-operation tests passed. These are tested schedules, not a full linearizability or liveness proof. The temporary
global test hooks were removed. KI011 separately tracks an unconfirmed update/delete concern.
