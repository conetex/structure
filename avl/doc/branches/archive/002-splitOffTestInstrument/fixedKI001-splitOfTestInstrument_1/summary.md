# commit benchmark summary

Baseline: `01`

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_parallel-create-update threads=16 keyRange=10000000 prefilled=false operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_single-update threads=1 keyRange=200000 prefilled=true operations=8000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## not-calibrated_parallel-create-update

Scenario: [not-calibrated_parallel-create-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_parallel-create-update.properties)

|                                                                                    Commit |  n |    Mean ops/s |      Median |      StdDev |     CV |         Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|--------------:|------------:|------------:|-------:|------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 1,005,029.258 | 957,596.658 | 277,819.818 | 27.64% | 816,603.759 | 1,868,487.467 |   33.215 | +/-176,519.481 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 1,017,160.962 | 963,560.829 | 283,679.592 | 27.89% | 837,743.389 | 1,905,641.018 |   32.808 | +/-180,242.629 |       1.21% |              equivalent/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 1,014,933.262 | 970,601.260 | 256,939.248 | 25.32% | 854,978.487 | 1,815,078.622 |   32.695 | +/-163,252.511 |       0.99% |              equivalent/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 1,030,412.652 | 957,975.727 | 309,250.321 | 30.01% | 869,397.773 | 2,005,881.307 |   32.523 | +/-196,489.605 |       2.53% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 1,032,101.051 | 945,739.480 | 315,808.536 | 30.60% | 844,458.431 | 2,020,635.219 |   32.549 | +/-200,656.524 |       2.69% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 1,083,918.251 | 957,068.896 | 359,930.327 | 33.21% | 813,494.913 | 1,957,129.889 |   31.590 | +/-228,690.361 |       7.85% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 1,030,376.738 | 948,505.545 | 302,758.442 | 29.38% | 861,954.311 | 1,983,813.631 |   32.481 | +/-192,364.833 |       2.52% |            inconclusive/noisy |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` | 12 | 1,018,516.290 | 957,766.196 | 312,446.093 | 30.68% | 809,496.462 | 1,994,946.725 |   33.007 | +/-198,520.115 |       1.34% |              equivalent/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 1,017,564.084 | 960,018.905 | 302,354.853 | 29.71% | 822,615.316 | 1,961,718.847 |   32.960 | +/-192,108.404 |       1.25% |              equivalent/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|-------:|---------:|------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |           1.22% |  1.19% |  1.83 pp |    [0.05%, 2.39%] |                 10 / 2 / 0 |   equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           1.39% |  1.30% |  2.84 pp |   [-0.42%, 3.19%] |                  8 / 4 / 0 |   equivalent |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |           2.36% |  1.65% |  5.52 pp |   [-1.15%, 5.86%] |                  9 / 3 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |           7.48% | -0.53% | 42.01 pp | [-19.22%, 34.17%] |                  6 / 6 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |           8.75% | -0.06% | 28.91 pp |  [-9.61%, 27.12%] |                  6 / 6 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |           2.42% |  0.70% |  5.01 pp |   [-0.76%, 5.60%] |                  7 / 5 / 0 | inconclusive |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` |    12 |           0.96% |  1.18% |  4.16 pp |   [-1.68%, 3.60%] |                  8 / 4 / 0 |   equivalent |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |           0.95% |  0.52% |  1.74 pp |   [-0.15%, 2.06%] |                  8 / 4 / 0 |   equivalent |

## not-calibrated_single-update

