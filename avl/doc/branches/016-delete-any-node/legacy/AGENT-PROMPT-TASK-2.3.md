# Agent Task 2.3 — Validate Arbitrary AVL Delete and Reconcile Documentation

## Goal

Validate the Task 2.2 implementation on the current branch without redesigning or broadly rewriting it. Strengthen
quiescent structural validation, execute the explicitly approved focused JUnit scope, and bring the current branch
documentation into agreement with the code and actual test evidence.

Branch: `feature/016-delete-any-node`
Merge number: `016`

## 1. Branch safety and preflight

Before editing, report:

```bash
git status --short --branch
git branch --show-current
git rev-parse HEAD
```

Work only on `feature/016-delete-any-node`. Confirm that the local branch contains the latest remote changes. If the
worktree is dirty, stale, or based on another branch/commit, stop and report; do not reset, checkout, rebase, or discard
changes without owner authorization.

Read and follow `../../../../../AGENTS.md` and `CONTRIBUTING.md`. Inspect the current implementation and tests before
deciding what needs changing. Treat current tracked source as authoritative; do not restore files from ZIP archives or
older commits.

## 2. Scope boundaries

This is a validation and documentation task, not a second implementation pass.

- Preserve the existing `AbstractTree.delete(K)` implementation unless a concrete defect is demonstrated by source
  inspection or a failing focused test.
- Do not refactor unrelated AVL insertion, rotation, repair, traversal, or extreme-descendant deletion code.
- Do not wire `AvlMap.remove/clear`, `AvlSet.remove`, `removeAll`, `retainAll`, or other bulk-removal APIs.
- Do not change historical `ADR*`, `KI*`, or `HANDOFF*` log entries. `../../../../../CONTRIBUTING.md` reserves deletion
  of log-entry files to the project owner. Do not delete or rename documentation files.
- Keep changes narrowly scoped to structural validation, tests, and current-state documentation. If a production-code
  change appears necessary, explain the defect and smallest proposed fix before making a broad change.

## 3. Full quiescent structural validator

Inspect `src/test/java/com/conetex/structure/avl/benchmark/AvlTreeValidator.java` and existing test fixtures first. Its
current checks must not be assumed to cover every structural invariant.

Add or extend a validator suitable for tests. Prefer a dedicated strict validator if changing the existing benchmark
helper would affect unrelated callers.

After all worker threads have terminated, the validator must check the complete reachable tree:

1. Strict BST ordering against inherited lower and upper key bounds.
2. No cycles and no repeated node identity (use identity semantics, not `equals`).
3. Reciprocal parent/child links for every edge, including the root's relationship to the root sentinel as appropriate
   to the actual tree model.
4. No duplicate keys / no repeated reachable node.
5. Recomputed height equals every node's stored height.
6. AVL balance factor is within [-1, +1] at every node.
7. Reachable node count and, where the test has an expected key set, exact key-set equality.
8. Any additional root/sentinel invariants required by the implementation.

The validator must fail with useful diagnostics identifying the offending key/relationship. It must not silently print
errors and return success. Do not run it during a concurrent I2 commit; invoke it only after workers have joined and the
tree is quiescent.

Use it in:

- `AvlTreeDeleteAnyNodeContractTest` after the sequential delete cases;
- `AvlTreeSuccessorRangeShrinkInterleavingTest` after the interleaving completes;
- the bounded concurrency stress test after all workers terminate.

For detached target nodes, separately assert that key, value, and pre-delete height are retained and `parent/left/right`
are null.

## 4. Review and repair test coverage

Inspect all Task 2.2 tests and verify their actual call paths. Tests for the new primitive must call
`AbstractTree.delete(K)` / inherited `delete(K)` directly, not legacy `deleteFromTree` or `deleteRecursiveNEW`.

### Sequential contract

Verify explicit cases for:

- absent key: returns null and leaves the tree unchanged;
- leaf, including root leaf;
- only-left-child and only-right-child target;
- root with one child;
- two-child target with direct successor, with and without successor right child;
- two-child target with deeper successor, with and without successor right child;
- detached target identity, key, value, old height, and cleared links;
- successor object identity retained in the tree;
- full structural validator after each resulting tree.

Add only genuinely missing assertions/cases. Avoid duplicating already-correct coverage.

### Deterministic delete-vs-delete

Review the same-key deterministic overlap in `AvlTreeDeleteAnyNodeContractTest`. Ensure:

- both threads are released by explicit latches/barriers;
- no `Thread.sleep` is used;
- both threads are joined with bounded timeouts;
- worker exceptions are surfaced to the test thread;
- no deadlock occurs;
- exactly one call returns the target node and the other returns null (or document a different contract only if
  implementation proves it necessary);
