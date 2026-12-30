# Commit benchmark runner

## Purpose

This subproject compares the throughput of two or more Git revisions of `AvlTree` under explicitly defined benchmark
scenarios.

For every selected revision, `run.ps1` creates a temporary clone, overlays the common
`AvlTreeCommitsPerformanceComparatorTest` harness, executes balanced paired measurements in separate JVM processes,
validates tree correctness, and publishes CSV and Markdown summaries.

The goal is controlled comparative measurement with quantified uncertainty. Exact repetition of absolute timings is
neither expected nor claimed.

## Quick start

Run all commands from the repository root.

### 1. Verify the scenario loader

```powershell
mvn -q "-Dtest=AvlTreeCommitPerformanceComparatorTest" test
```

A successful Maven run returns to the prompt without an error.

### 2. Run the installation smoke test

```powershell
.\benchmark-commits\run.ps1 `
    -Commits HEAD,HEAD `
    -Scenarios .\benchmark-commits\scenarios\smoke.properties
```

The smoke profile verifies parsing, cloning, compilation, scheduling, measurement collection, MRE propagation, summary
generation, and cleanup. Its timings are intentionally short. High CV or an `inconclusive` effect is not a smoke-test
failure.

The JUnit benchmark is skipped when `benchmark.scenarios` is absent or blank. If a debugger invokes the test despite
that condition, it uses the small built-in `built-in-debug` scenario instead; its timings are not suitable for
performance comparisons. Explicit scenario paths are still validated, and the runner's preflight requires a profile.

Expected console phases resemble:

```text
Cloning commit 01 | HEAD | to C:\...\01-<hash>
Cloning commit 02 | HEAD | to C:\...\02-<hash>
scenario 01 | preconditioning 1/1 | position 1/2 | commit 01 | HEAD | discarded
scenario 01 | round 1/3 | position 1/2 | commit 01 | HEAD | measured
```

After completion, inspect:

```text
benchmark-commits/target/<timestamp>/summary.md
benchmark-commits/target/<timestamp>/summary.csv
benchmark-commits/target/<timestamp>/measurements.csv
```

## Prerequisites

- Windows PowerShell 5.1 or newer.
- Git available on `PATH`.
- Maven available on `PATH`.
- A compatible JDK with `java` available on `PATH`.
- The repository checked out locally.
- Commands executed from the repository root unless paths are supplied explicitly.
- `AvlTreeCommitPerformanceComparatorTest` passing before meaningful measurements.
- The harness, runner, summarizer, scenario files, and documentation committed before benchmark results intended for
  retention.

## Scenario inventory

Scenario files are stable workload identities. Calibrated values are stored inside the files; Git records their history.
Parameter values are not encoded into filenames.

### Calibrated for normal comparisons

- `parallel-create.properties`: parallel, creation-dominated workload over a large key range.
- `parallel-replace.properties`: parallel updates against a fully prefilled map.
- `single-create.properties`: single-threaded tree growth.

### Experimental or not yet calibrated

- `parallel-create-update.properties`: starts empty and targets an aggregate create/update mixture. Calibration is
  currently unfinished.
- `not-calibrated_parallel-find.properties`: parallel pure lookups (`operation=find`) on a fully prefilled map.
- `not-calibrated_single-find.properties`: single-threaded pure lookups on a fully prefilled map.
- `not-calibrated_parallel-read-insert.properties`: parallel 50% lookup / 50% insert-or-replace mix
  (`operation=read-insert`) on a map that starts empty.
- `single-update.properties`: single-threaded updates against a prefilled map. Repeated controls showed unresolved
  whole-JVM performance regimes, so this scenario must not yet be used for performance conclusions.

### Installation only

- `smoke.properties`: short end-to-end validation, not a performance benchmark.

Keep this inventory synchronized with the actual scenario directory and calibration status.

## Compare actual commits

Use fixed commit hashes for retained benchmark results:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits <baseline-commit>,<candidate-commit> `
    -Scenarios .\benchmark-commits\scenarios\parallel-create.properties
```

The first commit entry is the baseline. Repeated revisions remain separate entries, which allows identical-revision
control runs.

Run several calibrated scenarios in one session:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits <baseline-commit>,<candidate-commit> `
    -Scenarios `
        .\benchmark-commits\scenarios\parallel-create.properties,`
        .\benchmark-commits\scenarios\parallel-replace.properties,`
        .\benchmark-commits\scenarios\single-create.properties
