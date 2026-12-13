# Phase 0 metrics

## single-create-like

threads=1 keyRange=48000000 prefilled=false operations=2000000 finalSize=1958871 elapsed=4.62s (instrumented)

| Metric                                                                                                    | Value                                         |
|-----------------------------------------------------------------------------------------------------------|-----------------------------------------------|
| Inserts / published / value operations                                                                    | 2000000 / 1958871 / 41129                     |
| M1 root restarts per 1,000 inserts                                                                        | 0.0000                                        |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0000 (anchors 1/2/3/4/none: 0/0/0/0/0)      |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 0                                             |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 0 / 0 / 0 / 0                                 |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0000 / 0.0000 (U share n/a)                 |
| M3 current-version retries (same node / recovery)                                                         | 0 / 0                                         |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 1958870 / 0 / 0 / 0                           |
| W spins per insert (node / root)                                                                          | 0.0000 / 0.0000                               |
| M4 total node bumps / required / lock-only share                                                          | 13837410 / 5148077 / 62.8%                    |
| M4 of which publication (locks / required)                                                                | 1958871 / 1958871                             |
| M4 of which P/C marking (nodes / required)                                                                | 5458248 / 1822710                             |
| M4 of which child/grandchild write locks (locks / required)                                               | 6420291 / 1366496                             |
| M5 repair calls per published node                                                                        | 0.8568                                        |
| M5 iterations per repair call                                                                             | 6.8896                                        |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 3.0858 (44.8% of all iterations)              |
| M5 calls with a consistent fast path                                                                      | 17.8%                                         |
| M5 calls ending at the root / by stopping                                                                 | 17.8% / 82.2%                                 |
| M5 iterations at root level per call                                                                      | 0.1776                                        |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 1678304 / 5477055 / 1678304 / 2729124         |
| M5 marked: rotation / height / descent                                                                    | 911355 / 1817769 / 0                          |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 1380185 / 0 / 1348937 / 2 / 0                 |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 0/1/739767/304336/163565/164652/145470/160513 |
| M6 rotations per published node (single / double)                                                         | 0.4652 (456214 / 455141)                      |
| M7 descents / relationship retries during repair                                                          | 0 / 0                                         |
| leak triggers L1 / L2 / L3                                                                                | 0 / 0 / 0                                     |

## parallel-create-like

threads=16 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837447 elapsed=2.53s (instrumented)

| Metric                                                                                                    | Value                                          |
|-----------------------------------------------------------------------------------------------------------|------------------------------------------------|
| Inserts / published / value operations                                                                    | 4000000 / 3837447 / 162553                     |
| M1 root restarts per 1,000 inserts                                                                        | 0.0018                                         |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0545 (anchors 1/2/3/4/none: 180/21/2/8/7)    |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 10                                             |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 46 / 4 / 5 / 12                                |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0058 / 0.0465 (U share 89.0%)                |
| M3 current-version retries (same node / recovery)                                                         | 44 / 3                                         |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 3837462 / 5 / 6 / 0                            |
| W spins per insert (node / root)                                                                          | 0.0016 / 0.0000                                |
| M4 total node bumps / required / lock-only share                                                          | 27115109 / 10089950 / 62.8%                    |
| M4 of which publication (locks / required)                                                                | 3837463 / 3837447                              |
| M4 of which P/C marking (nodes / required)                                                                | 10695652 / 3573920                             |
| M4 of which child/grandchild write locks (locks / required)                                               | 12581994 / 2678583                             |
| M5 repair calls per published node                                                                        | 0.8570                                         |
| M5 iterations per repair call                                                                             | 7.0587                                         |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 3.2552 (46.1% of all iterations)               |
| M5 calls with a consistent fast path                                                                      | 17.7%                                          |
| M5 calls ending at the root / by stopping                                                                 | 17.7% / 82.3%                                  |
| M5 iterations at root level per call                                                                      | 0.1774                                         |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 3288655 / 11288467 / 3288647 / 5347826         |
| M5 marked: rotation / height / descent                                                                    | 1786960 / 3560863 / 3                          |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 2705228 / 0 / 2642576 / 19 / 3                 |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 0/1/1450295/597008/319492/322918/161908/437034 |
| M6 rotations per published node (single / double)                                                         | 0.4657 (895337 / 891623)                       |
| M7 descents / relationship retries during repair                                                          | 3 / 21                                         |
| leak triggers L1 / L2 / L3                                                                                | 4 / 3 / 0                                      |

