# FOLLOWUP: Extreme-descendant deletion in the concurrent AVL tree

## Goal

Implement two node-level operations in `AvlTree.Node<K, V>`:

- `deleteSmallestDescendant()`
- `deleteLargestDescendant()`

Each operation removes one strict descendant of its receiver and completes AVL repair before reporting a successful
removal. The operations are mirror images and should share the same internal implementation where that does not obscure
the locking protocol.

This is an incremental foundation for a later general `delete(key)` operation. It is **not** the implementation of
arbitrary-key deletion.

## Repository rules that govern this work

Read and follow [`../../../../AGENTS.md`](../../../../AGENTS.md) and [
`../../../../CONTRIBUTING.md`](../../../../CONTRIBUTING.md).

- All implementation work must happen on a non-`main` branch.
- The project owner assigns the merge number. Do not invent one. Use the assigned number in the branch name and in
  `../..`.
- The branch documentation language is English. Keep source comments and documentation in English.
- A branch intended for merge must include its required `HANDOFF.md` and complete architecture documentation updates in
  the same change.
- Run compile checks only after changes under `src/`.
- **Before running any tests, ask the project owner for the desired test scope.** Do not run the full suite by default.

This file is provided as a standalone `FOLLOWUP.md` for planning. Once the owner assigns the merge number/title, place
the working copy at:

`../..`

Adjust the directory suffix if the owner chooses a different branch title.

## Current implementation facts

The plan is based on `main` as inspected on 2026-12-05.

1. `AvlTree.Node.deleteRecursiveNEW(...)` and `AbstractTree.deleteRecursiveNEW(...)` are placeholders. Do not revive or
   build on them without a separate design decision.
2. The insert/find traversal is optimistic. It validates even `structureVersion`s, parent/child reciprocity, and
   rotation generations. It currently assumes nodes are not retired from the live tree.
3. Structural ownership is non-reentrant and version-silent when acquired with `lockStructureStable()`. A node's
   `structureVersion` is marked odd only around writes to that node's child pointers (invariant I2). Height and `parent`
   writes do not themselves require marking.
4. Repair is shared convergence. The reusable local mechanisms are `repairLocalIteration`, `lockChildrenAndRebalance`,
   `rebalanceWithLockedChildren`, and the four `rotate*Locked` methods.
5. The current `rebalanceRepairWithWriteLocksImpl` enables conditional early termination through
   `earlyRepairExitAllowed()`. The production default is `true`. This is **not** an unconditional stop after the first
   rotation. There are two distinct completion mechanisms: the outer loop's run-level stop at a `consistentUnchanged`
   node after a change and an upward continuation, provided no repair obligation was deferred; and local completion when
   `repairLocalIteration` returns no next target because `hasOutstandingRepair` finds no remaining local/parent
   obligation after a rotation.
6. `consistentUnchanged` is stronger than “the stored height is unchanged”:
   `repairLocalIterationWithParentAndCurrentMonitors` only reports it when the recomputed height equals the stored
   height **and** the current node is AVL-balanced. An unchanged height with an invalid balance still enters local
   rebalance.
7. [KI005](../../KIs/solved/KI005-concurrent-deletion-is-incomplete.md) correctly requires deletion-specific arguments
   for decreasing heights, I2, and I4. Task 0.5 establishes that the repair predicates are direction-neutral. For the
   restricted extreme-descendant scope, a repair cursor retired by a later extreme deletion is superseded by that
   deletion's repair at the cursor's former parent; this requires the retired node's `parent` to be cleared under lock.
   This is a scoped handoff, not a general retirement/redirect protocol. Optimistic traversal after retirement still
   needs separate validation.
8. The root is represented by a self-parented `RootSentinel`; the real root is its `right` child. Repair ascends through
   the live parent chain and stops above this sentinel unless a proven earlier termination applies.

## Shared height-propagation model

The working hypothesis for this increment is symmetric: insertion attaches a leaf and may increase a subtree height by
one; removing an extreme node (which has at most one child) may decrease the affected subtree height by one. In either
direction, the height/balance effect can propagate through ancestors. Repair is locally complete at an ancestor only
when its recomputed height matches the stored height **and** it is balanced. If its height changed, or its balance is
invalid, the obligation continues upward (or is explicitly deferred to a descendant/retry by the existing repair
protocol).

For a sequential downward change, the expected trace is: an ancestor whose recomputed height is smaller updates its
stored height and transfers the obligation to its parent; another height decrease or an imbalance keeps the obligation
moving (and may cause another rotation); the first ancestor that is recomputed to its stored height and is balanced is a
candidate stopping point, provided the run-level conditions are met and no obligation was deferred. If an ancestor has
the same recomputed height but is unbalanced, it is not a stopping point and must be locally rebalanced.

This model is a hypothesis to prove against the actual concurrent repair protocol, not a license to skip the 0.5 proof
or concurrency analysis. In particular, the run-level `changed` / `ascended` / `deferred` rules and the local
`hasOutstandingRepair` checks must be considered together.

Relevant source and design documents:

- [`AvlTree.java`](../../../src/main/java/com/conetex/structure/avl/AvlTree.java)
- [`architecture.md`](../../architecture/architecture.md)
- [`tree-structure.md`](../../architecture/tree-structure.md)
- [`optimistic-traversal.md`](../../architecture/optimistic-traversal.md)
- [`repair-convergence.md`](../../architecture/repair-convergence.md)
- [`locking-protocol.md`](../../architecture/locking-protocol.md)
- [`locking-at-insert-path.md`](../../architecture/locking-at-insert-path.md)
- [`ADR002: structural marking`](../../ADRs/ADR002-structural-marking-only-for-pointer-writes.md)
- [`ADR003: early repair termination`](../../ADRs/ADR003-early-repair-termination.md)
- [`KI005: incomplete deletion`](../../KIs/solved/KI005-concurrent-deletion-is-incomplete.md)

## Confirmed operation contract baseline

The project owner approved the node-returning API and receiver-preservation rule on 2026-12-05. The following baseline
is used by the contract tests:

1. The receiver is never a deletion candidate. It remains in the live tree with the same key, value, and node identity.
2. `deleteSmallestDescendant()` removes the smallest key among **all strict descendants** of the receiver. If a left
   subtree exists, the candidate is its leftmost node; otherwise the candidate is the leftmost node in the right
   subtree.
3. `deleteLargestDescendant()` is the exact mirror: if a right subtree exists, the candidate is its rightmost node;
   otherwise the candidate is the rightmost node in the left subtree.
4. A minimum node has no left child and can have at most one child (its right child). A maximum node has no right child
   and can have at most one child (its left child). The surviving child, if any, is transplanted into the removed node's
   former parent edge.
5. Do not copy keys or values between nodes. Unlink the selected node and preserve every other live node's identity.
6. Return the detached `Node<K, V>` on success and `null` when the receiver has no strict descendant.
7. A successful removal always starts repair at the removed node's **former parent**, after the deletion locks have been
   released. Run repair even when the parent's stored height does not change: its balance factor may still have become
   invalid.
8. No candidate means a no-op: no pointer writes and no repair.

### Confirmed API and concurrency contract

The project owner confirmed the following additional decisions on 2026-12-05:

- The returned detached node has `parent == null`, `left == null`, and `right == null`, but **retains its stored
  `height` exactly as it was immediately before detachment**. Do not normalize its height to `1`.
- Calling either operation on a `RootSentinel` or on a detached receiver must throw `IllegalStateException`. A live real
  root is a valid receiver; the operation never removes the receiver itself.
- The concurrency target includes overlap with ordinary inserts, other extreme-descendant deletions, and optimistic
  tree-level lookups (`findNodeInTree` / `findInTree`), without a per-tree structural-operation gate.
- Direct recursive `Node.find` and live iterators are not included in this guarantee unless their behavior is separately
  audited and specified. Do not silently extend the concurrency claim to them.

A successful operation returns the detached `Node<K, V>` after repair completes. A live receiver with no strict
descendant returns `null` without pointer writes or repair. The implementation and tests must preserve the detached
node's pre-removal height while clearing its parent and child links.

## Critical design rules

### Deletion and locking

- Do not implement this as `find...()` followed by an unlocked pointer update. Finding a candidate does not grant
  ownership of the path or prove that it is still the extreme descendant when the update occurs.
- Protect the selected extreme path with top-down stable ownership (receiver's parent -> receiver -> path nodes ->
  candidate), revalidating each parent/child relation after acquiring the next lock. Do not acquire a descendant and
  then an ancestor. The former parent of the candidate is the structural writer for the edge being changed, just as the
  publication target is the writer in insert.
