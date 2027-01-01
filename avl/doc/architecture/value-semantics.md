## Value semantics

The tree exposes two existing-key operations because replacement and atomic read-modify-write require different
concurrency contracts.

### Why value and structure operations may overlap

Rotations preserve node identity and never change a node's key/value meaning. Structural repair rewires links and
heights; value operations replace the volatile value reference. The two domains may therefore overlap on the same node.

```text
node identity
├─ structure domain: parent, left, right, height, rotation
└─ value domain: volatile value + lazy nodeValueLock
```

This separation protects assignment and atomic update of the value reference. It does not make arbitrary mutation inside
a user-provided mutable `V` thread-safe. The design also relies on the current absence of concurrent deletion because
deletion would complicate node lifetime.

### Why replacement and atomic update have different ordering

`insertOrReplace` does not inspect the old value. It creates a replacement and performs a volatile assignment without
`nodeValueLock`. Concurrent replacements are last-write-wins.

`insertOrUpdate` applies `ValueUpdate.update(existingValue)` exactly once while holding the node-local value-update
monitor. Same-node atomic updates do not overlap and cannot lose increments or accumulator steps.

```mermaid
flowchart TD
    K{Existing key?}
    K -->|replace| R[create new value]
    R --> W[volatile assignment]
    K -->|atomic update| L[acquire lazy nodeValueLock]
    L --> U[call update existing value exactly once]
    U --> A[assign result and release]
```

Replacement intentionally does not join the atomic-update serialization order. A concurrent replacement and update may
finish with the replacement value, the update result based on the pre-replacement value, or the update result based on
the replacement value, depending on the actual read and volatile-write order. Callers requiring counters, accumulation,
or other old-value-dependent semantics must use `insertOrUpdate`.

### Why the value-update lock remains

The tree does not control `V` or `ValueUpdate`. A callback may be stateful, mutate its argument, perform side effects,
or return different values for the same input. A CAS retry loop could therefore invoke the callback more than once or
expose mutations from a failed attempt. The lazy per-node monitor preserves exactly-once semantics and is allocated only
when atomic update is first used.

### When the value factory runs for a new key

For a new key, `ValueFactory.create()` runs exactly once per created node, during the publication commit:

- **After:** the publication target is structure-owned (stable ownership, even version) and the empty edge is validated.
  Failed validations and retries before the commit never invoke the factory.
- **Before:** the child pointer is written.

Effects on other threads:

- Traversals through the target are not blocked.
- Repair iterations and publications that need the target wait until the factory returns.

Factories must therefore be short, must not block, and must not access the same tree
([KI007](../KIs/KI007-value-factory-runs-under-structure-ownership.md)).

For an existing key, `insertOrReplace` invokes the factory without any structure ownership.

### Reading values

`findInTree` searches with the optimistic search phase shared with insert
([optimistic-traversal.md](optimistic-traversal.md)) and performs one volatile read of the found node's value. It does
not take `nodeValueLock`. A read that overlaps an atomic update sees either the value before or after that update, never
an intermediate state of the reference. `AvlMap.containsKey` uses `findNodeInTree`, so a key mapped to `null` is still
reported as present.

### Collection traversal and views

[`AvlTraversal`](../../src/main/java/com/conetex/structure/avl/AvlTraversal.java) uses parent and child pointers to walk
the live tree, without recursion, a stack, per-entry allocations, or writes to the tree. `AvlMap` and `AvlSet` expose
ascending and descending iterators; `AvlTraversal` also supports pre-order and post-order. After exhaustion, `next()`
throws `NoSuchElementException`. `size()` traverses the tree in O(n) time and O(1) auxiliary space. Callers must prevent
structural modification during iteration, counting, or creation of arrays and collection snapshots.

`AvlMap.keySet()` returns the same live view in O(1), without copying keys into another tree. Its iterator projects keys
from the map's ascending iterator. Direct removal updates the map, including for keys mapped to `null`. The view does
not support addition, iterator removal, or bulk removal. `values()` and `entrySet()` still produce unmodifiable snapshots
in ascending key order. Both collections support direct single-key removal; `clear()` is unsupported. `AvlSet.add`
checks for presence and then inserts, so two concurrent adds of the same new key can both return `true`; the tree
contains the key once.
