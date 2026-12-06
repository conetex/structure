# Phase 0 metrics

## single-create-like

threads=1 keyRange=48000000 prefilled=false operations=2000000 finalSize=1958871 elapsed=4.62s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 2000000 / 1958871 / 41129 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0000 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0000 (Anker 1/2/3/4/keiner: 0/0/0/0/0) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 0 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 0 / 0 / 0 / 0 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0000 / 0.0000 (U-Anteil n/a) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 0 / 0 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 1958870 / 0 / 0 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0000 / 0.0000 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 13837410 / 5148077 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 1958871 / 1958871 |
| M4 davon P/C-Markierung (Knoten / nötig) | 5458248 / 1822710 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 6420291 / 1366496 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8568 |
| M5 Iterationen pro Repair-Aufruf | 6.8896 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 3.0858 (44.8% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.8% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.8% / 82.2% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1776 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 1678304 / 5477055 / 1678304 / 2729124 |
| M5 markiert: Rotation / Höhe / Abstieg | 911355 / 1817769 / 0 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 1380185 / 0 / 1348937 / 2 / 0 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 0/1/739767/304336/163565/164652/145470/160513 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4652 (456214 / 455141) |
| M7 Abstiege / Relation-Retries im Repair | 0 / 0 |
| Leck-Auslöser L1 / L2 / L3 | 0 / 0 / 0 |

## parallel-create-like

threads=16 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837447 elapsed=2.53s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 4000000 / 3837447 / 162553 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0018 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0545 (Anker 1/2/3/4/keiner: 180/21/2/8/7) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 10 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 46 / 4 / 5 / 12 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0058 / 0.0465 (U-Anteil 89.0%) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 44 / 3 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 3837462 / 5 / 6 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0016 / 0.0000 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 27115109 / 10089950 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 3837463 / 3837447 |
| M4 davon P/C-Markierung (Knoten / nötig) | 10695652 / 3573920 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 12581994 / 2678583 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8570 |
| M5 Iterationen pro Repair-Aufruf | 7.0587 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 3.2552 (46.1% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.7% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.7% / 82.3% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1774 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 3288655 / 11288467 / 3288647 / 5347826 |
| M5 markiert: Rotation / Höhe / Abstieg | 1786960 / 3560863 / 3 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 2705228 / 0 / 2642576 / 19 / 3 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 0/1/1450295/597008/319492/322918/161908/437034 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4657 (895337 / 891623) |
| M7 Abstiege / Relation-Retries im Repair | 3 / 21 |
| Leck-Auslöser L1 / L2 / L3 | 4 / 3 / 0 |

## parallel-create-24t

threads=24 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837336 elapsed=2.52s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 4000000 / 3837336 / 162664 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0038 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0348 (Anker 1/2/3/4/keiner: 91/22/10/1/15) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 32 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 36 / 11 / 3 / 23 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0043 / 0.0293 (U-Anteil 87.3%) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 54 / 3 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 3837353 / 7 / 2 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0008 / 0.0002 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 27117751 / 10089425 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 3837357 / 3837336 |
| M4 davon P/C-Markierung (Knoten / nötig) | 10696492 / 3573918 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 12583902 / 2678171 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8569 |
| M5 Iterationen pro Repair-Aufruf | 7.0676 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 3.2637 (46.2% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.8% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.8% / 82.2% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1775 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 3288262 / 11315562 / 3288246 / 5348246 |
| M5 markiert: Rotation / Höhe / Abstieg | 1786959 / 3561284 / 3 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 2704592 / 0 / 2643607 / 44 / 3 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 1/2/1449475/596794/319830/323099/162480/436591 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4657 (895747 / 891212) |
| M7 Abstiege / Relation-Retries im Repair | 3 / 53 |
| Leck-Auslöser L1 / L2 / L3 | 10 / 3 / 0 |

## parallel-create-64t

threads=64 keyRange=48000000 prefilled=false operations=4000000 finalSize=3837180 elapsed=2.40s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 4000000 / 3837180 / 162820 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0048 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0858 (Anker 1/2/3/4/keiner: 235/45/37/7/19) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 57 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 117 / 27 / 4 / 11 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0123 / 0.0720 (U-Anteil 85.5%) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 89 / 1 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 3837217 / 19 / 5 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0018 / 0.0003 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 27118494 / 10091460 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 3837218 / 3837180 |
| M4 davon P/C-Markierung (Knoten / nötig) | 10697724 / 3574812 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 12583552 / 2679468 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8573 |
| M5 Iterationen pro Repair-Aufruf | 7.0599 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 3.2566 (46.1% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.7% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.7% / 82.3% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1774 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 3289704 / 11296745 / 3289685 / 5348862 |
| M5 markiert: Rotation / Höhe / Abstieg | 1787406 / 3561452 / 4 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 2706030 / 0 / 2642793 / 35 / 4 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 1/1/1450859/597248/319836/322598/161910/437251 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4658 (895344 / 892062) |
| M7 Abstiege / Relation-Retries im Repair | 4 / 43 |
| Leck-Auslöser L1 / L2 / L3 | 10 / 4 / 0 |

## parallel-create-slow-factory-2us

threads=16 keyRange=48000000 prefilled=false operations=1000000 finalSize=989457 elapsed=0.93s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 1000000 / 989457 / 10543 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0200 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.3130 (Anker 1/2/3/4/keiner: 237/35/14/7/20) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 69 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 44 / 20 / 6 / 25 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0280 / 0.2790 (U-Anteil 90.9%) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 85 / 3 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 989489 / 20 / 3 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0054 / 0.0005 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 6988247 / 2599650 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 989492 / 989457 |
| M4 davon P/C-Markierung (Knoten / nötig) | 2756616 / 920704 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 3242139 / 689489 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8567 |
| M5 Iterationen pro Repair-Aufruf | 6.7100 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 2.9063 (43.3% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.8% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.8% / 82.2% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1777 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 847655 / 2614131 / 847638 / 1378308 |
| M5 markiert: Rotation / Höhe / Abstieg | 460352 / 917952 / 4 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 697043 / 0 / 681236 / 25 / 4 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 0/2/373400/153876/82578/83443/116236/38121 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4653 (231215 / 229137) |
| M7 Abstiege / Relation-Retries im Repair | 4 / 33 |
| Leck-Auslöser L1 / L2 / L3 | 11 / 4 / 0 |

## high-contention-create

threads=16 keyRange=400000 prefilled=false operations=4000000 finalSize=399984 elapsed=0.80s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 4000000 / 399984 / 3600016 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0040 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0495 (Anker 1/2/3/4/keiner: 119/31/22/10/16) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 76 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 29 / 31 / 5 / 28 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0043 / 0.0448 (U-Anteil 91.3%) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 75 / 1 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 400000 / 4 / 1 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0017 / 0.0004 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 2823942 / 1050969 / 62.8% |
| M4 davon Publikation (Locks / nötig) | 400002 / 399984 |
| M4 davon P/C-Markierung (Knoten / nötig) | 1114060 / 372402 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 1309880 / 278583 |
| M5 Repair-Aufrufe pro publiziertem Knoten | 0.8571 |
| M5 Iterationen pro Repair-Aufruf | 6.4623 |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | 2.6607 (41.2% aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | 17.7% |
| M5 Aufrufe endend an der Wurzel / durch Stopp | 17.7% / 82.3% |
| M5 Iterationen auf Wurzelebene pro Aufruf | 0.1769 |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 342831 / 972773 / 342812 / 557030 |
| M5 markiert: Rotation / Höhe / Abstieg | 186201 / 370825 / 4 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 282175 / 0 / 274830 / 21 / 4 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 0/2/151512/62409/33095/33750/60130/1930 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | 0.4655 (93819 / 92382) |
| M7 Abstiege / Relation-Retries im Repair | 4 / 52 |
| Leck-Auslöser L1 / L2 / L3 | 7 / 4 / 0 |

## parallel-replace-like

threads=16 keyRange=200000 prefilled=true operations=4000000 finalSize=200000 elapsed=0.55s (instrumented)

| Kennzahl | Wert |
|---|---|
| Inserts / publiziert / Wert-Ops | 4000000 / 0 / 4000000 |
| M1 Root-Neustarts pro 1000 Inserts | 0.0000 |
| M2 Recovery-Suchen pro 1000 Inserts | 0.0000 (Anker 1/2/3/4/keiner: 0/0/0/0/0) |
| Anker verworfen: ungerade bei unveränderter Generation (unter T4 gültig) | 0 |
| Anker verworfen: Generation geändert / Parent ungerade / sonst / null-RootSentinel | 0 / 0 / 0 / 0 |
| M3 Parent-/Kanten-Retries pro 1000 Inserts (N relevant / U irrelevant) | 0.0000 / 0.0000 (U-Anteil n/a) |
| M3 current-Version-Retries (selber Knoten / Recovery) | 0 / 0 |
| M3 Publikation: Versuche / Version-Fail selber Knoten / Version-Fail Recovery / Kante belegt | 0 / 0 / 0 / 0 |
| W Spins pro Insert (Knoten / Root) | 0.0000 / 0.0000 |
| M4 Knoten-Bumps gesamt / nötig / Lock-only-Anteil | 0 / 0 / n/a |
| M4 davon Publikation (Locks / nötig) | 0 / 0 |
| M4 davon P/C-Markierung (Knoten / nötig) | 0 / 0 |
| M4 davon Kind-/Enkel-Write-Locks (Locks / nötig) | 0 / 0 |
| M5 Repair-Aufrufe pro publiziertem Knoten | n/a |
| M5 Iterationen pro Repair-Aufruf | n/a |
| M5 Iterationen nach erstem konsistentem Fast Path pro Aufruf (Einsparpotential O3) | n/a (n/a aller Iterationen) |
| M5 Aufrufe mit konsistentem Fast Path | n/a |
| M5 Aufrufe endend an der Wurzel / durch Stopp | n/a / n/a |
| M5 Iterationen auf Wurzelebene pro Aufruf | n/a |
| M5 Iterationsarten: Fast Blatt / Fast konsistent / Fast Höhe geändert / markiert | 0 / 0 / 0 / 0 |
| M5 markiert: Rotation / Höhe / Abstieg | 0 / 0 / 0 |
| M5 Fortsetzung markiert: Stopp / Retry / Live-Parent / Parent / Abstieg | 0 / 0 / 0 / 0 / 0 |
| M5 Histogramm Iterationen/Aufruf 1/2/3/4/5/6-10/11-20/21+ | 0/0/0/0/0/0/0/0 |
| M6 Rotationen pro publiziertem Knoten (einfach / doppelt) | n/a (0 / 0) |
| M7 Abstiege / Relation-Retries im Repair | 0 / 0 |
| Leck-Auslöser L1 / L2 / L3 | 0 / 0 / 0 |