```

Each scenario is executed independently according to its own profile. Every measured JVM executes exactly one scenario.

## How a run works

For each scenario:

1. Resolve every `-Commits` entry to a fixed Git commit.
2. Create a separate temporary clone per entry.
3. Overlay the common `AvlTreeCommitsPerformanceComparator.java` harness.
4. Copy the selected scenario into the clone.
5. Compile and preflight the scenario profile.
6. Execute the configured preconditioning runs and discard their measurements.
7. Execute balanced measured rounds in separate JVM processes.
8. Verify operation counts, final-size bounds, invariants, timeouts, exceptions, and executor shutdown.
9. Pair baseline and candidate observations by scenario and round.
10. Publish raw measurements and summaries.
11. Remove temporary clones.

The runner rotates and reverses commit order between rounds. The commit-list index remains stable, while `position`
records execution order inside a round.

## Scenario profile

A scenario is a complete calibrated benchmark profile:

```properties
# Measured workload
operation=insert-or-replace
threads=16
keyRange=200000
prefilled=true
operations=32000000
baseSeed=12345

# JVM preparation
operationsPerJvmWarmupIteration=1000000
jvmWarmupIterations=2

# Sampling, preconditioning, and practical relevance
rounds=8
preconditioningRuns=1
minimumRelevantEffectPercent=5
```

All eleven keys are required. Unknown, duplicate, or missing keys fail. UTF-8 and a UTF-8 BOM are supported.

### Measured workload

- **`operation`**: `insert-or-replace`, `insert-or-update`, `find` or `read-insert`. `find` calls `findInTree` only,
  requires `prefilled=true`, and fails the run if any lookup misses. `read-insert` chooses per operation, with a fixed
  50% probability, between `findInTree` and insert-or-replace. The ratio is not configurable, so the profile still has
  eleven keys. For `find` and `read-insert`, `operations` counts lookups and inserts together.

- **`threads`**: Worker count, integer `1..1024`. Operation counts are totals across all workers, not counts per worker.
- **`keyRange`**: Absolute integer key space, `1..2147483647`. Random keys are selected uniformly from `[0, keyRange)`.
- **`prefilled`**: `true` inserts exactly `keyRange` keys, `0` through `keyRange - 1`, before every JVM warmup iteration
  and every measurement iteration. `false` starts each iteration with an empty map. Prefill and validation occur outside
  the timed interval.
- **`operations`**: Total measured insert-or-replace or insert-or-update calls per measurement iteration,
  `1..100000000`, divided as evenly as possible among workers.
- **`baseSeed`**: Deterministic base seed, `1..Long.MAX_VALUE - 4096`. Worker `i` uses `baseSeed + i`.

### JVM preparation

- **`operationsPerJvmWarmupIteration`**: Total operations in each JVM warmup iteration, `1..100000000`. This budget is
  independent of measured operations. A smaller budget saves time but may provide insufficient JVM preparation.
- **`jvmWarmupIterations`**: Warmup iterations inside every JVM that subsequently measures, `1..100`. Each iteration
  uses a fresh tree and executor. JVM state such as compiled code survives into measurement; tree and executor state do
  not.

### Sampling, preconditioning, and relevance

- **`rounds`**: Measured JVM runs per commit entry, `2..100`. This is the number of paired observations for a
  baseline/candidate comparison.
- **`preconditioningRuns`**: Separate JVM processes executed and discarded before measured rounds, `0..10`.
  Preconditioning may prepare operating-system caches or machine state, but cannot warm compiled code in later JVMs.
- **`minimumRelevantEffectPercent`**: Smallest paired throughput effect considered practically relevant for this
  scenario, with `0 < value <= 100`. This is a project decision, not an external standard. For `5`, the
  practical-equivalence band is `[-5%, +5%]`.

There are no CLI overrides for workload, seed, JVM warmup, rounds, preconditioning, or MRE. This prevents accidental
mutation of calibrated scenarios.

## Terminology

- **Preconditioning run**: Separate discarded JVM process before measured rounds.
- **JVM warmup iteration**: Preparation inside the JVM that subsequently measures.
- **Measurement iteration**: Timed workload producing one result. The runner uses one measurement iteration per measured
  JVM.
- **Round**: One balanced traversal of all commit entries for a scenario. Baseline and candidate observations with the
  same round form a pair.
- **MRE**: Minimum relevant effect configured by `minimumRelevantEffectPercent`.

## Results and Signal

The runner publishes:

- `measurements.csv`: every measured JVM observation and effective profile;
- `summary.csv`: machine-readable statistics;
- `summary.md`: human-readable tables and legend;
- `jfr/<scenario>/...`: present only when JFR diagnostics are enabled.

The summarizer pairs baseline and candidate measurements with the same scenario and round:

```text
pairDeltaPercent = 100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)
```

Signal is read as:

```text
effect/repeatability
```

### Effect

The first part interprets the paired 95% confidence interval relative to the scenario's MRE:

- **`equivalent`**: complete interval inside `[-MRE, +MRE]`;
- **`relevant-improvement`**: complete interval above `+MRE`;
- **`relevant-regression`**: complete interval below `-MRE`;
- **`inconclusive`**: none of the previous conditions is met;
- **`insufficient-data`**: fewer than two complete pairs;
- **`baseline`**: baseline row, because it is not compared with itself.

### Repeatability

The second part is a local interpretation of the row's coefficient of variation, CV:

- **`very-stable`**: `CV <= 1%`;
- **`usable`**: `1% < CV <= 3%`;
- **`noisy`**: `CV > 3%`;
- **`insufficient-data`**: fewer than two successful measurements.

These CV bands are descriptive project conventions, not external benchmark standards. CV remains a diagnostic; paired
effect classification is the primary practical-relevance assessment.

Examples:

- **`equivalent/usable`**: the complete paired interval lies inside the practical-equivalence band, and candidate
  repeatability is usable;
- **`relevant-regression/usable`**: a practically relevant regression was demonstrated, and candidate repeatability is
  usable;
- **`inconclusive/noisy`**: practical relevance remains unresolved, and candidate variation is high.

### What success looks like

For an identical-revision calibration control, a typical successful result is:

```text
equivalent/usable
```

For a real candidate comparison, a clear regression may be:

```text
relevant-regression/usable
```

`inconclusive/noisy` is a statistical result, not a script failure. Inspect the paired interval, individual
measurements, execution order, and correctness status before deciding what to do next.

## CLI reference

```powershell
.\benchmark-commits\run.ps1 `
    -Commits <baseline>,<candidate> `
    -Scenarios <scenario-file>[,<scenario-file>...] `
    [-Repo <repository-root>] `
    [-HarnessSource <AvlTreeCommitsPerformanceComparator.java>] `
    [-WorkRoot <temporary-root>] `
    [-ResultRoot <result-parent>] `
    [-JfrDiagnostics]
```

