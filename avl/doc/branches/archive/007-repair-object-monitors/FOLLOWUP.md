# Follow-up: decoupling structure and value locking

## Context

This follow-up records the conclusions and next design experiments after separating value updates from structure
ownership in `AvlTree`.

### Benchmark run

- Results: [
  `../005-decouplingStructureAndValueLock`](../005-decouplingStructureAndValueLock/20261126-151258_005b_decouplingStructureAndValueLock)
- Baseline revision: `b6b54582ff3898ddaef1c5ae1a3769be1c71a781` (`b6b5458`,
  `refactor: remove unused per-node atomic counters`)
- Candidate revision: `c95cd454e52948fdaabda2f39bdb993575ce98e7` (`c95cd45`, `refactor: added nodeValueLock`)

The benchmark used each revision twice and included only the calibrated scenarios `parallel-create`, `parallel-update`,
and `single-create`. The direct adjacent-revision comparison excludes the earlier performance effect of removing the
unused per-node `AtomicInteger` fields and objects.

## Result summary

| Scenario                              | Candidate effect |        Paired 95% CI | Direction                |
|---------------------------------------|-----------------:|---------------------:|--------------------------|
| `parallel-update`, candidate entry 02 |        `+15.17%` | `[+13.27%, +17.07%]` | 8 positive / 0 negative  |
| `parallel-update`, candidate entry 04 |        `+14.80%` | `[+12.78%, +16.81%]` | 8 positive / 0 negative  |
| `parallel-create`, candidate entry 02 |         `-3.62%` |   `[-4.70%, -2.55%]` | 0 positive / 8 negative  |
| `parallel-create`, candidate entry 04 |         `-4.23%` |   `[-6.04%, -2.41%]` | 0 positive / 8 negative  |
| `single-create`, candidate entry 02   |         `-1.76%` |   `[-2.73%, -0.79%]` | 2 positive / 10 negative |
| `single-create`, candidate entry 04   |         `-2.07%` |   `[-4.32%, +0.17%]` | 1 positive / 11 negative |

The duplicate baseline entries were close to one another, especially for the parallel scenarios. The run is therefore
plausible enough to support the qualitative conclusions below.

## Conclusions

### Value and structure decoupling is effective for updates

The candidate replaces structure ownership for an existing-key update with serialization on a separate value monitor:

```java
synchronized (node.nodeValueLock) {
    node.value = valueUpdate.update(node.value);
}
```

This preserves:

- exactly-once invocation of `valueUpdate`;
- serialization of competing updates to the same node;
- prevention of lost updates;
- volatile publication of the new value.

At the same time, a value update can overlap structural repair or rotation of the same node. The measured
`parallel-update` improvement of approximately 15% is large, consistent across both candidate entries, and exceeds the
configured 5% minimum relevant effect.

The architectural separation should therefore be retained.

### The eager per-node lock representation penalizes creation

Unique-key creation does not execute the value-update branch, yet `parallel-create` regressed consistently by
approximately 3.6% to 4.2%. `single-create` shows a smaller roughly 2% loss.

The strongest current explanation is the additional eager per-node allocation and field:

```java
private final Object nodeValueLock = new Object();
```

Every created node now:

- contains another reference;
- allocates another object;
- increases allocation traffic;
- increases live-heap size;
- may reduce cache density and increase garbage-collection pressure.

This interpretation is consistent with the earlier opposite result: removing two unused per-node `AtomicInteger` objects
and their reference fields improved creation and traversal workloads.

The non-reentrant structure-lock cleanup may contribute to the create difference, but the added per-node object is the
primary representation-level hypothesis to test.

## Decision

Keep the **algorithmic separation** between value and structure synchronization, but do not treat the eager
`new Object()` per node as the final representation.

The next objective is:

> Preserve the approximately 15% `parallel-update` gain while recovering the approximately 3% to 4% `parallel-create`
> loss.

## Candidate designs

### 1. Use the node object as the value monitor

```java
synchronized (node) {
    node.value = valueUpdate.update(node.value);
}
```

#### Advantage

- no additional reference or lock object per node;
- exactly-once callback semantics remain simple.

#### Problem

Repair already uses `synchronized(parent)` and `synchronized(current)` as an admission layer. Reusing the node monitor
would make value updates contend with the repair admission monitor and would partially undo the intended value/structure
decoupling.

This is not the preferred production design.

### 2. Lazy per-node value-lock allocation

Illustrative shape:

```java
private volatile Object nodeValueLock;

private Object nodeValueLock() {
    Object lock = this.nodeValueLock;
    if (lock != null) {
        return lock;
    }

    synchronized (this) {
        if (this.nodeValueLock == null) {
            this.nodeValueLock = new Object();
        }
        return this.nodeValueLock;
    }
}
```

