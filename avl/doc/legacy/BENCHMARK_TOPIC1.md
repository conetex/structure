# Topic 1 AVL Performance Benchmark

## Purpose

`Topic1TraversalStateBenchmark` is a reusable, bounded A/B performance harness for `AvlTree`.

It was introduced to check whether Topic-1 readability refactorings, especially `OptimisticInsertTraversalState`, materially changed insert throughput.

This harness is **not** a general-purpose microbenchmark and does not provide the statistical guarantees of JMH. Results must only be compared when source revisions, workload parameters, JVM options, machine state, and execution procedure are equivalent.

## Location

```text
src/test/java/org/conetex/runtime/instrument/collection/test/Topic1TraversalStateBenchmark.java
```

The class name intentionally does not match Maven Surefire's normal default test-name patterns. A normal `mvn test` must not execute this benchmark automatically. Run it explicitly with:

```text
-Dtest=Topic1TraversalStateBenchmark
```

## Supported properties

| Property | Default | Meaning |
|---|---:|---|
| `topic1.operations` | `4000000` | Measured operations per scenario |
| `topic1.warmupOperations` | `1000000` | Warm-up operations per scenario in the same JVM |
| `topic1.warmupIterations` | `1` | Warm-up iterations per scenario |
| `topic1.measurementIterations` | `1` | Measured iterations per scenario |
| `topic1.baseSeed` | `12345` | Base seed for deterministic worker random streams |
| `topic1.scenarios` | all scenarios | Optional comma-separated exact scenario names |

`topic1.scenarios` preserves the supplied order and rejects empty, unknown, or duplicate scenario names.

Example:

```text
-Dtopic1.scenarios=S3_PARALLEL_HIGH_CONTENTION,S4_PARALLEL_HIGH_CONTENTION_PREFILLED
```

## Scenarios

| Scenario | Threads | Key-range factor | Prefilled | Main purpose |
|---|---:|---:|---|---|
| `S1_SINGLE_LOW_CONTENTION` | 1 | 6.0 | No | Single-thread per-operation baseline |
| `S2_PARALLEL_LOW_CONTENTION` | 64 | 6.0 | No | Parallel structural inserts with low key contention |
| `S3_PARALLEL_HIGH_CONTENTION` | 64 | 0.1 | No | Mixed structural inserts and updates under high contention |
| `S4_PARALLEL_HIGH_CONTENTION_PREFILLED` | 64 | 0.1 | Yes | Existing-key update path under high contention |

For 4,000,000 measured operations:

- factor `6.0` gives a key range of `24,000,000`;
- factor `0.1` gives a key range of `400,000`.

## Measurement design

For each selected scenario, the harness:

1. creates a fresh map for every warm-up iteration;
2. performs warm-up in the same JVM as the measured iteration;
3. creates a new fresh map for every measured iteration;
4. performs S4 prefill and validation before timing;
5. creates the executor before timing;
6. waits until every worker is ready at a common start barrier;
7. records `System.nanoTime()` immediately before releasing the workers;
8. waits on every `Future` and propagates worker failures;
9. stops timing after all workers complete;
10. validates final size and AVL invariants outside the timing window.

The requested operation count is distributed across workers including any remainder, so `executedOps` must equal `requestedOps` exactly.

## Machine-readable output

Every measured iteration writes one line beginning with:

```text
TOPIC1_BENCH
```

The line includes:

```text
scenario
iteration
threads
requestedOps
executedOps
keyRange
prefillSize
elapsedNanos
opsPerSecond
finalSize
invariantOk
timeout
exception
```

Only rows satisfying all of the following are valid throughput samples:

- Maven and JUnit succeeded;
- `requestedOps == executedOps`;
- `invariantOk=true`;
- `timeout=false`;
- `exception=none`;
- scenario parameters match between revisions;
- `opsPerSecond` agrees arithmetically with `elapsedNanos`.

Failed rows must be retained and reported, not silently discarded.

## Recommended Maven invocation

PowerShell argument arrays avoid quoting problems with `.cmd` files and JVM arguments:

