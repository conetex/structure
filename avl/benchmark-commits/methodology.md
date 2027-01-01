# Benchmark methodology

## 1. Purpose and scope

This benchmark harness supports **comparative engineering measurements between Git revisions** of the same Java project.
It is designed to answer questions such as:

> Under a fixed scenario profile and on the same machine, is the candidate revision practically equivalent to,
> materially faster than, or materially slower than the baseline revision?

The harness is not an externally standardized benchmark suite and is not a replacement for JMH or SPEC. JMH is a general
harness for constructing, running, and analysing JVM benchmarks. SPEC publishes standardized benchmark suites with
suite-specific workload and reporting rules. This project uses a repository-specific harness because the measured
operation, correctness validation, commit orchestration, and result format are specific to this codebase.

The method aims for **controlled comparison with quantified uncertainty**, not exact reproducibility of absolute
throughput. Two executions of identical code are not expected to produce identical timings.

## 2. Why Java performance needs repeated measurements

Java performance is affected by several non-deterministic or history-dependent mechanisms:

- Just-in-Time compilation and optimization;
- garbage collection and allocation behavior;
- thread scheduling and synchronization;
- memory placement and operating-system state;
- CPU frequency, thermal state, and competing machine load;
- differences between separate JVM invocations.

Georges, Buytaert, and Eeckhout show that common practices such as reporting only the best, second-best, worst, or an
unqualified mean can be misleading. They advocate repeated measurements and confidence intervals to represent run-to-run
uncertainty in Java performance evaluation.

For that reason, this harness:

- runs every measured observation in a separate JVM;
- performs JVM warmup within every measured JVM;
- retains every valid measured observation;
- reports variation and confidence intervals;
- never selects only the fastest observation.

## 3. Experimental unit and hierarchy

The **experimental unit** is one measured JVM process for one commit entry and one scenario.

Within that JVM:

1. The scenario profile is loaded and validated.
2. The configured JVM warmup iterations run.
3. Every warmup iteration uses a fresh tree and executor.
4. A fresh tree and executor are created for the measurement iteration.
5. Exactly one measurement iteration is timed.
6. Correctness and invariants are validated outside the timed interval.
7. The JVM exits.

This separation prevents several measurement iterations from sharing mutable tree state. JVM state such as compiled
machine code can survive from warmup into measurement, while tree and executor state do not.

### Preconditioning is not JVM warmup

A **preconditioning run** is a separate JVM process executed before measured rounds and then discarded. It may prepare
machine-level or operating-system state, such as file-system caches, class-file caches, page caches, or CPU power state.
It cannot warm compiled code in later JVM processes.

A **JVM warmup iteration** runs inside the same JVM that subsequently performs the measurement. It can therefore prepare
JIT-compiled code and JVM-internal state for that measurement.

The distinction is important: preconditioning and JVM warmup address different possible sources of variation and must
not be treated as interchangeable.

## 4. A scenario is a complete benchmark profile

A scenario file defines the complete calibrated protocol:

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

