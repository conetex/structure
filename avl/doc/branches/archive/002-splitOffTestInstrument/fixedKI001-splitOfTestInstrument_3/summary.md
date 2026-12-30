# commit benchmark summary

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_parallel-create-update.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_single-update.properties' `
    -Commits `
        'preRefactorMain', `
        'tag0', `
        'tag1', `
        'tag2', `
        'tag3', `
        'tag4', `
        'main', `
        'HEAD', `
        'preRefactorMain'
```

```text
scenario=parallel-create threads=16 keyRange=48000000 prefilled=false operations=16000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=parallel-update threads=16 keyRange=200000 prefilled=true operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=single-create threads=1 keyRange=48000000 prefilled=false operations=6000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_parallel-create-update threads=16 keyRange=10000000 prefilled=false operations=32000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=12 preconditioningRuns=1 minimumRelevantEffectPercent=5.000000 measurementIterations=1
scenario=not-calibrated_single-update threads=1 keyRange=200000 prefilled=true operations=8000000 baseSeed=12345 operationsPerJvmWarmupIteration=1000000 jvmWarmupIterations=2 rounds=8 preconditioningRuns=3 minimumRelevantEffectPercent=5.000000 measurementIterations=1
```

## not-calibrated_parallel-create-update

Scenario: [not-calibrated_parallel-create-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_parallel-create-update.properties)

|                                                                                    Commit |  n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 2,156,513.898 | 2,166,210.977 | 45,040.374 | 2.09% | 2,042,295.988 | 2,211,262.071 |   14.845 | +/-28,617.481 |       0.00% |               baseline/usable |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 2,162,130.073 | 2,162,750.056 | 18,926.212 | 0.88% | 2,120,538.049 | 2,191,774.562 |   14.801 | +/-12,025.223 |       0.26% |        equivalent/very-stable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 2,171,831.983 | 2,180,956.461 | 27,946.475 | 1.29% | 2,120,359.757 | 2,212,273.215 |   14.736 | +/-17,756.463 |       0.71% |             equivalent/usable |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 2,171,300.213 | 2,188,826.785 | 52,016.255 | 2.40% | 2,037,646.072 | 2,231,268.918 |   14.746 | +/-33,049.774 |       0.69% |             equivalent/usable |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 2,184,092.806 | 2,184,535.867 | 22,917.062 | 1.05% | 2,154,630.912 | 2,230,186.870 |   14.653 | +/-14,560.905 |       1.28% |             equivalent/usable |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 2,184,026.915 | 2,180,730.838 | 35,806.625 | 1.64% | 2,128,806.894 | 2,235,205.585 |   14.655 | +/-22,750.597 |       1.28% |             equivalent/usable |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 2,172,514.405 | 2,174,996.278 | 35,875.384 | 1.65% | 2,119,123.957 | 2,218,070.257 |   14.733 | +/-22,794.285 |       0.74% |             equivalent/usable |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` | 12 | 2,175,064.617 | 2,179,536.436 | 42,945.294 | 1.97% | 2,096,391.917 | 2,231,438.668 |   14.718 | +/-27,286.322 |       0.86% |             equivalent/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 2,160,037.667 | 2,155,106.144 | 27,668.251 | 1.28% | 2,125,086.835 | 2,200,787.621 |   14.817 | +/-17,579.686 |       0.16% |             equivalent/usable |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |           0.31% |            -0.04% |           2.77 pp | [-1.45%, 2.07%] |                  6 / 6 / 0 | equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           0.76% |             0.65% |           2.77 pp | [-1.00%, 2.52%] |                  8 / 4 / 0 | equivalent |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |           0.73% |             0.77% |           3.28 pp | [-1.36%, 2.81%] |                  9 / 3 / 0 | equivalent |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |           1.33% |             1.22% |           2.77 pp | [-0.43%, 3.09%] |                  9 / 3 / 0 | equivalent |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |           1.31% |             1.05% |           2.57 pp | [-0.32%, 2.95%] |                  9 / 3 / 0 | equivalent |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |           0.77% |             0.82% |           2.07 pp | [-0.55%, 2.09%] |                  8 / 4 / 0 | equivalent |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` |    12 |           0.88% |             0.76% |           2.19 pp | [-0.51%, 2.28%] |                  7 / 5 / 0 | equivalent |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |           0.19% |             0.14% |           1.68 pp | [-0.88%, 1.25%] |                  7 / 5 / 0 | equivalent |

