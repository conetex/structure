# commit benchmark summary - 2026-12-01 12:38:23

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '4782200', `
        'c4e88bb' `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-atomic-update.properties', `
        '.\benchmark-commits\scenarios\parallel-replace.properties', `
        '.\benchmark-commits\scenarios\single-create.properties'
```

```text
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-atomic-update operation=insert-or-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-replace operation=insert-or-replace threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-atomic-update

Scenario: [parallel-atomic-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                         Commit | n |     Mean ops/s |         Median |        StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 13,512,148.991 | 13,862,195.522 | 1,040,818.319 | 7.70% | 11,425,174.479 | 14,453,902.215 |    2.382 | +/-870,284.160 |       0.00% |                baseline/noisy |
|       `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` | 8 | 14,041,438.072 | 14,284,063.531 |   505,273.970 | 3.60% | 13,104,662.434 | 14,493,367.360 |    2.282 | +/-422,486.734 |       3.92% |            inconclusive/noisy |

### paired analysis

|                                                    Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
| `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` |     8 |           4.55% |             0.69% |          10.14 pp | [-3.93%, 13.03%] |                  4 / 4 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-atomic-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [14281603.862, 14338413.717, 13142813.466, 14054742.784, 14453902.215, 11425174.479, 13669648.259, 12730893.147]
    line "B [02] c4e88bb" [14076035.4, 13406826.765, 13104662.434, 14290687.317, 14277439.745, 14297610.025, 14493367.36, 14384875.526]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                         Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 1,492,857.527 | 1,489,354.235 | 24,996.519 | 1.67% | 1,446,905.530 | 1,525,856.060 |   10.720 | +/-20,900.933 |       0.00% |               baseline/usable |
|       `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` | 8 | 1,913,048.798 | 1,937,175.581 | 54,127.080 | 2.83% | 1,817,799.605 | 1,958,475.976 |    8.370 | +/-45,258.562 |      28.15% |   relevant-improvement/usable |

### paired analysis

|                                                    Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|-------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` |     8 |          28.15% |            28.83% |           2.96 pp | [25.67%, 30.62%] |                  8 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [1497484.81, 1489689.769, 1483728.932, 1446905.53, 1489018.701, 1525856.06, 1524383.273, 1485793.143]
    line "B [02] c4e88bb" [1941360.973, 1838728.312, 1944770.889, 1817799.605, 1932990.189, 1953404.18, 1916860.26, 1958475.976]
```

## parallel-replace

Scenario: [parallel-replace.properties](../../../../../benchmark-commits/scenarios/parallel-replace.properties)

|                                                                         Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 15,811,837.372 | 15,923,452.503 | 438,679.327 | 2.77% | 15,045,077.638 | 16,381,763.902 |    2.025 | +/-366,803.372 |       0.00% |               baseline/usable |
|       `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` | 8 | 16,390,996.257 | 16,673,648.570 | 880,508.873 | 5.37% | 14,441,546.959 | 17,182,008.804 |    1.958 | +/-736,240.812 |       3.66% |            inconclusive/noisy |

### paired analysis

|                                                    Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` |     8 |           3.77% |             4.69% |           6.91 pp | [-2.00%, 9.54%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-replace measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [16008896.944, 15527232.266, 15458373.378, 16147794.302, 16381763.902, 16087552.482, 15045077.638, 15838008.062]
    line "B [02] c4e88bb" [16721833.913, 16811389.969, 17182008.804, 16942566.658, 16625463.227, 14441546.959, 16578324.059, 15824836.468]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                         Commit |  n |  Mean ops/s |      Median |    StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|---:|------------:|------------:|----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
| `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 12 | 408,565.146 | 410,657.184 | 6,527.711 | 1.60% | 395,866.489 | 416,697.392 |   14.689 | +/-4,147.537 |       0.00% |               baseline/usable |
|       `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` | 12 | 501,809.952 | 503,287.433 | 8,597.207 | 1.71% | 481,868.176 | 517,126.265 |   11.960 | +/-5,462.441 |      22.82% |   relevant-improvement/usable |

### paired analysis

|                                                    Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|-------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] c4e88bb = c4e88bb = perf: stop repair at first unchanged ancestor` |    12 |          22.83% |            22.99% |           1.51 pp | [21.87%, 23.79%] |                 12 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 4782200" [399636.632, 410966.003, 413993.311, 404687.817, 416697.392, 403083.091, 415625.13, 407423.326, 411952.415, 410348.365, 395866.489, 412501.782]
    line "B [02] c4e88bb" [497733.979, 507342.862, 517126.265, 492671.483, 504659.844, 504015.377, 500353.233, 502007.801, 507140.294, 504240.626, 481868.176, 502559.489]
```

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

  **Combined reading:** read both parts together. `equivalent/usable` means the paired CI is fully inside the
  practical-equivalence band AND candidate repeatability is usable. `relevant-regression/usable` means a practically
  relevant regression was demonstrated AND candidate repeatability is usable. `inconclusive/noisy` means practical
  relevance remains unresolved AND candidate repeatability is noisy. The baseline follows the same second-part rules,
  for example `baseline/usable` or `baseline/noisy`.
- **Pair:** baseline and candidate measurements with the same scenario and round. Execution position can differ because
  the runner rotates order.

### paired analysis

Pairing reduces shared session drift by comparing nearby measurements from the same round. It does not remove order
effects or prove independence; the runner's alternating order is still required.

- **Candidate vs baseline:** Candidate commit entry being compared with the baseline named at the top of the report. The
  entry number refers to the original position in `-Commits`; repeated revisions remain separate entries.
- **pairs:** Number of complete rounds containing one successful baseline measurement and one successful candidate
  measurement for this scenario. Incomplete or failed pairs are excluded from paired statistics.
- **Mean pair delta:** Arithmetic mean of all round-level percentage differences:
  `100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)`. Positive values mean the candidate was faster on average;
  negative values mean the candidate was slower.
- **Median pair delta:** Median of the round-level pair deltas. The median is less sensitive than the mean to a small
  number of unusually large positive or negative pairs.
- **Pair delta StdDev:** Sample standard deviation of the round-level pair deltas, measured in percentage points (pp):
  `sqrt(sum((delta - meanDelta)^2) / (pairs - 1))`. This describes how strongly the paired differences vary between
  rounds.
- **95% CI:** Approximate 95% confidence interval for the mean paired delta:
  `Mean pair delta +/- t * StdDev / sqrt(pairs)`. The Student-t multiplier uses `pairs - 1` degrees of freedom. This
  interval is used to determine **Effect**.
- **Positive / negative / zero:** Number of paired rounds in which the candidate was faster than / slower than / exactly
  equal to the baseline. Sign counts show directional consistency but do not replace the confidence interval.
- **Effect:** Interpretation of the paired 95% CI relative to the scenarioâ€™s `minimumRelevantEffectPercent` (MRE):
  `equivalent` when the complete CI lies inside `[-MRE, +MRE]`; `relevant-improvement` when the complete CI lies above
  `+MRE`; `relevant-regression` when the complete CI lies below `-MRE`; otherwise `inconclusive`. With fewer than two
  complete pairs: `insufficient-data`.
- **Measured throughput by round:** Mermaid line chart of measured `ops/s` by round. The ordered text legend lists
  commit entries in the same order in which Mermaid assigns line colors. ASCII series letters provide an additional
  stable textual discriminator in that legend. Lines connect independent JVM observations only to make round-to-round
  movement visible; they do not imply continuous measurement between rounds. The diagram is omitted if an entry has an
  incomplete set of successful rounds.