## parallel-create-24t

threads=24 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837336 elapsed=2.52s (instrumented)

| Metric                                                                                                    | Value                                          |
|-----------------------------------------------------------------------------------------------------------|------------------------------------------------|
| Inserts / published / value operations                                                                    | 4000000 / 3837336 / 162664                     |
| M1 root restarts per 1,000 inserts                                                                        | 0.0038                                         |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0348 (anchors 1/2/3/4/none: 91/22/10/1/15)   |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 32                                             |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 36 / 11 / 3 / 23                               |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0043 / 0.0293 (U share 87.3%)                |
| M3 current-version retries (same node / recovery)                                                         | 54 / 3                                         |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 3837353 / 7 / 2 / 0                            |
| W spins per insert (node / root)                                                                          | 0.0008 / 0.0002                                |
| M4 total node bumps / required / lock-only share                                                          | 27117751 / 10089425 / 62.8%                    |
| M4 of which publication (locks / required)                                                                | 3837357 / 3837336                              |
| M4 of which P/C marking (nodes / required)                                                                | 10696492 / 3573918                             |
| M4 of which child/grandchild write locks (locks / required)                                               | 12583902 / 2678171                             |
| M5 repair calls per published node                                                                        | 0.8569                                         |
| M5 iterations per repair call                                                                             | 7.0676                                         |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 3.2637 (46.2% of all iterations)               |
| M5 calls with a consistent fast path                                                                      | 17.8%                                          |
| M5 calls ending at the root / by stopping                                                                 | 17.8% / 82.2%                                  |
| M5 iterations at root level per call                                                                      | 0.1775                                         |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 3288262 / 11315562 / 3288246 / 5348246         |
| M5 marked: rotation / height / descent                                                                    | 1786959 / 3561284 / 3                          |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 2704592 / 0 / 2643607 / 44 / 3                 |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 1/2/1449475/596794/319830/323099/162480/436591 |
| M6 rotations per published node (single / double)                                                         | 0.4657 (895747 / 891212)                       |
| M7 descents / relationship retries during repair                                                          | 3 / 53                                         |
| leak triggers L1 / L2 / L3                                                                                | 10 / 3 / 0                                     |

## parallel-create-64t

threads=64 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837180 elapsed=2.40s (instrumented)

| Metric                                                                                                    | Value                                          |
|-----------------------------------------------------------------------------------------------------------|------------------------------------------------|
| Inserts / published / value operations                                                                    | 4000000 / 3837180 / 162820                     |
| M1 root restarts per 1,000 inserts                                                                        | 0.0048                                         |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0858 (anchors 1/2/3/4/none: 235/45/37/7/19)  |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 57                                             |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 117 / 27 / 4 / 11                              |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0123 / 0.0720 (U share 85.5%)                |
| M3 current-version retries (same node / recovery)                                                         | 89 / 1                                         |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 3837217 / 19 / 5 / 0                           |
| W spins per insert (node / root)                                                                          | 0.0018 / 0.0003                                |
| M4 total node bumps / required / lock-only share                                                          | 27118494 / 10091460 / 62.8%                    |
| M4 of which publication (locks / required)                                                                | 3837218 / 3837180                              |
| M4 of which P/C marking (nodes / required)                                                                | 10697724 / 3574812                             |
| M4 of which child/grandchild write locks (locks / required)                                               | 12583552 / 2679468                             |
| M5 repair calls per published node                                                                        | 0.8573                                         |
| M5 iterations per repair call                                                                             | 7.0599                                         |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 3.2566 (46.1% of all iterations)               |
| M5 calls with a consistent fast path                                                                      | 17.7%                                          |
| M5 calls ending at the root / by stopping                                                                 | 17.7% / 82.3%                                  |
| M5 iterations at root level per call                                                                      | 0.1774                                         |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 3289704 / 11296745 / 3289685 / 5348862         |
| M5 marked: rotation / height / descent                                                                    | 1787406 / 3561452 / 4                          |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 2706030 / 0 / 2642793 / 35 / 4                 |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 1/1/1450859/597248/319836/322598/161910/437251 |
| M6 rotations per published node (single / double)                                                         | 0.4658 (895344 / 892062)                       |
| M7 descents / relationship retries during repair                                                          | 4 / 43                                         |
| leak triggers L1 / L2 / L3                                                                                | 10 / 4 / 0                                     |

