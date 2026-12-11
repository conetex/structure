# Agent Task 3.5 — Generalize traversal generation metadata to range-shrink generation

## Context

Work only on branch `feature/016-delete-any-node`, merge number `016`.
Read `../../../../../../AGENTS.md`, `CONTRIBUTING.md`, `../..`, and
`DESIGN-REVIEW.md` before editing.

The current production source is the post-merge-015 `AvlTree.java`. The branch has a deterministic,
test-first regression source at:

`src/test/java/com/conetex/structure/avl/test/AvlTreeSuccessorRangeShrinkInterleavingTest.java`

That test calls the proposed `delete(K)` API and is not expected to compile until the later delete
implementation exists. Do not modify or run it in this task.

## Goal

Perform a semantics-preserving refactoring of the private traversal invalidation metadata from
`downRotationGeneration` to `rangeShrinkGeneration`.

The purpose is to make the metadata's contract accurately describe what it represents: a node's
key range has shrunk, invalidating optimistic traversal/recovery assumptions tied to its previous
range. Existing rotations are the only production operations that increment this metadata at the
end of this task. The future successor transplant will add its own increments as part of its
combined structural commit in a later task.

## Required changes

1. In `src/main/java/com/conetex/structure/avl/AvlTree.java`, rename the private field and every
   code identifier derived from it consistently:
   - `downRotationGeneration` -> `rangeShrinkGeneration`;
   - `currentDownRotationGeneration` -> `currentRangeShrinkGeneration`;
   - `expectedCurrentDownRotationGeneration` -> `expectedCurrentRangeShrinkGeneration`;
   - corresponding expected parent/grandparent/great-grandparent fields;
   - anchor fields, constructor parameters, local variables, and helper parameters.
2. Preserve every existing increment site and its exact target node for rotations. Do not add or remove
   increments. Do not change rotation shape selection, lock order, recovery ordering, retry policy,
   or repair behavior.
3. Preserve I2 exactly: every existing generation increment remains inside the same odd
   `structureVersion` marking window as before. Do not split or broaden those windows in this task.
4. Update Javadocs and comments in `AvlTree.java` so the generalized metadata is described as range
   shrink / stale range-anchor invalidation, not merely as a node moving downward in a rotation.
5. Update the active architecture documentation to use the generalized terminology and explain
   that rotations currently shrink ranges; a deeper in-order successor transplant will also shrink
   ranges along the old left spine, and its generation increments will be implemented together with
   the transplant commit in a later task:
   - `../../../../architecture/architecture.md`
   - `../../../../architecture/optimistic-traversal.md`
   - `../../../../architecture/locking-protocol.md`
   - `../../../../architecture/locking-at-insert-path.md`
   - `../../../../architecture/locking-interleavings.puml`
6. Update `DESIGN-REVIEW.md` and `FOLLOWUP.md` to reflect the
   completed metadata refactoring only after the code/documentation changes are made.

## Historical-document rule

`../../../../../../CONTRIBUTING.md` defines ADRs, KI files, and HANDOFF files as historical log entries whose content
must not be rewritten. Do not edit historical ADR/KI/HANDOFF documents, archived branch records,
or `../..` merely to remove the old identifier. Their use of `downRotationGeneration` is
historically correct for the revision they document. Current source and active architecture docs
must use the new name. The current branch's design/planning docs may explicitly mention the old
identifier when explaining the rename.

## Explicit non-goals

- Do not implement `AbstractTree.delete(K)`.
- Do not implement successor selection or successor transplant.
- Do not add range-generation increments to any deletion path; no deletion path exists yet.
- Do not modify `deleteSmallestDescendant()` or `deleteLargestDescendant()`.
- Do not change public APIs, repair convergence, I2 semantics, or lock ordering.
- Do not change test sources or module reflection access.
- Do not run tests. `../../../../../../AGENTS.md` requires the owner to approve test scope first.

## Compile check

Because the new test-first regression source references `delete(K)`, which is deliberately not
implemented yet, the normal Maven test-compilation lifecycle is expected to fail at this point.
After changing `src/`, run only a production compile/package that skips test compilation, for
example:

`mvn -Dmaven.test.skip=true package`

Do not use `-DskipTests` alone if it still compiles test sources in this project.

## Acceptance criteria

1. No `downRotationGeneration` Java identifier remains in `src/main/java`.
2. All old generation identifiers in the traversal state/anchor are consistently renamed.
3. Every existing rotation increment remains on exactly the same node and under the same I2 mark
   window as before.
4. No successor-transplant increment has been introduced yet.
5. Active architecture docs describe range-shrink semantics; historical ADR/KI/HANDOFF/archive
   content remains untouched.
6. `mvn -Dmaven.test.skip=true package` succeeds, or any failure is reported with exact output.
7. No tests are run.

## Report back

Provide:
- every modified file;
- a before/after list of each rotation generation increment site and target node;
- confirmation that mark-on / increment / mark-off ordering is unchanged;
- `rg -n 'downRotationGeneration' src/main/java` output (must be empty);
- any remaining historical-document references and why they were intentionally retained;
- compile command and result;
- explicit statement that no tests were run.
