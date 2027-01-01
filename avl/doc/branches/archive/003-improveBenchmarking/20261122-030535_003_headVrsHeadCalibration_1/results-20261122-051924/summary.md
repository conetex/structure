# commit benchmark summary

Baseline: `01`

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                             Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,205,427.589 | 1,217,304.318 | 34,770.226 | 2.88% | 1,127,309.619 | 1,237,933.514 |   13.283 | +/-29,073.255 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,229,303.768 | 1,229,811.021 | 12,303.937 | 1.00% | 1,211,149.815 | 1,250,141.500 |   13.017 | +/-10,287.984 |       1.98% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |           2.05% |  1.37% | 2.81 pp | [-0.30%, 4.40%] |                  7 / 1 / 0 | equivalent |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,367,744.292 | 10,375,371.164 | 151,112.321 | 1.46% | 10,145,295.533 | 10,577,238.582 |    3.087 | +/-126,353.137 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,391,623.722 | 10,380,202.895 | 134,919.530 | 1.30% | 10,178,819.918 | 10,623,376.055 |    3.080 | +/-112,813.473 |       0.23% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |           0.24% |  0.48% | 1.33 pp | [-0.87%, 1.35%] |                  6 / 2 / 0 | equivalent |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 330,269.231 | 331,721.429 |  9,081.873 | 2.75% | 314,694.615 | 344,378.485 |   18.180 | +/-5,770.386 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 330,859.804 | 330,261.789 | 10,036.589 | 3.03% | 311,728.229 | 349,445.175 |   18.150 | +/-6,376.987 |       0.18% |              equivalent/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |           0.24% | -1.10% | 3.95 pp | [-2.27%, 2.75%] |                  5 / 7 / 0 | equivalent |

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
