# Agent prompt — Task 2.1: implement delete for targets with zero or one child

You are working in merge branch `feature/016-delete-any-node` (merge number `016`).

Before editing, read:

- `AGENTS.md`
- `CONTRIBUTING.md`
- `doc/branches/016-delete-any-node/FOLLOWUP.md`
- `doc/branches/016-delete-any-node/DESIGN-REVIEW.md`
- `src/main/java/com/conetex/structure/avl/AvlTree.java`
- `src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteAnyNodeContractTest.java`
- `src/test/java/com/conetex/structure/avl/test/InstrumentedAvlTreeSupport.java`

The `AvlTree.java` in the checkout is the project owner's current draft. It already contains the
015 extreme-descendant delete implementation and the `replaceNodeToDeleteByExtremeDescendant`
placeholder. Do not replace it with an older copy.

## Goal: one complete vertical slice

Implement the public tree-level API:

```java
public Node<K, V> delete(K keyToDelete)
```

on `AbstractTree<K,V>`, using the existing `optimisticSearch()` as the find phase.

This task must leave the feature branch with a working deletion operation for targets that have
**zero or one child**. The two-child case is deliberately deferred to Phase 3.

### Required externally observable behavior in this task

- If the key is absent, return `null` and make no structural change.
- If the target is a leaf, detach that exact node and return it.
- If the target has exactly one child, transplant that existing child into the target's position
  and return the exact target node.
- The detached target retains its key, value, and pre-delete stored `height`.
- The detached target has `parent == null`, `left == null`, and `right == null`.
- The surviving child, if any, retains its identity and gets the former target's parent.
- Complete the shared AVL repair before `delete` returns.
- If the target has two children, throw `UnsupportedOperationException` **before any structural
  mutation**. This is a temporary feature-branch limitation only; Phase 3 removes it. Do not
  describe it as the final API contract.

Do not change the proposed return contract, add a tree-wide lock, or wire `AvlMap.remove()` /
`clear()` in this task.

## Implementation requirements

### 1. Reuse the existing find phase

- Create an `OptimisticInsertTraversalState<K,V>` and call `optimisticSearch(keyToDelete, state)`.
- Do not create a second traversal implementation.
- If the search reports absence, return `null` immediately.
- If present, use `state.current` as the candidate and `state.expectedParent` / `state.expectedLeft`
  as the observed parent-edge snapshot.
- The candidate identity and parent edge must be revalidated after lock acquisition. Never trust
  the optimistic snapshot as a lock or lifetime pin.

### 2. Lock and revalidate top-down

Use the existing stable structure-lock protocol and the same top-down order as
`unlinkExtremeDescendant()`:

1. observed parent (which may be `rootSentinel`),
2. target,
3. target's non-null child (there can be at most one in the supported cases).

Keep already acquired locks until the mutation commit is complete. Track each acquired lock and
release in reverse order in `finally`.

After acquiring the parent lock, validate both:

- `target.parent == observedParent`, and
- the observed parent still points to target on the expected side (`state.expectedLeft`).

Only then acquire target. After acquiring target, validate the relationship again. If the target
moved or was retired while locks were being acquired, release all locks and restart from a fresh
`optimisticSearch()` at the root. If a retry discovers that the key is now absent, return `null`.

If a single child exists, acquire its stable structure lock after the target lock and verify that
the target still points to that child and the child's `parent` still points to target. Do not
acquire any ancestor after acquiring a descendant.

Use the existing lock acquisition helpers/pattern where appropriate; do not duplicate or weaken
the non-reentrant ownership protocol.

### 3. Commit under I2 marking

The only child-pointer owners written by this task are:

- the former parent of target (its `left` or `right` pointer), and
- target itself when its one child pointer is cleared.

Before the first pointer write, turn on I2 structural marking for every such owner. Keep the
marks active until all child pointers have their final values. Turn marks off in a `finally`
block, in reverse order.

For a leaf:

- set the matching parent child pointer to `null`;
- set `target.parent = null`.
- Do not introduce unnecessary child-pointer writes on target, because both are already null.

For a target with one child:

- replace the matching parent child pointer with the existing child;
- set `child.parent` to the former target parent;
- clear the corresponding `target.left` or `target.right` pointer;
- set `target.parent = null`.

Parent-field writes do not independently require I2 marking. Do not modify the child's own child
pointers or its stored height. Keep the detached target's stored height unchanged.

For a root target, its former parent is `rootSentinel`; handle it through the same parent-first
protocol. The sentinel's `right` pointer is the root edge.

### 4. Repair only after releasing all mutation locks

Carry the former parent out of the locked commit (for example in a small private commit record).
After the `finally` block has released every lock, start shared repair at the former parent, using
the same repair entry/semantics already used by the 015 extreme-descendant deletion path.

Call repair even when the former parent's stored height appears unchanged: its balance may have
changed. If the former parent is `rootSentinel`, the existing `isOverRoot()` termination behavior
should make the repair invocation a no-op; do not special-case around the established repair API.

Do not call `deleteSmallestDescendant()` or `deleteLargestDescendant()` from this method. Their
strict-descendant behavior is a separate public contract.

### 5. Two-child target is not part of this task

Under the target lock, if both `left` and `right` are non-null, throw
`UnsupportedOperationException` with a clear temporary message before turning on any structural
mark or writing any pointer. All acquired locks must still be released in `finally`.

Do not try to use the strict-descendant deletion method to remove a successor or predecessor. Phase
3 will implement the combined two-child transplant and its range-shrink invalidation.

## Tests to add

Add a focused class, for example:

`src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteAtMostOneChildTest.java`

Cover at least:

1. absent key returns null and leaves the tree unchanged;
2. non-root leaf deletion;
3. root leaf deletion makes the tree empty;
4. non-root target with only a left child (including preservation of the child's subtree);
5. non-root target with only a right child;
6. root target with exactly one child.

For each successful deletion, assert identity of the returned target, detached-node fields, retained
height/key/value, surviving-node identities, reciprocal parent/child links, key ordering, stored
heights, and AVL balance using the existing test support/validator.

Do not alter or weaken the already drafted two-child contract tests. They are expected to remain
pending until Phase 3.

## Restrictions

- Do not implement the two-child successor transplant in this task.
- Do not rename or change `downRotationGeneration` in this task.
- Do not edit rotation or repair-convergence logic unless a narrowly necessary defect is
  demonstrated; report such a defect instead of expanding scope.
- Do not modify `AvlMap.remove`, `AvlMap.clear`, `clear`, or collection APIs.
- Do not introduce a tree-wide lock.
- Preserve the existing `deleteSmallestDescendant()` and `deleteLargestDescendant()` behavior.
- Do not run JUnit tests. `AGENTS.md` requires owner approval of the test scope first.
- After source changes, run an appropriate compile check only (for example
  `mvn -DskipTests package`) and report its result.
- Keep all comments and documentation in English.

## Acceptance criteria

- `AbstractTree.delete(K)` exists and uses `optimisticSearch()`.
- Absent, leaf, and one-child cases behave as specified.
- A stale search candidate is never mutated without parent-edge validation under locks.
- Every child-pointer write is covered by I2 marking on its owner.
- All locks are released before shared repair begins.
- Repair starts at the former parent and completes before the public method returns.
- The temporary two-child exception happens before any mutation.
- Existing extreme-descendant delete methods are unchanged.
- Focused zero/one-child tests compile.
- Production and test sources pass the compile check; no JUnit tests are run.

## Report back

Provide:

1. modified files;
2. exact `delete()` control flow from search through retry/commit/repair;
3. exact lock acquisition order and validation checks;
4. each I2-marked node for leaf and one-child commits;
5. root-sentinel handling;
6. repair start and proof that all mutation locks are released first;
7. how two-child targets are rejected without mutation;
8. compile command and result;
9. explicit confirmation that no JUnit tests were run.
