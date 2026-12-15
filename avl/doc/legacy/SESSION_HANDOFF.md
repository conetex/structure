# Session Handoff: Concurrent AVL Tree Refactoring

**Stand:** 2026-11-11  
**Branch:** `noReadLocksDrefactor-Correctness-repair-diagnostics`  
**Projekt:** `com-conetex-datastructures`  
**Primärdatei:** `../../src/main/java/org/conetex`  
**Aktueller Schwerpunkt:** Behebung von `KI-AVL-001`  
**Status:** `KI-AVL-001` ist deterministisch reproduzierbar; Regressionstest und Fix-Handoff sind vorbereitet, der Produktionsfix steht noch aus.

## 1. Aktueller Git-Stand

- Branch: `noReadLocksDrefactor-Correctness-repair-diagnostics`
- HEAD: `8f52862106b82f43f810d1bff6362687806fa866`
- Commit: `8f52862 Add disabled regression test for concurrent Right-Left rotation issue`
- Remote: `origin/noReadLocksDrefactor-Correctness-repair-diagnostics`
- Ahead/behind: `0 / 0`; der aktuelle HEAD ist gepusht.
- Vorgängercommit: `d8a32b8 Add bounded AVL repair diagnostics and interleaving tests`

Aktueller Dokumentationsstand vor dem nächsten Commit:

```text
A  KI-AVL-001-KNOWN_ISSUE_CONCURRENT_RIGHT_LEFT_ROTATION.md
M  SESSION_HANDOFF.md
```

`../branches/archive` ist bereits gestaged, aber noch nicht committed. `SESSION_HANDOFF.md` muss nach Übernahme dieser Aktualisierung ebenfalls gestaged werden.

Die bekannten unversionierten lokalen Artefakte dürfen weiterhin nicht mit `git add .` aufgenommen werden.

## 2. Erledigte Refactorings

### Historischer und unbenutzter Code

Entfernt beziehungsweise bereinigt wurden unter anderem:

- falsche historische Klassendokumentation
- alte Benchmark-Ausgaben in Kommentaren
- auskommentierte alte Repair- und Rotationsimplementierungen
- unbenutztes `rotationLock`
- unbenutzte `insertedAsSibling`-Variablen
- `rebalanceRepairWithWriteLocksImplOrg(...)`
- `insertWithWriteLocksRecursiveNoHH(...)`
- `insertWithWriteLocksRecursiveOrg(...)`
- `insertWithWriteLocksRecursiveNewNoOrderErrors(...)`
- `insertWithWriteLocksLoop(...)`
- unbenutzte Repair-Locals
- ungenutzte `LocalRebalanceStatus`-Zuweisungen, während die Methodenaufrufe erhalten blieben

### Aktiver Insert-Pfad

Erledigt:

- `insertWithWriteLocksRecursiveNew(...)` wurde zu `insertRecursivelyWithWriteLocks(...)`
- `downRotateGen` wurde zu `expectedDownRotationGeneration`
- `OptimisticInsertTraversalState` wurde eingeführt
- zehn über Iterationen weitergereichte Traversalwerte wurden in diesem State-Holder gekapselt
- `descendToChild(...)` wurde eingeführt
- `applyRecoveredPositionMetadata(...)` wurde eingeführt
- R1 bis R4 setzen den Recovery-Cursor direkt über `state.current`
- R5 und R6 verwenden weiterhin den Unlock-sicheren `traversalHandoff`
- die frühere Mehrfachbedeutung von `child` wurde in `selectedChild` und `traversalHandoff` aufgeteilt
- Lock-Ownership, Snapshot-Validierung, Recovery und Cursor-Handoff wurden dokumentiert

Weitere große Extraktionen aus `insertOptimistically(...)` wurden bewusst nicht durchgeführt. Der verbleibende lineare Kontrollfluss stellt das Concurrency-Protokoll sichtbar dar.

### Repair und Rotationen

Erledigt:

- Lock-Verträge für den aktiven Repair-Pfad und die vier Rotationen dokumentiert
- Richtungswerte eingeführt:

```java
REPAIR_FROM_LEFT = -1
REPAIR_DIRECTION_NONE = 0
REPAIR_FROM_RIGHT = 1
```

