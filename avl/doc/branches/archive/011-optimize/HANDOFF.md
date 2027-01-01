# Handoff: Merge `010b-tryout-optimize` into `main` (011-optimize)

> Branch working documents: [`optimize.md`](optimize.md) (plan), [`optimize-docu.md`](optimize-docu.md) (analysis of the
> existing implementation), [`phase0-baseline.md`](phase0-baseline.md) (measurements), and [
`session_handoff.md`](session_handoff.md) (implementation instructions and results). Open items: [
`FOLLOWUP.md`](FOLLOWUP.md).

## 1. Merge

- **Source and target:** The source is `010b-tryout-optimize`, the target is `main`, and the merge base is `1719c77`.
    - `main` has not moved since then, and the project history is linear.
    - Use a fast-forward merge: `git switch main` and `git merge --ff-only 010b-tryout-optimize`.
- **Also includes `86032bb`** (branch `010-get-synchronized-again`): 17 `synchronized` blocks around descendant locks on
  the repair path. The benchmark is under [`../010-get-synchronized-again`](../010-get-synchronized-again/HANDOFF.md).
- **Do not merge:** `analysis/010b-phase0-metrics` (Phase 0 counter instrumentation).
- **Unrelated index entries:** The index contains entries that must not be committed (`skills/*.zip`, status `AD`). They
  do not affect the merge.

## 2. Changes included in the merge

### Production (`AvlTree2mfr2.java`)

| Commit               | ID  | Change                                                                                                                                                                                                                    |
|----------------------|-----|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `4782200`            | O1  | Closed gaps L1/L2: repair starts whenever the publication target's height changes, including on second-child publication. During descent, `current.height` is intentionally left stale.                                   |
| `c4e88bb`            | O3  | Repair exits early at the first consistent, unchanged ancestor when `changed ∧ ascended ∧ ¬deferred`. `LocalRepairResult` gains `consistentUnchanged` and `obligationDeferred`; adds the `earlyRepairExitAllowed()` hook. |
| `0479b74`            | O2b | Publication repair starts at the publication target instead of the new leaf.                                                                                                                                              |
| `ba6896d`            | V1  | Publication uses ownership that does not change the version. The ValueFactory runs outside the odd-version window; only the child-pointer write is marked.                                                                |
| `d806fa0`            | V2  | The repair lock set does not change versions (`lockStructureStable`); only rotation nodes are marked, immediately around `rotate*Locked`.                                                                                 |
| `a13c4ad`            | V3  | Parent and current are marked only in the rotation branches. Height correction and descent no longer mark them.                                                                                                           |
| `8c9e255`, `675a9d1` | –   | Documents invariant I2 and adds `isStructureMarkedByCurrentThread()`. Test nodes check marking before every rotation and publication.                                                                                     |
| `47d6413`, `2eb2d05` | –   | Wording: “structure-owned” and exception text.                                                                                                                                                                            |

API changes:

- Added `public Node.isStructureMarkedByCurrentThread()`.
- Added `protected Node.earlyRepairExitAllowed()`.
- `LocalRepairResult` (a protected record) has two additional components.
- `lockStructureWrite()` no longer has production callers; only test support uses it.

### Tests

- **`AvlTreeConcurrentInsertRotationInterleavingTest`**, new tests:
    - `secondChildPublicationWithRaisedSiblingHeightStartsRepair`
    - `descentLeavesStaleCurrentHeightForRevisit`
    - `repairStopsAtAbsorbingParentOfTarget`
    - `sequentialInsertsUseAtMostOneRotationPerRepair`
    - `valueFactoryDoesNotBlockTraversalThroughTarget`
- **`InstrumentedAvlTreeSupport`:**
    - Adds the `setConservativeRepair(boolean)` switch.
    - `TestNode` and `TestRootSentinel` override `earlyRepairExitAllowed()` and check I2.
    - Height behavior in `skipRepair` mode is unchanged.
- **Conservative mode** ([KI006](../../../KIs/KI006-early-exit-repair-does-not-heal-pre-broken-trees.md)): used by three
  interleaving tests with deliberately broken starting trees and by `AvlTreeConcurrencyInsertWithRotationStressTest`.

### Documentation

- **`../../../architecture`:** `architecture.md`, `locking-at-insert-path.md`, `locking-protocol.md`,
  `optimistic-traversal.md`, `repair-convergence.md`, `value-semantics.md`, and `locking-interleaving.puml` now describe
  I2, I4, the conditions tracked during a repair run, and the start at the publication target. `tree-structure.md` was
  already up to date.
- **`../../../KIs`:**
    - [KI003](../../../KIs/solved/KI003-local-stability-is-not-repair-termination-proof.md) was resolved and moved to
      `solved/`.
    - Added [KI006](../../../KIs/KI006-early-exit-repair-does-not-heal-pre-broken-trees.md) (repair does not heal
      already-broken trees) and [KI007](../../../KIs/KI007-value-factory-runs-under-structure-ownership.md)
      (ValueFactory runs under structure ownership).
    - Added notes to KI001, KI004, and KI005.
