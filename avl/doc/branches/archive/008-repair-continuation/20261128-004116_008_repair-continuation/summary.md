# commit benchmark summary - 2026-11-28 01:21:53

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        'd18efe063aa1210ce9119127db589d9310af9d03', `
        'e6f824711d5aec6dfec5f3210cd43dd28fb6fc24', `
        'd18efe063aa1210ce9119127db589d9310af9d03', `
        'e6f824711d5aec6dfec5f3210cd43dd28fb6fc24' `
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

|                                                                                                        Commit | n |  Mean ops/s |      Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------------------------:|--:|------------:|------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|           `[01] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 8 | 728,538.400 | 660,674.786 | 206,393.591 | 28.33% | 625,063.532 | 1,234,967.608 |   22.990 | +/-172,576.779 |       0.00% |                baseline/noisy |
| `[02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` | 8 | 720,607.424 | 648,730.104 | 240,124.342 | 33.32% | 576,051.525 | 1,306,337.477 |   23.601 | +/-200,780.874 |      -1.09% |            inconclusive/noisy |
|           `[03] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 8 | 759,540.393 | 662,598.813 | 256,481.066 | 33.77% | 585,108.740 | 1,346,631.227 |   22.589 | +/-214,457.610 |       4.26% |            inconclusive/noisy |
| `[04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` | 8 | 666,949.284 | 640,119.853 | 104,455.434 | 15.66% | 532,190.247 |   851,789.954 |   24.489 |  +/-87,340.805 |      -8.45% |            inconclusive/noisy |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
| `[02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` |     8 |           3.60% |            -2.04% |          40.14 pp | [-29.96%, 37.16%] |                  2 / 6 / 0 | inconclusive |
|           `[03] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |     8 |           9.90% |            -4.49% |          45.75 pp | [-28.35%, 48.16%] |                  3 / 5 / 0 | inconclusive |
| `[04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` |     8 |          -5.22% |            -2.58% |          18.81 pp | [-20.95%, 10.51%] |                  2 / 6 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] d18efe063aa1210ce9119127db589d9310af9d03" [626587.261, 625063.532, 675255.74, 669147.439, 639741.061, 705342.429, 1234967.608, 652202.133]
    line "B [02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24" [576051.525, 646701.031, 595033.776, 1306337.477, 616944.652, 701709.366, 671322.391, 650759.176]
    line "C [03] d18efe063aa1210ce9119127db589d9310af9d03" [591927.812, 585108.74, 651949.549, 881401.573, 1346631.227, 737992.198, 673248.076, 608063.965]
    line "D [04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24" [611376.532, 576802.922, 851789.954, 650885.397, 629354.308, 738461.728, 744733.186, 532190.247]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                        Commit |  n |  Mean ops/s |      Median |    StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
|           `[01] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 12 | 438,052.344 | 437,764.748 | 5,718.087 | 1.31% | 428,948.533 | 450,066.195 |   13.699 | +/-3,633.124 |       0.00% |               baseline/usable |
| `[02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` | 12 | 436,375.222 | 437,315.530 | 7,529.661 | 1.73% | 424,736.862 | 449,900.582 |   13.753 | +/-4,784.151 |      -0.38% |             equivalent/usable |
|           `[03] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 12 | 438,297.552 | 439,515.537 | 4,700.978 | 1.07% | 430,009.814 | 445,934.924 |   13.691 | +/-2,986.879 |       0.06% |             equivalent/usable |
| `[04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` | 12 | 441,127.086 | 440,946.085 | 3,625.574 | 0.82% | 435,016.357 | 448,515.678 |   13.602 | +/-2,303.596 |       0.70% |        equivalent/very-stable |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
| `[02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` |    12 |          -0.38% |            -0.12% |           1.54 pp | [-1.35%, 0.60%] |                  5 / 7 / 0 | equivalent |
|           `[03] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |    12 |           0.07% |             0.02% |           1.67 pp | [-0.99%, 1.13%] |                  6 / 6 / 0 | equivalent |
| `[04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24 = e6f8247 = perf: consolidate post-rebalance repair snapshots` |    12 |           0.71% |             0.86% |           1.05 pp |  [0.04%, 1.38%] |                  9 / 3 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] d18efe063aa1210ce9119127db589d9310af9d03" [450066.195, 432968.315, 437833.985, 440075.292, 437695.51, 433945.829, 442081.177, 428948.533, 444801.03, 438815.963, 435250.872, 434145.425]
    line "B [02] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24" [449900.582, 437797.984, 444765.869, 441596.286, 438290.703, 424736.862, 439444.825, 427391.657, 426058.296, 435313.338, 434373.19, 436833.075]
    line "C [03] d18efe063aa1210ce9119127db589d9310af9d03" [445934.924, 442706.641, 441155.324, 440264.792, 438119.533, 441078.451, 430009.814, 440989.154, 433867.231, 438766.282, 432804.888, 433873.584]
    line "D [04] e6f824711d5aec6dfec5f3210cd43dd28fb6fc24" [448515.678, 443922.763, 438968.629, 444387.168, 442653.54, 435016.357, 441051.458, 437415.447, 439168.849, 442949.124, 438635.311, 440840.712]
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