- Richtungsvariable zu `incomingRepairDirection` umbenannt
- aktive Rebalance-Stufen umbenannt:

```java
lockChildrenAndRebalance(...)
rebalanceWithLockedChildren(...)
```

Pointer-Reihenfolge, Lock-Reihenfolge, Höhenberechnung, `structureVersion` und `downRotationGeneration` blieben unverändert.

### Custom Node Lock

Erledigt:

- Lock-Protokoll und `structureVersion`-Parität dokumentiert
- private Lock-Zustände umbenannt:

```text
writerThreader  -> writeOwnerThread
wantUpGrade     -> waitingUpgraders
wantToWrite     -> waitingWriters
activeReaders   -> activeReadHolds
```

- `lockReadX()` wurde zu `lockRead()`

Wait-Prädikate, `notifyAll()`-Positionen, Counter-Reihenfolge, Interrupt-Behandlung, Upgrade-Semantik und nicht-atomarer Downgrade blieben unverändert.

### Exception-Propagation

Der breite Catch in `AbstractTree.insert(...)` wurde entfernt:

```java
catch (Exception e) {
    System.err.println("hey!");
}
```

RuntimeExceptions werden jetzt mitsamt ursprünglichem Typ, Message und Stacktrace propagiert.

Dazu wurden zwei deterministische Tests ergänzt:

- `runtimeExceptionFromValueFactoryIsPropagated`
- `runtimeExceptionFromValueUpdateIsPropagated`

Beide verwenden `assertSame` und prüfen den Baumzustand nach dem Fehler.

## 3. Known Issues

### KI-AVL-001

`KI-AVL-001` ist inzwischen **deterministisch reproduzierbar**.

Die zuvor sporadische AVL-Unbalance wurde auf eine konkrete konkurrierende Right-Left-Fehlerkette zurückgeführt:

1. Ein Repair erreicht den späteren inneren Enkel mit Balance `+2` und entgegengesetzter `incomingRepairDirection`; die erforderliche Rotation wird zunächst unterdrückt.
2. Vor dem unrestricted Retry verwendet ein fremder Repair den noch unbalancierten Knoten als inneren Enkel einer Right-Left-Doppelrotation.
3. Der ehemalige schwere Child wird nach unten rotiert und bleibt höhenkonsistent, aber mit Balance `-2` zurück.
4. Keiner der beteiligten Repairs übernimmt anschließend wirksam diesen `rotatedDown`-Knoten.

Deterministischer Regressionstest:

```java
rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode()
```

Datei:

```text
src/test/java/org/conetex/runtime/instrument/collection/test/AvlTreeConcurrentInsertRotationInterleavingTest.java
```

Der Test ist als Known-Issue-Test mit `@Disabled` committed und gepusht, damit der Standard-Build grün bleibt. Beim Fix muss `@Disabled` entfernt werden; die AVL-Abschlussassertion darf nicht abgeschwächt werden.

Die vollständige technische Beschreibung und der Fix-Handoff stehen in:

```text
KI-AVL-001-KNOWN_ISSUE_CONCURRENT_RIGHT_LEFT_ROTATION.md
```

Aktueller Status:

```text
Reproduktion:     abgeschlossen
Dokumentation:    vorbereitet und gestaged
Regressionstest:  vorhanden, disabled, committed und gepusht
Produktionsfix:   ausstehend
```

### KI-AVL-002

Einige Invariant-Mismatch-Zweige entsperren Knoten manuell, obwohl ein umgebendes `finally` dieselben Knoten möglicherweise erneut entsperrt.

Dieser mögliche Double-Unlock-Pfad wurde in Thema 1 bewusst nicht verändert.

### KI-AVL-003

`incomingRepairDirection` wird nur aktualisiert, wenn der vorherige Repair-Knoten:

- linkes Kind von `nextToBalance`,
- rechtes Kind von `nextToBalance`,
- oder identisch mit `nextToBalance`

ist.

Bei einer unerwarteten Beziehung kann der vorherige Richtungswert weitergetragen werden. Dieses Verhalten wurde unverändert beibehalten.

## 4. Abschließender Korrektheitsstand