- Use the existing non-reentrant stable ownership protocol. Do not introduce nested/reentrant acquisitions of the same
  node and do not call production mutation code through the broad `lockStructureWrite()` protocol without a specific
  reason.
- Revalidate the receiver's live parent relation and every traversed edge after blocking. Reading a reference and then
  locking the referenced node does not prove that the relationship is still current.
- Lock the candidate and its possible replacement child before changing links. Define and document the acquisition and
  release order, including how it remains compatible with the existing repair lock order. Release all deletion-owned
  locks in `finally` blocks before starting repair.
- Every child-pointer write must be inside the odd-version window of the node whose child pointer is being changed (I2).
  If the candidate is detached by clearing one of its child pointers, its own pointer write must also be marked.
  Parent-field changes and height changes remain unmarked as specified by I2.
- Keep parent/child links bidirectionally consistent. The detached node's post-removal state is `parent == null`, no
  children, and its pre-removal stored `height` retained unchanged; the live replacement child must point back to the
  former parent.
- Every height or child-pointer writer must preserve invariant I4: it must check the relevant parent under lock or
  continue repair responsibility there.

### Repair reuse

- Treat insert and extreme-descendant deletion as opposite directions of a subtree-height change: insertion may increase
  the height by one; removing an extreme node (which has at most one child) may decrease the affected subtree height by
  one in a valid AVL tree. In both cases the repair obligation propagates upward while a height change or imbalance
  remains.
- Reuse the existing `repairLocalIteration`, `lockChildrenAndRebalance`, `rebalanceWithLockedChildren`, and
  `rotate*Locked` implementation. Do not duplicate AVL rotation code for deletion.
- Do **not** assume that performing a rotation itself is a termination condition. After a rotation, the local iteration
  checks `hasOutstandingRepair` on the moved/current subtree and relevant parent; it may complete locally only when no
  obligation remains there. Otherwise it continues upward, retries, or descends to an invalid rotation input.
  Separately, the outer loop has the run-level `consistentUnchanged` / `changed` / `ascended` / `deferred` stop
  condition. The full behavior is the combination of both mechanisms.
- Do not disable `earlyRepairExitAllowed()` for deletion by default and do not introduce a separate delete repair loop
  pre-emptively. First establish whether the current condition is sound for height decreases. Only make a narrowly
  scoped repair change if a concrete counterexample or proof gap requires it; preserve insert behavior.
- A valid stopping point must mean that the recomputed subtree height equals its pre-existing stored height and that the
  node is balanced. Equal height alone is not sufficient. A rotation, descent to invalid rotation input, or retry must
  not silently discard a deferred obligation.
- Start deletion repair at the node that was the removed candidate's former parent. Do not start at the detached node,
  and do not route deletion through the insertion wrapper that releases publication ownership on the assumption that an
  insert target is still held.
- Invoke repair after every successful unlink; do not pre-skip it based only on the former parent's stored height. The
  local repair check must also consider balance. A no-op removal starts no repair.
- Prove with targeted tests that the current local repair / continuation / rotation machinery handles deletion-created
  imbalances, including multiple rotations at different ancestors. If it does not, stop and report the exact
  counterexample and invariant before changing the algorithm.

### Optimistic traversal and node retirement

Deletion introduces a new state: a node that was once reachable is no longer part of the live tree. The implementation
must account for operations that sampled that node before or during detachment.

- A completed removal must leave no live parent edge pointing at the removed node.
- Traversals that overlap detachment must either complete with a result linearizable before the removal, recover/retry,
  or return the correct post-removal result. They must not follow an invalid recovery anchor or treat a detached node as
  live.
- Check whether marking the former parent's child-pointer write and validating reciprocal parent links are sufficient
  for each path in `optimisticSearch`/`findNodeInTree`. If detaching the candidate also changes its own child pointers,
  mark those writes as required by I2.
- Do not claim that existing rotation generations alone solve node retirement. `downRotationGeneration` addresses
  downward movement during rotations, not deletion.

## Step-by-step execution plan

Each step is a separate agent assignment. The agent must perform only the assigned step, report its result, and stop. Do
not give one agent the entire plan. Do not run tests until the owner has approved the test scope.

### Phase 0 — establish the contract and inspect the ground

- [x] **0.1 — Branch and documentation location (completed in the working copy).** The project snapshot already contains
  `../..`; the working copy uses owner-assigned merge number `015` and branch title `delete-extreme-descendants`. The
  feature branch `015-delete-extreme-descendants` was created from the uploaded snapshot's baseline commit `2ebdf3c`.
  The ZIP itself has no `.git` metadata, so the owner's actual local checkout must still apply the delivered patch on
  its corresponding non-`main` branch.
    - Done when: merge-numbered documentation path and a non-`main` working branch are established.

- [x] **0.2 — Confirm the public contract (owner decision; completed 2026-12-05).** The owner confirmed
  strict-descendant selection, `null` for no candidate, returning the detached node, preserving the receiver, preserving
  the detached node's former height, `IllegalStateException` for `RootSentinel` and detached receivers, and concurrent
  operation with inserts, other extreme deletions, and optimistic tree-level lookups without a per-tree gate. Direct
  `Node.find` and live iterators remain outside the stated concurrency guarantee pending separate audit.
    - Done when: the agreed API and concurrency contract is recorded above.

- [x] **0.3 — Test and fixture inventory (read-only task; completed 2026-12-05).** The inventory is recorded under
  “Execution notes”. A gap remains: current helpers validate ordering/heights/balance and I2 marks, but do not expose a
  general post-operation parent-reciprocity or structure-version-parity assertion.

- [x] **0.4 — Structural mutation and lock-order audit (read-only task; design-level audit completed 2026-12-05).** Use
  top-down stable ownership of the receiver/path/candidate and the candidate's sole replacement child. A repair cursor
  retired by a later extreme deletion is superseded by that deletion's repair at the cursor's former parent; require
  `candidate.parent = null` under lock so the old run terminates. No per-tree gate or generic retirement protocol is
  needed for this restricted scope. See [`task-0.4-locking-audit.md`](task-0.4-locking-audit.md). The lock/repair
  handoff still requires deterministic tests in Phase 4 before concurrency guarantees are claimed.
    - Done when: unlink, retirement, and repair-handoff responsibilities are explicit and the later interleaving tests
      are specified.

- [x] **0.5 — Repair applicability proof (read-only task; completed 2026-12-05).** Trace
  `rebalanceRepairWithWriteLocksImpl`, `earlyRepairExitAllowed`, `repairLocalIteration`, `hasOutstandingRepair`, the
  continuation selection after rotations, and the rotation helpers. Do not assume that deletion needs early exit
  disabled. Establish exactly when the current loop stops and whether its `consistentUnchanged` stop is sound after a
  downward height change. Explain both completion mechanisms: the local `hasOutstandingRepair` continuation selection
  after rotation and the outer run-level `consistentUnchanged` / `changed` / `ascended` / `deferred` exit. Show how the
  algorithm propagates through several rotations and how deferred work prevents premature termination. Include a small
  sequential AVL example requiring more than one rotation at different ancestors, and identify the first safe stopping
  ancestor (or show that the loop must reach the sentinel). Also explain why repair begins at the removed node's former
  parent and why it is invoked even when that parent's stored height is unchanged. Do not edit source.
    - Done when: the report contains a step-by-step trace of the current code, a correctness argument or a concrete
      counterexample, and a clear recommendation: reuse the existing loop unchanged, or make one narrowly scoped change.
      No new delete-specific repair entry is presumed.

### Phase 1 — repair validation and tests

- [x] **1.1 — Add sequential contract tests (test-source-only task; API implementation pending).** Added
  `AvlTreeExtremeDescendantContractTest` for empty receivers, only-left/only-right/both-child cases, direct and deep
  candidates, permitted replacement children, non-root receivers, receiver and surviving-node identity, detached-node
  topology and retained height, invalid sentinel/detached receivers, and smallest/largest mirror behavior. The test
  class explicitly documents that the API is introduced in Phase 2/3 and is not runnable until then. No production
  source changed and no tests were run.
    - Done when: tests express the fully confirmed API baseline and are clearly marked pending API creation; only test
      sources changed for this task.

