# Locking along the insert lifecycle

> Start with [`architecture.md`](architecture.md). Repair semantics: [`repair-convergence.md`](repair-convergence.md).
> Constraints: [`../KIs/known-issues.md`](../KIs/known-issues.md).

## Status

Accepted Option A model, updated for branch 011:

- Publication and the repair lock set use version-silent stable ownership.
- Structural marking is limited to child-pointer writes (invariant
  I2, [ADR](../ADRs/ADR002-structural-marking-only-for-pointer-writes.md)).
- Repair terminates at the first unchanged ancestor ([ADR](../ADRs/ADR003-early-repair-termination.md)).

## Lifecycle

```text
optimistic descent
├─ existing key
│  └─ nodeValueLock → exactly-once update → release
└─ empty edge
   ├─ lockStructureStable(target)            version stays even
   ├─ commit-time validation                 version unchanged, relation, empty edge
   ├─ ValueFactory.create()                  exactly once, under stable ownership
   ├─ mark on → publish child → mark off     only odd window of the insert
   └─ if target height changed: repair from the target
      ├─ release target, start at target
      ├─ synchronized(parent/current)        performance workaround
      ├─ lockStructureStable(parent/current)
      ├─ lockStructureStable(children, grandchildren, pivot children)
      ├─ validate rotation inputs; descend if invalid
      ├─ rotation only: mark P, C, H (+pivot) → rotate → mark off
      ├─ height correction without marking
      └─ continuation analysis (early stop), release
```

## Optimistic descent

Traversal owns no lock. Stable even versions, bidirectional relations, and range-shrink generations validate
observations. Interference causes local recovery or root restart. Measured retry rates are negligible (≤ 0.0003
parent/edge retries per insert; `../branches/archive/011-optimize`).

## Existing-key update

Updates serialize through `nodeValueLock` only. They may overlap structural repair/rotation because topology changes
preserve node identity and do not access value.

## Publication

1. The target acquires `lockStructureStable()`. This establishes explicit non-lexical ownership but leaves
   `structureVersion` even.
2. Insert validates that the version is unchanged, and checks the relation, the parent, and the empty edge again.
3. The value factory runs once under this ownership.
4. Only the child-pointer write is enclosed in `lockedMarkStructureOn()` / `lockedMarkStructureOff()`.

Consequences:

- A failed validation releases ownership without changing the version.
- Traversals through the target are not invalidated while the factory runs.
- Repairs and publications that need the target still wait
  ([KI007](../KIs/KI007-value-factory-runs-under-structure-ownership.md)).

## Repair admission versus ownership

Repair enters lexical scopes:

```java
synchronized (parent) {
    parent.lockStructureStable();
    synchronized (current) {
        current.lockStructureStable();
        ...
    }
}
```

The two layers are not interchangeable:

- the intrinsic monitors are a measured performance workaround: they reduce how often contenders reach the expensive
  wait path;
- explicit stable ownership waits for and excludes structural owners whose ownership survives monitor exit.

The failed Stage 3 experiment removed stable ownership and showed why the bridge is required: monitor entry can succeed
while another thread still owns an odd-version structural interval.

## Rebalance and rotation

1. Repair acquires the required descendants with `lockStructureStable()`: children, the heavy child's children, and for
   a double rotation the pivot's children.
2. It validates the rotation inputs under these locks.
3. Only if a rotation is executed does it mark the nodes whose child pointers change: parent, current, heavy child, and
   for a double rotation the pivot. The marks wrap exactly the `rotate*Locked` call.
4. A height correction and a descent to an invalid rotation input leave all versions unchanged.

Parent/current remain stable-owned while repair calculates continuation, including the early-stop decision. This allows
optimistic traversal to continue without exposing continuation analysis to structural writers.

## Ownership map

| Work                      | Mechanism                                                        |
|---------------------------|------------------------------------------------------------------|
| Value update              | `nodeValueLock`                                                  |
| Repair contention damping | `synchronized(parent/current/descendants)`                       |
| Stable repair view        | `lockStructureStable()`                                          |
| Publication               | `lockStructureStable()` + mark around the pointer write          |
| Mutation visibility       | `structureVersion` parity, odd only during pointer writes (I2)   |
| Rotation descendants      | stable structure ownership; marked only if their pointers change |
| Optimistic search         | validation only                                                  |
| Test support              | `lockStructureWrite()` (no production caller)                    |

## Final insert-path conclusion

No remaining lock component is unidentified baggage. The accepted structure protocol deliberately combines lexical
monitors with explicit, non-lexical ownership. Since branch 011, explicit ownership is version-silent by default, and
marking is an explicit, minimal step around pointer writes.