```mermaid
xychart-beta
    title "not-calibrated_parallel-create-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] preRefactorMain" [2211262.071, 2144255.341, 2188499.197, 2042295.988, 2174133.662, 2195188.883, 2149882.859, 2168070.521, 2126208.833, 2164351.433, 2189677.876, 2124340.109]
    line "B [02] tag0" [2151389.819, 2162639.273, 2150463.712, 2191774.562, 2120538.049, 2167183.644, 2162860.839, 2188383.581, 2173538.138, 2149653.532, 2157462.684, 2169673.042]
    line "C [03] tag1" [2183702.782, 2188513.072, 2125989.853, 2193516.78, 2212273.215, 2150844.404, 2160165.469, 2185760.907, 2178210.14, 2120359.757, 2194047.769, 2168599.65]
    line "D [04] tag2" [2231268.918, 2158082.235, 2133922.253, 2210583.21, 2198405.869, 2201872.85, 2185456.351, 2161975.633, 2134724.562, 2037646.072, 2209467.381, 2192197.219]
    line "E [05] tag3" [2171366.6, 2167812.331, 2203614.337, 2230186.87, 2182567.576, 2186504.158, 2201533.964, 2198907.844, 2154630.912, 2195137.879, 2159993.733, 2156857.473]
    line "F [06] tag4" [2182753.402, 2170379.233, 2207978.476, 2178708.274, 2216377.542, 2213070.561, 2129003.621, 2235205.585, 2222550.388, 2172928.76, 2128806.894, 2150560.238]
    line "G [07] main" [2208028.753, 2186221.859, 2207622.951, 2139500.229, 2218070.257, 2216038.137, 2166240.417, 2129638.552, 2134616.48, 2161319.131, 2119123.957, 2183752.138]
    line "H [08] HEAD" [2209101.83, 2204345.44, 2206139.542, 2155024.474, 2231438.668, 2217134.484, 2139421.728, 2183504.696, 2096391.917, 2108550.791, 2175568.175, 2174153.663]
    line "I [09] preRefactorMain" [2179045.154, 2150309.135, 2136950.849, 2125086.835, 2200787.621, 2184747.059, 2138416.32, 2186277.781, 2127313.575, 2137121.352, 2194493.17, 2159903.152]
```

## not-calibrated_single-update

