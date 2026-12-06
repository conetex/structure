# KI005: deletion is incomplete


**Status:** Open; outside insert/repair scope.

`deleteRecursiveNEW` is a placeholder and is not covered by the documented insert/repair guarantees.

**Note (branch 011):** Several insert-side arguments now assume insert-only operation; deletion needs its own argument for each:

- Early repair termination stops at the first ancestor whose height is unchanged. This is sound because stored heights only grow and each insert needs at most one rotation. Deletion can shrink heights and may need several rotations per operation.
- Invariants I2 (marking only around child-pointer writes) and I4 (repair obligation) must be re-validated for every deletion pointer write.
- Optimistic traversal assumes stable node identity without retirement.

See [ADR-early-repair-termination.md](../ADRs/ADR003-early-repair-termination.md).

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

This annotation supplements the historical insert-only assessment above; it does not rewrite the original entry or close KI005.

### Verified deletion scope

- `AvlTree.Node.deleteSmallestDescendant()` and `AvlTree.Node.deleteLargestDescendant()` are implemented for a receiver's strict descendants. The selected extreme has no child on the selected extreme side and therefore has at most one inward child to transplant.
- The removed node is detached without copying keys or values to another node. Its key, value, and pre-detachment stored height are retained; its parent and child links are cleared.
- The unlink follows the node-local top-down locking protocol, marks child-pointer writes according to I2, and starts the shared repair at the removed node's former parent after releasing the unlink locks. Repair is invoked even when that parent's stored height is unchanged.
- The repair loop is shared with insert and was not changed for these operations. The repair predicates are direction-neutral: a recomputed-height difference detects either growth or shrinkage, and an unchanged height with an invalid balance still requires local rebalance.

### Repair termination clarification

The production early exit is **conditional**, not an unconditional stop at the first unchanged height and not a stop after the first rotation. A run can stop at a `consistentUnchanged` node only when the run has already changed something, the previous iteration ascended to that node, and no obligation was deferred. `consistentUnchanged` requires both equal recomputed/stored height and a valid AVL balance. A rotation may be followed by another rotation at a higher ancestor in the same repair invocation; deferral keeps the run ascending conservatively.

For the implemented extreme-descendant deletion shape, the existing repair loop and its conditional early exit were validated by the deletion-shaped multi-rotation cases, the cursor-retirement handoff interleavings, mutation/lookup interleavings, the bounded stress test, the optimistic traversal-retirement tests, and the project's existing tests. The project owner reported all old and new tests green on 2026-12-06. This is evidence for the implemented scope and exercised schedules, not a proof for arbitrary deletion or every possible execution.

### Remaining scope of KI005

KI005 remains **Open** for general deletion. The following are not established by this branch:

- arbitrary-key `delete(key)` and deletion of a node with two children;
- `AvlMap.remove()` and `AvlMap.clear()`;
- a generic node-retirement/redirect protocol beyond the restricted extreme-descendant cursor handoff;
- concurrent safety of direct recursive `Node.find()` or live `AvlMap` iterators (these require external synchronization with structural mutation).

See [ADR-004](../ADRs/ADR-004-extreme-descendant-deletion-shares-repair.md), [ADR003](../ADRs/ADR003-early-repair-termination.md), and the current [repair convergence](../architecture/repair-convergence.md) and [optimistic traversal](../architecture/optimistic-traversal.md) documentation.
<!-- END 015-delete-extreme-descendants annotation -->