# Sampling, preconditioning, and practical relevance
rounds=8
preconditioningRuns=1
minimumRelevantEffectPercent=5
```

The profile includes three conceptually distinct groups:

1. **Measured workload**: what is exercised during the timed interval.
2. **JVM and machine preparation**: what happens before measurement.
3. **Experimental design**: how many observations are collected and which effect size matters.

Keeping these values in one immutable profile prevents a calibrated scenario from being silently changed through CLI
overrides.

## 5. Blocking and paired analysis

### 5.1 Why measurements are paired

Machine state can drift during a benchmark session. Examples include changing background load, temperature, CPU
frequency, cache state, and operating-system activity. Comparing one large group of baseline runs with a later group of
candidate runs would confound revision effects with session order.

The runner therefore organizes measurements into **rounds**. Each round contains one observation for every commit entry.
For a baseline and one candidate, one round forms one pair:

```text
round 1: baseline, candidate
round 2: candidate, baseline
round 3: candidate, baseline
round 4: baseline, candidate
...
```

The order rotates and reverses so that commit entries are exposed to execution positions in a balanced way.

This is an application of the experimental-design principle of **blocking**. NIST describes blocking as comparing
treatments within relatively homogeneous blocks to reduce experimental error from nuisance factors. Here, the round acts
as a temporal block. The revision is the factor of interest; short-term machine and session state are nuisance factors.

The design is balanced and deterministic, not fully randomized. A round is only an approximation of homogeneous machine
state. Pairing can reduce shared drift; it cannot eliminate order effects, thermal effects, external load, or
dependencies between successive JVM processes.

### 5.2 Pair delta

For every scenario, candidate, and round, the summarizer calculates:

```text
pairDeltaPercent = 100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)
```

Interpretation:

- positive: candidate was faster in that round;
- negative: candidate was slower in that round;
- zero: equal measured throughput in that round.

The report summarizes the paired deltas using:

- number of complete pairs;
- mean paired delta;
- median paired delta;
- sample standard deviation of paired deltas;
- paired 95% confidence interval;
- positive, negative, and zero pair counts.

Kalibera and Jones argue that performance changes should be reported together with uncertainty in the effect size,
rather than only as separate means or a point estimate. The paired percentage delta is the project’s practical
effect-size representation.

## 6. Paired confidence interval

For `n` complete paired deltas `d_i`, the summarizer calculates:

```text
meanDelta = mean(d_i)
pairedStdDev = sample standard deviation of d_i
standardError = pairedStdDev / sqrt(n)
paired95CI = meanDelta +/- t(0.975, n - 1) * standardError
```

The Student-t multiplier is used because the population variance is unknown and the number of pairs is usually small.

The interval describes uncertainty around the **mean paired percentage delta under the assumptions of this model**. It
is not a guarantee that 95% of future observations fall inside the interval.

Important limitations include:

- paired deltas may not be fully independent;
- distributions may be non-normal, especially with few pairs;
- workstation disturbances may create multimodal data;
- the deterministic schedule is balanced but not randomized;
- a small number of rounds gives limited sensitivity.

The mean, median, sign counts, individual measurements, and execution order remain important context. The confidence
interval must not be interpreted in isolation.

## 7. Practical relevance and equivalence

### 7.1 Why “not statistically different” is not equivalence

A confidence interval that includes zero does not demonstrate that two revisions are practically equivalent. A very wide
interval can include zero while also permitting large regressions and improvements.

The scenario therefore defines a **minimum relevant effect**:

```properties
minimumRelevantEffectPercent=5
```

For an MRE of 5%, effects between -5% and +5% are considered practically equivalent for that scenario.

The MRE is an engineering decision based on the smallest change worth acting on. It is not derived from CV and is not an
external standard. A scenario intended to detect small regressions may use a smaller MRE, but then needs enough
observations and sufficiently low variation to support that sensitivity.

### 7.2 Effect classification

Let the paired 95% confidence interval be `[lower, upper]` and the configured threshold be `MRE`:

- **`equivalent`** when `lower >= -MRE` and `upper <= +MRE`;
- **`relevant-improvement`** when `lower > +MRE`;
- **`relevant-regression`** when `upper < -MRE`;
- **`inconclusive`** otherwise;
- **`insufficient-data`** with fewer than two complete pairs.

Examples for `MRE = 5%`:

| Paired 95% CI | Classification         | Interpretation                                                      |
|---------------|------------------------|---------------------------------------------------------------------|
| `[-3%, +2%]`  | `equivalent`           | Complete interval lies inside the practical-equivalence band.       |
| `[+6%, +9%]`  | `relevant-improvement` | Complete interval lies beyond the positive relevance boundary.      |
| `[-9%, -6%]`  | `relevant-regression`  | Complete interval lies beyond the negative relevance boundary.      |
| `[-7%, +1%]`  | `inconclusive`         | Interval includes practically relevant regression and equivalence.  |
| `[-2%, +7%]`  | `inconclusive`         | Interval includes equivalence and practically relevant improvement. |
| `[-8%, +8%]`  | `inconclusive`         | Interval permits relevant effects in both directions.               |

### 7.3 Relationship to equivalence testing

The logic is related to formal equivalence testing because it uses predefined equivalence bounds instead of interpreting
failure to show a difference as evidence of equality.

However, the implementation is **not TOST**. Conventional Two One-Sided Tests at `alpha = 0.05` correspond to checking a
90% confidence interval against the equivalence bounds. This project deliberately uses the more conservative local rule
that a **95% confidence interval** must fit fully inside the MRE band.

The report therefore uses the label `equivalent` as a project-defined confidence-interval containment classification,
not as a claim that a formal TOST procedure was executed.

## 8. Repeatability and coefficient of variation

For each commit entry and scenario, the report computes:

```text
CV = 100 * sampleStdDev(opsPerSecond) / mean(opsPerSecond)
```

CV expresses standard deviation relative to the mean and allows variation to be compared across scenarios with different
throughput levels.

The report’s repeatability labels are local conventions:

- **`very-stable`**: `CV <= 1%`;
- **`usable`**: `1% < CV <= 3%`;
- **`noisy`**: `CV > 3%`;
- **`insufficient-data`**: fewer than two successful measurements.

These thresholds are not JMH, SPEC, ISO, or NIST standards. They provide a compact diagnostic vocabulary for this
project.

CV is not the primary effect decision:

- low CV does not prove equivalence;
- high CV does not automatically invalidate an effect assessment;
- a noisy baseline matters even if the candidate row is usable;
- paired analysis can remain informative when independent entry CV is elevated by shared session drift.

## 9. Combined Signal

The report combines the two dimensions as:

```text
effect/repeatability
```

Examples:

- **`equivalent/usable`**: the paired interval is fully inside the practical-equivalence band, and candidate
  repeatability is usable;
- **`relevant-regression/usable`**: a practically relevant regression was demonstrated, and candidate repeatability is
  usable;
- **`inconclusive/noisy`**: practical relevance remains unresolved, and candidate variation is high;
- **`baseline/usable`**: baseline row with usable repeatability.

The slash means both statements apply. Repeatability does not replace the paired effect classification, and effect
classification does not hide variation.

## 10. Calibration with identical revisions

Calibration runs list the same fixed commit twice:

```powershell
.\benchmark-commits\run.ps1 `
    -Commits 943d353,943d353 `
    -Scenarios .\benchmark-commits\scenarios\parallel-existing-keys-16threads-200k-32m.properties
