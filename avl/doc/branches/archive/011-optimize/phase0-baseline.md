# Phase 0: Baseline-Messung (Retries, Versionen, Repair-Pfad)

> Plan: [`optimize.md`](optimize.md), Abschnitt 4 (Phase 0). Rohdaten: [`phase0-metrics-raw.md`](phase0-metrics-raw.md).

## Aufbau

- Gemessener Code: `ea2a3a1` (identisch zu `86032bb`), instrumentiert auf dem verwerfbaren Branch `analysis/010b-phase0-metrics` (Commit `496e80d`).
  - Zähler: statische `LongAdder` in `AvlTree2mfr2.Phase0` an jeder Retry-, Recovery-, Lock-, Markierungs-, Rotations- und Repair-Stelle.
  - Die Instrumentierung wird **nicht** gemergt.
- Treiber: `AvlTreePhase0MetricsAnalyse` (läuft nur explizit). Er nutzt das Lastmuster des Benchmark-Harness: `SplittableRandom(12345 + worker)`, `nextInt(keyRange)`, insert-or-replace, Produktions-`Map`.
- Nach jeder Last wird mit `AvlTreeValidator.validateTree` geprüft; alle Läufe waren gültig.
- Klassifikation eines Parent-/Kanten-Retries:
  - **N** (notwendig), wenn sich die `downRotationGeneration` des aktuellen Knotens seit dem Lesen der Kante geändert hat;
  - sonst **U** (überflüssig).
- Zwei Läufe; die Kennzahlen waren reproduzierbar. Die Tabelle zeigt Lauf 2, Retry-Werte als Spanne über beide Läufe.

## Ergebnisse

| Last | Root-Neustarts / 1000 Inserts | Recovery-Suchen / 1000 | Parent-/Kanten-Retries / 1000 (N / U) | Spins / Insert | Iter. / Repair | davon nach 1. konsistentem Knoten | Repairs bis Wurzel | Rotationen / Knoten | L1 / L2 / L3 |
|---|---|---|---|---|---|---|---|---|---|
| single-create-like (1 T, 2 M) | 0 | 0 | 0 / 0 | 0 | 6,89 | 3,09 (44,8 %) | 17,8 % | 0,465 | 0 / 0 / 0 |
| parallel-create-like (16 T, 4 M) | 0,0005–0,0018 | 0,041–0,055 | 0,006–0,009 / 0,031–0,047 | 0,0016 | 7,06 | 3,26 (46,1 %) | 17,7 % | 0,466 | 3–4 / 3–7 / 0 |
| 24 Threads | 0,0035–0,0038 | 0,035–0,054 | 0,004–0,007 / 0,029–0,046 | ≤ 0,0036 | 7,07 | 3,26 (46,2 %) | 17,8 % | 0,466 | 9–10 / 3 / 0 |
| 64 Threads | 0,0048 | 0,086 | 0,012 / 0,072 | 0,0018 | 7,06 | 3,26 (46,1 %) | 17,7 % | 0,466 | 10 / 4 / 0 |
| ValueFactory 2 µs (16 T, 1 M) | 0,020 | 0,313 | 0,028 / 0,279 | 0,0054 | 6,71 | 2,91 (43,3 %) | 17,8 % | 0,465 | 11 / 4 / 0 |
| high-contention-create (16 T, keyRange 400 k) | 0,0035–0,0040 | 0,048–0,050 | 0,004–0,005 / 0,042–0,045 | ≤ 0,0026 | 6,47 | 2,67 (41,2 %) | 17,7 % | 0,465 | 7 / 4–6 / 0 |
| parallel-replace-like (200 k vorbefüllt) | 0 | 0 | 0 / 0 | 0 | – | – | – | – | – |

Weitere, in allen Create-Lasten gleiche Werte:

- **Version-Bumps:** 62,8 % der Knoten-Bumps sind Lock-only. Pro publiziertem Knoten sind es etwa 7,1 Bumps, davon 2,6 nötig. Zusammensetzung:

  | Quelle | Anteil Lock-only |
  |---|---|
  | Publikation | ≈ 0 % |
  | P/C-Markierung | 67 % (reine Höhenkorrektur) |
  | Kind- und Enkel-Write-Locks | 79 % |

