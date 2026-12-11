# Agent prompt — Task 5.5: final diff and merge-readiness audit

## Goal

Complete the final pre-merge audit for `feature/016-delete-any-node` without changing production
behavior. Determine whether the branch is ready for owner review and the planned
`016-delete-any-node` merge tag.

## Starting state

- Repository: `conetex/structure`
- Branch: `feature/016-delete-any-node`
- The latest known remote HEAD before this prompt was created is
  `22e81275b1f43d06e8a7fd9dc01c4ffc09174ea6`. Re-read origin and report the actual starting HEAD.
- Read `../../../../../../AGENTS.md` and `CONTRIBUTING.md` first.
- Read `../FOLLOWUP.md`, `DESIGN-REVIEW.md`, and `HANDOFF.md`.

## Hard scope restrictions

1. Do not change production or test source files.
2. Do not run the full test suite.
3. Do not run `AvlTreeConcurrencyDeleteTest.concurrentStressMultiShortRuns()` or any other
   stress test without separate owner approval.
4. Do not create or apply the merge tag, merge the branch, or push to `main`.
5. Do not delete, rename, or rewrite historical ADR, KI, or HANDOFF log entries. Any required
   annotation must be append-only and must follow `../../../../../../CONTRIBUTING.md`.
6. Do not delete branch artifacts or backup/archive files without owner approval. Identify and
   report them for an explicit decision.

## Audit steps

### 1. Branch and worktree safety

- Confirm the current branch is `feature/016-delete-any-node`.
- Fetch/check the remote branch and record exact HEAD.
- Confirm the worktree is clean before starting and after the audit.
- Confirm the merge base with `main` and inspect the complete changed-file list.
- Run `git diff --check main...HEAD` (or the repository's equivalent correct comparison).

### 2. Changed-file inventory

Review every changed file, not just the latest commit. Group changes into:
- production source;
- test source;
- architecture documentation;
- branch planning/review/handoff documentation;
- ADR/KI/HANDOFF historical log entries;
- starter-package, backup, or archive artifacts.

The previously observed branch-vs-main inventory included these additional top-level artifacts:
- `../../../../../../readme.md`.

### 3. Historical-document integrity

For every changed file matching `ADR*`, `KI*`, or `HANDOFF*`:
- verify original content is preserved;
- verify any new material is a clearly delimited 016 annotation;
- distinguish permitted mechanical link updates from substantive edits;
- report any deletion/rewrite or ambiguous change as a blocker.

### 4. Architecture and implementation consistency

Confirm that current documentation agrees on:
- `AbstractTree.delete(K)` return/detachment contract;
- inclusive in-order successor selection;
- direct and deep successor cases;
- staged parent-first, paste-before-cut commit ordering;
- I2 marking across the complete child-pointer commit;
- `rangeShrinkGeneration` increments along the old left spine for deep successor transplant;
- repair seeds for leaf/one-child, deep successor, and direct successor;
- the explicit boundary between tested same-key/range-shrink schedules and untested concurrency;
- no `AvlMap.remove/clear` or bulk removal API wiring.

Check that KI005 remains open and ADR-005 is indexed. Check internal Markdown links in the changed
architecture/branch documents where practical.

### 5. Build and test evidence

- Do not run JUnit tests under this task.
- No new source changes are expected. If source files are unexpectedly modified, stop and report
  rather than silently expanding scope.
- Record the already reported evidence accurately: focused command
  `mvn "-Dtest=AvlTreeDeleteAnyNodeContractTest,AvlTreeSuccessorRangeShrinkInterleavingTest" test`
  passed 12 tests; `mvn -DskipTests package` passed; stress and full suite were not run.
- Do not represent previously reported results as newly executed in this task.

### 6. Outcome

Produce a concise audit report with:
- actual branch, HEAD, merge base, clean/dirty status;
- changed-file counts grouped by category;
- historical-log integrity result;
- artifact/backup disposition needed from the owner;
- documentation/implementation consistency result;
- exact diff-check result;
- whether the branch is ready for owner merge review, and all blockers.

Do not mark Phase 5.5 complete or recommend tagging/merging if any unexplained artifacts,
historical-log changes, or unverified blockers remain. Commit/push only a documentation-only audit
report or prompt-related correction if explicitly necessary; do not alter source code.