Scenario: [not-calibrated_single-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_single-update.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,548,050.882 | 1,632,697.945 | 222,968.534 | 14.40% | 1,090,048.839 | 1,740,989.357 |    5.285 | +/-186,435.980 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 1,580,514.329 | 1,553,302.292 | 233,638.714 | 14.78% | 1,295,453.412 | 2,107,993.620 |    5.146 | +/-195,357.891 |       2.10% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 1,666,483.884 | 1,589,980.639 | 212,511.342 | 12.75% | 1,327,329.997 | 1,986,380.925 |    4.871 | +/-177,692.160 |       7.65% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 1,577,592.511 | 1,591,630.340 | 250,314.907 | 15.87% | 1,097,224.741 | 1,896,604.878 |    5.202 | +/-209,301.753 |       1.91% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 1,411,959.496 | 1,488,601.182 | 300,261.438 | 21.27% |   906,902.204 | 1,814,527.319 |    5.931 | +/-251,064.733 |      -8.79% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 1,525,374.822 | 1,506,104.406 | 284,775.594 | 18.67% | 1,178,038.072 | 2,031,369.474 |    5.402 | +/-238,116.187 |      -1.46% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 1,226,555.468 | 1,201,987.497 | 145,608.209 | 11.87% |   983,268.651 | 1,471,409.087 |    6.605 | +/-121,750.853 |     -20.77% |            inconclusive/noisy |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` | 8 | 1,167,183.399 | 1,119,234.201 | 295,708.090 | 25.34% |   826,026.330 | 1,839,868.431 |    7.169 | +/-247,257.434 |     -24.60% |     relevant-regression/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,518,612.695 | 1,541,887.262 | 156,859.796 | 10.33% | 1,206,327.204 | 1,694,044.365 |    5.323 | +/-131,158.909 |      -1.90% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta |  Median |   StdDev |            95% CI | Positive / negative / zero |              Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|--------:|---------:|------------------:|---------------------------:|--------------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |           3.63% |  -3.38% | 18.96 pp | [-12.22%, 19.48%] |                  3 / 5 / 0 |        inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |           9.38% |  10.94% | 18.87 pp |  [-6.40%, 25.16%] |                  5 / 3 / 0 |        inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |           4.90% |  -1.29% | 28.20 pp | [-18.68%, 28.48%] |                  4 / 4 / 0 |        inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |          -7.27% |  -6.96% | 22.04 pp | [-25.70%, 11.17%] |                  3 / 5 / 0 |        inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |           0.23% |  -2.38% | 21.93 pp | [-18.11%, 18.57%] |                  4 / 4 / 0 |        inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |         -18.74% | -24.52% | 17.92 pp | [-33.72%, -3.75%] |                  1 / 7 / 0 |        inconclusive |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` |     8 |         -24.01% | -30.16% | 16.96 pp | [-38.19%, -9.82%] |                  1 / 7 / 0 | relevant-regression |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |           0.85% |  -5.76% | 23.61 pp | [-18.90%, 20.59%] |                  3 / 5 / 0 |        inconclusive |

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,137,283.601 | 1,174,904.084 | 99,412.991 | 8.74% |   944,824.159 | 1,248,831.289 |   14.171 | +/-83,124.547 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 1,114,887.062 | 1,130,677.920 | 71,968.438 | 6.46% |   971,291.984 | 1,181,672.851 |   14.407 | +/-60,176.681 |      -1.97% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 1,170,600.212 | 1,183,741.237 | 72,857.255 | 6.22% | 1,007,108.524 | 1,238,210.255 |   13.719 | +/-60,919.868 |       2.93% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 1,177,313.133 | 1,202,426.909 | 68,782.866 | 5.84% | 1,016,203.027 | 1,223,451.242 |   13.636 | +/-57,513.052 |       3.52% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 1,185,271.341 | 1,196,581.939 | 73,913.238 | 6.24% | 1,020,706.368 | 1,253,531.836 |   13.550 | +/-61,802.832 |       4.22% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 1,192,692.257 | 1,195,642.943 | 45,936.905 | 3.85% | 1,101,562.333 | 1,252,140.642 |   13.433 | +/-38,410.317 |       4.87% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 1,205,260.577 | 1,213,567.022 | 33,827.111 | 2.81% | 1,164,349.191 | 1,257,377.742 |   13.284 | +/-28,284.666 |       5.98% |           inconclusive/usable |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` | 8 | 1,215,883.950 | 1,223,562.557 | 30,395.547 | 2.50% | 1,160,515.514 | 1,258,746.538 |   13.166 | +/-25,415.351 |       6.91% |           inconclusive/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,168,267.282 | 1,163,630.866 | 26,072.391 | 2.23% | 1,118,417.805 | 1,201,474.077 |   13.702 | +/-21,800.528 |       2.72% |           inconclusive/usable |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|-------:|---------:|-----------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -1.64% | -3.63% |  6.23 pp |  [-6.85%, 3.57%] |                  3 / 5 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |           3.21% |  3.47% |  5.02 pp |  [-0.98%, 7.41%] |                  6 / 2 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |           3.80% |  3.07% |  4.33 pp |   [0.18%, 7.42%] |                  7 / 1 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |           4.64% |  4.86% |  7.63 pp | [-1.74%, 11.02%] |                  6 / 2 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |           5.40% |  5.13% |  7.33 pp | [-0.73%, 11.53%] |                  6 / 2 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |           6.67% |  3.53% |  9.66 pp | [-1.41%, 14.75%] |                  7 / 1 / 0 | inconclusive |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` |     8 |           7.72% |  5.16% | 10.90 pp | [-1.40%, 16.83%] |                  6 / 2 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |           3.57% | -1.69% | 11.35 pp | [-5.92%, 13.06%] |                  3 / 5 / 0 | inconclusive |

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                    Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 11,228,636.340 | 11,220,301.986 | 232,163.382 | 2.07% | 10,876,262.764 | 11,602,798.639 |    2.851 | +/-194,124.287 |       0.00% |               baseline/usable |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 11,243,490.128 | 11,289,827.147 | 173,401.516 | 1.54% | 10,978,363.635 | 11,428,025.740 |    2.847 | +/-144,990.331 |       0.13% |             equivalent/usable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 10,861,218.672 | 10,645,708.270 | 499,951.552 | 4.60% | 10,261,786.183 | 11,540,429.098 |    2.952 | +/-418,036.375 |      -3.27% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 11,159,333.365 | 11,134,686.489 | 449,715.224 | 4.03% | 10,494,680.542 | 11,654,793.467 |    2.872 | +/-376,031.079 |      -0.62% |              equivalent/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 10,557,849.604 | 10,530,731.565 | 240,274.260 | 2.28% | 10,180,282.625 | 10,897,106.692 |    3.032 | +/-200,906.228 |      -5.97% |           inconclusive/usable |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 10,503,311.405 | 10,543,008.429 | 203,748.910 | 1.94% | 10,187,324.199 | 10,827,811.939 |    3.048 | +/-170,365.419 |      -6.46% |           inconclusive/usable |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 10,721,024.142 | 10,715,823.702 | 214,646.806 | 2.00% | 10,404,181.310 | 11,089,967.779 |    2.986 | +/-179,477.736 |      -4.52% |           inconclusive/usable |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` | 8 | 10,897,576.267 | 10,829,273.744 | 274,837.062 | 2.52% | 10,679,396.507 | 11,533,662.869 |    2.938 | +/-229,806.045 |      -2.95% |           inconclusive/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 11,280,711.542 | 11,389,023.539 | 313,294.368 | 2.78% | 10,676,269.259 | 11,589,541.467 |    2.839 | +/-261,962.267 |       0.46% |             equivalent/usable |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median |  StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|-------:|--------:|-----------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |           0.16% |  0.84% | 2.02 pp |  [-1.53%, 1.84%] |                  5 / 3 / 0 |   equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |          -3.24% | -4.08% | 4.73 pp |  [-7.20%, 0.71%] |                  3 / 5 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |          -0.59% | -0.29% | 4.27 pp |  [-4.16%, 2.98%] |                  4 / 4 / 0 |   equivalent |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |          -5.92% | -5.82% | 3.43 pp | [-8.79%, -3.05%] |                  1 / 7 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |          -6.44% | -6.61% | 2.14 pp | [-8.23%, -4.64%] |                  0 / 8 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |          -4.48% | -4.85% | 2.83 pp | [-6.85%, -2.12%] |                  1 / 7 / 0 | inconclusive |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` |     8 |          -2.90% | -3.27% | 3.66 pp |  [-5.95%, 0.16%] |                  1 / 7 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |           0.51% |  0.60% | 3.76 pp |  [-2.63%, 3.65%] |                  4 / 4 / 0 |   equivalent |

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                    Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 305,754.366 | 321,902.206 | 61,965.057 | 20.27% | 159,183.088 | 361,035.088 |   20.694 | +/-39,370.984 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 304,843.732 | 320,959.774 | 57,582.154 | 18.89% | 192,724.377 | 360,272.073 |   20.444 | +/-36,586.202 |      -0.30% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 318,569.202 | 352,717.802 | 56,894.327 | 17.86% | 221,776.918 | 369,484.820 |   19.488 | +/-36,149.174 |       4.19% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 308,777.933 | 318,833.443 | 45,079.828 | 14.60% | 238,897.813 | 357,597.016 |   19.842 | +/-28,642.549 |       0.99% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 304,740.442 | 317,449.037 | 56,364.610 | 18.50% | 228,108.721 | 364,087.481 |   20.350 | +/-35,812.606 |      -0.33% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 318,671.827 | 353,502.018 | 57,580.097 | 18.07% | 206,611.022 | 371,412.671 |   19.519 | +/-36,584.895 |       4.22% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 314,576.455 | 346,107.772 | 53,380.699 | 16.97% | 219,671.174 | 365,868.237 |   19.657 | +/-33,916.707 |       2.89% |            inconclusive/noisy |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` | 12 | 327,025.966 | 357,788.110 | 49,271.512 | 15.07% | 249,127.825 | 369,388.886 |   18.774 | +/-31,305.836 |       6.96% |            inconclusive/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 311,058.900 | 326,058.835 | 47,671.478 | 15.33% | 247,252.801 | 360,920.036 |   19.729 | +/-30,289.216 |       1.73% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median |   StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|-------:|---------:|------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |           0.48% | -0.36% |  7.48 pp |   [-4.27%, 5.23%] |                  6 / 6 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           7.56% |  0.57% | 28.91 pp | [-10.81%, 25.92%] |                  7 / 5 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |           5.43% | -2.60% | 30.89 pp | [-14.20%, 25.06%] |                  4 / 8 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |           2.06% |  0.50% | 19.25 pp | [-10.17%, 14.29%] |                  8 / 4 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |           5.38% |  3.05% | 10.78 pp |  [-1.47%, 12.23%] |                  8 / 4 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |           4.46% |  2.27% | 12.86 pp |  [-3.71%, 12.63%] |                  7 / 5 / 0 | inconclusive |
|                                      `[08] HEAD = 54119a8 = docs: fix run.ps1 for Head 4` |    12 |           9.40% |  3.18% | 18.22 pp |  [-2.18%, 20.98%] |                  9 / 3 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |           3.94% |  0.02% | 16.50 pp |  [-6.54%, 14.42%] |                  6 / 6 / 0 | inconclusive |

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
    - **Combined reading:** read both parts together. `equivalent/usable` means the paired CI is fully inside the
      practical-equivalence band AND candidate repeatability is usable. `relevant-regression/usable` means a practically
      relevant regression was demonstrated AND candidate repeatability is usable. `inconclusive/noisy` means practical
      relevance remains unresolved AND candidate repeatability is noisy. The baseline follows the same second-part
      rules, for example `baseline/usable` or `baseline/noisy`.
- **Pair:** baseline and candidate measurements with the same scenario and round. Execution position can differ because
  the runner rotates order.
- **Pair delta:** `100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)` for one paired round. Positive means the
  candidate was faster in that round. Percentage point (pp) is the unit for the standard deviation of these percentage
  deltas.
- **Paired 95% CI:** `Mean pair delta +/- t * StdDev pair delta / sqrt(pairs)`. This interval supplies the first, effect
  part of Signal.
- **MRE:** `minimumRelevantEffectPercent` from the scenario profile. It is the smallest performance effect treated as
  practically relevant for that scenario. It is a project decision, not an external standard.
- **Positive / negative / zero:** number of paired rounds in which the candidate was faster / slower / exactly equal to
  the baseline.
- Pairing reduces shared session drift by comparing nearby measurements from the same round. It does not remove order
  effects or prove independence; the runner's alternating order is still required.