Der aktuelle Produktionsstand wurde nach den Performanceuntersuchungen erneut geprüft:

```text
Maven Compile:                 Exitcode 0
AvlTreeTest:                   11 Tests, 0 Failures, 0 Errors, 0 Skipped
Gezielte Concurrent Inserts:   3 Tests, 0 Failures, 0 Errors, 0 Skipped
Kleine Rotationstests:         2 Tests, 0 Failures, 0 Errors, 0 Skipped
```

Die gezielten Concurrent-Insert-Tests waren:

```text
b_concurrentMapInsertKeepsAllKeys
bc_concurrentMapSizeInvariants
a0_concurrentMapInsertSharedQueueHighParallelFast1
```

Die kleinen Rotationstests waren:

```text
smallExample1
smallExample2
```

Die vollständige, ungefähr zehnminütige Testauswahl wurde nicht nach jedem Refactoring-Schritt ausgeführt.

## 4a. Aktueller Correctness-Stand

Vor dem disabled Known-Issue-Test waren **21 aktive deterministische Interleaving-Tests grün**. Bounded Repair-, Node- und Rotationstracing sowie Tests zu stale Repair-Richtungen, Relation-Retries, verschobenen Parents und Ersatzvorfahren führten zur direkten Reproduktion von `KI-AVL-001`.

Weitere breit angelegte Trace-Erweiterungen sind vor dem Fix nicht erforderlich.

## 5. Dauerhaft versionierter Performance-Benchmark

Der zuvor temporäre Harness wurde dauerhaft versioniert:

```text
src/test/java/org/conetex/runtime/instrument/collection/test/Topic1TraversalStateBenchmark.java
```

Zugehörige Dokumentation:

```text
BENCHMARK_TOPIC1.md
```

Commit:

```text
ab2cc94 Add reusable AVL performance benchmark
```

Die Klasse heißt bewusst nicht `*Test`. Dadurch wird sie von einem normalen `mvn test` nicht über die Surefire-Standardnamensmuster ausgewählt.

Der gezielte Start erfolgt über:

```text
-Dtest=Topic1TraversalStateBenchmark
```

Die explizite Ausführung wurde nach der Umbenennung erfolgreich geprüft:

