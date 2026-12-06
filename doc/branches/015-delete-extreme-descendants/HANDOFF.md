# Handoff: Merge `015-delete-extreme-descendants` into `main`

> Branch work plan and post-merge follow-up: [`FOLLOWUP.md`](FOLLOWUP.md). The decision to reuse the existing repair algorithm is recorded in [ADR-004](../../ADRs/ADR-004-extreme-descendant-deletion-shares-repair.md). General deletion remains open under [KI005](../../KIs/KI005-concurrent-deletion-is-incomplete.md).

## 1. Merge identity and repository checks

- **Merge number:** `015`.
- **Branch title / documentation directory:** `delete-extreme-descendants`, under `doc/branches/015-delete-extreme-descendants/`.
- **Expected merge tag:** `015-delete-extreme-descendants` on the final branch commit, following the repository's `CONTRIBUTING.md` convention.
- **Target:** `main`.
- **Source branch:** expected to be the non-`main` branch assigned to merge number `015`. The project ZIP used for this handoff does not contain `.git`, so the active branch name, merge base, source HEAD, and commit history could not be inspected here. Verify these in the owner's checkout; do not infer a source branch or commit hash from this ZIP.
- **Merge ordering:** merge numbers must be consecutive. Verify that `014` has been merged and that `015` is the next permitted merge number before applying the tag and merging.
- **Pre-merge hygiene:** verify `git status --short`, confirm the checkout is on the intended non-`main` branch, inspect `git diff --check`, and ensure the final commit contains the exact file inventory below. Apply the merge strategy appropriate to the actual branch history; fast-forward eligibility was not verifiable from the ZIP.

## 2. Scope and public API

This branch adds two node-level operations to `AvlTree.Node<K, V>`:

- `deleteSmallestDescendant()` removes the smallest **strict** descendant of the receiver.
- `deleteLargestDescendant()` removes the largest **strict** descendant of the receiver.

The receiver itself is never removed. The operations return the detached node, or `null` if the receiver has no strict descendants. Calling either operation on the `RootSentinel` or an already detached receiver throws `IllegalStateException`.

The selected extreme has no child on its extreme side and therefore has at most one inward child. The operation transplants that child, if present, rather than copying a key or value into another node. The detached node retains its key, value, and pre-detachment stored height; its `parent`, `left`, and `right` links are cleared. Surviving nodes retain their object identities.

The smallest and largest public methods share one direction-parameterized private implementation. For the smallest operation, the search follows left edges and an optional right child is transplanted. For the largest operation, the search follows right edges and an optional left child is transplanted.

This is deliberately **not** arbitrary-key deletion. It does not implement deletion of an arbitrary node with two children, `AvlMap.remove()`, `AvlMap.clear()`, or a general map/set deletion API.

## 3. Structural mutation, locking, and repair

### Unlink protocol

The unlink uses node-local stable structure ownership in a top-down order:

1. Observe and lock the receiver's parent.
2. Revalidate the receiver/parent relation before locking the receiver. If a rotation made the observed parent stale, release and retry before acquiring the receiver; this avoids waiting for a node while holding a node that may now be below it.
3. Lock the receiver, then follow and lock the selected extreme path top-down.
4. Revalidate each reciprocal parent/child relation after a potentially blocking acquisition.
5. Lock and validate the optional inward replacement child.
6. Replace the former parent's child pointer and update the replacement's parent under the former parent's I2 mark window.
7. If a replacement exists, clear the candidate's inward child pointer in a separate I2 mark window on the candidate. Set the candidate's parent to `null` while it remains locked.
8. Release every acquired structure lock in reverse order in `finally`.

No tree-wide read/write gate was introduced. The supported structural overlap for this bounded API is with insert and other extreme-descendant deletions.

### Repair reuse

After all unlink locks are released, the operation invokes the existing `rebalanceRepairWithWriteLocksImpl` at the candidate's former parent. Repair is invoked even if the former parent's stored height is unchanged because its balance may have become invalid.

