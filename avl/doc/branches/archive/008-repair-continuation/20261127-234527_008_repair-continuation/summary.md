# commit benchmark summary - 2026-11-28 00:29:35

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        'f811cea8ba317ab885a79bb05d69935019ed416d', `
        'd18efe063aa1210ce9119127db589d9310af9d03', `
        'f811cea8ba317ab885a79bb05d69935019ed416d', `
        'd18efe063aa1210ce9119127db589d9310af9d03' `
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
| `[01] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 8 | 680,412.037 | 650,512.626 | 138,816.596 | 20.40% | 534,086.269 |   997,527.895 |   24.217 | +/-116,072.020 |       0.00% |                baseline/noisy |
|           `[02] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 8 | 606,945.914 | 589,203.433 |  75,401.474 | 12.42% | 533,026.292 |   748,896.732 |   26.691 |  +/-63,047.227 |     -10.80% |            inconclusive/noisy |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 8 | 689,105.883 | 620,146.008 | 241,309.344 | 35.02% | 503,252.432 | 1,273,620.050 |   24.858 | +/-201,771.717 |       1.28% |            inconclusive/noisy |
|           `[04] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 8 | 743,947.400 | 665,797.974 | 259,337.344 | 34.86% | 548,798.570 | 1,363,317.444 |   23.059 | +/-216,845.898 |       9.34% |            inconclusive/noisy |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|           `[02] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |     8 |          -9.22% |           -10.33% |          12.52 pp |  [-19.69%, 1.25%] |                  1 / 7 / 0 | inconclusive |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` |     8 |          -0.15% |            -1.29% |          14.77 pp | [-12.50%, 12.20%] |                  4 / 4 / 0 | inconclusive |
|           `[04] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |     8 |           7.41% |             3.52% |          13.52 pp |  [-3.89%, 18.71%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] f811cea8ba317ab885a79bb05d69935019ed416d" [679704.426, 650156.471, 650706.948, 997527.895, 534086.269, 581193.004, 650318.304, 699602.981]
    line "B [02] d18efe063aa1210ce9119127db589d9310af9d03" [533026.292, 543419.085, 551441.017, 748896.732, 600415.914, 577990.951, 615215.97, 685161.35]
    line "C [03] f811cea8ba317ab885a79bb05d69935019ed416d" [647998.864, 663675.165, 503252.432, 1273620.05, 574310.661, 609697.877, 613740.235, 626551.78]
    line "D [04] d18efe063aa1210ce9119127db589d9310af9d03" [708829.424, 757888.297, 621423.769, 1363317.444, 548798.57, 612946.968, 622766.523, 715608.203]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                        Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 12 | 403,165.486 | 410,823.316 | 38,906.569 | 9.65% | 320,081.038 | 445,580.354 |   15.029 | +/-24,720.221 |       0.00% |                baseline/noisy |
|           `[02] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 12 | 398,265.635 | 406,726.323 | 30,376.457 | 7.63% | 320,844.974 | 436,531.334 |   15.156 | +/-19,300.410 |      -1.22% |              equivalent/noisy |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 12 | 405,734.887 | 409,410.331 | 27,661.181 | 6.82% | 353,870.482 | 444,233.631 |   14.854 | +/-17,575.194 |       0.64% |            inconclusive/noisy |
|           `[04] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` | 12 | 412,132.361 | 409,913.315 | 13,286.310 | 3.22% | 392,208.732 | 439,844.927 |   14.572 |  +/-8,441.776 |       2.22% |            inconclusive/noisy |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|           `[02] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |    12 |          -0.90% |            -1.39% |           5.63 pp |  [-4.47%, 2.68%] |                  3 / 9 / 0 |   equivalent |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` |    12 |           1.25% |             0.64% |           9.24 pp |  [-4.62%, 7.12%] |                  7 / 5 / 0 | inconclusive |
|           `[04] d18efe063aa1210ce9119127db589d9310af9d03 = d18efe0 = perf: skip duplicate parent repair scan` |    12 |           3.13% |            -0.97% |          10.87 pp | [-3.78%, 10.03%] |                  4 / 8 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] f811cea8ba317ab885a79bb05d69935019ed416d" [320081.038, 406799.982, 412719.73, 401227.365, 415557.276, 427086.522, 420927.609, 407121.292, 408926.902, 330482.174, 441475.593, 445580.354]
    line "B [02] d18efe063aa1210ce9119127db589d9310af9d03" [320844.974, 397380.2, 402118.545, 387904.624, 411334.1, 423216.954, 413908.573, 419813.442, 377084.353, 377352.192, 436531.334, 411698.326]
    line "C [03] f811cea8ba317ab885a79bb05d69935019ed416d" [353870.482, 380284.555, 408141.498, 406253.261, 365044.879, 402605.029, 423669.688, 410679.164, 419257.213, 412250.001, 444233.631, 442529.247]
    line "D [04] d18efe063aa1210ce9119127db589d9310af9d03" [408854.496, 403152.526, 400743.73, 405129.679, 404499.12, 414467.307, 416526.783, 392208.732, 417119.621, 410972.134, 439844.927, 432069.276]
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
