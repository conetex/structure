# commit benchmark summary - 2026-11-27 21:51:26

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '69275c6', `
        '1d92338', `
        '69275c6', `
        '1d92338' `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\single-create.properties'
```

```text
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                               Commit | n |  Mean ops/s |      Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------------------------:|--:|------------:|------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] 69275c6 = 69275c6 = docs: record repair continuation findings` | 8 | 518,088.550 | 395,718.973 | 359,188.187 | 69.33% | 332,310.851 | 1,401,584.090 |   37.514 | +/-300,336.556 |       0.00% |                baseline/noisy |
|    `[02] 1d92338 = 1d92338 = perf: reduce work per repair iteration` | 8 | 496,160.903 | 425,129.441 | 198,042.420 | 39.91% | 359,543.427 |   961,196.850 |   35.310 | +/-165,593.916 |      -4.23% |            inconclusive/noisy |
| `[03] 69275c6 = 69275c6 = docs: record repair continuation findings` | 8 | 512,060.240 | 375,578.279 | 358,891.041 | 70.09% | 367,280.087 | 1,397,331.146 |   37.922 | +/-300,088.096 |      -1.16% |            inconclusive/noisy |
|    `[04] 1d92338 = 1d92338 = perf: reduce work per repair iteration` | 8 | 603,612.745 | 377,017.017 | 456,421.946 | 75.62% | 319,597.895 | 1,413,781.319 |   36.702 | +/-381,638.930 |      16.51% |            inconclusive/noisy |

### paired analysis

|                                                Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |             95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-------------------:|---------------------------:|-------------:|
|    `[02] 1d92338 = 1d92338 = perf: reduce work per repair iteration` |     8 |          13.87% |             6.15% |          49.78 pp |  [-27.75%, 55.49%] |                  4 / 4 / 0 | inconclusive |
| `[03] 69275c6 = 69275c6 = docs: record repair continuation findings` |     8 |          24.39% |            -6.66% |         111.31 pp | [-68.68%, 117.47%] |                  2 / 6 / 0 | inconclusive |
|    `[04] 1d92338 = 1d92338 = perf: reduce work per repair iteration` |     8 |          28.94% |            -6.82% |         109.07 pp | [-62.26%, 120.15%] |                  1 / 7 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 69275c6" [354883.724, 390293.581, 401144.364, 406634.354, 468114.487, 332310.851, 389742.946, 1401584.09]
    line "B [02] 1d92338" [544334.743, 385380.511, 455556.743, 359543.427, 961196.85, 394702.139, 382179.132, 486393.682]
    line "C [03] 69275c6" [1397331.146, 367280.087, 371334.485, 372499.212, 378657.345, 369448.635, 384081.789, 455849.22]
    line "D [04] 1d92338" [1413781.319, 330756.15, 341711.472, 405064.661, 377136.33, 319597.895, 376897.703, 1263956.429]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                               Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 69275c6 = 69275c6 = docs: record repair continuation findings` | 12 | 341,370.227 | 373,237.103 | 91,271.487 | 26.74% | 183,794.390 | 435,530.547 |   19.304 | +/-57,991.527 |       0.00% |                baseline/noisy |
|    `[02] 1d92338 = 1d92338 = perf: reduce work per repair iteration` | 12 | 342,051.093 | 377,207.495 | 81,296.503 | 23.77% | 181,516.059 | 423,652.092 |   18.915 | +/-51,653.682 |       0.20% |            inconclusive/noisy |
| `[03] 69275c6 = 69275c6 = docs: record repair continuation findings` | 12 | 363,616.447 | 374,594.861 | 56,719.346 | 15.60% | 199,083.339 | 410,045.917 |   17.096 | +/-36,037.996 |       6.52% |            inconclusive/noisy |
|    `[04] 1d92338 = 1d92338 = perf: reduce work per repair iteration` | 12 | 370,036.208 | 376,833.455 | 54,228.483 | 14.65% | 205,703.706 | 414,372.731 |   16.742 | +/-34,455.367 |       8.40% |            inconclusive/noisy |

### paired analysis

|                                                Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|    `[02] 1d92338 = 1d92338 = perf: reduce work per repair iteration` |    12 |           1.64% |            -0.94% |          12.22 pp |  [-6.12%, 9.41%] |                  5 / 7 / 0 | inconclusive |
| `[03] 69275c6 = 69275c6 = docs: record repair continuation findings` |    12 |          12.74% |            -0.72% |          32.58 pp | [-7.96%, 33.44%] |                  4 / 8 / 0 | inconclusive |
|    `[04] 1d92338 = 1d92338 = perf: reduce work per repair iteration` |    12 |          15.74% |             1.29% |          37.74 pp | [-8.24%, 39.72%] |                  7 / 5 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 69275c6" [183794.39, 367747.16, 389628.512, 435530.547, 410130.69, 414141.462, 196772.951, 369412.5, 381390.064, 377061.705, 201574.615, 369258.131]
    line "B [02] 1d92338" [181516.059, 378076.124, 344480.344, 423652.092, 417396.331, 395501.909, 193803.708, 351439.764, 378938.043, 384734.642, 278735.238, 376338.866]
    line "C [03] 69275c6" [326251.031, 381412.73, 376032.635, 407591.188, 408404.855, 410045.917, 367507.492, 378165.372, 368185.225, 373157.087, 199083.339, 367560.495]
    line "D [04] 1d92338" [370304.769, 374348.944, 375837.469, 414372.731, 413361.09, 404663.032, 375748.472, 377953.665, 377829.44, 370669.047, 205703.706, 379642.136]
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
