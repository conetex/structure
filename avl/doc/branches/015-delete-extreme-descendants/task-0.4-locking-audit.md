# Task 0.4 — Structural mutation and lock-order audit (scoped to extreme-descendant deletion)

**Repository snapshot:** uploaded `com-conetex-datastructures.zip` (2026-12-05)

**Scope:** read-only review of `AvlTree.java`, `locking-protocol.md`, `locking-at-insert-path.md`,
`optimistic-traversal.md`, `repair-convergence.md`, ADR002/ADR003, KI005, and existing AVL test support. No Java source
was changed. No compile or test command was run.

## Result

**Task 0.4 is no longer blocked for the planned `deleteSmallestDescendant` / `deleteLargestDescendant` scope.** The
previous report correctly noticed that a repair cursor is not pinned between iterations, but it treated cursor
retirement as an unhandled loss of responsibility. That conclusion was too broad for extreme-descendant deletion.

For this restricted operation, cursor retirement has a natural responsibility handoff:

1. An extreme candidate has at most one child.
2. The unlink changes exactly one child edge of the candidate's former parent, `P`.
3. The deleting operation must start shared repair at `P` after releasing its mutation locks.
4. If the removed candidate happens to be another repair run's cursor, the deleting operation's repair at `P` takes over
   the resulting live-tree height/balance obligation. The old run must stop when it discovers that its cursor has been
   detached.

This works without a per-tree read/write gate, without a generic retirement/forwarding protocol, and without
hand-over-hand ownership transfer. The argument is specific to deleting an extreme node (leaf or one-child node) and
must not be generalized to arbitrary two-child deletion.

The mandatory detach details are important: while holding the candidate's structure lock, set `candidate.parent = null`
before releasing it. If the candidate's sole child is transplanted, lock that child too and update its `parent`. The old
repair then either completes its current iteration before deletion obtains the locks, or sees the changed parent/child
relation, retries, observes `candidate.parent == null`, and returns no continuation. The deleting operation's repair at
the former parent `P` recomputes the current surviving child state and propagates any remaining obligation upward.

The current `repairLocalIteration` already has the mechanics needed to stop after observing a non-`Node` parent
(`AvlTree.java:476-487`), although the diagnostic `System.err.println("this does not happen")` must be reconsidered: a
detached cursor becomes an expected case for this feature. The unlinker must not leave the detached node's `parent`
pointing at the old parent; otherwise the old repair can repeatedly reject the non-reciprocal edge without ever reaching
the `parent == null` exit.

## 1. Relevant existing protocol

### Insert publication

`insertOptimistically` acquires stable structure ownership of the publication target, revalidates its observed
version/parent relation/empty edge, marks that target around the child-pointer write, and then crosses to repair
(`AvlTree.java:1727-1793`). The target is the node whose child edge is published. The inserted leaf is fresh and cannot
already be a repair cursor.

For delete, the corresponding structural writer is the former parent of the removed candidate. It must receive the same
I2 treatment around the unlink/replacement child-pointer write. Unlike a fresh inserted leaf, however, the deleted
candidate is already shared and must itself be stable-locked while its parent relation is retired.

### Repair cursor lifecycle

`rebalanceRepairWithWriteLocksImpl` releases iteration locks before it invokes `repairContinuationSelected` and before
the next iteration (`AvlTree.java:410-440`). `repairLocalIteration` derives the current parent on every attempt and
retries if the live reciprocal relation changed (`AvlTree.java:476-507`). If the current node no longer has a `Node`
parent, the current implementation returns a result with no next target (`AvlTree.java:478-482`).

Thus the repair cursor is not pinned across iterations, but a cursor that is deliberately detached by an extreme delete
need not be redirected: its obligation is superseded by the delete's new repair beginning at the node whose child edge
was changed.

## 2. Responsibility-handoff argument

Let `C` be a repair cursor and `P` its live parent. A second extreme-descendant deletion can remove `C` only by changing
one child edge of `P` (possibly replacing `C` with its unique child `R`). The second deletion must:

- own `P` and `C` stably, in parent-before-child order;
- also own `R` when it is transplanted;
- mark `P` only around its child-pointer write, as required by I2;
- update `R.parent = P` when applicable;
- set `C.parent = null` before releasing `C`;
- start repair at `P` after releasing the mutation locks.

There are two relevant interleaving:

**Repair wins the locks first.** The old repair owns `P` and `C`, completes its local iteration, and releases both. The
delete waits, then revalidates the extreme path and commits. The old repair may have selected an ancestor, may be
retrying `C`, or (when the one-child candidate's child is an invalid rotation input) may have selected a node in the
surviving child subtree. The delete must not assume which case occurred: it revalidates the current path under its
locks. If the old cursor is the candidate `C` and the delete later retires it, the delete's own repair at `P` takes
over; if the cursor is in the surviving subtree, it remains live and its parent-link validation/retry follows the
transplanted root's new parent. Both runs serialize through the existing node locks.

**Delete wins the locks first.** The old repair waits for `P`/`C`, or has observed `C.parent == P` but has not yet
acquired them. The delete replaces the edge, sets `C.parent = null`, and releases. If the old cursor was `C`, its
reciprocal-link validation fails; it retries, then sees the null parent and terminates instead of spinning on a stale
parent relation. The deleting operation repairs from `P`, which is exactly the live node whose child edge changed. That
run recomputes `P` from the surviving child (the transplanted child, if any) and continues upward as needed. If the old
cursor was the transplanted child or deeper in that subtree, it was not retired; at most its root's parent changed, so
its relation check retries against the new parent.

The old cursor's local obligation is no longer meaningful after that cursor is removed from the live tree. Any
surviving-tree consequence is represented at `P` by the unlink itself. The repair started at `P` is therefore the
correct handoff point.

This also explains why the `changed == false` initial state in `rebalanceRepairWithWriteLocksImpl` matters: if `P` is
already consistent and unchanged, the run cannot take the outer early exit at its seed. It continues upward until it has
either encountered and repaired an actual change or reached the sentinel. If `P` or a higher ancestor changes, the
normal `changed` / `ascended` / `deferred` conditions govern the later early exit.

## 3. Lock and mutation requirements

Use the existing non-reentrant stable ownership protocol and parent-before-child order. A correctness-first lock set for
a node-level operation is:

```text
receiver's parent
    -> receiver
        -> nodes along the chosen extreme path, top-down
            -> candidate
                -> candidate's sole replacement child, if present
```

After acquiring each next node, revalidate the parent/child edge and that the path still leads to the requested extreme
candidate. The exact path can be refined during implementation, but do not acquire a descendant first and then an
ancestor.

At commit:

- the former parent owns the child-pointer edge and is marked odd only around the unlink/replacement write (I2);
- the candidate is stably owned while its parent is cleared;
- if its child pointer is cleared as part of fully detaching the candidate, mark the candidate around that child-pointer
  write too;
- a transplanted child is stably owned while its `parent` is changed;
- `parent` field writes themselves do not require I2 marking;
- release all mutation locks before invoking repair, because structure ownership is non-reentrant;
- invoke the existing repair loop at the candidate's former parent even when its stored height is numerically unchanged.

For the mirror operation, swap left/right throughout.

## 4. Scope boundaries and remaining validation

This conclusion applies only to removing the smallest/largest strict descendant, whose candidate has at most one child.
It does not settle:

- arbitrary-key deletion with a two-child candidate and successor/predecessor transplant;
- the post-retirement behavior of every optimistic traversal/recovery anchor;
- direct recursive `Node.find` or live iterators during deletion;
- API behavior for a detached receiver or sentinel;
- full linearizability claims without deterministic interleaving tests.

The existing optimistic search validates structure versions and reciprocal parent/child links. The delete implementation
must preserve I2 and clear the retired candidate's parent relation; Task 4.3 still needs to verify traversal behavior
against the actual code. Do not repurpose `downRotationGeneration` as a generic deletion counter without a separate
design decision.

## 5. Required deterministic interleaving test

Add a test in which one delete has a repair cursor at node `C`, then a second extreme-descendant delete removes `C` as
its own extreme candidate (with `C` a leaf or with one replacement child). Force both possible lock winners:

- old repair owns the parent/cursor first, so delete waits and revalidates;
- delete owns parent/cursor first, detaches `C`, and starts repair at `C`'s former parent before the old repair resumes.

Assert that both operations terminate, the second repair takes responsibility at the former parent, parent/child links
are reciprocal, stored heights and AVL balance are valid after quiescence, no structure lock leaks, and all structure
versions are even. Use an existing deterministic hook or add the smallest narrowly scoped test hook needed. Do not use
sleeps as the scheduling mechanism.

Run only after the owner approves the desired test scope, as required by `../../../../AGENTS.md`.

## 6. Status and recommended next task

**Status: DESIGN-LEVEL AUDIT COMPLETE for extreme-descendant deletion.** No A/B/C strategy is needed for this scope. The
previous BLOCKED conclusion is superseded by the responsibility-handoff argument above.

Next: implement the smallest-descendant mutation using the specified parent/candidate/replacement-child ownership and
`parent = null` retirement marker; connect it to shared repair at the former parent; then add the deterministic
cursor-retirement interleaving test before claiming the concurrency contract.

No Java source changed. No compile or tests were run.
