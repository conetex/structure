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

|                                                                                    Commit |  n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 1,824,131.803 | 1,892,611.331 | 183,637.253 | 10.07% | 1,561,757.365 | 2,081,288.806 |   17.713 | +/-116,678.331 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 1,792,154.762 | 1,786,062.552 | 168,704.150 |  9.41% | 1,598,896.793 | 2,071,375.670 |   17.998 | +/-107,190.226 |      -1.75% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 1,826,098.920 | 1,870,775.520 | 156,701.591 |  8.58% | 1,620,681.853 | 2,114,927.794 |   17.642 |  +/-99,564.112 |       0.11% |              equivalent/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 1,799,487.675 | 1,842,437.387 | 172,796.689 |  9.60% | 1,554,640.677 | 2,095,750.999 |   17.934 | +/-109,790.519 |      -1.35% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 1,777,278.911 | 1,768,342.217 | 160,544.329 |  9.03% | 1,589,346.365 | 2,066,213.196 |   18.138 | +/-102,005.688 |      -2.57% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 1,800,879.000 | 1,838,005.915 | 192,614.154 | 10.70% | 1,558,832.238 | 2,079,553.542 |   17.959 | +/-122,382.020 |      -1.27% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 1,741,851.386 | 1,738,708.675 | 289,541.033 | 16.62% |   959,960.256 | 2,053,488.459 |   19.071 | +/-183,966.836 |      -4.51% |            inconclusive/noisy |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` | 12 | 1,828,157.693 | 1,925,429.480 | 201,245.666 | 11.01% | 1,500,429.594 | 2,065,412.518 |   17.710 | +/-127,866.258 |       0.22% |              equivalent/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 1,838,697.742 | 1,888,242.587 | 185,160.553 | 10.07% | 1,526,746.424 | 2,064,173.636 |   17.576 | +/-117,646.196 |       0.80% |              equivalent/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |          -1.52% |             0.17% |           5.76 pp |  [-5.18%, 2.14%] |                  6 / 6 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           0.36% |             1.92% |           4.85 pp |  [-2.72%, 3.44%] |                  8 / 4 / 0 |   equivalent |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |          -1.04% |             1.30% |           7.21 pp |  [-5.62%, 3.54%] |                  7 / 5 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |          -2.27% |             0.59% |           6.29 pp |  [-6.27%, 1.73%] |                  8 / 4 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |          -1.09% |             0.15% |           6.86 pp |  [-5.45%, 3.27%] |                  7 / 5 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |          -4.02% |             0.38% |          15.45 pp | [-13.84%, 5.80%] |                  7 / 5 / 0 | inconclusive |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` |    12 |           0.29% |             1.69% |           5.88 pp |  [-3.44%, 4.03%] |                  9 / 3 / 0 |   equivalent |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |           0.87% |             0.38% |           4.04 pp |  [-1.70%, 3.44%] |                  7 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "not-calibrated_parallel-create-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] preRefactorMain" [2054025.031, 1904252.517, 1907322.099, 2081288.806, 1890459.04, 1872792.556, 1894763.621, 1915426.074, 1574272.313, 1561757.365, 1592757.231, 1640464.981]
    line "B [02] tag0" [2071375.67, 1712428.399, 2050187.33, 1817281.541, 1889620.332, 1754843.562, 1908245.156, 1860336.353, 1624467.222, 1612746.284, 1598896.793, 1605428.5]
    line "C [03] tag1" [2114927.794, 1892469.236, 1969097.113, 1912402.865, 1707537.429, 1910869.202, 1849081.803, 1939837.222, 1664458.45, 1620681.853, 1661767.508, 1670056.568]
    line "D [04] tag2" [2095750.999, 2001079.407, 1943199.619, 1839909.223, 1869588.163, 1886407.63, 1844965.55, 1554640.677, 1661621.482, 1617637.375, 1641513.288, 1637538.691]
    line "E [05] tag3" [2066213.196, 1908772.486, 1696659.291, 1840025.143, 1889137.924, 1914807.234, 1905784.018, 1629206.633, 1608032.363, 1589346.365, 1622154.93, 1657207.353]
    line "F [06] tag4" [2079553.542, 1996994.324, 1953849.393, 1908063.639, 1776091.103, 1996498.628, 1899920.726, 1566271.502, 1643248.282, 1558832.238, 1590312.729, 1640911.896]
    line "G [07] main" [2053488.459, 2015699.413, 959960.256, 1962764.493, 1904467.767, 1905848.647, 1786626.791, 1679309.188, 1690790.558, 1624751.967, 1677799.759, 1640709.338]
    line "H [08] HEAD" [2065412.518, 1976257.038, 1611751.043, 2019529.864, 1905194.52, 1962774.594, 2012920.75, 1945664.439, 1500429.594, 1589918.683, 1665732.061, 1682307.217]
    line "I [09] preRefactorMain" [2064173.636, 1995911.737, 2000258.021, 1902300.113, 1888213.489, 1877717.663, 1888271.684, 2027947.808, 1526746.424, 1594434.562, 1662998.274, 1635399.498]