- [x] **1.2 — Add deletion-shaped repair tests (test-source-only task; completed 2026-12-05).** Added
  `AvlTreeDeletionShapedRepairTest` using post-unlink fixtures with pre-removal stored heights. One case proves that an
  unchanged-height but unbalanced former parent still rotates and that the obligation can require two `RIGHT_LEFT`
  rotations at different ancestors in one repair invocation (the hook asserts both rotations share the same repair ID).
  A second case records continuation selection and proves that a balanced ancestor whose recomputed height is unchanged
  is the run-level early-exit point after a lower height decrease. The tests use existing `TestNode`
  rotation/continuation hooks and `AvlTreeValidator`; they do not depend on the not-yet-implemented delete API. Do not
  run tests until the owner approves the scope.
    - Done when: the tests distinguish “same height” from “consistent and unchanged”, prove multi-ancestor rotation
      continuation and safe early termination, and preserve existing insert repair assertions.

- [x] **1.3 — Repair-code decision (read-only review; completed 2026-12-05).** Compared the Task 0.5 code trace with the
  deletion-shaped fixtures from Task 1.2. Keep `rebalanceRepairWithWriteLocksImpl`, `earlyRepairExitAllowed()`,
  `repairLocalIteration`, `hasOutstandingRepair`, and the existing rotation methods unchanged for extreme-descendant
  deletion. The first-rotation fixture proves that the initial `RIGHT_LEFT` rotation at node `2` selects the higher node
  `5` because that parent still has an outstanding balance obligation; the second `RIGHT_LEFT` rotation occurs in the
  same repair invocation. The height-decrease fixture proves that a lower node can reduce its height and continue
  upward, while the first higher node whose recomputed height is unchanged and whose balance is valid is eligible for
  the run-level stop only after `changed` and `ascended` are true and no obligation was deferred. No unconditional
  first-rotation stop exists. No delete-specific repair loop or forced-to-sentinel policy is justified by these cases.
    - Boundary: this is a source-level decision supported by the designed test assertions, not a runtime test result.
      Tests remain unexecuted pending the owner-approved test scope. The decision covers repair-core reuse for
      sequential decreasing-height cases; it does not establish deletion mutation correctness, concurrent handoff, or
      optimistic traversal safety.
    - Done when: completed. No production repair code changed.

### Phase 2 — implement the smallest-descendant operation end to end

- [x] **2.1 — Implement smallest-candidate traversal and commit (production-source task; completed 2026-12-05).** Added
  `Node.deleteSmallestDescendant()` and a private unlink helper in `AvlTree.java`. The helper locks the receiver's
  parent before the receiver, validates that relationship before waiting for the receiver lock (so a stale parent
  snapshot after rotation cannot invert lock order), then locks the strict-descendant leftmost path top-down and the
  optional right replacement child. It revalidates each parent/child relation after blocking, transplants the
  replacement subtree at the candidate's former parent, clears the candidate's right pointer and parent, and retains the
  removed node's key, value, and stored height. I2 marks cover the former-parent child-pointer write and the candidate
  child-pointer clearing separately. All acquired locks are released in reverse order in `finally`. The private commit
  result retains the candidate's former parent for Task 2.2. The largest operation and repair invocation were not added;
  the public method is intentionally an intermediate unlink-only implementation until Task 2.2.
    - Done when: implemented as specified. Main sources compile with `javac --release 18`; no tests were run. No insert
      code changed.

- [x] **2.2 — Connect smallest deletion to shared repair (production-source task; completed 2026-12-05).** After a
  successful unlink, `deleteSmallestDescendant()` now invokes `rebalanceRepairWithWriteLocksImpl(formerParent)` and
  returns the detached candidate only after repair completes. `unlinkSmallestDescendant()`'s `finally` releases the
  receiver/path/candidate/replacement locks before the helper returns, so repair starts without mutation ownership. A
  no-op returns `null` without repair. `repairLocalIteration()` now treats a `null` parent as an intentional
  retired-cursor terminal state: an older repair whose cursor was concurrently unlinked retries after reciprocal-link
  validation fails, then observes `parent == null` and ends. The deleting operation takes over the live-tree obligation
  by repairing from the removed node's former parent. The shared repair core, its continuation rules, and the
  conditional early exit are unchanged. The architecture explanation is in `../../architecture/repair-convergence.md`.
  No tests were run; deterministic handoff coverage remains in Task 4.1.
    - Done when: implemented. Successful smallest deletion returns only after shared repair completes; a no-op leaves
      the tree untouched; and retired-cursor completion matches the approved 0.5/1.3 argument.

- [x] **2.3 — Complete smallest-direction sequential tests (test-source-only task; completed 2026-12-05).** Added
  `AvlTreeDeleteSmallestDescendantTest`, which invokes the production `deleteSmallestDescendant()` operation and covers
  a single `LEFT` rotation, a single `RIGHT_LEFT` rotation, two `RIGHT_LEFT` rotations at different ancestors in one
  repair invocation, and transplantation of the candidate's sole right child. Each case checks the returned node
  identity, detached topology, retained pre-detachment height/value, surviving node identity, reciprocal parent links,
  key ordering, recursively computed stored heights, AVL balance, and even `structureVersion` values for all reachable
  nodes, the root sentinel, and the detached node. The direction-specific rotation set is limited to `LEFT` and
  `RIGHT_LEFT`: the selected minimum lies on the left edge of every affected ancestor; the mirror operation covers
  `RIGHT` and `LEFT_RIGHT`. Tests were not executed; owner approval of the test scope is still required.
    - Done when: assertions cover topology, metadata, repair completion, relevant rotations, and stable node identity.
      Completed without running tests.

### Phase 3 — implement the mirror operation

- [x] **3.1 — Implement largest-descendant operation (production-source task; completed 2026-12-05).** Added
  `Node.deleteLargestDescendant()` and shared the lock/commit/repair implementation with `deleteSmallestDescendant()`
  through a direction-parameterized private helper. Largest follows the rightmost path and transplants the candidate's
  optional left child. The operation retains the removed node's key, value, and pre-detachment height, clears its links,
  releases mutation locks before shared repair, and starts repair at the former parent. The repair loop and rotation
  methods are unchanged. Main sources compiled with `javac --release 18`; no tests were run.
    - Done when: implemented. Largest deletion has the same locking, marking, detach, return, and repair guarantees as
      smallest deletion.

- [x] **3.2 — Add mirror and cross-direction tests (test-source task; completed 2026-12-05).** Added
  `AvlTreeDeleteLargestDescendantTest`. It covers a single `RIGHT` rotation, a single `LEFT_RIGHT` double rotation,
  transplantation of the candidate's sole left child, and a paired cross-direction fixture. The paired test constructs a
  valid smallest-direction cascade and its structural mirror, performs `deleteSmallestDescendant()` on one tree and
  `deleteLargestDescendant()` on the other, and asserts the exact mirror rotation sequences (`RIGHT_LEFT` at keys 2 and
  5 versus `LEFT_RIGHT` at keys 98 and 95), two rotations in one repair invocation per tree, corresponding removed-node
  identities, mirrored final topology, and preservation of every surviving node identity. All cases check detached
  links/height, reciprocal parent pointers, key ordering, recursively computed heights, AVL balance, and even structure
  versions. No tests were run; test execution remains owner-gated by `../../../../AGENTS.md`.
    - Done when: smallest/largest behavior is covered in both directions and paired mirrored shapes preserve
      corresponding invariants and identities.

### Phase 4 — concurrency and traversal safety

- [x] **4.1 — Deterministic interleaving tests (owner-verified green 2026-12-06).** The two cursor-handoff lock-winner
  orders and the remaining mutation/traversal interleaving were exercised by the owner together with the existing tests.
  The owner reported that all old and newly added tests passed. Exact IDE command lines were not retained in the
  session; see the dated validation note below.
    - [x] **4.1a — Cursor-retirement handoff in both lock-winner orders.** `AvlTreeExtremeDeleteCursorHandoffTest`
      covers repair-owning-cursor-first and delete-detaching-cursor-first. The lock wait assertion accepts `BLOCKED` or
      `WAITING` only when the stack identifies `Node.waitForWriteLock()`.
    - [x] **4.1b — Mutation and lookup interleaving.** `AvlTreeExtremeDeleteInterleavingTest` covers delete versus
      insert on the extreme path, delete versus a real rotation using a nested receiver, two same-receiver deletes,
      opposite-end deletes, and optimistic tree-level lookups after candidate detachment. Latch-based schedules avoid
      sleeps.
    - Done when: owner has run the old and new test set and reports it green. **Owner reported all tests green on
      2026-12-06.**

