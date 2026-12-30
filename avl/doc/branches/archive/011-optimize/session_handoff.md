# HANDOFF: Branch `011-optimize` (Insert/Repair-Optimierung)

> Einstieg für eine neue Sitzung. **Diese Datei ist die verbindliche Arbeitsanweisung.**
> Hintergrund nur bei Bedarf: [`optimize.md`](optimize.md) (Plan), [`optimize-docu.md`](optimize-docu.md)
> (Ist-Analyse), [`phase0-baseline.md`](phase0-baseline.md) (Messung).
> `AvlTree2mfr2.java` (~2000 Zeilen) und `AvlTreeConcurrentInsertRotationInterleavingTest.java` (~4500 Zeilen) nie
> komplett lesen, sondern per `grep` bzw. `view_range`.

## 1. Arbeitsregeln (Vorgaben des Nutzers)

- **Pausen:** Nach jedem abgeschlossenen Schritt anhalten, kurz berichten und mit `ask_user` fragen, wie es weitergeht.
- **Keine neuen `import`-Anweisungen.** Bei Bedarf voll qualifizierte Namen verwenden.
- **Tests:** mit genau diesen beiden Klassen. Das Komma muss in PowerShell in Anführungszeichen stehen:
  ```powershell
  mvn "-Dtest=AvlTreeConcurrentInsertRotationInterleavingTest,AvlTreeConcurrencyInsertTest" test *> $env:TEMP\avl-tests.log
  Select-String -Path $env:TEMP\avl-tests.log -Pattern "Tests run:|FAIL|ERROR\]|BUILD" | Select-Object -Last 12
  ```
    - Dauer ≈ 3–4 min. Als **ein** synchroner Aufruf mit `initial_wait` 600 starten, nicht pollen.
    - Neue Tests sind erwünscht.
- **Benchmark:** nach jedem Commit mit Codeänderung mit `../../../../benchmark-commits` (Abschnitt 6).
- **Commits:**
    - Immer mit expliziten Pfaden: `git commit -m "…" -- <dateien>`.
    - Nie `git add -A` oder `git commit -a`: Im Index liegen fremde Änderungen (`skills/*.zip`), und
      `../010-get-synchronized-again` ist untracked.
    - Trailer: `Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>`.
- **Nicht improvisieren:** Bricht ein Test aus einem anderen als dem in Abschnitt 4 beschriebenen Grund, oder ist eine
  Designfrage offen: anhalten, berichten, fragen. Nie eine Schutzbedingung entfernen, nur damit ein Test grün wird.

## 2. Stand