## parallel-create-slow-factory-2us

threads=16 keyRange=48000000 prefilled=false operations=1000000 finalSize=989457 elapsed=0.93s (instrumented)

| Metric                                                                                                    | Value                                         |
|-----------------------------------------------------------------------------------------------------------|-----------------------------------------------|
| Inserts / published / value operations                                                                    | 1000000 / 989457 / 10543                      |
| M1 root restarts per 1,000 inserts                                                                        | 0.0200                                        |
| M2 recovery searches per 1,000 inserts                                                                    | 0.3130 (anchors 1/2/3/4/none: 237/35/14/7/20) |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 69                                            |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 44 / 20 / 6 / 25                              |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0280 / 0.2790 (U share 90.9%)               |
| M3 current-version retries (same node / recovery)                                                         | 85 / 3                                        |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 989489 / 20 / 3 / 0                           |
| W spins per insert (node / root)                                                                          | 0.0054 / 0.0005                               |
| M4 total node bumps / required / lock-only share                                                          | 6988247 / 2599650 / 62.8%                     |
| M4 of which publication (locks / required)                                                                | 989492 / 989457                               |
| M4 of which P/C marking (nodes / required)                                                                | 2756616 / 920704                              |
| M4 of which child/grandchild write locks (locks / required)                                               | 3242139 / 689489                              |
| M5 repair calls per published node                                                                        | 0.8567                                        |
| M5 iterations per repair call                                                                             | 6.7100                                        |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 2.9063 (43.3% of all iterations)              |
| M5 calls with a consistent fast path                                                                      | 17.8%                                         |
| M5 calls ending at the root / by stopping                                                                 | 17.8% / 82.2%                                 |
| M5 iterations at root level per call                                                                      | 0.1777                                        |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 847655 / 2614131 / 847638 / 1378308           |
| M5 marked: rotation / height / descent                                                                    | 460352 / 917952 / 4                           |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 697043 / 0 / 681236 / 25 / 4                  |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 0/2/373400/153876/82578/83443/116236/38121    |
| M6 rotations per published node (single / double)                                                         | 0.4653 (231215 / 229137)                      |
| M7 descents / relationship retries during repair                                                          | 4 / 33                                        |
| leak triggers L1 / L2 / L3                                                                                | 11 / 4 / 0                                    |

## high-contention-create

threads=16 keyRange=400000 prefilled=false operations=4000000 finalSize=399984 elapsed=0.80s (instrumented)