- **Repair:** 0,857 Aufrufe pro publiziertem Knoten (14 % zweite Kinder ohne Repair), also ≈ 6,0 Iterationen pro publiziertem Knoten. Davon:
  - 0,86 Seed-Iterationen;
  - ≈ 2,8 Iterationen nach dem ersten konsistenten Knoten.
- **Markierte Iterationen:** ⅓ Rotation, ⅔ reine Höhenkorrektur.
- **Selten:** Abstiege zu ungültigen Rotationsinputs (KI001) 3–7 pro 4 M Inserts; Relation-Retries im Repair 21–116 pro 4 M.

## Bewertung je Ziel

**Ziele 1, 3, 5 (Insert-Retries): Theorie bestätigt, Volumen vernachlässigbar.**

- 77–91 % der Parent-/Kanten-Retries sind überflüssig (U). Anker werden oft nur verworfen, weil sie gerade ungerade sind, obwohl ihre Generation unverändert ist.
- Absolut sind es aber höchstens 0,0003 Retries pro Insert, selbst bei 64 Threads oder einer 2-µs-Factory. Root-Neustarts treten höchstens 0,02-mal pro 1000 Inserts auf.
- Durchsatzgewinn aus T1–T4 ist für die Benchmark-Szenarien daher **nicht zu erwarten**. Der Nutzen läge in Vereinfachung und Robustheit.

**Ziel 2 (Strukturversion): Annahme bestätigt.**

- Knapp zwei Drittel aller Version-Bumps sind Lock-only.
- Weil kaum Retries entstehen, kosten sie vor allem zusätzliche Schreibzugriffe auf gelesene Knoten (Cache-Invalidierung). Effekt: vermutlich klein, aber billig zu beheben (V1–V3).

**Ziel 4 (Repair-Pfad): größter Hebel.**

- 17,8 % der Repairs erreichen einen konsistenten Knoten und laufen dann bis zur Wurzel. Diese Läufe machen **≈ 46 % aller Repair-Iterationen** aus; dazu kommt eine Seed-Iteration pro Repair (≈ 14 %).
- Early Exit plus Seed-Entfall (O2/O3) adressieren damit bis zu ≈ 60 % der Repair-Iterationen und den Hotspot an `rootSentinel` und Wurzel.
- Die Leck-Auslöser L1 und L2 treten real auf (3–11 pro 1–4 M Inserts); L3 wurde nicht beobachtet. Ein Early Exit ohne O1 würde also gelegentlich veraltete Höhen hinterlassen. Das passt zum seltenen, aber fatalen Fehlerbild von KI003.

**„Maximal eine Rotation pro Insert“: im Mittel bereits erfüllt.**

- 0,465 Rotationen pro publiziertem Knoten, single- wie multithreaded. Das entspricht dem bekannten Mittelwert sequentieller AVL-Einfügung.
- Nebenläufigkeit erzeugt keine messbare Zusatzrotation. Der Hauptvorteil von Option B (≤ 1 Rotation per Konstruktion) bringt hier also nichts Messbares.

## Konsequenz für die Reihenfolge (Vorschlag)

Die Entscheidungsregel aus Phase 0 greift: Iterationen pro Publikation ≈ 6 ≫ 3, und ein großer Anteil der Läufe geht bis zur Wurzel.

1. **Phase 3 + 4 vorziehen:** O1 (Lecks L1/L2 schließen, verhaltensneutral) → O2/O3/O4 (Seed entfernen, Early Exit, nach Rotation nur P prüfen). Zuvor über den Heil-Vertrag entscheiden (D1).
2. **Phase 1 (V1–V3) danach:** billige Versionshygiene, Effekt messen.
3. **Phase 2 (T1–T4):** zurückstellen. Für die gemessenen Lasten kein Durchsatzhebel; nur bei Bedarf zur Vereinfachung.
4. **Option B:** zurückstellen. Kein messbares Rotationsproblem; der Pfad-Vorteil ist mit Option A erreichbar.

## Benchmark

Auf `011-optimize` wurde in Phase 0 nur Dokumentation committet; der Produktionscode ist unverändert. Ein Benchmark-Vergleich ist daher erst ab der ersten Code-Phase sinnvoll. Der instrumentierte Analyse-Branch ist kein Kandidat; ein Benchmark würde dort nur den Zähler-Overhead messen.
