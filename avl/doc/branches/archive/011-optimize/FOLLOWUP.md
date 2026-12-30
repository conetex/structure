# Follow-up after 011-optimize

> Next steps for the project, grouped by priority. See [`HANDOFF.md`](HANDOFF.md) for the merge handoff.

## 1. Measurement and verification (soon)

1. **Run an end-to-end benchmark** comparing `86032bb` with `main` after the merge, with duplicate entries.
    - So far, only pairwise comparisons are available; the overall gain is estimated (O3: +23–28%).
   ```powershell
   .\benchmark-commits\run.ps1 -Commits 86032bb,main,86032bb,main `
       -Scenarios .\benchmark-commits\scenarios\single-create.properties,.\benchmark-commits\scenarios\parallel-create.properties,.\benchmark-commits\scenarios\parallel-replace.properties,.\benchmark-commits\scenarios\parallel-atomic-update.properties
   ```
    - Follow the project convention: substitute the full commit hash for `main`.
2. **Collect Phase 0 metrics again on the new revision.** Port the instrumentation from `analysis/010b-phase0-metrics`
   to a temporary branch. Expected results:
    - around 3 repair iterations instead of 6 per created node;
    - lock-only bumps close to 0%;
    - fewer rejected odd-version anchors.

   This quantifies whether the goals were met instead of inferring it from throughput alone.
3. **Run the full `mvn test` suite on `main`** after the merge.

## 2. Repair path

1. **Cost per iteration** is now the biggest remaining opportunity. Each iteration acquires 2 monitors and 2 stable
   locks; the marked path takes up to 6 additional locks. Ideas, each requiring its own I4 analysis:
    - combine the monitor and ownership mechanisms;
    - reduce the cost of the fast path.
2. **Reevaluate the outer `synchronized` blocks.** They were a measured workaround for the expensive `wait`/`notifyAll`
   path. With V2 (shorter windows) and O3 (fewer iterations), measure again to see whether they are still needed. The
   long-term goal is documented in `locking-protocol.md`.
3. **KI007:**
    - make parent acquisition in `repairLocalIterationWithParentMonitor` unconditional so reentrancy fails fast and does
      not release ownership held by another scope;
    - document the ValueFactory contract in Javadoc: short-running, nonblocking, and no access to the same tree.
4. **Evaluate O4 and O5 from `optimize.md`** (not implemented):
    - O4: after a rotation, check only P under lock and remove the unlocked checks of C and L;
    - O5: correct heights without child locks.
5. **Replace production diagnostics:** Replace `System.err.println` calls ("not locked", "this does not happen", "this
   can not happen …") with assertions or exceptions (open since branch 002).

## 3. Traversal and versions

1. **Phase 2 (T1–T4)** is deferred:
    - T1/T2: validate using `downRotationGeneration` instead of the parent's version and the edge;
    - T3: check `cmp == 0` first;
    - T4: wait for odd-version anchors rather than discarding them; use `rootSentinel` as an always-valid anchor.

   Phase 0 indicated no throughput gain, but this would substantially simplify `insertOptimistically` by eliminating
   `expectedParent`, `expectedParentVersion`, and `expectedLeft`. First decide whether to add deletion (KI005), because
   T3 assumes an insert-only tree.
2. **Rename** `downRotationGeneration` to something like `rangeShrinkGeneration`: the heavy child of a double rotation
   does not move down, but its range shrinks.
3. **`lockStructureWrite()`** no longer has production callers. Remove it from the public API or move it to test support
   (`RotationStressTreeSupport` uses it).

## 4. Tests

1. **Rewrite tests with already-broken starting trees** (KI006) to use valid initial trees with pending changes, or
   explicitly keep the healing contract as a test mode.
2. **`AvlTreeConcurrencyRotationAnalyseTest`** (not in the standard suite) heals `skipRepair` trees but does not yet use
   conservative mode.
3. **Deterministic tests for gaps L3–L5:** Existing tests cover L1, L2, early exit, and the rotation count.
4. **Hook signatures** still contain `incomingRepairDirection` (reconstructed only on the test side): clean them up. Use
   the `HookObserver` pattern from the KI001 notes for hook timeouts.

## 5. Features and architecture

1. **Deletion (KI005)** needs:
    - its own termination argument (heights decrease and one operation may need multiple rotations);
    - a "removed" state;
    - a fresh review of I2 and I4.
2. **Option B** (Knuth's critical segment, at most one rotation by construction): only as a research prototype
   (`AvlTree2mfr3`), if deletion or new measurements warrant it.
3. **`rootSentinel` → `RootAnchor`** (see the ADR "Centralize AVL validation …", status Proposed).
4. **Finalize or update the validation ADR** (status Proposed).

## 6. Benchmarks

1. **KI004:** Investigate the causes of the different `parallel-create` regimes. Small effects (< 5%) were consistently
   inconclusive in 011.
2. **Calibrate `parallel-atomic-update`** (not yet calibrated).
3. **Measure the gap to `ConcurrentSkipListMap` again.** The original project goal was to narrow that gap for workloads
   with mostly new keys.

## 7. Cleanup

1. **Branches** after the merge:
    - delete `010-get-synchronized-again` and `010b-tryout-optimize`;
    - keep `analysis/010b-phase0-metrics` as a reference or archive it as a patch;
    - review `noReadLocksDrefactor3b-KI001-fixCoSol61`.
2. **Resolve unrelated index entries** for `skills/*.zip` (status `AD`).
3. **`session_handoff.md`** contains the working rules, paths, and opening prompt for the implementation session. It is
   historical and no longer authoritative; use `HANDOFF.md` and this document instead.