#### Advantages

- create-only nodes do not allocate a separate lock object;
- value/structure overlap remains possible after initialization;
- updated nodes retain per-node update isolation.

#### Costs and risks

- every node still carries the reference field;
- first initialization contends with the repair admission monitor because it synchronizes on the node object;
- initialization logic adds complexity and a volatile access;
- workloads that update most nodes eventually allocate almost the same number of lock objects.

This may recover only part of the create loss.

### 3. Tree-owned striped value locks

Allocate a fixed power-of-two number of monitor objects per tree rather than per node:

```java
private static final int VALUE_LOCK_STRIPES = 256;
private final Object[] valueLocks = createValueLocks(VALUE_LOCK_STRIPES);
```

An update selects one stripe for the node and synchronizes on that object.

#### Advantages

- no extra lock reference or lock-object allocation per node;
- value updates remain independent from structure repair;
- exactly-once update-callback semantics remain;
- fixed and small memory cost;
- straightforward cleanup if the experiment fails.

#### Trade-off

Unrelated nodes assigned to the same stripe serialize. With 16 update threads and 200,000 prefilled keys, 256 stripes
should make accidental stripe contention relatively small, but this must be measured rather than assumed.

#### Stripe selection

A power-of-two mask avoids modulo:

```java
int index = spread(stableNodeHash) & (valueLocks.length - 1);
```

Using `System.identityHashCode(node)` avoids user-controlled key clustering but can interact with object headers and has
its own cost. Alternatives include:

- storing a stable mixed key hash, which reintroduces per-node state;
- selecting from the immutable key hash, with appropriate spreading;
- selecting from an existing stable node property if one is available and well distributed.

The stripe-selection cost and distribution should be reviewed before implementation.

### 4. Diagnostic shared-lock experiment

A single shared value lock could distinguish allocation/layout effects from other changes:

```java
private static final Object SHARED_VALUE_LOCK = new Object();
```

This would remove per-node value-lock objects but globally serialize all value updates. It is therefore not a production
candidate and is expected to damage `parallel-update`. It is useful only if a short diagnostic experiment is needed to
isolate the creation penalty.

Given the strong update result and the availability of a striped production candidate, this diagnostic is optional.

## Recommended next implementation

Implement **tree-owned striped value locks**, initially with 256 stripes.

Keep the experiment isolated:

- retain the current non-reentrant structure protocol;
- retain repair admission monitors;
- change only the representation and selection of value synchronization;
- remove the eager per-node `nodeValueLock` object/reference;
- preserve exactly-once callback execution.

## Validation plan

### Correctness

Run the complete suite:

```powershell
mvn test
```

Pay particular attention to concurrent same-key updates. The test suite must demonstrate that the update callback is not
lost or applied concurrently for one logical node.

### Performance

Compare the striped candidate directly against:

```text
c95cd454e52948fdaabda2f39bdb993575ce98e7
```

This isolates the lock-representation change while retaining value/structure decoupling on both sides.

Use the calibrated scenarios:

- `parallel-update`: must retain most of the approximately 15% gain observed against `b6b5458`;
- `parallel-create`: should recover the 3% to 4% loss caused by the eager per-node representation;
- `single-create`: should move back toward the `b6b5458` level.

Use duplicate commit entries again to expose implausible run behavior.

## Acceptance criteria

The striped design is promising if:

1. complete correctness tests remain green;
2. `parallel-update` remains materially faster than `b6b5458` and does not regress substantially versus `c95cd45`;
3. `parallel-create` improves versus `c95cd45` and approaches `b6b5458`;
4. duplicate entries show compatible direction and magnitude;
5. no new correctness dependency is introduced between value and structure domains.

If stripes recover creation but lose too much update throughput, compare a small set of powers of two such as 64, 256,
and 1024. Do not tune many stripe counts against one noisy run. Select a small hypothesis-driven set and keep each
comparison commit-addressable.

## Longer-term considerations

- Deletion is not implemented. A future delete operation must define how value-update serialization interacts with node
  retirement or detachment.
- The value callback currently has exactly-once semantics under one monitor. A CAS-based replacement would need callback
  purity or a different API because retries could invoke the callback multiple times.
- The repair object monitors should remain for now. Their removal passed correctness tests but caused a substantial
  parallel-create regression, indicating beneficial admission control before the custom structure-lock wait/notify path.
- Documentation should continue to distinguish algorithmic independence from representation cost: the value/structure
  split is beneficial, while the eager per-node lock object is the likely source of the create penalty.
