# Agent prompt — Phase 4: deterministic concurrency validation (Tasks 4.1–4.3)

## Goal

Close the deterministic concurrency-validation gaps in Phase 4 of
`../FOLLOWUP.md`. Work only on
`feature/016-delete-any-node`. This task covers delete-vs-delete conflicts, delete-vs-insert /
delete-vs-rotation conflicts beyond the already-tested successor-range boundary, and optimistic
tree-level lookups overlapping a transplant.

**Task 4.4 (mixed stress execution) is explicitly excluded.** Do not run any stress test, including
`AvlTreeConcurrencyDeleteTest.concurrentStressMultiShortRuns()`, unless the repository owner gives
separate explicit approval.

## Starting state and mandatory checks

- Repository: `conetex/structure`
- Branch: `feature/016-delete-any-node`
- Latest owner-reported remote HEAD when this prompt was prepared:
  `75c9b9ab7a0577556f744c6a2b2fa006f6e8a014`.
  Verify the actual local and remote branch heads before editing; stop if the branch differs or
  contains unreviewed new commits.
- Read `../../../../../../AGENTS.md`, `CONTRIBUTING.md`, `FOLLOWUP.md`, `DESIGN-REVIEW.md`, and
  `HANDOFF.md`.
- Inspect the current implementation, existing test fixtures/hooks, locking/version protocol,
  optimistic search and lookup APIs, rotation repair, and strict quiescent validator before
  designing tests.
- Confirm clean worktree and record the merge base. Never reset, force-push, or rewrite history.

## Hard scope restrictions

1. Do not execute Task 4.4 or any stress/performance test.
2. Do not run the full Maven test suite.
3. Do not run JUnit tests until the owner has approved the exact test classes/methods and Maven
   command. First inspect and implement the tests, then report the proposed focused command and wait
   for approval before execution.
4. No Map/Set `remove`, `clear`, or bulk-removal API wiring; no unrelated refactoring.
5. Do not change historical ADR/KI/HANDOFF entries except for a clearly delimited append-only
   annotation if genuinely required by `../../../../../../CONTRIBUTING.md`. Prefer updating FOLLOWUP and the current
   branch task report only.
6. Do not change merge tags, merge the branch, or push to `main`.
7. Do not weaken assertions, validators, locking, I2 marking, or range-shrink invalidation merely
   to make a schedule pass.
8. Do not add sleeps as synchronization. Use explicit latches/barriers or existing deterministic
   test seams, bounded waits/joins, and capture/rethrow worker exceptions.
9. Do not introduce production-only public test hooks. If a new test seam is necessary, keep it
   package-private/test-scoped where possible and justify it.
10. Preserve the existing API contract and successor paste-before-cut commit semantics.

## Required work

### 4.1 — Delete-vs-delete conflicts beyond same-key overlap

The existing same-key delete overlap is already covered. Add deterministic tests for both:

- **Ancestor/descendant targets:** two deletes target distinct keys where one target is an ancestor
  of the other in the observed tree. Force the operations to overlap across optimistic search /
  lock acquisition / commit, including the case where the first delete retires or transplants a
  node on which the second operation's target path depends.
- **Successor-path conflict:** one delete targets a node whose successor path includes a node
  targeted by the other delete, or otherwise overlaps the first delete's locked successor path.
  Cover both operation orders where feasible, and include direct/deep successor variants only
  where they exercise distinct locking/validation behavior.

For each schedule:
- State the exact initial tree and target keys.
- Identify the intended pause points and why they force the conflict (not merely simultaneous
  thread start).
- Assert each delete's permitted result (detached target or null/retry outcome according to the
  API contract), no duplicate/lost reachable identities, and exact final key set/reachable count.
- Run the strict AVL validator only after both operations quiesce.
- Verify no deadlock, livelock, or uncaught worker exception using bounded waits/joins.

Do not assert a particular winner when the protocol permits either serial order. Instead assert a
valid serializable final state and identity/detachment properties.

### 4.2 — Delete-vs-insert and delete-vs-rotation outside the known boundary test

The existing key-55 / target-50 / successor-60 test already covers the successor-range-shrink
restart. Do not duplicate it.

