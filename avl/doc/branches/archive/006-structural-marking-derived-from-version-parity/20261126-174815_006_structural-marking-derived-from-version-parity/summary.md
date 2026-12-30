# commit benchmark summary - 2026-11-26 18:37:13

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties' `
    -Commits `
        '005_decouplingStructureAndValueLock', `
        '006_structural-marking-derived-from-version-parity', `
        '005_decouplingStructureAndValueLock', `
        '006_structural-marking-derived-from-version-parity'
```

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                                                        Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                          `[01] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 8 | 1,295,507.261 | 1,309,718.890 | 50,139.568 | 3.87% | 1,177,641.025 | 1,334,707.771 |   12.368 | +/-41,924.389 |       0.00% |                baseline/noisy |
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,325,600.782 | 1,336,608.237 | 46,444.936 | 3.50% | 1,215,118.163 | 1,362,562.896 |   12.084 | +/-38,835.108 |       2.32% |            inconclusive/noisy |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 8 | 1,320,840.729 | 1,319,212.157 | 17,369.794 | 1.32% | 1,297,733.108 | 1,350,499.647 |   12.115 | +/-14,523.819 |       1.96% |           inconclusive/usable |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 1,327,359.931 | 1,326,855.549 | 14,949.903 | 1.13% | 1,304,560.501 | 1,346,991.229 |   12.055 | +/-12,500.417 |       2.46% |           inconclusive/usable |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |           2.49% |             1.71% |           6.02 pp | [-2.55%, 7.52%] |                  7 / 1 / 0 | inconclusive |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` |     8 |           2.09% |             0.96% |           4.17 pp | [-1.40%, 5.58%] |                  5 / 3 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |           2.61% |             1.53% |           4.74 pp | [-1.35%, 6.58%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 005_decouplingStructureAndValueLock" [1321309.559, 1288165.205, 1306649.258, 1312788.521, 1295255.278, 1334707.771, 1327541.469, 1177641.025]
    line "B [02] 006_structural-marking-derived-from-version-parity" [1328591.789, 1340244.483, 1337352.412, 1326933.676, 1215118.163, 1335864.061, 1362562.896, 1358138.776]
    line "C [03] 005_decouplingStructureAndValueLock" [1305641.589, 1321852.93, 1337948.43, 1309816.742, 1297733.108, 1326662.003, 1350499.647, 1316571.383]
    line "D [04] 006_structural-marking-derived-from-version-parity" [1346991.229, 1309714.928, 1324666.23, 1335229.983, 1304560.501, 1327621.188, 1326089.91, 1344005.476]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                                                        Commit | n |     Mean ops/s |         Median |        StdDev |     CV |            Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|---------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
|                                          `[01] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 8 | 12,351,117.230 | 12,868,445.003 | 1,325,975.808 | 10.74% |  9,946,050.447 | 13,711,602.158 |    2.620 | +/-1,108,719.669 |       0.00% |                baseline/noisy |
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 11,659,584.720 | 12,266,342.339 | 1,347,275.667 | 11.56% |  9,108,891.129 | 12,958,098.127 |    2.781 | +/-1,126,529.626 |      -5.60% |            inconclusive/noisy |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 8 | 12,880,305.104 | 13,050,757.869 |   900,658.981 |  6.99% | 10,717,550.022 | 13,598,960.699 |    2.497 |   +/-753,089.401 |       4.28% |            inconclusive/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 8 | 12,137,585.704 | 12,605,522.455 | 1,142,950.668 |  9.42% |  9,809,848.953 | 13,083,320.884 |    2.659 |   +/-955,682.508 |      -1.73% |            inconclusive/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |          -5.45% |            -3.80% |           7.04 pp |  [-11.33%, 0.44%] |                  1 / 7 / 0 | inconclusive |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` |     8 |           5.19% |             1.12% |          12.62 pp |  [-5.37%, 15.74%] |                  4 / 4 / 0 | inconclusive |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |     8 |          -0.95% |            -3.73% |          13.10 pp | [-11.91%, 10.00%] |                  1 / 7 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 005_decouplingStructureAndValueLock" [13059343.944, 12163856.575, 13711602.158, 13270312.068, 10781096.506, 9946050.447, 12677546.061, 13199130.078]
    line "B [02] 006_structural-marking-derived-from-version-parity" [12502886.897, 12705265.475, 11046902.906, 12084891.985, 10421948.545, 9108891.129, 12447792.693, 12958098.127]
    line "C [03] 005_decouplingStructureAndValueLock" [13027271.167, 13063442.609, 13038073.129, 13598960.699, 10717550.022, 13446035.199, 13012281.316, 13138826.69]
    line "D [04] 006_structural-marking-derived-from-version-parity" [11746395.325, 11310902.094, 13083320.884, 12898744.013, 9809848.953, 12989657.837, 12312300.897, 12949515.625]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                                        Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|                                          `[01] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 12 | 400,740.000 | 404,273.777 | 13,109.450 | 3.27% | 377,769.970 | 417,117.078 |   14.987 |  +/-8,329.403 |       0.00% |                baseline/noisy |
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 394,437.285 | 406,481.848 | 26,475.900 | 6.71% | 317,237.186 | 411,890.075 |   15.286 | +/-16,822.098 |      -1.57% |              equivalent/noisy |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` | 12 | 396,874.857 | 406,883.232 | 20,693.140 | 5.21% | 351,472.557 | 414,783.518 |   15.158 | +/-13,147.882 |      -0.96% |              equivalent/noisy |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` | 12 | 394,202.514 | 397,164.261 | 13,503.375 | 3.43% | 365,678.951 | 409,855.357 |   15.237 |  +/-8,579.693 |      -1.63% |              equivalent/noisy |

### paired analysis

|                                                                                                         Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|------------------------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
| `[02] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |    12 |          -1.62% |            -0.46% |           5.08 pp | [-4.85%, 1.61%] |                  5 / 7 / 0 | equivalent |
|                                          `[03] 005_decouplingStructureAndValueLock = 3b64d22 = refactor: added nodeValueLock` |    12 |          -0.99% |            -0.46% |           3.36 pp | [-3.13%, 1.14%] |                  5 / 7 / 0 | equivalent |
| `[04] 006_structural-marking-derived-from-version-parity = ea468b0 = refactor: derive structural marking from version parity` |    12 |          -1.58% |            -1.54% |           3.39 pp | [-3.74%, 0.58%] |                  5 / 7 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 005_decouplingStructureAndValueLock" [377769.97, 405699.376, 387457.49, 396220.317, 379249.574, 402014.985, 406964.519, 415988.256, 417117.078, 410335.009, 407215.246, 402848.177]
    line "B [02] 006_structural-marking-derived-from-version-parity" [317237.186, 398096.134, 395762.5, 376304.757, 387946.317, 410236.896, 407753.204, 406872.734, 407377.077, 407679.574, 406090.961, 411890.075]
    line "C [03] 005_decouplingStructureAndValueLock" [351472.557, 396947.138, 399795.973, 365088.009, 378321.304, 406873.556, 411924.769, 410710.171, 412118.286, 407570.093, 414783.518, 406892.907]
    line "D [04] 006_structural-marking-derived-from-version-parity" [387500.347, 394987.407, 391123.938, 379676.324, 381505.472, 407453.091, 365678.951, 409855.357, 403536.432, 403759.678, 399341.114, 406012.051]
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