```

## not-calibrated_single-update

Scenario: [not-calibrated_single-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_single-update.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,699,364.703 | 1,673,103.099 | 160,382.145 |  9.44% | 1,494,110.673 | 1,946,126.689 |    4.743 | +/-134,104.135 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 1,616,916.785 | 1,592,380.975 | 143,054.901 |  8.85% | 1,393,182.988 | 1,892,887.999 |    4.981 | +/-119,615.894 |      -4.85% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 1,671,469.768 | 1,601,404.352 | 208,310.948 | 12.46% | 1,407,935.990 | 2,034,814.817 |    4.848 | +/-174,179.984 |      -1.64% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 1,664,036.431 | 1,685,906.878 | 150,877.680 |  9.07% | 1,421,042.466 | 1,926,439.208 |    4.843 | +/-126,156.940 |      -2.08% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 1,625,165.091 | 1,690,660.215 | 223,367.040 | 13.74% | 1,232,724.673 | 1,896,469.097 |    5.014 | +/-186,769.193 |      -4.37% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 1,866,793.522 | 1,823,460.540 | 214,765.930 | 11.50% | 1,578,898.184 | 2,147,873.982 |    4.335 | +/-179,577.342 |       9.85% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 1,255,863.861 | 1,253,349.536 | 130,077.131 | 10.36% | 1,104,897.475 | 1,445,850.347 |    6.430 | +/-108,764.483 |     -26.10% |     relevant-regression/noisy |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` | 8 | 1,203,537.574 | 1,264,144.789 | 242,833.678 | 20.18% |   669,241.361 | 1,403,278.240 |    7.007 | +/-203,046.295 |     -29.18% |     relevant-regression/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,753,445.476 | 1,687,898.774 | 170,685.112 |  9.73% | 1,549,779.789 | 1,994,636.423 |    4.599 | +/-142,719.000 |       3.18% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |             95% CI | Positive / negative / zero |              Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-------------------:|---------------------------:|--------------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -4.39% |            -6.86% |           9.69 pp |   [-12.49%, 3.71%] |                  2 / 6 / 0 |        inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |          -1.07% |            -0.54% |          13.85 pp |  [-12.65%, 10.51%] |                  4 / 4 / 0 |        inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |          -1.62% |            -0.25% |           9.64 pp |    [-9.68%, 6.44%] |                  4 / 4 / 0 |        inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |          -3.84% |            -1.51% |          14.64 pp |   [-16.09%, 8.40%] |                  3 / 5 / 0 |        inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |          10.21% |            12.54% |          11.81 pp |    [0.33%, 20.08%] |                  6 / 2 / 0 |        inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |         -25.87% |           -27.12% |           7.00 pp | [-31.73%, -20.01%] |                  0 / 8 / 0 | relevant-regression |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` |     8 |         -28.14% |           -24.66% |          17.00 pp | [-42.35%, -13.93%] |                  0 / 8 / 0 | relevant-regression |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |           3.25% |             2.15% |           4.76 pp |    [-0.73%, 7.23%] |                  6 / 2 / 0 |        inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_single-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [1571713.372, 1592769.527, 1916448.82, 1946126.689, 1727542.344, 1679431.677, 1494110.673, 1666774.521]
    line "B [02] tag0" [1393182.988, 1581815.606, 1608108.469, 1719854.493, 1602946.344, 1892887.999, 1578314.309, 1558224.075]
    line "C [03] tag1" [1903364.699, 1732968.451, 1579104.531, 2034814.817, 1510760.952, 1584818.987, 1617989.716, 1407935.99]
    line "D [04] tag2" [1721647.479, 1421042.466, 1926439.208, 1551872.823, 1709805.56, 1662008.196, 1577848.77, 1741626.943]
    line "E [05] tag3" [1757561.91, 1561313.585, 1896469.097, 1658783.196, 1793744.053, 1232724.673, 1722537.234, 1378186.98]
    line "F [06] tag4" [1870018.169, 1679880.784, 1776902.91, 2147873.982, 2064371.064, 2102479.254, 1713923.832, 1578898.184]
    line "G [07] main" [1118018.196, 1143900.674, 1374936.671, 1206089.467, 1352608.455, 1445850.347, 1104897.475, 1300609.605]
    line "H [08] HEAD" [1217371.996, 1386485.984, 1403278.24, 669241.361, 1378359.657, 1156060.777, 1310917.582, 1106584.994]
    line "I [09] preRefactorMain" [1549779.789, 1678980.097, 1938449.245, 1994636.423, 1920320.11, 1631131.715, 1617448.975, 1696817.451]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 |   875,964.532 | 1,040,954.858 | 330,234.954 | 37.70% |   393,991.228 | 1,208,142.725 |   21.716 | +/-276,127.202 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 |   818,008.749 |   956,952.603 | 350,372.987 | 42.83% |   295,914.026 | 1,156,454.796 |   25.394 | +/-292,965.693 |      -6.62% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 |   810,768.590 |   961,512.654 | 390,290.584 | 48.14% |   211,463.595 | 1,214,929.143 |   27.993 | +/-326,342.943 |      -7.44% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 |   979,777.173 | 1,062,442.662 | 249,639.764 | 25.48% |   402,569.096 | 1,147,565.794 |   18.254 | +/-208,737.230 |      11.85% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 1,013,248.721 | 1,093,207.144 | 251,783.627 | 24.85% |   429,311.605 | 1,219,239.418 |   17.514 | +/-210,529.829 |      15.67% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 1,103,882.945 | 1,099,252.732 | 104,658.846 |  9.48% |   877,836.566 | 1,218,951.561 |   14.625 |  +/-87,510.889 |      26.02% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 1,121,605.389 | 1,118,729.341 |  75,613.889 |  6.74% | 1,006,211.469 | 1,226,624.138 |   14.323 |  +/-63,224.838 |      28.04% |            inconclusive/noisy |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` | 8 | 1,128,105.039 | 1,113,091.204 |  56,695.919 |  5.03% | 1,057,106.394 | 1,208,893.001 |   14.214 |  +/-47,406.507 |      28.78% |            inconclusive/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 |   946,354.218 | 1,047,472.162 | 315,303.795 | 33.32% |   169,071.975 | 1,107,690.425 |   25.079 | +/-263,642.456 |       8.04% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |             95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -7.08% |            -5.86% |          23.97 pp |  [-27.12%, 12.97%] |                  2 / 6 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |           7.02% |            -3.81% |          81.90 pp |  [-61.46%, 75.50%] |                  3 / 5 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |          32.92% |             2.78% |          71.92 pp |  [-27.21%, 93.06%] |                  5 / 3 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |          39.26% |             1.20% |          79.61 pp | [-27.30%, 105.82%] |                  6 / 2 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |          47.84% |             5.60% |          70.64 pp | [-11.22%, 106.90%] |                  7 / 1 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |          51.20% |             7.49% |          75.19 pp | [-11.67%, 114.08%] |                  7 / 1 / 0 | inconclusive |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` |     8 |          53.16% |             9.89% |          77.08 pp | [-11.29%, 117.61%] |                  7 / 1 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |          18.79% |            -1.51% |          68.15 pp |  [-38.19%, 75.77%] |                  4 / 4 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [1208142.725, 1165516.414, 1082977.243, 1036963.127, 393991.228, 610321.336, 464857.597, 1044946.588]
    line "B [02] tag0" [1156454.796, 1078775.701, 1073508.725, 1101987.876, 334772.49, 840396.481, 295914.026, 662259.898]
    line "C [03] tag1" [1214929.143, 1127805.833, 1035448.415, 433905.526, 1136632.901, 887576.892, 211463.595, 438386.418]
    line "D [04] tag2" [1147565.794, 1112490.623, 1137162.582, 402569.096, 1053644.221, 1071241.102, 862818.795, 1050725.169]
    line "E [05] tag3" [1219239.418, 1099859.828, 1086554.46, 429311.605, 1139906.885, 1154098.999, 916502.845, 1060515.725]
    line "F [06] tag4" [1218951.561, 1099242.966, 1090356.634, 1099147.448, 1137797.56, 1208468.324, 877836.566, 1099262.497]
    line "G [07] main" [1126009.103, 1226624.138, 1167384.713, 1111449.578, 1199749.711, 1039934.167, 1006211.469, 1095480.229]
    line "H [08] HEAD" [1057106.394, 1208893.001, 1123303.431, 1102878.977, 1181667.946, 1077981.36, 1087762.397, 1185246.809]
    line "I [09] preRefactorMain" [1107690.425, 1078398.536, 1042069.926, 1067029.257, 1038098.945, 1015600.28, 169071.975, 1052874.398]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |        StdDev |     CV |           Min |           Max | Mean sec |           95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|--------------:|-------:|--------------:|--------------:|---------:|-----------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 6,598,631.596 | 6,475,554.996 | 2,044,574.946 | 30.98% | 4,163,867.658 | 9,134,783.299 |    5.297 | +/-1,709,579.047 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 6,740,556.378 | 6,912,289.986 | 2,297,995.992 | 34.09% | 3,902,908.706 | 9,268,917.600 |    5.306 | +/-1,921,478.009 |       2.15% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 7,168,811.719 | 8,749,475.096 | 2,724,672.643 | 38.01% | 2,343,214.733 | 9,515,929.145 |    5.563 | +/-2,278,245.299 |       8.64% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 7,172,223.578 | 8,767,719.671 | 2,804,356.157 | 39.10% | 1,875,438.926 | 9,518,195.771 |    5.914 | +/-2,344,872.969 |       8.69% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 6,701,509.279 | 7,867,867.418 | 2,350,960.305 | 35.08% | 3,005,141.487 | 8,851,945.785 |    5.545 | +/-1,965,764.319 |       1.56% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 6,714,625.768 | 7,801,054.282 | 2,210,584.588 | 32.92% | 3,702,310.110 | 8,865,148.268 |    5.371 | +/-1,848,388.635 |       1.76% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 6,478,684.572 | 6,527,973.866 | 1,973,615.839 | 30.46% | 4,284,718.299 | 8,517,439.111 |    5.380 | +/-1,650,246.322 |      -1.82% |            inconclusive/noisy |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` | 8 | 6,319,995.349 | 6,405,553.274 | 2,443,499.946 | 38.66% | 3,036,861.674 | 8,815,074.394 |    5.902 | +/-2,043,141.688 |      -4.22% |            inconclusive/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 6,485,567.129 | 6,864,293.939 | 2,799,305.088 | 43.16% | 1,657,265.972 | 9,281,761.084 |    6.680 | +/-2,340,649.499 |      -1.71% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |           1.50% |             0.34% |          10.25 pp |  [-7.07%, 10.08%] |                  4 / 4 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |           8.98% |             4.52% |          35.46 pp | [-20.67%, 38.63%] |                  6 / 2 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |           8.85% |             9.00% |          35.70 pp | [-21.00%, 38.71%] |                  6 / 2 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |           2.49% |            -3.23% |          29.30 pp | [-22.01%, 26.99%] |                  3 / 5 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |           3.13% |            -2.61% |          27.36 pp | [-19.75%, 26.00%] |                  4 / 4 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |          -1.24% |            -2.02% |          10.18 pp |   [-9.75%, 7.27%] |                  4 / 4 / 0 | inconclusive |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` |     8 |          -5.76% |            -3.06% |          15.79 pp |  [-18.96%, 7.44%] |                  3 / 5 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |          -5.08% |            -0.12% |          23.55 pp | [-24.77%, 14.61%] |                  4 / 4 / 0 | inconclusive |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [7604532.919, 9134783.299, 4861022.53, 4640157.86, 4163867.658, 5346577.072, 8305249.909, 8732861.52]
    line "B [02] tag0" [8606828.303, 8589209.923, 4772796.753, 5235370.049, 3902908.706, 4597029.957, 9268917.6, 8951389.73]
    line "C [03] tag1" [8666426.3, 9327415.788, 4573195.327, 2343214.733, 5210991.074, 9515929.145, 8880797.496, 8832523.892]
    line "D [04] tag2" [8806532.642, 9518195.771, 1875438.926, 4938427.455, 5248907.026, 8994713.947, 9266666.157, 8728906.699]
    line "E [05] tag3" [7707434.273, 8849249.658, 3005141.487, 4176767.265, 4685781.316, 8851945.785, 8028300.562, 8307453.884]
    line "F [06] tag4" [7848531.774, 8633931.995, 3702310.11, 4037796.654, 4548347.333, 8865148.268, 8327363.221, 7753576.79]
    line "G [07] main" [8183122.53, 8199577.932, 4284718.299, 4649301.718, 4872825.201, 4759792.746, 8517439.111, 8362699.038]
    line "H [08] HEAD" [8520029.818, 8671971.565, 4594012.144, 3036861.674, 4573949.406, 4130969.39, 8217094.404, 8815074.394]
    line "I [09] preRefactorMain" [9003178.741, 8757806.182, 4603288.457, 4852648.715, 1657265.972, 5172568.775, 8556019.102, 9281761.084]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                    Commit |  n |  Mean ops/s |      Median |     StdDev |     CV |         Min |         Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|-------:|------------:|------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 346,729.955 | 360,613.327 | 56,279.688 | 16.23% | 172,687.327 | 387,070.791 |   18.084 | +/-35,758.649 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 360,566.292 | 368,200.286 | 27,326.294 |  7.58% | 293,484.704 | 385,384.360 |   16.739 | +/-17,362.416 |       3.99% |            inconclusive/noisy |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 351,365.698 | 377,174.988 | 58,108.513 | 16.54% | 197,700.847 | 390,378.497 |   17.726 | +/-36,920.636 |       1.34% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 352,280.572 | 374,368.083 | 57,326.186 | 16.27% | 229,100.367 | 389,865.387 |   17.617 | +/-36,423.567 |       1.60% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 352,084.556 | 372,344.672 | 53,553.489 | 15.21% | 221,091.297 | 390,746.437 |   17.550 | +/-34,026.493 |       1.54% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 361,901.626 | 377,062.410 | 42,520.976 | 11.75% | 273,062.329 | 400,556.851 |   16.838 | +/-27,016.721 |       4.38% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 333,575.349 | 368,347.566 | 69,603.190 | 20.87% | 188,945.905 | 398,088.174 |   18.934 | +/-44,224.055 |      -3.79% |            inconclusive/noisy |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` | 12 | 348,667.923 | 378,558.736 | 67,670.338 | 19.41% | 207,779.518 | 395,646.994 |   18.069 | +/-42,995.972 |       0.56% |            inconclusive/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 359,767.643 | 364,856.518 | 30,542.158 |  8.49% | 266,349.719 | 382,736.294 |   16.820 | +/-19,405.692 |       3.76% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |           6.99% |             1.55% |          20.74 pp |  [-6.19%, 20.17%] |                  9 / 3 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           2.07% |             2.83% |          10.78 pp |   [-4.78%, 8.93%] |                  9 / 3 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |           3.07% |             3.90% |          15.32 pp |  [-6.66%, 12.81%] |                  9 / 3 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |           2.73% |             2.55% |          12.27 pp |  [-5.07%, 10.52%] |                  9 / 3 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |           9.54% |             2.16% |          36.80 pp | [-13.85%, 32.92%] |                  9 / 3 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |           1.82% |            -0.67% |          43.06 pp | [-25.54%, 29.18%] |                  6 / 6 / 0 | inconclusive |