Add distinct deterministic schedules for:

1. **Delete-vs-insert outside that boundary:** choose an insert key and delete target such that the
   insert's stale search anchor is not on the successor old-left-spine interval covered by the
   existing test, but its publication path or parent/child relation is affected by the delete.
   Force the insert to pause after search has retained its anchor and before publication/revalidation;
   perform the delete; resume. Assert the insert either safely retries and publishes in the correct
   BST interval, or returns only the documented failure result. Assert exact key set and full AVL
   validity.
2. **Delete-vs-rotation:** force an AVL repair rotation to overlap with a delete's optimistic search,
   target validation, or lock acquisition. Exercise the relevant rotation invalidation and ensure
   neither operation publishes through a stale parent/child relation. If a deterministic schedule
   cannot be made with current seams, explain precisely which synchronization point is missing;
   do not substitute a probabilistic race.

For each case, identify whether the conflict is LL/LR/RL/RR or explain why the rotation class is
not material. Ensure the test fails against a deliberately stale/unvalidated path if feasible, or
document why the assertions directly detect the prohibited outcome.

### 4.3 — Optimistic tree-level lookups during transplant

Inspect the actual public tree-level lookup method and its documented concurrency contract first.
Do not conflate it with legacy recursive `Node.find()` or live iterators, which remain outside this
branch's scope unless FOLLOWUP explicitly says otherwise.

Add deterministic lookup-vs-delete schedules for:
- a lookup of the target key while the target is being retired/transplanted;
- a lookup traversing the affected successor / old-right-subtree path while a deep successor
  transplant is in progress.

Define accepted outcomes from the actual lookup contract before writing assertions. At minimum:
- lookup must terminate within a bounded time and must not throw due to a transient broken topology;
- it must not return a structurally impossible node/value or follow a cycle;
- if the contract allows either pre-delete or post-delete observation, accept only those valid
  outcomes and explain their linearization interpretation;
- after quiescence, a fresh lookup must reflect the final tree.
Do not over-specify linearizability if the implementation contract does not promise it; surface any
ambiguity as a design question rather than silently inventing semantics.

## Test quality requirements

- Reuse the strict identity-aware AVL validator from the existing delete tests.
- Use independently specified expected key sets and reachable-node counts, not only traversal
  output compared with itself.
- Capture all worker throwables and fail the test on any worker error.
- Use explicit timeouts for every latch wait and thread join; ensure cleanup releases latches and
  interrupts/joins workers on assertion failure.
- No `Thread.sleep`, timing loops, random schedules, or stress loops.
- Make each test deterministic and independently understandable from its setup and comments.

## Production fixes

If a deterministic test exposes a real defect, implement the smallest production fix consistent
with the established top-down lock order, I2 marking, range-shrink protocol, and shared repair
handoff. Add a concise explanation of the failing schedule and why the fix closes it. Do not
generalize or refactor unrelated code.

## Validation gate

After tests and any source changes are prepared:

1. Run `git diff --check`.
2. Run `mvn -DskipTests package` only if source changes require the compile check (per
   `../../../../../../AGENTS.md`); this does not authorize JUnit execution.
3. Report the exact proposed JUnit classes/methods and exact Maven command to the owner.
4. Wait for explicit approval before running those tests.
5. Do not run stress or full-suite tests under any circumstances in this task.

## Documentation and completion criteria

Update Phase 4.1–4.3 checkboxes in `../FOLLOWUP.md` only for schedules actually implemented and
owner-approved tests actually passed. Distinguish:
- test implemented;
- test compiled;
- test executed and passed;
- test not executed / blocked.

Do not mark all of Phase 4 complete: 4.4 remains pending separate stress approval. Update
`../HANDOFF.md` only if necessary and in accordance with the append-only historical-log rule; do not
rewrite its existing historical content.

At completion report:
- exact starting and ending branch HEADs;
- files changed and whether production code changed;
- each deterministic schedule and its observed result;
- exact test command, approval, and result (or explicitly say not run);
- build and diff-check results;
- remaining Phase 4.4 status;
- whether any newly discovered concurrency or API contract issue remains.

No merge tag, merge, or claim of merge readiness is authorized by this task.
