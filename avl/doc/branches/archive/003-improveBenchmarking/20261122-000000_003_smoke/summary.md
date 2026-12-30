# commit benchmark summary

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\smoke.properties' `
    -Commits `
        'HEAD', `
        'HEAD'
```

```text
scenario=smoke threads=2 keyRange=400 prefilled=false operations=1600 baseSeed=12345 operationsPerJvmWarmupIteration=10 jvmWarmupIterations=1 rounds=4 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## smoke

Scenario: [smoke.properties](../../../../../benchmark-commits/scenarios/smoke.properties)

|                                             Commit | n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------:|--:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
| `[01] HEAD = e014845 = feat: improve benchmarking` | 4 | 213,847.246 | 213,812.589 | 40,591.603 | 18.98% | 178,251.134 | 249,512.671 |    0.008 | +/-64,581.240 |       0.00% |                baseline/noisy |
| `[02] HEAD = e014845 = feat: improve benchmarking` | 4 | 212,121.864 | 208,090.091 | 24,010.833 | 11.32% | 190,958.132 | 241,349.142 |    0.008 | +/-38,201.235 |      -0.81% |            inconclusive/noisy |

### paired analysis

|                              Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|---------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
| `[02] HEAD = e014845 = feat: improve benchmarking` |     4 |           2.40% |            -1.33% |          25.53 pp | [-38.22%, 43.02%] |                  2 / 2 / 0 | inconclusive |

```mermaid
xychart-beta
    title "smoke measured throughput"
    x-axis "round" ["1", "2", "3", "4"]
    
    line "A [01] HEAD" [179143.247, 178251.134, 248481.931, 249512.671]
    line "B [02] HEAD" [194038.177, 241349.142, 190958.132, 222142.004]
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