```powershell
$mvn = 'C:\Users\cb3fias\OneDrive - Commerzbank\_Programs\maven-coba-3.9.9-distributable\maven-3.9.9\bin\mvn.cmd'

$mvnArgs = @(
    '-Dmaven.repo.local=D:\avl-topic1-bench\shared-m2'
    '-Dtest=Topic1TraversalStateBenchmark'
    '-Dtopic1.operations=4000000'
    '-Dtopic1.warmupOperations=1000000'
    '-Dtopic1.warmupIterations=1'
    '-Dtopic1.measurementIterations=1'
    '-Dtopic1.baseSeed=12345'
    '-Dtopic1.scenarios=S3_PARALLEL_HIGH_CONTENTION,S4_PARALLEL_HIGH_CONTENTION_PREFILLED'
    '-DargLine=-Xms2g -Xmx2g -XX:+UseG1GC -XX:+AlwaysPreTouch'
    '-Dsurefire.forkCount=1'
    '-Dsurefire.reuseForks=false'
    'test'
)

& $mvn @mvnArgs
```

## A/B comparison procedure

Use detached Git worktrees outside the normal project workspace. Copy the identical harness into every historical worktree when the historical commit predates the committed harness.

Before running:

- verify each worktree commit with `git rev-parse HEAD`;
- verify the harness SHA-256 is identical across revisions;
- use the same shared Maven repository;
- use identical Java, Maven, heap, GC, seed, thread count, and workload properties;
- alternate revision execution order to reduce systematic position bias;
- preserve complete Maven logs.

A practical six-sample, three-revision order is:

```text
baseline, holder, current
holder, current, baseline
current, baseline, holder
baseline, current, holder
holder, baseline, current
current, holder, baseline
```

For two revisions, alternate which revision runs first in each pair.

## Interpretation thresholds

These thresholds are practical engineering guidance, not statistical significance tests:

- within `+/-3%`: no material difference;
- regression from `3%` to `7%`: borderline, confirm with a larger or more focused run;
- regression of at least `7%`: material regression candidate;
- high coefficient of variation or strong process-position dependence: inconclusive regardless of median.

Use both revision medians and matched execution-block comparisons. Always report sample count, min/max, coefficient of variation, failure count, and final tree sizes.

## Topic-1 benchmark findings

### Compared revisions

| Role | Commit |
|---|---|
| Baseline before traversal holder | `ee3c621e0e183ff3561cf2f158277d7b971c055a` |
| Traversal-holder introduction | `8ffa68df2e96ecac5f13ec0050a8b7a655dc9974` |
| Child-descent helper | `de6c0304eb2ffe9c134a3edebf117c30e679c7cf` |
| Before runtime-failure propagation | `f2629afbb1eef6c5e05213212d370afa66e5f7d2` |
| Current measured production revision | `983927e704a5c1126413966c7378958bca4ad5a4` |

### Final conclusion

The focused 4M measurements did **not** show a material regression from introducing `OptimisticInsertTraversalState`:

- S3, Holder vs. Baseline: about `+0.32%` median;
- S4, Holder vs. Baseline: about `-1.18%` median.

The `descendToChild(...)` extraction was also not a regression source:

- S3, Descent vs. Holder: about `+2.31%` median;
- S4, Descent vs. Holder: about `+3.75%` median.

A direct comparison before and after runtime-failure propagation did not reproduce a stable S4 regression:

- unpaired S4 median: about `-3.88%`;
- matched-pair S4 median: about `+1.71%`;
- matched pairs split `3:3`.

S3 showed occasional severe outliers and high variance. Those observations are treated as environment, scheduling, thermal, or JIT variability unless a future controlled comparison reproduces a consistent regression.

**Topic-1 performance verdict:** accepted. No production refactoring was reverted for performance reasons.

## Known correctness issue handling

If AVL validation reports the known intermittent balance-factor-2 condition, retain the full log and mark the sample invalid. Do not silently replace or exclude the failure from failure counts.

The benchmark must also stop and preserve evidence for:

- runtime exceptions;
- worker timeout or non-termination;
- non-known invariant failures;
- different workload parameters;
- different harness hashes;
- different JVM options;
- unexpected final-size differences.

## Limitations

- This is a JUnit-based engineering harness, not JMH.
- It does not control CPU frequency, thermal state, OS scheduling, corporate security tooling, or background activity.
- Lock-contention scenarios may exhibit substantial run-to-run variance.
- Results should be used to detect large, reproducible regressions and to guide deeper JIT, allocation, or lock analysis, not to claim small statistically significant improvements.
