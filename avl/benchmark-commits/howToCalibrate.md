# How to calibrate a benchmark scenario

This document describes the calibration procedure. For the statistical and experimental-design rationale,
see [methodology.md](methodology.md).

## Purpose

Calibration determines whether a scenario produces repeatable and sufficiently sensitive comparisons on the target
machine. It does **not** tune a scenario until one favorable run appears, and it does not prove that two implementations
are equal.

A scenario is a complete calibrated benchmark profile containing:

- measured workload;
- deterministic input sequence;
- JVM warmup;
- preconditioning;
- sampling plan;
- minimum relevant effect.

Calibration uses the **same commit listed twice**. The expected implementation difference is zero. This control tests
the measurement method and scenario, not application performance.

## Prerequisites

- Commit the harness, runner, summarizer, scenarios, tests, and documentation before meaningful calibration runs.
- Use one fixed commit hash in both positions. Do not use `HEAD` if the repository may change during calibration.
- Keep the machine, JDK, Maven version, Windows power mode, and general system conditions consistent.
- Do not enable `-JfrDiagnostics` for ordinary calibration runs. JFR can perturb timings.
- Close avoidable CPU-heavy applications.
- Do not selectively discard slow or fast measurements.

## Scenario profile

```properties
# Measured workload
threads=16
keyRange=200000
prefilled=true
operations=32000000
baseSeed=12345

# JVM preparation
operationsPerJvmWarmupIteration=1000000
jvmWarmupIterations=2

# Sampling, preconditioning, and relevance
rounds=8
preconditioningRuns=1
minimumRelevantEffectPercent=5
```

The scenario filename identifies the complete profile. Changing any property creates a different scenario and should use
a distinct, descriptive filename during calibration.

`minimumRelevantEffectPercent=5` means that throughput changes smaller than 5% are treated as practically equivalent
when the complete paired 95% confidence interval fits inside `[-5%, +5%]`.

## Terminology

- **Preconditioning run**: Separate JVM process executed and discarded before measured rounds. It may prepare
  operating-system caches and machine state, but cannot warm compiled code in later JVMs.
- **JVM warmup iteration**: Preparation inside a JVM that subsequently produces a measurement. Every iteration uses a
  fresh tree and executor; JVM state such as compiled code survives into measurement.
- **Measurement iteration**: Timed workload producing one result. The runner performs one measurement iteration per
  measured JVM.
- **Round**: One balanced traversal of all commit entries for one scenario. Baseline and candidate measurements with the
  same round form a pair.
- **MRE**: Minimum relevant effect configured by `minimumRelevantEffectPercent`.

## Start with a control run

Use the same fixed commit twice:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits 943d353,943d353 `
    -Scenarios .\benchmark-commits\scenarios\parallel-existing-keys-16threads-200k-32m.properties
```

The runner rotates execution order. The commit-list index remains stable while `position` shows execution order within a
round.

## Read the result

### Signal

Signal is read as:

```text
effect/repeatability
```

#### Effect

Effect comes from the paired 95% confidence interval relative to the scenario's MRE:

- **`equivalent`**: Complete interval inside `[-MRE, +MRE]`.
- **`relevant-improvement`**: Complete interval above `+MRE`.
- **`relevant-regression`**: Complete interval below `-MRE`.
- **`inconclusive`**: None of the previous conditions is met.
- **`insufficient-data`**: Fewer than two complete pairs.

For identical revisions, the target is `equivalent`. An interval that merely includes zero can still be too wide and is
then `inconclusive`.

#### Repeatability

Repeatability is a local interpretation of the corresponding row's CV:

- **`very-stable`**: `CV <= 1%`
- **`usable`**: `1% < CV <= 3%`
- **`noisy`**: `CV > 3%`
- **`insufficient-data`**: Fewer than two successful measurements

These bands are descriptive project conventions, not external standards. CV is diagnostic and is not by itself the
calibration gate.

Typical control results:

- **`equivalent/usable`** or **`equivalent/very-stable`**: desired.
- **`inconclusive/usable`**: the measurement may be repeatable, but sensitivity is insufficient for the configured MRE.
- **`equivalent/noisy`**: practical equivalence is demonstrated for this session, but row-level variation deserves
  attention.
- **`relevant-improvement/*`** or **`relevant-regression/*`** for identical revisions: false-positive control result
  that must be investigated.

### Paired analysis

For each round:

```text
pair delta % = 100 * (candidate ops/s / baseline ops/s - 1)
```

Inspect:

- mean and median paired delta;
- standard deviation of paired deltas;
- paired 95% confidence interval;
- positive, negative, and zero pair counts;
- whether unusual runs cluster by round or execution position.

For identical revisions, paired signs should not show a persistent one-sided pattern across repeated sessions. The
complete paired interval must fit inside `[-MRE, +MRE]` to classify the effect as `equivalent`.

### Per-entry repeatability

Inspect CV for **both** commit entries. A candidate's repeatability label does not make the whole control stable when
the baseline is noisy.