- [x] **4.2 — Bounded stress coverage (owner-verified green 2026-12-06).** `AvlTreeExtremeDeleteStressTest` uses two
  fixed seeds, six workers, and 300 operations per worker per seed. It combines two insert streams, smallest/largest
  deletion streams, and optimistic lookup streams. The owner reports this and all old/new tests green. Exact IDE command
  lines were not retained in the session.
    - Done when: targeted stress test and existing tests have been run and reported green by the owner. **Satisfied by
      owner report 2026-12-06.**

- [x] **4.3 — Review optimistic traversal after retirement (owner-verified green 2026-12-06).** Reviewed
  `optimisticSearch`, `findNodeInTree`, `findInTree`, `isExpectedChild`, and recovery-anchor creation. Existing
  structure-version and reciprocal-edge validation reject retired candidates; recovery can continue at a higher live
  ancestor or restart. No new generation/counter or search-algorithm branch was introduced, and `downRotationGeneration`
  retains its rotation-specific meaning. `AvlTreeOptimisticTraversalRetirementTest` deterministically covers find after
  retiring the current candidate, find after retiring both current candidate and immediate parent, and insert search
  under the corresponding schedule. The owner reports this class and all existing/new project tests green on 2026-12-06.
    - Done when: retirement behavior is documented, the focused traversal-retirement test class passes, and the owner
      confirms the supported lookup/iterator boundary. **Satisfied by owner report 2026-12-06.**

### Phase 5 — documentation and merge readiness

- [x] **5.1 — Update architecture documentation in the same branch (completed 2026-12-06).** Updated `architecture.md`,
  `locking-protocol.md`, `tree-structure.md`, and `repair-convergence.md` to describe the implemented extreme-descendant
  operation lifecycle, top-down structural lock order, exact I2-marked child-pointer writes, former-parent I4 repair
  responsibility, detached-node state and retained payload/height, supported concurrency boundaries, and
  direction-neutral repair with the existing conditional early exit. Removed the outdated locking-protocol claim that
  the architecture relies on the absence of deletion. `optimistic-traversal.md` documents retirement checks, recovery
  anchors, snapshot semantics, and excluded direct `Node.find` / live iterators. The corrected Task 4.3 test fixture was
  subsequently run successfully by the owner (see the 2026-12-06 validation note below).
    - Done when: complete for the documented extreme-descendant scope. General `delete(key)`, two-child deletion,
      `AvlMap.remove` / `clear`, direct `Node.find`, and live iterator safety are not claimed.

- [x] **5.2 — Update known issues and decisions (completed 2026-12-06).** Appended a dated
  `015-delete-extreme-descendants` annotation to KI005 and ADR003 without rewriting either historical log entry. The
  annotation distinguishes conditional run-level early exit from an unconditional first-rotation stop, records
  owner-verified deletion behavior for the bounded extreme-descendant scope, and keeps KI005 open for
  arbitrary-key/two-child deletion and unsupported map/iterator APIs.
  Added [ADR-004](../../ADRs/ADR004-extreme-descendant-deletion-shares-repair.md) as the durable decision for shared
  repair, top-down unlink, cursor handoff, and concurrency/API boundaries. Updated the Known Issues and ADR indexes and
  corrected the repair-convergence links/validation note.
    - Done when: KI005 accurately distinguishes verified extreme-descendant behavior from the remaining general
      `delete(key)` gaps. **Satisfied 2026-12-06.**

- [x] **5.3 — Prepare branch handoff (completed 2026-12-06).** Added the append-only branch handoff [
  `HANDOFF.md`](HANDOFF.md), covering merge identity and verification caveats, the public API contract, unlink/repair
  and cursor-handoff design, optimistic lookup semantics, the exact source/test/documentation file inventory,
  owner-reported test results, and remaining limitations. The repository ZIP has no `.git` metadata, so the active
  checkout branch, base commit, and final commit hash must still be verified in the owner's checkout. The owner reported
  all existing and newly added tests green on 2026-12-06; exact IntelliJ run configuration/CLI commands were not
  retained and are explicitly not invented in the handoff.
    - Done when: the branch is self-contained and reviewable without relying on chat history. **Satisfied 2026-12-06.**

- [x] **5.4 — Final compile/test gate (owner-verified green 2026-12-06).** The project owner reports that
  `mvn clean package` completed successfully on the final source/test state. The owner had also reported that all
  existing and newly added tests passed, including `AvlTreeOptimisticTraversalRetirementTest`. The exact Maven command
  and result are recorded in the dated owner-verification annotation in [`HANDOFF.md`](HANDOFF.md). No Java source or
  test files changed after the owner's green test report; subsequent work was documentation-only.
    - Done when: the owner-approved compile/test gate is green and the command/result are recorded. **Satisfied by owner
      report 2026-12-06.**

## Post-merge follow-up work (outside merge 015)

The tasks below are intentionally outside the bounded extreme-descendant deletion delivered by this branch. They do
**not** block merge `015`; they remain follow-up work, so this file must remain `FOLLOWUP.md` rather than being renamed
to `DONE.md`.

1. **General arbitrary-key deletion.** Design and implement `delete(key)` for any live key, including the two-child
   case. Decide the node-identity and successor/predecessor-transplant semantics before implementation. Revisit I2/I4,
   repair propagation, locking, and retirement handoff for that broader mutation shape; do not assume the one-child
   extreme-delete proof automatically covers it.
2. **Collection deletion APIs.** Implement and test `AvlMap.remove()` and `AvlMap.clear()` (and the corresponding set
   deletion API where appropriate). Review the legacy `deleteRecursiveNEW` placeholders and callers as part of this
   work; do not treat the current placeholder path as functional deletion.
3. **Non-optimistic traversal contract.** Decide whether direct recursive `Node.find()` and live `AvlMap.iterator()` /
   `reverseIterator()` should continue to require external synchronization or should gain a deletion-safe
   traversal/snapshot contract. Implement changes only after the desired API semantics are agreed.
4. **Broader deletion concurrency validation.** Once arbitrary-key deletion is designed, add deterministic interleaving
   for two-child deletion and any new retirement/continuation cases. The bounded tests in this branch are not a proof of
   all possible schedules or of a generic retirement protocol.

The merge-local implementation and validation plan above is complete. These follow-ups should be assigned their own
scope and, where required, their own merge-numbered branch documentation after merge `015`.

### 2026-12-05 — Task 2.1: smallest-descendant structural unlink

- Added `Node.deleteSmallestDescendant()` and its private commit helper in
  `src/main/java/com/conetex/structure/avl/AvlTree.java`.
- The lock order is receiver parent -> receiver -> selected leftmost path -> optional replacement child. The
  receiver-parent relation is checked while holding the observed parent lock and before acquiring the receiver; if the
  snapshot became stale due to a rotation, the old parent lock is released and the operation retries. This avoids
  waiting for the receiver while holding a node that may now be below it.
- Each child relation is checked after the corresponding child lock is acquired. The candidate must have no left child.
  Its right subtree, if present, is transplanted as a whole; the replacement root's parent is updated while the former
  parent's child-pointer write is marked. The candidate's own right pointer is cleared in a separate I2 mark window, and
  its parent is set to `null`. The removed candidate's height/key/value are retained.
- Stable structure locks are tracked and released in reverse order in `finally`. The private commit result carries the
  candidate's former parent for Task 2.2.
- This task deliberately does not invoke repair. `deleteSmallestDescendant()` is therefore an intermediate unlink-only
  API until Task 2.2 connects the existing repair loop. No insert code was changed.
- Commands: `mvn -q -DskipTests compile` was attempted but Maven is not installed in the execution environment
  (`mvn: command not found`). Compiled all main Java sources successfully with
  `find src/main/java -name '*.java' -print0 | xargs -0 javac --release 18 -d /mnt/data/task2-classes`. No tests were
  run; test execution remains owner-gated by `../../../../AGENTS.md`.

### 2026-12-05 — Task 2.2: shared repair connection and retired-cursor handoff

- `Node.deleteSmallestDescendant()` now returns `null` immediately for a no-op. After a successful unlink, it calls the
  existing `rebalanceRepairWithWriteLocksImpl` with the candidate's former parent, then returns the detached candidate.
  It does not call the insert publication wrapper and does not add a delete-specific repair policy.
- The unlink helper's `finally` releases all mutation locks before control returns to `deleteSmallestDescendant`; repair
  therefore starts after ownership release. The former parent is used unconditionally, even if its stored height is
  unchanged, because local balance may still be invalid.
