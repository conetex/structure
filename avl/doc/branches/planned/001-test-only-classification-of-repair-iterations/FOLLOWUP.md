# FOLLOWUP: `analysis/repair-iteration-outcomes`

## Purpose

The next branch is an **analysis branch**, not a production-optimization branch.

Its goal is to answer one question:

> Which repair-iteration outcomes dominate low-collision creation, and therefore which deeper production optimization
> has the highest plausible impact?

The preceding `perf/repair-continuation` work simplified repeated calculations and bookkeeping, but the stable
benchmarks showed effects around practical equivalence. Static inspection has therefore reached diminishing returns.
Before attempting another structural change, we need frequency data about the actual repair paths.

This analysis pays into the broader project goal:

> Reduce the remaining performance gap for mostly-new-key insertion without weakening the concurrent repair convergence
> protocol.

## Branch

Create the branch from the merged and tested `master` revision:

```powershell
git switch master
git pull --ff-only
git switch -c analysis/repair-iteration-outcomes
```

Record the immutable starting revision:

```powershell
git rev-parse HEAD
```

## Default merge policy

The branch is **disposable by default**.

Do not plan to merge temporary production instrumentation into `master` automatically.

Expected lifecycle:

1. inventory existing test hooks;
2. derive as much outcome information as possible without production changes;
3. add one minimal temporary observation point only if necessary;
4. run analysis workloads;
5. record results and interpretation;
6. remove temporary instrumentation or abandon the analysis branch;
7. create a clean `perf/...` branch from `master` for the selected optimization.

Normally, only the resulting analysis document is kept. Production instrumentation is retained only if it enables a
durable regression test or diagnostic capability that existing hooks cannot provide.

## Why production instrumentation should not be merged by default

A repair-outcome hook would execute on a hot path. Even a production no-op can introduce:

- a virtual call before JIT optimization;
- additional enum or result plumbing;
- possible effects on inlining;
- permanent production complexity for a one-time investigation.

The project has intentionally separated production synchronization from test analytics. This branch should follow that
principle.

## Stage 1: inventory existing instrumentation

Before changing production code, map what the existing test infrastructure already exposes.

Relevant observation mechanisms likely include:

- child-publication hooks;
- local-rebalance-completed hooks;
- rotation-completed hooks and rotation counters;
- repair-continuation hooks;
- repair IDs or correlations used by historical interleaving tests.

For every existing hook, document:

| Hook                      | Invocation point             | Locks/monitors held      | Available facts            | Outcomes inferable                |
|---------------------------|------------------------------|--------------------------|----------------------------|-----------------------------------|
| Child publication         | after publishing a new child | determine from source    | inserted node and parent   | repair start                      |
| Local rebalance completed | after one local iteration    | determine from source    | continuation/result fields | continue/stop, perhaps local work |
| Rotation completed        | after rotation               | determine from source    | rotation type/nodes        | single/double rotation            |
| Continuation selected     | after next cursor selection  | iteration locks released | previous and next cursor   | ascend/retry/descend/stop         |

The table must be filled from the current source. Do not assume historical signatures are still current.

## Stage 2: derive the broadest reliable taxonomy without new production code

Use existing hooks to determine whether the following coarse classification is already possible:

```text
ROTATION
NON_ROTATION_CONTINUE
DESCEND_OR_RETRY
STOP
```

More detailed categories are useful only if they can be distinguished reliably:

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

Do not infer a category from ambiguous cursor movement alone. In particular:

- direction is not a causal ownership signal;
- `current == next` may indicate retry but must be checked against actual hook semantics;
- descending to an invalid rotation input must not be confused with ordinary traversal;
- no-rotation continuation may combine multiple distinct paths.

If the existing hooks can already answer the optimization decision, stop here and do not modify production code.

## Stage 3: add one minimal temporary outcome observation point if required

Only if Stage 2 cannot distinguish the important paths, add one direction-free observation point.

Possible shape:

```java
protected enum RepairIterationOutcome {
    FAST_PATH_ASCEND,
    HEIGHT_ONLY_REPAIR,
    SINGLE_ROTATION,
    DOUBLE_ROTATION,
    DESCEND_INVALID_INPUT,
    RETRY_CURRENT,
    ASCEND_AFTER_LOCAL_WORK,
    STOP
}

private void repairIterationCompleted(
        RepairIterationOutcome outcome) {
    // production no-op; temporary analysis extension point
}
```

The final taxonomy must follow the actual repair return sites. Do not force the code into the draft enum if two
categories cannot be distinguished without extra work.

### Instrumentation constraints

The hook must report facts already known by the iteration. The hook must not:

- recalculate heights or balances;
- inspect additional topology;
- change continuation;
- acquire new production locks;
- allocate per tree node;
- add counters to production nodes or trees;
- restore obsolete repair-direction state;
- introduce production request IDs solely for analysis.

Prefer one no-op call at an already existing iteration boundary. Avoid adding calls at many low-level helper sites
unless the taxonomy cannot otherwise be determined.

## Stage 4: aggregate only in test support

Override the observation point in `InstrumentedAvlTreeSupport` or an analysis-specific subclass.

Use test-only thread-safe aggregation, for example:

```java
LongAdder[] outcomeCounts;
```

or:

```java
AtomicLongArray outcomeCounts;
```

