# 016-delete-any-node — FOLLOWUP

## Purpose

Implement deletion of an arbitrary key in the concurrent AVL tree, building on merge
`015-delete-extreme-descendants`.

The implementation must preserve stable node identities, optimistic lookup semantics, the I2
structural-marking invariant, the established top-down lock discipline, and the shared repair
convergence algorithm. The public extreme-descendant operations must retain their existing
strict-descendant behavior.

Branch: `feature/016-delete-any-node`
Merge number: `016`
Documentation folder: ``

## Design decisions and constraints

1. **Find phase:** reuse `AbstractTree.optimisticSearch()`; do not introduce a second optimistic
   traversal implementation.
2. **Absent key:** deletion is a no-op and returns `null`.
3. **API:** `AbstractTree.delete(K keyToDelete)` returns the detached node, or `null` if absent.
   The detached node retains its key, value, and pre-delete stored height; its `parent`,
   `left`, and `right` references are cleared.
4. **Two-child replacement:** use the in-order successor: the smallest node in `target.right`,
   inclusive of `target.right`. The successor has no left child and may have one right child.
   Do not use the global minimum among all target descendants.
5. **Zero/one-child cases:** leaf and single-child targets are directly unlinked/transplanted;
   they do not need an extreme search.
6. **Lock order:** acquire from the target's observed parent to the target, then target child roots
   (left before right, matching repair), then descend the successor's left path top-down, then
   acquire the successor's optional right child. Do not acquire the successor neighborhood first
   and then move upward to the target.
7. **Combined commit:** do not call the public strict-descendant deletion operation as a completed
   operation during arbitrary deletion; it would cut and repair too early. The arbitrary delete
   performs one combined transplant commit and one repair handoff.
8. **Successor-subtree-first transplant:** while the complete lock set is held, first assign the
   target's left subtree to `successor.left` and (for a deep successor) the target's right subtree
   to `successor.right`, updating both subtree-root parent references. Then paste the successor at
   the target's former parent, and finally cut it from its former parent, reconnecting its optional
   right child there. The old successor left-spine path is captured before rewiring for subsequent
   range-shrink invalidation. The successor remains reachable at the target's former position; the
   temporary duplicate reachability/cycle is confined to the I2-marked, fully locked commit.
9. **I2:** acquire all locks before mutation. Keep the structure versions of every child-pointer
   owner odd across the entire staged commit. Parent-field changes do not independently require I2.
10. **Critical traversal invalidation:** successor transplant shrinks the lower key-range boundary
    of the successor's former left spine from `target.key` to `successor.key`. A stale insert for a
    key in that interval may retain a deep local anchor whose direct parent edge is unchanged.
    The deterministic test pauses key `55` at old-spine node `61` while deleting target `50` and
    promoting successor `60`; the resumed search must restart at the new root `60`. The selected
    design generalizes/renames `downRotationGeneration` to `rangeShrinkGeneration` and increments
    it for every node from `target.right` down the old left spine through the successor's former
    parent (inclusive), excluding the successor itself. Every increment is covered by I2 marking.
    Local child-edge checks alone are not sufficient.
11. **Repair start:**
    - leaf / one-child target: former parent of the target;
    - two-child target, deeper successor: successor's former parent;
    - successor is the target's direct right child: successor itself, because the target (its
      former parent) is retired.
12. **Height:** copy the target's stored height to the successor before repair. Repair then
    discovers and propagates any reduction or imbalance.
13. **Search-to-lock validation:** if the found target moved or was retired between optimistic
    search and lock acquisition, release all locks and retry the search. If the key is then absent,
    return `null`.
14. **Concurrency:** no tree-wide gate is introduced. Preserve concurrent inserts, deletes, and
    optimistic tree-level lookups, subject to deterministic validation of the changed key range.
15. **Scope:** this branch implements the tree-level arbitrary-key deletion primitive. Wiring
    `AvlMap.remove`, `AvlMap.clear`, and collection bulk-removal APIs is not part of this task.

## Historical assessment — initial draft, before implementation

> This section records the assessment of the supplied draft at the beginning of the work.
> It is not a description of the current implementation.

