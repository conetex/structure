# Agent prompt — Task 3.3: stale insert across the successor key-range boundary

Read `../../../../../../AGENTS.md`, `CONTRIBUTING.md`, `FOLLOWUP.md`, and `DESIGN-REVIEW.md` first.

## Goal

Add a deterministic regression test for an insert racing with deletion of a two-child target.

Fixture requirements:
- target key `T` has both children;
- successor `S` is a deep minimum in `T.right` (not the direct right child);
- there is at least one node above S on the successor's former left spine;
- choose insert key `q` with `T.key < q < S.key`.

## Interleaving

1. Start `insertOrReplace(q, ...)` on another thread.
2. Use a blocking comparable / existing test hook to pause after search has descended into a
   sufficiently deep node on the successor's former left spine. Ensure the captured current node
   and direct expected parent are not merely the target itself.
3. Delete T on the main test thread and allow it to complete the successor transplant and repair.
4. Resume the insert.
5. Assert that insert completes without deadlock and that the resulting tree is a valid BST/AVL.
6. Assert by node identity / structural location that q belongs in S.left (the old target-left
   range), not in S.right (the old target-right range).

The test should fail if an old search snapshot can publish under an unchanged deep local edge
without noticing that the lower key bound changed from T.key to S.key.

Use latches, not sleeps. Bound all waits and executor termination. Do not modify production code in
this task. Do not execute tests without owner-approved scope. Run a compile check for source test
changes.

Report the precise blocked comparison/path node, the intended route before and after the
transplant, and the expected assertion that proves the insertion went to the correct side.