| Commit    | Inhalt                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
|-----------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `86032bb` | Ausgangsstand vor der Optimierung                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| `ea2a3a1` | Plan und Ist-Analyse                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| `6d41390` | Phase 0: Messung (`phase0-baseline.md`)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| `4782200` | **O1:** Lecks L1 und L2 geschlossen (verhaltensneutral); 47/47 Tests grün; Benchmark (Lauf `20261201-213556`, Baseline `6d41390`, je 2 Einträge): `single-create` +0,2 % / +1,7 % (equivalent/usable), `parallel-create` +0,4 % (equivalent), +2,3 % (inkonklusiv/noisy; Kontrolleintrag `6d41390` gegen sich selbst +1,5 %). Keine Verschlechterung durch O1                                                                                                                                                                                                                                        |
| `b423e79` | Doku: dieses HANDOFF, O2/O3 in `optimize.md`, `repair-convergence.md`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| `c4e88bb` | **O3:** früher Repair-Abbruch (Variante A); 51/51 Tests grün (4 neue), `AvlTreeConcurrencyInsertTest` 2× grün. Benchmark gegen `4782200`: `single-create` +22,8 % (CI 21,9–23,8 %), `parallel-create` +28,2 % (CI 25,7–30,6 %), `parallel-atomic-update` +3,9 % und `parallel-replace` +3,7 % (inkonklusiv/verrauscht)                                                                                                                                                                                                                                                                               |
| `cbd5462` | Doku: O3-Benchmark nachgetragen                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| `ba6896d` | **V1:** Publikation unter versionsstiller Ownership, Markierung nur um das Zeigerschreiben; 51/51 Tests grün, Multi3 100× grün. Benchmark (Lauf `20261201-144527`, Baseline `0479b74`, Duplikate): `single-create` +0,1 % / −2,1 %, `parallel-create` −1,1 % / −0,3 %, alle „equivalent“ (erwartet: kein Durchsatzeffekt, Nutzen liegt bei Wartezeit und Benutzercode außerhalb des Schreibfensters). V1-Tests aus `optimize.md` Abschnitt 5 noch offen                                                                                                                                              |
| `d806fa0` | **V2:** Repair-Lock-Set versionsstill (`lockStructureStable`), Markierung nur um die Rotationen (H, bei Doppelrotation zusätzlich Pivot); P und C weiter vorab markiert (V3). 51/51 Tests grün, Multi3 100× grün. Benchmark (Lauf `20261201-171218`, Baseline `ba6896d`): `single-create` +0,5 % / +0,9 % (equivalent), `parallel-create` −1,3 % / −2,5 % (inkonklusiv/verrauscht), keine belegte Verschlechterung                                                                                                                                                                                   |
| `a13c4ad` | **V3:** P und C erst in den Rotationszweigen markiert; Höhenkorrektur und Abstieg markieren nicht mehr. 51/51 Tests grün, Multi3 100× grün. Benchmark (Lauf `20261201-201045`, Baseline `d806fa0`): `parallel-create` +0,4 % / +0,2 % (equivalent), `single-create` +5,2 % / +3,4 % (inkonklusiv/verrauscht; 11/1 positive Paare im ersten Eintrag). Keine Verschlechterung                                                                                                                                                                                                                          |
| `cd9c465` | Test: `AvlTreeConcurrencyInsertWithRotationStressTest` nutzt `setConservativeRepair(true)` (heilt absichtlich kaputte Bäume; behebt „AVL repair did not converge“ nach O3)                                                                                                                                                                                                                                                                                                                                                                                                                           |
| `e53aabc` | Test: `valueFactoryDoesNotBlockTraversalThroughTarget` (V1); schlägt gegen `0479b74` mit Timeout fehl                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| `8c9e255` | **V5:** Invariante I2 (ungerade Version genau beim Schreiben von Kindzeigern) als Javadoc an `structureVersion` und den vier `rotate*Locked`; `Node.isStructureMarkedByCurrentThread()`; `TestNode`/`TestRootSentinel` prüfen vor jeder Rotation die Markierung von P, C, H (und Pivot). 52/52 Tests grün, Stress-Test 3/3 grün. Auch `publishChildLocked` wird geprüft (`675a9d1`). Multi3 100× grün auf `675a9d1`; volle Suite `mvn test` grün (vom Nutzer gelaufen). Klassen-Javadoc enthielt kein „write-locked“; Kommentar und Exception-Text auf „structure-owned“/„structure lock“ umgestellt |
| `0479b74` | **O2b:** Publikations-Repair startet am gesperrten Parent statt am Blatt; 51/51 Tests grün ohne Testanpassung. Benchmark (Lauf `20261201-131824`, Baseline `4782200`, nicht `c4e88bb`): `single-create` +32,8 % (noisy, CV 5,8 %; O3 allein: +22,8 %, anderer Lauf), `parallel-create` +29,3 % (noisy), `parallel-atomic-update` −1,9 % und `parallel-replace` +0,2 % (inkonklusiv). Kein belegter Zusatznutzen gegenüber O3 (Läufe nicht direkt vergleichbar)                                                                                                                                       |

- **Analyse-Branch** `analysis/010b-phase0-metrics` (`496e80d`): Zähler-Instrumentierung und
  `AvlTreePhase0MetricsAnalyse`. **Nicht mergen.**
- **Phase 0 (pro publiziertem Knoten):**
    - ≈ 6 Repair-Iterationen.
    - 17,8 % der Repairs laufen nach einem konsistenten Knoten bis zur Wurzel; das sind ≈ 46 % aller Iterationen.
    - Seed-Iteration (am neuen Blatt) ≈ 14 %.
    - 0,465 Rotationen.
    - Insert-Retries vernachlässigbar (≤ 0,0003 pro Insert).
    - 62,8 % der Version-Bumps sind Lock-only.
