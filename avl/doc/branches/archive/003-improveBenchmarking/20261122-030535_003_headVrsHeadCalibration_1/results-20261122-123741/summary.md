# commit benchmark summary

Baseline: `01`

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                             Commit | n |  Mean ops/s |      Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|------------:|------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 943,265.915 | 990,436.425 | 222,639.442 | 23.60% | 596,627.035 | 1,205,717.737 |   18.054 | +/-186,160.808 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 849,241.456 | 908,490.053 | 179,957.965 | 21.19% | 594,353.835 | 1,045,694.975 |   19.709 | +/-150,472.531 |      -9.97% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |           95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|---------:|-----------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          -8.30% | -5.58% | 13.38 pp | [-19.50%, 2.89%] |                  1 / 7 / 0 | inconclusive |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |        StdDev |     CV |           Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|--------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,219,076.039 | 10,080,423.210 |   388,312.859 |  3.80% | 9,768,142.157 | 10,773,493.032 |    3.135 |   +/-324,689.260 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 |  8,507,444.960 |  9,256,463.182 | 1,809,915.235 | 21.27% | 5,960,913.841 | 10,326,773.648 |    3.932 | +/-1,513,367.445 |     -16.75% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |            95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|---------:|------------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |         -16.43% | -9.88% | 19.04 pp | [-32.35%, -0.51%] |                  2 / 6 / 0 | inconclusive |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 324,047.338 | 325,364.001 | 39,308.579 | 12.13% | 261,171.491 | 377,075.231 |   18.774 | +/-24,975.648 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 323,409.406 | 331,700.842 | 32,557.738 | 10.07% | 274,655.605 | 366,754.912 |   18.732 | +/-20,686.339 |      -0.20% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |          95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|---------:|----------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |           0.44% | -2.11% | 10.01 pp | [-5.92%, 6.80%] |                  4 / 8 / 0 | inconclusive |

## legend

- **Commit:** input entry number, requested revision, resolved Git commit hash and commit subject. The first entry is
  the baseline. Repeated revisions remain separate entries.
- **n:** number of successful measured runs per entry and scenario. Each run uses a separate Java Virtual Machine (JVM).
  Warmup runs are excluded.
- **Mean ops/s:** arithmetic mean throughput, in operations per second (ops/s).
- **Median:** middle sorted throughput, or the average of the two middle values for an even number of runs; in ops/s.
- **StdDev:** sample standard deviation of throughput, in ops/s: `sqrt(sum((x - Mean)^2) / (n - 1))`.
- **CV:** coefficient of variation: `100 * StdDev / Mean`, in percent. CV is descriptive. The repeatability labels are
  local project conventions, not external benchmark standards.
- **Min / Max:** lowest / highest measured throughput, in ops/s.
- **Mean sec:** average measured elapsed time in seconds, excluding warmup, prefill, validation and total Maven/process
  duration.
- **95% CI:** approximate 95% confidence interval (CI) for mean throughput, shown as a half-width:
  `Mean +/- t * StdDev / sqrt(n)`. `t` is the Student-t multiplier. This per-entry interval is descriptive; the first
  part of Signal uses the paired confidence interval instead.
- **vs baseline:** unpaired percentage difference of the two entry means: `100 * (candidateMean / baselineMean - 1)`.
  This value is descriptive; the first part of Signal comes from paired analysis.
- **Signal:** the combined result `effect/repeatability`.
    - **First part, effect:** interpretation of the paired 95% CI relative to the scenario's
      `minimumRelevantEffectPercent` (MRE).
        - `equivalent`: the complete paired CI lies inside `[-MRE, +MRE]`.
        - `relevant-improvement`: the complete paired CI lies above `+MRE`.
        - `relevant-regression`: the complete paired CI lies below `-MRE`.
        - `inconclusive`: none of the three conditions above is met.
        - `insufficient-data`: fewer than two complete pairs. The baseline entry uses `baseline` because it is not
          compared with itself.
    - **Second part, repeatability:** local interpretation of the CV of the same table row. `very-stable` means CV <=
      1%; `usable` means 1% < CV <= 3%; `noisy` means CV > 3%. With fewer than two successful measured runs:
      `insufficient-data`.
    - **Combined reading:** read both parts together. `equivalent/usable` means the paired CI is fully inside the
      practical-equivalence band AND candidate repeatability is usable. `relevant-regression/usable` means a practically
      relevant regression was demonstrated AND candidate repeatability is usable. `inconclusive/noisy` means practical
      relevance remains unresolved AND candidate repeatability is noisy. The baseline follows the same second-part
      rules, for example `baseline/usable` or `baseline/noisy`.
- **Pair:** baseline and candidate measurements with the same scenario and round. Execution position can differ because
  the runner rotates order.
- **Pair delta:** `100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)` for one paired round. Positive means the
  candidate was faster in that round. Percentage point (pp) is the unit for the standard deviation of these percentage
  deltas.
- **Paired 95% CI:** `Mean pair delta +/- t * StdDev pair delta / sqrt(pairs)`. This interval supplies the first, effect
  part of Signal.
- **MRE:** `minimumRelevantEffectPercent` from the scenario profile. It is the smallest performance effect treated as
  practically relevant for that scenario. It is a project decision, not an external standard.
- **Positive / negative / zero:** number of paired rounds in which the candidate was faster / slower / exactly equal to
  the baseline.
- Pairing reduces shared session drift by comparing nearby measurements from the same round. It does not remove order
  effects or prove independence; the runner's alternating order is still required.