| Metric                                                                                                    | Value                                          |
|-----------------------------------------------------------------------------------------------------------|------------------------------------------------|
| Inserts / published / value operations                                                                    | 4000000 / 399984 / 3600016                     |
| M1 root restarts per 1,000 inserts                                                                        | 0.0040                                         |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0495 (anchors 1/2/3/4/none: 119/31/22/10/16) |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 76                                             |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 29 / 31 / 5 / 28                               |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0043 / 0.0448 (U share 91.3%)                |
| M3 current-version retries (same node / recovery)                                                         | 75 / 1                                         |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 400000 / 4 / 1 / 0                             |
| W spins per insert (node / root)                                                                          | 0.0017 / 0.0004                                |
| M4 total node bumps / required / lock-only share                                                          | 2823942 / 1050969 / 62.8%                      |
| M4 of which publication (locks / required)                                                                | 400002 / 399984                                |
| M4 of which P/C marking (nodes / required)                                                                | 1114060 / 372402                               |
| M4 of which child/grandchild write locks (locks / required)                                               | 1309880 / 278583                               |
| M5 repair calls per published node                                                                        | 0.8571                                         |
| M5 iterations per repair call                                                                             | 6.4623                                         |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | 2.6607 (41.2% of all iterations)               |
| M5 calls with a consistent fast path                                                                      | 17.7%                                          |
| M5 calls ending at the root / by stopping                                                                 | 17.7% / 82.3%                                  |
| M5 iterations at root level per call                                                                      | 0.1769                                         |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 342831 / 972773 / 342812 / 557030              |
| M5 marked: rotation / height / descent                                                                    | 186201 / 370825 / 4                            |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 282175 / 0 / 274830 / 21 / 4                   |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 0/2/151512/62409/33095/33750/60130/1930        |
| M6 rotations per published node (single / double)                                                         | 0.4655 (93819 / 92382)                         |
| M7 descents / relationship retries during repair                                                          | 4 / 52                                         |
| leak triggers L1 / L2 / L3                                                                                | 7 / 4 / 0                                      |

## parallel-replace-like

threads=16 keyRange=200000 prefilled=true operations=4000000 finalSize=200000 elapsed=0.55s (instrumented)

| Metric                                                                                                    | Value                                    |
|-----------------------------------------------------------------------------------------------------------|------------------------------------------|
| Inserts / published / value operations                                                                    | 4000000 / 0 / 4000000                    |
| M1 root restarts per 1,000 inserts                                                                        | 0.0000                                   |
| M2 recovery searches per 1,000 inserts                                                                    | 0.0000 (anchors 1/2/3/4/none: 0/0/0/0/0) |
| Anchors discarded: odd with unchanged generation (valid under T4)                                         | 0                                        |
| Anchors discarded: generation changed / parent odd / other / null root sentinel                           | 0 / 0 / 0 / 0                            |
| M3 parent/edge retries per 1,000 inserts (N relevant / U irrelevant)                                      | 0.0000 / 0.0000 (U share n/a)            |
| M3 current-version retries (same node / recovery)                                                         | 0 / 0                                    |
| M3 Publication: attempts / version failure at same node / version failure during recovery / edge occupied | 0 / 0 / 0 / 0                            |
| W spins per insert (node / root)                                                                          | 0.0000 / 0.0000                          |
| M4 total node bumps / required / lock-only share                                                          | 0 / 0 / n/a                              |
| M4 of which publication (locks / required)                                                                | 0 / 0                                    |
| M4 of which P/C marking (nodes / required)                                                                | 0 / 0                                    |
| M4 of which child/grandchild write locks (locks / required)                                               | 0 / 0                                    |
| M5 repair calls per published node                                                                        | n/a                                      |
| M5 iterations per repair call                                                                             | n/a                                      |
| M5 iterations after first consistent fast path per call (O3 savings potential)                            | n/a (n/a of all iterations)              |
| M5 calls with a consistent fast path                                                                      | n/a                                      |
| M5 calls ending at the root / by stopping                                                                 | n/a / n/a                                |
| M5 iterations at root level per call                                                                      | n/a                                      |
| M5 iteration types: fast leaf / fast consistent / fast height changed / marked                            | 0 / 0 / 0 / 0                            |
| M5 marked: rotation / height / descent                                                                    | 0 / 0 / 0                                |
| M5 marked continuation: stop / retry / live parent / parent / descent                                     | 0 / 0 / 0 / 0 / 0                        |
| M5 iteration histogram/call 1/2/3/4/5/6-10/11-20/21+                                                      | 0/0/0/0/0/0/0/0                          |
| M6 rotations per published node (single / double)                                                         | n/a (0 / 0)                              |
| M7 descents / relationship retries during repair                                                          | 0 / 0                                    |
| leak triggers L1 / L2 / L3                                                                                | 0 / 0 / 0                                |