```

Because production code is identical, the expected implementation effect is zero. This provides a negative control for
the measurement method.

A scenario is a promising calibration candidate when repeated fresh sessions show:

- `equivalent` paired effect;
- the entire paired 95% confidence interval within `[-MRE, +MRE]`;
- no persistent one-sided sign pattern;
- acceptable observed variation for the intended use;
- workload semantics that still represent the intended engineering question.

Calibration must not continue only until one favorable session appears. A promising configuration is repeated unchanged
in fresh sessions before it is frozen.

Calibration establishes sensitivity only down to the configured MRE under the tested environment. It does not prove
universal equivalence, absolute reproducibility, or transferability to another machine, JDK, workload, thread count, or
harness revision.

## 11. Why order is balanced

Execution position can affect performance through cache state, CPU power state, process startup effects, or external
activity. The runner changes order between rounds so that one commit does not always execute first or last.

For two commit entries, the sequence alternates exposure across positions. For more entries, the runner rotates and
reverses the sequence. The report records `round` and `position`, allowing order-related patterns to be inspected.

Balanced order is not the same as randomization. Deterministic order improves repeatability and auditability, while
randomization can offer stronger protection against unknown systematic trends. The current design chooses deterministic
balance as an engineering trade-off. Persistent order effects must still be investigated.

## 12. Correctness and failed measurements

A throughput number is accepted only when the run satisfies the benchmark’s correctness checks:

- requested and executed operation counts match;
- expected final-size bounds hold;
- tree validation succeeds;
- no timeout occurs;
- no exception is recorded;
- executor shutdown completes.

Failed measurements are not converted into low throughput values or silently included in statistics. The failure remains
visible in logs and measurement status.

Correctness validation, prefill, and final tree validation occur outside the timed interval. The timed interval contains
only the configured concurrent insert/create-or-update operations.

## 13. JFR diagnostics

Java Flight Recorder is used only after repeated ordinary control sessions show unexplained instability. The diagnostic
workflow compares representative fast and slow JVM recordings for both commit entries.

JFR can reveal differences in:

- garbage collection and allocation;
- compilation and deoptimization;
- thread scheduling, parking, and monitor contention;
- safepoints;
- JVM, process, and machine CPU load.

JFR profile recording can perturb execution. JFR-enabled timings are therefore diagnostic evidence and are not used as
final benchmark results. After a hypothesis-driven profile change, calibration returns to ordinary runs without JFR.

## 14. Threats to validity

### Internal validity

Possible confounders include:

- process order;
- machine-load drift;
- CPU frequency and thermal state;
- endpoint-security activity;
- garbage collection and compilation timing;
- dependencies between successive JVM processes;
- unobserved operating-system activity.

Pairing, order balancing, preconditioning, warmup, repeated JVMs, and JFR diagnostics reduce or expose some of these
risks but cannot eliminate them.

### Statistical conclusion validity

Risks include:

- too few pairs;
- non-normal or multimodal paired deltas;
- confidence intervals that are too wide for the configured MRE;
- repeated tuning based on observed outcomes;
- multiple candidates or scenarios increasing the probability of chance findings.

When many candidates or scenarios are compared, results should be treated as exploratory unless multiple-comparison
handling or independent confirmation is added.

### Construct validity

A stable scenario can still measure the wrong thing. For example:

- reducing threads may improve repeatability but remove intended saturation;
- increasing operations on an initially empty tree changes occupancy and the create/update mix;
- reducing key range changes contention;
- setting `prefilled=true` changes the benchmark from tree growth to updates of existing keys.

Scenario semantics must therefore be documented alongside statistical quality.

### External validity

Results apply to the tested:

- source revisions;
- scenario profile;
- harness version;
- JDK and JVM options;
- operating system;
- hardware and machine state.

Results are not automatically transferable to production traffic, another workstation, another JDK, or another
concurrency level.

## 15. Reproducibility and traceability

Git provides traceability for committed harness code, scenario profiles, scripts, documentation, and benchmark results.
Meaningful benchmark sessions should use a committed harness and fixed commit hashes.

Performance measurements are not expected to reproduce exactly. The goal is reproducibility of the **procedure and
interpretation**, including:

- the same scenario profile;
- the same commit identities;
- the same measurement protocol;
- the same statistical calculations;
- explicit uncertainty and practical relevance bounds.

## 16. References

1. Andy Georges, Dries Buytaert, and Lieven Eeckhout. **Statistically Rigorous Java Performance Evaluation.** OOPSLA
   2007. Describes sources of Java performance non-determinism and argues for repeated measurements and confidence
   intervals.  
   <https://backoffice.biblio.ugent.be/download/417084/448219>

2. Andy Georges, Dries Buytaert, and Lieven Eeckhout. **Adding Rigorous Statistics to the Java Benchmarker’s Toolbox.**
   Summarizes the risks of common reporting practices and advocates confidence intervals.  
   <https://www.researchgate.net/profile/Andy-Georges/publication/221321931_Adding_rigorous_statistics_to_the_Java_benchmarker%27s_toolbox/links/54b7d38c0cf2c27adc472dd2/Adding-rigorous-statistics-to-the-Java-benchmarkers-toolbox.pdf>

3. Tomas Kalibera and Richard E. Jones. **Quantifying Performance Changes with Effect Size Confidence Intervals.** ACM
   Transactions on Modeling and Computer Simulation, 2020. Develops rigorous methods for quantifying uncertainty in
   relative performance changes.  
   <https://ar5iv.labs.arxiv.org/html/2007.10899>

4. NIST/SEMATECH. **e-Handbook of Statistical Methods: Randomized Block Designs.** Explains blocking as a method for
   reducing experimental error from nuisance factors.  
   <https://www.itl.nist.gov/div898/handbook/pri/section3/pri332.htm>

5. Mara, C. A., and Cribbie, R. A. **Paired-Samples Tests of Equivalence.** Communications in Statistics: Simulation and
   Computation, 41 (10), 1928–1943, 2012. DOI: `10.1080/03610918.2011.626545`.

6. TOSTER documentation. **Paired and Two One-Sided Tests for Equivalence Testing.** Practical documentation of explicit
   equivalence bounds and paired equivalence procedures.  
   <https://aaroncaldwell.us/TOSTERpkg/reference/TOSTpaired.html>  
   <https://aaroncaldwell.us/TOSTERpkg/reference/t_TOST.html>

7. OpenJDK. **Java Microbenchmark Harness (JMH).** General-purpose harness for building, running, and analysing JVM
   benchmarks.  
   <https://openjdk.org/projects/code-tools/jmh/>

8. Standard Performance Evaluation Corporation. **SPEC Benchmarks and Tools.** Standardized benchmark suites with
   suite-specific workload and reporting rules.  
   <https://www.spec.org/benchmarks.html>

## 17. Related project documentation

- `../../readme.md`: operation, scenario format, CLI, and report interpretation;
- `howToCalibrate.md`: practical calibration loop;
- `howToJFR.md`: diagnostic workflow for JFR recordings.