Scenario: [not-calibrated_single-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_single-update.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 2,693,270.805 | 2,664,929.019 |  79,209.934 |  2.94% | 2,618,997.336 | 2,798,164.348 |    2.973 |  +/-66,231.685 |       0.00% |               baseline/usable |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 2,681,013.925 | 2,671,888.176 |  28,816.521 |  1.07% | 2,643,694.984 | 2,735,298.965 |    2.984 |  +/-24,095.043 |      -0.46% |             equivalent/usable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 2,722,498.141 | 2,784,198.385 | 172,954.262 |  6.35% | 2,307,781.623 | 2,836,201.158 |    2.950 | +/-144,616.358 |       1.09% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 2,437,005.400 | 2,623,786.498 | 365,438.066 | 15.00% | 1,891,229.751 | 2,851,117.021 |    3.354 | +/-305,562.416 |      -9.52% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 2,348,117.504 | 2,353,338.535 | 504,920.308 | 21.50% | 1,776,421.657 | 2,837,560.447 |    3.552 | +/-422,191.019 |     -12.82% |            inconclusive/noisy |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 2,483,344.580 | 2,827,217.735 | 487,074.682 | 19.61% | 1,874,050.105 | 2,843,635.992 |    3.346 | +/-407,269.331 |      -7.79% |            inconclusive/noisy |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 2,366,535.671 | 2,266,192.588 | 411,685.913 | 17.40% | 1,943,966.337 | 2,878,489.012 |    3.469 | +/-344,232.728 |     -12.13% |            inconclusive/noisy |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` | 8 | 2,506,749.208 | 2,562,718.841 | 400,152.938 | 15.96% | 2,003,539.804 | 2,915,326.846 |    3.267 | +/-334,589.387 |      -6.93% |            inconclusive/noisy |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 2,686,292.059 | 2,726,548.544 | 125,552.372 |  4.67% | 2,382,885.497 | 2,764,434.199 |    2.984 | +/-104,981.089 |      -0.26% |            inconclusive/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -0.38% |             0.43% |           3.19 pp |   [-3.04%, 2.29%] |                  4 / 4 / 0 |   equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |           1.10% |             1.49% |           6.12 pp |   [-4.02%, 6.21%] |                  5 / 3 / 0 | inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |          -9.71% |            -4.52% |          11.82 pp |  [-19.60%, 0.17%] |                  2 / 6 / 0 | inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |         -12.92% |           -13.88% |          18.05 pp |  [-28.01%, 2.17%] |                  3 / 5 / 0 | inconclusive |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |          -7.55% |             3.08% |          19.16 pp |  [-23.58%, 8.47%] |                  5 / 3 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |         -12.31% |           -13.75% |          13.68 pp | [-23.75%, -0.88%] |                  3 / 5 / 0 | inconclusive |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` |     8 |          -6.90% |            -4.67% |          14.84 pp |  [-19.30%, 5.50%] |                  4 / 4 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |          -0.13% |             1.78% |           6.40 pp |   [-5.48%, 5.22%] |                  5 / 3 / 0 | inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_single-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [2791478.217, 2625740.992, 2695760.754, 2621404.535, 2634097.283, 2798164.348, 2618997.336, 2760522.976]
    line "B [02] tag0" [2666455.928, 2709728.957, 2674054.545, 2665146.733, 2684009.483, 2643694.984, 2669721.807, 2735298.965]
    line "C [03] tag1" [2771812.222, 2307781.623, 2688281.525, 2779275.305, 2789121.464, 2836201.158, 2802442.679, 2805069.153]
    line "D [04] tag2" [2851117.021, 2058896.537, 2602219.238, 1891229.751, 2706447.75, 2662202.774, 2078576.371, 2645353.757]
    line "E [05] tag3" [2773334.376, 2829643.572, 2837560.447, 1893699.14, 1776421.657, 1933342.694, 1908943.901, 2831994.243]
    line "F [06] tag4" [1874434.448, 1938677.827, 2843635.992, 2843565.745, 2837957.051, 2817159.02, 2837276.45, 1874050.105]
    line "G [07] main" [2802165.864, 1943966.337, 2833585.741, 2309266.295, 2223118.88, 2878489.012, 1950368.2, 1991325.041]
    line "H [08] HEAD" [2852141.525, 2805680.563, 2003539.804, 2319757.119, 2015866.533, 2248429.289, 2893251.985, 2915326.846]
    line "I [09] preRefactorMain" [2764434.199, 2689894.262, 2728748.887, 2742884.007, 2695855.23, 2382885.497, 2761286.188, 2724348.201]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                    Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,192,291.438 | 1,187,963.074 | 39,923.352 | 3.35% | 1,140,675.609 | 1,250,350.196 |   13.433 | +/-33,382.061 |       0.00% |                baseline/noisy |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 1,162,105.294 | 1,173,445.126 | 25,791.872 | 2.22% | 1,127,941.121 | 1,195,996.944 |   13.774 | +/-21,565.971 |      -2.53% |           inconclusive/usable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 1,188,102.601 | 1,182,674.986 | 16,101.740 | 1.36% | 1,172,413.872 | 1,215,693.260 |   13.469 | +/-13,463.530 |      -0.35% |             equivalent/usable |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 1,207,335.586 | 1,203,056.236 | 27,388.408 | 2.27% | 1,177,015.079 | 1,252,706.159 |   13.258 | +/-22,900.921 |       1.26% |             equivalent/usable |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 1,199,665.352 | 1,214,345.943 | 30,951.095 | 2.58% | 1,153,897.877 | 1,230,916.988 |   13.345 | +/-25,879.875 |       0.62% |             equivalent/usable |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 1,225,518.133 | 1,230,363.121 | 28,217.178 | 2.30% | 1,172,880.823 | 1,258,870.929 |   13.062 | +/-23,593.900 |       2.79% |           inconclusive/usable |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 1,229,571.761 | 1,238,026.330 | 31,697.383 | 2.58% | 1,174,161.194 | 1,257,996.633 |   13.020 | +/-26,503.886 |       3.13% |           inconclusive/usable |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` | 8 | 1,223,404.869 | 1,226,547.670 | 20,950.743 | 1.71% | 1,192,939.468 | 1,260,062.038 |   13.082 | +/-17,518.043 |       2.61% |           inconclusive/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 1,182,154.390 | 1,169,955.424 | 44,100.334 | 3.73% | 1,129,123.859 | 1,248,461.008 |   13.551 | +/-36,874.661 |      -0.85% |              equivalent/noisy |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |       Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -2.40% |            -2.24% |           4.78 pp | [-6.40%, 1.60%] |                  3 / 5 / 0 | inconclusive |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |          -0.28% |             0.06% |           2.79 pp | [-2.61%, 2.06%] |                  4 / 4 / 0 |   equivalent |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |           1.37% |             1.21% |           4.30 pp | [-2.23%, 4.97%] |                  5 / 3 / 0 |   equivalent |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |           0.67% |             0.69% |           2.88 pp | [-1.74%, 3.09%] |                  5 / 3 / 0 |   equivalent |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |           2.87% |             2.91% |           3.64 pp | [-0.17%, 5.91%] |                  6 / 2 / 0 | inconclusive |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |           3.25% |             3.84% |           4.91 pp | [-0.86%, 7.36%] |                  7 / 1 / 0 | inconclusive |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` |     8 |           2.74% |             3.50% |           4.79 pp | [-1.26%, 6.75%] |                  5 / 3 / 0 | inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |          -0.77% |            -2.36% |           4.51 pp | [-4.55%, 3.00%] |                  3 / 5 / 0 |   equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [1151720.405, 1241674.514, 1167582.751, 1210401.882, 1182420.913, 1193505.234, 1250350.196, 1140675.609]
    line "B [02] tag0" [1175136.532, 1128520.34, 1195996.944, 1127941.121, 1180944.152, 1141413.011, 1172285.177, 1174605.074]
    line "C [03] tag1" [1172413.872, 1182223.872, 1174738.695, 1215693.26, 1178582.843, 1183126.099, 1209987.171, 1188054.998]
    line "D [04] tag2" [1177015.079, 1204526.88, 1241113.434, 1212993.483, 1252706.159, 1182872.625, 1185871.436, 1201585.591]
    line "E [05] tag3" [1163550.464, 1213918.326, 1216798.965, 1214773.56, 1229988.065, 1153897.877, 1230916.988, 1173478.572]
    line "F [06] tag4" [1258870.929, 1216023.69, 1202671.539, 1222762.806, 1242214.855, 1250756.982, 1237963.436, 1172880.823]
    line "G [07] main" [1256958.098, 1250923.162, 1257996.633, 1216293.717, 1257091.489, 1225129.498, 1174161.194, 1198020.295]
    line "H [08] HEAD" [1230414.71, 1192939.468, 1260062.038, 1203222.57, 1223073.838, 1236000.938, 1211503.887, 1230021.501]
    line "I [09] preRefactorMain" [1248461.008, 1174420.49, 1129123.859, 1165490.358, 1213849.495, 1149393.555, 1232494.353, 1144002.003]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                    Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 11,410,524.697 | 11,429,913.649 | 189,375.630 | 1.66% | 11,173,491.785 | 11,685,072.969 |    2.805 | +/-158,347.147 |       0.00% |               baseline/usable |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 8 | 11,349,884.088 | 11,402,181.843 | 158,864.902 | 1.40% | 11,028,951.169 | 11,518,247.982 |    2.820 | +/-132,835.487 |      -0.53% |             equivalent/usable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 8 | 11,082,201.202 | 11,212,831.738 | 395,363.809 | 3.57% | 10,464,385.901 | 11,595,469.157 |    2.891 | +/-330,584.939 |      -2.88% |            inconclusive/noisy |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 8 | 11,181,372.258 | 11,205,707.552 | 426,315.653 | 3.81% | 10,646,365.467 | 11,726,410.530 |    2.866 | +/-356,465.440 |      -2.01% |            inconclusive/noisy |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 8 | 10,501,794.495 | 10,530,419.460 | 233,143.228 | 2.22% | 10,198,365.215 | 10,935,181.133 |    3.048 | +/-194,943.588 |      -7.96% |    relevant-regression/usable |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 8 | 10,471,577.974 | 10,452,898.063 | 200,560.617 | 1.92% | 10,225,655.941 | 10,754,943.602 |    3.057 | +/-167,699.516 |      -8.23% |    relevant-regression/usable |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 8 | 10,710,400.703 | 10,718,552.754 | 154,293.927 | 1.44% | 10,477,724.995 | 10,919,759.017 |    2.988 | +/-129,013.448 |      -6.14% |           inconclusive/usable |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` | 8 | 10,749,750.056 | 10,772,859.992 | 264,447.272 | 2.46% | 10,302,543.859 | 11,129,971.776 |    2.978 | +/-221,118.583 |      -5.79% |           inconclusive/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 8 | 11,366,512.628 | 11,342,739.742 | 157,437.632 | 1.39% | 11,153,266.586 | 11,677,423.581 |    2.816 | +/-131,642.069 |      -0.39% |             equivalent/usable |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |              Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|--------------------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |     8 |          -0.51% |            -0.48% |           1.93 pp |   [-2.12%, 1.10%] |                  3 / 5 / 0 |          equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |     8 |          -2.88% |            -2.39% |           3.06 pp |  [-5.43%, -0.32%] |                  2 / 6 / 0 |        inconclusive |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |     8 |          -1.96% |            -2.31% |           4.62 pp |   [-5.83%, 1.90%] |                  3 / 5 / 0 |        inconclusive |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |     8 |          -7.93% |            -8.26% |           2.90 pp | [-10.36%, -5.51%] |                  0 / 8 / 0 | relevant-regression |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |     8 |          -8.22% |            -8.71% |           1.77 pp |  [-9.70%, -6.74%] |                  0 / 8 / 0 | relevant-regression |
|                                  `[07] main = 943d353 = docs: split off test instruments` |     8 |          -6.12% |            -6.07% |           1.69 pp |  [-7.53%, -4.70%] |                  0 / 8 / 0 |        inconclusive |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` |     8 |          -5.78% |            -5.25% |           2.23 pp |  [-7.64%, -3.92%] |                  0 / 8 / 0 |        inconclusive |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |     8 |          -0.37% |            -0.11% |           1.56 pp |   [-1.67%, 0.93%] |                  4 / 4 / 0 |          equivalent |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] preRefactorMain" [11173491.785, 11409991.48, 11237248.839, 11449835.818, 11591261.406, 11529484.892, 11685072.969, 11207810.387]
    line "B [02] tag0" [11419767.196, 11028951.169, 11294090.275, 11242718.846, 11490933.546, 11518247.982, 11417609.3, 11386754.386]
    line "C [03] tag1" [10618837.3, 10464385.901, 11330584.534, 11349164.969, 11595469.157, 11321677.808, 11103985.668, 10873504.277]
    line "D [04] tag2" [11454619.233, 11056336.179, 10700732.806, 11726410.53, 10646365.467, 11355078.925, 10851752.346, 11659682.578]
    line "E [05] tag3" [10328847.924, 10285499.429, 10622656.999, 10582966.339, 10553523.398, 10198365.215, 10507315.521, 10935181.133]
    line "F [06] tag4" [10233883.576, 10492067.472, 10225655.941, 10408217.105, 10497110.342, 10413728.653, 10754943.602, 10747017.098]
    line "G [07] main" [10701883.354, 10735222.153, 10537594.829, 10477724.995, 10919759.017, 10636842.732, 10854641.192, 10819537.353]
    line "H [08] HEAD" [10779143.435, 10766576.549, 10302543.859, 11129971.776, 11028584.367, 10510545.822, 10806166.715, 10674467.924]
    line "I [09] preRefactorMain" [11269199.194, 11321642.558, 11292182.034, 11368253.102, 11677423.581, 11153266.586, 11486297.045, 11363836.926]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                    Commit |  n |  Mean ops/s |      Median |    StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline | Signal (effect/repeatability) |
