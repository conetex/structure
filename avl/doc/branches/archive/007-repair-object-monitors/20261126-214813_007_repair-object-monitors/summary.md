# commit benchmark summary - 2026-11-27 07:50:49

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '006_structural-marking-derived-from-version-parity', `
        'perf/repair-object-monitors', `
        'perf/repair-object-monitors', `
        '006_structural-marking-derived-from-version-parity' `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties'
```

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                                                        Commit | n |    Mean ops/s |        Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,159,771.724 | 1,256,613.568 | 225,097.000 | 19.41% | 781,053.249 | 1,359,367.405 |   14.383 | +/-188,215.705 |       0.00% |                baseline/noisy |
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 8 | 1,238,140.089 | 1,293,619.604 | 321,827.698 | 25.99% | 817,562.422 | 1,571,783.129 |   13.777 | +/-269,097.443 |       6.76% |            inconclusive/noisy |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 8 | 1,266,040.587 | 1,252,233.561 | 271,201.282 | 21.42% | 866,989.552 | 1,571,959.404 |   13.193 | +/-226,765.974 |       9.16% |            inconclusive/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,157,033.333 | 1,266,084.584 | 221,515.064 | 19.15% | 755,457.008 | 1,362,984.679 |   14.392 | +/-185,220.655 |      -0.24% |              equivalent/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |     8 |           7.31% |            13.79% |          19.22 pp | [-8.76%, 23.38%] |                  6 / 2 / 0 | inconclusive |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |     8 |          10.03% |            14.49% |          15.89 pp | [-3.25%, 23.32%] |                  5 / 3 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |          -0.05% |             0.09% |           5.09 pp |  [-4.30%, 4.20%] |                  4 / 4 / 0 |   equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [1278853.401, 1300190.999, 1295969.276, 1202609.256, 825756.467, 781053.249, 1359367.405, 1234373.735]
    line "B [02] perf/repair-object-monitors" [1571783.129, 1491818.11, 1527435.627, 1095421.098, 931808.17, 939238.391, 1530053.761, 817562.422]
    line "C [03] perf/repair-object-monitors" [1556728.263, 1571959.404, 1528965.311, 1171730.044, 1075729.501, 866989.552, 1332737.078, 1023485.539]
    line "D [04] 006_structural-marking-derived-from-version-parity" [1292215.656, 1362984.679, 1286536.987, 1104915.596, 893760.589, 755457.008, 1314763.969, 1245632.181]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                                                        Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 13,201,862.892 | 13,220,410.311 | 264,047.063 | 2.00% | 12,696,810.986 | 13,624,778.704 |    2.425 | +/-220,783.947 |       0.00% |               baseline/usable |
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 8 | 13,392,437.644 | 13,540,211.688 | 429,063.015 | 3.20% | 12,504,676.554 | 13,812,520.160 |    2.392 | +/-358,762.657 |       1.44% |              equivalent/noisy |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 8 | 13,284,129.948 | 13,347,349.731 | 341,141.790 | 2.57% | 12,510,669.744 | 13,547,590.165 |    2.410 | +/-285,246.993 |       0.62% |             equivalent/usable |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 13,182,156.543 | 13,228,927.774 | 278,274.551 | 2.11% | 12,702,709.945 | 13,600,269.795 |    2.428 | +/-232,680.314 |      -0.15% |             equivalent/usable |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |     8 |           1.49% |             2.24% |           4.05 pp | [-1.90%, 4.88%] |                  7 / 1 / 0 | equivalent |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |     8 |           0.62% |             0.80% |           1.36 pp | [-0.52%, 1.75%] |                  5 / 3 / 0 | equivalent |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |          -0.13% |            -0.20% |           2.06 pp | [-1.85%, 1.59%] |                  3 / 5 / 0 | equivalent |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [13041318.115, 13209868.944, 13349417.713, 13624778.704, 12696810.986, 13230951.678, 13275429.781, 13186327.213]
    line "B [02] perf/repair-object-monitors" [13535809.301, 13812520.16, 13571198.558, 12504676.554, 12992353.35, 13515213.759, 13544614.075, 13663115.395]
    line "C [03] perf/repair-object-monitors" [13227998.232, 13545344.501, 13547590.165, 13526299.522, 12510669.744, 13220437.954, 13297791.661, 13396907.801]
    line "D [04] 006_structural-marking-derived-from-version-parity" [12702709.945, 13340274.723, 13370448.584, 13600269.795, 13212498.429, 12980141.519, 13245357.119, 13005552.233]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                                        Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 379,267.092 | 382,172.004 | 24,377.822 | 6.43% | 306,618.359 | 403,520.602 |   15.891 | +/-15,489.034 |       0.00% |                baseline/noisy |
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 12 | 460,163.020 | 469,941.051 | 26,134.772 | 5.68% | 398,879.911 | 485,017.992 |   13.081 | +/-16,605.354 |      21.33% |    relevant-improvement/noisy |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` | 12 | 448,534.693 | 457,602.230 | 32,187.191 | 7.18% | 358,570.218 | 476,589.260 |   13.451 | +/-20,450.903 |      18.26% |    relevant-improvement/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 376,846.510 | 383,234.616 | 27,993.861 | 7.43% | 296,270.622 | 397,717.795 |   16.018 | +/-17,786.570 |      -0.64% |            inconclusive/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
|                                            `[02] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |    12 |          21.87% |            21.51% |          11.49 pp | [14.57%, 29.17%] |                 12 / 0 / 0 | relevant-improvement |
|                                            `[03] perf/repair-object-monitors = 61a8c9f = refactor: removed nodeStructureLock` |    12 |          18.82% |            18.26% |          12.85 pp | [10.66%, 26.99%] |                 11 / 1 / 0 | relevant-improvement |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |    12 |          -0.12% |            -0.41% |          11.50 pp |  [-7.43%, 7.18%] |                  5 / 7 / 0 |         inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [381663.795, 403520.602, 377118.288, 379899.257, 392885.725, 391007.648, 381448.586, 382680.212, 374994.399, 306618.359, 396212.031, 383156.196]
    line "B [02] perf/repair-object-monitors" [423387.305, 443720.086, 478115.372, 482984.749, 468230.286, 485017.992, 398879.911, 458899.984, 476186.538, 459937.892, 474944.305, 471651.816]
    line "C [03] perf/repair-object-monitors" [440269.334, 423028.173, 443674.607, 470291.332, 476589.26, 458593.217, 453427.704, 467564.355, 358570.218, 460869.209, 456611.243, 472927.666]
    line "D [04] 006_structural-marking-derived-from-version-parity" [391053.239, 383847.341, 374180.337, 382621.89, 397507.891, 397717.795, 376901.541, 358346.479, 374878.3, 396697.727, 392134.954, 296270.622]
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
