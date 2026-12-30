# commit benchmark summary - 2026-11-27 14:07:58

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '007_Eager-value-lock-baseline', `
        '007_Lazy-value-lock', `
        '007_Replacement-update-API-split' `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-replace.properties', `
        '.\benchmark-commits\scenarios\parallel-atomic-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties'
```

```text
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-replace operation=insert-or-replace threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-atomic-update operation=insert-or-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-atomic-update

Scenario: [parallel-atomic-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                                 Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] 007_Eager-value-lock-baseline = 07f133e = docs: alignment` | 8 | 13,694,168.814 | 13,684,562.075 | 110,714.086 | 0.81% | 13,491,602.763 | 13,827,987.527 |    2.337 |  +/-92,574.000 |       0.00% |          baseline/very-stable |
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` | 8 | 14,001,509.841 | 14,048,765.824 | 662,108.903 | 4.73% | 12,508,678.873 | 14,585,376.046 |    2.290 | +/-553,624.854 |       2.24% |            inconclusive/noisy |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` | 8 | 14,211,022.899 | 14,306,959.763 | 327,774.304 | 2.31% | 13,749,581.282 | 14,660,853.455 |    2.253 | +/-274,069.720 |       3.77% |           inconclusive/usable |

### paired analysis

|                                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` |     8 |           2.25% |             2.71% |           4.85 pp | [-1.81%, 6.31%] |                  7 / 1 / 0 | inconclusive |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` |     8 |           3.77% |             4.17% |           2.24 pp |  [1.90%, 5.65%] |                  8 / 0 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-atomic-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007_Eager-value-lock-baseline" [13645529.982, 13776406.088, 13491602.763, 13634490.25, 13808209.749, 13662396.129, 13827987.527, 13706728.02]
    line "B [02] 007_Lazy-value-lock" [13976278.848, 14025134.795, 14495927.89, 12508678.873, 13866734.013, 14072396.853, 14481551.409, 14585376.046]
    line "C [03] 007_Replacement-update-API-split" [14470754.537, 14660853.455, 13749581.282, 14366295.736, 14288449.503, 14325470.023, 14069820.429, 13756958.226]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                                 Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] 007_Eager-value-lock-baseline = 07f133e = docs: alignment` | 8 | 1,362,618.507 | 1,350,268.355 | 36,827.737 | 2.70% | 1,327,059.141 | 1,411,575.356 |   11.750 | +/-30,793.651 |       0.00% |               baseline/usable |
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` | 8 | 1,414,164.655 | 1,424,200.113 | 38,904.309 | 2.75% | 1,348,313.251 | 1,454,053.429 |   11.322 | +/-32,529.985 |       3.78% |           inconclusive/usable |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` | 8 | 1,460,640.397 | 1,486,290.944 | 48,820.663 | 3.34% | 1,399,472.093 | 1,504,925.886 |   10.965 | +/-40,821.581 |       7.19% |            inconclusive/noisy |

### paired analysis

|                                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` |     8 |           3.82% |             3.18% |           3.10 pp |  [1.23%, 6.41%] |                  7 / 1 / 0 | inconclusive |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` |     8 |           7.27% |             6.40% |           4.83 pp | [3.23%, 11.31%] |                  7 / 1 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007_Eager-value-lock-baseline" [1402870.454, 1327059.141, 1348262.362, 1328416.708, 1411575.356, 1402094.919, 1328394.771, 1352274.347]
    line "B [02] 007_Lazy-value-lock" [1454053.429, 1452075.962, 1410374.86, 1418303.381, 1430096.844, 1435730.571, 1364368.941, 1348313.251]
    line "C [03] 007_Replacement-update-API-split" [1497735.195, 1499168.73, 1500155.557, 1504925.886, 1474846.692, 1400293.342, 1408525.681, 1399472.093]
```

## parallel-replace

Scenario: [parallel-replace.properties](../../../../../benchmark-commits/scenarios/parallel-replace.properties)

|                                                                                                 Commit | n |     Mean ops/s |         Median |        StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] 007_Eager-value-lock-baseline = 07f133e = docs: alignment` | 8 | 12,989,448.778 | 13,164,661.545 |   549,801.631 | 4.23% | 11,812,624.750 | 13,609,256.472 |    2.468 | +/-459,718.706 |       0.00% |                baseline/noisy |
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` | 8 | 12,796,144.658 | 12,864,489.064 |   362,983.062 | 2.84% | 12,061,969.120 | 13,271,823.959 |    2.503 | +/-303,509.655 |      -1.49% |             equivalent/usable |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` | 8 | 15,894,482.564 | 16,338,933.929 | 1,167,529.897 | 7.35% | 14,193,868.550 | 17,293,580.580 |    2.023 | +/-976,234.524 |      22.36% |    relevant-improvement/noisy |

### paired analysis

|                                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|-------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` |     8 |          -1.40% |            -1.31% |           3.04 pp |  [-3.95%, 1.14%] |                  3 / 5 / 0 |           equivalent |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` |     8 |          22.28% |            23.91% |           5.63 pp | [17.58%, 26.99%] |                  8 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "parallel-replace measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007_Eager-value-lock-baseline" [13245822.05, 13119812.216, 13204775.491, 13167045.617, 13609256.472, 12593976.152, 13162277.472, 11812624.75]
    line "B [02] 007_Lazy-value-lock" [12861032.286, 12994859.477, 12510259.39, 12948554.1, 12852713.089, 12867945.842, 13271823.959, 12061969.12]
    line "C [03] 007_Replacement-update-API-split" [15039141.009, 16869716.55, 16490158.416, 16187709.441, 17293580.58, 14464112.976, 16617572.99, 14193868.55]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                 Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] 007_Eager-value-lock-baseline = 07f133e = docs: alignment` | 12 | 392,250.450 | 395,592.469 | 13,220.893 | 3.37% | 366,425.410 | 413,432.639 |   15.313 |  +/-8,400.211 |       0.00% |                baseline/noisy |
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` | 12 | 399,141.043 | 403,453.062 | 18,791.520 | 4.71% | 356,916.062 | 427,008.756 |   15.064 | +/-11,939.643 |       1.76% |              equivalent/noisy |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` | 12 | 416,146.413 | 413,640.072 |  9,054.331 | 2.18% | 401,974.084 | 430,234.423 |   14.424 |  +/-5,752.886 |       6.09% |           inconclusive/usable |

### paired analysis

|                                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                      `[02] 007_Lazy-value-lock = 028a729 = perf: initialize value update locks lazily` |    12 |           1.81% |             2.65% |           4.73 pp | [-1.19%, 4.82%] |                 11 / 1 / 0 |   equivalent |
| `[03] 007_Replacement-update-API-split = 828307d = feat: distinguish atomic updates from replacements` |    12 |           6.18% |             6.17% |           3.47 pp |  [3.97%, 8.39%] |                 11 / 1 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 007_Eager-value-lock-baseline" [399058.966, 397253.806, 397439.973, 393931.131, 413432.639, 390970.864, 404460.466, 403258.11, 366425.41, 381286.8, 379031.126, 380456.114]
    line "B [02] 007_Lazy-value-lock" [411397.493, 407556.835, 401554.326, 405351.798, 414243.417, 414904.36, 427008.756, 356916.062, 391645.558, 381402.293, 389274.176, 388437.44]
    line "C [03] 007_Replacement-update-API-split" [414309.233, 409900.773, 416709.923, 412970.91, 406501.176, 430234.423, 427981.465, 429531.662, 401974.084, 418995.004, 412123.214, 412525.092]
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