- **`-Commits`**: Two or more Git revisions. The first is the baseline.
- **`-Scenarios`**: One or more `.properties` paths. Filename without extension is the scenario identity.
- **`-Repo`**: Repository root, default current directory.
- **`-HarnessSource`**: Common benchmark harness, default current checkout's `AvlTreeCommitsPerformanceComparator.java`.
- **`-WorkRoot`**: Temporary clones and logs, default `%TEMP%\general-benchmark`.
- **`-ResultRoot`**: Published result parent, default current directory.
- **`-JfrDiagnostics`**: Records measured JVMs with Java Flight Recorder profile settings. Diagnostic timings are not
  final benchmark evidence.

## Troubleshooting

### `Expected exactly [...] in <scenario>.properties`

The scenario keys do not match the harness. Ensure the scenario contains exactly the current eleven properties and that
the harness, tests, runner, and scenarios come from the same committed state.

### `Missing required field: minimumRelevantEffectPercent`

The runner expects MRE in `BENCHMARK_CONFIG`, but the harness output is older or only one of its configuration-output
blocks was updated. Compile and test the current harness before rerunning.

### `Could not find or load main class .measurementIterations=1`

PowerShell 5.1 passed an unquoted Java `-D` argument incorrectly. In `run.ps1`, the preflight argument must be a quoted
PowerShell string:

```powershell
"-Dbenchmark.measurementIterations=1"
```

### Maven test returns silently

With `mvn -q`, returning to the prompt without an error normally means success.

### `inconclusive/noisy`

The benchmark ran successfully, but the paired interval does not establish practical equivalence, improvement, or
regression, and row-level variation is high. This is not a runner failure.

### Timeout, exception, invalid invariant, or operation mismatch

The measurement is invalid. Inspect its per-run log and `measurements.csv`; do not interpret its throughput as a valid
result.

## Further documentation

- `howToCalibrate.md`: practical identical-revision calibration procedure.
- `methodology.md`: experimental-design and statistical rationale with references.
- `howToJFR.md`: diagnostic workflow for JFR recordings.

## Historical migration notes

The current profile format moved workload and experimental settings out of CLI overrides and into scenario files:

```text
operationsPerWarmupIteration -> operationsPerJvmWarmupIteration
warmupIterations             -> jvmWarmupIterations
runner -Rounds               -> scenario rounds
runner fixed seed 12345      -> scenario baseSeed=12345
runner one discarded run     -> scenario preconditioningRuns=1
practical effect threshold   -> scenario minimumRelevantEffectPercent=5
```

Old system properties `benchmark.operationsPerWarmupIteration`, `benchmark.warmupIterations`, and `benchmark.baseSeed`
are rejected rather than silently ignored.
