# commit benchmark summary - 2026-12-01 13:39:48

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '4782200', `
        '0479b740991961e9e22a0c3c45aa9ce6d24a081b' `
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

|                                                                                                      Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                              `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 13,799,737.214 | 13,869,335.774 | 286,504.134 | 2.08% | 13,461,891.027 | 14,213,038.067 |    2.320 | +/-239,561.511 |       0.00% |               baseline/usable |
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` | 8 | 13,538,092.589 | 13,686,767.907 | 619,556.033 | 4.58% | 12,548,976.302 | 14,205,879.778 |    2.368 | +/-518,044.112 |      -1.90% |            inconclusive/noisy |

### paired analysis

|                                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` |     8 |          -1.89% |            -1.63% |           4.18 pp | [-5.39%, 1.60%] |                  2 / 6 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-atomic-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [13928650.228, 13518818.28, 14213038.067, 14059321.556, 13461891.027, 13935377.041, 13810021.32, 13470780.194]
    line "B [02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b" [12812168.485, 14129740.246, 14011467.335, 13591764.308, 12548976.302, 14205879.778, 13781771.505, 13222972.75]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                                      Commit | n |    Mean ops/s |        Median |      StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                              `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 1,481,016.336 | 1,499,007.721 |  55,222.288 | 3.73% | 1,365,138.757 | 1,532,428.632 |   10.817 | +/-46,174.324 |       0.00% |                baseline/noisy |
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` | 8 | 1,914,798.851 | 1,936,781.774 | 101,766.095 | 5.31% | 1,727,344.165 | 2,025,206.479 |    8.377 | +/-85,092.104 |      29.29% |    relevant-improvement/noisy |

### paired analysis

|                                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` |     8 |          29.33% |            30.95% |           5.92 pp | [24.38%, 34.28%] |                  8 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [1478517.109, 1492518.114, 1365138.757, 1438339.849, 1505497.328, 1516473.475, 1519217.421, 1532428.632]
    line "B [02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b" [1937457.468, 1727344.165, 1817870.343, 1882313.944, 2012556.693, 2025206.479, 1936106.079, 1979535.635]
```

## parallel-replace

Scenario: [parallel-replace.properties](../../../../../benchmark-commits/scenarios/parallel-replace.properties)

|                                                                                                      Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                              `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 8 | 15,477,632.926 | 15,767,692.193 | 887,740.592 | 5.74% | 14,105,702.848 | 16,498,237.705 |    2.074 | +/-742,287.641 |       0.00% |                baseline/noisy |
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` | 8 | 15,503,690.629 | 15,608,141.104 | 960,927.381 | 6.20% | 13,732,913.627 | 16,536,009.797 |    2.071 | +/-803,483.051 |       0.17% |            inconclusive/noisy |

### paired analysis

|                                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` |     8 |           0.44% |            -0.70% |           8.28 pp | [-6.49%, 7.36%] |                  4 / 4 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-replace measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 4782200" [16498237.705, 14310593.636, 15123047.018, 16146992.532, 15544066.871, 14105702.848, 15991317.514, 16101105.28]
    line "B [02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b" [15929047.245, 15117689.322, 13732913.627, 15287234.963, 16536009.797, 16213418.032, 14781784.37, 16431427.673]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                      Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|                              `[01] 4782200 = 4782200 = fix: keep repair obligations visible (leaks L1, L2)` | 12 | 365,032.293 | 365,506.202 | 22,031.502 | 6.04% | 309,718.233 | 390,284.500 |   16.497 | +/-13,998.243 |       0.00% |                baseline/noisy |
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` | 12 | 484,586.212 | 479,126.926 | 28,225.309 | 5.82% | 445,214.517 | 542,657.172 |   12.419 | +/-17,933.626 |      32.75% |    relevant-improvement/noisy |

### paired analysis

|                                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b = 0479b74 = perf: start publication repair at locked parent` |    12 |          33.10% |            33.17% |           9.65 pp | [26.97%, 39.23%] |                 12 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 4782200" [366879.404, 348566.398, 364132.999, 390284.5, 309718.233, 360828.427, 374456.647, 385419.283, 385865.932, 381124.654, 354586.248, 358524.787]
    line "B [02] 0479b740991961e9e22a0c3c45aa9ce6d24a081b" [445214.517, 473192.833, 481897.222, 516396.217, 477946.623, 476281.983, 476811.735, 517074.315, 446801.115, 542657.172, 480307.228, 480453.579]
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