`LongAdder` is preferable when many worker threads update the same categories. The aggregation is diagnostic and must
remain outside the timed production benchmark.

Also collect:

- number of published nodes;
- number of repair invocations;
- total repair iterations;
- single-rotation count;
- double-rotation count;
- validation failures or worker exceptions;
- final tree size and invariants.

If feasible without production request IDs, record an iteration-count distribution per repair invocation. If correlation
requires invasive state, omit it initially.

## Stage 5: dedicated analysis workload

Create a dedicated analysis test rather than modifying the calibrated benchmark harness.

Suggested name:

```text
AvlTreeRepairIterationOutcomeAnalyse
```

The test should use existing concurrency utilities and validators.

### Workloads

Run at least:

1. **Single-thread unique creation**
    - establishes the sequential repair distribution;
    - removes scheduling and overlap as confounders.

2. **Parallel low-collision creation**
    - use the thread count relevant to `parallel-create`;
    - mostly unique keys;
    - exposes overlap, retry and descend behavior.

3. **High-collision creation/replacement control**
    - fewer new nodes;
    - confirms that outcome counts scale with actual creation rather than total operations.

A practical starting set is:

```text
1 thread
16 threads
24 threads, if this remains representative of the external comparison
```

Avoid running analysis simultaneously with calibrated benchmarks.

### Correctness gate

After workers terminate, verify:

- expected size;
- all expected newly inserted keys where applicable;
- BST ordering;
- parent/child bidirectional consistency;
- stored height consistency;
- AVL balance;
- no worker timeout or exception.

The analysis is invalid if the instrumentation changes correctness or causes substantial scheduling disturbance.

## Stage 6: report results

Create an analysis result document or CSV containing:

```text
source commit hash
worker count
operation count
key range/collision profile
created-node count
repair invocation count
total repair iterations
repair iterations per created node
repair iterations per repair invocation
count and percentage per outcome
single rotations per created node
double rotations per created node
descend/retry rate
final invariant status
```

Example table:

| Outcome                 | Count | % of iterations | Per created node |
|-------------------------|------:|----------------:|-----------------:|
| Fast-path ascend        |       |                 |                  |
| Height-only repair      |       |                 |                  |
| Single rotation         |       |                 |                  |
| Double rotation         |       |                 |                  |
| Descend invalid input   |       |                 |                  |
| Retry current           |       |                 |                  |
| Ascend after local work |       |                 |                  |
| Stop                    |       |                 |                  |

Also compare single-thread and parallel distributions. A large parallel-only increase in descend/retry work would be
especially important.

## Decision rules

### If ordinary non-rotation ascent dominates

Focus the next production optimization on the cost of one ordinary propagation level:

- parent/current monitor admission;
- stable structure ownership acquisition/release;
- relation validation around blocking acquisitions;
- height-only update path.

Do not reintroduce early termination without an explicit proof of repair responsibility.

### If height-only marked repair dominates

Inspect whether the structural mutation window, descendant acquisition or height recalculation is broader than required
for height-only work.

Any narrowing must preserve the distinction between stable ownership and structurally marked mutation.

### If single/double rotations dominate

Focus on:

- rotation-neighborhood lock acquisition;
- repeated rotation-input validation;
- carrying already-known post-rotation height/continuation facts through a richer result;
- release ordering and structural-mark duration.

### If descend/retry is significant

Return to the historical KI-AVL-001 failure class:

- published-but-not-propagated insertions;
- invalid heavy child or inner grandchild;
- overlapping rotations;
- repair responsibility transfer.

The next optimization should reduce the source or cost of recovery work, not suppress recovery.

### If repair usually stops after very few iterations

The main cost may be iteration setup rather than propagation depth. Analyze:

- repair entry;
- monitor admission;
- stable ownership acquisition;
- wrapper/handover overhead.

### If no category dominates

Do not redesign a single path. Reconsider whether traversal, publication or benchmark-environment behavior is the more
important target.

## Instrumentation retention decision

After collecting results, decide explicitly whether to retain any new hook.

### Remove the hook when

- it served only this one-time distribution analysis;
- existing hooks cover future regression testing;
- no stable test depends on the new outcome classification;
- production hot-path simplicity is preferable.

### Retain and merge only when

- the hook enables a durable regression test not otherwise expressible;
- the invocation point has a stable semantic contract;
- the production implementation remains a no-op;
- focused and full tests are green;
- any measurable production effect is absent or acceptable.

If retained, document:

- exact invocation timing;
- locks/monitors held;
- whether continuation has already been selected;
- whether production may override it;
- that observations must not affect repair.

## Branch completion

Expected default outcome:

```text
analysis branch retained as historical evidence or deleted
production instrumentation not merged
analysis results committed to documentation
new perf branch created from clean master
```

Possible command sequence:

```powershell
git switch master
git pull --ff-only
git switch -c perf/<selected-repair-target>
```

The optimization branch should implement only the hypothesis selected by the observed outcome distribution.

## Non-goals

This analysis must not:

- attempt another local unchanged-height early exit;
- restore repair direction as production state;
- modify continuation targets;
- replace conservative convergence with insertion-local ownership assumptions;
- benchmark instrumentation overhead as if it were final production performance;
- mix analysis instrumentation with the next production optimization.