- `repairLocalIteration()` now recognizes `current.parent == null` as an intentional retired-cursor terminal state. If
  an old repair sampled the former parent before unlink, the existing reciprocal-link validation causes a retry; the
  next pass sees the null parent and terminates. The successful unlinker's repair from that former parent takes over the
  live-tree height/balance obligation. A non-null parent that is not an AVL `Node` is still treated as an invalid
  structural state.
- Updated `../../architecture/repair-convergence.md` with the restricted extreme-delete handoff protocol and its
  boundaries. This does not claim general retirement support, two-child deletion, or optimistic traversal safety.
  Deterministic both-order interleaving remain for Task 4.1; optimistic traversal retirement remains for Task 4.3.
- The existing repair core, local continuation selection, rotations, and `earlyRepairExitAllowed()` were not changed. No
  tree-level gate was introduced.
- Compile command/result:
  `find src/main/java -name '*.java' -print0 | xargs -0 javac --release 18 -d /mnt/data/task2.2-classes` — completed
  successfully; 35 `.class` files were produced. No tests were run; test execution remains owner-gated by
  `../../../../AGENTS.md`.

## Agent assignment and reporting protocol

Give an agent exactly one numbered task from the plan. The agent must:

1. Read `../../../../AGENTS.md`, `CONTRIBUTING.md`, this file, and the source/docs named by its task.
2. Change only the files allowed by that task. Do not perform opportunistic cleanup or rename unrelated code.
3. Not move to the next task and not silently resolve an owner-gated decision.
4. Not run tests before the owner explicitly approves the scope. Do not run all tests by default.
5. Report in this exact format:

```text
Task: <number and title>
Status: DONE | BLOCKED | PARTIAL
Branch/commit: <branch and commit, if available>
Files changed: <exact paths>
Implementation/design summary: <short factual summary>
Invariants checked: <I2, I4, parent links, heights, repair policy, as relevant>
Commands run: <exact commands, or NONE>
Test scope approval: <who/what scope, or NOT REQUESTED>
Test results: <exact results, or NOT RUN>
Open questions/blockers: <explicit list, or NONE>
Recommended next task: <one task number>
```

### 2026-12-06 — Task 5.4: final owner-reported build and test gate

- The project owner reports that `mvn clean package` completed successfully on the final source/test state.
- The owner had already reported that all existing and newly added tests passed, including the corrected
  `AvlTreeOptimisticTraversalRetirementTest`; the successful Maven lifecycle is an additional final build confirmation.
- No exact Surefire test count or machine-readable report was supplied, so none is asserted here. The result is recorded
  as owner-reported verification, not as a command independently run by the handoff author.
- No Java source or test files changed after the owner's green test report; the remaining work was documentation-only.
- Task 5.4 is complete. The remaining items are post-merge feature/API follow-ups listed above, not blockers for merge
  `015`.

## Execution notes

_Add verified test-fixture paths, owner decisions, approved protocol details, and agent reports here. Keep entries
factual and dated; do not delete earlier notes._

### 2026-12-05 — Task 2.3: smallest-direction sequential end-to-end tests

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteSmallestDescendantTest.java`. The tests call the
  production `deleteSmallestDescendant()` implementation rather than manually invoking repair after simulating an
  unlink.
- Covered: one single `LEFT` rotation; one `RIGHT_LEFT` double rotation; two `RIGHT_LEFT` rotations at ancestors `2` and
  `5` in the same repair invocation; and transplanting a minimum candidate's sole right child.
- Every case checks the returned candidate, detached links, retained stored height/value, live node identity, reciprocal
  parent links, BST ordering, recursively recomputed heights, AVL balance, and even structural versions after
  quiescence. The test reads the private `structureVersion` reflectively; no production accessor/API was added solely
  for tests.
- Scope note: for `deleteSmallestDescendant`, every nontrivial affected ancestor loses from its left edge, so the
  relevant rotation types are `LEFT` and `RIGHT_LEFT`. The mirror direction will cover `RIGHT` and `LEFT_RIGHT`.
- No production source changed. Compile checks: all production sources compiled with `javac --release 18` (35 class
  files); the new test class plus its test support and validator were syntax/type-checked with `javac --release 18`
  against temporary minimal JUnit API stubs (13 class files). This is not a substitute for compiling against the
  project's real JUnit dependency. Maven/JUnit dependencies were unavailable in the environment. No tests were run; test
  execution remains owner-gated by `../../../../AGENTS.md`.

### 2026-12-05 — Task 0.5: repair applicability review

- Reviewed the uploaded repository snapshot, including `AvlTree.java`, `repair-convergence.md`, ADR003,
  KI005/KI003/KI006, and the early-exit regression tests.
- Recommendation: reuse `rebalanceRepairWithWriteLocksImpl` unchanged for the height/balance repair caused by deletion.
  The predicates are direction-neutral; the loop does not stop after the first rotation; an unchanged-height node is
  only an absorbing point when it is also balanced and the run-level `changed`, `ascended`, and `!deferred` conditions
  hold.
- Verified the continuation path in source for a two-rotation deletion shape: removing key `1` from the subtree rooted
  at `5` causes right-left rotations at nodes `2` and `5` in the same repair run. The trace and tree are documented in
  `../../architecture/repair-convergence.md`.
- Scope of this conclusion: repair-core reuse is justified provided the deletion mutation preserves I2/I4, starts repair
  at the removed node's former parent, and does not invalidate repair cursors through an unsafe detached-node lifecycle.
  Concurrent deletion linearizability and optimistic traversal after retirement remain unproven.
- No Java source changed. No compile or test command was run; this was a read-only source/documentation review apart
  from the documentation edits recorded here.

### 2026-12-05 — Task 0.4 correction: extreme-delete repair-cursor handoff

- Reconsidered the earlier cursor-retirement blocker against the restricted operation shape. An extreme candidate is a
  leaf or has one replacement child. If a later extreme deletion retires a node that an earlier repair holds as its
  cursor, the later unlink changes a child edge of that cursor's former parent and must start repair at that former
  parent. That new repair recomputes the surviving live subtree and takes over the outstanding height/balance
  obligation.
- The detached cursor must have `parent = null` set while its structure lock is held. An old repair that already
  captured the former parent will fail reciprocal-link validation, retry, observe the null parent, and terminate.
  Leaving a stale non-null parent would permit an endless retry and is not allowed.
- Required commit protocol: top-down receiver/path/candidate locking; additionally lock the sole replacement child; mark
  the child-pointer writer around unlink/replacement; update parent links; release all mutation ownership; repair from
  the candidate's former parent.
- This resolves the cursor-retirement concern for extreme-descendant deletion without a per-tree gate or generic
  retirement/redirect protocol. It does not prove arbitrary two-child deletion or traversal/iterator behavior; Task 4.1
  must test the handoff deterministically and Task 4.3 must separately verify optimistic traversal.
- The earlier Task 0.4 BLOCKED status and A/B/C recommendation are superseded. No source was changed and no tests were
  run.

### 2026-12-05 — Task 0.3: test and fixture inventory

- `src/test/java/com/conetex/structure/avl/benchmark/AvlTreeValidator.java`: `validateTree` / `validateNode` recursively
  check strict key ordering, computed versus stored heights, and AVL balance. The validator does not check
  `child.parent == parent` reciprocity or structure-version parity.
- `src/test/java/com/conetex/structure/avl/test/InstrumentedAvlTreeSupport.java`: `TestNode` and `TestRootSentinel`
  assert I2 marking at publication and before all four rotation methods; expose rotation counters and hooks for child
  publication, rotation completion, local rebalance completion, and repair continuation. `TestMap.repairNodeForTest`
  invokes the production repair entry for a chosen node.
- `src/test/java/com/conetex/structure/avl/test/AvlTreeChildPublicationHookTest.java`, `AvlTreeRotationHookTest.java`,
  `AvlTreeLocalRebalanceHookTest.java`, and `AvlTreeRepairContinuationHookTest.java`: focused tests for
  publication/rotation marks and callback state/lock release.
- `src/test/java/com/conetex/structure/avl/test/AvlTreeConcurrentInsertRotationInterleavingTest.java`: large
  deterministic interleaving suite using latches, futures, timeouts and test hooks; best source of patterns for
  delete-versus-insert/repair scheduling.
- `src/test/java/com/conetex/structure/avl/test/AvlTreeConcurrencyInsertTest.java` and
  `AvlTreeConcurrencyInsertWithRotationStressTest.java`: existing insert stress patterns.
  `ExecutorTestSupport.shutdownAndAwaitTermination` centralizes bounded executor shutdown.
- `src/test/java/com/conetex/structure/avl/test/AvlTreeConcurrencyDeleteTest.java` is not evidence that current deletion
  works: `AvlSet.deleteFromTree` delegates to `AbstractTree.deleteRecursiveNEW`, and both delete entrypoints in
  `AvlTree.java` are placeholders in this snapshot. Treat this test as legacy/unvalidated until its actual code path is
  reviewed.
- Current test-visible API exposes `isStructureLockedByCurrentThread()` and `isStructureMarkedByCurrentThread()`, but
  `structureVersion` is private and no general even-version accessor was found. A new post-quiescence helper will be
  needed to assert parent reciprocity, even versions, and absence of leaked ownership for delete tests.
- No test or compile command was run.

### 2026-12-05 — Task 0.4: structural mutation and lock-order audit (INITIAL ASSESSMENT — SUPERSEDED)

- Reviewed the uploaded project ZIP read-only, including `../../../../AGENTS.md`, `CONTRIBUTING.md`, `AvlTree.java`,
  `locking-protocol.md`, `locking-at-insert-path.md`, `optimistic-traversal.md`, `tree-structure.md`, ADR002/ADR003, and
  existing test support.
- Inventoried all production child-pointer writers in `AvlTree.java`: first-root publication, ordinary child
  publication, `replaceChildLocked`, and all four rotation methods. Constructor assignments only initialize unpublished
  objects. Test/analysis fixture assignments are setup, not production writers.
- A correctness-first local unlink order is: receiver's former parent -> receiver -> selected extreme path top-down ->
  candidate's replacement child. Every edge must be revalidated after blocking. Keep the lock set through commit, mark
  each node whose child pointers are written (I2), then release in reverse order. The order is locally compatible with
  repair and with nested receiver paths.
- Blocking finding: the repair driver releases parent/current locks after each local iteration and retains the next
  cursor only as a reference. `repairLocalIteration` assumes that cursor is live; it has no retired-node
  redirect/helping protocol. A concurrent deletion can retire an insert/repair cursor between iterations. This is not
  fixed by serializing deletes only; an insert-triggered repair may already be active. A local lock ordering therefore
  does not establish end-to-end concurrency safety.
- Recommendation: before implementation, choose either (A) an enforceable per-tree read/write gate held by insert across
  publication+repair and by delete across unlink+repair (parallel inserts remain possible; deletes exclude structural
  mutation lifecycles), (B) a retirement-aware repair protocol, or (C) an enforceable restricted contract excluding
  overlapping structural mutation. The Node-level API's access to any per-tree gate must be designed explicitly.
  `Node.find` and live iterators also need a stated deletion-overlap contract.
- Status: BLOCKED pending owner decision. No Java source changed. No compile or tests run, in accordance with
  `../../../../AGENTS.md`.
- Detailed report: [`task-0.4-locking-audit.md`](task-0.4-locking-audit.md).
- **Superseding correction:** for extreme-descendant deletion, the later unlinker's repair at the retired cursor's
  former parent is the responsibility handoff. No A/B/C strategy is needed for this scope; see the dated correction note
  above and the updated audit.

### 2026-12-05 — Tasks 0.1 / 0.2: branch location and operation contract

- The uploaded project already contains ``; use its existing `015` merge-number/title rather than inventing a new
  number.
- The ZIP does not contain `.git`, so the active Git branch could not be inspected. The patch must be applied on the
  corresponding non-`main` branch in the owner's checkout.
- The owner approved returning the removed `Node` on success and `null` when there is no strict descendant; the receiver
  remains present and keeps its identity.
- Recorded the remaining API decisions as recommendations, not as owner-confirmed behavior: whether detached height is
  normalized to 1; whether RootSentinel/detached receivers throw `IllegalStateException`; and the precise overlap
  guarantee for insert/delete/optimistic lookup. Direct `Node.find` and live iterators are proposed exclusions pending
  separate audit.

### 2026-12-05 — Task 1.1: sequential operation contract tests

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDescendantContractTest.java`.
- The tests construct valid AVL fixtures using the existing test-only `InstrumentedAvlTreeSupport.TestMap` / `TestNode`
  scaffolding and `AvlTreeValidator`.