- **Entscheidungen des Nutzers:**
    - Repair-Pfad (Phase 3+4) vor Versionshygiene (Phase 1).
    - Range-Traversierung (Phase 2) und Option B zurückgestellt.
    - **Kein Pflichten-Stack**, stattdessen lokale Flags (Variante A, Abschnitt 4).

## 3. Was O1 (`4782200`) geändert hat

- **L1** (`insertOptimistically`): Repair startet, sobald sich nach der Publikation die Höhe des Ziels ändert
  (`max(h(left), h(right)) + 1 != height`). Vorher galt das nur beim ersten Kind; beim zweiten Kind wurde die Höhe lokal
  korrigiert, ohne den Parent zu informieren.
- **L2** (`rebalanceWithLockedChildren`): `current.height` wird nur noch geschrieben, wenn keine Rotation nötig ist.
  Beim Abstieg zu einem ungültigen Rotationsinput bleibt die Höhe absichtlich veraltet; der spätere Besuch von `current`
  gibt die Änderung dann weiter.
- **Test-Support** (`InstrumentedAvlTreeSupport.TestNode.rebalanceRepairWithWriteLocks`): Im `skipRepair`-Modus wird
  beim zweiten Kind die Zielhöhe weiterhin neu berechnet (altes Verhalten für Stress- und Analyse-Tests).

## 4. Nächster Schritt: Phase 4 / O3 – früher Repair-Abbruch (Variante A)

### Ziel

Ein Repair endet am ersten Knoten, dessen Höhe sich durch die weitergereichte Änderung nicht ändert (klassischer
AVL-Satz), statt bis zur Wurzel zu laufen. Erwartung laut Phase 0: ≈ 46 % weniger Repair-Iterationen.

### Regel

Vier lokale Variablen in `rebalanceRepairWithWriteLocksImpl` – keine neue Datenstruktur:

| Variable    | Bedeutung                                                                                                                             |
|-------------|---------------------------------------------------------------------------------------------------------------------------------------|
| `earlyExit` | `earlyRepairExitAllowed()`: neuer `protected`-Hook in `Node`, in Produktion `true`                                                    |
| `changed`   | Der Lauf hat bereits eine Höhe geschrieben oder rotiert.                                                                              |
| `ascended`  | Die vorige Iteration ist zu ihrem Parent aufgestiegen (`next == parent` jener Iteration).                                             |
| `deferred`  | Der Lauf hat eine Pflicht zurückgestellt: Abstieg zu ungültigem Rotationsinput, oder Rotation mit anschließendem Retry von `current`. |

- **Fast-Path-Stopp:** Die Iteration meldet „konsistent und unverändert“ (gespeicherte == berechnete Höhe, balanciert,
  nichts geschrieben) **und** es gilt `earlyExit && changed && ascended && !deferred`.
- **Bei `deferred`:** kein Fast-Path-Stopp, und ein Stopp des markierten Pfads wird zum Aufstieg zum Parent. Der Lauf
  geht dann bis über die Wurzel, wie heute.
- **Bei `!earlyExit`:** exakt das heutige Verhalten.

### Warum genau diese Bedingungen – nicht vereinfachen

| Bedingung                          | verhindert (Leck)                                                                                                                                                                                                                                             |
|------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `ascended`                         | Stopp an einem Knoten, der nicht Parent der zuletzt geänderten Position ist. Fälle: Retry von C nach Höhenkorrektur (P bliebe ungeprüft); Fortsetzung zum neuen lokalen Root L nach Rotation (L5: der Kindzeiger von P hat sich geändert, P bliebe ungeprüft) |
| `deferred` nach Abstieg            | **L4:** Nach dem Abstieg zum Pivot prüft der Stopp nur dessen Parent H, nicht das zurückgestellte C.                                                                                                                                                          |
| `deferred` nach Rotation + Retry C | **L3:** C hängt nach der Rotation unter L; der spätere Stopp prüft L, aber nicht P.                                                                                                                                                                           |
| `changed`                          | Seed-Iteration (das neue Blatt ist immer konsistent) und Tests, die einen Repair an einem unveränderten Knoten starten                                                                                                                                        |
| `earlyExit`                        | Tests mit absichtlich kaputten Startbäumen (siehe unten)                                                                                                                                                                                                      |

