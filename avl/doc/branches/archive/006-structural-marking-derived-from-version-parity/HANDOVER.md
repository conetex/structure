# Handover: structural marking derived from version parity

## Status

The cleanup is implemented, tested, and committed.

- Source: `../../../../src/main/java/org/conetex`
- Source SHA-256: `63f993145f2f2fd71433f2ba9f322480b63ad86741e0887c5ad6f682c0e077fa`
- Change type: state-model simplification, not a new locking algorithm
- Verification: `mvn test` passed

## Change

The per-node boolean `writeLockMarksStructure` was removed. `structureVersion` parity is now the single source of truth for whether structure ownership is currently marked as a topology mutation:

```text
even structureVersion = stable or unowned
odd structureVersion  = structurally marked mutation window
```

Transitions remain:

```text
lockStructureStable()        UNOWNED → STABLE_EXCLUSIVE, version unchanged
lockStructureWrite()         UNOWNED → STRUCTURAL_MUTATION, version even → odd
lockedMarkStructureOn()      STABLE_EXCLUSIVE → STRUCTURAL_MUTATION, even → odd
lockedMarkStructureOff()     STRUCTURAL_MUTATION → STABLE_EXCLUSIVE, odd → even
unlockStructure()            owner → UNOWNED; odd is restored to even if necessary
```

The patch also simplified acquisition code made unreachable by the earlier move to non-reentrant structure ownership and retained fail-fast validation for invalid mark-on/off transitions.

## Preserved behavior

The change does not alter:

- structure-lock acquisition order or scope;
- repair admission monitors;
- stable versus structurally marked ownership phases;
- version increment points;
- optimistic traversal validation;
- value locking;
- rotation-neighborhood locking;
- wait/notify behavior.

## Why the simplification is safe

The removed boolean duplicated information already encoded by parity. Maintaining both representations allowed a theoretical divergent state such as odd version plus false flag. Using only parity removes that possibility.

`lockedMarkStructureOff()` remains necessary. Repair deliberately ends the odd mutation window while retaining stable exclusive ownership for post-rebalance continuation analysis. Removing mark-off would either lengthen optimistic-insert invalidation or require a new optimistic protocol inside repair.

## Cleanup conclusions

The lock-cleanup review is now complete:

- `writeLockMarksStructure`: removed as duplicate state;
- `writeOwnerThread`: retained as logical ownership across split acquire/release calls;
- `nodeStructureLock`: retained for atomic owner transitions and the waiter set;
- `notifyAll()`: retained because current waiters depend on explicit wakeup and predicate recheck;
- `lockedMarkStructureOff()`: retained as a meaningful mutation-to-stable phase boundary;
- repair object monitors: retained because benchmark evidence showed beneficial admission control;
- `structureVersion` and `downRotationGeneration`: retained for optimistic traversal and recovery validation.

## Documentation

The following documents are aligned with the committed parity-based model:

- `../../../locking-protocol.md`
- `../../../locking-at-insert-path.md`
- `locking-interleavings.puml`

`../../../locking-protocol.md` explicitly records parity as the only marking state. The insert-path and PlantUML documents already represented the even/odd transitions correctly and required no semantic rewrite.

## Next work

Resume the optimization track in `FOLLOWUP.md`. The leading candidate is to preserve independent value/structure synchronization while replacing the eager per-node `nodeValueLock` object with a representation that recovers create throughput, initially a tree-owned striped value-lock array.
