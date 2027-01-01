# Benchmarking subproject handoff

## Purpose

The `benchmark-commits` subproject compares throughput across two or more Git revisions of `AvlTree` under committed
scenario profiles. The runner checks out every requested revision into an isolated temporary clone, overlays the current
benchmark harness bundle, executes balanced paired measurements in separate JVM processes, validates correctness, and
publishes raw and summarized results.

This document records the current project state so work can resume without reconstructing the development history.
Operational instructions belong in `../../../../benchmark-commits`; calibration, JFR, and methodological background
belong in the corresponding dedicated documents.

## Current architecture

### Runner

`../../../../benchmark-commits` is the orchestration entry point.

It:

- accepts two or more entries in `-Commits`; repeated revisions remain independent entries;
- accepts one or more scenario property files in `-Scenarios`;
- resolves each revision to a fixed commit and creates one temporary clone per commit-list entry;
- overlays a common benchmark bundle from the current checkout;
- snapshots selected scenario files into each clone;
- compiles and preflights every commit/scenario combination;
- executes each scenario independently using its own preconditioning and round counts;
- rotates and reverses commit execution order between rounds;
- records one measurement iteration per measured JVM;
- supports optional JFR recording for measured JVMs;
- writes `measurements.csv`, then calls `summarize.ps1`;
- removes temporary clones in `finally`.

The current command reconstruction is passed to the summarizer as `InvocationInfo`, so `summary.md` records a canonical,
copyable invocation.

### Common harness bundle

Historical revisions do not need to contain the benchmark implementation. The runner overlays these current files into
every temporary clone:

```text
src/test/java/org/conetex/runtime/instrument/collection/benchmark/
    AvlTreeScenario.java
    AvlTreeValidator.java
```

`AvlTreeScenario.java` is self-contained with respect to executor shutdown and no longer depends on the package-private
historical `ExecutorTestSupport`.

For JPMS-based historical revisions, the runner normalizes the temporary clone's
`../../../../src/test/java/module-info.java`: it removes existing qualified or unqualified `opens` directives for the
benchmark package and inserts exactly one canonical directive for JUnit reflection. This modification exists only in the
temporary clone.

### Scenario-profile validation

`AvlTreeCommitPerformanceComparatorTest` validates profile loading and rejects missing, unknown, duplicate, and
out-of-range properties.

A scenario contains exactly these ten properties:

```properties
threads=
keyRange=
prefilled=
operations=
baseSeed=
operationsPerJvmWarmupIteration=
jvmWarmupIterations=
rounds=
preconditioningRuns=
minimumRelevantEffectPercent=
```

A scenario is the complete benchmark profile: measured workload, deterministic input, in-JVM preparation, process
preconditioning, sampling plan, and minimum relevant effect.

### Measurement protocol

For each measured JVM:

1. load and validate one scenario profile;
2. execute the configured JVM warmup iterations, each using a fresh tree and executor;
3. create another fresh tree and executor for the measurement iteration;
4. time only the configured benchmark operations;
5. validate operation count, final-size bounds, tree invariants, timeout state, exception state, and worker shutdown
   outside the timed interval;
6. emit one `BENCHMARK_CONFIG` record and one `BENCHMARK_BENCH` record.

A preconditioning run is a complete separate JVM that is executed and discarded before measured rounds. It is
deliberately distinguished from JVM warmup.

### Statistical analysis

`summarize.ps1` performs both per-entry descriptive analysis and round-paired analysis.

For each candidate and round:

```text
pairDeltaPercent = 100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)
```

The summarizer reports:

- complete pair count;
- mean and median paired delta;
- sample standard deviation of paired deltas;
- Student-t 95% confidence interval;
- positive, negative, and zero pair counts;
- effect classification relative to the scenario MRE.

Effect classifications are:

- `equivalent`: complete paired CI inside `[-MRE, +MRE]`;
- `relevant-improvement`: complete paired CI above `+MRE`;
- `relevant-regression`: complete paired CI below `-MRE`;
- `inconclusive`: none of the previous conditions;
- `insufficient-data`: fewer than two complete pairs.

Signal is `effect/repeatability`. Repeatability is a secondary, project-local interpretation of CV:

- `very-stable`: CV <= 1%;
- `usable`: 1% < CV <= 3%;
- `noisy`: CV > 3%.

The paired MRE result is the primary practical-relevance assessment. CV remains visible as a diagnostic.

### Outputs

Published result directories contain:

```text
measurements.csv
summary.csv
summary.md
jfr/<scenario>/*.jfr    # only with -JfrDiagnostics
```

The summary includes:

- canonical runner invocation;
- effective workload configurations;
- per-entry statistics;
- paired-analysis tables;
- one legend entry per paired-analysis column;
- throughput visualization by scenario;
- full metric and Signal definitions.

## Scenario status

### Calibrated for normal comparisons

- `parallel-create.properties`: parallel, creation-dominated workload over a large key range.
- `parallel-update.properties`: parallel updates against a fully prefilled map.
- `single-create.properties`: single-threaded tree growth.

### Experimental / not calibrated

- `not-calibrated_parallel-create-update.properties`: starts empty and targets an aggregate create/update mixture.
  Workload semantics are useful, but identical-revision controls were not consistently stable.
- `not-calibrated_single-update.properties`: single-threaded updates against a prefilled map. Repeated controls showed
  unresolved whole-JVM performance regimes.

### Installation only

- `smoke.properties`: short end-to-end integration check. Its performance statistics are not benchmark evidence.

Keep filenames as stable scenario identities. Parameter values belong inside the property files and are versioned by
Git, not encoded into filenames.

## Current historical-commit compatibility

The runner can benchmark commits that predate the harness by overlaying the common bundle. The tested compatibility path
includes:

- old commits with no benchmark package;
- current commits that already contain the benchmark package;
- old test module descriptors without the required `opens` directive;
- current test module descriptors with an existing qualified or unqualified directive.

The runner normalizes only benchmark infrastructure in temporary clones. It must not patch measured production
algorithms merely to make a revision compile. If a future historical revision exposes an incompatible `AvlTree` API,
treat that as a new compatibility boundary and document any adapter explicitly.

## Documentation map

- `../../../../benchmark-commits`: operational manual and first-run instructions.
- `../../../../benchmark-commits`: practical identical-revision calibration procedure.
- `../../../../benchmark-commits`: diagnostic JFR workflow.
- `../../../../benchmark-commits`: experimental-design and statistical rationale with references.
- `../../..`: this status handoff.
- `../../..`: deferred and unresolved work.

## Resume checklist

1. Read this file and `FOLLOWUP.md`.
2. Check the current branch and worktree with `git status --short`.
3. Verify that `run.ps1` and `summarize.ps1` are the tracked current scripts.
4. Run `AvlTreeCommitPerformanceComparatorTest`.
5. Run the identical-revision smoke command.
6. If historical revisions are involved, test the oldest and newest revisions with `smoke.properties` before launching a
   long suite.
7. Use only calibrated scenarios for performance conclusions.
8. Keep JFR runs diagnostic; repeat ordinary runs before accepting a performance result.