- The test calls intentionally refer to the agreed `Node.deleteSmallestDescendant()` and
  `Node.deleteLargestDescendant()` APIs, which are not implemented yet; the class is marked pending Phase 2/3 API
  creation.
- No production source changed. No compile check or tests were run. The test scope has not been requested or approved,
  so no tests may be run yet.

### 2026-12-05 — Task 0.2 completion: final API and concurrency decisions

- The owner confirmed that a successfully removed node is returned with `parent`, `left`, and `right` cleared, while its
  stored `height` is retained unchanged from immediately before detachment.
- Both methods must throw `IllegalStateException` when invoked on the `RootSentinel` or a detached receiver. A live real
  root remains a valid receiver.
- The concurrency goal is overlap among inserts, `deleteSmallestDescendant`, `deleteLargestDescendant`, and optimistic
  tree-level lookups (`findNodeInTree` / `findInTree`), without a per-tree structural-operation gate.
- Direct recursive `Node.find` and live iterators are outside this guarantee pending their separate audit.
- Task 0.2 is complete. Task 1.1 contract tests were extended to assert the newly confirmed detached-height and
  invalid-receiver behavior. No tests or compile checks were run.

### 2026-12-05 — Task 1.2: deletion-shaped repair test design

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeDeletionShapedRepairTest.java`.
- The first fixture represents the live topology immediately after removal of former leaf `1` under node `2`, while
  retaining node `2`'s pre-removal stored height. Its recomputed height is still `3`, but its balance is `-2`. The test
  records the two expected `RIGHT_LEFT` rotations at nodes `2` and `5` in the same repair invocation and asserts that
  both callbacks carry the same repair ID, then validates the resulting AVL tree.
- The second fixture represents deletion of leaf `1` below node `2`. Repair lowers node `2`'s height, then reaches node
  `3`, whose recomputed height is unchanged and whose balance is valid. The continuation hook is expected to record
  `2->3` followed by `3->null`, showing the run-level early exit.
- The tests use existing test-only rotation and continuation hooks. No production source changed. No compile check or
  tests were run. The owner has not approved a test execution scope.

### 2026-12-05 — Task 1.3: shared repair-code decision

- Read-only review of `AvlTree.Node.rebalanceRepairWithWriteLocksImpl`, `earlyRepairExitAllowed`,
  `repairLocalIteration`, `repairLocalIterationWithParentMonitor`, `repairLocalIterationWithParentAndCurrentMonitors`,
  `hasOutstandingRepair`, and the local rotation continuation selection.
- The production default `earlyRepairExitAllowed()` is `true`. The loop has no “stop after first rotation” branch. After
  a local rotation, it checks whether the current subtree, the new local root, or the original parent still has an
  outstanding height/balance obligation. It continues at the target selected by those checks.
- In `AvlTreeDeletionShapedRepairTest.unchangedHeightButInvalidBalanceCanCascadeThroughTwoHigherRotations`, node `2`
  recomputes to its stored height `3` but has balance `-2`, so it is not `consistentUnchanged` and enters local
  rebalance. The first `RIGHT_LEFT` rotation reduces the affected subtree; the original parent node `5` remains
  unbalanced, so it becomes the next target. The second `RIGHT_LEFT` rotation at node `5` is observed with the same
  repair ID. This is the relevant multi-ancestor deletion-shaped continuation.
- In `AvlTreeDeletionShapedRepairTest.balancedUnchangedAncestorIsTheRunLevelEarlyExitPointAfterHeightDecrease`, node `2`
  recalculates from height `2` to `1` and passes the obligation upward to node `3`. Node `3` retains height `3` and is
  balanced. Because a change has already occurred, the previous iteration ascended, and no deferred obligation exists,
  the outer `changed` / `ascended` / `!deferred` condition selects `null` and stops before continuing above node `3`.
- `deferred` remains sticky for the repair run. An invalid-rotation-input descent or a retry after rotation prevents the
  run-level early exit; if continuation selection otherwise returns `null`, the loop continues to the previous parent.
  The Task 1.2 deletion-shaped tests do not exercise every deferred branch, but no direction-dependent height predicate
  is used there.
- Decision: reuse the existing repair implementation unchanged for the restricted extreme-descendant deletion feature.
  Do not add a delete-only repair entry, disable `earlyRepairExitAllowed()`, or force every deletion repair to the
  sentinel without a concrete counterexample.
- Scope limitation: this decision establishes the sequential height-decrease compatibility of the repair core, not the
  correctness of the yet-to-be-implemented unlink, the I2/I4 mutation protocol, repair-cursor responsibility handoff
  under concurrency, or optimistic lookups after retirement. Those remain later tasks.
- No Java source changed. No compile check or tests were run. The owner has not approved a test execution scope.

### 2026-12-05 — Task 3.1: largest-descendant implementation

- Added `Node.deleteLargestDescendant()` and refactored the smallest/largest implementations to share
  `deleteExtremeDescendant(boolean smallest)` and `unlinkExtremeDescendant(boolean smallest)`. This keeps candidate
  selection, top-down lock acquisition, post-wait relationship validation, replacement-child locking, I2 marking, detach
  semantics, reverse-order unlock, and former-parent repair handoff in one implementation.
- For largest deletion, the candidate is the rightmost node in the receiver's right subtree, or the rightmost node in
  its left subtree when no right subtree exists. The candidate has no right child; its sole possible replacement is its
  left child. The smallest direction remains the mirror (leftmost candidate and optional right replacement).
- The shared operation preserves the receiver, returns the removed node after shared repair, returns `null` without
  mutation when there are no strict descendants, throws `IllegalStateException` for a sentinel or detached receiver, and
  retains the removed node's pre-detachment height/key/value while clearing its parent and child links.
- No repair-loop, rotation, insert, traversal, or value-update code changed.
- Compile checks: all production Java sources compiled with `javac --release 18` (35 class files). The existing
  contract, deletion-shaped repair, and smallest end-to-end test sources plus `InstrumentedAvlTreeSupport` and
  `AvlTreeValidator` compiled against temporary minimal JUnit API stubs (17 class files); this is only a source/type
  check, not a compile against the project JUnit dependency. No tests were run; the project owner has not approved a
  test execution scope.

### 2026-12-05 — Task 3.2: largest-direction and cross-direction tests

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteLargestDescendantTest.java`. It invokes the
  production `deleteLargestDescendant()` method and covers a single `RIGHT` rotation, a single `LEFT_RIGHT` double
  rotation, and transplantation of the candidate's sole left child.
