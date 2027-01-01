# KI005: deletion is incomplete

`deleteRecursiveNEW` is a placeholder and is not covered by the documented insert/repair guarantees.

**Note (branch 011):** Several insert-side arguments now assume insert-only operation; deletion needs its own argument
for each:

- Early repair termination stops at the first ancestor whose height is unchanged. This is sound because stored heights
  only grow and each insert needs at most one rotation. Deletion can shrink heights and may need several rotations per
  operation.
- Invariants I2 (marking only around child-pointer writes) and I4 (repair obligation) must be re-validated for every
  deletion pointer write.
- Optimistic traversal assumes stable node identity without retirement.

See [ADR-early-repair-termination.md](../../ADRs/ADR003-early-repair-termination.md).

## Entry template

```text
## KI-AVL-NNN: title
Status:
Symptom:
Wrong intuition:
Cause:
Rule / consequence:
Regression test:
References:
```

<!-- BEGIN 015-delete-extreme-descendants annotation — 2026-12-06 01:01 CET -->

## Update from 015-delete-extreme-descendants (2026-12-06 01:01 CET)

This annotation supplements the historical insert-only assessment above; it does not rewrite the original entry or close
KI005.

### Verified deletion scope

- `AvlTree.Node.deleteSmallestDescendant()` and `AvlTree.Node.deleteLargestDescendant()` are implemented for a
  receiver's strict descendants. The selected extreme has no child on the selected extreme side and therefore has at
  most one inward child to transplant.
- The removed node is detached without copying keys or values to another node. Its key, value, and pre-detachment stored
  height are retained; its parent and child links are cleared.
- The unlink follows the node-local top-down locking protocol, marks child-pointer writes according to I2, and starts
  the shared repair at the removed node's former parent after releasing the unlink locks. Repair is invoked even when
  that parent's stored height is unchanged.
- The repair loop is shared with insert and was not changed for these operations. The repair predicates are
  direction-neutral: a recomputed-height difference detects either growth or shrinkage, and an unchanged height with an
  invalid balance still requires local rebalance.

### Repair termination clarification

The production early exit is **conditional**, not an unconditional stop at the first unchanged height and not a stop
after the first rotation. A run can stop at a `consistentUnchanged` node only when the run has already changed
something, the previous iteration ascended to that node, and no obligation was deferred. `consistentUnchanged` requires
both equal recomputed/stored height and a valid AVL balance. A rotation may be followed by another rotation at a higher
ancestor in the same repair invocation; deferral keeps the run ascending conservatively.

For the implemented extreme-descendant deletion shape, the existing repair loop and its conditional early exit were
validated by the deletion-shaped multi-rotation cases, the cursor-retirement handoff interleaving, mutation/lookup
interleaving, the bounded stress test, the optimistic traversal-retirement tests, and the project's existing tests. The
project owner reported all old and new tests green on 2026-12-06. This is evidence for the implemented scope and
exercised schedules, not a proof for arbitrary deletion or every possible execution.

### Remaining scope of KI005

KI005 remains **Open** for general deletion. The following are not established by this branch:

- arbitrary-key `delete(key)` and deletion of a node with two children;
- `AvlMap.remove()` and `AvlMap.clear()`;
- a generic node-retirement/redirect protocol beyond the restricted extreme-descendant cursor handoff;
- concurrent safety of direct recursive `Node.find()` or live `AvlMap` iterators (these require external synchronization
  with structural mutation).

See [ADR-004](../../ADRs/ADR004-extreme-descendant-deletion-shares-repair.md), [ADR003](../../ADRs/ADR003-early-repair-termination.md),
and the current [repair convergence](../../architecture/repair-convergence.md)
and [optimistic traversal](../../architecture/optimistic-traversal.md) documentation.
<!-- END 015-delete-extreme-descendants annotation -->


<!-- BEGIN 016-delete-any-node annotation — 2026-12-06 -->

## Update from 016-delete-any-node (2026-12-06)

This annotation supplements the historical KI005 entry and the 015 annotation above. It does not
rewrite either historical assessment and does not close KI005.

### Implemented arbitrary-key tree primitive

- `AbstractTree.delete(K)` now performs tree-level deletion of an arbitrary key using the shared
  `optimisticSearch()` phase. An absent key (or null key) returns `null` without mutation.
- A successful call returns the detached target node. Its key, value, and pre-delete stored height
  are retained; its `parent`, `left`, and `right` references are cleared.
