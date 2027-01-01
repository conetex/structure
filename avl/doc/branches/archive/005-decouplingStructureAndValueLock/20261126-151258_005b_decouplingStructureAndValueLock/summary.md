# commit benchmark summary - 2026-11-26 15:59:04

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties' `
    -Commits `
        'b6b54582ff3898ddaef1c5ae1a3769be1c71a781', `
        'HEAD', `
        'b6b54582ff3898ddaef1c5ae1a3769be1c71a781', `
        'HEAD'
```

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                                       Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 8 | 1,399,593.844 | 1,406,695.607 | 27,367.443 | 1.96% | 1,344,750.003 | 1,430,452.576 |   11.436 | +/-22,883.391 |       0.00% |               baseline/usable |
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` | 8 | 1,348,722.072 | 1,354,904.461 | 23,433.253 | 1.74% | 1,296,992.017 | 1,372,317.571 |   11.866 | +/-19,593.803 |      -3.63% |             equivalent/usable |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 8 | 1,404,279.248 | 1,399,569.792 | 17,425.385 | 1.24% | 1,385,986.703 | 1,431,095.613 |   11.395 | +/-14,570.302 |       0.33% |             equivalent/usable |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` | 8 | 1,340,040.466 | 1,340,927.992 | 18,611.821 | 1.39% | 1,312,621.931 | 1,376,939.161 |   11.942 | +/-15,562.345 |      -4.26% |           inconclusive/usable |

### paired analysis

|                                                                                        Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|-------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` |     8 |          -3.62% |            -3.52% |           1.29 pp | [-4.70%, -2.55%] |                  0 / 8 / 0 |   equivalent |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` |     8 |           0.37% |             0.93% |           2.22 pp |  [-1.49%, 2.22%] |                  5 / 3 / 0 |   equivalent |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` |     8 |          -4.23% |            -3.88% |           2.18 pp | [-6.04%, -2.41%] |                  0 / 8 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [1409130.176, 1422193.172, 1344750.003, 1430452.576, 1414544.302, 1380698.566, 1404261.037, 1390720.922]
    line "B [02] HEAD" [1364709.716, 1347886.361, 1296992.017, 1372317.571, 1337240.784, 1354660.35, 1355148.572, 1360821.207]
    line "C [03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [1431095.613, 1385986.703, 1390944.795, 1386708.35, 1423770.12, 1397395.852, 1401743.731, 1416588.82]
    line "D [04] HEAD" [1343884.778, 1376939.161, 1330050.337, 1312621.931, 1328021.359, 1342182.904, 1346950.18, 1339673.079]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                                       Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline |    Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|---------------------------------:|
| `[01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 8 | 12,152,966.073 | 12,188,578.230 | 259,027.917 | 2.13% | 11,793,568.039 | 12,513,163.751 |    2.634 | +/-216,587.169 |       0.00% |                  baseline/usable |
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` | 8 | 13,993,011.378 | 14,057,220.537 | 199,884.276 | 1.43% | 13,568,052.156 | 14,160,347.790 |    2.287 | +/-167,133.990 |      15.14% |      relevant-improvement/usable |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 8 | 12,204,855.277 | 12,249,720.107 | 294,917.652 | 2.42% | 11,740,377.838 | 12,654,685.732 |    2.623 | +/-246,596.506 |       0.43% |                equivalent/usable |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` | 8 | 13,946,186.932 | 13,925,930.207 | 138,400.143 | 0.99% | 13,735,691.809 | 14,163,028.951 |    2.295 | +/-115,723.801 |      14.76% | relevant-improvement/very-stable |

### paired analysis

|                                                                                        Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|-------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` |     8 |          15.17% |            14.96% |           2.27 pp | [13.27%, 17.07%] |                  8 / 0 / 0 | relevant-improvement |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` |     8 |           0.49% |             0.49% |           4.06 pp |  [-2.90%, 3.88%] |                  5 / 3 / 0 |           equivalent |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` |     8 |          14.80% |            14.95% |           2.41 pp | [12.78%, 16.81%] |                  8 / 0 / 0 | relevant-improvement |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [12180358.373, 12513163.751, 11793568.039, 12196798.086, 12300073.363, 12408433.997, 11850241.979, 11981090.993]
    line "B [02] HEAD" [14160347.79, 14028871.938, 13568052.156, 13828295.262, 14128999.086, 14079880.265, 14115083.718, 14034560.808]
    line "C [03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [12006982.511, 11740377.838, 12245819.368, 12253620.845, 11951823.097, 12473053.328, 12654685.732, 12312479.499]
    line "D [04] HEAD" [14163028.951, 13850737.441, 13857345.379, 14056310.899, 13902843.633, 14054520.56, 13949016.78, 13735691.809]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                                       Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-------------------------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 12 | 402,794.544 | 406,081.695 | 11,234.210 | 2.79% | 385,993.825 | 419,102.157 |   14.907 |  +/-7,137.925 |       0.00% |               baseline/usable |
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` | 12 | 395,684.480 | 400,341.517 | 11,894.460 | 3.01% | 369,757.648 | 406,882.433 |   15.177 |  +/-7,557.431 |      -1.77% |              equivalent/noisy |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` | 12 | 401,873.442 | 407,005.778 | 15,754.792 | 3.92% | 367,450.079 | 418,742.612 |   14.952 | +/-10,010.185 |      -0.23% |              equivalent/noisy |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` | 12 | 394,357.658 | 402,067.555 | 15,454.620 | 3.92% | 361,374.277 | 407,212.908 |   15.237 |  +/-9,819.464 |      -2.09% |              equivalent/noisy |

### paired analysis

|                                                                                        Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |     Effect |
|-------------------------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-----------:|
|                                                        `[02] HEAD = c95cd45 = refactor: added nodeValueLock` |    12 |          -1.76% |            -2.05% |           1.53 pp | [-2.73%, -0.79%] |                 2 / 10 / 0 | equivalent |
| `[03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781 = b6b5458 = refactor: remove unused per-node atomic counters` |    12 |          -0.20% |             0.70% |           3.69 pp |  [-2.54%, 2.14%] |                  7 / 5 / 0 | equivalent |
|                                                        `[04] HEAD = c95cd45 = refactor: added nodeValueLock` |    12 |          -2.07% |            -1.37% |           3.53 pp |  [-4.32%, 0.17%] |                 1 / 11 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [410146.937, 412561.97, 406262.149, 404960.652, 408000.357, 405901.241, 386443.702, 385993.825, 386477.749, 396722.572, 410961.218, 419102.157]
    line "B [02] HEAD" [396934.402, 403087.004, 400531.369, 402483.851, 399024.775, 406459.016, 382933.68, 378630.477, 369757.648, 401337.444, 400151.665, 406882.433]
    line "C [03] b6b54582ff3898ddaef1c5ae1a3769be1c71a781" [407205.305, 403052.223, 412574.35, 410572.387, 414664.677, 367450.079, 383303.673, 386080.106, 395424.827, 418742.612, 416604.81, 406806.251]
    line "D [04] HEAD" [400871.259, 405009.623, 404197.292, 403263.851, 407087.427, 368874.457, 361374.277, 385115.731, 404255.43, 388015.066, 407212.908, 397014.575]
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