At that point, the supplied `AvlTree.java` contained the
`replaceNodeToDeleteByExtremeDescendant(boolean, Node)` draft stub but no implementation.

The existing `deleteSmallestDescendant()` / `deleteLargestDescendant()` methods removed a
**strict descendant** and selected the global minimum / maximum among the receiver's descendants.
They could not be called unchanged to select the replacement of an arbitrary target. The
two-child replacement had to be the minimum of the target's right subtree, inclusive of that
subtree root. The direct-right-child case was therefore a first-class case: the successor could
equal `target.right`.

The owner clarified that the successor should be attached at the target's former parent before
its old edge was removed. This required a staged parent-first commit, with the successor's final
right subtree assigned only after the old successor edge had been cut. The full lock set and all
required invalidation marks had to be acquired/raised before the first pointer write.

The main issue beyond extracting the current unlink helper was optimistic traversal's retained
key-range context. After successor promotion, the right subtree's left spine has a tighter lower
bound. An in-flight insert for a key between target and successor could otherwise use an old
local anchor and publish into the old right-side interval. This requirement was addressed in the
combined transplant implementation and is covered by the deterministic successor-range test.

## Plan / status

### Phase 0 — Design and contract

- [x] 0.1 Read `../../../../AGENTS.md`, `CONTRIBUTING.md`, current `AvlTree.java`, existing extreme-delete
  implementation, repair entry/continuation, optimistic search, and test fixtures.
- [x] 0.2 Validate leaf, one-child, direct-successor, and deeper-successor transplant cases.
- [x] 0.3 Correct lock order and define the staged parent-first commit at pointer-write level.
- [x] 0.4 Identify the optimistic key-range invalidation requirement for a deep successor transplant.
- [x] 0.5 Public API contract is `delete(K) -> detached Node | null`.

### Phase 1 — Contract tests

- [x] 1.1 Draft contract tests for absent key, leaf deletion, one-child deletion, and root deletion.
- [x] 1.2 Draft two-child tests for direct successor (including its right child) and deeper
      successor with its own right child.
- [x] 1.3 Include identity, detached-node state, key ordering, parent/child, stored-height, and
      AVL-balance assertions in the contract tests.
- [x] 1.4 Compile/build and execute the owner-approved focused JUnit scope: 12 tests passed.

### Phase 2 — Delete target with at most one child

- [x] 2.1 Added `AbstractTree.delete(K)` using `optimisticSearch()`.
- [x] 2.2 Added validated top-down locking and search retry when target relations change.
- [x] 2.3 Added leaf unlink and single-child transplant under I2 marking.
- [x] 2.4 Repair starts at the former parent after all mutation locks are released.

### Phase 3 — Two-child successor transplant

- [x] 3.1 Successor is selected inclusively as the minimum of `target.right`.
- [x] 3.2 Locks the target neighborhood top-down, including the successor's optional right child.
- [x] 3.3 Added a deterministic stale-insert test for key `55` in `(50, 60)`, paused at old-spine
      node `61` while target `50` is replaced by successor `60`. The test asserts that the first
      comparison after resumption is against the new root `60`.
- [x] 3.4 Selected the range-invalidation design: generalize/rename `downRotationGeneration` to
      `rangeShrinkGeneration`; increment all nodes on the old left spine from `target.right` through
      the successor's former parent, inclusive, excluding the successor.
- [x] 3.5 Refactored the private generation metadata to `rangeShrinkGeneration` and preserved
      existing rotation invalidation behavior. Successor-spine increments are implemented by the
      combined transplant implementation.
- [x] 3.6 Shared extreme-descendant replacement operation performs the two-child transplant;
      successor subtrees are installed first, then the successor is pasted at the target position,
      then cut from its old parent. The entire commit is I2-marked; captured deep-spine nodes receive
      range-shrink increments in the commit window.
- [x] 3.7 Repair starts at `P` for a deep successor and at `S` for a direct successor.
- [x] 3.8 Sequential contract tests cover direct/deeper successor identities and optional right
      children.

