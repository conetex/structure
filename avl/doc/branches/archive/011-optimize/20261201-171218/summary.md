# commit benchmark summary - 2026-12-01 17:44:18

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\single-create.properties', `
        '.\benchmark-commits\scenarios\parallel-create.properties' `
    -Commits `
        'ba6896d', `
        'd806fa0', `
        'ba6896d', `
        'd806fa0'
```

```text
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                           Commit | n |    Mean ops/s |        Median |      StdDev |    CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|            `[01] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 8 | 1,804,379.022 | 1,805,844.577 |  82,105.511 | 4.55% | 1,643,555.401 | 1,915,793.248 |    8.884 |  +/-68,652.833 |       0.00% |                baseline/noisy |
| `[02] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 8 | 1,781,268.159 | 1,775,348.877 |  71,811.539 | 4.03% | 1,695,240.942 | 1,902,806.635 |    8.995 |  +/-60,045.489 |      -1.28% |            inconclusive/noisy |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 8 | 1,727,702.962 | 1,778,565.371 | 124,370.247 | 7.20% | 1,443,871.490 | 1,839,998.175 |    9.309 | +/-103,992.651 |      -4.25% |            inconclusive/noisy |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 8 | 1,760,002.622 | 1,738,241.389 |  76,394.694 | 4.34% | 1,665,317.170 | 1,886,038.794 |    9.106 |  +/-63,877.711 |      -2.46% |            inconclusive/noisy |

### paired analysis

|                                                                            Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
| `[02] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |     8 |          -1.15% |            -0.54% |           4.86 pp |  [-5.22%, 2.91%] |                  3 / 5 / 0 | inconclusive |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |     8 |          -4.28% |            -4.88% |           5.09 pp | [-8.54%, -0.02%] |                  3 / 5 / 0 | inconclusive |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |     8 |          -2.26% |            -2.91% |           6.65 pp |  [-7.82%, 3.30%] |                  1 / 7 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] ba6896d" [1915793.248, 1812219.144, 1769431.879, 1853090.334, 1799470.009, 1772274.393, 1869197.769, 1643555.401]
    line "B [02] d806fa0" [1902806.635, 1805060.017, 1844445.57, 1695240.942, 1813299.448, 1745637.736, 1723648.994, 1720005.932]
    line "C [03] ba6896d" [1791082.476, 1694929.834, 1783304.615, 1792176.081, 1839998.175, 1773826.127, 1702434.895, 1443871.49]
    line "D [04] d806fa0" [1886038.794, 1789173.081, 1665317.17, 1694436.971, 1722617.702, 1753865.075, 1720106.08, 1848466.1]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                           Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|            `[01] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 12 | 455,880.544 | 464,059.943 | 34,311.034 |  7.53% | 381,283.301 | 497,859.011 |   13.235 | +/-21,800.338 |       0.00% |                baseline/noisy |
| `[02] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 12 | 458,364.542 | 462,743.874 | 46,736.995 | 10.20% | 351,867.828 | 533,000.731 |   13.229 | +/-29,695.470 |       0.54% |              equivalent/noisy |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` | 12 | 453,692.126 | 456,153.462 | 33,934.942 |  7.48% | 392,091.678 | 491,771.040 |   13.297 | +/-21,561.379 |      -0.48% |            inconclusive/noisy |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` | 12 | 459,944.024 | 462,239.715 | 36,921.396 |  8.03% | 360,633.168 | 512,939.111 |   13.134 | +/-23,458.894 |       0.89% |              equivalent/noisy |

### paired analysis

|                                                                            Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |    12 |           0.51% |             1.10% |           6.63 pp | [-3.70%, 4.72%] |                  6 / 6 / 0 |   equivalent |
|            `[03] ba6896d = ba6896d = perf: publish children under version-silent ownership (V1)` |    12 |          -0.17% |             0.62% |           8.23 pp | [-5.40%, 5.06%] |                  7 / 5 / 0 | inconclusive |
| `[04] d806fa0 = d806fa0 = perf: lock repair set version-silently, mark only rotation nodes (V2)` |    12 |           1.01% |             0.54% |           6.17 pp | [-2.91%, 4.93%] |                  7 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] ba6896d" [434838.794, 407863.691, 464882.937, 453353.54, 468263.065, 463236.948, 474698.063, 448408.076, 497859.011, 381283.301, 495490.549, 480388.55]
    line "B [02] d806fa0" [450833.148, 447786.494, 421634.748, 415759.9, 467876.38, 486769.871, 457611.368, 483077.206, 492779.167, 351867.828, 533000.731, 491377.657]
    line "C [03] ba6896d" [453847.303, 486784.878, 397154.131, 456132.502, 422748.032, 466846.572, 456174.422, 451234.508, 479667.149, 392091.678, 489853.293, 491771.04]
    line "D [04] d806fa0" [476553.724, 467006.359, 448202.955, 455893.494, 442920.718, 456567.756, 477152.685, 457473.071, 470411.962, 360633.168, 512939.111, 493573.285]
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
