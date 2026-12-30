# commit benchmark summary - 2026-12-01 15:16:37

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\single-create.properties', `
        '.\benchmark-commits\scenarios\parallel-create.properties' `
    -Commits `
        '0479b74', `
        'ba6896d', `
        '0479b74', `
        'ba6896d'
```

```text
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|            `[01] 0479b74 = 0479b74 = perf: start publication repair at locked parent` | 8 | 1,938,925.266 | 1,921,771.842 | 67,385.389 | 3.48% | 1,833,701.560 | 2,045,052.820 |    8.261 | +/-56,344.547 |       0.00% |                baseline/noisy |
| `[02] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 8 | 1,917,613.930 | 1,912,661.265 | 47,122.957 | 2.46% | 1,853,930.314 | 1,994,218.039 |    8.348 | +/-39,402.038 |      -1.10% |             equivalent/usable |
|            `[03] 0479b74 = 0479b74 = perf: start publication repair at locked parent` | 8 | 1,943,243.543 | 1,918,027.855 | 64,122.501 | 3.30% | 1,863,609.850 | 2,021,880.334 |    8.241 | +/-53,616.271 |       0.22% |              equivalent/noisy |
| `[04] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 8 | 1,933,217.693 | 1,935,541.228 | 68,022.350 | 3.52% | 1,845,287.200 | 2,024,670.996 |    8.285 | +/-56,877.145 |      -0.29% |              equivalent/noisy |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
| `[02] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |     8 |          -1.02% |            -2.09% |           3.41 pp | [-3.87%, 1.82%] |                  2 / 6 / 0 | equivalent |
|            `[03] 0479b74 = 0479b74 = perf: start publication repair at locked parent` |     8 |           0.27% |            -0.02% |           3.00 pp | [-2.24%, 2.78%] |                  4 / 4 / 0 | equivalent |
| `[04] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |     8 |          -0.28% |            -0.08% |           2.01 pp | [-1.96%, 1.40%] |                  4 / 4 / 0 | equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 0479b74" [2045052.82, 2018079.011, 1922716.298, 1956998.553, 1896255.191, 1920827.385, 1917771.312, 1833701.56]
    line "B [02] ba6896d" [1951544.754, 1953232.58, 1994218.039, 1905105.322, 1867115.87, 1895547.356, 1853930.314, 1920217.208]
    line "C [03] 0479b74" [2013276.172, 2018348.784, 2021880.334, 1863609.85, 1916333.755, 1919721.955, 1901030.092, 1891747.403]
    line "D [04] ba6896d" [2013751.075, 2024670.996, 1961217.825, 1909864.631, 1887096.97, 1859748.616, 1964104.228, 1845287.2]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|            `[01] 0479b74 = 0479b74 = perf: start publication repair at locked parent` | 12 | 499,774.321 | 506,955.323 | 25,096.385 | 5.02% | 446,701.069 | 527,823.912 |   12.035 | +/-15,945.590 |       0.00% |                baseline/noisy |
| `[02] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 12 | 500,455.505 | 506,592.196 | 25,105.693 | 5.02% | 427,369.918 | 524,568.209 |   12.020 | +/-15,951.504 |       0.14% |              equivalent/noisy |
|            `[03] 0479b74 = 0479b74 = perf: start publication repair at locked parent` | 12 | 498,268.972 | 508,286.836 | 23,101.025 | 4.64% | 445,731.569 | 522,177.996 |   12.067 | +/-14,677.790 |      -0.30% |              equivalent/noisy |
| `[04] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 12 | 489,496.205 | 495,018.126 | 30,302.830 | 6.19% | 444,803.552 | 523,538.249 |   12.302 | +/-19,253.630 |      -2.06% |              equivalent/noisy |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
| `[02] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |    12 |           0.34% |            -0.14% |           6.91 pp | [-4.05%, 4.74%] |                  6 / 6 / 0 | equivalent |
|            `[03] 0479b74 = 0479b74 = perf: start publication repair at locked parent` |    12 |          -0.05% |            -0.82% |           7.10 pp | [-4.56%, 4.46%] |                  4 / 8 / 0 | equivalent |
| `[04] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |    12 |          -2.04% |            -1.41% |           3.90 pp | [-4.52%, 0.43%] |                  4 / 8 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 0479b74" [466238.432, 527823.912, 446701.069, 475719.77, 495803.806, 496931.959, 518089.85, 509499.261, 514603.274, 515869.096, 525600.042, 504411.384]
    line "B [02] ba6896d" [509378.732, 498434.326, 515421.019, 427369.918, 503805.66, 495510.96, 489040.397, 509522.621, 511487.397, 518601.12, 502325.701, 524568.209]
    line "C [03] 0479b74" [509419.45, 445731.569, 507770.806, 458533.154, 490410.525, 496409.166, 508802.866, 509882.435, 511721.026, 506486.189, 511882.477, 522177.996]
    line "D [04] ba6896d" [450893.687, 474534.366, 448748.494, 444803.552, 471818.282, 490921.29, 499114.961, 520719.164, 519959.639, 511738.54, 517164.237, 523538.249]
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