Do not remove individual measurements merely because they look unusual. First examine execution order, session drift,
garbage collection, compilation, external load, CPU saturation, and thermal effects.

## Calibration loop

### 1. Establish a meaningful workload

Choose workload properties that represent the behavior of interest:

- `threads` represents intended concurrency, not the largest value the machine can start;
- `keyRange` represents key space and contention;
- `prefilled` distinguishes tree growth from updates of existing keys;
- `operations` determines measured duration and, for initially empty trees, affects occupancy and the create/update mix;
- `baseSeed` fixes the generated key sequence;
- `minimumRelevantEffectPercent` states the smallest change that matters for this scenario.

Do not optimize solely for low CV if the resulting workload no longer represents the intended behavior.

### 2. Run the initial control

Start with at least `rounds=8` for calibration. Three rounds are suitable for installation smoke tests, not for judging
benchmark quality.

### 3. Change one property at a time

Use observed evidence to choose the next change.

#### Measurement interval too short

Symptoms:

- measured durations are very short;
- fixed overhead and brief disturbances dominate;
- CV or paired interval width is high in otherwise healthy runs.

Action:

- increase `operations` while keeping other properties fixed;
- use a new scenario filename;
- remember that this changes occupancy and create/update mix for an initially empty structure.

#### CPU saturation or scheduling noise

Symptoms:

- high thread count;
- machine CPU near 100%;
- JFR shows similar GC/JIT behavior across fast and slow runs but differing CPU availability;
- more workers do not materially increase useful throughput.

Action:

- reduce `threads` while keeping measured work substantial;
- treat the lower-thread profile as a comparative scenario;
- retain the high-thread profile separately as a saturation or stress scenario.

#### Possible insufficient JVM preparation

Symptoms:

- early measured JVMs consistently differ from later ones;
- JFR shows significant compilation or deoptimization during slow measurements;
- repetition suggests a persistent effect rather than one favorable session.

Change one at a time:

- increase `operationsPerJvmWarmupIteration`; or
- increase `jvmWarmupIterations`.

More JVM warmup is not automatically better. It increases runtime and may not address environmental variation.

#### Possible session drift

Symptoms:

- both identical entries slow down or speed up through the session;
- paired analysis remains relatively stable while independent CV is higher;
- no consistent position effect is visible.

Action:

- retain paired analysis as the primary effect assessment;
- repeat the unchanged profile in a fresh session;
- inspect machine load before changing workload again.

### 4. Repeat promising configurations unchanged

A profile is not calibrated because one session looks good. After reaching an `equivalent` paired effect, repeat the
exact profile in fresh sessions. Do not tune between confirmation sessions.

### 5. Freeze the profile

A practical acceptance rule is:

- repeated fresh identical-revision sessions classify the effect as `equivalent`;
- the complete paired 95% confidence interval lies inside `[-MRE, +MRE]`;
- paired signs do not show a persistent one-sided pattern;
- CV and repeatability labels are reviewed as diagnostics;
- workload properties still represent the intended behavior.

Commit the calibrated scenario file. Future comparisons should use that file unchanged.

## When to use JFR

Use JFR after repeated control sessions show unexplained instability and ordinary changes have not isolated the cause:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits 943d353,943d353 `
    -Scenarios .\benchmark-commits\scenarios\parallel-existing-keys-16threads-200k-32m.properties `
    -JfrDiagnostics
```

Select a small comparison set from `measurements.csv`:

- fastest and slowest run for commit entry 01;
- fastest and slowest run for commit entry 02.

Compare in JDK Mission Control:

- garbage-collection pauses and allocation pressure;
- JIT compilation and deoptimization;
- thread scheduling, parking, and monitor contention;
- safepoints;
- JVM, process, and machine CPU load.

Look for a pattern appearing in both fast/slow pairs. One anomalous recording is weak evidence. JFR timings are
diagnostic and must not be used as final benchmark evidence.

## Smoke profiles versus calibrated profiles

A smoke profile verifies installation, parsing, cloning, scheduling, measurement collection, MRE propagation, summary
generation, and cleanup. It may use only three rounds and tens of milliseconds of measured work.

High CV and an `inconclusive` effect are acceptable for a smoke profile. Do not use a smoke profile for
implementation-performance conclusions.

## Multiple scenarios

The runner executes each selected scenario independently. Each profile defines its own:

- workload;
- seed;
- JVM warmup;
- rounds;
- preconditioning;
- MRE.

Calibrate every scenario separately before combining scenarios in a normal comparison command.

## What calibration establishes

Calibration establishes that a scenario is useful for comparative measurements on the target environment with the
current harness and protocol.

Calibration does not establish:

- exact reproducibility of absolute timings;
- equality of two implementations;
- freedom from operating-system or thermal effects;
- sensitivity to effects smaller than the configured MRE;
- transferability to another machine, JDK, thread count, workload, or profile.

Treat calibration as empirical evidence with explicit limits, not as a permanent guarantee.
