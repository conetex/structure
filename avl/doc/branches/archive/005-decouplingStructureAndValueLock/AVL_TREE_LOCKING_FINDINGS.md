# `AvlTree` concurrency findings

## Source pin

`AvlTree2mfr2.java`, SHA-256 `16e40218f315a611701d042cd7cff63de5e787eadd7dc5fab03f73161c6dbabd`, analyzed 2026-11-26.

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

8. **Structural marking is now fail-fast.** Mark-on/off validate owner and current state, protecting parity from
   accidental double marking or unowned transitions.

9. **Interruption is deferred.** Structure acquisition completes before restoring interrupt status; it is not
   cancellation-aware.

10. **Deletion is outside the argument.** A future delete must define how value update overlaps retirement/removal of a
    node identity.

## Benchmark expectations for this draft

- `parallel-update`: primary positive candidate from independent value serialization.
- `parallel-create`: should be near neutral; regression may indicate node-footprint or structural-lock effects.
- `single-create`: control for structural simplification and node footprint.

The running benchmark is a coarse validation because non-reentrant structural cleanup and value-domain separation are
combined in one draft.