```text
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

### Unterstützte Szenarioauswahl

Der Benchmark unterstützt die optionale Property:

```text
topic1.scenarios
```

Verhalten:

- fehlt oder leer: alle vier Szenarien
- kommaseparierte exakte Szenarionamen
- unbekannte Namen werden abgelehnt
- doppelte Namen werden abgelehnt
- die angegebene Reihenfolge bleibt erhalten

Beispiel:

```text
-Dtopic1.scenarios=S3_PARALLEL_HIGH_CONTENTION,S4_PARALLEL_HIGH_CONTENTION_PREFILLED
```

### Lokaler Benchmarkbereich

```text
D: vl-topic1-bench
```

Historische Worktrees:

```text
D: vl-topic1-bench\wt-baseline
D: vl-topic1-bench\wt-holder
D: vl-topic1-bench\wt-current
D: vl-topic1-bench\wt-descent
D: vl-topic1-bench\wt-pre-propagation
```

Gemeinsames Maven-Repository:

```text
D: vl-topic1-bench\shared-m2
```

Berichte und Logs:

```text
D: vl-topic1-bench\logs
```

## 6. Untersuchte Benchmarkrevisionen

| Rolle | Commit |
|---|---|
| Baseline vor Traversal-State-Holder | `ee3c621e0e183ff3561cf2f158277d7b971c055a` |
| Einführung `OptimisticInsertTraversalState` | `8ffa68df2e96ecac5f13ec0050a8b7a655dc9974` |
| Extraktion `descendToChild(...)` | `de6c0304eb2ffe9c134a3edebf117c30e679c7cf` |
| Stand vor Exception-Propagation | `f2629afbb1eef6c5e05213212d370afa66e5f7d2` |
| Gemessener aktueller Produktionscode | `983927e704a5c1126413966c7378958bca4ad5a4` |

## 7. Abschließendes Performanceurteil

Die Performance wurde mit identischen Harness-Dateien, identischen JVM-Optionen, gemeinsamen Maven-Abhängigkeiten, historischen Git-Worktrees und balancierten Prozessreihenfolgen geprüft.

### Traversal-State-Holder gegen Baseline

Fokussierter 4M-Lauf:

- S3 High Contention: ungefähr `+0,32 %`
- S4 Prefilled Updates: ungefähr `-1,18 %`

Ergebnis:

> Kein materieller Performanceverlust durch `OptimisticInsertTraversalState`.

### `descendToChild(...)` gegen Holder

Fokussierter 4M-Lauf:

- S3: ungefähr `+2,31 %`
- S4: ungefähr `+3,75 %`
- S4 war in 6 von 6 Paaren bei `de6c030` schneller

Ergebnis:

> `descendToChild(...)` ist keine Regressionsursache.

### Exception-Propagation gegen vorherigen Stand

Ergebnisse:

- S3 zeigte einzelne starke Ausreißer und hohe Varianz
- S4 ungepaarter Median: ungefähr `-3,88 %`
- S4 gepaarter Median: ungefähr `+1,71 %`
- S4-Paare: `3:3`

Ergebnis:

> Das Entfernen des breiten `catch (Exception)` ist nicht als stabile Performance-Regressionsursache nachgewiesen.

### Endgültige Performanceentscheidung

**Die Performance von Thema 1 ist akzeptiert.**

Es wurde keine Produktionsänderung aus Performancegründen zurückgenommen.

Kleine Abweichungen und einzelne starke S3-Ausreißer werden als nicht ausreichend reproduzierbare JIT-, Scheduling-, Thermal- oder Umgebungsschwankungen behandelt.

Maßgebliche Berichte:

```text
BENCHMARK_TOPIC1.md
D: vl-topic1-bench\logs\confirm4m-report.md
D: vl-topic1-bench\logs\descent-isolation-report.md
D: vl-topic1-bench\logs\propagation-isolation-report.md
```

## 8. Thema-1-Abschluss und aktueller Correctness-Fokus

Thema 1 bleibt fachlich abgeschlossen. Der aktuelle Arbeitsfokus liegt auf `KI-AVL-001`.

`KI-AVL-001` wurde von „sporadisch und nicht zuverlässig reproduzierbar“ auf **deterministisch reproduzierbar** hochgestuft. Reproduktion und Fix-Vorbereitung sind in `../branches/archive` dokumentiert.

Der nächste fachliche Schritt ist ein minimaler, lock-sicherer Produktionsfix für residuale Unbalance am `rotatedDown`-Knoten nach einer Doppelrotation.

## 9. Lokale Artefakte, die nicht committed werden

Nicht mit `git add .` aufnehmen:

```text
do_not_lock_on_balance___.patch
local-repository/
src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java.cleanup-backup
```

Auch das ungewöhnliche Link-Artefakt, dessen angezeigter Name mit

```text
ed AVL tree code
```

beginnt, nicht committen oder löschen, solange sein Zweck nicht separat geklärt wurde.

Der Benchmark-Harness und `BENCHMARK_TOPIC1.md` sind dagegen absichtlich versioniert.

## 10. Nächster Sessionstart

Zuerst ausführen:

```powershell
git status --short --branch
git --no-pager log --oneline --decorate -15
git rev-parse HEAD
```

Danach lesen:

```text
SESSION_HANDOFF.md
KI-AVL-001-KNOWN_ISSUE_CONCURRENT_RIGHT_LEFT_ROTATION.md
BENCHMARK_TOPIC1.md
```

Nächster Arbeitsauftrag:

1. Den disabled Regressionstest `rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode()` unverändert als Reproduktionsanker verwenden.
2. In `AvlTree2mfr2.java` den kleinsten lock-sicheren Fix entwickeln, der residuale Unbalance am `rotatedDown`-Knoten nach einer Right-Left- oder spiegelbildlichen Left-Right-Doppelrotation nicht verliert.
3. Beim Fix `@Disabled` entfernen.
4. Zuerst den Regressionstest, anschließend alle Interleaving-Tests, Multi3 und die übrige erforderliche Maven-Testauswahl ausführen.
5. Keine Assertions abschwächen und keinen rein testseitigen Zusatzrepair einfügen.
