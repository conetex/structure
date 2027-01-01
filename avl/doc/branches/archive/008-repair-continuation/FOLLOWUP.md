# Follow-up: repair continuation after `perf/repair-continuation`

## Branch conclusion

The `perf/repair-continuation` branch should be merged into `master`.

The branch did not establish a safe earlier termination rule for concurrent repair. It did, however, simplify the repair
protocol, remove obsolete state and diagnostics, and consolidate repeated work without a demonstrated material
regression.

The key conclusion is:

> Concurrent repair is not merely the upward propagation of one insertion's height delta. It is also a convergence
> mechanism for temporarily invalid nodes created by overlapping publication, repair and rotation. Local height
> consistency alone does not prove that all outstanding repair responsibility has been discharged.

## Accepted production changes

### Remove obsolete repair direction state

Production no longer carries:

- `incomingRepairDirection`;
- left/right/none direction constants;
- direction-selection logic;
- `descending` in `LocalRepairResult`;
- direction parameters through repair and rebalance helpers;
- obsolete commented direction guards.

Historical direction observations remain available only as reconstructed test diagnostics. Direction no longer
influences production repair decisions.

### Remove inline rotation diagnostics

Always-on production calculations and console diagnostics around successful rotations were removed. Structured test
hooks, rotation counters and invariant validation remain available.

### Reuse locked child-height snapshots

Commit:

```text
f811cea8ba317ab885a79bb05d69935019ed416d
perf: reuse locked height snapshots during repair
```

`rebalanceWithLockedChildren(...)` now reads locked child heights once and reuses them for:

- current height;
- balance calculation;
- heavy-side selection.

The benchmark did not demonstrate a measurable speedup, but the change simplifies the locked snapshot and showed no
credible regression.

### Skip duplicate parent repair scan

Commit:

```text
d18efe063aa1210ce9119127db589d9310af9d03
perf: skip duplicate parent repair scan
```

When live `current.parent` is identical to the original `parent`, the same stable-owned node is no longer evaluated
twice. Distinct nodes after rotation are still checked separately.

The benchmark was performance-inconclusive. `single-create` was effectively neutral; `parallel-create` remained too
noisy. The change is retained as identity-based deduplication and clarification.

### Consolidate post-rebalance repair snapshots

Commit:

```text
e6f824711d5aec6dfec5f3210cd43dd28fb6fc24
perf: consolidate post-rebalance repair snapshots
```

A shared `needsRepair(node)` predicate derives actual height and balance from one observed pair of child heights. It
preserves the continuation order:

```text
descendTo
→ current
→ live current.parent
→ distinct original parent
→ stop
```

Benchmark result versus `d18efe0`:

- `single-create`: practical equivalence in both duplicate comparisons;
- `parallel-create`: inconclusive/noisy;
- all runs completed with valid invariants and identical final sizes.

The change is retained as a clearer and internally consistent snapshot calculation, not as a demonstrated performance
gain.

## Rejected experiments

### Early exit on unchanged local height

Rejected by correctness testing.

The attempted rule was approximately:

```text
upward-looking continuation
+ current balanced
+ computed height equals stored height
→ stop repair
```

`AvlTreeConcurrencyInsertTest` produced stale stored heights and severe residual AVL imbalance. The experiment showed
that local height consistency does not prove completion of shared concurrent repair responsibility.

Do not retry this idea by merely adding another bounded local check such as parent balance or one completed rotation.

### Reuse computed fast-path height through an ownership-checked setter

Rejected on performance evidence.

Commit removed from the retained branch history:

```text
851ef6d3017bf892aab91b87270957ad3bc125a8
perf: reuse computed height in repair fast path
```

One `single-create` duplicate sequence showed a coherent relevant regression, while the other did not demonstrate
improvement. The helper replaced child-height reads with an ownership check involving `Thread.currentThread()` and the
volatile owner field. No benefit was established, so the experiment was dropped.

## Benchmark interpretation rules retained

- Compare adjacent production commits by full resolved commit hash.
- Do not interpret moving names such as `HEAD`, `main` or `master` as software identities.
- Duplicate identical revisions remain an internal plausibility control.
- `parallel-create` currently exhibits strong fast/slow regimes and is useful mainly for detecting large regressions or
  correctness failures.