|                                      `[08] HEAD = e5181aa = docs: fix run.ps1 for Head 5` |    12 |           6.16% |             1.62% |          42.75 pp | [-21.01%, 33.32%] |                  8 / 4 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |           9.01% |             0.99% |          36.57 pp | [-14.23%, 32.25%] |                  7 / 5 / 0 | inconclusive |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] preRefactorMain" [172687.327, 343672.544, 359365.143, 364773.741, 379355.991, 352359.52, 371224.831, 360041.99, 365123.729, 361184.664, 387070.791, 343899.189]
    line "B [02] tag0" [293484.704, 344197.481, 375505.179, 384125.875, 381766.703, 374753.527, 325071.382, 366637.899, 369762.672, 361113.241, 364992.485, 385384.36]
    line "C [03] tag1" [197700.847, 387051.239, 377691.179, 383206.638, 376658.796, 359491.856, 276224.464, 334024.467, 378412.445, 366630.524, 388917.427, 390378.497]
    line "D [04] tag2" [229100.367, 357969.787, 380296.019, 381002.303, 375620.861, 378102.349, 371192.909, 373115.304, 232770.692, 369430.025, 389865.387, 388900.86]
    line "E [05] tag3" [221091.297, 359879.106, 372512.834, 376295.843, 382620.9, 259199.167, 370863.853, 362511.041, 372176.509, 377439.092, 379678.594, 390746.437]
    line "F [06] tag4" [379023.847, 386549.316, 273062.329, 382323.22, 388627.447, 358989.74, 375100.972, 366426.452, 274570.913, 384675.604, 372912.823, 400556.851]
    line "G [07] main" [388990.833, 386642.841, 285035.359, 376335.851, 386964.061, 188945.905, 360359.28, 313940.756, 277040.396, 247354.122, 393206.606, 398088.174]
    line "H [08] HEAD" [395646.994, 381771.163, 393167.128, 375346.309, 383871.336, 207779.518, 368376.777, 305214.551, 372581.925, 218696.619, 390403.703, 391159.054]
    line "I [09] preRefactorMain" [382736.294, 372308.838, 364210.357, 367059.355, 363470.669, 373511.647, 381716.349, 266349.719, 364545.051, 353927.731, 362207.726, 365167.984]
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
    - **Combined reading:** read both parts together. `equivalent/usable` means the paired CI is fully inside the
      practical-equivalence band AND candidate repeatability is usable. `relevant-regression/usable` means a practically
      relevant regression was demonstrated AND candidate repeatability is usable. `inconclusive/noisy` means practical
      relevance remains unresolved AND candidate repeatability is noisy. The baseline follows the same second-part
      rules, for example `baseline/usable` or `baseline/noisy`.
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
