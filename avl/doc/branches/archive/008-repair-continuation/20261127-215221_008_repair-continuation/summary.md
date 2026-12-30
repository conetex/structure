# commit benchmark summary - 2026-11-27 22:41:07

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        '63757f2', `
        'f811cea', `
        '63757f2', `
        'f811cea' `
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

|                                                                       Commit | n |    Mean ops/s |        Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|-----------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|     `[01] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` | 8 |   733,068.560 |   454,144.151 | 453,488.291 | 61.86% | 357,055.285 | 1,327,233.061 |   29.661 | +/-379,185.944 |       0.00% |                baseline/noisy |
| `[02] f811cea = f811cea = perf: reuse locked height snapshots during repair` | 8 |   789,939.510 |   785,706.713 | 439,790.231 | 55.67% | 356,034.993 | 1,232,853.018 |   27.806 | +/-367,732.259 |       7.76% |            inconclusive/noisy |
|     `[03] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` | 8 | 1,065,556.430 | 1,241,885.589 | 406,321.839 | 38.13% | 347,297.186 | 1,395,658.073 |   19.221 | +/-339,747.537 |      45.36% |            inconclusive/noisy |
| `[04] f811cea = f811cea = perf: reuse locked height snapshots during repair` | 8 | 1,094,843.117 | 1,337,709.394 | 458,311.896 | 41.86% | 336,817.689 | 1,389,584.900 |   20.262 | +/-383,219.219 |      49.35% |            inconclusive/noisy |

### paired analysis

|                                                        Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |             95% CI | Positive / negative / zero |       Effect |
|-----------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-------------------:|---------------------------:|-------------:|
| `[02] f811cea = f811cea = perf: reuse locked height snapshots during repair` |     8 |          22.77% |            -5.20% |          84.84 pp |  [-48.17%, 93.71%] |                  2 / 6 / 0 | inconclusive |
|     `[03] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` |     8 |          93.17% |            14.99% |         135.39 pp | [-20.04%, 206.38%] |                  5 / 3 / 0 | inconclusive |
| `[04] f811cea = f811cea = perf: reuse locked height snapshots during repair` |     8 |          87.13% |             7.55% |         127.18 pp | [-19.21%, 193.47%] |                  5 / 3 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] 63757f2" [357055.285, 507269.122, 1260203.821, 1244649.689, 384372.632, 401019.18, 1327233.061, 382745.691]
    line "B [02] f811cea" [1184243.799, 376005.384, 1174084.77, 1232853.018, 397328.655, 386716.28, 1212249.178, 356034.993]
    line "C [03] 63757f2" [1395658.073, 347297.186, 1202722.121, 1333696.232, 1296793.602, 492585.121, 1174650.045, 1281049.056]
    line "D [04] f811cea" [1389584.9, 1356790.546, 1359615.355, 1334337.378, 1341081.409, 372280.795, 1268236.86, 336817.689]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                       Commit |  n |  Mean ops/s |      Median |      StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|-----------------------------------------------------------------------------:|---:|------------:|------------:|------------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|     `[01] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` | 12 | 342,105.647 | 304,184.876 |  93,848.264 | 27.43% | 232,995.987 | 523,419.398 |   18.593 | +/-59,628.744 |       0.00% |                baseline/noisy |
| `[02] f811cea = f811cea = perf: reuse locked height snapshots during repair` | 12 | 335,701.667 | 346,059.479 | 126,132.062 | 37.57% | 155,757.067 | 526,448.237 |   20.678 | +/-80,141.029 |      -1.87% |            inconclusive/noisy |
|     `[03] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` | 12 | 409,566.698 | 413,408.126 |  92,048.599 | 22.47% | 223,506.312 | 524,199.875 |   15.534 | +/-58,485.284 |      19.72% |            inconclusive/noisy |
| `[04] f811cea = f811cea = perf: reuse locked height snapshots during repair` | 12 | 401,323.682 | 401,732.059 |  95,560.111 | 23.81% | 261,151.017 | 529,021.703 |   15.794 | +/-60,716.407 |      17.31% |            inconclusive/noisy |

### paired analysis

|                                                        Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|-----------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
| `[02] f811cea = f811cea = perf: reuse locked height snapshots during repair` |    12 |          -2.20% |            -3.48% |          28.17 pp | [-20.11%, 15.70%] |                  5 / 7 / 0 | inconclusive |
|     `[03] 63757f2 = 63757f2 = fix: isolate benchmark build output per clone` |    12 |          23.70% |             7.08% |          32.52 pp |   [3.04%, 44.37%] |                  9 / 3 / 0 | inconclusive |
| `[04] f811cea = f811cea = perf: reuse locked height snapshots during repair` |    12 |          20.34% |            10.90% |          28.50 pp |   [2.23%, 38.45%] |                 10 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] 63757f2" [357827.754, 340997.638, 281533.755, 232995.987, 403411.677, 304104.293, 272573.102, 523419.398, 514787.799, 272413.007, 304265.459, 296937.895]
    line "B [02] f811cea" [361838.701, 355106.19, 374861.742, 220042.595, 337012.768, 255519.213, 155757.067, 516046.602, 526448.237, 180589.729, 261851.065, 483346.093]
    line "C [03] 63757f2" [368352.614, 399566.955, 397422.5, 223506.312, 427249.296, 329188.089, 468365.337, 492925.063, 524199.875, 502784.07, 298668.067, 482572.199]
    line "D [04] f811cea" [392600.65, 436655.611, 354161.13, 261151.017, 410863.468, 311875.612, 306367.34, 529021.703, 514654.292, 517497.942, 297612.692, 483422.722]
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