The repair loop, `hasOutstandingRepair`, the conditional `earlyRepairExitAllowed` policy, and the four rotation implementations were not changed for deletion. The predicates are direction-neutral: a height mismatch detects either growth or shrinkage; unchanged height with an invalid balance remains an outstanding repair; rotation continuation can move to a higher ancestor and permit multiple rotations in one repair run. The run-level early exit remains conditional on `changed`, `ascended`, `!deferred`, and `consistentUnchanged`, where `consistentUnchanged` requires both equal stored/recomputed height and a valid balance. There is no unconditional stop after the first rotation.

### Retired repair-cursor handoff

A later extreme deletion may detach a node already retained as an older repair's next cursor. The later deletion starts its own repair at that node's former parent, transferring the live-tree height/balance obligation to a repair rooted at the changed live edge. The detached node's `parent` is cleared under its structure lock. An older repair that reaches the retired cursor observes `parent == null` and ends that stale cursor. This is a scoped handoff justified by the one-child extreme-removal shape, not a generic node-retirement or cursor-redirection protocol.

See the detailed [locking audit](task-0.4-locking-audit.md), [locking protocol](../../architecture/locking-protocol.md), [tree structure](../../architecture/tree-structure.md), and [repair convergence](../../architecture/repair-convergence.md).

## 4. Optimistic lookup and API boundaries

Tree-level `findNodeInTree()` and `findInTree()` retain optimistic, snapshot-based lookup semantics. The unlink marks the former parent's child-pointer write according to I2; parent-version checks and reciprocal parent/child validation reject stale edges and retired recovery candidates. Recovery can continue from a higher live ancestor or restart from the root. No additional retirement generation was added, and `downRotationGeneration` remains specific to the ancestry/range changes caused by downward rotations.

These tree-level lookups do **not** pin a returned node's lifetime. A result validated before an overlapping unlink may be detached by the time the caller uses it. Direct recursive `Node.find()` and live `AvlMap.iterator()` / `reverseIterator()` traversals do not validate the topology in the same way and require external synchronization with structural mutation. The `AvlMap` changes in this branch document that iterator limitation; they do not add removal support.

## 5. Exact changed-file inventory

The following inventory is the comparison of the Task 5.2 project snapshot against the originally uploaded project ZIP, plus this new handoff file. Packaging-only `README-APPLY-*` helper files are not part of the branch change list.

### Production source

- `src/main/java/com/conetex/structure/avl/AvlTree.java` — shared smallest/largest unlink implementation, post-unlink shared repair, and retired-cursor completion handling.
- `src/main/java/com/conetex/structure/avl/AvlMap.java` — Javadoc clarifying that live forward/reverse iterators require external synchronization with structural mutation; no collection removal implementation added.

### New tests

- `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDescendantContractTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeDeletionShapedRepairTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteSmallestDescendantTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteLargestDescendantTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteCursorHandoffTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteInterleavingsTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeExtremeDeleteStressTest.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeOptimisticTraversalRetirementTest.java`

### Architecture and project documentation updated

- `doc/architecture/architecture.md`
- `doc/architecture/locking-protocol.md`
- `doc/architecture/optimistic-traversal.md`
- `doc/architecture/repair-convergence.md`
- `doc/architecture/tree-structure.md`
- `doc/KIs/KI005-concurrent-deletion-is-incomplete.md` — append-only, merge-marked annotation; original historical entry preserved.
- `doc/KIs/known-issues.md` — issue index.
- `doc/ADRs/ADR003-early-repair-termination.md` — append-only, merge-marked annotation; original historical decision preserved.
- `doc/ADRs/ADR-004-extreme-descendant-deletion-shares-repair.md` — new accepted decision record.
- `doc/ADRs/architecture-decision-records.md` — ADR index.
- `doc/branches/015-delete-extreme-descendants/FOLLOWUP.md` — working plan and session/validation log.
- `doc/branches/015-delete-extreme-descendants/task-0.4-locking-audit.md` — detailed lock-order and cursor-handoff audit.
- `doc/branches/015-delete-extreme-descendants/HANDOFF.md` — this merge handoff.

No `pom.xml`, module descriptor, dependency, or build configuration change is included.

## 6. Verification record

### Owner-reported JUnit execution

