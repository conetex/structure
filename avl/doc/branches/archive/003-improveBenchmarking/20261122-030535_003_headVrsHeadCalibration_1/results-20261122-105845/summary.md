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
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,183,076.604 | 1,171,889.930 | 25,986.895 | 2.20% | 1,158,353.849 | 1,223,243.423 |   13.530 | +/-21,729.040 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,208,001.759 | 1,206,880.297 | 26,585.432 | 2.20% | 1,158,359.610 | 1,248,714.107 |   13.251 | +/-22,229.509 |       2.11% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |           2.14% |  2.28% | 2.90 pp | [-0.28%, 4.57%] |                  5 / 3 / 0 | equivalent |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,327,082.061 | 10,382,958.099 | 141,465.414 | 1.37% | 10,083,157.692 | 10,486,927.373 |    3.099 | +/-118,286.839 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,304,611.529 | 10,391,076.604 | 207,911.165 | 2.02% |  9,806,974.831 | 10,430,026.063 |    3.107 | +/-173,845.704 |      -0.22% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          -0.19% |  0.03% | 2.83 pp | [-2.56%, 2.17%] |                  4 / 4 / 0 | equivalent |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 323,870.606 | 326,367.855 | 12,913.432 | 3.99% | 300,065.545 | 342,355.250 |   18.553 |  +/-8,204.859 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 319,827.549 | 325,375.027 | 16,482.846 | 5.15% | 294,785.276 | 348,627.593 |   18.806 | +/-10,472.772 |      -1.25% |              equivalent/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |          -1.28% | -1.35% | 2.11 pp | [-2.61%, 0.06%] |                  4 / 8 / 0 | equivalent |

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
