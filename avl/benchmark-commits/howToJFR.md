# JFR diagnostic mode for the benchmark runner

`run.ps1` provides the optional switch:

```text
-JfrDiagnostics
```

It records one Java Flight Recorder (JFR) file for every **measured JVM process**. Preflight and preconditioning runs
are not recorded. Normal runs are unchanged when the switch is absent.

The runner uses:

```text
-XX:StartFlightRecording=filename=<absolute-path>,settings=profile,dumponexit=true
```

Each measured JVM executes exactly one scenario. Recordings are stored below the scenario name and identify the fixed
commit-list index, round, and execution position:

```text
jfr/<scenario>/commit-01-round-05-position-01.jfr
```

The runner prints the target path before launching the measured JVM and fails if the expected recording is missing or
empty. The complete `jfr/` directory is published beside `measurements.csv`, `summary.csv`, and `summary.md`.

JFR profile recording can perturb timings. Treat runs with `-JfrDiagnostics` as diagnostic evidence, not as final
performance comparisons.

## Example

JVM warmup, rounds, preconditioning, and MRE come from the scenario profile:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits 943d353,943d353 `
    -Scenarios .\benchmark-commits\scenarios\parallel-existing-keys-16threads-200k-32m.properties `
    -JfrDiagnostics
```

## Select recordings

Use the corresponding rows in `measurements.csv` to select a small comparison set:

- fastest and slowest measured JVM for commit entry 01;
- fastest and slowest measured JVM for commit entry 02.

Do not begin by reviewing every recording. Form a hypothesis from representative fast/slow pairs, then inspect
additional recordings only to test whether the pattern repeats.

## Compare in JDK Mission Control

Review:

- garbage-collection pauses and allocation pressure;
- JIT compilation and deoptimization;
- thread scheduling, parking, and monitor contention;
- safepoints;
- JVM, process, and machine CPU load;
- whether the same fast/slow distinction appears in both commit-entry pairs.

One anomalous recording is weak evidence. Prefer explanations that appear consistently in both fast/slow pairs.

## Interpretation limits

- JFR can reveal JVM and machine-load differences, but may not identify the exact external cause, such as Windows
  scheduling, endpoint security, CPU frequency changes, or thermal throttling.
- Diagnostic timings must not be used as final benchmark evidence.
- After diagnosing and changing a profile, rerun the ordinary identical-revision control without `-JfrDiagnostics`.
