# Agent prompt — Task 3.1: two-child replacement by in-order successor

You are working in merge branch `feature/016-delete-any-node`.

Read `AGENTS.md`, `CONTRIBUTING.md`, `doc/branches/016-delete-any-node/FOLLOWUP.md`, and
`DESIGN-REVIEW.md` before editing.

## Scope

Implement deletion of a target that has both left and right children.

Use the in-order successor: the **minimum node in `target.right`, inclusive of `target.right`**.
The successor has no left child and may have one right child.

Acquire locks in this order:
1. target's observed parent;
2. target;
3. target.left, then target.right;
4. descend the successor's left spine, top-down;
5. successor's optional right child.

Retain the complete acquired path until the structural commit has finished. Validate every
parent/child edge after any potentially blocking lock acquisition.

## Required traversal-range work

Before implementing the transplant, add/maintain the deterministic stale-insert test specified
in FOLLOWUP Task 3.3. The test pauses an insert for a key strictly between `target.key` and the
successor key after the insert has traversed into a deep node on the successor's former left
spine. Delete the target, resume the insert, and prove that the insert restarts/re-recovers to the
root and publishes on the correct side of the successor.

Implement a narrowly scoped range-shrink/anchor invalidation for every node on the successor's
former left spine whose lower key bound changes. The existing `downRotationGeneration` is raised
inside an I2 mark and already participates in recovery-anchor validation; decide whether its
semantics/name should be generalized to range-shrink invalidation. Do not leave intermediate spine
nodes with unchanged versions/generations if the deterministic test demonstrates a stale insert.
Do not add a tree-wide lock.

## Structural commit

The project owner prefers a staged parent-first sequence. With every participant locked and all
required marks/generations active:
1. replace the target edge in its former parent with the successor and set successor.parent to
   that parent; do not yet install target.left or target.right under successor;
2. cut successor from its former position, replacing its former parent's left edge with the
   successor's right child (or, for a direct successor, clear target.right while preserving
   successor.right);
3. install target.left and, for a deeper successor, target.right under successor;
4. update all reciprocal parent links;
5. clear target.parent/left/right and copy target.height to successor.

Never set `successor.right = target.right` before cutting successor from that right subtree, since
that creates a cycle.

Mark every distinct node whose child pointer is written (target parent, target, successor former
parent when distinct, successor) before the first pointer write and keep marks odd until the graph
is reciprocal again. Also raise the range-shrink generation and I2 mark for every affected node on
the successor's former left spine. Release all mutation locks in reverse order before repair.

Repair starts at successor's former parent for a deeper successor; it starts at successor itself
when successor is target.right (the target is retired).

## Restrictions

- Keep `deleteSmallestDescendant()` / `deleteLargestDescendant()` strict-descendant semantics.
- Do not use the public strict-descendant method as a completed unlink/repair operation during this
  combined transplant.
- Do not modify `AvlMap.remove`, `clear`, or collection APIs.
- Do not introduce a tree-wide lock.
- Do not run JUnit tests without owner-approved scope.
- Run a compile check after source changes.

Report exact lock order, every range-shrink generation raised, I2-marked nodes, staged pointer
order, direct/deep successor repair start, and compilation result.
