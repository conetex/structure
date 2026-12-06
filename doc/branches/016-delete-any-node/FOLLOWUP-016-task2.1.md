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
Documentation folder: `doc/branches/016-delete-any-node/`

## Design decisions and constraints

1. **Find phase:** reuse `AbstractTree.optimisticSearch()`; do not introduce a second optimistic
   traversal implementation.
2. **Absent key:** deletion is a no-op and returns `null`.
3. **Proposed API:** `AbstractTree.delete(K keyToDelete)` returns the detached node, or `null` if
   absent. The detached node retains its key, value, and pre-delete stored height; its `parent`,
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
   operation during arbitrary deletion; it would cut and repair too early. Refactor its path
   selection/locking mechanics into a shared lower-level helper so arbitrary deletion can perform
   one combined transplant commit and one repair handoff.
8. **Parent-first staging:** the owner prefers attaching the successor at the target's former parent
   before cutting its old edge. This is viable only as a staged commit: first change the former
   target-parent edge to the successor without yet assigning the target's old right subtree; then
   cut the successor from its former parent; only then install the target's subtrees under the
   successor. Assigning `successor.right = target.right` before cutting the successor's old edge
   would create a cycle.
9. **I2:** acquire all locks before mutation. Keep the structure versions of every child-pointer
   owner odd across the entire staged commit. Parent-field changes do not independently require I2.
10. **Critical traversal invalidation:** successor transplant shrinks the lower key-range boundary
    of the successor's former left spine from `target.key` to `successor.key`. A stale insert for a
    key in that interval may retain a deep local anchor whose direct parent edge is unchanged.
    A deterministic test pauses key `55` at old-spine node `61` while deleting target `50` and
    promoting successor `60`; the resumed search must restart at the new root `60`. The selected
    design is to generalize/rename `downRotationGeneration` to `rangeShrinkGeneration` and increment
    it for every node from `target.right` down the old left spine through the successor's former
    parent (inclusive), excluding the successor itself. Every increment is covered by I2 marking.
    Do not assume local child-edge checks alone are sufficient.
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
    `AvlMap.remove`, `AvlMap.clear`, and collection bulk-removal APIs is not assumed unless
    explicitly added to the plan after the core primitive is complete.

## Assessment of the supplied draft

The supplied `AvlTree.java` contains the `replaceNodeToDeleteByExtremeDescendant(boolean,
Node)` draft stub but no implementation yet.

The existing `deleteSmallestDescendant()` / `deleteLargestDescendant()` methods remove a **strict
descendant** and select the global minimum / maximum among the receiver's descendants. They cannot
be called unchanged to select the replacement of an arbitrary target. The two-child replacement
must be the minimum of the target's right subtree, inclusive of that subtree root. The direct-right-
child case is therefore a first-class case: the successor may equal `target.right`.

The owner clarified that the successor should be attached at the target's former parent before
its old edge is removed. This can be implemented by a staged parent-first commit, provided the
successor's final right subtree is not assigned until after the old successor edge is cut. The
full lock set and all required invalidation marks must be acquired/raised before the first pointer
write.

The main issue beyond mechanical extraction of the current unlink helper is optimistic traversal's
retained key-range context. After successor promotion, the right subtree's left spine has a tighter
lower bound. An in-flight insert for a key between target and successor could otherwise use an old
local anchor and publish into the old right-side interval. This must be solved and tested as part of
merge 016; it is not covered by the extreme-descendant retirement tests from merge 015.

## Plan / status

### Phase 0 — Design and contract

- [x] 0.1 Read `AGENTS.md`, `CONTRIBUTING.md`, current `AvlTree.java`, existing extreme-delete
      implementation, repair entry/continuation, optimistic search, and test fixtures.
- [x] 0.2 Validate leaf, one-child, direct-successor, and deeper-successor transplant cases.
- [x] 0.3 Correct lock order and define the staged parent-first commit at pointer-write level.
- [x] 0.4 Identify the optimistic key-range invalidation requirement for a deep successor transplant.
- [ ] 0.5 Confirm public API naming/return contract with project owner if they want a different
      choice than `delete(K) -> detached Node | null`.

### Phase 1 — Contract tests

- [x] 1.1 Draft contract tests for absent key, leaf deletion, one-child deletion, and root deletion.
- [x] 1.2 Draft two-child tests for direct successor (including its right child) and deeper
      successor with its own right child.
- [x] 1.3 Include identity, detached-node state, key ordering, parent/child, stored-height, and
      AVL-balance assertions in the contract tests.
- [ ] 1.4 Compile/run focused tests after the production API exists and the owner approves scope.


## Execution refinement — Phase 2 vertical slice (2026-12-06)

