# KI011: Possible lost update when a found node is concurrently deleted

Status: **Unconfirmed suspected correctness defect**. No deterministic reproduction or validated fix yet.
Recorded: 2026-12-11.
Area: `avl`, optimistic insert/update and arbitrary-key deletion.

## Observation and hypothesis

A source-level review raised a possible interleaving in which an insert-or-update operation finds an existing node for
key `K`, then a concurrent deletion physically detaches that node before the first operation writes its new value. If
the first operation subsequently updates the detached object and returns successfully, its update may be lost from the
live tree.

This is **not** an observed failing test. The interleaving must be checked against the current `AvlTree.java`, including
its actual validation, locking, retry and `updateValue` paths, before it can be called a defect.

## Candidate interleaving to verify

1. Thread A invokes `insertOrUpdate(K, newValue)` (or the corresponding insert/replace API) and locates the live node
   `N` for `K`.
2. A pauses after the matching-node lookup but before committing the value update.
3. Thread B executes `delete(K)`, removes `N` from the tree and returns the original detached node.
4. A resumes, writes `newValue` to `N` and returns without reinserting `K`.
5. The tree no longer contains `K`, so the completed update may have been lost.

**Unverified prerequisites:** the code must permit B to detach N while A is between lookup and update; A must not
revalidate live membership or otherwise synchronize the update; and the API must require insert-or-update to make K
present at completion in this schedule. A simple real-time ordering argument alone is not enough to establish a
linearizability violation: overlapping operations may be ordered in either direction, subject to their actual return
values and contract.

## Expected contract and possible violation

Determine the documented semantics of insert/update and delete, including whether update is permitted to succeed on a
node concurrently removed. Identify candidate linearization points and check whether *all* observable return values and
final membership can be explained by a legal sequential history.

A detached node's value changing after deletion is not, by itself, proof of a violation. The decisive evidence is a
concrete history that cannot be linearized under the public API contract.

## Reproduction plan

- Use a deterministic test-only pause between finding the matching node and updating it; do not rely on sleeps.
- Run the competing `delete(K)` to completion while the first operation is paused.
- Record node identity, values, operation return results, parent/child detachment, and final membership.
- Test both operation orderings where reachable; verify linearizability rather than assuming a specific ordering.
- Preserve existing KI010 successor/predecessor false-negative and duplicate-insert regressions.

## Scope and follow-up

Track this independently of KI010's deep successor/predecessor transplantation fix. Do not modify production code solely
on this hypothesis. If reproduced, document the precise code path, interleaving, violated API contract and repair plan
in a timestamped annotation (KI documents are historical log entries under `CONTRIBUTING.md`).

Related investigation: `feature/017-protocol-investigation` and the subsequent `feature/016-delete-any-node`
implementation of delayed extraction-spine invalidation.
