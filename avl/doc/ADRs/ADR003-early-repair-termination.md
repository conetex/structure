# ADR: Terminate insert repair at the first unchanged ancestor

- **Status:** Accepted
- **Date:** 2026-12-01
- **Scope:** `AvlTree` repair loop (`rebalanceRepairWithWriteLocksImpl`, `LocalRepairResult`, publication entry)
- **Branch context:** `010b-tryout-optimize`; documents in `../branches/archive/011-optimize`

## Context

After a failed early-exit experiment ([KI003](../KIs/solved/KI003-local-stability-is-not-repair-termination-proof.md)),
repair ascended unconditionally to the root once it reached a consistent node. Phase-0 measurement per created node:

- about 6 repair iterations;
- 17.8 % of the runs reached a consistent node and continued to the root, and these runs accounted for about 46 % of all
  iterations;
- the seed iteration at the fresh leaf accounted for about 14 %.

Analysis showed that the failed experiment lost obligations through five leaks (L1–L5). The unconditional ascent masked
them.

## Decision

1. **Close the leaks in the code.**
    - L1: a publication starts repair whenever the target height changes.
    - L2: a descent leaves `current.height` stale.
2. **Stop a run only under run conditions.** A run stops at a consistent, unchanged node only if:
    - the run has already changed something;
    - the previous iteration ascended to this node;
    - no obligation was deferred.

   Deferring an obligation restores the former behaviour for the rest of the run: continue to the root. An obligation is
   deferred by a descent to an invalid rotation input, or by a rotation followed by a retry of `current`.
3. **Track the conditions with three local booleans** in the loop. `LocalRepairResult` reports `consistentUnchanged` and
   `obligationDeferred`. No obligation stack is introduced.
4. **Start a publication repair at the publication target**, not at the fresh leaf. The leaf is trivially consistent,
   and the target is still owned by the inserting thread.
5. **Keep a test switch:** `earlyRepairExitAllowed()` (protected, `true` in production) lets test nodes restore the
   conservative behaviour.

**Correctness basis, invariant I4:** Whoever writes a node's height or child pointers checks that node's parent under
lock or continues there.

## Rejected alternatives

- **Explicit obligation stack:** Open obligations of a run always lie on the cursor's ancestor path, which the parent
  links already represent. Deferral is rare: 3–7 descents per 4 M inserts, and no rotation-plus-retry was observed.
- **Recursion:** A hidden stack without correctness gain; locks are released after every iteration anyway.
- **Critical-segment locking (Knuth's node S, "Option B"):** Would guarantee at most one rotation per insert by
  construction, but needs a new locking protocol. The measurement showed no rotation problem: 0.465 rotations per
  created node, the sequential level.
- **Local stop predicates alone:** the failed experiment (KI003).

## Consequences

**Positive:**

- Benchmark O3 against O1: `single-create` +22.8 % (CI 21.9–23.8 %), `parallel-create` +28.2 % (CI 25.7–30.6 %).
- Starting at the target brought no additional measurable effect.
- `sequentialInsertsUseAtMostOneRotationPerRepair` confirms at most one rotation per run sequentially.

**Negative:**

- Repair no longer heals trees broken before any publication
  ([KI006](../KIs/KI006-early-exit-repair-does-not-heal-pre-broken-trees.md)). Such tests use the conservative mode.
- Every new path that writes heights or child pointers must keep I4.
- The argument assumes insert-only operation; deletion needs its own
  ([KI005](../KIs/solved/KI005-concurrent-deletion-is-incomplete.md)).

<!-- BEGIN 015-delete-extreme-descendants annotation — 2026-12-06 01:01 CET -->

## Follow-up validation from 015-delete-extreme-descendants (2026-12-06 01:01 CET)

This annotation records a later, deliberately bounded extension of applicability. The original ADR above remains the
historical decision for insert repair; its benchmark observations and insert-specific tests are not reinterpreted as
deletion evidence.

For `Node.deleteSmallestDescendant()` and `Node.deleteLargestDescendant()`, branch 015-delete-extreme-descendants
established that the existing repair loop can also process the decreasing-height obligation created by an
extreme-descendant unlink. This is possible because the repair predicates do not encode a height-change direction: a
changed recomputed height detects both increase and decrease, while a node whose height is unchanged but whose balance
is invalid still enters rebalance.

The run-level early exit remains exactly the conditional rule recorded in this ADR: a prior change, an upward arrival at
the current node, no deferred obligation, and a `consistentUnchanged` result (equal recomputed/stored height **and**
valid balance). There is no unconditional stop after the first rotation. Deletion-shaped tests demonstrate that two
rotations at different ancestor levels can occur in one repair invocation.

The deletion-specific I2/I4 mutation and responsibility-transfer requirements are documented
in [ADR-004](ADR004-extreme-descendant-deletion-shares-repair.md). The conclusion is restricted to the implemented
extreme-descendant splice, whose candidate has at most one inward replacement child. It does not extend this ADR to
arbitrary-key or two-child deletion. The project owner reported all existing and new tests green on 2026-12-06; this is
validation of the implemented scope and exercised schedules, not an exhaustive concurrency proof.
<!-- END 015-delete-extreme-descendants annotation -->
