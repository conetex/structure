# commit benchmark summary - 2026-12-03 21:53:05

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\not-calibrated_single-find.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_parallel-find.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_parallel-read-insert.properties' `
    -Commits `
        'HEAD', `
        'HEAD'
```

```text
scenario=not-calibrated_single-find operation=find threads=1 keyRange=200000 prefilled=true operations=20000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_parallel-find operation=find threads=16 keyRange=200000 prefilled=true operations=64000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_parallel-read-insert operation=read-insert threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## not-calibrated_parallel-find

Scenario: [not-calibrated_parallel-find.properties](../../../../../benchmark-commits/scenarios/not-calibrated_parallel-find.properties)

|                                            Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 5ddb072 = feat: find implementation` | 8 | 17,820,616.092 | 17,822,390.981 | 650,564.611 | 3.65% | 16,942,549.614 | 19,062,711.496 |    3.595 | +/-543,972.051 |       0.00% |                baseline/noisy |
| `[02] HEAD = 5ddb072 = feat: find implementation` | 8 | 17,398,305.904 | 17,313,019.265 | 277,378.902 | 1.59% | 17,109,859.252 | 17,905,692.564 |    3.679 | +/-231,931.414 |      -2.37% |           inconclusive/usable |

### paired analysis

|                             Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] HEAD = 5ddb072 = feat: find implementation` |     8 |          -2.24% |            -3.27% |           4.34 pp | [-5.87%, 1.39%] |                  3 / 5 / 0 | inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_parallel-find measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] HEAD" [19062711.496, 17866211.555, 18262426.561, 17438277.761, 17281187.027, 17778570.406, 17932994.319, 16942549.614]
    line "B [02] HEAD" [17109859.252, 17151398.233, 17631081.79, 17562377.173, 17905692.564, 17199999.688, 17344565.457, 17281473.073]
```

## not-calibrated_parallel-read-insert

Scenario: [not-calibrated_parallel-read-insert.properties](../../../../../benchmark-commits/scenarios/not-calibrated_parallel-read-insert.properties)

|                                            Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 5ddb072 = feat: find implementation` | 8 | 3,213,791.832 | 3,260,072.891 | 217,849.021 |  6.78% | 2,860,916.969 | 3,470,073.683 |    4.999 | +/-182,155.280 |       0.00% |                baseline/noisy |
| `[02] HEAD = 5ddb072 = feat: find implementation` | 8 | 2,969,780.300 | 3,056,365.099 | 380,080.300 | 12.80% | 2,170,240.236 | 3,338,714.785 |    5.481 | +/-317,805.575 |      -7.59% |            inconclusive/noisy |

### paired analysis

|                             Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
| `[02] HEAD = 5ddb072 = feat: find implementation` |     8 |          -7.29% |            -5.92% |          12.70 pp | [-17.91%, 3.33%] |                  2 / 6 / 0 | inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_parallel-read-insert measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] HEAD" [3380649.895, 3470073.683, 3230680.415, 3145784.604, 3289465.366, 3388904.447, 2860916.969, 2943859.279]
    line "B [02] HEAD" [3338714.785, 3119817.265, 3321689.773, 2865057.784, 2170240.236, 2992912.932, 2777490.963, 3172318.665]
```

## not-calibrated_single-find

Scenario: [not-calibrated_single-find.properties](../../../../../benchmark-commits/scenarios/not-calibrated_single-find.properties)

|                                            Commit |  n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------:|---:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
| `[01] HEAD = 5ddb072 = feat: find implementation` | 12 | 2,889,123.130 | 2,922,846.858 | 291,266.113 | 10.08% | 2,473,000.461 | 3,528,323.796 |    6.986 | +/-185,062.907 |       0.00% |                baseline/noisy |
| `[02] HEAD = 5ddb072 = feat: find implementation` | 12 | 3,076,263.736 | 3,060,357.173 | 321,075.058 | 10.44% | 2,393,692.267 | 3,466,892.417 |    6.572 | +/-204,002.735 |       6.48% |            inconclusive/noisy |

### paired analysis

|                             Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
| `[02] HEAD = 5ddb072 = feat: find implementation` |    12 |           7.04% |            11.08% |          11.80 pp | [-0.45%, 14.54%] |                  9 / 3 / 0 | inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_single-find measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] HEAD" [3528323.796, 2981654.224, 3110745.592, 2896195.656, 2473000.461, 2627124.588, 2545521.627, 2995603.413, 2625185.722, 2943548.495, 3040428.764, 2902145.221]
    line "B [02] HEAD" [3204651.154, 3399351.458, 3364385.264, 2393692.267, 2830239.81, 2767889.493, 2985343.219, 3466892.417, 3116983.411, 3003730.934, 2951769.155, 3430236.25]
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
