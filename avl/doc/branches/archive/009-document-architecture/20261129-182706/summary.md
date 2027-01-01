# commit benchmark summary - 2026-11-29 19:11:44

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-atomic-update.properties', `
        '.\benchmark-commits\scenarios\parallel-replace.properties', `
        '.\benchmark-commits\scenarios\single-create.properties' `
    -Commits `
        '007-repair-object-monitors', `
        '009-document-architecture', `
        '009-document-architecture', `
        '007-repair-object-monitors'
```

```text
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-atomic-update operation=insert-or-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-replace operation=insert-or-replace threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-atomic-update

Scenario: [parallel-atomic-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                      Commit | n |     Mean ops/s |         Median |        StdDev |     CV |            Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|---------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
| `[01] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 13,428,872.305 | 13,824,438.634 | 1,813,892.416 | 13.51% |  9,041,475.338 | 14,694,792.377 |    2.436 | +/-1,516,692.980 |       0.00% |                baseline/noisy |
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 12,875,543.464 | 13,939,566.683 | 2,099,692.439 | 16.31% |  8,311,718.536 | 14,454,801.259 |    2.563 | +/-1,755,665.746 |      -4.12% |            inconclusive/noisy |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 13,085,647.049 | 13,593,305.845 | 1,306,882.243 |  9.99% | 11,002,385.386 | 14,576,898.904 |    2.468 | +/-1,092,754.513 |      -2.56% |            inconclusive/noisy |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 12,740,889.133 | 13,576,380.900 | 2,346,884.318 | 18.42% |  7,303,550.747 | 14,608,074.047 |    2.627 | +/-1,962,356.167 |      -5.12% |            inconclusive/noisy |

### paired analysis

|                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |          -4.26% |            -4.70% |           7.45 pp | [-10.49%, 1.96%] |                  3 / 5 / 0 | inconclusive |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |          -1.51% |            -0.61% |          11.15 pp | [-10.84%, 7.81%] |                  3 / 5 / 0 | inconclusive |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` |     8 |          -5.75% |            -4.30% |           7.70 pp | [-12.18%, 0.69%] |                  1 / 7 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-atomic-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007-repair-object-monitors" [13710792.009, 13867521.831, 14093417.159, 13682453.681, 14559170.608, 13781355.437, 14694792.377, 9041475.338]
    line "B [02] 009-document-architecture" [11684556.27, 14454801.259, 12290550.771, 14040777.313, 13977022.387, 14342810.196, 13902110.979, 8311718.536]
    line "C [03] 009-document-architecture" [11412084.634, 13810625.68, 14150629.471, 12534185.031, 13375986.009, 13822381.278, 14576898.904, 11002385.386]
    line "D [04] 007-repair-object-monitors" [14608074.047, 12906400.885, 13790807.16, 11916981.688, 14159662.943, 13361954.64, 13879680.95, 7303550.747]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                      Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 1,492,848.483 | 1,518,059.469 | 69,175.834 | 4.63% | 1,328,793.433 | 1,537,931.351 |   10.740 | +/-57,841.635 |       0.00% |                baseline/noisy |
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 1,479,931.059 | 1,505,771.572 | 75,657.722 | 5.11% | 1,353,927.690 | 1,553,838.609 |   10.837 | +/-63,261.489 |      -0.87% |            inconclusive/noisy |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 1,519,227.292 | 1,519,599.657 | 25,041.584 | 1.65% | 1,484,492.197 | 1,549,125.960 |   10.534 | +/-20,938.615 |       1.77% |           inconclusive/usable |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 1,492,034.634 | 1,487,581.542 | 34,880.246 | 2.34% | 1,442,248.581 | 1,542,861.721 |   10.729 | +/-29,165.249 |      -0.05% |             equivalent/usable |

### paired analysis

|                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |          -0.74% |             0.19% |           5.51 pp | [-5.35%, 3.87%] |                  4 / 4 / 0 | inconclusive |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |           1.94% |             1.37% |           4.58 pp | [-1.89%, 5.77%] |                  5 / 3 / 0 | inconclusive |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` |     8 |           0.16% |            -0.74% |           5.77 pp | [-4.66%, 4.98%] |                  3 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007-repair-object-monitors" [1537931.351, 1521490.815, 1328793.433, 1514628.122, 1529829.49, 1534462.596, 1495107.266, 1480544.79]
    line "B [02] 009-document-architecture" [1353927.69, 1449276.189, 1388363.444, 1492010.28, 1519532.864, 1550494.99, 1553838.609, 1532004.405]
    line "C [03] 009-document-architecture" [1507589.583, 1484492.197, 1487355.848, 1541568.05, 1544487.386, 1520060.649, 1549125.96, 1519138.664]
    line "D [04] 007-repair-object-monitors" [1442248.581, 1499653.603, 1495371.223, 1466515.944, 1471359.712, 1538474.423, 1542861.721, 1479791.861]
```

## parallel-replace

Scenario: [parallel-replace.properties](../../../../../benchmark-commits/scenarios/parallel-replace.properties)

|                                                                                      Commit | n |     Mean ops/s |         Median |        StdDev |     CV |            Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|---------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
| `[01] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 11,521,271.831 | 12,046,974.691 | 1,571,059.482 | 13.64% |  8,640,580.448 | 13,331,034.841 |    2.829 | +/-1,313,647.307 |       0.00% |                baseline/noisy |
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 12,620,839.914 | 13,193,933.933 | 2,106,073.927 | 16.69% |  9,672,560.258 | 14,729,294.214 |    2.604 | +/-1,761,001.652 |       9.54% |            inconclusive/noisy |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 8 | 12,749,885.087 | 13,279,072.642 | 1,896,782.365 | 14.88% |  9,100,837.536 | 14,611,115.571 |    2.568 | +/-1,586,001.723 |      10.66% |            inconclusive/noisy |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 8 | 12,077,837.553 | 12,115,646.587 | 1,163,204.389 |  9.63% | 10,080,953.840 | 13,420,556.325 |    2.672 |   +/-972,617.734 |       4.83% |            inconclusive/noisy |

### paired analysis

|                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |           9.83% |             9.33% |          13.96 pp | [-1.84%, 21.50%] |                  5 / 3 / 0 | inconclusive |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |     8 |          11.65% |            11.79% |          17.34 pp | [-2.85%, 26.15%] |                  6 / 2 / 0 | inconclusive |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` |     8 |           6.09% |             5.44% |          13.35 pp | [-5.07%, 17.25%] |                  6 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-replace measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 007-repair-object-monitors" [13331034.841, 11919714.317, 12174235.065, 10396751.067, 12511636.311, 10401934.994, 12794287.606, 8640580.448]
    line "B [02] 009-document-architecture" [14226208.09, 11482898.663, 12161659.775, 14339663.428, 14466319.831, 9888115.051, 14729294.214, 9672560.258]
    line "C [03] 009-document-architecture" [12433581.363, 14611115.571, 14231837.251, 14181618.044, 13347593.569, 13210551.714, 10881945.648, 9100837.536]
    line "D [04] 007-repair-object-monitors" [10771617.407, 12023804.729, 12088286.194, 12143006.979, 13420556.325, 12837578.674, 13256896.279, 10080953.84]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                      Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
| `[01] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 12 | 359,339.857 | 362,832.103 | 15,456.313 | 4.30% | 312,430.522 | 372,902.016 |   16.729 | +/-9,820.539 |       0.00% |                baseline/noisy |
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 12 | 356,614.376 | 360,669.685 | 15,224.312 | 4.27% | 310,718.627 | 367,859.489 |   16.856 | +/-9,673.131 |      -0.76% |              equivalent/noisy |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` | 12 | 357,502.567 | 359,857.546 |  9,851.050 | 2.76% | 337,547.925 | 370,340.366 |   16.795 | +/-6,259.101 |      -0.51% |             equivalent/usable |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` | 12 | 360,409.069 | 361,896.777 |  8,308.089 | 2.31% | 344,852.747 | 374,613.074 |   16.656 | +/-5,278.743 |       0.30% |             equivalent/usable |

### paired analysis

|                                                                       Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|--------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
|             `[02] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |    12 |          -0.74% |            -0.74% |           2.02 pp | [-2.02%, 0.55%] |                  4 / 8 / 0 | equivalent |
|             `[03] 009-document-architecture = 5f4d3d8 = docs: updated javadoc and comments` |    12 |          -0.30% |            -1.35% |           5.95 pp | [-4.08%, 3.48%] |                  4 / 8 / 0 | equivalent |
| `[04] 007-repair-object-monitors = 3e6b704 = docs: promote parallel atomic-update scenario` |    12 |           0.48% |             0.31% |           5.22 pp | [-2.83%, 3.80%] |                  7 / 5 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 007-repair-object-monitors" [372902.016, 356852.394, 366664.333, 356786.769, 312430.522, 364799.111, 365367.441, 361365.334, 364060.002, 361604.203, 368060.565, 361185.59]
    line "B [02] 009-document-architecture" [351970.095, 367859.489, 363815.03, 352487.115, 310718.627, 360981.496, 365784.396, 358828.969, 359532.707, 363921.577, 360357.874, 363115.133]
    line "C [03] 009-document-architecture" [360656.788, 370340.366, 358085.513, 354499.115, 361659.33, 359058.303, 337547.925, 365307.128, 339641.549, 355469.75, 363917.612, 363847.428]
    line "D [04] 007-repair-object-monitors" [346588.827, 358112.186, 374613.074, 362965.829, 358052.054, 365778.83, 361545.01, 368390.854, 358702.601, 344852.747, 362248.543, 363058.267]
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