- `single-create` is currently the more useful scenario for micro-level repair changes.
- A cleanup or clarity refactor may be retained without a measured gain when correctness is green and no credible
  regression is demonstrated.

## Next technical question

Static inspection has reached the point of diminishing returns. The next serious optimization should be chosen from the
observed distribution of repair-iteration outcomes rather than from another speculative local rewrite.

The next question is:

> Which repair outcomes dominate low-collision creation, and therefore where can a deeper redesign produce a material
> benefit?

## Recommended next step: test-only repair outcome observation

Add one direction-free observation point that classifies completed repair iterations. Keep production behavior unchanged
and production state free of counters.

Use the existing instrumentation architecture:

```text
protected production no-op hook
→ override in InstrumentedAvlTreeSupport
→ aggregate in a dedicated analysis test
```

Suggested categories:

```text
FAST_PATH_ASCEND
HEIGHT_ONLY_REPAIR
SINGLE_ROTATION
DOUBLE_ROTATION
DESCEND_INVALID_INPUT
RETRY_CURRENT
ASCEND_AFTER_LOCAL_WORK
STOP
```

The exact names should follow the actual return sites rather than forcing the code into this draft taxonomy.

### Observation requirements

The hook should report facts already known by the iteration. It must not:

- recalculate height or balance;
- inspect additional topology;
- change continuation;
- allocate per tree node;
- add production counters;
- restore obsolete direction state.

Prefer a small enum or immutable outcome value passed to a production no-op method. Test code may aggregate with
thread-safe counters.

### First analysis workload

Use a dedicated test/analysis run based on the existing concurrency infrastructure:

- unique or low-collision insert workload;
- the same thread counts relevant to `parallel-create`;
- final AVL/BST/parent/height validation;
- aggregate counts and ratios outside the timed production benchmark.

The purpose is diagnosis, not throughput measurement.

Report at least:

```text
total repair iterations
iterations per created node
percentage height-only
percentage single rotation
percentage double rotation
percentage descend/retry
percentage ascend
percentage stop
```

If possible, also report the distribution of repair iterations per insertion, but only if it can be captured in test
instrumentation without production request IDs or per-node state.

## Decision rule after instrumentation

### If height-only/ascent iterations dominate

Focus on reducing ownership, monitor or validation work per ordinary propagation step. Do not revisit unsafe early
termination without a new explicit proof of repair responsibility.

### If rotations dominate

Inspect rotation-neighborhood acquisition, height updates and result propagation. A richer rebalance result may avoid
reconstructing facts after rotation.

### If descend/retry is significant

Focus on convergence and rotation-input invalidity. Revisit the historical KI-AVL-001 analysis and determine which
overlapping publications or rotations generate the recovery work.

### If stop occurs soon but iteration setup dominates

Investigate the cost of parent/current monitor admission and stable ownership acquisition, while retaining the measured
benefit of the admission monitors.

## Deferred items

### Benchmark regime investigation

The `parallel-create` scenario switches between substantially different throughput regimes. Before relying on that
scenario for changes below roughly 5%, investigate environmental causes such as JVM placement, CPU frequency, competing
processes, thermal state, GC regime or clone/build differences.

### Comment cleanup

The production source still has stale wording around:

- the removed `nodeStructureLock` field;
- the node object serving as the structure monitor;
- structural marking being derived only from `structureVersion` parity.

Handle this in a separate documentation/comment commit, not mixed with performance experiments.

### Value-lock striping

Striped value locks remain a theoretical alternative to the lazy per-node `nodeValueLock`, but are intentionally parked.
The current monitor is allocated only for atomic `insertOrUpdate`, while create and `insertOrReplace` bypass it.
Existing-key performance is already strong, and the additional hashing, false contention and infrastructure are not
justified by current evidence.

## Merge checkpoint

Before merging to `master`:

```powershell
git status --short
git diff --check
mvn test
```

Record the branch-tip and merge hashes:

```powershell
git rev-parse HEAD
```

Suggested merge subject:

```text
merge: integrate repair continuation cleanup
```
