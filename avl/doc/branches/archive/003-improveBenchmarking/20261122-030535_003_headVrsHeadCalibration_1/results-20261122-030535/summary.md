# commit benchmark summary

Baseline: `01`

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                             Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,026,455.944 | 1,016,064.920 | 142,605.142 | 13.89% |   883,909.942 | 1,237,892.560 |   15.846 | +/-119,239.827 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,118,143.862 | 1,096,806.508 |  71,130.451 |  6.36% | 1,046,725.479 | 1,253,828.536 |   14.358 |  +/-59,475.995 |       8.93% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          10.04% |  8.72% | 9.88 pp | [1.78%, 18.30%] |                  7 / 1 / 0 | inconclusive |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,802,721.821 | 10,835,438.448 | 236,901.665 | 2.19% | 10,303,514.822 | 11,032,743.770 |    2.963 | +/-198,086.220 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,615,804.924 | 10,619,631.408 | 271,597.918 | 2.56% | 10,060,183.476 | 11,024,803.741 |    3.016 | +/-227,097.623 |      -1.73% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          -1.71% | -2.31% | 2.44 pp | [-3.75%, 0.33%] |                  2 / 6 / 0 | equivalent |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 381,440.353 | 386,627.873 | 13,636.921 | 3.58% | 358,032.604 | 395,348.978 |   15.749 |  +/-8,664.544 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 372,690.308 | 376,626.986 | 17,390.403 | 4.67% | 331,351.527 | 391,703.833 |   16.133 | +/-11,049.410 |      -2.29% |              equivalent/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |          -2.25% | -0.73% | 4.26 pp | [-4.95%, 0.46%] |                  4 / 8 / 0 | equivalent |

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