A concurrent same-key delete case in `AvlTreeDeleteAnyNodeContractTest` uses explicit latches and
bounded joins. It is included in the 12 focused tests and passed in Task 2.3.

### Phase 4 — Concurrency validation

Historical planning note: [AGENT-PROMPT-TASK-4.1-4.3.md](legacy/AGENT-PROMPT-TASK-4.1-4.3.md)
was created before the deterministic schedules were implemented and run. Its original approval
boundary applied to the then-planned work; the current execution status is recorded in Phase 4
and the dated implementation/validation update below.

- [x] 4.1 Same-key, ancestor/descendant, and deep successor-path delete overlaps are implemented
      and passed by the owner-approved `AvlTreePhase4ConcurrencyInterleavingsTest` class.
- [x] 4.2 Implemented and passed outside-boundary insert/delete overlap (key 100 paused at 75)
      and RIGHT-rotation/delete overlap (target 30) in
      `AvlTreePhase4ConcurrencyInterleavingsTest`.
- [x] 4.3 Implemented and passed lookup overlap for retiring target 20 and surviving deep-path
      key 65 in `AvlTreePhase4ConcurrencyInterleavingsTest`.
- [x] 4.4 `AvlTreeConcurrencyDeleteStressTest` executed by the owner: 127 tests, 0 failures, 0 errors,
  0 skipped. This is class-level evidence, not a full Maven-suite run.

### Phase 5 — Documentation and handoff

- [x] 5.1 Updated tree structure, locking protocol, repair convergence, and optimistic traversal
      architecture documentation to include arbitrary-key deletion and its current validation limits.
- [x] 5.2 Added a dated 016 annotation to KI005; historical content and the 015 annotation were preserved.
- [x] 5.3 Added accepted ADR-005 for the inclusive successor transplant, staged I2 commit,
      range-shrink invalidation, and shared repair handoff; indexed it in the ADR catalog.
- [x] 5.4 Created `HANDOFF.md` with delivered scope, reported build/focused-test evidence, explicit validation limits, and merge-readiness caveats.
- [x] 5.5 Final local diff/merge-readiness audit completed on 2026-12-06. The branch is suitable for owner merge review, but merge tagging is not recommended until the explicitly open concurrency scopes receive separate approval/evidence.

## Latest execution notes — Phase 4.1–4.3 deterministic test execution

- Owner-approved command:
  `mvn "-Dtest=AvlTreePhase4ConcurrencyInterleavingsTest" test`
- Result: 6 tests, 0 failures, 0 errors, 0 skipped.
- Covered schedules: ancestor/descendant delete overlap, deep successor-former-parent conflict,
  key-100 insert retry outside the known 55/60 boundary, RIGHT-rotation/delete overlap, target-key
  lookup overlap, and deep successor-path lookup overlap.
- All schedules use latches or bounded locks/joins and strict post-quiescence key-set/AVL validation.
- No production source changed. `mvn -DskipTests package` and `git diff --check` passed.
- Task 4.4 was subsequently executed as part of the owner-reported `AvlTreeConcurrencyDeleteStressTest`
  run (127 tests, all passing); see the current validation update below.



- Added `AvlTreePhase4ConcurrencyInterleavingsTest` with explicit latches, bounded joins, worker
  throwable capture, strict quiescent key-set/AVL validation, and no sleep-based synchronization.
- The class covers ancestor/descendant deletes, successor-former-parent conflicts, key-100 insert
  overlap outside the known 55/60 range boundary, RIGHT-rotation/delete overlap, target lookup
  overlap, and deep-path lookup overlap.
- No production source changed.
- `mvn -DskipTests package` passed and test sources compiled.
- JUnit was not run. Execution awaits owner approval of the exact focused Maven command.

## Latest execution notes — Task 2.3.1 validation

- `AbstractTree.delete(K)` is implemented and is the direct call path used by the focused contract,
  range-shrink, and same-key overlap tests.
- `AvlTreeSuccessorRangeShrinkInterleavingTest` proves that an insert paused at old-spine node `61`
  resumes with the next comparison against promoted successor `60` after target `50` is deleted.
