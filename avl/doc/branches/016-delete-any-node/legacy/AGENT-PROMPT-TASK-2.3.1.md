# Agent Prompt — Merge 016, Task 2.3.1

## Reconcile current status and strengthen deletion postconditions

Repository: `conetex/structure`
Branch: `feature/016-delete-any-node`
Base commit: `58c7cdf2902e5525c0fa90ef37bc01bcc69c75e9`
Scope: focused test assertions and current-state documentation only.

## Objective

Close two narrow follow-ups identified after Task 2.3:

1. Remove contradictions in the current-state portions of `../FOLLOWUP.md` and `DESIGN-REVIEW.md`, while preserving
   historical chronology.
2. Use the strict validator's expected-key-set and reachable-node-count capabilities in deletion tests, so successful
   deletion is checked against an independently known tree state.

Do not redesign or refactor the production deletion algorithm.

## 1. Mandatory safety preflight

Before editing, run and report:

```bash
git status --short --branch
git branch --show-current
git rev-parse HEAD
```

Requirements:

- Current branch must be exactly `feature/016-delete-any-node`.
- Initial HEAD must be `58c7cdf2902e5525c0fa90ef37bc01bcc69c75e9` or a descendant of it.
- If the worktree is dirty, branch is wrong, or history is unexpected, stop and report. Do not reset, stash, clean,
  discard, or overwrite user changes.
- Read `../../../../../AGENTS.md` and `CONTRIBUTING.md` before making changes.

## 2. Documentation reconciliation

Review:

- `../FOLLOWUP.md`
- `DESIGN-REVIEW.md`

Update current-state/status sections so they accurately distinguish:

### Completed and verified in Task 2.3

- `AbstractTree.delete(K)` implementation and direct use by deletion tests.
- Inclusive successor selection and direct/deep successor transplant cases.
- I2-marked combined transplant and `rangeShrinkGeneration` invalidation on the former successor left spine.
- Repair handoff points for one-child/leaf, direct-successor, and deep-successor cases.
- Strict quiescent validator and the invariants it checks.
- Focused tests run in Task 2.3: `AvlTreeDeleteAnyNodeContractTest` and `AvlTreeSuccessorRangeShrinkInterleavingTest`;
  report the actual Maven result from Task 2.3 only if it is supported by the recorded execution evidence.
- Stress-test workload correction and fixed seeds, but explicitly state that the stress test was not run.

### Precisely distinguish remaining work

- Same-key delete-vs-delete deterministic overlap is implemented and was included in the 12 focused test methods. Do not
  leave it described as wholly unimplemented.
- Other delete-vs-delete cases (ancestor/descendant and successor-path conflicts) remain open unless the current tests
  demonstrably cover them.
- Delete-vs-rotation interleaving and optimistic lookups during transplant remain open unless actually tested.
- The corrected mixed stress test remains unexecuted and requires separate approval.
- Do not mark the entire concurrency phase complete merely because the same-key case passed.
- Preserve remaining architecture-documentation, KI, ADR, HANDOFF, and merge-preparation work unless it has actually
  been completed.

Remove or clearly label stale present-tense statements such as:

- successor-spine increments are still deferred;
- focused runtime execution is still owner-gated;
- the same-key overlap test is only a draft;
- no production implementation exists.

Historical notes may remain as chronology, but must be explicitly dated/labeled as historical and must not contradict
the current status summary.

Do not rewrite historical ADR/KI/HANDOFF records. Do not create or delete those files in this task.

## 3. Strengthen expected-key and node-count assertions

Inspect the existing strict validator:

`src/test/java/com/conetex/structure/avl/benchmark/AvlTreeValidator.java`

It provides:

- `validateStrict(tree)`
- `validateStrict(tree, expectedKeys)`, returning reachable node count.

Use the second overload in relevant sequential deletion contract tests and, where appropriate, after the deterministic
successor-range interleaving test.

Requirements:

1. Expected keys must be independently specified from the test fixture and operation, not derived by traversing the tree
   under test.
2. Assert the returned reachable count equals the expected set size.
3. Include cases for absent-key deletion (unchanged key set), leaf deletion, one-child deletion, direct successor
   transplant, and deep successor transplant.
4. Where the contract test already has a known initial fixture key set, compute the expected post-delete set by removing
   only the deleted target key; do not remove the successor key, because successor identity is retained in the tree.
5. For the successor-range test, validate the final expected key set including inserted key 55 and excluding deleted key
   50; preserve the identity assertions for successor 60 and inserted key 55.
6. Keep validation quiescent: call only after all relevant worker threads have completed/joined. Never invoke the strict
   validator during the I2 mutation window.
7. Do not weaken existing assertions or remove existing validator checks.
8. Avoid needless duplication; use a small test helper if it materially improves clarity.

If a test fixture uses non-integer/comparable wrapper keys, build the expected set with the same logical key values and
compatible equality semantics. Do not accidentally rely on object identity for key-set equality.

## 4. Test execution scope

The owner-approved focused test scope remains exactly:

```bash
mvn "-Dtest=AvlTreeDeleteAnyNodeContractTest,AvlTreeSuccessorRangeShrinkInterleavingTest" test
```

Run that command after the test changes and report the exact Maven summary.

Also run:

```bash
mvn -DskipTests package
git diff --check
```

Do not run the full test suite. Do not run `AvlTreeConcurrencyDeleteStressTest` or any stress method. Do not broaden the
test scope without asking the owner.

## 5. Scope restrictions

- No production-source changes unless a test assertion exposes a concrete, reproducible defect. If that happens, stop
  before changing production code and report evidence plus a proposed separate task.
- Do not wire `AvlMap.remove/clear`, `AvlSet.remove`, or bulk-removal APIs.
- Do not refactor the deletion algorithm, lock protocol, I2 marking, generation logic, or repair algorithm.
- Do not modify or delete historical ADR/KI/HANDOFF files.
- Keep documentation in English, consistent with project conventions.
- Do not claim a test ran unless the command was actually executed and its result captured.

## 6. Final review and report

Before committing:

```bash
git diff --stat
git diff --check
git status --short --branch
```

Review the complete diff for scope, expected-key correctness, documentation consistency, and accidental historical
edits.

Commit and push to `feature/016-delete-any-node` only if all checks pass and the branch/worktree remain safe.

Final report must include:

- initial and final branch and HEAD;
- exact changed paths;
- whether any production source changed (expected: no);
- exact focused Maven command and test counts (tests, failures, errors, skipped);
- `mvn -DskipTests package` result;
- `git diff --check` result;
- confirmation that the stress test and full suite were not run;
- commit SHA and push confirmation;
- any remaining open concurrency or documentation work.

Do not describe Merge 016 as merge-ready solely because this focused task passes.