**Korrektheitsidee (Invariante I4):** Wer Höhe oder Kindzeiger eines Knotens X schreibt, muss den Parent von X unter
Lock prüfen oder dort weitermachen. Ein Lauf endet, sobald seine eigene Pflicht erledigt ist; fremde Pflichten tragen
die jeweiligen Läufe. O1 und die Flags oben schließen alle bekannten Stellen, an denen eine Pflicht verloren ging
(L1–L5).

### Umsetzung in `AvlTree2mfr2.java`

1. **Record erweitern:**
   ```java
   protected record LocalRepairResult<A extends Comparable<A>, B>(
           Node<A, B> nextToBalance, Node<A, B> previousParent,
           boolean localRebalanceExecuted,
           boolean consistentUnchanged, boolean obligationDeferred) {
   }
   ```
    - Alle `new LocalRepairResult<>(...)` anpassen; der Notfallzweig in `repairLocalIteration` bekommt
      `(null, null, false, false, false)`.
    - In `../../../../src/test` per grep prüfen, dass niemand den Record selbst konstruiert (erwartet: nur
      Accessor-Aufrufe).
2. **Fast Path** in `repairLocalIterationWithParentAndCurrentMonitors`:
   ```java
   boolean unchanged = computedCurrentHeight == current.height;
   if (!unchanged) {
       current.recalculateHeightLocked();
   }
   return new LocalRepairResult<>(parent, parent, false, unchanged, false);
   ```
   `previousParent` ist dort bisher `null`; der Hook liest es nur für markierte Iterationen.
3. **Markierter Pfad**, am Ende nach der Fortsetzungswahl:
   ```java
   boolean rotated = current.parent != parent;
   boolean obligationDeferred = invalidRotationInput != null
           || (rotated && nextRepairTarget == current);
   return new LocalRepairResult<>(nextRepairTarget, parent, true, false, obligationDeferred);
   ```
4. **Hook in `Node`:** `protected boolean earlyRepairExitAllowed() { return true; }`
5. **Schleife:**
   ```java
   public void rebalanceRepairWithWriteLocksImpl(Node<K, V> current) {
       boolean earlyExit = earlyRepairExitAllowed();
       boolean changed = false;
       boolean ascended = false;
       boolean deferred = false;
       int guard = 0;
       while (current != null && !current.isOverRoot()) {
           // guard unverändert
           Node<K, V> previousRepairTarget = current;
           LocalRepairResult<K, V> result = repairLocalIteration(current);
           Node<K, V> next = result.nextToBalance();
           if (earlyExit) {
               deferred |= result.obligationDeferred();
               if (deferred) {
                   if (next == null) {
                       next = result.previousParent();
                   }
               } else if (result.consistentUnchanged() && changed && ascended) {
                   next = null;
               }
           }
           changed |= !result.consistentUnchanged();
           ascended = next != null && next == result.previousParent();
           current = next;
           repairContinuationSelected(previousRepairTarget, current);
       }
   }
   ```
6. **Javadoc** von `rebalanceRepairWithWriteLocksImpl` und der Klasse anpassen: Lokale Konsistenz genügt nur zusammen
   mit den Laufbedingungen. Den Verweis auf KI003 beibehalten.

### Test-Support

- `InstrumentedAvlTreeSupport`: `private static volatile boolean conservativeRepair;` plus
  `public static void setConservativeRepair(boolean)`.
- `TestNode` und `TestRootSentinel` überschreiben `earlyRepairExitAllowed()` mit `return !conservativeRepair;`.
- `AvlTreeConcurrentInsertRotationInterleavingTest`: `setUp` und `tearDown` setzen `setConservativeRepair(false)`.

### Erwartete Testbrüche und ihre Behandlung

Einige Interleaving-Tests starten mit Bäumen, die schon **vor jeder Publikation** die AVL-Invariante verletzen
(gespeicherte Balance ±2), und erwarten, dass ein normaler Insert-Repair sie im Vorbeigehen heilt. In Produktion gibt es
solche Bäume nicht: keine Deletion, kein `skipRepair`.

