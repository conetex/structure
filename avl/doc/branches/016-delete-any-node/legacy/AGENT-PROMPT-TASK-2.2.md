# Agent Task 2.2 — Port, Integrate, and Validate Arbitrary AVL Delete

## Scope and branch safety

Work only on `feature/016-delete-any-node` (merge 016).

Before editing, report:

```bash
git status --short --branch
git branch --show-current
git rev-parse HEAD
```

Confirm the checked-out branch. Compare the local source with the current tracked branch. If the worktree is based on
Merge 015 or otherwise stale, stop and report; do not reset, checkout, or discard changes without authorization.

Read `../../../../../AGENTS.md`, `CONTRIBUTING.md`, `../..`, and `DESIGN-REVIEW.md`.

## A. Selective ZIP integration

Inspect arbitrary-delete implementation draft and newer generation-naming baseline. Use ZIP-1 as a functional reference,
not as a file replacement. First map the relevant ZIP classes/methods to current tracked counterparts.

**Never overwrite the current `AvlTree.java` wholesale with the older ZIP copy.** Port only the necessary changes.
Preserve all current branch changes, especially `rangeShrinkGeneration`, its helpers, traversal state, parameters,
optimistic-search logic, and existing lock/I2 mechanisms. Reconcile differences deliberately; do not assume ZIP-1 is
authoritative for unrelated code.

## B. Implement `AbstractTree.delete(K)`

Implement the public API in tracked `src/main/java/com/conetex/structure/avl/AvlTree.java`.

Contract:

- Reuse the optimistic find/search phase via the existing `optimisticSearch(...)` path.
- Missing key: return `null`, no mutation.
- Found key: delete that exact target.
- Return the detached target node, preserving key, value, and old stored height; clear parent/left/right.
- Preserve the successor node's identity. Do not copy successor key/value into target.
- Do not wire `AvlMap.remove/clear`, `AvlSet.remove`, or bulk-removal APIs.

### Successor transplant

For two-child target `T`, let `G` be its former parent, `L/R` its children, `S` the minimum of `T.right` (inclusive),
`P` S's former parent, and `C` optional `S.right`. Handle direct successor (`S == T.right`) and deeper successor
(`P != T`).

Successor must never disappear from the tree, even transiently as a completed operation. Do not call standalone
`unlinkExtremeDescendant()` / `deleteExtremeDescendant(...)` as a completed deletion before transplant; those paths
unlink and repair too early. Extend/refactor the extreme-descendant operation appropriately while preserving required
API compatibility.

### Locking and paste-before-cut commit

Acquire locks top-down, retaining parent locks while descending, in the order from DESIGN-REVIEW:

1. `G`;
2. `T`;
3. `T.left`, then `T.right`;
4. down the left spine from `R`, locking each next node while retaining its parent;
5. `C`, if present.

After every potentially blocking lock acquisition, validate relevant reciprocal parent/child edges. If target/path moved
or retired, release acquired locks in reverse order and restart optimistic search; if absent, return null.

The transplant is one I2-marked commit. Every distinct node whose child pointer is written must be locked and I2-marked
for the complete write window (at least `G`, `T`, `S`, and `P` when `P != T`, plus any other actual child-pointer
owner). Keep marks active until reciprocal topology is restored.

**Exact cycle-safe order:**

1. Establish stable ownership and mark all child-pointer owners.
2. Attach `S` at `G`'s former `T` edge and set `S.parent = G`. Do not yet assign `S.right = R`; S retains its old
   children.
3. For deeper successor, cut old edge: `P.left = C`, and `C.parent = P` if C exists. For direct successor, clear
   `T.right`; preserve `S.right = C`.
4. Only after the old edge is cut, finish paste: `S.left = L`; for deeper successor set `S.right = R`; restore
   reciprocal parent refs.
5. Clear `T.parent/left/right`; copy old `T.height` to `S.height`.
6. Close I2 marks only after reciprocal topology is restored; release locks in reverse order.

Never set `S.right = R` while `P.left` still points to S: that creates a cycle. For direct successor preserve its
existing right child.

Leaf and one-child deletion must use the same optimistic-validation/locking discipline. Close marks and release **all
mutation locks before repair**. Repair starts at:

- leaf/one-child: former parent `G` (with correct root handling);
- deeper successor: former parent `P`;
- direct successor: `S` (T is retired).

### range-shrink invalidation

Moving S to T's position shrinks the lower bound of the old successor left spine from `T.key` to `S.key`. An in-flight
insert with key in `(T.key, S.key)` may have traversed deeply before transplant; local parent/child validation alone is
insufficient if its recovery anchor is outside the bounded context.

For deeper successor, increment/invalidate `rangeShrinkGeneration` on every node along the affected old left spine
inside the locked/I2-marked commit window. In-flight traversals must detect the changed range and restart from a valid
anchor. Direct successor has no deep old spine; ensure target/successor validation state still detects topology change.
Preserve the existing generation protocol and inspect capture, propagation, comparison, and retry semantics; do not just
rename fields.