On 2026-12-06 the project owner reported: “ich habe alle neuen und alten tests laufen lassen. alles grün” and subsequently confirmed that the corrected `AvlTreeOptimisticTraversalRetirementTest` passed and that all remaining tests were green.

The reported scope includes the existing project tests and the new branch test classes listed above, including:

- contract and API behavior;
- deletion-shaped repair and multi-rotation convergence;
- smallest/largest sequential deletion and mirrored rotation cases;
- both cursor-handoff lock-winner orders;
- delete/insert, delete/rotation, same-receiver and opposite-end interleavings;
- bounded seeded stress with insert, both deletion directions, and optimistic lookups;
- optimistic find/insert recovery after retirement of the current candidate and recovery parent.

**Command/result limitation:** The exact IntelliJ Run Configuration, CLI command, test count, and machine-readable JUnit summary were not supplied in the conversation. They are therefore not reproduced or guessed here. The result is recorded as owner-reported runtime validation, not as a test run independently repeated by the handoff author.

### Preparation-time compile checks

During implementation, production sources were compiled with `javac --release 18`. Some focused test-source checks used temporary minimal JUnit API stubs and were only syntax/type checks, not execution against the actual JUnit runtime. The owner's actual JUnit run is the runtime validation for this branch. Task 5.3 itself changes documentation only; no compile or test command was run for this task.

## 7. Remaining limitations and follow-up

- General `delete(key)` and arbitrary-key deletion remain unimplemented; a node with two children is outside this design.
- `AvlMap.remove()` and `AvlMap.clear()` remain outside the implemented API scope; see KI005.
- The retired-cursor handoff is scoped to the extreme-descendant unlink shape and is not a general retirement/redirect protocol.
- Optimistic tree-level lookups do not pin result lifetime. Direct `Node.find()` and live map iterators need external synchronization during structural mutation.
- The repair reasoning assumes a valid AVL tree with correct stored heights at operation entry. The early-exit repair does not heal a tree that was already structurally or metadata-inconsistent.
- The deterministic interleavings and bounded stress test cover the specified cases/schedules; they do not constitute a formal proof of every possible concurrent execution.
- `FOLLOWUP.md` remains the active working plan. Complete Task 5.4's final owner-gated compile/test and merge-readiness check before merging. Do not rename `FOLLOWUP.md` to `DONE.md` while follow-up work remains.

## 8. Review references

- [FOLLOWUP.md](FOLLOWUP.md)
- [ADR-004](../../ADRs/ADR-004-extreme-descendant-deletion-shares-repair.md)
- [KI005](../../KIs/KI005-concurrent-deletion-is-incomplete.md)
- [Architecture overview](../../architecture/architecture.md)
- [Locking protocol](../../architecture/locking-protocol.md)
- [Optimistic traversal](../../architecture/optimistic-traversal.md)
- [Repair convergence](../../architecture/repair-convergence.md)
- [Tree structure](../../architecture/tree-structure.md)

<!-- BEGIN 015-delete-extreme-descendants owner verification annotation — 2026-12-06 -->
## Owner-reported final build gate (2026-12-06)

The project owner reports that the final project state completed the following command successfully:

```text
mvn clean package
```

The owner had also reported that all existing and newly added tests passed, including the corrected `AvlTreeOptimisticTraversalRetirementTest`. No exact test count or machine-readable Surefire report was supplied, so this handoff records the owner's result without inventing counts. No Java source or test files changed after that green test report; the remaining Task 5.1–5.4 work was documentation-only.

Task 5.4's compile/test gate is therefore complete based on owner-reported verification. The local Git checks in Section 1 (intended non-`main` branch, clean/expected worktree, `git diff --check`, confirmation that merge `014` is complete, and final tag `015-delete-extreme-descendants`) still need to be verified in the owner's actual Git checkout; the supplied project snapshots do not contain `.git` metadata. These are pre-merge repository checks, not outstanding implementation work.

The `FOLLOWUP.md` remains active because it now records post-merge work outside this branch: arbitrary-key/two-child deletion, collection deletion APIs, and the separate concurrency contract for direct `Node.find()` and live iterators. These items do not block merge `015`.
<!-- END 015-delete-extreme-descendants owner verification annotation -->
