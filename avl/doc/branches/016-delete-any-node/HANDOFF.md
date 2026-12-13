# HANDOFF — 016-delete-any-node

- **Branch:** `feature/016-delete-any-node`
- **Merge tag (planned):** `016-delete-any-node`
- **Date:** 2026-12-06
- **Status:** Implementation and focused validation recorded; final merge review remains open.

## Scope delivered

This branch adds the tree-level arbitrary-key deletion primitive `AbstractTree.delete(K)`.
It reuses the shared optimistic search and repair mechanisms and returns the detached target node,
or `null` when the key is absent. The detached node retains its key, value, and pre-delete stored
height; its topology links are cleared.

For a two-child target, the implementation transplants the inclusive in-order successor (the
minimum of the target's right subtree), preserving node identity rather than copying key/value
data. The shared `replaceNodeToDeleteByExtremeDescendant(boolean, Node)` operation handles both the
legacy strict-extreme unlink mode (`nodeToDelete == null`) and the arbitrary two-child replacement
mode (`nodeToDelete != null`). The replacement mode installs the target's subtrees under the
successor first, pastes the successor at the target's former parent second, and cuts it from its
former parent last, all under I2 marking. A deep successor
transplant increments `rangeShrinkGeneration` along the old left spine through the successor's
former parent, excluding the successor. All mutation locks are released before shared repair starts.

The primitive is intentionally tree-level. `AvlMap.remove()`, `AvlMap.clear()`, and bulk
collection-removal APIs are not wired by this branch.

## Validation evidence

The owner-approved focused Maven run was:

```bash
mvn "-Dtest=AvlTreeDeleteAnyNodeContractTest,AvlTreeSuccessorRangeShrinkInterleavingTest" test
```

Reported result: **12 tests, 0 failures, 0 errors, 0 skipped**.

The focused contract coverage includes absent keys, leaf/root-leaf deletion, one-child/root-one-child
deletion, direct and deep successors with and without a right child, detached-node identity/state,
expected key sets, and reachable-node counts. The deterministic same-key delete overlap uses
explicit synchronization and bounded joins.

The successor-range interleaving test pauses an insert for key 55 at old-spine node 61 while
deleting target 50 and promoting successor 60. On resumption, the next comparison is against the
new root 60. The strict structural validator is run only at quiescent points.

Additional reported checks:

- `mvn -DskipTests package`: successful.
- `git diff --check`: successful.
- The owner subsequently ran `mvn -Dtest=AvlTreeConcurrencyDeleteTest test`: 127 tests,
  0 failures, 0 errors, 0 skipped.
- The full Maven test suite was not run; the 127-test result is limited to `AvlTreeConcurrencyDeleteStressTest`.

These results are the focused evidence reported for Tasks 2.3 and 2.3.1; they are not a proof of
all concurrent executions.

## Concurrency scope and remaining work

The deterministic same-key delete overlap and successor-range insert restart are covered. The
following remain open:

- delete-vs-delete conflicts involving ancestor/descendant targets or successor-path conflicts;
- delete-vs-insert and delete-vs-rotation schedules beyond the tested successor-range boundary;
- optimistic lookup overlap while a target/successor is being transplanted;
- the mixed bounded stress test and full-suite evidence;
- wiring map/set removal and bulk-removal APIs;
- concurrent guarantees for direct recursive `Node.find()` and live iterators.

The restricted cursor-retirement handoff documented for extreme-descendant deletion is not a
general proof for arbitrary two-child deletion. KI005 therefore remains open.

## Documentation

The current architecture documentation was updated in:

- `../../architecture/architecture.md`
- `../../architecture/tree-structure.md`
- `../../architecture/locking-protocol.md`
- `../../architecture/optimistic-traversal.md`
- `../../architecture/repair-convergence.md`

The 016 annotation was appended to KI005 without rewriting its historical content. Accepted
ADR-005 records the arbitrary-key successor transplant and range-shrink invalidation decision and
is indexed in `../../ADRs/architecture-decision-records.md`. The branch-specific implementation,
test, and validation status remains in `FOLLOWUP.md` and `legacy/DESIGN-REVIEW.md`.

## Merge readiness

This handoff records scope and evidence; it does not grant final merge approval. Before merging,
perform the final branch diff review, confirm the intended file set and absence of historical-log
rewrites, run the approved build check as appropriate, and obtain owner approval for any additional
runtime concurrency tests. Apply the `016-delete-any-node` merge tag only to the reviewed commit.

## Latest owner validation update — 2026-12-06

The owner reports `mvn -Dtest=AvlTreeConcurrencyDeleteTest test` completed successfully:
**127 tests, 0 failures, 0 errors, 0 skipped**. This supersedes the earlier statement that the
class-level concurrency run was intentionally not executed. The full Maven test suite was not
run. The result is owner-reported, not independently reproduced during this documentation update.

The current shared replacement operation is `replaceNodeToDeleteByExtremeDescendant(boolean,
Node)`: `null` retains the 015 strict-extreme unlink behavior; a non-null target selects the
inclusive minimum of the target's right subtree and performs arbitrary two-child replacement.
Its pointer order is successor-subtrees first, paste at target position second, cut at old parent
last. The old successor left spine is captured before rewiring and used for I2-covered
`rangeShrinkGeneration` invalidation.
<!-- BEGIN 016 annotation: 2026-12-11, KI010 implementation and validation -->
### KI010 implementation and validation update (2026-12-11)

The earlier staged-transplant description above is historical. The implemented deep successor/predecessor correction now takes stable structural ownership top-down along the complete straight extraction path, leaving intermediate nodes structurally unmarked during acquisition. The transplant retains critical odd-version markings on the deleted target, its parent, the extreme node and the extreme's former parent. While these remain marked and all stable locks remain owned, each intermediate spine node is marked, its `rangeShrinkGeneration` incremented, and unmarked **sequentially**. Only after complete invalidation are the critical marks and locks released, before shared AVL repair. This is not simultaneous whole-spine marking. The detached-node return contract remains unchanged.

The owner reproduced three KI010 defects before the correction: deep successor and predecessor false-negative deletes and duplicate insertion of successor key 60 when the successor had inward child 62. After the correction, all three deterministic regressions passed. Additional reported results: 26 existing insertion/rotation interleavings, one delete/delete repair interleaving, one rotation-before-extraction test, one overlapping deep-delete test, one temporary instrumented stable-lock contention test, and bounded mixed-operation stress passed in their targeted runs. After removing the global production test hooks and their dependent contention test, a focused six-test Maven run passed with zero failures/errors/skips. The full suite was not reported as run; passing tests are not a general concurrency proof.

Exception cleanup for critical markings and the inward replacement child was improved. Fatal errors during a partially completed pointer mutation have no rollback guarantee. An independent source review found no concrete counterexample to delayed invalidation in the examined schedules, but did not prove full linearizability, progress or all repair interactions. The possible update-after-delete lost-update schedule is separately tracked as unconfirmed KI011. KI005 remains open for broader API and concurrency scope.

Merge approval remains pending final diff review, architecture-document consistency, historical-log compliance, approved test scope, and owner-controlled merge number/tag. See `FOLLOWUP.md` and `HANDOFF-KI010-validation-2026-12-11.md` for the detailed checkpoint.
<!-- END 016 annotation: 2026-12-11 -->
