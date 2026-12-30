# ADR-005: Arbitrary-key deletion uses successor transplant and range-shrink invalidation

- **Status:** Accepted
- **Date:** 2026-12-06
- **Scope:** `AbstractTree.delete(K)`, two-child successor transplant, optimistic traversal invalidation, and shared AVL
  repair
- **Branch context:** `016-delete-any-node`; see [FOLLOWUP.md](../branches/016-delete-any-node/FOLLOWUP.md)

## Context

The tree-level extreme-descendant operations introduced in merge 015 remove only a strict
extreme descendant of a receiver. Arbitrary-key deletion adds a distinct case: when the target has
two children, a replacement node must be selected and transplanted without changing the identity
or payload associated with any surviving key.

The replacement is the in-order successor, the minimum of the target's right subtree. Selecting
the minimum must be inclusive of the right-subtree root, because that node may itself be the
successor. A deeper successor has an optional right child that must be reconnected at the
successor's former position.

The transplant also changes the accepted key range of the successor's former left spine. A
concurrent optimistic insert may have descended into that spine under the old lower bound and may
retain a deep local recovery anchor whose direct parent edge is unchanged. Even after the
structural commit finishes and versions become even, the old anchor may no longer be valid for the
insert's key.

## Decision

### 1. Expose a tree-level arbitrary-key primitive

`AbstractTree.delete(K)` reuses the shared `optimisticSearch()` phase.

- If the key is absent (or the key argument is null), return `null` without mutation.
- If present, return the detached target node after the shared repair operation completes.
- Retain the detached node's key, value, and pre-delete stored height.
- Clear its `parent`, `left`, and `right` references.
- Preserve the identity of every surviving node; never copy the successor's key or value into the target.

This decision does not wire `AvlMap.remove()`, `AvlMap.clear()`, or bulk collection-removal APIs.

### 2. Use the inclusive in-order successor for a two-child target

Let T be the target, G its former parent, L and R its left and right subtrees, S the minimum node
of R, P the former parent of S, and C the optional right child of S.

- If S is R (the direct-successor case), S remains connected to C on its right.
- If S is deeper, P's left edge is replaced by C, then S receives L and the original R as its
  left and right subtrees.
- S is attached at G in place of T.
- T is detached, retaining its payload and old stored height.
- S receives T's stored height before repair.

### 3. Reuse the extreme-descendant operation for the successor transplant

Acquire stable structure ownership top-down: G, T, T's child roots (left before right), the
successor's left path, and S's optional right child. Revalidate every sampled reciprocal
parent/child relation after a potentially blocking acquisition. If the target's observed relation
is stale, release and retry the optimistic search.

With the complete lock set held, the shared operation
`replaceNodeToDeleteByExtremeDescendant(boolean smallest, Node nodeToDelete)` executes the
replacement mode when `nodeToDelete` is non-null. It first installs T's left subtree under S and,
for a deep successor, T's right subtree under S, updating the moved subtree-root parent fields.
It then pastes S at G in place of T, and finally cuts S from P's left edge, reconnecting C there.
This order deliberately preserves the successor at the replacement position before its old edge
is removed. The operation retains the legacy strict-extreme unlink behavior when
`nodeToDelete == null`; both modes share the extreme-path search and top-down lock acquisition.
The commit is protected by I2 marks and hands off to repair only after mutation locks are released.

Keep I2 marking active across the complete child-pointer commit on every child-pointer owner. The
commit is one structural operation and one repair handoff; do not invoke a public extreme-descendant
delete as a completed sub-operation. Release every mutation lock before starting repair.

### 4. Invalidate retained key-range anchors after a deep successor transplant

Generalize the traversal-generation metadata as `rangeShrinkGeneration`. For a deep successor
transplant, increment it for each node on the old left spine from R through P, inclusive, excluding
S. Perform these increments inside the combined I2-marked commit.

The generation records a historical key-range assumption; it is not repair state. A retained
optimistic recovery anchor containing an affected node is rejected after the generation changes,
even if the node's direct edge and its now-even structural version would otherwise appear stable.
The insert then recovers through a valid anchor or restarts from the root.

A direct successor has no deeper old left spine to invalidate. The changed target/successor/parent
relations remain protected by the ordinary I2 version and reciprocal-edge checks.

### 5. Reuse shared repair with a case-specific live seed

After all mutation locks are released, invoke the existing shared repair convergence routine:

| Delete case                    | Repair seed                 |
|--------------------------------|-----------------------------|
| Leaf or one child              | Target's former parent G    |
| Two children, deeper successor | Successor's former parent P |
| Two children, direct successor | Successor S                 |

Repair must be invoked even if the seed's stored height is numerically unchanged, because its
balance may have become invalid. Do not introduce a delete-specific repair loop or assume that the
restricted cursor-retirement handoff from extreme-descendant deletion proves all arbitrary-delete
repair-cursor schedules.

## Consequences

**Positive:**

- The detached target remains the same node object and retains its key/value payload.
- The successor remains the same node object and is moved into the target's former position.
- Direct and deep successor cases use the shared extreme-descendant operation and one combined
  structural commit.
- I2 protects pointer writes and the range-generation increments.
- Optimistic inserts that retained an old key-range anchor on the deep successor spine can reject
  that anchor and recover after the range shrinks.
- The existing shared repair loop handles deletion-induced height reduction without a
  delete-specific repair implementation or a tree-wide structural gate.

**Constraints and remaining work:**

- The focused validation covers sequential delete contracts, direct/deep successor cases,
  detached identity/state, exact expected key sets and reachable counts, deterministic same-key
  delete overlap, and the stale-insert successor-range restart.
- The owner-approved focused run passed 12 tests with zero failures/errors/skips; the package
  build and `git diff --check` passed for Task 2.3.1.
- The mixed concurrency stress test and full suite were not run in that scope.
- Ancestor/descendant and successor-path delete conflicts, delete-vs-rotation schedules beyond the
  successor-range boundary, and optimistic lookup overlap during transplant remain open.
- `AvlMap.remove()`, `AvlMap.clear()`, bulk removal, and concurrent safety for direct recursive
  `Node.find()` or live iterators are not provided by this primitive.

## Verification references

- [Known issue KI005](../KIs/solved/KI005-concurrent-deletion-is-incomplete.md)
- [Tree architecture](../architecture/architecture.md)
- [Tree structure](../architecture/tree-structure.md)
- [Locking protocol](../architecture/locking-protocol.md)
- [Optimistic traversal](../architecture/optimistic-traversal.md)
- [Repair convergence](../architecture/repair-convergence.md)
- [Design review](../branches/016-delete-any-node/legacy/DESIGN-REVIEW.md)
- [Branch work plan and validation record](../branches/016-delete-any-node/FOLLOWUP.md)

<!-- BEGIN 016 annotation: 2026-12-11, KI010 protocol correction -->

### 016 annotation: delayed extraction-spine invalidation (2026-12-11)

The earlier staged-commit and spine-marking descriptions above are historical design records. Subsequent KI010
deterministic tests exposed false-negative deletion for both deep successor and deep predecessor transplantation, and
duplicate insertion when the promoted successor had an inward child. The owner selected a refinement of the original
complete-extraction-path proposal (Idea 4).

For deep successor or predecessor extraction, the implementation now acquires stable structural ownership **top-down
along the complete straight extraction path** while leaving intermediate spine nodes structurally unmarked. The
transplantation retains critical odd structure versions on the deleted target, its parent, the extreme node and its
immediate former parent. **After transplantation**, the writer sequentially marks each affected intermediate spine node,
increments its `rangeShrinkGeneration`, and unmarks it. All required invalidation completes before critical markings and
stable ownership are released. These steps occur one node at a time; there is no atomic simultaneous marking of the
entire path. Shared AVL repair starts after mutation locks are released.

This update supersedes the historical claim that the complete old spine remains I2-marked throughout the pointer commit;
it does **not** supersede the detached-node return contract, identity preservation or the shared repair handoff. The
predecessor direction is symmetric. Exception cleanup for nested markings and the successor's inward child was
strengthened. Temporary global test hooks used to observe lock contention were subsequently removed.

Owner-reported validation: three original KI010 regressions, 27 existing rotation/repair tests,
rotation-before-extraction, overlapping deep deletion, stable-lock contention while hooks were installed, and bounded
mixed-operation stress passed in targeted runs. After hook removal, a focused six-test run passed. These results are not
a formal concurrency/linearizability proof or a full-suite run. Remaining concerns include fatal errors during a
partially completed pointer commit, unproven general liveness, and the separately suspected KI011 lost-update race.

See the 016 branch HANDOFF/FOLLOWUP and `KI011-concurrent-update-after-delete-may-be-lost.md` for status and follow-up.
<!-- END 016 annotation: 2026-12-11 -->