- A target with at most one child is unlinked/transplanted directly. A two-child target is replaced
  by the in-order successor: the minimum node in the target's right subtree, inclusive of the
  right-subtree root. The successor node identity is preserved; key/value copying is not used.
- The two-child transplant is performed by the shared extreme-descendant operation. It installs
  the target's subtrees under the successor first, pastes the successor at the target's former
  parent second, and cuts the successor from its old parent last. The commit is I2-marked; the
  successor receives the target's stored height before repair.
- A deep successor transplant increments `rangeShrinkGeneration` on the old left spine from the
  target's right-subtree root through the successor's former parent, excluding the successor.
  This invalidates retained optimistic recovery anchors whose accepted lower key bound has shrunk.
- All mutation locks are released before the shared repair routine starts. The repair seed is the
  target's former parent for a zero/one-child deletion, the successor's former parent for a deep
  successor, and the successor itself for a direct successor.

### Focused validation evidence

The owner-approved focused validation passed 12 tests with zero failures, errors, or skips:
`AvlTreeDeleteAnyNodeContractTest` and
`AvlTreeSuccessorRangeShrinkInterleavingTest`. The tests cover sequential deletion contracts,
direct/deep successor cases (including optional successor right children), detached identity and
state, exact expected key sets and reachable counts, the deterministic same-key delete overlap,
and the stale insert restart across the successor range shrink. The strict validator runs only at
quiescent points.

`mvn -DskipTests package` and `git diff --check` passed for the reported Task 2.3.1 work.
The owner subsequently ran `mvn -Dtest=AvlTreeConcurrencyDeleteTest test`: 127 tests, zero
failures/errors/skips. The full Maven test suite was not run.

### Remaining open scope

KI005 remains **Open**. The implemented primitive and focused schedules do not establish all
concurrent executions. In particular, the following remain to be validated or implemented:

- broader interleaving coverage beyond the deterministic ancestor/descendant, successor-path,
  insert, rotation, and optimistic lookup schedules now exercised by the 016 tests;
- proof or exhaustive coverage of all concurrent executions, plus broader/full test-suite evidence;
- wiring `AvlMap.remove()`, `AvlMap.clear()`, and bulk collection-removal APIs;
- a general concurrent-retirement contract for direct recursive `Node.find()` and live iterators,
  which remain outside the tree-level optimistic lookup guarantee.

The 015 extreme-descendant cursor-retirement handoff must not be generalized to arbitrary two-child
deletion without a separate proof and dedicated interleaving tests.

See the current [tree architecture](../../architecture/architecture.md),
[locking protocol](../../architecture/locking-protocol.md),
[optimistic traversal](../../architecture/optimistic-traversal.md), and
[repair convergence](../../architecture/repair-convergence.md) documents, together with the
016 branch [design review](../../branches/016-delete-any-node/legacy/DESIGN-REVIEW.md) and
[follow-up plan](../../branches/016-delete-any-node/FOLLOWUP.md).
<!-- END 016-delete-any-node annotation -->
<!-- BEGIN 016 annotation: 2026-12-11, KI010 validation update -->

### 016 follow-up: KI010 transplant correction (2026-12-11)

This annotation preserves the earlier 015 and 016 historical assessments. KI010 investigation subsequently confirmed
three deterministic defects in the original deep-transplant protocol: false-negative deletion after deep successor
promotion, the symmetric predecessor case, and duplicate insertion when successor 60 had inward child 62.

The selected correction stabilizes the full straight extraction path with top-down `lockStructureStable()` ownership.
Intermediate spine nodes remain available to optimistic readers during path acquisition. The transplant retains critical
structural markings while the writer sequentially marks/increments RSG/unmarks every affected intermediate spine node,
before releasing the critical marks and locks. This differs from the earlier all-spine-marked commit description. The
public detached-node contract and shared repair remain unchanged.

Owner-reported validation after the correction includes the three original regressions, 27 existing rotation/repair
tests, a rotation-before-extraction test, overlapping deep deletions, a temporary instrumented stable-lock-contention
test, and bounded mixed-operation stress. Temporary global production test hooks were removed afterward; the final
reported six-test focused run passed (6 run, 0 failures/errors/skips). These are bounded results, not proof of all
schedules or a full test-suite run.

**KI005 remains open** for unimplemented map/collection removal APIs, direct recursive find/live iterator guarantees and
broader concurrency/linearizability/liveness obligations. A separate **unconfirmed** update-after-delete lost-update
hypothesis is tracked as KI011; it is not established by these tests.
<!-- END 016 annotation: 2026-12-11 -->
