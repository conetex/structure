# commit benchmark summary - 2026-11-27 23:26:46

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        'f811cea8ba317ab885a79bb05d69935019ed416d', `
        '851ef6d', `
        'f811cea8ba317ab885a79bb05d69935019ed416d', `
        '851ef6d' `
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
| `[01] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 8 | 781,350.277 | 682,415.679 | 330,638.686 | 42.32% | 440,476.108 | 1,298,235.251 |   23.342 | +/-276,464.783 |       0.00% |                baseline/noisy |
|                                    `[02] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` | 8 | 788,932.612 | 643,309.630 | 266,336.878 | 33.76% | 599,996.719 | 1,243,598.857 |   21.920 | +/-222,698.584 |       0.97% |            inconclusive/noisy |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 8 | 910,006.582 | 746,524.348 | 268,197.546 | 29.47% | 666,981.935 | 1,261,368.915 |   18.848 | +/-224,254.389 |      16.47% |            inconclusive/noisy |
|                                    `[04] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` | 8 | 755,137.606 | 702,985.860 | 224,617.383 | 29.75% | 578,764.879 | 1,289,013.099 |   22.355 | +/-187,814.671 |      -3.35% |            inconclusive/noisy |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                                    `[02] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` |     8 |           5.13% |             0.35% |          18.95 pp | [-10.72%, 20.97%] |                  4 / 4 / 0 | inconclusive |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` |     8 |          25.08% |             8.04% |          38.91 pp |  [-7.46%, 57.62%] |                  5 / 3 / 0 | inconclusive |
|                                    `[04] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` |     8 |           4.16% |             0.85% |          29.54 pp | [-20.53%, 28.86%] |                  4 / 4 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] f811cea8ba317ab885a79bb05d69935019ed416d" [440476.108, 672881.943, 1298235.251, 691949.414, 701553.157, 530839.087, 617583.452, 1297283.806]
    line "B [02] 851ef6d" [634938.262, 738010.89, 1243598.857, 638710.431, 599996.719, 622352.35, 647908.829, 1185944.559]
    line "C [03] f811cea8ba317ab885a79bb05d69935019ed416d" [717610.812, 765847.476, 1261368.915, 707659.413, 666981.935, 727201.22, 1235686.617, 1197696.267]
    line "D [04] 851ef6d" [716823.529, 689148.191, 1289013.099, 742538.922, 625015.874, 636555.271, 578764.879, 763241.084]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                        Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 12 | 380,278.101 | 394,273.031 | 71,566.249 | 18.82% | 289,131.792 | 480,203.164 |   16.321 | +/-45,471.332 |       0.00% |                baseline/noisy |
|                                    `[02] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` | 12 | 329,014.166 | 327,852.060 | 45,372.868 | 13.79% | 263,440.395 | 409,390.708 |   18.551 | +/-28,828.739 |     -13.48% |     relevant-regression/noisy |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` | 12 | 348,373.523 | 324,419.313 | 66,875.190 | 19.20% | 270,727.332 | 493,789.596 |   17.732 | +/-42,490.755 |      -8.39% |            inconclusive/noisy |
|                                    `[04] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` | 12 | 369,838.861 | 326,960.990 | 93,162.104 | 25.19% | 192,098.078 | 490,107.899 |   17.370 | +/-59,192.776 |      -2.75% |            inconclusive/noisy |

### paired analysis

|                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |              Effect |
|--------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|--------------------:|
|                                    `[02] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` |    12 |         -12.26% |            -8.69% |           9.59 pp | [-18.35%, -6.16%] |                 0 / 12 / 0 | relevant-regression |
| `[03] f811cea8ba317ab885a79bb05d69935019ed416d = f811cea = perf: reuse locked height snapshots during repair` |    12 |          -4.89% |            -0.88% |          28.60 pp | [-23.06%, 13.29%] |                  6 / 6 / 0 |        inconclusive |
|                                    `[04] 851ef6d = 851ef6d = perf: reuse computed height in repair fast path` |    12 |           0.68% |             2.02% |          32.34 pp | [-19.86%, 21.23%] |                  8 / 4 / 0 |        inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] f811cea8ba317ab885a79bb05d69935019ed416d" [340981.41, 289131.792, 438264.871, 428877.929, 367956.386, 310132.284, 291459.29, 480203.164, 467301.358, 300568.783, 420589.676, 427870.274]
    line "B [02] 851ef6d" [324605.304, 263440.395, 377592.55, 409390.708, 320104.994, 288300.787, 276655.906, 334254.881, 334635.439, 296545.34, 331098.815, 391544.868]
    line "C [03] f811cea8ba317ab885a79bb05d69935019ed416d" [332139.386, 493789.596, 322289.588, 270727.332, 333567.961, 315773.703, 293891.886, 326549.038, 314465.518, 313507.247, 427741.86, 436039.163]
    line "D [04] 851ef6d" [486480.011, 490107.899, 328391.515, 192098.078, 325530.464, 324482.007, 309365.271, 486737.281, 322435.728, 312606.726, 431876.652, 427954.694]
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
