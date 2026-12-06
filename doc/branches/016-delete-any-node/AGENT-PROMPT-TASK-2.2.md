# Agent Task 2.2 — Integrate Arbitrary Delete and Exercise the New API in Concurrency Tests

## Context

Work only on branch `feature/016-delete-any-node` (merge number `016`).

Read and follow:
- `AGENTS.md`
- `CONTRIBUTING.md`
- `doc/branches/016-delete-any-node/FOLLOWUP.md`
- `doc/branches/016-delete-any-node/DESIGN-REVIEW.md`

The latest tracked branch source contains the `rangeShrinkGeneration` refactoring but does **not** yet contain `AbstractTree.delete(K)`. The repository currently contains ZIP snapshots:
- `structure1.zip`: contains an implementation draft of `AbstractTree.delete(K)` and related tests;
- `structure2.zip`: contains the newer range-generation naming baseline, but not the arbitrary-delete implementation.

Use the implementation in `structure1.zip` as a reference, but port the changes into the current tracked source. Do not replace the current `AvlTree.java` wholesale with the older ZIP copy: preserve the current `rangeShrinkGeneration` field, helper, traversal state, and all current source changes.

## Goals

1. Integrate `AbstractTree.delete(K)` into the tracked `src/main/java/com/conetex/structure/avl/AvlTree.java`.
2. Preserve the existing design:
   - optimistic find phase through `optimisticSearch()`;
   - stable top-down lock acquisition and revalidation;
   - leaf and one-child unlink;
   - inclusive in-order successor selection (minimum of `target.right`);
   - one combined I2-marked two-child transplant;
   - `rangeShrinkGeneration` invalidation for the old successor left spine;
   - release all mutation locks before shared repair;
   - return the detached target node, retaining key/value/old height and clearing parent/children.
3. Ensure all implementation identifiers use the current `rangeShrinkGeneration` terminology. Do not reintroduce identifiers such as `expectedDownRotationGeneration`, `currentDownRotationGeneration`, or `candidate1DownRotationGeneration`.
4. Make the concurrent delete test actually call the new API.
5. Update the branch work log to reflect what is truly implemented and what remains open.

## Required review of the transplant

Keep the in-order successor, not the predecessor:
- `S` is the minimum of `target.right`, including `target.right` itself.
- `S` has no left child and may have a right child `C`.
- If `S == target.right`, this is the direct-successor case.
- Otherwise `S` is cut from `P.left`, with `C` transplanted into that edge.

The staged parent-first commit must not create a cycle:
1. Attach `S` at the target's old parent, but do not yet assign `S.right = target.right`.
2. Cut `S` from its former parent (`P.left = C`) when the successor is deeper.
3. Attach the target's old left/right subtrees under `S`.
4. Clear the target's links and copy its old stored height to `S`.
5. Close the I2 marks only after the topology is reciprocal again.

For a direct successor, leave `S.right` as its existing right child.

The lock set and order must be top-down. Validate parent/child reciprocity after every potentially blocking lock acquisition. Never invoke the strict-descendant deletion as a completed operation from inside arbitrary delete; that would repair too early.

## Critical test correction: call the new delete API

`AvlTreeConcurrencyDeleteTest` currently calls `AvlSet.deleteFromTree(val)`. In the tracked branch, `AvlSet.deleteFromTree()` delegates to legacy `deleteRecursiveNEW()`, not to the new `AbstractTree.delete(K)` API. The current legacy `deleteRecursiveNEW` path is still a stub.

Therefore the existing concurrency stress test does not reliably exercise the new arbitrary-delete implementation.

Required:
- Change the test to invoke `tree.delete(val)` directly (the inherited public `AbstractTree.delete(K)` method), or use an equally direct test fixture that demonstrably invokes that method.
- Do not wire `AvlSet.remove`, `AvlMap.remove`, `clear`, or collection bulk-removal APIs in this task.
- Do not claim the old `deleteFromTree` wrapper exercises the new path unless it is explicitly changed to delegate to `delete(K)`.
- Add a structural post-quiescence validation using the project's AVL validator where available. Checking only sorted iteration is insufficient: also validate parent/child reciprocity, stored heights, and AVL balance.
- Keep stress bounded and deterministic enough for routine CI. If retaining randomized stress, use fixed seeds and report operation counts/seeds.

## Tests and concurrency scope

The existing sequential contract tests should cover:
- absent key;
- leaf deletion, including root leaf;
- only-left and only-right child;
- root with one child;
- direct successor (including successor's right child);
- deeper successor (including successor's right child);
- detached target identity/height/value;
- successor node identity preservation;
- full BST/AVL validation.

The existing `AvlTreeSuccessorRangeShrinkInterleavingTest` must remain and must target the new `delete(K)` API. It is the key regression for an in-flight insert in `(target.key, successor.key)`.

For this task, add at least one focused deterministic concurrency test that demonstrably exercises `delete(K)` against another `delete(K)` or against an insert. Avoid `Thread.sleep`; use latches/barriers or existing instrumentation. Do not overstate general concurrency proof from a single stress test.

## Documentation updates

Update:
- `doc/branches/016-delete-any-node/FOLLOWUP.md`
- `doc/branches/016-delete-any-node/DESIGN-REVIEW.md`

Mark only the steps actually completed. Explicitly record:
- the API implemented in tracked source;
- the exact test method calls that exercise it;
- which concurrency cases are covered and which remain open;
- whether test execution was performed by the owner or the agent.

Do not rewrite historical ADR/KI/HANDOFF log entries. Do not wire `AvlMap.remove`, `AvlMap.clear`, `AvlSet.remove`, or collection bulk operations.

## Build/test policy

Per `AGENTS.md`:
- Compile checks are allowed after source changes.
- Do not run the full test suite by default.
- Do not run JUnit tests until the project owner approves the exact scope.

After changes under `src/`, run a compile/package check that compiles production and test sources but skips test execution, for example:

`mvn -DskipTests package`

Do not claim runtime tests passed unless they were actually executed and report the exact command and result.

## Acceptance criteria

1. The tracked branch's `AvlTree.java` contains the public `AbstractTree.delete(K)` implementation.
2. Current `rangeShrinkGeneration` naming is consistently used throughout source, including traversal state and method parameters.
3. The two-child successor transplant handles both direct and deep successors, with optional successor right child.
4. Every child-pointer owner is locked and I2-marked during its child-pointer writes; every range-generation increment is performed while its owner is marked.
5. All mutation locks are released before repair begins.
6. Repair starts at:
   - former parent for leaf/one-child target;
   - former parent of the successor for a deeper successor;
   - successor itself for a direct successor.
7. Concurrency tests call `delete(K)` directly, not the legacy stub path.
8. The quiescent validator checks the complete AVL invariants, not only sorted iteration.
9. `FOLLOWUP.md` and `DESIGN-REVIEW.md` reflect the tracked source and actual test status.
10. No `AvlSet.remove`, `AvlMap.remove`, `clear`, or bulk-removal API is introduced.

## Agent report

Return:
- changed-file list;
- short explanation of the lock acquisition order and I2 mark set;
- direct vs deeper successor repair-start explanation;
- how the range-shrink generation is incremented and validated;
- names of concurrency tests and which public methods they call;
- structural validator used;
- exact compile command and result;
- confirmation that tests were not run unless separately authorized.
