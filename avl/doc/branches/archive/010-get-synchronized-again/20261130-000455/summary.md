# commit benchmark summary - 2026-11-30 01:55:12

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-atomic-update.properties', `
        '.\benchmark-commits\scenarios\parallel-replace.properties', `
        '.\benchmark-commits\scenarios\single-create.properties' `
    -Commits `
        'main', `
        'main', `
        'main', `
        'main', `
        'main', `
        'main', `
        '010-get-synchronized-again', `
        '010-get-synchronized-again', `
        '010-get-synchronized-again', `
        '010-get-synchronized-again', `
        '010-get-synchronized-again', `
        '010-get-synchronized-again'
```

```text
scenario=parallel-create operation=insert-or-replace threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-atomic-update operation=insert-or-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-replace operation=insert-or-replace threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create operation=insert-or-replace threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## parallel-atomic-update

Scenario: [parallel-atomic-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                Commit | n |     Mean ops/s |         Median |        StdDev |     CV |            Min |            Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|-------:|---------------:|---------------:|---------:|-----------------:|------------:|------------------------------:|
|                            `[01] main = 1719c77 = docs: updated javadoc and comments` | 8 | 14,928,286.731 | 15,363,580.913 | 1,096,967.251 |  7.35% | 13,051,862.841 | 15,842,965.320 |    2.154 |   +/-917,233.301 |       0.00% |                baseline/noisy |
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` | 8 | 14,532,973.931 | 15,000,930.147 | 1,186,304.350 |  8.16% | 13,041,350.005 | 15,782,665.593 |    2.215 |   +/-991,932.853 |      -2.65% |            inconclusive/noisy |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` | 8 | 13,855,755.052 | 13,449,409.780 | 1,569,553.980 | 11.33% | 11,552,980.942 | 15,759,480.386 |    2.336 | +/-1,312,388.475 |      -7.18% |            inconclusive/noisy |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` | 8 | 14,959,687.674 | 15,331,931.954 | 1,088,519.970 |  7.28% | 12,771,167.302 | 15,858,030.192 |    2.150 |   +/-910,170.076 |       0.21% |            inconclusive/noisy |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` | 8 | 14,677,700.897 | 15,022,554.854 | 1,233,889.141 |  8.41% | 13,192,516.413 | 16,004,572.506 |    2.194 | +/-1,031,721.055 |      -1.68% |            inconclusive/noisy |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` | 8 | 15,133,345.819 | 15,580,146.721 | 1,033,043.134 |  6.83% | 13,408,296.887 | 16,022,799.643 |    2.124 |   +/-863,782.910 |       1.37% |            inconclusive/noisy |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 15,545,928.664 | 15,764,229.589 |   546,188.575 |  3.51% | 14,461,026.472 | 15,956,606.806 |    2.061 |   +/-456,697.636 |       4.14% |            inconclusive/noisy |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 14,810,129.559 | 15,606,916.907 | 1,454,384.077 |  9.82% | 13,028,278.897 | 16,146,023.832 |    2.180 | +/-1,216,088.727 |      -0.79% |            inconclusive/noisy |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 15,370,579.299 | 15,714,869.464 |   637,898.943 |  4.15% | 14,419,921.915 | 16,017,291.467 |    2.085 |   +/-533,381.605 |       2.96% |            inconclusive/noisy |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 14,673,611.559 | 15,240,794.406 | 1,395,849.133 |  9.51% | 12,849,978.191 | 15,968,851.159 |    2.199 | +/-1,167,144.513 |      -1.71% |            inconclusive/noisy |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 13,582,699.114 | 13,068,903.457 | 1,590,971.711 | 11.71% | 11,050,014.125 | 15,929,160.633 |    2.385 | +/-1,330,296.992 |      -9.01% |            inconclusive/noisy |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 13,717,623.560 | 13,836,403.672 | 1,860,762.247 | 13.56% | 10,945,446.833 | 15,777,788.000 |    2.372 | +/-1,555,883.366 |      -8.11% |            inconclusive/noisy |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -2.31% |            -1.76% |           9.34 pp |  [-10.12%, 5.50%] |                  2 / 6 / 0 | inconclusive |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -6.26% |           -10.96% |          16.44 pp |  [-20.01%, 7.48%] |                  2 / 6 / 0 | inconclusive |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` |     8 |           0.90% |            -1.28% |          12.47 pp |  [-9.53%, 11.33%] |                  3 / 5 / 0 | inconclusive |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -0.99% |             0.75% |          13.19 pp | [-12.01%, 10.04%] |                  5 / 3 / 0 | inconclusive |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` |     8 |           2.05% |             0.59% |          12.31 pp |  [-8.25%, 12.34%] |                  5 / 3 / 0 | inconclusive |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           4.59% |             3.73% |           8.00 pp |  [-2.10%, 11.28%] |                  6 / 2 / 0 | inconclusive |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           0.14% |             0.68% |          16.03 pp | [-13.27%, 13.54%] |                  4 / 4 / 0 | inconclusive |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           3.45% |             1.67% |           8.70 pp |  [-3.82%, 10.73%] |                  5 / 3 / 0 | inconclusive |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -1.62% |             0.08% |           7.03 pp |   [-7.51%, 4.26%] |                  4 / 4 / 0 | inconclusive |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -8.95% |            -9.60% |           8.97 pp | [-16.45%, -1.45%] |                  2 / 6 / 0 | inconclusive |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -7.83% |            -9.31% |          13.41 pp |  [-19.04%, 3.38%] |                  1 / 7 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-atomic-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [15466512.801, 15260649.024, 13051862.841, 15842965.32, 15705446.703, 15752655.738, 13385245.778, 14960955.646]
    line "B [02] main" [13073231.052, 13324654.542, 13041350.005, 15438399.652, 14808730.209, 15601630.312, 15193130.084, 15782665.593]
    line "C [03] main" [12854213.933, 13047005.916, 15289105.519, 15759480.386, 12779134.74, 11552980.942, 15712305.333, 13851813.644]
    line "D [04] main" [15194387.497, 13825324.201, 15221301.793, 12771167.302, 15442562.114, 15613470.58, 15751257.713, 15858030.192]
    line "E [05] main" [13192516.413, 13317190.679, 15751066.212, 13247933.84, 15863217.818, 16004572.506, 15008738.134, 15036371.573]
    line "F [06] main" [15585754.036, 15323379.33, 15935806.587, 13408296.887, 16022799.643, 15574539.405, 15625977.387, 13590213.28]
    line "G [07] 010-get-synchronized-again" [15956606.806, 15916232.866, 15868444.25, 14932296.733, 15811593.792, 15716865.385, 14461026.472, 15704363.011]
    line "H [08] 010-get-synchronized-again" [13057801.214, 15716947.211, 16146023.832, 13123434.39, 13028278.897, 15496886.603, 15877702.788, 16033961.534]
    line "I [09] 010-get-synchronized-again" [14979112.797, 15762329.294, 14504435.343, 15851804.649, 14419921.915, 15694246.264, 16017291.467, 15735492.663]
    line "J [10] 010-get-synchronized-again" [15095718.887, 15385869.925, 12849978.191, 15916330.239, 12914115.843, 15968851.159, 13343354.749, 15914673.478]
    line "K [11] 010-get-synchronized-again" [13029899.548, 14735158.323, 12697375.242, 13107907.366, 15929160.633, 12892663.18, 11050014.125, 15219414.494]
    line "L [12] 010-get-synchronized-again" [11779575.865, 12618129.847, 10945446.833, 15537364.862, 15409875.727, 13081584.775, 15777788, 14591222.568]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                            `[01] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,515,798.791 | 1,523,352.558 | 30,310.376 | 2.00% | 1,463,224.317 | 1,552,292.118 |   10.559 | +/-25,344.135 |       0.00% |               baseline/usable |
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,529,154.326 | 1,535,319.695 | 40,595.170 | 2.65% | 1,449,104.148 | 1,577,001.483 |   10.470 | +/-33,943.804 |       0.88% |             equivalent/usable |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,525,980.286 | 1,553,875.417 | 51,755.826 | 3.39% | 1,447,851.078 | 1,570,003.467 |   10.496 | +/-43,275.829 |       0.67% |              equivalent/noisy |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,538,702.334 | 1,547,409.803 | 46,200.739 | 3.00% | 1,446,857.381 | 1,590,336.037 |   10.407 | +/-38,630.922 |       1.51% |              equivalent/noisy |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,557,884.846 | 1,554,011.939 | 25,428.672 | 1.63% | 1,521,748.077 | 1,607,495.688 |   10.273 | +/-21,262.280 |       2.78% |           inconclusive/usable |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` | 8 | 1,535,825.814 | 1,535,645.134 | 27,824.915 | 1.81% | 1,504,361.596 | 1,580,397.149 |   10.421 | +/-23,265.908 |       1.32% |             equivalent/usable |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,528,624.563 | 1,528,587.852 | 32,878.329 | 2.15% | 1,480,966.064 | 1,568,002.971 |   10.471 | +/-27,491.339 |       0.85% |             equivalent/usable |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,530,587.518 | 1,533,788.631 | 31,982.113 | 2.09% | 1,484,295.651 | 1,569,964.060 |   10.458 | +/-26,741.965 |       0.98% |             equivalent/usable |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,555,326.547 | 1,561,695.849 | 39,236.074 | 2.52% | 1,480,008.270 | 1,600,440.953 |   10.293 | +/-32,807.391 |       2.61% |             equivalent/usable |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,549,836.145 | 1,556,191.688 | 24,078.678 | 1.55% | 1,505,263.842 | 1,582,565.196 |   10.326 | +/-20,133.477 |       2.25% |             equivalent/usable |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,561,100.758 | 1,568,518.925 | 47,476.184 | 3.04% | 1,452,725.190 | 1,605,565.742 |   10.258 | +/-39,697.390 |       2.99% |            inconclusive/noisy |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 1,568,162.875 | 1,582,013.995 | 28,499.601 | 1.82% | 1,511,421.453 | 1,591,968.455 |   10.206 | +/-23,830.049 |       3.45% |           inconclusive/usable |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` |     8 |           0.89% |             1.42% |           2.52 pp | [-1.21%, 3.00%] |                  5 / 3 / 0 |   equivalent |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` |     8 |           0.71% |             2.48% |           3.90 pp | [-2.56%, 3.97%] |                  5 / 3 / 0 |   equivalent |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` |     8 |           1.52% |             1.39% |           2.65 pp | [-0.70%, 3.73%] |                  5 / 3 / 0 |   equivalent |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` |     8 |           2.81% |             1.71% |           2.70 pp |  [0.56%, 5.07%] |                  8 / 0 / 0 | inconclusive |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` |     8 |           1.37% |             0.49% |           3.24 pp | [-1.34%, 4.08%] |                  5 / 3 / 0 |   equivalent |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           0.91% |            -0.51% |           3.83 pp | [-2.30%, 4.11%] |                  3 / 5 / 0 |   equivalent |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           1.01% |            -0.12% |           3.07 pp | [-1.56%, 3.58%] |                  3 / 5 / 0 |   equivalent |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           2.62% |             2.19% |           2.16 pp |  [0.81%, 4.42%] |                  8 / 0 / 0 |   equivalent |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           2.28% |             1.21% |           2.68 pp |  [0.05%, 4.52%] |                  7 / 1 / 0 |   equivalent |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           3.04% |             3.23% |           4.27 pp | [-0.53%, 6.62%] |                  7 / 1 / 0 | inconclusive |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           3.49% |             3.40% |           2.86 pp |  [1.10%, 5.88%] |                  7 / 1 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [1547597.228, 1525346.434, 1483295.428, 1552292.118, 1523791.804, 1507929.689, 1463224.317, 1522913.311]
    line "B [02] main" [1556838.323, 1577001.483, 1449104.148, 1526591.963, 1557837.547, 1544047.427, 1524228.875, 1497584.845]
    line "C [03] main" [1465454.135, 1566842.495, 1566955.709, 1482984.569, 1570003.467, 1541804.452, 1447851.078, 1565946.382]
    line "D [04] main" [1538451.346, 1563857.303, 1446857.381, 1556368.259, 1590336.037, 1581714.479, 1513205.928, 1518827.942]
    line "E [05] main" [1549229.908, 1607495.688, 1577894.036, 1555270.665, 1542102.368, 1521748.077, 1552753.213, 1556584.811]
    line "F [06] main" [1542108.982, 1568068.081, 1580397.149, 1504361.596, 1532608.58, 1514131.312, 1538681.688, 1506249.126]
    line "G [07] 010-get-synchronized-again" [1540561.057, 1516614.646, 1568002.971, 1480966.064, 1548306.64, 1492259.311, 1567928.616, 1514357.195]
    line "H [08] 010-get-synchronized-again" [1544654.34, 1522922.922, 1553076.255, 1569964.06, 1522442.226, 1484295.651, 1559324.764, 1488019.924]
    line "I [09] 010-get-synchronized-again" [1550679.131, 1600440.953, 1580599.251, 1587241.184, 1567937.405, 1520251.888, 1480008.27, 1555454.293]
    line "J [10] 010-get-synchronized-again" [1549759.464, 1560146.236, 1563536.087, 1553876.411, 1582565.196, 1505263.842, 1558506.965, 1525034.955]
    line "K [11] 010-get-synchronized-again" [1592533.439, 1565615.33, 1605565.742, 1452725.19, 1571422.519, 1558354.154, 1552252.767, 1590336.922]
    line "L [12] 010-get-synchronized-again" [1583740.324, 1539777.071, 1588814.586, 1580287.665, 1591968.455, 1584477.821, 1564815.621, 1511421.453]
```

## parallel-replace

Scenario: [parallel-replace.properties](../../../../../benchmark-commits/scenarios/parallel-replace.properties)

|                                                                                Commit | n |     Mean ops/s |         Median |        StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|--:|---------------:|---------------:|--------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                            `[01] main = 1719c77 = docs: updated javadoc and comments` | 8 | 19,023,091.213 | 19,257,080.897 |   723,645.211 | 3.80% | 17,378,721.775 | 19,624,711.731 |    1.684 | +/-605,078.671 |       0.00% |                baseline/noisy |
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` | 8 | 18,890,261.010 | 19,007,014.002 |   713,626.054 | 3.78% | 17,640,133.784 | 19,671,336.232 |    1.696 | +/-596,701.115 |      -0.70% |            inconclusive/noisy |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` | 8 | 18,905,471.628 | 18,891,144.716 |   482,407.413 | 2.55% | 18,034,200.057 | 19,531,036.618 |    1.694 | +/-403,366.776 |      -0.62% |             equivalent/usable |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` | 8 | 17,994,453.918 | 17,733,280.826 |   971,081.403 | 5.40% | 16,773,021.601 | 19,559,698.952 |    1.783 | +/-811,973.375 |      -5.41% |            inconclusive/noisy |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` | 8 | 18,869,139.855 | 18,969,493.631 |   504,495.860 | 2.67% | 18,163,320.491 | 19,549,432.022 |    1.697 | +/-421,836.114 |      -0.81% |             equivalent/usable |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` | 8 | 18,400,269.555 | 18,486,199.930 |   667,669.078 | 3.63% | 17,132,998.326 | 19,283,043.197 |    1.741 | +/-558,274.016 |      -3.27% |            inconclusive/noisy |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 18,841,689.872 | 19,237,696.945 | 1,062,995.620 | 5.64% | 16,732,620.198 | 20,048,104.173 |    1.703 | +/-888,827.794 |      -0.95% |            inconclusive/noisy |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 18,796,863.137 | 19,022,465.493 |   695,776.316 | 3.70% | 17,479,895.116 | 19,601,065.636 |    1.705 | +/-581,775.989 |      -1.19% |            inconclusive/noisy |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 19,224,460.782 | 19,368,180.717 |   495,704.039 | 2.58% | 18,436,343.426 | 19,770,429.480 |    1.666 | +/-414,484.801 |       1.06% |           inconclusive/usable |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 19,111,570.855 | 19,171,585.691 |   563,269.979 | 2.95% | 17,930,502.828 | 19,823,584.962 |    1.676 | +/-470,980.315 |       0.47% |           inconclusive/usable |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 18,929,574.935 | 19,002,194.243 |   572,041.303 | 3.02% | 18,188,409.413 | 19,804,535.424 |    1.692 | +/-478,314.492 |      -0.49% |              equivalent/noisy |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 8 | 18,757,594.222 | 18,808,698.917 |   602,738.485 | 3.21% | 17,764,022.503 | 19,682,514.884 |    1.708 | +/-503,982.056 |      -1.40% |              equivalent/noisy |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -0.57% |            -0.19% |           5.53 pp |   [-5.19%, 4.05%] |                  4 / 4 / 0 | inconclusive |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -0.47% |            -0.99% |           5.12 pp |   [-4.75%, 3.81%] |                  3 / 5 / 0 |   equivalent |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -5.30% |            -5.66% |           5.87 pp | [-10.21%, -0.40%] |                  2 / 6 / 0 | inconclusive |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -0.67% |            -1.45% |           5.01 pp |   [-4.86%, 3.52%] |                  2 / 6 / 0 |   equivalent |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` |     8 |          -3.23% |            -2.95% |           2.71 pp |  [-5.50%, -0.96%] |                  1 / 7 / 0 | inconclusive |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -0.76% |            -1.06% |           7.89 pp |   [-7.36%, 5.84%] |                  4 / 4 / 0 | inconclusive |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -0.98% |            -1.16% |           6.85 pp |   [-6.71%, 4.75%] |                  3 / 5 / 0 | inconclusive |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           1.23% |             0.70% |           5.76 pp |   [-3.58%, 6.05%] |                  5 / 3 / 0 | inconclusive |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |           0.63% |             0.98% |           5.57 pp |   [-4.03%, 5.28%] |                  4 / 4 / 0 | inconclusive |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -0.39% |            -0.52% |           4.32 pp |   [-4.00%, 3.23%] |                  3 / 5 / 0 |   equivalent |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |     8 |          -1.34% |            -1.47% |           2.78 pp |   [-3.66%, 0.98%] |                  3 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "parallel-replace measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [19268014.163, 19624711.731, 17378721.775, 19287716.678, 19246147.631, 18715974.213, 19071775.495, 19591668.018]
    line "B [02] main" [18312686.256, 19671336.232, 19268840.244, 19507198.187, 18491300.565, 18745187.759, 17640133.784, 19485405.054]
    line "C [03] main" [18976953.617, 19531036.618, 19252200.03, 18799235.271, 19329441.149, 18805335.814, 18034200.057, 18515370.466]
    line "D [04] main" [19239474.399, 16773021.601, 17479864.562, 19559698.952, 17574364.265, 18220998.515, 17216011.666, 17892197.386]
    line "E [05] main" [18163320.491, 19549432.022, 19233366.429, 18449733.471, 19299315.435, 18318963.728, 18923750.72, 19015236.541]
    line "F [06] main" [19283043.197, 18225429.771, 17132998.326, 19027663.785, 18382458.528, 18589941.331, 17929637.826, 18630983.675]
    line "G [07] 010-get-synchronized-again" [19272917.155, 19202476.735, 19680832.253, 20048104.173, 16732620.198, 19313878.102, 18096372.458, 18386317.903]
    line "H [08] 010-get-synchronized-again" [19176771.177, 17479895.116, 19309194.266, 18626312.915, 18891844.555, 19601065.636, 19153086.43, 18136734.999]
    line "I [09] 010-get-synchronized-again" [18436343.426, 18499745.773, 19648759.994, 19770429.48, 19256116.946, 19409131.439, 19327229.995, 19447929.203]
    line "J [10] 010-get-synchronized-again" [19122464.145, 19060769.844, 19220707.237, 19823584.962, 18882952.954, 19260445.816, 19591139.05, 17930502.828]
    line "K [11] 010-get-synchronized-again" [19178854.929, 19804535.424, 18828939.963, 19175448.523, 19450949.538, 18188409.413, 18505380.566, 18304081.124]
    line "L [12] 010-get-synchronized-again" [19682514.884, 18717085.347, 17764022.503, 18472934.841, 19186300.598, 18222814.337, 19114768.775, 18900312.487]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|--------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
|                            `[01] main = 1719c77 = docs: updated javadoc and comments` | 12 | 504,873.886 | 504,308.233 |  6,324.314 | 1.25% | 493,012.833 | 513,449.915 |   11.886 | +/-4,018.304 |       0.00% |               baseline/usable |
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` | 12 | 498,485.349 | 500,411.934 |  6,974.784 | 1.40% | 485,625.301 | 508,688.355 |   12.039 | +/-4,431.596 |      -1.27% |             equivalent/usable |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` | 12 | 495,723.105 | 498,765.962 |  8,425.889 | 1.70% | 478,508.634 | 507,529.762 |   12.107 | +/-5,353.591 |      -1.81% |             equivalent/usable |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` | 12 | 498,504.845 | 498,099.692 |  9,464.157 | 1.90% | 477,359.085 | 511,599.866 |   12.040 | +/-6,013.279 |      -1.26% |             equivalent/usable |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` | 12 | 496,385.834 | 497,917.536 |  8,819.950 | 1.78% | 472,122.820 | 505,124.730 |   12.091 | +/-5,603.967 |      -1.68% |             equivalent/usable |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` | 12 | 498,471.998 | 499,608.990 | 10,302.498 | 2.07% | 470,716.444 | 509,085.591 |   12.042 | +/-6,545.939 |      -1.27% |             equivalent/usable |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 504,335.233 | 506,054.216 |  7,598.028 | 1.51% | 485,751.287 | 515,366.759 |   11.899 | +/-4,827.589 |      -0.11% |             equivalent/usable |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 506,497.948 | 509,332.367 |  8,628.228 | 1.70% | 484,320.245 | 514,424.991 |   11.849 | +/-5,482.151 |       0.32% |             equivalent/usable |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 506,982.901 | 510,242.750 | 10,542.930 | 2.08% | 480,027.753 | 518,086.673 |   11.840 | +/-6,698.703 |       0.42% |             equivalent/usable |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 508,060.961 | 511,018.732 | 11,382.738 | 2.24% | 474,772.380 | 517,779.245 |   11.815 | +/-7,232.295 |       0.63% |             equivalent/usable |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 508,653.464 | 512,386.168 | 10,528.734 | 2.07% | 483,507.717 | 518,421.432 |   11.801 | +/-6,689.684 |       0.75% |             equivalent/usable |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` | 12 | 507,214.047 | 507,196.293 |  4,988.778 | 0.98% | 497,261.716 | 516,492.447 |   11.830 | +/-3,169.740 |       0.46% |        equivalent/very-stable |

### paired analysis

|                                                                 Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |     Effect |
|--------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-----------:|
|                            `[02] main = 1719c77 = docs: updated javadoc and comments` |    12 |          -1.25% |            -0.86% |           2.00 pp |  [-2.52%, 0.02%] |                  3 / 9 / 0 | equivalent |
|                            `[03] main = 1719c77 = docs: updated javadoc and comments` |    12 |          -1.79% |            -1.61% |           2.42 pp | [-3.33%, -0.26%] |                  3 / 9 / 0 | equivalent |
|                            `[04] main = 1719c77 = docs: updated javadoc and comments` |    12 |          -1.25% |            -1.49% |           1.89 pp | [-2.46%, -0.05%] |                  4 / 8 / 0 | equivalent |
|                            `[05] main = 1719c77 = docs: updated javadoc and comments` |    12 |          -1.67% |            -1.25% |           2.10 pp | [-3.00%, -0.33%] |                 2 / 10 / 0 | equivalent |
|                            `[06] main = 1719c77 = docs: updated javadoc and comments` |    12 |          -1.25% |            -0.87% |           2.41 pp |  [-2.78%, 0.28%] |                 2 / 10 / 0 | equivalent |
| `[07] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |          -0.10% |             0.26% |           1.78 pp |  [-1.23%, 1.04%] |                  7 / 5 / 0 | equivalent |
| `[08] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |           0.34% |             0.51% |           2.47 pp |  [-1.22%, 1.91%] |                  7 / 5 / 0 | equivalent |
| `[09] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |           0.43% |             0.99% |           2.15 pp |  [-0.94%, 1.79%] |                  7 / 5 / 0 | equivalent |
| `[10] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |           0.66% |             0.96% |           2.94 pp |  [-1.21%, 2.52%] |                  8 / 4 / 0 | equivalent |
| `[11] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |           0.77% |             1.16% |           2.86 pp |  [-1.04%, 2.59%] |                  9 / 3 / 0 | equivalent |
| `[12] 010-get-synchronized-again = 86032bb = feat: added synchronized to repair path` |    12 |           0.48% |             0.31% |           1.53 pp |  [-0.49%, 1.45%] |                  6 / 6 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] main" [512006.506, 501671.784, 507752.694, 513418.896, 504491.721, 504124.744, 513449.915, 503500.389, 498824.582, 493012.833, 507471.443, 498761.119]
    line "B [02] main" [504785.9, 500208.766, 508688.355, 485625.301, 503066.344, 504190.826, 491771.89, 492915.385, 490239.239, 502777.093, 500615.102, 496939.984]
    line "C [03] main" [497482.535, 507529.762, 478508.634, 484438.98, 500049.388, 492001.539, 502609.524, 500173.773, 502423.561, 500722.593, 489474.412, 493262.56]
    line "D [04] main" [511599.866, 502739.646, 498562.884, 494155.105, 509081.384, 488062.825, 497391.126, 497636.5, 501015.149, 477359.085, 496190.522, 508264.047]
    line "E [05] main" [496264.366, 505124.73, 472122.82, 503313.523, 501324.675, 493800.739, 496954.896, 504025.492, 498088.3, 489684.542, 498179.159, 497746.771]
    line "F [06] main" [509085.591, 491100.852, 470716.444, 504858.162, 500011.584, 495368.609, 497900.788, 499206.395, 507235.237, 504078.114, 506296.42, 495805.785]
    line "G [07] 010-get-synchronized-again" [511072.422, 508912.474, 485751.287, 507770.587, 505250.385, 506858.047, 515366.759, 496598.265, 502304.006, 507539.435, 502507.74, 502091.386]
    line "H [08] 010-get-synchronized-again" [510490.79, 499316.644, 512162.039, 484320.245, 508816.557, 497672.093, 509848.176, 513006.528, 510941.863, 514424.991, 508263.001, 508712.447]
    line "I [09] 010-get-synchronized-again" [518086.673, 501228.08, 496929.185, 503437.568, 508498.54, 513025.824, 511986.959, 512128.728, 515109.541, 508078.249, 515257.713, 480027.753]
    line "J [10] 010-get-synchronized-again" [511347.901, 515047.203, 505989.23, 474772.38, 512851.341, 505389.243, 515942.095, 510689.562, 517779.245, 505005.297, 506865.515, 515052.517]
    line "K [11] 010-get-synchronized-again" [515420.634, 518421.432, 516170.779, 483507.717, 502754.327, 516746.635, 498449.088, 517321.221, 501751.359, 516425.418, 509351.701, 507521.262]
    line "L [12] 010-get-synchronized-again" [510112.704, 511546.788, 497261.716, 510447.855, 508235.352, 516492.447, 506049.437, 502875.193, 506157.234, 502916.142, 504980.518, 509493.178]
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
