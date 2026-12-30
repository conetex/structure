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
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,204,228.690 | 1,205,778.156 | 21,377.046 | 1.78% | 1,174,841.817 | 1,238,327.726 |   13.290 | +/-17,874.497 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 1,205,519.580 | 1,212,934.663 | 35,687.391 | 2.96% | 1,161,005.963 | 1,249,744.154 |   13.283 | +/-29,840.147 |       0.11% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |           0.12% |  0.06% | 2.85 pp | [-2.27%, 2.50%] |                  4 / 4 / 0 | equivalent |

## parallel-update

Scenario: [parallel-update.properties](../../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                             Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,363,440.783 | 10,380,820.632 | 177,015.071 | 1.71% | 10,066,396.694 | 10,623,015.280 |    3.089 | +/-148,011.819 |       0.00% |               baseline/usable |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 8 | 10,478,951.256 | 10,485,759.418 | 140,557.719 | 1.34% | 10,215,438.816 | 10,650,936.653 |    3.054 | +/-117,527.867 |       1.11% |             equivalent/usable |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |          95% CI | Positive / negative / zero |     Effect |
|---------------------------------------------------:|------:|----------------:|-------:|--------:|----------------:|---------------------------:|-----------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |     8 |           1.14% |  1.35% | 2.39 pp | [-0.86%, 3.15%] |                  5 / 3 / 0 | equivalent |

## single-create

Scenario: [single-create.properties](../../../../../../benchmark-commits/scenarios/single-create.properties)

|                                             Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 291,626.078 | 269,992.220 | 48,298.734 | 16.56% | 246,315.978 | 374,068.378 |   21.032 | +/-30,687.758 |       0.00% |                baseline/noisy |
| `[02] HEAD = 9de6d28 = docs: add single szenarios` | 12 | 305,655.372 | 283,519.185 | 48,014.355 | 15.71% | 255,181.309 | 378,202.431 |   20.044 | +/-30,507.072 |       4.81% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |           95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|-------:|---------:|-----------------:|---------------------------:|-------------:|
| `[02] HEAD = 9de6d28 = docs: add single szenarios` |    12 |           6.32% |  4.08% | 19.02 pp | [-5.76%, 18.40%] |                  8 / 4 / 0 | inconclusive |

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
