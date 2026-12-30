# commit benchmark summary

Baseline: `01`

```powershell
.\benchmark-commits\run.ps1 `
    -Commits `
        'main', `
        'be283564823909b462f192175d870f5d8b95afd1', `
        'HEAD', `
        'main', `
        'be283564823909b462f192175d870f5d8b95afd1', `
        'HEAD', `
        'main', `
        'be283564823909b462f192175d870f5d8b95afd1', `
        'HEAD', `
        'main', `
        'be283564823909b462f192175d870f5d8b95afd1', `
        'HEAD', `
        'main', `
        'be283564823909b462f192175d870f5d8b95afd1', `
        'HEAD', `
        'main' `
    -Scenarios `
        '.\benchmark-commits\scenarios\parallel-create.properties', `
        '.\benchmark-commits\scenarios\parallel-update.properties', `
        '.\benchmark-commits\scenarios\single-create.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_parallel-create-update.properties', `
        '.\benchmark-commits\scenarios\not-calibrated_single-update.properties'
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

|                                                                                 Commit |  n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline |    Signal (effect/repeatability) |
|---------------------------------------------------------------------------------------:|---:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|---------------------------------:|
|                                     `[01] main = e014845 = feat: improve benchmarking` | 12 | 2,206,522.491 | 2,204,010.125 | 24,709.758 | 1.12% | 2,168,899.541 | 2,246,073.085 |   14.504 | +/-15,699.937 |       0.00% |                  baseline/usable |
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 2,274,584.832 | 2,270,479.723 | 26,158.995 | 1.15% | 2,244,635.453 | 2,341,618.950 |   14.070 | +/-16,620.744 |       3.08% |                equivalent/usable |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 2,355,976.443 | 2,350,854.385 | 23,962.026 | 1.02% | 2,326,218.959 | 2,392,936.273 |   13.584 | +/-15,224.848 |       6.77% |      relevant-improvement/usable |
|                                     `[04] main = e014845 = feat: improve benchmarking` | 12 | 2,195,537.164 | 2,191,746.139 | 20,665.783 | 0.94% | 2,167,519.465 | 2,246,039.506 |   14.576 | +/-13,130.500 |      -0.50% |           equivalent/very-stable |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 2,277,627.931 | 2,271,861.174 | 28,849.171 | 1.27% | 2,228,988.083 | 2,328,186.850 |   14.052 | +/-18,330.012 |       3.22% |                equivalent/usable |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 2,348,328.777 | 2,348,132.429 | 19,586.519 | 0.83% | 2,320,950.206 | 2,398,062.342 |   13.628 | +/-12,444.765 |       6.43% | relevant-improvement/very-stable |
|                                     `[07] main = e014845 = feat: improve benchmarking` | 12 | 2,193,106.821 | 2,191,588.965 | 24,558.415 | 1.12% | 2,159,477.975 | 2,247,370.375 |   14.593 | +/-15,603.778 |      -0.61% |                equivalent/usable |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 2,267,860.715 | 2,261,292.613 | 35,902.253 | 1.58% | 2,186,390.620 | 2,328,471.018 |   14.113 | +/-22,811.357 |       2.78% |                equivalent/usable |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 2,348,991.561 | 2,354,580.856 | 30,981.704 | 1.32% | 2,303,796.339 | 2,393,559.261 |   13.625 | +/-19,684.968 |       6.46% |      relevant-improvement/usable |
|                                     `[10] main = e014845 = feat: improve benchmarking` | 12 | 2,200,993.831 | 2,209,141.854 | 28,109.030 | 1.28% | 2,141,308.279 | 2,229,505.117 |   14.541 | +/-17,859.746 |      -0.25% |                equivalent/usable |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 2,277,078.310 | 2,285,808.193 | 32,854.882 | 1.44% | 2,221,129.334 | 2,323,035.207 |   14.056 | +/-20,875.137 |       3.20% |                equivalent/usable |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 2,358,989.597 | 2,367,727.098 | 29,506.389 | 1.25% | 2,282,876.523 | 2,392,044.902 |   13.567 | +/-18,747.592 |       6.91% |      relevant-improvement/usable |
|                                     `[13] main = e014845 = feat: improve benchmarking` | 12 | 2,186,566.295 | 2,187,173.490 | 26,031.087 | 1.19% | 2,149,535.977 | 2,233,385.801 |   14.637 | +/-16,539.475 |      -0.90% |                equivalent/usable |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 2,279,935.615 | 2,281,388.248 | 41,654.119 | 1.83% | 2,204,536.800 | 2,328,862.807 |   14.040 | +/-26,465.943 |       3.33% |                equivalent/usable |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 2,356,120.642 | 2,358,756.101 | 33,337.791 | 1.41% | 2,298,908.064 | 2,407,077.011 |   13.584 | +/-21,181.965 |       6.78% |      relevant-improvement/usable |
|                                     `[16] main = e014845 = feat: improve benchmarking` | 12 | 2,188,278.151 | 2,199,235.629 | 33,088.986 | 1.51% | 2,109,239.435 | 2,232,926.063 |   14.626 | +/-21,023.881 |      -0.83% |                equivalent/usable |

### paired analysis

|                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |               Effect |
|---------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|---------------------:|
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.10% |             2.94% |           1.60 pp |  [2.08%, 4.12%] |                 12 / 0 / 0 |           equivalent |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |           6.78% |             6.60% |           1.52 pp |  [5.82%, 7.75%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[04] main = e014845 = feat: improve benchmarking` |    12 |          -0.49% |            -0.63% |           0.85 pp | [-1.03%, 0.05%] |                  3 / 9 / 0 |           equivalent |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.24% |             3.07% |           2.01 pp |  [1.96%, 4.52%] |                 12 / 0 / 0 |           equivalent |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |           6.43% |             6.85% |           1.04 pp |  [5.77%, 7.09%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[07] main = e014845 = feat: improve benchmarking` |    12 |          -0.60% |            -0.52% |           1.40 pp | [-1.49%, 0.29%] |                  5 / 7 / 0 |           equivalent |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           2.80% |             2.09% |           2.22 pp |  [1.39%, 4.21%] |                 11 / 1 / 0 |           equivalent |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |           6.48% |             6.72% |           2.24 pp |  [5.05%, 7.90%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[10] main = e014845 = feat: improve benchmarking` |    12 |          -0.24% |            -0.01% |           1.67 pp | [-1.30%, 0.82%] |                  6 / 6 / 0 |           equivalent |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.21% |             2.55% |           2.08 pp |  [1.89%, 4.54%] |                 11 / 1 / 0 |           equivalent |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |           6.92% |             6.63% |           1.78 pp |  [5.79%, 8.05%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[13] main = e014845 = feat: improve benchmarking` |    12 |          -0.90% |            -1.02% |           1.45 pp | [-1.82%, 0.03%] |                 2 / 10 / 0 |           equivalent |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.34% |             3.52% |           2.05 pp |  [2.03%, 4.64%] |                 12 / 0 / 0 |           equivalent |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |           6.79% |             7.17% |           1.84 pp |  [5.62%, 7.96%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[16] main = e014845 = feat: improve benchmarking` |    12 |          -0.81% |            -0.10% |           2.11 pp | [-2.15%, 0.53%] |                  6 / 6 / 0 |           equivalent |

```mermaid
xychart-beta
    title "not-calibrated_parallel-create-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] main" [2232925.16, 2168899.541, 2225078.853, 2231763.165, 2246073.085, 2181587.4, 2184829.264, 2204116.477, 2180296.944, 2220549.516, 2198246.709, 2203903.772]
    line "B [02] be283564823909b462f192175d870f5d8b95afd1" [2271278.623, 2254449.801, 2253458.141, 2250768.073, 2293068.796, 2244635.453, 2284827.365, 2341618.95, 2281111.28, 2265234.431, 2284886.243, 2269680.823]
    line "C [03] HEAD" [2381827.632, 2356108.219, 2326218.959, 2345600.551, 2392936.273, 2386869.117, 2364885.36, 2338265.158, 2331109.292, 2342766.902, 2376281.044, 2328848.807]
    line "D [04] main" [2246039.506, 2186587.258, 2209521.936, 2190670.542, 2214490.528, 2177868.331, 2199141.696, 2180624.389, 2167519.465, 2192821.736, 2183520.981, 2197639.594]
    line "E [05] be283564823909b462f192175d870f5d8b95afd1" [2266707.538, 2296725.576, 2268450.277, 2302989.586, 2260336.79, 2328186.85, 2249424.07, 2275272.071, 2300464.751, 2250544.354, 2228988.083, 2303445.22]
    line "F [06] HEAD" [2347093.91, 2320950.206, 2355912.901, 2344556.611, 2349170.947, 2334484.655, 2332266.882, 2349175.379, 2331756.993, 2398062.342, 2357617.337, 2358897.166]
    line "G [07] main" [2247370.375, 2179322.605, 2179762.448, 2177848.602, 2195400.33, 2162685.108, 2213709.28, 2214690.414, 2203836.79, 2188660.063, 2194517.867, 2159477.975]
    line "H [08] be283564823909b462f192175d870f5d8b95afd1" [2261187.3, 2292000.851, 2246246.673, 2278203.748, 2291751.118, 2305970.457, 2252613.07, 2250543.452, 2328471.018, 2259552.349, 2261397.926, 2186390.62]
    line "I [09] HEAD" [2335404.657, 2393559.261, 2303796.339, 2364279.286, 2309901.095, 2368304.209, 2351581.928, 2377560.112, 2357579.784, 2386965.029, 2327552.372, 2311414.658]
    line "J [10] main" [2223596.328, 2187094.717, 2203210.444, 2228870.339, 2159408.697, 2216708.422, 2183455.262, 2205054.252, 2220484.662, 2229505.117, 2213229.456, 2141308.279]
    line "K [11] be283564823909b462f192175d870f5d8b95afd1" [2221129.334, 2290502.483, 2285122.667, 2282106.52, 2286493.719, 2234081.737, 2312738.403, 2323035.207, 2291953.392, 2251469.119, 2306653.16, 2239653.978]
    line "L [12] HEAD" [2376473.506, 2369149.925, 2282876.523, 2372871.025, 2392044.902, 2354125.734, 2350050.424, 2345320.867, 2391836.84, 2370793.513, 2336027.632, 2366304.271]
    line "A [13] main" [2224437.453, 2166150.088, 2197268.379, 2184503.075, 2176340.003, 2233385.801, 2189843.905, 2166412.532, 2153684.271, 2202323.935, 2194910.117, 2149535.977]
    line "B [14] be283564823909b462f192175d870f5d8b95afd1" [2277742.966, 2283923.429, 2315391.251, 2325200.846, 2278853.066, 2297682.306, 2246301.167, 2269979.389, 2328862.807, 2318807.343, 2211946.013, 2204536.8]
    line "C [15] HEAD" [2371546.042, 2350534.592, 2355406.369, 2383427.723, 2308520.523, 2319547.605, 2358777.434, 2407077.011, 2358734.767, 2396853.74, 2364113.839, 2298908.064]
    line "D [16] main" [2168438.649, 2185620.575, 2172509.192, 2155659.688, 2197609.877, 2200861.38, 2232926.063, 2213261.725, 2201840.7, 2206676.158, 2214694.368, 2109239.435]
```

## not-calibrated_single-update

Scenario: [not-calibrated_single-update.properties](../../../../../benchmark-commits/scenarios/not-calibrated_single-update.properties)

|                                                                                 Commit | n |    Mean ops/s |        Median |      StdDev |     CV |           Min |           Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------------------------------------------:|--:|--------------:|--------------:|------------:|-------:|--------------:|--------------:|---------:|---------------:|------------:|------------------------------:|
|                                     `[01] main = e014845 = feat: improve benchmarking` | 8 | 2,364,706.034 | 2,310,296.173 | 379,837.941 | 16.06% | 1,968,766.795 | 2,863,741.121 |    3.459 | +/-317,602.926 |       0.00% |                baseline/noisy |
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 2,011,117.803 | 2,014,794.549 |  26,084.252 |  1.30% | 1,964,941.610 | 2,051,792.474 |    3.978 |  +/-21,810.445 |     -14.95% |           inconclusive/usable |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 3,095,978.804 | 3,200,386.551 | 334,732.758 | 10.81% | 2,279,222.214 | 3,294,188.627 |    2.618 | +/-279,888.057 |      30.92% |    relevant-improvement/noisy |
|                                     `[04] main = e014845 = feat: improve benchmarking` | 8 | 2,475,557.193 | 2,678,051.268 | 451,134.096 | 18.22% | 1,842,684.496 | 2,909,587.232 |    3.336 | +/-377,217.475 |       4.69% |            inconclusive/noisy |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,991,750.357 | 2,005,059.480 |  40,302.113 |  2.02% | 1,920,570.486 | 2,029,901.309 |    4.018 |  +/-33,698.764 |     -15.77% |           inconclusive/usable |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 2,982,064.149 | 3,158,722.522 | 414,339.096 | 13.89% | 2,265,147.074 | 3,295,482.927 |    2.737 | +/-346,451.196 |      26.11% |    relevant-improvement/noisy |
|                                     `[07] main = e014845 = feat: improve benchmarking` | 8 | 2,368,081.309 | 2,352,813.591 | 426,538.566 | 18.01% | 1,884,278.807 | 2,880,674.262 |    3.477 | +/-356,651.829 |       0.14% |            inconclusive/noisy |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 2,234,943.392 | 2,036,393.785 | 395,391.212 | 17.69% | 1,995,838.178 | 3,007,631.187 |    3.663 | +/-330,607.852 |      -5.49% |            inconclusive/noisy |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 2,852,658.903 | 2,933,316.257 | 388,908.521 | 13.63% | 2,245,433.896 | 3,263,133.541 |    2.854 | +/-325,187.325 |      20.63% |            inconclusive/noisy |
|                                     `[10] main = e014845 = feat: improve benchmarking` | 8 | 2,122,486.780 | 2,084,414.733 | 253,651.185 | 11.95% | 1,784,980.929 | 2,454,698.237 |    3.817 | +/-212,091.395 |     -10.24% |            inconclusive/noisy |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 2,345,466.532 | 2,016,259.577 | 535,622.459 | 22.84% | 1,873,668.115 | 3,020,235.464 |    3.558 | +/-447,862.738 |      -0.81% |            inconclusive/noisy |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 2,881,885.203 | 2,952,180.188 | 356,737.287 | 12.38% | 2,324,451.806 | 3,252,863.455 |    2.816 | +/-298,287.227 |      21.87% |            inconclusive/noisy |
|                                     `[13] main = e014845 = feat: improve benchmarking` | 8 | 2,083,806.394 | 1,976,042.388 | 328,357.724 | 15.76% | 1,834,535.703 | 2,856,319.319 |    3.906 | +/-274,557.549 |     -11.88% |            inconclusive/noisy |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 2,116,242.149 | 2,023,274.750 | 417,884.544 | 19.75% | 1,824,945.106 | 3,129,120.906 |    3.877 | +/-349,415.736 |     -10.51% |            inconclusive/noisy |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 2,814,179.219 | 3,061,401.085 | 462,921.328 | 16.45% | 2,162,232.815 | 3,222,868.054 |    2.918 | +/-387,073.413 |      19.01% |    relevant-improvement/noisy |
|                                     `[16] main = e014845 = feat: improve benchmarking` | 8 | 2,337,139.289 | 2,113,964.927 | 422,350.520 | 18.07% | 1,917,716.812 | 2,876,558.497 |    3.517 | +/-353,149.979 |      -1.17% |            inconclusive/noisy |

### paired analysis

|                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |            95% CI | Positive / negative / zero |               Effect |
|---------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|------------------:|---------------------------:|---------------------:|
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |         -12.96% |           -13.38% |          14.29 pp | [-24.91%, -1.01%] |                  3 / 5 / 0 |         inconclusive |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          32.86% |            23.89% |          19.86 pp |  [16.26%, 49.47%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[04] main = e014845 = feat: improve benchmarking` |     8 |           7.68% |            11.30% |          28.14 pp | [-15.85%, 31.21%] |                  5 / 3 / 0 |         inconclusive |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |         -13.87% |           -12.28% |          13.63 pp | [-25.27%, -2.47%] |                  1 / 7 / 0 |         inconclusive |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          27.71% |            18.39% |          20.92 pp |  [10.22%, 45.20%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[07] main = e014845 = feat: improve benchmarking` |     8 |           1.62% |            -2.42% |          20.87 pp | [-15.83%, 19.07%] |                  4 / 4 / 0 |         inconclusive |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |          -1.81% |           -11.16% |          30.74 pp | [-27.51%, 23.89%] |                  3 / 5 / 0 |         inconclusive |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          23.36% |            25.22% |          24.77 pp |   [2.64%, 44.07%] |                  7 / 1 / 0 |         inconclusive |
|                                     `[10] main = e014845 = feat: improve benchmarking` |     8 |          -8.76% |            -7.73% |          14.73 pp |  [-21.07%, 3.56%] |                  2 / 6 / 0 |         inconclusive |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           0.50% |             0.59% |          23.20 pp | [-18.90%, 19.89%] |                  4 / 4 / 0 |         inconclusive |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          24.70% |            19.08% |          25.54 pp |   [3.34%, 46.05%] |                  6 / 2 / 0 |         inconclusive |
|                                     `[13] main = e014845 = feat: improve benchmarking` |     8 |         -10.82% |            -7.35% |          13.24 pp |  [-21.90%, 0.25%] |                  2 / 6 / 0 |         inconclusive |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |          -9.89% |            -6.99% |          13.14 pp |  [-20.88%, 1.10%] |                  2 / 6 / 0 |         inconclusive |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          19.40% |            16.01% |          12.87 pp |   [8.64%, 30.16%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[16] main = e014845 = feat: improve benchmarking` |     8 |           0.27% |            -1.12% |          20.02 pp | [-16.47%, 17.01%] |                  4 / 4 / 0 |         inconclusive |

```mermaid
xychart-beta
    title "not-calibrated_single-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [2863741.121, 2811697.787, 2114528.689, 2631420.543, 2506063.656, 1968766.795, 2009032.459, 2012397.222]
    line "B [02] be283564823909b462f192175d870f5d8b95afd1" [2015740.718, 1988126.264, 2005074.995, 2027224.253, 1964941.61, 2051792.474, 2022193.728, 2013848.379]
    line "C [03] HEAD" [3248158.233, 3294188.627, 3262965.977, 3163352.811, 3197118.629, 2279222.214, 3119169.468, 3203654.473]
    line "D [04] main" [1997639.938, 2007160.847, 2798643.218, 2909587.232, 2807386.247, 2883896.248, 2557459.318, 1842684.496]
    line "E [05] be283564823909b462f192175d870f5d8b95afd1" [2029901.309, 1920570.486, 2028870.935, 2017926.808, 1992192.151, 1962429.58, 2022069.831, 1960041.756]
    line "F [06] HEAD" [3295482.927, 3234636.095, 2265147.074, 3120002.998, 3197442.046, 3253795.522, 2374803.478, 3115203.051]
    line "G [07] main" [2880674.262, 2843977.577, 1999635.067, 2180766.695, 1884278.807, 2524860.486, 2733108.255, 1897349.322]
    line "H [08] be283564823909b462f192175d870f5d8b95afd1" [1995838.178, 2011393.488, 2044609.86, 2036987.414, 2029695.511, 3007631.187, 2717591.339, 2035800.156]
    line "I [09] HEAD" [2245433.896, 3172414.712, 3218017.422, 2795042.308, 3263133.541, 2636251.182, 3071590.206, 2419387.959]
    line "J [10] main" [2168016.686, 2333759.05, 2454698.237, 1863919.002, 2398325.753, 1975381.804, 1784980.929, 2000812.78]
    line "K [11] be283564823909b462f192175d870f5d8b95afd1" [3020235.464, 1989627.624, 2988673.748, 1873668.115, 2959182.99, 1962210.427, 1927242.361, 2042891.529]
    line "L [12] HEAD" [2696856.537, 3252863.455, 3205964.376, 3014229.878, 2324451.806, 2890130.497, 2460268.66, 3210316.416]
    line "A [13] main" [2004179.315, 2856319.319, 1947905.46, 1928402.606, 2041863.459, 1834535.703, 1888962.532, 2168282.756]
    line "B [14] be283564823909b462f192175d870f5d8b95afd1" [3129120.906, 2048157.298, 2012682.668, 1916983.037, 2065072.18, 1899109.161, 1824945.106, 2033866.832]
    line "C [15] HEAD" [3222868.054, 3188452.573, 2258297.521, 3161409.184, 3175790.567, 2162232.815, 2382990.05, 2961392.986]
    line "D [16] main" [2030625.9, 2876558.497, 1997964.075, 2836939.189, 2127313.094, 2100616.759, 1917716.812, 2809379.986]
```

## parallel-create

Scenario: [parallel-create.properties](../../../../../benchmark-commits/scenarios/parallel-create.properties)

|                                                                                 Commit | n |    Mean ops/s |        Median |     StdDev |    CV |           Min |           Max | Mean sec |        95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------------------------------------------:|--:|--------------:|--------------:|-----------:|------:|--------------:|--------------:|---------:|--------------:|------------:|------------------------------:|
|                                     `[01] main = e014845 = feat: improve benchmarking` | 8 | 1,202,131.900 | 1,203,997.896 | 26,637.937 | 2.22% | 1,145,846.862 | 1,240,711.164 |   13.316 | +/-22,273.411 |       0.00% |               baseline/usable |
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,251,757.629 | 1,268,271.350 | 54,180.835 | 4.33% | 1,166,946.256 | 1,303,748.552 |   12.804 | +/-45,303.509 |       4.13% |            inconclusive/noisy |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 1,295,250.158 | 1,296,687.542 | 29,207.799 | 2.25% | 1,248,310.071 | 1,332,697.437 |   12.358 | +/-24,422.211 |       7.75% |   relevant-improvement/usable |
|                                     `[04] main = e014845 = feat: improve benchmarking` | 8 | 1,193,967.729 | 1,189,109.474 | 34,591.141 | 2.90% | 1,139,764.287 | 1,238,313.628 |   13.411 | +/-28,923.512 |      -0.68% |             equivalent/usable |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,252,633.491 | 1,262,393.669 | 30,349.329 | 2.42% | 1,192,193.854 | 1,289,300.197 |   12.780 | +/-25,376.706 |       4.20% |           inconclusive/usable |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 1,312,672.310 | 1,331,896.400 | 36,235.588 | 2.76% | 1,248,844.302 | 1,345,244.102 |   12.197 | +/-30,298.523 |       9.20% |   relevant-improvement/usable |
|                                     `[07] main = e014845 = feat: improve benchmarking` | 8 | 1,212,211.510 | 1,218,804.256 | 47,013.173 | 3.88% | 1,114,207.494 | 1,272,356.395 |   13.217 | +/-39,310.242 |       0.84% |              equivalent/noisy |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,231,762.328 | 1,262,018.165 | 62,333.229 | 5.06% | 1,108,687.443 | 1,275,676.437 |   13.021 | +/-52,120.165 |       2.46% |            inconclusive/noisy |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 1,312,707.238 | 1,324,392.241 | 34,746.526 | 2.65% | 1,258,085.183 | 1,345,933.922 |   12.196 | +/-29,053.438 |       9.20% |   relevant-improvement/usable |
|                                     `[10] main = e014845 = feat: improve benchmarking` | 8 | 1,186,262.075 | 1,194,971.469 | 37,583.018 | 3.17% | 1,108,264.027 | 1,224,489.427 |   13.500 | +/-31,425.182 |      -1.32% |              equivalent/noisy |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,246,716.054 | 1,245,920.518 | 27,921.879 | 2.24% | 1,212,646.316 | 1,283,565.591 |   12.839 | +/-23,346.985 |       3.71% |           inconclusive/usable |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 1,304,134.370 | 1,319,268.676 | 53,617.831 | 4.11% | 1,179,504.986 | 1,354,441.938 |   12.288 | +/-44,832.751 |       8.49% |    relevant-improvement/noisy |
|                                     `[13] main = e014845 = feat: improve benchmarking` | 8 | 1,195,269.835 | 1,211,787.953 | 47,709.728 | 3.99% | 1,083,638.145 | 1,236,529.260 |   13.406 | +/-39,892.669 |      -0.57% |              equivalent/noisy |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 1,252,973.469 | 1,259,733.634 | 24,712.671 | 1.97% | 1,207,658.265 | 1,278,194.698 |   12.774 | +/-20,663.593 |       4.23% |           inconclusive/usable |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 1,315,615.565 | 1,313,139.507 | 13,981.278 | 1.06% | 1,299,308.008 | 1,340,760.914 |   12.163 | +/-11,690.498 |       9.44% |   relevant-improvement/usable |
|                                     `[16] main = e014845 = feat: improve benchmarking` | 8 | 1,208,742.995 | 1,198,246.418 | 29,467.983 | 2.44% | 1,177,423.877 | 1,263,792.758 |   13.244 | +/-24,639.765 |       0.55% |             equivalent/usable |

### paired analysis

|                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |               Effect |
|---------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|---------------------:|
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           4.11% |             4.69% |           3.41 pp |  [1.26%, 6.96%] |                  7 / 1 / 0 |         inconclusive |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           7.76% |             7.31% |           1.86 pp |  [6.20%, 9.32%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[04] main = e014845 = feat: improve benchmarking` |     8 |          -0.68% |            -1.09% |           2.00 pp | [-2.35%, 1.00%] |                  2 / 6 / 0 |           equivalent |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           4.21% |             4.13% |           1.74 pp |  [2.76%, 5.66%] |                  8 / 0 / 0 |         inconclusive |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.20% |             9.42% |           2.33 pp | [7.26%, 11.15%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[07] main = e014845 = feat: improve benchmarking` |     8 |           0.83% |             0.45% |           2.81 pp | [-1.52%, 3.17%] |                  5 / 3 / 0 |           equivalent |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           2.46% |             3.89% |           4.48 pp | [-1.29%, 6.21%] |                  7 / 1 / 0 |         inconclusive |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.20% |             9.65% |           2.00 pp | [7.53%, 10.88%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[10] main = e014845 = feat: improve benchmarking` |     8 |          -1.33% |            -1.87% |           1.97 pp | [-2.97%, 0.32%] |                  2 / 6 / 0 |           equivalent |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           3.74% |             4.08% |           2.70 pp |  [1.48%, 5.99%] |                  7 / 1 / 0 |         inconclusive |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           8.46% |             8.87% |           2.99 pp | [5.96%, 10.96%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[13] main = e014845 = feat: improve benchmarking` |     8 |          -0.59% |             0.08% |           2.78 pp | [-2.91%, 1.73%] |                  5 / 3 / 0 |           equivalent |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           4.25% |             4.95% |           1.87 pp |  [2.69%, 5.81%] |                  8 / 0 / 0 |         inconclusive |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.48% |             8.75% |           2.20 pp | [7.64%, 11.31%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[16] main = e014845 = feat: improve benchmarking` |     8 |           0.59% |            -0.21% |           3.10 pp | [-2.01%, 3.18%] |                  4 / 4 / 0 |           equivalent |

```mermaid
xychart-beta
    title "parallel-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [1201890.204, 1145846.862, 1206105.587, 1212778.143, 1213882.832, 1195927.663, 1199912.745, 1240711.164]
    line "B [02] be283564823909b462f192175d870f5d8b95afd1" [1248175.518, 1172834.895, 1166946.256, 1288398.814, 1303748.552, 1253459.676, 1283083.023, 1297414.3]
    line "C [03] HEAD" [1283446.784, 1248310.071, 1265052.394, 1300248.985, 1293126.099, 1312370.812, 1326748.68, 1332697.437]
    line "D [04] main" [1169260.097, 1139764.287, 1184471.168, 1217755.073, 1193747.779, 1238313.628, 1172633.971, 1235795.83]
    line "E [05] be283564823909b462f192175d870f5d8b95afd1" [1229036.356, 1192193.854, 1244979.939, 1264014.903, 1272477.237, 1260772.434, 1289300.197, 1268293.006]
    line "F [06] HEAD" [1287518.697, 1248844.302, 1277305.509, 1337513.151, 1333466.624, 1341159.918, 1345244.102, 1330326.175]
    line "G [07] main" [1184022.545, 1114207.494, 1240362.932, 1215633.804, 1221974.707, 1272356.395, 1213386.738, 1235747.468]
    line "H [08] be283564823909b462f192175d870f5d8b95afd1" [1108687.443, 1158049.998, 1275676.437, 1259557.314, 1261605.589, 1264540.807, 1263550.294, 1262430.741]
    line "I [09] HEAD" [1263063.7, 1258085.183, 1345933.922, 1334771.572, 1341998.258, 1308043.233, 1314012.909, 1335749.125]
    line "J [10] main" [1185954.404, 1108264.027, 1216594.695, 1183547.795, 1206939.073, 1160318.646, 1224489.427, 1203988.534]
    line "K [11] be283564823909b462f192175d870f5d8b95afd1" [1238840.294, 1212646.316, 1283565.591, 1253000.741, 1272759.181, 1218689.255, 1273316.555, 1220910.501]
    line "L [12] HEAD" [1293233.336, 1179504.986, 1330374.282, 1354441.938, 1304853.045, 1332130.02, 1321617.601, 1316919.75]
    line "A [13] main" [1210441.074, 1083638.145, 1181372.703, 1213134.832, 1215363.166, 1219161.751, 1236529.26, 1202517.75]
    line "B [14] be283564823909b462f192175d870f5d8b95afd1" [1228812.649, 1207658.265, 1244472.394, 1268537.264, 1278194.698, 1276645.211, 1263943.05, 1255524.218]
    line "C [15] HEAD" [1301600.339, 1309324.501, 1299308.008, 1307556.481, 1325697.064, 1323722.698, 1316954.513, 1340760.914]
    line "D [16] main" [1185188.583, 1177423.877, 1197894.437, 1198598.398, 1216961.872, 1263792.758, 1238967.431, 1191116.602]
```

## parallel-update

Scenario: [parallel-update.properties](../../../../../benchmark-commits/scenarios/parallel-atomic-update.properties)

|                                                                                 Commit | n |     Mean ops/s |         Median |      StdDev |    CV |            Min |            Max | Mean sec |         95% CI | vs baseline | Signal (effect/repeatability) |
|---------------------------------------------------------------------------------------:|--:|---------------:|---------------:|------------:|------:|---------------:|---------------:|---------:|---------------:|------------:|------------------------------:|
|                                     `[01] main = e014845 = feat: improve benchmarking` | 8 | 10,865,054.816 | 10,969,003.041 | 325,017.460 | 2.99% | 10,366,607.964 | 11,242,261.065 |    2.948 | +/-271,764.574 |       0.00% |               baseline/usable |
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 11,066,072.399 | 11,063,509.383 |  85,686.574 | 0.77% | 10,935,360.503 | 11,205,470.507 |    2.892 |  +/-71,647.152 |       1.85% |        equivalent/very-stable |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 11,836,058.270 | 12,052,908.948 | 544,731.125 | 4.60% | 11,114,081.041 | 12,515,251.986 |    2.709 | +/-455,478.983 |       8.94% |            inconclusive/noisy |
|                                     `[04] main = e014845 = feat: improve benchmarking` | 8 | 10,693,221.534 | 10,688,318.960 | 173,733.235 | 1.62% | 10,436,183.213 | 10,959,277.926 |    2.993 | +/-145,267.700 |      -1.58% |             equivalent/usable |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 10,835,061.216 | 10,894,711.332 | 176,381.720 | 1.63% | 10,513,082.792 | 10,981,179.357 |    2.954 | +/-147,482.240 |      -0.28% |             equivalent/usable |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 11,929,355.677 | 12,070,439.363 | 628,338.055 | 5.27% | 10,996,617.990 | 12,734,500.859 |    2.689 | +/-525,387.233 |       9.80% |            inconclusive/noisy |
|                                     `[07] main = e014845 = feat: improve benchmarking` | 8 | 10,883,639.439 | 10,821,860.176 | 298,688.347 | 2.74% | 10,572,147.443 | 11,562,082.929 |    2.942 | +/-249,749.387 |       0.17% |             equivalent/usable |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 10,944,969.207 | 10,935,317.390 | 152,278.728 | 1.39% | 10,726,912.943 | 11,199,406.764 |    2.924 | +/-127,328.432 |       0.74% |             equivalent/usable |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 12,051,062.783 | 12,313,120.785 | 569,975.000 | 4.73% | 11,288,060.470 | 12,586,587.363 |    2.661 | +/-476,586.745 |      10.92% |    relevant-improvement/noisy |
|                                     `[10] main = e014845 = feat: improve benchmarking` | 8 | 10,851,577.860 | 10,806,069.224 | 204,048.549 | 1.88% | 10,571,820.518 | 11,217,795.462 |    2.950 | +/-170,615.963 |      -0.12% |             equivalent/usable |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 10,983,122.873 | 11,059,540.686 | 209,075.641 | 1.90% | 10,645,335.189 | 11,169,834.967 |    2.915 | +/-174,819.385 |       1.09% |             equivalent/usable |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 11,939,142.388 | 12,115,175.969 | 522,386.950 | 4.38% | 11,088,979.356 | 12,418,451.035 |    2.685 | +/-436,795.817 |       9.89% |    relevant-improvement/noisy |
|                                     `[13] main = e014845 = feat: improve benchmarking` | 8 | 10,824,277.942 | 10,954,135.991 | 269,815.076 | 2.49% | 10,329,489.074 | 11,089,531.960 |    2.958 | +/-225,606.893 |      -0.38% |             equivalent/usable |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 8 | 11,193,417.539 | 11,013,083.459 | 479,187.485 | 4.28% | 10,766,865.265 | 12,010,199.211 |    2.863 | +/-400,674.422 |       3.02% |            inconclusive/noisy |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 8 | 11,480,296.196 | 11,404,811.474 | 385,777.680 | 3.36% | 10,967,412.869 | 12,240,128.212 |    2.790 | +/-322,569.461 |       5.66% |            inconclusive/noisy |
|                                     `[16] main = e014845 = feat: improve benchmarking` | 8 | 10,719,035.125 | 10,743,447.358 | 117,372.524 | 1.09% | 10,500,593.484 | 10,849,007.748 |    2.986 |  +/-98,141.478 |      -1.34% |             equivalent/usable |

### paired analysis

|                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |          95% CI | Positive / negative / zero |               Effect |
|---------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|----------------:|---------------------------:|---------------------:|
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           1.93% |             0.13% |           3.16 pp | [-0.71%, 4.57%] |                  4 / 4 / 0 |           equivalent |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.01% |             9.70% |           5.72 pp | [4.23%, 13.79%] |                  8 / 0 / 0 |         inconclusive |
|                                     `[04] main = e014845 = feat: improve benchmarking` |     8 |          -1.50% |            -1.50% |           3.60 pp | [-4.51%, 1.52%] |                  3 / 5 / 0 |           equivalent |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |          -0.21% |            -0.50% |           2.91 pp | [-2.64%, 2.22%] |                  3 / 5 / 0 |           equivalent |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.91% |            10.90% |           7.19 pp | [3.91%, 15.92%] |                  7 / 1 / 0 |         inconclusive |
|                                     `[07] main = e014845 = feat: improve benchmarking` |     8 |           0.29% |            -0.48% |           5.11 pp | [-3.98%, 4.56%] |                  4 / 4 / 0 |           equivalent |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           0.82% |            -0.04% |           3.54 pp | [-2.14%, 3.78%] |                  4 / 4 / 0 |           equivalent |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |          11.03% |            11.21% |           6.69 pp | [5.43%, 16.62%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[10] main = e014845 = feat: improve benchmarking` |     8 |          -0.04% |            -0.16% |           3.74 pp | [-3.16%, 3.08%] |                  4 / 4 / 0 |           equivalent |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           1.13% |             0.54% |           2.24 pp | [-0.74%, 3.01%] |                  4 / 4 / 0 |           equivalent |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           9.95% |             9.33% |           5.40 pp | [5.44%, 14.46%] |                  8 / 0 / 0 | relevant-improvement |
|                                     `[13] main = e014845 = feat: improve benchmarking` |     8 |          -0.27% |            -0.06% |           4.70 pp | [-4.20%, 3.67%] |                  4 / 4 / 0 |           equivalent |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |     8 |           3.12% |             1.18% |           5.80 pp | [-1.73%, 7.97%] |                  5 / 3 / 0 |         inconclusive |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |     8 |           5.69% |             4.72% |           2.87 pp |  [3.29%, 8.09%] |                  8 / 0 / 0 |         inconclusive |
|                                     `[16] main = e014845 = feat: improve benchmarking` |     8 |          -1.25% |            -1.82% |           3.61 pp | [-4.27%, 1.76%] |                  3 / 5 / 0 |           equivalent |

```mermaid
xychart-beta
    title "parallel-update measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8"]
    
    line "A [01] main" [10607655.223, 10528580.123, 10878097.356, 11242261.065, 11153859.435, 11083468.632, 10366607.964, 11059908.726]
    line "B [02] be283564823909b462f192175d870f5d8b95afd1" [11205470.507, 11072583.135, 10935360.503, 11142441.49, 11104774.064, 11054435.63, 11019667.769, 10993846.092]
    line "C [03] HEAD" [12045458.96, 12106445.01, 12515251.986, 11312697.488, 12334483.755, 12060358.935, 11114081.041, 11199688.985]
    line "D [04] main" [10571997.6, 10959277.926, 10880909.974, 10436183.213, 10704975.496, 10671662.424, 10556109.018, 10764656.622]
    line "E [05] be283564823909b462f192175d870f5d8b95afd1" [10981179.357, 10837768.295, 10876392.518, 10616425.142, 10967347.844, 10975263.638, 10513082.792, 10913030.145]
    line "F [06] HEAD" [12482679.794, 11338947.577, 12734500.859, 10996617.99, 11359733.069, 12381487.401, 11965675.11, 12175203.615]
    line "G [07] main" [10788351.362, 10670537.938, 10883559.686, 10801489.782, 10842230.569, 10572147.443, 11562082.929, 10948715.805]
    line "H [08] be283564823909b462f192175d870f5d8b95afd1" [10806682.731, 11199406.764, 10948972.417, 11089136.144, 10726912.943, 11001698.082, 10921662.363, 10865282.215]
    line "I [09] HEAD" [12556481.112, 11427947.381, 11288060.47, 11410313.704, 12512870.661, 12302025.332, 12586587.363, 12324216.238]
    line "J [10] main" [10669100.641, 10971012.049, 10781680.6, 10776079.793, 11217795.462, 10830457.847, 10994675.969, 10571820.518]
    line "K [11] be283564823909b462f192175d870f5d8b95afd1" [11141096.133, 10645335.189, 11169834.967, 11039015.991, 11102884.571, 11080065.38, 10661513.602, 11025237.147]
    line "L [12] HEAD" [11466800.924, 11088979.356, 12418451.035, 11527214.334, 12332357.022, 11897994.916, 12411227.238, 12370114.278]
    line "A [13] main" [10999150.453, 11002974.039, 11089531.96, 11009877.959, 10548106.303, 10329489.074, 10909121.529, 10705972.216]
    line "B [14] be283564823909b462f192175d870f5d8b95afd1" [10767762.316, 11450440.133, 10969927.008, 12010199.211, 11056239.91, 10797879.985, 11728026.48, 10766865.265]
    line "C [15] HEAD" [11554249.893, 10967412.869, 11402326.128, 11761311.533, 12240128.212, 11298712.501, 11210931.611, 11407296.82]
    line "D [16] main" [10849007.748, 10794340.329, 10735724.933, 10500593.484, 10607445.303, 10825947.387, 10688052.034, 10751169.782]
```

## single-create

Scenario: [single-create.properties](../../../../../benchmark-commits/scenarios/single-create.properties)

|                                                                                 Commit |  n |  Mean ops/s |      Median |     StdDev |    CV |         Min |         Max | Mean sec |       95% CI | vs baseline |    Signal (effect/repeatability) |
|---------------------------------------------------------------------------------------:|---:|------------:|------------:|-----------:|------:|------------:|------------:|---------:|-------------:|------------:|---------------------------------:|
|                                     `[01] main = e014845 = feat: improve benchmarking` | 12 | 399,418.455 | 402,669.198 |  7,483.879 | 1.87% | 379,509.985 | 404,903.500 |   15.027 | +/-4,755.062 |       0.00% |                  baseline/usable |
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 407,627.817 | 409,862.757 |  7,318.656 | 1.80% | 388,237.805 | 415,658.769 |   14.724 | +/-4,650.084 |       2.06% |                equivalent/usable |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 452,222.003 | 452,715.487 |  4,317.207 | 0.95% | 444,349.518 | 459,334.064 |   13.269 | +/-2,743.041 |      13.22% | relevant-improvement/very-stable |
|                                     `[04] main = e014845 = feat: improve benchmarking` | 12 | 401,412.951 | 400,982.224 |  3,647.438 | 0.91% | 396,120.773 | 408,566.551 |   14.948 | +/-2,317.487 |       0.50% |           equivalent/very-stable |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 411,322.772 | 412,069.680 |  4,038.927 | 0.98% | 402,919.901 | 415,244.727 |   14.588 | +/-2,566.229 |       2.98% |           equivalent/very-stable |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 455,979.308 | 456,697.665 |  4,116.875 | 0.90% | 450,417.153 | 462,992.632 |   13.159 | +/-2,615.755 |      14.16% | relevant-improvement/very-stable |
|                                     `[07] main = e014845 = feat: improve benchmarking` | 12 | 401,698.683 | 403,351.715 |  5,636.840 | 1.40% | 386,443.045 | 406,869.879 |   14.939 | +/-3,581.502 |       0.57% |                equivalent/usable |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 412,503.642 | 410,591.787 |  4,434.127 | 1.07% | 407,477.849 | 419,626.963 |   14.547 | +/-2,817.329 |       3.28% |                equivalent/usable |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 450,617.568 | 451,576.792 |  4,769.075 | 1.06% | 436,556.334 | 455,109.093 |   13.316 | +/-3,030.146 |      12.82% |      relevant-improvement/usable |
|                                     `[10] main = e014845 = feat: improve benchmarking` | 12 | 399,811.534 | 401,124.099 |  5,127.587 | 1.28% | 388,199.923 | 406,486.569 |   15.009 | +/-3,257.935 |       0.10% |                equivalent/usable |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 407,594.729 | 411,845.646 | 10,742.472 | 2.64% | 380,065.549 | 417,772.636 |   14.730 | +/-6,825.487 |       2.05% |                equivalent/usable |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 449,890.311 | 454,155.232 | 10,648.358 | 2.37% | 424,068.922 | 459,766.338 |   13.344 | +/-6,765.690 |      12.64% |      relevant-improvement/usable |
|                                     `[13] main = e014845 = feat: improve benchmarking` | 12 | 401,023.230 | 402,607.533 |  4,708.200 | 1.17% | 388,098.318 | 405,036.548 |   14.964 | +/-2,991.468 |       0.40% |                equivalent/usable |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` | 12 | 411,488.205 | 412,730.242 |  5,536.240 | 1.35% | 399,531.549 | 417,890.104 |   14.584 | +/-3,517.583 |       3.02% |                equivalent/usable |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` | 12 | 453,638.526 | 454,296.401 |  3,067.143 | 0.68% | 449,177.679 | 457,380.566 |   13.227 | +/-1,948.783 |      13.57% | relevant-improvement/very-stable |
|                                     `[16] main = e014845 = feat: improve benchmarking` | 12 | 402,443.130 | 403,021.440 |  2,808.384 | 0.70% | 397,459.581 | 406,625.854 |   14.910 | +/-1,784.374 |       0.76% |           equivalent/very-stable |

### paired analysis

|                                                                  Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev |           95% CI | Positive / negative / zero |               Effect |
|---------------------------------------------------------------------------------------:|------:|----------------:|------------------:|------------------:|-----------------:|---------------------------:|---------------------:|
| `[02] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           2.08% |             2.23% |           2.44 pp |   [0.53%, 3.64%] |                 11 / 1 / 0 |           equivalent |
|         `[03] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |          13.26% |            12.64% |           2.52 pp | [11.66%, 14.86%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[04] main = e014845 = feat: improve benchmarking` |    12 |           0.54% |            -0.23% |           2.34 pp |  [-0.95%, 2.02%] |                  6 / 6 / 0 |           equivalent |
| `[05] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.02% |             2.48% |           2.61 pp |   [1.37%, 4.68%] |                 11 / 1 / 0 |           equivalent |
|         `[06] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |          14.19% |            13.62% |           2.10 pp | [12.86%, 15.53%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[07] main = e014845 = feat: improve benchmarking` |    12 |           0.60% |             0.57% |           2.09 pp |  [-0.73%, 1.92%] |                  8 / 4 / 0 |           equivalent |
| `[08] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.31% |             2.76% |           2.35 pp |   [1.82%, 4.81%] |                 12 / 0 / 0 |           equivalent |
|         `[09] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |          12.86% |            11.98% |           2.61 pp | [11.20%, 14.52%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[10] main = e014845 = feat: improve benchmarking` |    12 |           0.13% |            -0.67% |           2.36 pp |  [-1.37%, 1.63%] |                  5 / 7 / 0 |           equivalent |
| `[11] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           2.08% |             2.28% |           3.28 pp |   [0.00%, 4.16%] |                  9 / 3 / 0 |           equivalent |
|         `[12] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |          12.69% |            12.89% |           3.86 pp | [10.24%, 15.14%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[13] main = e014845 = feat: improve benchmarking` |    12 |           0.43% |            -0.01% |           2.10 pp |  [-0.90%, 1.76%] |                  6 / 6 / 0 |           equivalent |
| `[14] be283564823909b462f192175d870f5d8b95afd1 = be28356 = feature: removed read hold` |    12 |           3.06% |             2.94% |           2.46 pp |   [1.49%, 4.62%] |                 11 / 1 / 0 |           equivalent |
|         `[15] HEAD = 0c6a037 = fix: szenario benchmark must have own target per clone` |    12 |          13.61% |            12.96% |           2.24 pp | [12.19%, 15.04%] |                 12 / 0 / 0 | relevant-improvement |
|                                     `[16] main = e014845 = feat: improve benchmarking` |    12 |           0.79% |             0.18% |           2.24 pp |  [-0.63%, 2.22%] |                  8 / 4 / 0 |           equivalent |

```mermaid
xychart-beta
    title "single-create measured throughput"
    x-axis "round" ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"]
    
    line "A [01] main" [391418.573, 402779.606, 404264.876, 404903.5, 404213.603, 397013.716, 397019.464, 401586.311, 379509.985, 402558.79, 402867.69, 404885.344]
    line "B [02] be283564823909b462f192175d870f5d8b95afd1" [409865.616, 415658.769, 409859.898, 406856.807, 413072.252, 410181.607, 413007.535, 407008.507, 400812.067, 388237.805, 412002.093, 404970.847]
    line "C [03] HEAD" [453040.423, 444349.518, 456320.826, 446329.695, 459334.064, 454835.333, 455856.363, 451391.782, 451906.063, 447868.993, 452640.469, 452790.504]
    line "D [04] main" [408566.551, 400253.617, 398409.031, 399767.33, 406001.674, 401309.999, 404159.513, 396763.523, 400654.448, 403191.511, 396120.773, 401757.44]
    line "E [05] be283564823909b462f192175d870f5d8b95afd1" [415233.276, 411983.244, 415244.727, 402919.901, 409166.371, 409237.162, 413981.254, 412156.116, 415103.45, 405168.002, 411393.46, 414286.301]
    line "F [06] HEAD" [450417.153, 456688.149, 462992.632, 459650.423, 452724.576, 461209.463, 450644.393, 456707.181, 454366.854, 457888.097, 451678.099, 456784.675]
    line "G [07] main" [398350.947, 406759.458, 402672.516, 400643.281, 404030.914, 404906.287, 400234.15, 386443.045, 399107.2, 406869.879, 404114.696, 406251.828]
    line "H [08] be283564823909b462f192175d870f5d8b95afd1" [419246.134, 412728.273, 417400.364, 410320.774, 407889.208, 409119.363, 416120.967, 408930.238, 410356.697, 407477.849, 419626.963, 410826.877]
    line "I [09] HEAD" [455109.093, 454120.893, 451951.642, 449562.47, 451258.196, 449755.305, 436556.334, 452535.238, 453715.633, 451553.906, 449692.428, 451599.677]
    line "J [10] main" [401609.926, 406486.569, 395901.556, 400921.033, 398511.919, 395160.855, 388199.923, 405870.47, 402852.291, 403422.57, 397474.129, 401327.165]
    line "K [11] be283564823909b462f192175d870f5d8b95afd1" [413695.158, 417772.636, 411111.153, 403863.319, 414589.513, 414107.577, 380065.549, 393727.328, 409383.959, 412580.138, 406958.129, 413282.289]
    line "L [12] HEAD" [449735.82, 457103.026, 454600.575, 453709.889, 458112.849, 459766.338, 439721.439, 441378.736, 458876.182, 444962.13, 456647.83, 424068.922]
    line "A [13] main" [404543.607, 402542.977, 398753.995, 402672.089, 403652.303, 401688.457, 402974.789, 388098.318, 397238.32, 400535.454, 404541.905, 405036.548]
    line "B [14] be283564823909b462f192175d870f5d8b95afd1" [414970.547, 415329.536, 417592.568, 415782.255, 405279.021, 407963.974, 412129.855, 417890.104, 410397.629, 407660.791, 413330.629, 399531.549]
    line "C [15] HEAD" [457010.114, 456655.904, 454981.603, 455696.132, 450034.648, 452743.566, 455978.665, 457380.566, 450423.026, 449969.206, 449177.679, 453611.198]
    line "D [16] main" [406625.854, 403425.79, 397459.581, 405729.605, 401952.783, 403061.556, 403121.542, 399039.828, 402470.552, 402981.323, 404779.988, 398669.16]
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