Nach Analyse betroffen:

- `repairContinuesCorrectlyAfterForeignLeftRotationChangesAncestorPath` (Knoten 30: Balance −2)
- `repairContinuesCorrectlyAfterForeignRotationChangesAncestorPath` (Knoten 50: Balance +2)
- `secondInsertRepairsAndRotatesAbovePausedFirstInsert` (Knoten 50: Balance +2)

Nicht analysiert sind die Tests ab `currentStoredHeightDoesNotHideUnbalancedMovedOuterParentFromPausedRepair` (etwa
Zeile 3559 bis zum Ende).

**Regel:** Ein Test darf `InstrumentedAvlTreeSupport.setConservativeRepair(true);` (Kommentar: „pre-broken start tree,
relies on heal-on-pass“) nur bekommen, wenn sein Startbaum vor jeder Publikation einen Knoten mit gespeicherter Balance
|b| ≥ 2 enthält. Bricht ein anderer Test oder `AvlTreeConcurrencyInsertTest`, ist das ein echter Fehler: anhalten und
berichten.

Falls später `mvn test` (volle Suite) laufen soll: `AvlTreeConcurrencyInsertWithRotationStressTest` heilt absichtlich
kaputte Bäume. Dort im `runStressTest` analog `setConservativeRepair(true)` setzen und im `finally` zurücksetzen.

### Neue Tests in `AvlTreeConcurrentInsertRotationInterleavingTest`

- Notation: Schlüssel/gespeicherte Höhe; Knoten über den `TestNode`-Konstruktor bauen und `left`/`right` wie in den
  bestehenden Tests verdrahten.
- **Endprüfung** jeweils: `assertStoredHeightsMatchActualHeights`, `assertNoBalanceFactorTwo`,
  `assertParentLinks(map.getInternalRootForTest(), map.rootSentinel)`, `AvlTreeValidator.validateTree(map)`.

1. **`secondChildPublicationWithRaisedSiblingHeightStartsRepair`** (L1, einthreadig)
    - Baum: 50/3 [30/2 [20/2 [10/1], –], 70/2 [60/1, –]]. 30 ist veraltet, weil sein Kind 20 schon Höhe 2 hat – wie bei
      einem laufenden Repair.
    - Aktion: `map.insertIntoTree(40, "40")`.
    - Erwartung: Endprüfung grün. Vor O1 bliebe 50 auf Höhe 3, obwohl die tatsächliche Höhe 4 ist.
2. **`descentLeavesStaleCurrentHeightForRevisit`** (L2)
    - Baum: Wurzel 20/2 [–, 40/2 [30/1, 50/2 [–, 60/1]]]. 40 ist ein ungültiges schweres Kind: gespeichert 2, berechnet
      3.
    - Aktion: `InstrumentedAvlTreeSupport.TestMap.repairNodeForTest(<20>)`.
    - Erwartung: `LocalRebalanceCompletedTestHook` sieht bei `current == 20` und `nextToBalance == 40` (Abstieg) die
      Höhe von 20 unverändert = 2 (vor O1: 3). Danach Endprüfung grün.
3. **`repairStopsAtAbsorbingParentOfTarget`** (O3)
    - Gültiger Baum: 50/4 [30/3 [20/1, 40/2 [35/1, 45/1]], 70/2 [60/1, 80/1]].
    - `RepairContinuationSelectedTestHook` zeichnet die letzte Fortsetzung (`previousCurrent`, `nextCurrent`) auf und
      zählt Aufrufe mit `previousCurrent == <50>`.
    - Aktion: `map.insertIntoTree(10, "10")`.
    - Erwartung: letzte Fortsetzung 30 → `null`; null Iterationen an 50; Endprüfung grün. Vor O3 läuft der Repair über
      50 bis zur Wurzel.
4. **`sequentialInsertsUseAtMostOneRotationPerRepair`** (Plausibilitätstest, optional)
    - 1…2000 aufsteigend in eine `TestMap` einfügen; `RotationCompletedTestHook` zählt Rotationen pro `repairId` (z. B.
      `ConcurrentHashMap<Long, AtomicInteger>`).
    - Erwartung: Maximum ≤ 1; Endprüfung grün.

