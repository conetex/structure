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
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,217,011.723 | 1,224,598.227 | 29,951.746 | 2.46% | 1,151,035.190 | 1,248,217.068 |   13.154 | +/-25,044.265 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,201,754.901 | 1,201,112.995 | 29,395.438 | 2.45% | 1,163,968.107 | 1,235,565.048 |   13.321 | +/-24,579.106 |      -1.25% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          -1.19% | -1.97% | 3.91 pp | [-4.45%, 2.08%] |                  2 / 6 / 0 | equivalent |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |      StdDev |    CV |           Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|--------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,408,112.235 | 10,467,173.129 | 258,707.874 | 2.49% | 9,898,540.578 | 10,741,918.821 |    3.076 | +/-216,319.564 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,325,869.217 | 10,339,531.863 | 220,701.079 | 2.14% | 9,853,261.838 | 10,581,676.405 |    3.100 | +/-184,540.039 |      -0.79% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |          -0.73% | -0.45% | 3.60 pp | [-3.74%, 2.29%] |                  3 / 5 / 0 | equivalent |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 313,214.179 | 315,062.354 | 10,524.533 | 3.36% | 294,065.799 | 333,903.295 |   19.176 | +/-6,687.014 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 319,643.306 | 319,472.839 |  7,566.578 | 2.37% | 310,352.172 | 330,775.454 |   18.781 | +/-4,807.607 |       2.05% |           inconclusive/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |           2.17% |  2.30% | 4.51 pp | [-0.69%, 5.03%] |                  7 / 5 / 0 | inconclusive |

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