## C. Case-insensitive generation identifier audit

ZIP-1 may contain stale names such as `expectedDownRotationGeneration`, `currentDownRotationGeneration`,
`candidate1DownRotationGeneration`, or variants. An exact lowercase grep is insufficient.

Run e.g.:

```bash
rg -n -i 'down.?rotation|expected.*generation|current.*generation|candidate.*generation|range.?shrink' src
```

Inspect method parameters, locals, traversal-state members, tests, and comments introduced by the port. Convert stale
identifiers to `rangeShrinkGeneration` terminology where semantically correct. No blind replacement: verify that
expected/current values still represent the same invalidation protocol. Report commands and findings; no live stale
down-rotation identifiers should remain in source/test code.

## D. Tests

### Correct existing tests to call the new API

- Change `AvlTreeConcurrencyDeleteStressTest` workers to call `tree.delete(key)` directly (inherited public
  `AbstractTree.delete(K)`). Current `deleteFromTree(...)` delegates to legacy `deleteRecursiveNEW(...)`, not the new
  path.
- Keep `AvlTreeSuccessorRangeShrinkInterleavingTest`; ensure it calls `delete(K)` directly. This is the key in-flight
  insert regression for a key between target and successor.
- Do not claim coverage unless the call path demonstrably reaches `AbstractTree.delete(K)`.

### Sequential contract

Cover: absent key/no mutation; leaf including root; only-left/right child; root with one child; direct successor
with/without right child; deeper successor with/without right child; detached target identity/key/value/old height and
null links; successor identity preservation; full BST/AVL validation.

### Structural validation

After concurrency quiesce, use the existing full validator or add/extend a helper that verifies strict BST ordering, no
duplicate/lost keys, no cycles/repeated node identities, reciprocal parent/child links, recomputed vs stored heights,
AVL balance at every node, and expected count/key set. Run only after workers join, not during intermediate I2 commit.

### Deterministic Delete-vs-Delete

Add at least one focused deterministic overlapping pair of `delete(K)` calls. Use latches/barriers or existing
instrumentation, never `Thread.sleep`. Assert no deadlock, no lost survivors, exactly one call receives the detached
target for the doubly-deleted key (the other returns null or documented equivalent), and final full structural
validation passes. If current instrumentation makes this impractical, explain the concrete obstacle and propose a narrow
test hook; do not silently substitute probabilistic stress.

### Bounded stress

Keep CI-suitable bounded stress. If randomized, use fixed seeds and report seeds/operation counts. Validate final tree
structurally.

## E. Documentation

Update `../FOLLOWUP.md` and `DESIGN-REVIEW.md` to match actual tracked code/tests, not the original test-first state.
Record exact API/return contract; direct/deep transplant and paste-before-cut ordering; lock/validation order and I2
owners; generation increment locations and restart semantics; repair handoff; exact test class/method names and public
methods invoked; covered vs open concurrency cases; exact commands/results; and whether tests were run by agent or
remain for owner approval.

Do not rewrite historical ADR/KI/HANDOFF entries; preserve chronology and update current status sections only.

## F. Build/test policy

Follow repository instructions. Compile checks are allowed. Do not run JUnit tests until owner approves the exact scope.
After source changes run:

```bash
mvn -DskipTests package
```

Report exact command/result. Do not claim runtime tests passed unless actually run with authorization. Report failures
honestly.

## Acceptance criteria

1. Public `AbstractTree.delete(K)` exists in current tracked source.
2. ZIP code selectively ported; current file not wholesale replaced.
3. Existing branch changes and `rangeShrinkGeneration` protocol preserved.
4. Direct/deep successor with optional right child handled.
5. Successor remains in tree; paste-before-cut avoids cycle.
6. All child-pointer owners locked/I2-marked; generation increments protected.
7. All mutation locks released before repair.
8. Correct repair start for each shape.
9. Case-insensitive identifier audit complete; no stale live down-rotation identifiers.
10. Stress and interleaving tests call `delete(K)` directly.
11. Deterministic Delete-vs-Delete test uses explicit synchronization.
12. Full quiescent BST/AVL validator used.
13. FOLLOWUP and DESIGN-REVIEW match actual implementation/test status.
14. No map/set remove, clear, or bulk-removal API added.
15. Compile result reported; JUnit not run absent explicit approval.

## Agent report

Return: initial branch/HEAD/worktree status; ZIP contents and mapping to current source; changed files; lock order and
exact I2 mark set; direct/deep transplant sequence and repair starts; generation increment/validation behavior;
case-insensitive audit command/findings; concurrency test names and exact public methods called; deterministic overlap
strategy; structural validator/invariants; documentation sections changed; exact compile command/result; confirmation
JUnit was not run unless authorized; remaining limitations/deferred work.