### Abnahme

1. Beide Testklassen grün, einschließlich der neuen Tests. `AvlTreeConcurrencyInsertTest` zweimal laufen lassen.
2. Optional, nur berichten:
   `mvn "-Dtest=AvlTreeRepairContinuationHookTest,AvlTreeLocalRebalanceHookTest,AvlTreeChildPublicationHookTest,AvlTreeRotationHookTest" test`.
3. Commit: `perf: stop repair at first unchanged ancestor`.
4. Benchmark gegen `4782200` (Abschnitt 6). Ergebnis in Abschnitt 2 nachtragen, dann anhalten und fragen.

## 5. Danach (jeweils mit Pause)

1. **O2b (optional):** Seed-Iteration sparen (≈ 14 % der Iterationen).
    - In `rebalanceRepairWithWriteLocks(current)`: Ist `current.parent` vom aktuellen Thread gesperrt (=
      Publikationspfad), dort starten statt am Blatt.
    - Sonst (Tests über `repairNodeForTest`) unverändert am übergebenen Knoten starten.
    - Hook-Tests erwarten eventuell die erste Fortsetzung Blatt → Ziel: Erwartungen anpassen oder O2b verwerfen.
2. **Phase 1 (V1–V3 aus `optimize.md`):** Version-Bumps nur bei echten Zeigeränderungen. Je Maßnahme ein Commit mit
   Benchmark.
3. **Phase 2 und Option B:** zurückgestellt; Phase 0 zeigt für die Benchmark-Lasten keinen Nutzen.

## 6. Benchmark

- **Empfehlung:** Der Nutzer startet den Lauf selbst in einem Terminal im Repo-Root (spart Credits).
- **Dauer:** ≈ 25 min mit zwei Einträgen, ≈ 50 min mit Duplikaten (Projektkonvention, Plausibilitätskontrolle).
  ```powershell
  .\benchmark-commits\run.ps1 `
      -Commits <baseline>,<kandidat>,<baseline>,<kandidat> `
      -Scenarios .\benchmark-commits\scenarios\single-create.properties,.\benchmark-commits\scenarios\parallel-create.properties
  ```
- **Ergebnis:** `benchmark-commits\target\<stamp>\summary.md` bzw. `summary.csv`.
    - Mindestrelevanter Effekt 5 %.
    - `single-create` ist für Repair-Änderungen aussagekräftiger.
    - `parallel-create` zeigt Regime-Wechsel (KI004) und taugt nur für große Effekte.
- **Wenn der Agent selbst startet:** `mode="async"`, nicht pollen, auf die Abschlussmeldung warten.
- **Erledigt:** O3 `c4e88bb` gegen `4782200`, O1 `4782200` gegen `6d41390` (siehe Abschnitt 2).
- **Offen:** nichts.

## 7. Empfohlene Einstellungen

- **Modell:** Claude Sonnet 5.5, Thinking Effort **Medium**, Kontext **328K** (Standard, mit Kompaktierung).
- **Nur bei echten Concurrency-Designfragen:** einzelne Nachrichten mit **High**. Nicht Extra High oder Max, nicht 1.1M.
- **Rein mechanische Schritte** (Benchmark auswerten, Doku nachtragen): Claude Haiku 5.5 genügt.

## 8. Initialer Prompt für die neue Sitzung

```text
Arbeite im Repo d:\github\com-conetex-datastructures auf Branch 011-optimize (Agent-Modus).
Lies zuerst nur doc\branches\011-optimize\HANDOFF.md – das ist die verbindliche Arbeitsanweisung.
Große Dateien (AvlTree2mfr2.java, AvlTreeConcurrentInsertRotationInterleavingTest.java) nur gezielt mit grep/view_range lesen.
Führe den nächsten offenen Schritt aus Abschnitt 4 aus (Phase 4 / O3) und halte dich an die Arbeitsregeln aus Abschnitt 1.
Bei offenen Designfragen oder unerwarteten Testbrüchen: nicht improvisieren, sondern anhalten, berichten und fragen.
Antworte knapp und auf Deutsch.
```
