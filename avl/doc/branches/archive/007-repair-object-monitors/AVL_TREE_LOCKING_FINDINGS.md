# `AvlTree` locking findings

## Status

Final Option A findings after rolling back the failed lexical repair-ownership Stage 3. Final source hash pending upload
of the committed post-cleanup Java file.

## Findings

1. **Value and structure domains should remain independent.** The split materially improved `parallel-update`; value
   callbacks remain exactly-once and may overlap structural work.

2. **Using the node as structure coordination monitor compensates representation cost.** It removes the separate
   structure-lock object while retaining a separate value monitor.

3. **Repair admission monitors are operationally significant.** Removing `synchronized(parent/current)` harmed
   `parallel-create`; they shape contention before the explicit wait/notify protocol.

4. **Admission is not ownership.** Intrinsic monitor entry does not detect an explicit writer whose `writeOwnerThread`
   ownership survives monitor exit.

5. **`lockStructureStable()` is required.** The failed Stage 3 experiment removed it and repair then encountered odd
   versions, emitted `structure mutation is already marked`, and stalled.

6. **Monitor-owned marking was preparation for an invalid migration.** `monitorMarkStructureOn/Off()` should not remain
   after choosing Option A. Explicit-owner `lockedMarkStructureOn/Off()` is the accepted contract.

7. **Stage 1 extraction remains useful.** Isolating parent/current monitor scopes improved readability and exposed the
   invalid ownership assumption without changing behavior.

8. **`writeOwnerThread` and the node monitor are not duplicate state.** The monitor makes transitions atomic and hosts
   waiters; the field represents ownership across monitor exit.

9. **`notifyAll()` remains required.** The current predicate-loop waiting design has no alternative handoff mechanism.

10. **`lockedMarkStructureOff()` is a meaningful phase boundary.** It ends optimistic invalidation before continuation
    analysis while stable ownership remains held.

11. **Version parity is the single marking state.** The previous boolean marking flag was correctly removed.

12. **Dynamic descendant locks remain necessary.** Rotation lock sets are discovered at runtime and span helper
    boundaries.

13. **Deletion remains outside the argument.** Future deletion must define overlap with value updates and node
    retirement.

## Failed experiment retained as evidence

The Stage 3 hybrid attempted:

```text
repair parent/current: lexical monitor ownership only
insert/descendants: explicit non-lexical ownership
```

This is invalid because explicit ownership can remain active while the intrinsic monitor is free. The failure is a
protocol result, not merely a code defect.

## Cleanup conclusion

The insert-path lock-cleanup phase is complete. Retain:

- outer repair monitors;
- explicit stable and structural ownership;
- owner state and wait/notify;
- parity marking;
- dynamic descendant locking;
- independent value locking.

Further work should be selected from benchmark evidence, not from unproven assumptions of lock redundancy.