- Added a paired mirror test that constructs the Task 2.3 two-`RIGHT_LEFT` cascade fixture and a structural mirror using
  key transform `key' = 100 - key` with left/right swapped. It invokes smallest deletion on the original and largest
  deletion on the mirror, then checks the corresponding removed-node identities, the expected `RIGHT_LEFT` sequence at
  keys 2 and 5 versus `LEFT_RIGHT` at keys 98 and 95, same-repair-ID grouping for both pairs, mirrored final topology,
  all surviving node identities, parent reciprocity, BST ordering, recursively recomputed heights, AVL balance, and even
  structure versions.
- The earlier Task 3.1 fixture correction (`leftOther` key 25 rather than 15) is included in this package.
- Compile checks: all production Java sources compiled with `javac --release 18` (35 class files). The focused test
  sources, `InstrumentedAvlTreeSupport`, and `AvlTreeValidator` compiled with `javac --release 18` against temporary
  minimal JUnit API stubs (19 class files). This is a compile/type check only; it is not a compile against the project's
  actual JUnit dependency. No JUnit tests were executed; the owner must approve the test scope first as required by
  `../../../../AGENTS.md`.
- No production source changed in Task 3.2.

### 2026-12-06 — Task 4.1a: deterministic repair-cursor handoff interleaving

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteCursorHandoffTest.java`. The fixtures model a
  structurally connected tree with a pending local repair at the largest descendant. This deliberately isolates the
  cursor-retirement protocol instead of duplicating the sequential deletion tests that produce ordinary height-reduction
  and rotation cases.
- Lock-winner schedule: an old repair reaches a RIGHT rotation while owning the cursor and its parent. A second
  `deleteLargestDescendant()` is started and observed blocked in stable structure-lock acquisition. The JVM can report
  `BLOCKED` while it tries to enter the node's intrinsic monitor, or `WAITING` after it reaches `Object.wait()` for
  logical ownership; the helper accepts either state only while the stack contains `Node.waitForWriteLock()`. After the
  old repair releases the neighborhood, the delete walks the updated topology, removes the same cursor, and repairs from
  its former parent. The test uses a rotation callback and latches; it does not use sleeps.
- Detach-winner schedule: the old repair is paused at its entry point before acquiring iteration locks.
  `deleteLargestDescendant()` removes that cursor, transplants its only child, and completes repair from the former
  parent. The old repair is then released; it observes `parent == null` and terminates. The test verifies both the
  handoff and the final AVL invariants.
- These tests establish the two specific cursor-handoff schedules for a prepared pending-repair state. They do not yet
  cover delete-versus-insert, arbitrary delete-versus-rotation, same-receiver/nested/opposite-end deletes, or optimistic
  lookup during retirement; those remain in Task 4.1b / 4.3.
- All production sources compiled with `javac --release 18` (35 class files). The new test plus
  `InstrumentedAvlTreeSupport` and `AvlTreeValidator` compiled with `javac --release 18` against temporary minimal JUnit
  API stubs (14 class files). This is only a source/type check, not compilation against the project's actual JUnit
  dependency. No JUnit tests were executed; the owner must approve the test scope first as required by
  `../../../../AGENTS.md`.

### 2026-12-06 — Task 4.1a follow-up: JVM thread-state assertion correction

- The first execution of `repairOwnsCursorFirst_largestDeletionWaitsAndUsesPostRotationPath` failed in the test helper,
  not in the AVL operation. The observed worker stack was in `Node.waitForWriteLock()` and its JVM state was `BLOCKED`,
  while the helper only accepted `WAITING`.
- This is expected for the current locking implementation: repair holds the node's intrinsic monitor across a local
  iteration; the competing delete can therefore block while entering the `synchronized (this)` section at the start of
  `waitForWriteLock()`. If it enters that monitor before the logical owner is released, it can instead call
  `Object.wait()` and be reported as `WAITING`.
- Updated `awaitStructureLockWait()` to accept either `BLOCKED` or `WAITING`, but only when the captured stack still
  contains `AvlTree$Node.waitForWriteLock()`. This keeps the assertion tied to the intended acquisition point and
  remains deterministic without sleeps. No production source changed. The test was not rerun; owner approval of test
  scope remains required by `../../../../AGENTS.md`.

- **Rerun pending:** the owner's first run exposed that the test helper accepted only `WAITING`, although the actual
  worker was `BLOCKED` at intrinsic-monitor entry in `Node.waitForWriteLock()`. The helper now accepts both JVM states
  when that exact method is on the stack. Re-run both tests in `AvlTreeExtremeDeleteCursorHandoffTest` before marking
  Task 4.1a complete.

### 2026-12-06 — Task 4.1b: mutation and lookup interleaving test sources

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteinterleavingTest.java` with deterministic
  latch-driven cases for delete versus insert on the extreme path, nested-receiver delete during a real rotation, two
  same-receiver smallest deletes, opposite-end deletes on one receiver, and tree-level optimistic lookup during the
  unlink-to-repair interval.
- The nested-receiver case pauses after the outer delete's `LEFT` rotation while the rotation still owns its local lock
  neighborhood; the nested delete is observed waiting in `Node.waitForWriteLock()`, then proceeds after the
  post-rotation topology is stable.
- The insert/delete case pauses the insert after publishing a new minimum while its publication target is still
  structure-owned. The delete is observed waiting on that target, then resumes after publication and must remove the
  newly published minimum by following the updated extreme path.
- Same-receiver cases pause the first operation after unlink and after all mutation locks have been released but before
  repair starts. A second public delete commits against the current topology and repairs; the first repair then resumes.
  This directly checks the intended unlink-to-repair overlap, rather than pretending both mutations hold their unlink
  locks simultaneously.
- The lookup case pauses after the candidate has been fully detached but before repair has completed. It checks
  `findNodeInTree` and `findInTree`; it does not claim coverage of a reader that began before or during the marked
  unlink window. Direct `Node.find` and live iterators remain for Task 4.3 / separate API-contract review.
- Compiled all main Java sources with `javac --release 18` (35 class files). Compiled `AvlTreeValidator`,
  `InstrumentedAvlTreeSupport`, the corrected Task 4.1a test class, and the new Task 4.1b test class against temporary
  minimal JUnit API stubs (21 class files). This is only a source/type check and not compilation against the project's
  actual JUnit dependency. No JUnit tests were executed; approval of the focused test scope is still required by
  `../../../../AGENTS.md`.
- No production source changed in Task 4.1b. Task 4.1a remains pending its requested rerun after the JVM thread-state
  assertion correction.

### 2026-12-06 — Task 4.2: bounded extreme-delete stress source

