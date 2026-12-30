# commit benchmark summary - 2026-12-01 22:06:47

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '6d41390', `
        '4782200', `
        '6d41390', `
        '4782200' `
    -Scenarios `
        '.\benchmark-commits\scenarios\single-create.properties', `
        '.\benchmark-commits\scenarios\parallel-create.properties'
```

```text
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                         Commit | n |    Mean ops/s |        Median |      StdDev |    CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|               `[01] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` | 8 | 1,380,147.626 | 1,361,885.323 |  52,111.320 | 3.78% | 1,325,564.828 | 1,472,959.565 |   11.607 |  +/-43,573.077 |       0.00% |                baseline/noisy |
| `[02] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 1,387,976.801 | 1,365,855.527 | 117,017.149 | 8.43% | 1,248,107.080 | 1,614,869.737 |   11.596 |  +/-97,844.330 |       0.57% |              equivalent/noisy |
|               `[03] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` | 8 | 1,403,179.500 | 1,352,464.093 | 120,158.695 | 8.56% | 1,299,798.426 | 1,624,187.267 |   11.470 | +/-100,471.146 |       1.67% |            inconclusive/noisy |
| `[04] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 1,413,462.232 | 1,376,489.812 | 110,209.354 | 7.80% | 1,322,653.086 | 1,591,052.130 |   11.376 |  +/-92,151.967 |       2.41% |            inconclusive/noisy |

### paired analysis

|                                                          Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` |     8 |           0.44% |             0.39% |           5.17 pp | [-3.88%, 4.77%] |                  4 / 4 / 0 |   equivalent |
|               `[03] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` |     8 |           1.52% |            -0.64% |           4.86 pp | [-2.54%, 5.59%] |                  3 / 5 / 0 | inconclusive |
| `[04] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` |     8 |           2.29% |             0.59% |           4.20 pp | [-1.22%, 5.80%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 6d41390" [1472959.565, 1444384.603, 1361094.535, 1362676.111, 1384461.053, 1353225.122, 1325564.828, 1336815.191]
    line "B [02] 4782200" [1614869.737, 1496277.519, 1248107.08, 1378272.066, 1372196.241, 1348362.03, 1286214.918, 1359514.813]
    line "C [03] 6d41390" [1624187.267, 1560504.246, 1356303.095, 1375476.43, 1348625.09, 1340547.13, 1299798.426, 1319994.318]
    line "D [04] 4782200" [1591052.13, 1583587.431, 1369956.506, 1383023.118, 1391667.985, 1322653.086, 1330233.059, 1335524.54]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                         Commit |  n |  Mean ops/s |      Median |    StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------:|---:|------------:|------------:|----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
|               `[01] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` | 12 | 489,943.003 | 491,817.638 | 8,775.946 | 1.79% | 471,619.035 | 501,707.394 |   12.250 | +/-5,576.007 |       0.00% |               baseline/usable |
| `[02] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 12 | 490,879.468 | 489,948.971 | 7,749.599 | 1.58% | 478,544.772 | 509,508.144 |   12.226 | +/-4,923.894 |       0.19% |             equivalent/usable |
|               `[03] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` | 12 | 492,388.670 | 492,447.484 | 8,480.888 | 1.72% | 473,680.219 | 504,721.433 |   12.189 | +/-5,388.535 |       0.50% |             equivalent/usable |
| `[04] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 12 | 497,900.607 | 498,430.137 | 5,482.161 | 1.10% | 488,535.895 | 504,848.086 |   12.052 | +/-3,483.222 |       1.62% |             equivalent/usable |

### paired analysis

|                                                          Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|-------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
| `[02] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` |    12 |           0.22% |            -0.56% |           2.22 pp | [-1.20%, 1.63%] |                  5 / 7 / 0 | equivalent |
|               `[03] 6d41390 = 6d41390 = docs: record phase-0 baseline metrics` |    12 |           0.52% |             0.11% |           1.91 pp | [-0.69%, 1.73%] |                  6 / 6 / 0 | equivalent |
| `[04] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` |    12 |           1.65% |             1.48% |           1.62 pp |  [0.61%, 2.68%] |                  9 / 3 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 6d41390" [496679.688, 485278.078, 495482.197, 501707.394, 496983.583, 493842.516, 490190.716, 471619.035, 493444.56, 488847.558, 475925.095, 489315.61]
    line "B [02] 4782200" [491666.535, 509508.144, 485563.517, 498920.896, 486714.207, 489690.989, 491743.447, 478544.772, 486947.352, 490206.952, 494537.61, 486509.189]
    line "C [03] 6d41390" [499776.275, 504721.433, 493094.329, 496867.252, 491395.199, 501897.008, 487844.397, 473680.219, 484046.177, 487821.412, 495719.7, 491800.638]
    line "D [04] 4782200" [504292.911, 497275.238, 501993.42, 500569.41, 499585.036, 491685.085, 488535.895, 490398.644, 503052.126, 504848.086, 496285.448, 496285.982]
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
