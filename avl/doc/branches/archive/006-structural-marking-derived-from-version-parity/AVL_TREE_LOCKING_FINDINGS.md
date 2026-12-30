# `AvlTree` concurrency findings

## Source pin

`AvlTree2mfr2.java`, SHA-256 `63f993145f2f2fd71433f2ba9f322480b63ad86741e0887c5ad6f682c0e077fa`, analyzed 2026-11-26.

## Current findings

1. **Structure ownership is non-reentrant.** The insert/repair/rotation call graph does not require nested ownership of
   the same node. Nested acquisition is rejected instead of being silently mishandled.

2. **Value and structure synchronization are independent.** Updates of one node serialize with each other but may
   overlap repair/rotation of that node. This relies on stable node identity and the absence of deletion.

3. **Stable structure ownership is exclusive but version-silent.** Repair can inspect and repair height metadata without
   invalidating optimistic traversal, then explicitly promote to a mutation window.

4. **Commit-time validation remains essential.** Optimistic descent does not reserve an edge. Publication is permitted
   only after structurally marked acquisition and repeated validation.

5. **Version and generation checks remain complementary.** Version equality detects structural intervals; downward
   generation prevents stale recovery anchors after rotation.

6. **Repair object monitors are operationally significant.** Removing `synchronized(parent/current)` passed correctness
   tests but caused a strong `parallel-create` regression relative to its direct parent commit. The monitors appear to
   provide beneficial admission control before `nodeStructureLock.wait()`.

7. **The value-lock experiment adds per-node footprint.** Every node now contains and allocates `nodeValueLock`.
   Benchmark interpretation must distinguish update-path gains from possible create/cache costs.

8. **Structural marking uses version parity as its single source of truth.** The former `writeLockMarksStructure` flag
   was removed. Mark-on/off validate owner and parity, preventing duplicate or unowned transitions and eliminating
   flag/version divergence.

9. **Interruption is deferred.** Structure acquisition completes before restoring interrupt status; it is not
   cancellation-aware.

10. **Deletion is outside the argument.** A future delete must define how value update overlaps retirement/removal of a
    node identity.

## Measured performance findings

The adjacent-commit benchmark at `../005-decouplingStructureAndValueLock` compared baseline
`b6b54582ff3898ddaef1c5ae1a3769be1c71a781` with candidate `c95cd454e52948fdaabda2f39bdb993575ce98e7`.

- `parallel-update` improved by approximately 15% in both candidate copies. The value/structure separation is therefore
  retained.
- `parallel-create` regressed by approximately 3.6% to 4.2%. The eager per-node `nodeValueLock` object/reference is the
  leading representation-cost hypothesis.
- `single-create` regressed by approximately 2%, below the configured 5% MRE but directionally consistent.

The algorithmic separation is accepted, while replacement representations for the eager per-node value lock are tracked
in `FOLLOWUP.md`.

## Completed cleanup conclusions

- `writeLockMarksStructure` was removed; parity now represents marking.
- `writeOwnerThread` remains necessary to represent ownership across split acquire/release calls.
- `nodeStructureLock` remains necessary for atomic owner transitions and its waiter set.
- `notifyAll()` remains necessary under the current predicate-loop waiting protocol.
- `lockedMarkStructureOff()` remains necessary to end structural invalidation before stable post-rebalance continuation
  analysis finishes.
- Repair object monitors remain because their removal caused a strong parallel-create regression and exposed their
  admission-control role.

The insert-path lock-cleanup phase is complete. Further work is optimization rather than removal of unidentified dead
locking machinery.