|------------------------------------------------------------------------------------------:|---:|------------:|------------:|----------:|------:|------------:|------------:|---------:|-------------:|------------:|------------------------------:|
|                                       `[01] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 391,331.183 | 392,218.551 | 4,608.184 | 1.18% | 379,773.198 | 398,275.364 |   15.334 | +/-2,927.920 |       0.00% |               baseline/usable |
|                                                       `[02] tag0 = 523d930 = fixed tests` | 12 | 391,381.891 | 391,574.221 | 3,485.575 | 0.89% | 384,237.748 | 398,069.509 |   15.331 | +/-2,214.644 |       0.01% |        equivalent/very-stable |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` | 12 | 393,614.632 | 394,011.713 | 3,489.607 | 0.89% | 386,039.700 | 399,003.340 |   15.244 | +/-2,217.206 |       0.58% |        equivalent/very-stable |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` | 12 | 392,760.111 | 394,291.994 | 5,520.975 | 1.41% | 378,813.111 | 401,030.365 |   15.279 | +/-3,507.884 |       0.37% |             equivalent/usable |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` | 12 | 393,519.072 | 393,206.634 | 3,222.849 | 0.82% | 388,855.956 | 401,612.353 |   15.248 | +/-2,047.714 |       0.56% |        equivalent/very-stable |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` | 12 | 400,387.025 | 402,073.412 | 5,677.066 | 1.42% | 386,046.558 | 407,066.758 |   14.988 | +/-3,607.060 |       2.31% |             equivalent/usable |
|                                  `[07] main = 943d353 = docs: split off test instruments` | 12 | 400,657.985 | 401,533.615 | 6,333.142 | 1.58% | 383,394.641 | 406,721.289 |   14.979 | +/-4,023.914 |       2.38% |             equivalent/usable |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` | 12 | 400,849.035 | 403,046.061 | 4,277.292 | 1.07% | 392,928.371 | 404,338.171 |   14.970 | +/-2,717.680 |       2.43% |             equivalent/usable |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` | 12 | 389,315.794 | 391,181.777 | 7,621.608 | 1.96% | 374,121.301 | 398,913.617 |   15.417 | +/-4,842.571 |      -0.52% |             equivalent/usable |

### paired analysis

|                                                                     Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |     Effect |
|------------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|-----------:|
|                                                       `[02] tag0 = 523d930 = fixed tests` |    12 |           0.03% |            -0.07% |           1.56 pp | [-0.96%, 1.02%] |                  6 / 6 / 0 | equivalent |
| `[03] tag1 = 59b94bb = refactor: move repair continuation test hook into test subclasses` |    12 |           0.59% |             0.42% |           0.91 pp |  [0.01%, 1.17%] |                  8 / 4 / 0 | equivalent |
|      `[04] tag2 = 5848910 = refactor: move rotation stress fault injection to test nodes` |    12 |           0.37% |             0.43% |           1.07 pp | [-0.31%, 1.05%] |                  7 / 5 / 0 | equivalent |
|          `[05] tag3 = 3801d35 = refactor: move tree traversal printing out of production` |    12 |           0.57% |             0.23% |           1.52 pp | [-0.39%, 1.54%] |                  8 / 4 / 0 | equivalent |
|               `[06] tag4 = bf59d7e = docs: record deferred AVL test-support improvements` |    12 |           2.33% |             2.82% |           1.94 pp |  [1.10%, 3.56%] |                  9 / 3 / 0 | equivalent |
|                                  `[07] main = 943d353 = docs: split off test instruments` |    12 |           2.40% |             2.53% |           2.27 pp |  [0.96%, 3.84%] |                 10 / 2 / 0 | equivalent |
|                                             `[08] HEAD = 2e0c176 = docs: beautify output` |    12 |           2.44% |             3.01% |           1.48 pp |  [1.50%, 3.39%] |                 11 / 1 / 0 | equivalent |
|                                       `[09] preRefactorMain = 49d7758 = fixed KI-AVL-001` |    12 |          -0.51% |            -0.82% |           1.76 pp | [-1.63%, 0.61%] |                  4 / 8 / 0 | equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] preRefactorMain" [393389.06, 395966.44, 390972.005, 379773.198, 389503.127, 398275.364, 392830.796, 392175.823, 392261.279, 390969.463, 392639.686, 387217.953]
    line "B [02] tag0" [391688.478, 384237.748, 394078.441, 389377.731, 398069.509, 391535.803, 391096.35, 387403.823, 391612.639, 394186.876, 392766.537, 390528.753]
    line "C [03] tag1" [393714.834, 394522.653, 395569.125, 386039.7, 391149.351, 397708.391, 391408.331, 390564.539, 399003.34, 393455.951, 394308.592, 395930.774]
    line "D [04] tag2" [394882.679, 391988.838, 392828.183, 378813.111, 387107.608, 394207.657, 391141.975, 394434.386, 401030.365, 395120.608, 397189.592, 394376.33]
    line "E [05] tag3" [393028.827, 388855.956, 390470.789, 394692.751, 391131.064, 394263.498, 396175.023, 401612.353, 393110.662, 391921.239, 393302.605, 393664.092]
    line "F [06] tag4" [401097.912, 395641.813, 386046.558, 397434.586, 407066.758, 397256.736, 404057.924, 403048.912, 405189.932, 403304.887, 400900.787, 403597.493]
    line "G [07] main" [399840.203, 400205.191, 383394.641, 403066.316, 406721.289, 396434.259, 398398.846, 404443.235, 401179.122, 401888.108, 405957.92, 406366.688]
    line "H [08] HEAD" [400963.424, 392928.371, 403586.992, 394927.499, 402076.54, 403659.01, 394002.647, 404338.171, 402785.633, 403490.437, 404123.207, 403306.489]
    line "I [09] preRefactorMain" [389864.434, 392499.119, 385964.141, 376867.52, 398913.617, 394173.231, 374121.301, 395108.122, 387195.349, 395544.578, 394934.132, 386603.984]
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
