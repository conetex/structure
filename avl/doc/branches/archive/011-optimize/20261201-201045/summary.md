# commit benchmark summary - 2026-12-01 20:35:34

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        'd806fa0', `
        'a13c4ad', `
        'ba6896d', `
        'd806fa0' `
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

|                                                                                           Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 8 | 2,220,121.388 | 2,226,804.159 | 54,052.921 | 2.43% | 2,120,305.891 | 2,280,282.262 |    7.211 | +/-45,196.554 |       0.00% |               baseline/usable |
|      `[02] a13c4ad = a13c4ad = perf: mark parent and current only inside rotation branches (V3)` | 8 | 2,229,868.187 | 2,240,555.434 | 56,567.922 | 2.54% | 2,149,724.033 | 2,303,304.822 |    7.179 | +/-47,299.481 |       0.44% |             equivalent/usable |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 8 | 2,208,229.467 | 2,210,580.085 | 35,890.476 | 1.63% | 2,156,324.438 | 2,256,693.657 |    7.247 | +/-30,009.956 |      -0.54% |             equivalent/usable |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 8 | 2,223,750.608 | 2,231,831.235 | 38,936.708 | 1.75% | 2,149,972.833 | 2,280,884.318 |    7.197 | +/-32,557.075 |       0.16% |             equivalent/usable |

### paired analysis

|                                                                            Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|-------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
|      `[02] a13c4ad = a13c4ad = perf: mark parent and current only inside rotation branches (V3)` |     8 |           0.48% |             0.84% |           3.02 pp | [-2.05%, 3.00%] |                  5 / 3 / 0 | equivalent |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |     8 |          -0.49% |            -0.59% |           2.46 pp | [-2.55%, 1.56%] |                  3 / 5 / 0 | equivalent |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |     8 |           0.23% |             0.41% |           3.56 pp | [-2.74%, 3.21%] |                  4 / 4 / 0 | equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] d806fa0" [2266248.442, 2241245.918, 2259776.794, 2212362.399, 2169242.629, 2280282.262, 2120305.891, 2211506.765]
    line "B [02] a13c4ad" [2281622.294, 2303304.822, 2169947.258, 2149724.033, 2271187.93, 2247337.025, 2182048.289, 2233773.842]
    line "C [03] ba6896d" [2229524.037, 2156324.438, 2191622.365, 2244420.759, 2166090.308, 2256693.657, 2201973.395, 2219186.775]
    line "D [04] d806fa0" [2149972.833, 2280884.318, 2221991.228, 2198664.63, 2241671.242, 2210159.021, 2243339.714, 2243321.88]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                           Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 12 | 617,647.874 | 641,935.319 | 61,225.848 | 9.91% | 476,102.004 | 675,369.288 |    9.816 | +/-38,901.310 |       0.00% |                baseline/noisy |
|      `[02] a13c4ad = a13c4ad = perf: mark parent and current only inside rotation branches (V3)` | 12 | 649,437.823 | 659,124.857 | 30,220.368 | 4.65% | 596,531.824 | 682,530.247 |    9.258 | +/-19,201.235 |       5.15% |            inconclusive/noisy |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 12 | 637,301.413 | 647,804.452 | 29,598.782 | 4.64% | 586,963.752 | 668,580.054 |    9.434 | +/-18,806.296 |       3.18% |            inconclusive/noisy |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 12 | 638,503.544 | 646,475.335 | 29,068.966 | 4.55% | 587,150.436 | 670,523.690 |    9.416 | +/-18,469.665 |       3.38% |            inconclusive/noisy |

### paired analysis

|                                                                            Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|      `[02] a13c4ad = a13c4ad = perf: mark parent and current only inside rotation branches (V3)` |    12 |           6.08% |             2.05% |          11.80 pp | [-1.42%, 13.58%] |                 11 / 1 / 0 | inconclusive |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |    12 |           4.06% |             0.37% |          11.11 pp | [-3.00%, 11.12%] |                  7 / 5 / 0 | inconclusive |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |    12 |           4.26% |             0.45% |          11.05 pp | [-2.77%, 11.28%] |                  6 / 6 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] d806fa0" [584615.464, 597633.687, 526892.894, 476102.004, 655533.171, 675369.288, 666110.664, 657183.631, 653263.763, 646187.499, 637683.139, 635199.289]
    line "B [02] a13c4ad" [606417.798, 604460.52, 596531.824, 674656.58, 682530.247, 660054.011, 681060.85, 661968.485, 665285.829, 658195.703, 646608.177, 655483.85]
    line "C [03] ba6896d" [593377.826, 586963.752, 594857.622, 650696.972, 656283.525, 663839.705, 660958.49, 629123.683, 668580.054, 644911.931, 658789.737, 639233.663]
    line "D [04] d806fa0" [592261.394, 587150.436, 602255.429, 650272.15, 670523.69, 667001.983, 659716.575, 649219.253, 662764.838, 643518.809, 633626.555, 643731.417]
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
