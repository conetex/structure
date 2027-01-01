# KI003: local stability is not a termination proof

**Status:** Solved in branch 011 (`4782200`, `c4e88bb`). The guardrail remains binding.

`repair-early-exit-on-unchanged-height.patch` caused stale heights and severe residual imbalance. Do not stop based only
on local height, balance, one rotation, or insertion direction; require proof that all involved responsibility was
discharged or transferred.

## Resolution

The failed experiment did not fail because stopping early is impossible. It failed because repair lost obligations: some
paths wrote a height or child pointer without passing the obligation to the node's parent. The unconditional ascent to
the root had masked these leaks.

| Leak | Where the obligation was lost                                                                       | Fix                                                          |
|------|-----------------------------------------------------------------------------------------------------|--------------------------------------------------------------|
| L1   | second-child publication corrected the target height without starting repair                        | repair starts whenever the target height changes (`4782200`) |
| L2   | `rebalanceWithLockedChildren` wrote `current.height` before descending to an invalid rotation input | height is written only on the no-rotation path (`4782200`)   |
| L3   | rotation followed by a retry of `current`: the outer parent stays unchecked                         | run is marked *deferred* (`c4e88bb`)                         |
| L4   | descent to the pivot: the later stop checks only the pivot's parent, not the postponed `current`    | run is marked *deferred* (`c4e88bb`)                         |
| L5   | continuation to the new local root after a rotation                                                 | stop requires *ascended* (`c4e88bb`)                         |

**Termination rule** (`rebalanceRepairWithWriteLocksImpl`): A run stops at a node that is consistent and unchanged only
if all of these hold:

- the run has already changed something;
- the previous iteration ascended to this node;
- no obligation was deferred.

A deferred obligation makes the run continue to the root, as before.

**Invariant I4:** Whoever writes a node's height or child pointers checks that node's parent under lock or continues
there.

**Evidence:**

- New deterministic tests: `secondChildPublicationWithRaisedSiblingHeightStartsRepair`,
  `descentLeavesStaleCurrentHeightForRevisit`, `repairStopsAtAbsorbingParentOfTarget`,
  `sequentialInsertsUseAtMostOneRotationPerRepair`.
- Interleaving and concurrency suites green; `AvlTreeConcurrencyInsertTest` green in two runs.
- Benchmark O3 against O1: `single-create` +22.8 %, `parallel-create` +28.2 %.

**Guardrail (still valid):**

- Local predicates alone still prove nothing. The three run conditions must not be simplified.
- Trees that are broken before any publication are not healed by early-exit repair
  (see [KI006](../KI006-early-exit-repair-does-not-heal-pre-broken-trees.md)).

**References:** [repair-convergence.md](../../architecture/repair-convergence.md), [ADR-early-repair-termination.md](../../ADRs/ADR003-early-repair-termination.md),
`../../branches/archive/011-optimize` (`optimize-docu.md` section 4.5, `session_handoff.md` section 4).
