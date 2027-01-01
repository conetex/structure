# KI006: early-exit repair does not heal pre-broken trees

**Status:** Accepted constraint since branch 011 (`c4e88bb`).

**Symptom:** A test builds a tree whose stored heights already violate AVL balance before any publication, or
deliberately damages the tree while it runs. It expects an ordinary insert repair to heal the damage on the way. Since
early termination, the repair stops at the first unchanged ancestor. The pre-existing imbalance above it remains, and
heal loops can report `AVL repair did not converge`.

**Wrong intuition:** Repair is a general healer that walks to the root.

**Cause:** A run discharges the obligations it carries (invariant I4) and stops. Foreign damage that no writer reported
is not part of the production contract: without deletion and without `skipRepair`, a production tree is never broken
before a publication.

**Rule:**

- Tests with pre-broken start trees or deliberate damage must call
  `InstrumentedAvlTreeSupport.setConservativeRepair(true)` and reset it afterwards. This restores the unconditional
  ascent through the protected hook `earlyRepairExitAllowed()`.
- Only use it when the start tree contains a node with stored balance |b| ≥ 2 before any publication, or when damage is
  injected deliberately.

Current users:

- `AvlTreeConcurrencyInsertWithRotationStressTest` (unbalance threads)
- `repairContinuesCorrectlyAfterForeignLeftRotationChangesAncestorPath`
- `repairContinuesCorrectlyAfterForeignRotationChangesAncestorPath`
- `secondInsertRepairsAndRotatesAbovePausedFirstInsert`

`AvlTreeConcurrencyRotationAnalyseTest` (not part of the default suite) heals `skipRepair` trees but does not use the
switch yet.

**References:** [ADR-early-repair-termination.md](../ADRs/ADR003-early-repair-termination.md), [KI003](solved/KI003-local-stability-is-not-repair-termination-proof.md).