- `AvlTreeDeleteAnyNodeContractTest` covers absent, leaf/root leaf, one-child/root-one-child,
  direct successor with and without right child, deep successor with and without right child, and
  deterministic same-key delete overlap.
- The strict quiescent validator detects cycles/repeated identities with `IdentityHashMap`,
  reciprocal parent/child defects, BST violations, duplicate keys, height mismatches, imbalance,
  and sentinel/root violations.
- Task 2.3.1 added independently specified expected key sets and reachable-node-count assertions
  to the absent-key, leaf, one-child, direct/deep successor, and successor-range cases.
- `mvn -DskipTests package` passed after the test-source additions.
- `mvn "-Dtest=AvlTreeDeleteAnyNodeContractTest,AvlTreeSuccessorRangeShrinkInterleavingTest" test`
  passed: 12 tests, zero failures/errors/skips.
- `git diff --check` passed.
- Historical note: `AvlTreeConcurrencyDeleteStressTest` was intentionally not run at this earlier
  checkpoint. The owner later ran the class successfully; see the current validation update below.
- The full test suite was not run.

## Latest execution notes — Phase 5.1 architecture documentation

- Updated `../../architecture/architecture.md` with the arbitrary-key deletion lifecycle, API
  contract, successor identity semantics, repair seeds, range-shrink invalidation, and explicit
  concurrency-validation limits.
- Updated `../../architecture/tree-structure.md` with detached-target and inclusive-successor
  transplant semantics, staged parent-first ordering, and the distinct repair handoff.
- Updated `../../architecture/locking-protocol.md` with the top-down delete lock order, relation
  revalidation, combined I2 marking, and the currently open concurrent schedules.
- Updated `../../architecture/optimistic-traversal.md` with the successor old-left-spine
  `rangeShrinkGeneration` invalidation and the deterministic key-55 restart scenario.
- Updated `../../architecture/repair-convergence.md` with delete repair seeds and the distinction
  between the tested arbitrary-delete cases and the restricted extreme-delete cursor handoff.
- No production source, ADR, KI, or HANDOFF file was changed in this documentation update.
- No build or test command was run; this was a documentation-only change.

## Latest execution notes — Phase 5.2 and 5.3

- Appended a closed, dated 016 annotation to `../../KIs/solved/KI005-concurrent-deletion-is-incomplete.md`.
  The original KI005 entry and the 015 annotation were preserved. KI005 remains open for the
  explicitly listed concurrency, API-wiring, and iterator/find limitations.
- Added accepted [ADR-005](../../ADRs/ADR005-arbitrary-key-delete-uses-successor-transplant-and-range-shrink.md)
  documenting the arbitrary-key API contract, inclusive in-order successor, staged
  paste-before-cut I2 commit, `rangeShrinkGeneration` invalidation, and repair seeds.
- Added ADR-005 to `../../ADRs/architecture-decision-records.md`.
- No production source files were changed. No build or test command was run; these were
  documentation-only changes.

## Latest execution notes — Phase 5.4 handoff

- Created [HANDOFF.md](HANDOFF.md) as the branch handoff record. It records the tree-level API,
  successor transplant and range-shrink behavior, focused test/build evidence, unrun stress/full
  suite, remaining concurrency/API scope, and the fact that final merge approval is still pending.
- The handoff reports prior owner-provided test results; no new build or test command was run while
  creating this documentation.

## Latest execution notes — Phase 5.5 pre-audit

- Compared the current branch tree with `main` through the GitHub Git Trees API. The branch
  contains no deleted paths relative to `main`; the full changed-file inventory still requires a
  local `git diff` audit before merge.
- The branch-vs-main inventory includes starter/backup/archive artifacts
  (`../../../../readme.md`, `module-info.java`). Their intended merge disposition has not been
  confirmed.
- Existing historical ADR/HANDOFF references in the 015 documents show mechanical ADR-004 link
  updates; KI005 retains its historical content and now has a delimited 016 annotation. A complete
  local integrity audit is still required.
- Added [AGENT-PROMPT-TASK-5.5.md](legacy/AGENT-PROMPT-TASK-5.5.md) for the final local diff, artifact,
  historical-log, link, and worktree audit. No merge tag or merge was created.