- Added `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteStressTest.java`. It runs two reproducible
  seeds (`0x4D595DF4D0F33173` and `0x1234ABCD5678EF90`) with six coordinated workers and 300 operations per worker per
  seed: two concurrent insert workers, one smallest-delete worker, one largest-delete worker, and two optimistic
  tree-lookup workers. All insert keys are greater than the retained receiver key `0`, so the test exercises mutation
  within the receiver's strict-descendant domain without intentionally deleting the receiver itself.
- The test is bounded by a 30-second worker completion timeout. It records all worker failures, checks that a node
  identity is never returned by more than one deletion, and after quiescence validates AVL/BST invariants, parent/child
  reciprocity, stored heights, receiver identity, and that returned detached identities are absent from the live tree.
- The test was added only after the deterministic Task 4.1a / 4.1b sources were prepared. Their runtime results remain
  pending; Task 4.1a still specifically needs the rerun after the `BLOCKED` / `WAITING` assertion correction.
- Compile checks: all production sources compiled with `javac --release 18` (35 class files). The focused test sources,
  including the new stress test, compiled with `javac --release 18` against temporary minimal JUnit API stubs (22 class
  files). This is only a source/type check, not compilation against the project's actual JUnit dependency. No JUnit
  tests were executed; the owner must approve the test scope first as required by `../../../../AGENTS.md`.
- No production source changed in Task 4.2. Task 4.2 remains in progress until the owner runs the focused deterministic
  and stress test classes and reports exact results.

### 2026-12-06 — Owner validation of Tasks 4.1 and 4.2; Task 4.3 traversal-retirement review

- The project owner reported that all old and newly added tests (including the corrected Task 4.1a tests, Task 4.1b
  interleaving, and Task 4.2 stress test) ran green. Exact IDE commands/output were not included in the chat, so this is
  recorded as owner-reported runtime validation rather than independently reproduced output.
- Reviewed `optimisticSearch`, `findNodeInTree`, `findInTree`, `isExpectedChild`, and `tryCreateRecoveryAnchor` against
  the extreme-delete unlink protocol. The former parent's child-pointer update is I2-marked; stale traversal snapshots
  therefore fail the parent-version recheck and/or reciprocal relation check. A detached recovery candidate is rejected
  because its `parent` is null; if a race still observes its former parent, the former parent's changed version and
  no-longer-reciprocal edge reject the anchor. Recovery can continue with a higher recorded ancestor or restart from the
  root.
- The surviving inward subtree of an extreme candidate is transplanted into the same child position and remains within
  the same BST interval. This does not constitute a downward rotation or the key-range shrink tracked by
  `downRotationGeneration`; deletion does not increment or repurpose that generation.
- Added `AvlTreeOptimisticTraversalRetirementTest` with three deterministic schedules using a blocking query-key
  comparator: (1) find pauses while comparing the candidate and resumes after that candidate is deleted; (2) find
  resumes after both the current candidate and its immediate parent have been deleted, forcing recovery to a higher live
  ancestor; (3) insert uses the same shared optimistic search and must resume from the higher live ancestor before
  publishing.
- Clarified API documentation: tree-level `findNodeInTree` / `findInTree` are optimistic snapshot lookups and do not pin
  node lifetime; a lookup that validates before an overlapping unlink may return a node/value that is detached by use
  time. Direct `Node.find` and live `AvlMap` iterators require external synchronization with structural mutation.
- No traversal algorithm logic or `downRotationGeneration` semantics were changed. Runtime execution of the new focused
  test class remains owner-gated under `../../../../AGENTS.md`.

### 2026-12-06 — Task 4.3 test-fixture correction after owner run

- The first owner execution exposed two timeouts in `AvlTreeOptimisticTraversalRetirementTest`: the second test searched
  for key `70` and the third inserted key `65`, while both tests waited for the comparator to reach candidate `20`. In
  the fixture, those query paths go right from receiver `50` and therefore never visit node `20`.
- Corrected both query keys to `20`. The lookup test now pauses at the minimum node `20`, then deletes `20` and its
  former parent `30`; after recovery through the higher live receiver it must report `20` absent, while key `70` remains
  searchable. The insert test uses the same schedule and inserts key `20` after both old anchors have been retired.
- This is a test synchronization/fixture-path correction only. No production code or traversal algorithm was changed.
  The corrected tests have not yet been run by the owner.

### 2026-12-06 — Task 5.1: architecture documentation for extreme-descendant deletion

- Updated `../../architecture/architecture.md` with the bounded node-level deletion lifecycle and its boundary relative
  to arbitrary-key deletion and the `AvlMap` API.
- Updated `../../architecture/locking-protocol.md` to remove the obsolete “absence of deletion” assumption and document
  the actual top-down lock order, revalidation, I2 mark windows, detached-node state, lock release before repair, and
  supported concurrency boundary.
- Updated `../../architecture/tree-structure.md` to distinguish insert and delete repair seeds and to explain the stable
  identity and detached lifecycle of an extreme candidate.
- Updated `../../architecture/repair-convergence.md` to align the concurrency validation notes with the owner-reported
  green Task 4.1 / 4.2 test runs while preserving the pending status of the corrected Task 4.3 traversal-retirement test
  class.
- `../../architecture/optimistic-traversal.md` already contains the Task 4.3 review: parent-version and reciprocal-edge
  validation, recovery-anchor rejection/fallback, the unchanged role of `downRotationGeneration`, snapshot semantics,
  and the boundary around `Node.find` and live iterators. It was reviewed and left unchanged in Task 5.1.
- Documentation-only change. No source files changed; no compilation or tests were run. The corrected
  `AvlTreeOptimisticTraversalRetirementTest` remains pending owner execution.

### 2026-12-06 — Owner validation of corrected Task 4.3 and complete test set

- The project owner reported that `AvlTreeOptimisticTraversalRetirementTest` now passes after the fixture-path
  correction (both query keys target candidate `20`, which is reached through `50 -> 30 -> 20`).
- The owner additionally reported that all other new and existing tests pass. This confirms Tasks 4.1, 4.2, and 4.3 from
  the owner's actual test runs. Exact IntelliJ/JUnit command lines and a machine-readable report were not included in
  the session; this is recorded as owner-reported validation.
- Task 4.3 is therefore complete. No production traversal algorithm change was required. The documented API boundary
  remains: optimistic tree-level lookup results do not pin node lifetime; direct `Node.find()` and live iterators
  require external synchronization with structural mutation.

### 2026-12-06 — Task 5.2: known-issue and architecture-decision updates

- Appended a closed, merge-marked annotation to `../../KIs/solved/KI005-concurrent-deletion-is-incomplete.md`. The
  original historical text was preserved. The annotation records the verified extreme-descendant deletion scope,
  explains that repair termination is conditional and direction-neutral (not a first-rotation stop), and explicitly
  leaves KI005 open for arbitrary-key/two-child deletion and unsupported APIs.
- Appended a closed, merge-marked follow-up annotation to `../../ADRs/ADR003-early-repair-termination.md`, preserving
  its original insert-era decision and evidence.
- Added `../..` as the accepted durable decision for the restricted deletion scope, reuse of shared repair, I2/I4
  protocol, retired-cursor handoff, and traversal/API boundaries.
- Updated `../../KIs/known-issues.md` and `../..` indexes. Updated `../..` to record the owner-reported green Task 4.3
  run and to link the correct ADR files.
- Documentation-only change. No source files changed; no compilation or tests were run in this task.

### 2026-12-06 — Task 5.3: branch handoff

- Added the required append-only `HANDOFF.md`. It records the bounded extreme-descendant deletion scope, exact API
  semantics, shared repair rationale, I2/I4 lock and cursor-handoff protocol, optimistic lookup lifetime semantics,
  exact changed-file inventory relative to the uploaded project baseline, owner-reported validation, and remaining
  limitations.
- The owner reported that all existing and new tests passed, including the corrected
  `AvlTreeOptimisticTraversalRetirementTest`. The exact IntelliJ run configuration/CLI command and machine-readable test
  summary were not supplied; the handoff records this limitation rather than inventing commands or counts.
- The downloaded repository snapshots contain no `.git` metadata. The existing documentation directory establishes merge
  number `015`, but the actual checked-out branch name, merge base, HEAD commit, and whether `014` is already merged
  must be verified in the owner's Git checkout before tagging/merging.
- Documentation-only change. No source or test files changed; no compilation or tests were run for Task 5.3. Task 5.4
  remains as the final owner-gated compile/test and merge-readiness check.
