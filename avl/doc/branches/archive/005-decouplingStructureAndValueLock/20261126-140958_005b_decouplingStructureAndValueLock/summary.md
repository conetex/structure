# commit benchmark summary - 2026-11-26 14:59:47

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties' `
    -Commits `
        'main', `
        'HEAD', `
        'main', `
        'HEAD'
```

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|      `[01] main = 24a6f98 = bench: removed read hold` | 8 | 1,216,472.804 | 1,225,346.996 |  57,996.018 |  4.77% | 1,093,688.374 | 1,286,313.753 |   13.180 |  +/-48,493.589 |       0.00% |                baseline/noisy |
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` | 8 | 1,189,711.211 | 1,184,477.217 | 132,505.311 | 11.14% |   978,814.095 | 1,345,213.157 |   13.601 | +/-110,794.815 |      -2.20% |            inconclusive/noisy |
|      `[03] main = 24a6f98 = bench: removed read hold` | 8 | 1,173,111.490 | 1,219,268.634 | 107,693.789 |  9.18% |   976,629.542 | 1,267,919.104 |   13.750 |  +/-90,048.567 |      -3.56% |            inconclusive/noisy |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` | 8 | 1,253,066.760 | 1,253,688.866 |  69,218.940 |  5.52% | 1,130,674.497 | 1,330,844.598 |   12.804 |  +/-57,877.678 |       3.01% |            inconclusive/noisy |

### paired analysis

|                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` |     8 |          -2.32% |            -3.08% |           8.52 pp |  [-9.45%, 4.81%] |                  4 / 4 / 0 | inconclusive |
|      `[03] main = 24a6f98 = bench: removed read hold` |     8 |          -3.64% |            -0.74% |           6.58 pp |  [-9.14%, 1.87%] |                  3 / 5 / 0 | inconclusive |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` |     8 |           3.29% |             3.11% |           8.76 pp | [-4.03%, 10.61%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [1286313.753, 1227362.102, 1093688.374, 1202155.146, 1193024.541, 1223331.89, 1250844.124, 1255062.501]
    line "B [02] HEAD" [1345213.157, 1296577.406, 978814.095, 1064046.488, 1226277.067, 1331791.995, 1132292.113, 1142677.367]
    line "C [03] main" [1267919.104, 1240176.206, 976629.542, 1165861.905, 1198753.8, 1239783.467, 1041426.786, 1254341.108]
    line "D [04] HEAD" [1330844.598, 1310963.436, 1323885.743, 1251285.735, 1226014.107, 1194773.963, 1130674.497, 1256091.997]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|      `[01] main = 24a6f98 = bench: removed read hold` | 8 | 10,583,817.967 | 10,682,429.520 | 519,573.274 | 4.91% |  9,808,677.455 | 11,259,302.295 |    3.030 | +/-434,443.151 |       0.00% |                baseline/noisy |
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` | 8 | 13,046,787.624 | 13,166,397.685 | 489,702.273 | 3.75% | 12,325,996.412 | 13,548,955.361 |    2.456 | +/-409,466.401 |      23.27% |    relevant-improvement/noisy |
|      `[03] main = 24a6f98 = bench: removed read hold` | 8 | 10,599,780.029 | 10,714,867.059 | 313,678.199 | 2.96% | 10,012,223.674 | 10,933,286.147 |    3.021 | +/-262,283.208 |       0.15% |           inconclusive/usable |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` | 8 | 12,956,292.568 | 13,172,405.178 | 627,312.584 | 4.84% | 11,956,970.450 | 13,749,798.694 |    2.475 | +/-524,529.781 |      22.42% |    relevant-improvement/noisy |

### paired analysis

|                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` |     8 |          23.43% |            22.82% |           5.61 pp | [18.75%, 28.12%] |                  8 / 0 / 0 | relevant-improvement |
|      `[03] main = 24a6f98 = bench: removed read hold` |     8 |           0.41% |             0.64% |           6.67 pp |  [-5.16%, 5.99%] |                  5 / 3 / 0 |         inconclusive |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` |     8 |          22.70% |            22.43% |           8.92 pp | [15.24%, 30.16%] |                  8 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [11195485.421, 11259302.295, 10752762.603, 10176293.148, 10612096.437, 10762738.096, 10103188.282, 9808677.455]
    line "B [02] HEAD" [13337933.253, 13548955.361, 12650922.541, 12994862.116, 12531159.511, 13487043.482, 13497428.318, 12325996.412]
    line "C [03] main" [10012223.674, 10697743.254, 10767960.15, 10880623.612, 10731990.864, 10325158.271, 10933286.147, 10449254.258]
    line "D [04] HEAD" [13560490.764, 12418792.738, 13202569.583, 13749798.694, 11956970.45, 13142240.772, 12400957.524, 13218520.022]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
|      `[01] main = 24a6f98 = bench: removed read hold` | 12 | 375,712.381 | 374,505.898 |  7,657.162 | 2.04% | 362,738.070 | 391,378.110 |   15.976 | +/-4,865.161 |       0.00% |               baseline/usable |
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` | 12 | 394,167.119 | 396,253.619 |  8,364.388 | 2.12% | 377,839.047 | 406,417.142 |   15.228 | +/-5,314.514 |       4.91% |           inconclusive/usable |
|      `[03] main = 24a6f98 = bench: removed read hold` | 12 | 375,226.345 | 375,944.707 |  9,443.560 | 2.52% | 358,002.158 | 393,074.172 |   16.000 | +/-6,000.192 |      -0.13% |             equivalent/usable |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` | 12 | 393,430.081 | 393,047.010 | 11,066.799 | 2.81% | 378,144.663 | 407,681.408 |   15.262 | +/-7,031.556 |       4.72% |           inconclusive/usable |

### paired analysis

|                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] HEAD = ee492a5 = refactor: added nodeValueLock` |    12 |           4.93% |             4.29% |           2.17 pp |  [3.55%, 6.31%] |                 12 / 0 / 0 | inconclusive |
|      `[03] main = 24a6f98 = bench: removed read hold` |    12 |          -0.12% |             0.07% |           1.88 pp | [-1.32%, 1.07%] |                  6 / 6 / 0 |   equivalent |
| `[04] HEAD = ee492a5 = refactor: added nodeValueLock` |    12 |           4.74% |             4.79% |           3.00 pp |  [2.83%, 6.64%] |                 12 / 0 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] main" [376535.356, 381127.491, 368444.199, 369668.614, 362738.07, 373092.553, 372284.189, 373482.526, 391378.11, 383830.078, 380438.113, 375529.269]
    line "B [02] HEAD" [385594.619, 406417.142, 377839.047, 384560.585, 397705.599, 400063.071, 388774.862, 395254.389, 402435.767, 399797.05, 394310.445, 397252.848]
    line "C [03] main" [369310.452, 393074.172, 372460.608, 369138.768, 358002.158, 377370.652, 378667.731, 374518.762, 380059.023, 382453.181, 383567.981, 364092.653]
    line "D [04] HEAD" [389186.23, 405136.225, 378144.663, 393096.1, 397869.81, 385160.668, 380635.924, 406952.777, 392997.919, 407681.408, 404743.278, 379555.964]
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