- **`../../../ADRs`:** Added [ADR-early-repair-termination](../../../ADRs/ADR003-early-repair-termination.md)
  and [ADR-structural-marking-only-for-pointer-writes](../../../ADRs/ADR002-structural-marking-only-for-pointer-writes.md).
- **This folder:** Working documents and six benchmark runs (`20261201-*`).

## 3. Verification

- **Merge gate at the branch tip (2026-12-01):** `AvlTreeConcurrentInsertRotationInterleavingTest` and
  `AvlTreeConcurrencyInsertTest` passed, 52/52.
- **Earlier runs:** `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3` passed 100 times after V1, V2, V3, and on
  `675a9d1`. The user ran the full `mvn test` suite successfully on `675a9d1`. Only comments, exception text, and
  documentation changed afterward.

**Benchmarks** (paired; minimum relevant effect 5%):

| Run               | Comparison       | `single-create`           | `parallel-create`         | Assessment                                 |
|-------------------|------------------|---------------------------|---------------------------|--------------------------------------------|
| `20261201-213556` | O1 vs. `6d41390` | +0.2% / +1.7%             | +0.4% / +2.3%             | neutral                                    |
| `20261201-121818` | O3 vs. O1        | **+22.8%** (CI 21.9–23.8) | **+28.2%** (CI 25.7–30.6) | significant                                |
| `20261201-131824` | O2b vs. O1       | +32.8% (noisy)            | +29.3% (noisy)            | no demonstrated additional benefit over O3 |
| `20261201-144527` | V1 vs. O2b       | +0.1% / −2.1%             | −1.1% / −0.3%             | equivalent                                 |
| `20261201-171218` | V2 vs. V1        | +0.5% / +0.9%             | −1.3% / −2.5%             | equivalent / inconclusive                  |
| `20261201-201045` | V3 vs. V2        | +5.2% / +3.4%             | +0.4% / +0.2%             | inconclusive / equivalent                  |

- `parallel-replace` and `parallel-atomic-update` remained inconclusive in the O3 run (+3.7% / +3.9%).
- A direct end-to-end comparison of `86032bb` against the branch tip is still missing ([FOLLOWUP](FOLLOWUP.md), item
  1.1).

## 4. Was a stack introduced? No.

- `rebalanceRepairWithWriteLocksImpl` manages the exit condition with four local `boolean` variables: `earlyExit`,
  `changed`, `ascended`, and `deferred` (`AvlTree2mfr2.java`, starting around line 403).
- The class's only `stack` field belongs to the existing `ReverseNodeIterator` (`LinkedListEntry`) and is unrelated to
  repair.
- A run's outstanding obligations are always on the cursor's ancestor path, which the `parent` references already
  represent. A deferred obligation switches the rest of the run to the previous behavior (ascent to the root). This is
  rare: 3–7 descents per 4 million inserts.

## 5. Assessment against the goals

| Goal                                 | Result                                                                                                                                                                                                                                                                                                               | Assessment                                        |
|--------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------|
| 1 Avoid retries from the root        | Phase 0 observed at most 0.02 root restarts per 1,000 inserts, so this was not a material problem. V1–V3 shorten odd-version windows and thus indirectly reduce anchor rejection. Accepting odd-version anchors and using `rootSentinel` as an anchor (T4) were not implemented. No follow-up measurement was taken. | Not a material problem; addressed only indirectly |
| 2 Structure version                  | The version is now odd only when writing child pointers (I2), with test-hook checks. Lock-only bumps, previously 62.8%, are eliminated by design. Throughput was neutral, as predicted.                                                                                                                              | Fully achieved                                    |
| 3 Retries without structural changes | The cause (lock-only bumps) is gone. Validation still uses the parent's version (T1–T3 were not implemented); the volume was already negligible.                                                                                                                                                                     | Largely achieved                                  |
| 4 Exit repair early                  | Repair stops at the first unchanged ancestor and starts at the publication target. Tests confirm at most one rotation per repair for sequential inserts. Under interference, repair conservatively ascends to the root (rare). `single-create` +22.8%, `parallel-create` +28.2%.                                     | Achieved; main gain                               |
| 5 Retries after irrelevant changes   | I2 reduces irrelevant invalidations. The exact key-range rule (using generation instead of the parent's version and edge, T1/T2) was not implemented. Volume is at most 0.0003 per insert.                                                                                                                           | Partial; deliberately deferred                    |

**Overall assessment:**

- **Resolved:** The measurable bottleneck was the length of the repair path. The change improves throughput by about
  23–28% in create workloads. The correctness model is explicit and covered by tests: I2, I4, and the conditions tracked
  during each repair run.
- **Deliberately deferred:** Measurements showed that the insert retry goals (1, 3, 5) were not material problems.
  Changes were made only where they were inexpensive. This was a decision, not an omission.
- **Remaining risks:**
    - Future writers, particularly deletion, must preserve I2 and I4 (KI005).
    - Repair does not heal already-broken trees (KI006).
    - The ValueFactory contract is not documented (KI007).

## 6. Merge procedure

```powershell
git switch main
git merge --ff-only 010b-tryout-optimize
mvn test    # Recommended: run the full suite on main
```

Then work through [`FOLLOWUP.md`](FOLLOWUP.md), starting with the end-to-end benchmark.