- final tree passes the full validator.

The existing test locks the target before starting the workers. Confirm that this genuinely forces both delete calls to
contend in the intended search-to-lock path and is not merely a scheduling coincidence. Improve instrumentation only if
required, narrowly.

### Successor-range interleaving

Verify that `AvlTreeSuccessorRangeShrinkInterleavingTest` calls `delete(50)` directly and that its assertions prove the
resumed insert restarts across the changed range boundary, rather than merely proving that both operations eventually
finish. Add the full validator after quiescence.

### Concurrency stress: inspect before running

The current `AvlTreeConcurrencyDeleteTest.concurrentStressMultiShortRuns()` uses 128 threads, 50,000 operations per
thread, and invokes the stress scenario six times. Its operation branch also appears to perform duplicate
deletes/inserts. Review and correct the workload so the percentages represent the intended mutually exclusive operation
mix:

- insert branch performs an insert operation;
- delete branch performs one `delete(key)`;
- read branch performs one lookup.

Do not add an extra delete/insert in the wrong branch. Make the test CI-bounded and reproducible (fixed seed (s),
documented thread count and operation count). Preserve a meaningful mix of insert, delete, and lookup contention. Add
strict full structural validation after quiescence.

If reducing/splitting the existing stress test is needed, preserve any longer-running stress scenario as disabled/manual
rather than making it part of the default focused test run. Do not silently remove useful coverage.

## 5. Approved JUnit execution scope

The project owner approves running these focused JUnit tests for this task:

1. All test methods in `AvlTreeDeleteAnyNodeContractTest`.
2. `AvlTreeSuccessorRangeShrinkInterleavingTest` (the complete class).

Run them after the validator/test edits. For example, use the project's actual Maven test selection syntax, such as:

```bash
mvn -Dtest=AvlTreeDeleteAnyNodeContractTest,AvlTreeSuccessorRangeShrinkInterleavingTest test
```

Do **not** run the full test suite. Do **not** run `AvlTreeConcurrencyDeleteTest.concurrentStressMultiShortRuns` in this
task unless the owner separately approves that stress scope. You may compile all sources with:

```bash
mvn -DskipTests package
```

Report exact commands, test counts, elapsed time if available, and complete failure summaries. Never report a test as
passed if it was skipped, excluded, or not actually executed. If a focused test fails, diagnose and report the failure;
do not weaken assertions merely to obtain a green build.

## 6. Documentation reconciliation

Update only current-state sections in:

- `../FOLLOWUP.md`
- `DESIGN-REVIEW.md`

The current `../FOLLOWUP.md` still contains stale statements that the delete implementation is absent, that the
range-shrink regression is only test-first, and that no production source changed. Correct these against the actual code
and tests.

Record accurately:

- implemented `AbstractTree.delete(K)` API and exact return/detached-node contract;
- direct and deep successor transplant behavior, including optional successor right child;
- paste-before-cut sequence and cycle-avoidance condition;
- lock acquisition/revalidation order and exact I2-marked child-pointer owners;
- exact `rangeShrinkGeneration` increment locations, capture/compare/retry semantics, and what the interleaving test
  proves;
- repair handoff for leaf/one-child, deep successor, and direct successor;
- exact test class and method names, and the public API each test calls;
- validator invariants;
- which concurrency cases are covered and which remain open;
- exact build and JUnit commands/results from this task;
- explicit distinction between tests executed by the agent and tests not executed.

Do not mark all concurrency phases complete merely because the approved focused tests pass. Leave untested
delete-vs-insert, delete-vs-rotation, optimistic-read interleaving, or stress scenarios open as applicable. Preserve the
historical notes and chronology; annotate/correct only the current status narrative where appropriate.

The documentation is written in English per `../../../../../CONTRIBUTING.md`.

## 7. Final review and report

Before finishing:

- inspect `git diff --check`;
- inspect the complete diff for unintended changes;
- run `mvn -DskipTests package` after source changes;
- confirm no unrelated production APIs or historical log entries were changed;
- report final branch and HEAD.

Return a concise but evidence-based report containing:

1. Initial and final branch/HEAD/worktree status.
2. Changed files and reason for each.
3. Validator invariants and how it detects cycles/repeated identities.
4. Sequential and deterministic concurrency coverage reviewed/added.
5. Exact approved JUnit classes/methods run and results.
6. Whether the stress test was changed and whether it was run (it is not approved to run here).
7. Exact Maven build command/result.
8. Documentation sections reconciled.
9. Remaining concurrency risks and deferred work.

Do not claim Task 2.3 fully validates all concurrency behavior. The result is a focused validation milestone, not final
merge approval.