- Phase 5.5 remains open until that audit and owner disposition of the artifacts are complete.

## Test execution policy

Task 2.3 and Task 2.3.1 executed only the owner-approved contract and successor-range classes.
The full suite and `AvlTreeConcurrencyDeleteStressTest` stress scenario remain outside the approved scope.
Compile checks are permitted after changes under `src/`; runtime stress requires separate approval.

## Current implementation and validation update — 2026-12-06

The two-child arbitrary-delete path now reuses the existing extreme-descendant operation via
`replaceNodeToDeleteByExtremeDescendant(boolean smallest, Node nodeToDelete)`. Passing `null`
retains the 015 strict-extreme unlink semantics; passing the target node selects the smallest node
in its right subtree and performs the shared replacement commit. The actual pointer order is:
install `successor.left` and (for a deep successor) `successor.right` with reciprocal parent links;
paste the successor at the target's former parent; cut the successor from its former parent and
reconnect its optional right child. The old successor left spine is captured before rewiring,
I2-marked, and invalidated through the captured node list. Mutation locks are released before
repair.

The owner reports `mvn -Dtest=AvlTreeConcurrencyDeleteTest test` passed: **127 tests, 0 failures,
0 errors, 0 skipped**. This supersedes earlier notes saying that class had not been run. The full
Maven test suite was not run. The build/test result is owner-reported; it was not independently
executed in this documentation update. KI005 remains open; this result does not itself establish
all possible schedules or authorize merge/tagging.
## Current checkpoint: KI010 implementation validation (2026-12-11)

The earlier design/phase entries above record their historical state; this checkpoint supersedes outdated assertions that all intermediate extraction-spine nodes stay I2-marked throughout transplantation. On `feature/016-delete-any-node`, the refined original Idea 4 is implemented: acquire `lockStructureStable()` top-down along the full straight successor/predecessor extraction path, leave intermediate spine nodes unmarked during acquisition, perform transplantation with the critical target/parent/extreme/former-extreme-parent marks retained, then sequentially mark/increment RSG/unmark intermediate nodes before releasing critical markings and stable ownership. No new root-wide gate or change to optimistic search or shared repair was introduced.

### Reported validation

- Baseline before correction: successor false-negative, predecessor false-negative and duplicate-insert-with-inward-child tests each failed as intended.
- Corrected protocol: all three KI010 regressions passed, with one reachable original node for successor key 60 and its value updated.
- Existing concurrency coverage: 26 insertion/rotation and one delete/delete repair tests passed.
- New deterministic tests: rotation before extraction and overlapping deep deletions passed. An instrumented stable-lock-contention test also passed while temporary global hooks were installed.
- Temporary hooks were removed by reversing their introduction patch, together with the dependent contention test. The subsequent focused six-test run (three KI010 regressions, rotation-before-extraction, overlapping deep deletions, mixed-operation stress) passed: 6 run, 0 failures/errors/skips.
- The bounded mixed insert/delete/lookup stress test passed in reported runs. No full Maven suite or general liveness proof is claimed.

### Remaining work before merge

1. Audit the actual branch diff, final documentation paths, test additions and removal of temporary production hooks; check `git diff --check`.
2. Reconcile architecture, locking and optimistic-traversal documentation with **delayed sequential** spine invalidation, preserving historical logbook entries and ADR-005/KI005 annotations.
3. Keep `HANDOFF.md` and its dated supplemental `HANDOFF-KI010-validation-2026-12-11.md` consistent with observed evidence and limitations.
4. Decide the approved final test scope and verify owner-controlled merge number/tag. Do not claim a full-suite pass unless run.
5. Track the unconfirmed lost-update-on-detached-node hypothesis in `../../KIs/KI011-concurrent-update-after-delete-may-be-lost.md`; it is not an established KI010 regression.
6. Document that fatal errors during a partially completed pointer commit are not rolled back; the nested marking cleanup does not provide transactional rollback.

Do not rename `FOLLOWUP.md` to `DONE.md` while these follow-up obligations remain open.