The initial split of Phase 2 into API, locking, unlink, and repair subtasks would temporarily
introduce a public `delete(K)` that could find a present target but could not yet complete a
meaningful deletion. These concerns are therefore grouped into Task 2.1 for the zero/one-child
cases. The two-child case remains explicitly deferred to Phase 3; its temporary
`UnsupportedOperationException` is an intermediate feature-branch state, not the final API
contract.

### Phase 2 — Delete target with at most one child

To keep each implementation increment functionally coherent, Tasks 2.1–2.4 are executed as one
vertical slice for targets with zero or one child. The public API must not be left in a state where
it finds a present key but has no meaningful operation to perform.

- [ ] 2.1 Implement `AbstractTree.delete(K)` end-to-end for absent keys, leaves, and targets with
      exactly one child, including focused sequential tests: reuse `optimisticSearch()`, validate
      the parent edge under top-down stable locks, commit the unlink/transplant under I2 marking,
      release all locks, then run shared repair at the former parent. For this intermediate step
      only, reject a target with two children using `UnsupportedOperationException` before mutation.
      The temporary restriction is removed by Phase 3. See `AGENT-PROMPT-TASK-2.1.md`.
- [ ] 2.2 Obtain owner approval for the focused JUnit scope, then execute those tests and record the
      result. Do not run tests before approval.

### Phase 3 — Two-child successor transplant

- [ ] 3.1 Implement inclusive successor selection (minimum of `target.right`).
- [ ] 3.2 Lock the full required neighborhood in top-down order, including the successor's optional
      right child.
- [x] 3.3 Add a deterministic stale-insert test for key `55` in `(50, 60)`, paused at old-spine
      node `61` while target `50` is replaced by successor `60`. The test asserts that the first
      comparison after resumption is against the new root `60`.
- [x] 3.4 Select the range-invalidation design: generalize/rename `downRotationGeneration` to
      `rangeShrinkGeneration`; increment all nodes on the old left spine from `target.right` through
      the successor's former parent, inclusive, excluding the successor. This is a design decision.
- [ ] 3.5 Refactor the private generation metadata to `rangeShrinkGeneration`, add a checked
      I2-only increment helper, and preserve existing rotation invalidation behavior. See
      `AGENT-PROMPT-TASK-3.4.md`.
- [ ] 3.6 Implement the combined staged parent-first successor transplant and increment
      `rangeShrinkGeneration` on every node from `target.right` through the successor's former
      parent (inclusive, excluding the successor) within the same I2 commit window.
- [ ] 3.7 Select repair start correctly for direct versus deeper successor.
- [ ] 3.8 Add two-child sequential tests and rotation/height-reduction cases.

### Phase 4 — Concurrency validation

- [ ] 4.1 Deterministic delete-vs-delete interleavings (same key, ancestor/descendant, and
      successor-path conflicts).
- [ ] 4.2 Delete-vs-insert and delete-vs-rotation interleavings beyond the successor-range boundary.
- [ ] 4.3 Optimistic lookups while target/successor is transplanted.
- [ ] 4.4 Bounded mixed stress test with structural validation after quiescence.

### Phase 5 — Documentation and handoff

- [ ] 5.1 Update tree structure, locking protocol, repair convergence, and optimistic traversal
      architecture documentation.
- [ ] 5.2 Update KI005 with a dated 016 addition; preserve its historical content.
- [ ] 5.3 Add an accepted ADR if the replacement/commit and range-invalidation protocol warrant a
      durable decision.
- [ ] 5.4 Create `HANDOFF.md` and record build/test evidence.
- [ ] 5.5 Final diff/build review and merge preparation for tag `016-delete-any-node`.

## Latest execution notes — deterministic range-shrink regression

- Added `AvlTreeSuccessorRangeShrinkInterleavingTest`.
- Fixture: target `50`, balanced left subtree `1..15`, balanced right subtree `60..90`.
  The in-order successor is `60`; its former parent is `61`; the old left spine above it is
  `75 -> 67 -> 63 -> 61 -> 60`.
- An insert of `55` is paused inside `compareTo(61)`. After the two-child delete and successor
  transplant, the next comparison made by that insert must be against the new root `60`, proving
  that its old local range context was discarded rather than resumed at `61`.
- The test calls the proposed `delete(K)` API and is intentionally a test-first artifact; it cannot
  compile/run until the delete API and range-shrink invalidation are implemented.
- No production source changed in this step. No tests or compile checks were run.

## Test execution policy

Per `AGENTS.md`, do not run tests until the project owner confirms the desired scope. Compile
checks are permitted after changes under `src/`. Avoid the full test suite by default.
