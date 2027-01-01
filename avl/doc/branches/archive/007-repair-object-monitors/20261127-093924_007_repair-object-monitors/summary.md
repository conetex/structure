# commit benchmark summary - 2026-11-27 10:30:27

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '006_structural-marking-derived-from-version-parity', `
        '007_repair-object-monitors', `
        '007_repair-object-monitors', `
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

|                                                                                                                        Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,271,201.318 | 1,265,421.816 | 84,573.091 | 6.65% | 1,098,364.560 | 1,360,189.944 |   12.639 | +/-70,716.109 |       0.00% |                baseline/noisy |
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 8 | 1,334,483.070 | 1,330,429.758 | 25,895.609 | 1.94% | 1,297,782.096 | 1,376,937.632 |   11.994 | +/-21,652.711 |       4.98% |           inconclusive/usable |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 8 | 1,304,058.605 | 1,302,372.318 | 48,604.296 | 3.73% | 1,240,786.838 | 1,368,334.521 |   12.284 | +/-40,640.665 |       2.58% |            inconclusive/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,293,127.623 | 1,295,640.342 | 57,621.160 | 4.46% | 1,198,436.879 | 1,353,610.772 |   12.395 | +/-48,180.150 |       1.72% |            inconclusive/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |     8 |           5.37% |             3.45% |           7.15 pp | [-0.61%, 11.35%] |                  7 / 1 / 0 | inconclusive |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |     8 |           3.02% |             0.38% |           8.52 pp | [-4.10%, 10.14%] |                  4 / 4 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |           2.00% |             0.52% |           6.37 pp |  [-3.32%, 7.33%] |                  5 / 3 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [1098364.56, 1260653.765, 1241694.461, 1270189.866, 1360189.944, 1348896.724, 1340321.221, 1249300.002]
    line "B [02] 007_repair-object-monitors" [1332473.732, 1325739.53, 1347217.521, 1308528.946, 1328385.783, 1376937.632, 1358799.316, 1297782.096]
    line "C [03] 007_repair-object-monitors" [1331931.475, 1243096.531, 1310308.838, 1361463.46, 1294435.797, 1368334.521, 1282111.381, 1240786.838]
    line "D [04] 006_structural-marking-derived-from-version-parity" [1286326.855, 1269392.57, 1198436.879, 1304953.828, 1348427.303, 1353610.772, 1350273.698, 1233599.079]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                                                        Commit | n |     Mean ops/s |         Median |        StdDev |     CV |            Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|---------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 12,579,655.069 | 12,866,126.781 |   644,461.991 |  5.12% | 11,227,042.803 | 13,071,773.144 |    2.550 |   +/-538,869.322 |       0.00% |                baseline/noisy |
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 8 | 12,425,752.440 | 12,952,909.200 | 1,519,991.837 | 12.23% |  8,937,871.653 | 13,779,289.710 |    2.618 | +/-1,270,946.903 |      -1.22% |            inconclusive/noisy |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 8 | 13,032,403.117 | 13,061,930.677 |   253,269.329 |  1.94% | 12,494,491.686 | 13,282,516.638 |    2.456 |   +/-211,772.104 |       3.60% |           inconclusive/usable |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 12,309,761.685 | 12,259,715.287 |   524,179.897 |  4.26% | 11,474,719.060 | 13,065,136.565 |    2.604 |   +/-438,294.996 |      -2.15% |            inconclusive/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |     8 |          -0.81% |             2.78% |          14.41 pp | [-12.86%, 11.24%] |                  5 / 3 / 0 | inconclusive |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |     8 |           3.86% |             2.01% |           6.08 pp |   [-1.22%, 8.94%] |                  7 / 1 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |          -1.95% |            -1.80% |           5.95 pp |   [-6.93%, 3.03%] |                  2 / 6 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [11227042.803, 13043668.776, 12890828.26, 12873678.638, 11989210.011, 12858574.924, 12682463.997, 13071773.144]
    line "B [02] 007_repair-object-monitors" [13043377.423, 8937871.653, 11735730.278, 13145183.582, 12862440.977, 13779289.71, 13120590.61, 12781535.283]
    line "C [03] 007_repair-object-monitors" [12925315.588, 12494491.686, 13106252.76, 13190741.419, 13261057.806, 13017608.594, 12981240.444, 13282516.638]
    line "D [04] 006_structural-marking-derived-from-version-parity" [12173433.384, 12345997.189, 11474719.06, 12052795.16, 11875018.253, 12765522.876, 13065136.565, 12725470.989]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                                        Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 380,749.953 | 383,742.008 | 15,852.128 | 4.16% | 336,780.177 | 393,826.972 |   15.786 | +/-10,072.030 |       0.00% |                baseline/noisy |
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 12 | 372,151.309 | 375,316.371 | 13,576.647 | 3.65% | 335,755.199 | 387,992.027 |   16.143 |  +/-8,626.248 |      -2.26% |            inconclusive/noisy |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` | 12 | 372,343.146 | 373,309.312 | 11,393.043 | 3.06% | 342,799.167 | 384,120.728 |   16.129 |  +/-7,238.843 |      -2.21% |            inconclusive/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 383,953.153 | 385,236.444 |  9,502.381 | 2.47% | 366,210.562 | 396,405.870 |   15.636 |  +/-6,037.565 |       0.84% |             equivalent/usable |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                                   `[02] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |    12 |          -2.07% |            -2.63% |           6.04 pp | [-5.91%, 1.77%] |                 2 / 10 / 0 | inconclusive |
|                                   `[03] 007_repair-object-monitors = 72ed151 = refactor: add monitor-owned structure marking` |    12 |          -2.03% |            -2.81% |           5.50 pp | [-5.52%, 1.46%] |                  3 / 9 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |    12 |           0.99% |             0.91% |           4.65 pp | [-1.96%, 3.95%] |                  7 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 006_structural-marking-derived-from-version-parity" [336780.177, 393039.308, 376997.756, 380740.58, 378395.465, 369809.732, 393826.972, 379183.891, 391327.657, 389354.879, 392799.586, 386743.435]
    line "B [02] 007_repair-object-monitors" [382078.44, 377861.607, 380428.108, 373186.904, 368088.07, 359786.086, 371443.933, 377445.837, 372299.052, 379450.441, 387992.027, 335755.199]
    line "C [03] 007_repair-object-monitors" [373341.068, 342799.167, 372459.119, 382373.421, 384120.728, 359103.896, 370895.442, 378981.109, 380650.864, 377128.544, 373277.555, 372986.841]
    line "D [04] 006_structural-marking-derived-from-version-parity" [381361.195, 366210.562, 385561.104, 388497.42, 384911.784, 367334.039, 383035.728, 379538.743, 387669.412, 396405.87, 392572.037, 394339.944]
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
