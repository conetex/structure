Ja — ich kann in diesem **Ask-Modus** keine Datei direkt im Workspace anlegen, aber ich kann dir den Inhalt als fertige Markdown-Datei geben. Du kannst ihn z.B. als

```text
CONVERSATION_AVL_OPTIMIZATION.md
```

oder

```text
AVL_CONCURRENCY_OPTIMIZATION_NOTES.md
```

im Projekt speichern.

```markdown
# AVL Tree Concurrency & Performance Optimization Conversation

Date: 2026-09-11  
Project: `com-conetex-datastructures`  
Main file: `src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java`

---

## 1. Ausgangspunkt

In dieser Conversation wurde die Concurrent-AVL-Implementierung in

```text
AvlTree2mfr2.java
```

analysiert und schrittweise optimiert.

Im Zentrum standen insbesondere:

- `insertWithWriteLocks(...)`
- `repairWithWriteLocks(...)`
- `rebalanceOneLevelWithWriteLocks(...)`
- `rebalanceAtLocked(...)`
- `rebalanceLeftHeavyLocked(...)`
- `rebalanceRightHeavyLocked(...)`
- die Rotationsmethoden
    - `rotateLeftLocked(...)`
    - `rotateRightLocked(...)`
    - `rotateLeftRightLocked(...)`
    - `rotateRightLeftLocked(...)`

Ziel war es, eine korrekte und möglichst performante concurrent AVL-Insert-Implementierung zu entwickeln.

---

## 2. Zentrale AVL-Frage: Wann darf Repair abbrechen?

Am Anfang stand die Beobachtung, dass der neue Lock-basierte Repair-Algorithmus nicht exakt dem ursprünglichen sequentiellen AVL-Algorithmus entsprach.

Im klassischen sequentiellen AVL-Insert gilt:

1. Nach einem Insert ist höchstens eine einfache oder doppelte Rotation nötig.
2. Wenn sich die Höhe eines Knotens beim Aufstieg nicht ändert, kann der Repair abbrechen.
3. Nach einer Rotation kann der Repair ebenfalls abbrechen.

Die ursprüngliche Lock-Implementierung reparierte jedoch zu konservativ weiter nach oben.

---

## 3. Problem: Concurrent Dirty States

Es zeigte sich, dass klassische AVL-Early-Stop-Regeln unter Concurrency nicht direkt übernommen werden können.

Ein wichtiger Fall:

```text
        P height = 8
       / \
      C   S
     h=5 h=7
```

Hier kann `P.height == 8` korrekt sein, obwohl `P` nicht AVL-balanciert ist:

```text
abs(5 - 7) == 2
```

Das bedeutet:

```java
oldHeight == newHeight
```

beweist nur, dass die gespeicherte Höhe gleich geblieben ist.

Es beweist **nicht**, dass der Knoten AVL-balanciert ist.

Daher ist ein Abbruch allein wegen unveränderter Höhe in der concurrent Variante unsicher.

---

## 4. `parentUnbalanced`-Ansatz

Zwischendurch wurde versucht, feinere Statusinformationen einzuführen:

- `ROTATED`
- `HEIGHT_UNCHANGED`
- `HEIGHT_INCREASED`
- temporär auch Varianten mit `PARENT_UNBALANCED`

Dazu wurde zeitweise ein Wrapper wie `RepairStep<K,V>` verwendet.

Die Idee war, den Repair genauer steuern zu können.

Es zeigte sich aber:

- `parentUnbalanced` prüft nur lokal den direkten Parent.
- Wenn dort Dirty States möglich sind, können sie auch oberhalb des Parents existieren.
- Damit löst ein lokaler `parentUnbalanced`-Status das Problem nicht vollständig.

Der Ansatz wurde wieder entfernt.

---

## 5. Rückbau von `RepairStep<K,V>`

Der Wrapper `RepairStep<K,V>` wurde als unnötig erkannt.

Die Repair-Steuerung lässt sich einfacher direkt über den Rückgabewert ausdrücken:

```java
null
```

bedeutet:

```text
Repair abbrechen
```

Ein Node-Rückgabewert bedeutet:

```text
Repair mit diesem Node fortsetzen
```

Aktuelle Semantik:

```java
return null;
```

nach einer Rotation bedeutet:

```text
Stop after rotation
```

Das war wichtig, weil ein zwischenzeitliches Verhalten wie

```java
return parent.isOverRoot() ? null : parent;
```

nach Rotation fälschlich weiter nach oben reparieren konnte.

Nach Korrektur auf echten Abbruch nach Rotation wurde ein deutlicher Performancegewinn beobachtet:

```text
ca. 60% der vorherigen Laufzeit
```

---

## 6. Aktuelle Repair-Strategie

Die aktuell bevorzugte Strategie lautet:

1. Nach Rotation abbrechen.
2. Nach Nicht-Rotation weiter nach oben reparieren.
3. Kein Abbruch nur wegen unveränderter Höhe.
4. Kein Repair starten, wenn ein neuer Knoten als Sibling zu einem bestehenden Child eingefügt wurde.

Der relevante Ablauf befindet sich in:

```java
private static <K extends Comparable<K>, V> void repairWithWriteLocks(Node<K, V> start)
```

und:

```java
private static <K extends Comparable<K>, V> Node<K, V> rebalanceOneLevelWithWriteLocks(Node<K, V> current)
```

Wichtige Rückgabe aus `rebalanceOneLevelWithWriteLocks(...)`:

```java
if (rebalanceStatus == LocalRebalanceStatus.ROTATED) {
    return null;
}

return (Node<K, V>) current.parent;
```

Damit gilt:

- `null` = abbrechen
- Parent = weiter nach oben

---

## 7. Warum Parent-Höhenvergleich nicht reicht

Es wurde geprüft, ob man nach

```java
parent.recalculateHeightLocked();
```

anhand von

```java
parentHeightOld == parent.height
```

entscheiden kann, den Repair abzubrechen.

Die konkrete Erklärung:

```java
rebalanceOneLevelWithWriteLocks(current)
```

repariert den Knoten `current`.

Der `parent` wird danach zwar in seiner Höhe aktualisiert, aber nicht selbst rotiert.

Das heißt:

```java
parent.recalculateHeightLocked();
```

macht nur:

```text
Höhe aktualisieren
```

aber nicht:

```text
Balance prüfen und ggf. rotieren
```

Deshalb kann `parent.height` unverändert bleiben, während `parent` trotzdem bereits AVL-invalid ist.

Erst der nächste Loop mit:

```java
current = parent;
```

ruft dann wirklich

```java
rebalanceOneLevelWithWriteLocks(parent)
```

auf und gibt diesem Parent die Chance, selbst rotiert zu werden.

---

## 8. Überflüssige Locks

Es wurde erkannt, dass manche Locks nur für frühere Height/Early-Stop-Entscheidungen nötig waren.

Da die aktuelle Strategie nicht mehr auf `HEIGHT_UNCHANGED` / `HEIGHT_INCREASED` als Abbruchkriterium basiert, wurden echte zusätzliche Lock-Aufrufe reduziert.

Wichtig:

- `recalculateHeightLocked()` wurde nicht als überflüssiger Lock betrachtet.
- Entfernt bzw. vermieden wurden nur echte `lockWrite()` / `tryLockWrite()`-Aufrufe, soweit sie für die aktuelle Strategie nicht notwendig waren.

---

## 9. Greedy Repair Locking

Anschließend wurde `rebalanceAtLocked(...)` und die davon aufgerufenen Methoden so umgebaut, dass sie innerhalb des lokalen Rebalance-Bereichs keine Retry-Semantik mehr haben.

Aus:

```java
tryLockWrite()
```

wurde dort:

```java
lockWrite()
```

Ziel:

```text
Repair greift gierig nach Locks.
Insert muss bei Konflikt retry machen.
```

Dadurch wurde `LocalRebalanceStatus.RETRY` entfernt.

Aktueller Status:

```java
private enum LocalRebalanceStatus {
    ROTATED,
    BALANCED
}
```

---

## 10. Deadlock-Erkenntnis

Ein erster Versuch mit blocking `lockWrite()` führte zu einem Deadlock.

Die Ursache lag nicht primär in `rebalanceAtLocked(...)`, sondern in der Parent/Current-Kante in:

```java
rebalanceOneLevelWithWriteLocks(...)
```

Problematischer Fall:

```java
parent.lockWrite();
current.lockWrite();
```

wenn `parent` zuvor nur aus

```java
current.parent
```

gelesen wurde und wegen concurrent Rotation bereits stale sein kann.

Deshalb wurde dort bewusst beibehalten:

```java
if (!current.tryLockWrite()) {
    retryBackoff(++retryCount);
    continue;
}
```

Also:

- `parent.lockWrite()` bleibt blocking.
- `current.tryLockWrite()` bleibt non-blocking.
- Wenn `current` nicht sofort gelockt werden kann, wird retried.

Das vermeidet Deadlock-Zyklen auf einer potentiell stale Parent/Child-Beziehung.

---

## 11. Insert wurde auf `tryLockWrite()` umgestellt

Um mit greedy Repair Locking kompatibel zu sein, wurde auch `insertWithWriteLocks(...)` angepasst.

Statt beim Traversieren mit blocking `lockWrite()` zu warten, verwendet Insert nun:

```java
tryLockWrite()
```

Bei Lock-Konflikt wird der Insert-Versuch abgebrochen und von der Root neu gestartet.

Aktuelles Muster:

```java
retryInsert: while (true) {
    Node<K, V> current = this.rootSentinel;

    if (!current.tryLockWrite()) {
        Node.retryBackoff(++retryCount);
        continue;
    }

    ...
}
```

Beim Traversieren:

```java
if (!left.tryLockWrite()) {
    Node.retryBackoff(++retryCount);
    continue retryInsert;
}
```

bzw.

```java
if (!right.tryLockWrite()) {
    Node.retryBackoff(++retryCount);
    continue retryInsert;
}
```

Damit beteiligt sich Insert nicht mehr an gefährlichen blocking Lock-Zyklen.

---

## 12. Aktueller Locking-Stand

### Repair

In `rebalanceOneLevelWithWriteLocks(...)`:

```java
parent.lockWrite();
```

aber:

```java
current.tryLockWrite();
```

In `rebalanceAtLocked(...)` und Child/Grandchild-Rebalance:

```java
lockWrite()
```

also greedy / blocking.

### Insert

In `insertWithWriteLocks(...)`:

```java
tryLockWrite()
```

und bei Konflikt:

```java
continue retryInsert;
```

---

## 13. Aktueller Performance-Stand

Nach der letzten Änderung wurde ein deutlicher Performance-Sprung beobachtet.

Die AVL-Implementierung liegt nun ungefähr auf dem Niveau von:

```java
Map<Integer, String> syncTree = Collections.synchronizedMap(new TreeMap<>());
```

Teilweise ist AVL sogar schneller als `SyncTree`, insbesondere bei Low/Middle Collision.

Benchmark-Auszug:

```text
=== STARTING EXTENDED BENCHMARK SUITE ===

=> CSLM: 9453ms | AVL: 21352ms | SyncTree: 27384ms
   Heavy Insert | 24 Threads | Low Collision | prepopulation 10%

=> CSLM: 7479ms | AVL: 20147ms | SyncTree: 20941ms
   Heavy Insert | 24 Threads | Low Collision | prepopulation 40%

=> CSLM: 6183ms | AVL: 20566ms | SyncTree: 25555ms
   Heavy Insert | 24 Threads | Low Collision | prepopulation 80%

=> CSLM: 4807ms | AVL: 8856ms | SyncTree: 17130ms
   Heavy Insert | 24 Threads | Middle Collision | prepopulation 10%

=> CSLM: 3790ms | AVL: 8876ms | SyncTree: 18230ms
   Heavy Insert | 24 Threads | Middle Collision | prepopulation 40%

=> CSLM: 5154ms | AVL: 8240ms | SyncTree: 21096ms
   Heavy Insert | 24 Threads | Middle Collision | prepopulation 80%

=> CSLM: 981ms | AVL: 6837ms | SyncTree: 4358ms
   Heavy Insert | 24 Threads | High Collision | prepopulation 10%

=> CSLM: 1002ms | AVL: 6529ms | SyncTree: 4476ms
   Heavy Insert | 24 Threads | High Collision | prepopulation 40%

=> CSLM: 907ms | AVL: 6605ms | SyncTree: 4087ms
   Heavy Insert | 24 Threads | High Collision | prepopulation 80%
```

---

## 14. Einschätzung: Können wir CSLM-Niveau erreichen?

Kurzfassung:

```text
Mit der aktuellen per-node-write-lock AVL-Architektur wird CSLM-Niveau schwierig.
```

`ConcurrentSkipListMap` hat strukturelle Vorteile:

- keine AVL-Rotationen
- weniger zentrale Hotspot-Updates
- sehr concurrent-freundliche Struktur
- kein Repair bis nach oben
- keine mehrknotigen Rotations-Lockgruppen
- Insert/Update skaliert besser unter vielen Threads

Die aktuelle AVL-Implementierung hat dagegen weiterhin Kosten durch:

1. Write-Lock-Traversal vom Root aus.
2. Restart-from-root bei jedem `tryLockWrite()`-Konflikt.
3. Hotspot-Contention in oberen Baumebenen.
4. Rotationen mit mehreren beteiligten Locks.
5. Repair nach Insert.
6. Hohe Collision-Szenarien mit vielen Updates auf existierende Keys.
7. Volatile-Felder und Locking-Kosten pro Node.

Besonders bei:

```text
24 Threads, 100% Write
```

ist das ein harter Benchmark für eine rotierende balancierte Baumstruktur.

---

## 15. Sinnvolle nächste Messungen

Bevor weitere Optimierungen umgesetzt werden, sollten Zähler eingebaut werden, um die echten Bottlenecks zu messen.

Empfohlene Counter:

### Insert

- Anzahl Insert-Versuche
- Anzahl erfolgreicher Inserts
- Anzahl Updates auf existierende Keys
- Anzahl `tryLockWrite()`-Fehlschläge
- Anzahl Restart-from-root
- Lock-Failures nach Tiefe

Beispiel-Metriken:

```text
insertAttempts
insertRetries
rootLockFailures
childLockFailures
updateExistingKeyCount
structuralInsertCount
```

### Repair

- Anzahl Repair-Aufrufe
- Anzahl Repair-Level pro Insert
- Anzahl Rotationen
- Anzahl Single Rotations
- Anzahl Double Rotations
- Anzahl `current.tryLockWrite()`-Fehlschläge in Repair
- durchschnittliche Repair-Länge

Beispiel-Metriken:

```text
repairCalls
repairLevels
repairRotations
repairSingleRotations
repairDoubleRotations
repairCurrentLockFailures
```

### Tiefe

Wichtig wäre auch:

```text
Wo passieren die Lock-Konflikte?
```

Also z.B.:

```text
depth 0: failures
depth 1: failures
depth 2: failures
...
```

Wenn fast alles in den oberen 3 bis 5 Ebenen passiert, ist klar, dass Root-/Top-Tree-Contention der Hauptgegner ist.

---

## 16. Mögliche nächste Optimierungen

### 16.1 Updates auf existierende Keys optimieren

In High-Collision-Szenarien sind viele Operationen vermutlich Updates statt echte Inserts.

Aktuell läuft auch ein Update über den Write-Lock-Pfad.

Mögliche Idee:

```text
Optimistische Suche oder Read-Lock-Suche bis zum Zielknoten,
dann nur Zielknoten write-locken und validieren.
```

Das könnte besonders bei High Collision helfen.

Problem:

- Während der Suche können Rotationen passieren.
- Man braucht Validierung, ob der gefundene Knoten noch korrekt erreichbar ist.
- Da Node-Identitäten bei dieser Implementierung teilweise stabil bleiben sollen, könnte das aber nutzbar sein.

---

### 16.2 Restart-from-root reduzieren

Aktuell bedeutet jeder Child-Lock-Konflikt:

```java
continue retryInsert;
```

also kompletter Neustart.

Mögliche Alternative:

```text
Nicht immer von Root neu starten, sondern lokal retryen,
wenn Parent/Child-Beziehung noch stabil ist.
```

Risiko:

- Deadlock-Gefahr steigt.
- Man braucht genaue Validierung der Parent/Child-Beziehung.
- Man darf nicht wieder in blocking Lock-Zyklen geraten.

---

### 16.3 Adaptive Backoff

Aktuell:

```java
private static void retryBackoff(int retryCount) {
    if ((retryCount & 63) == 0) {
        Thread.yield();
    }
    else {
        Thread.onSpinWait();
    }
}
```

Mögliche Varianten:

- früheres `yield()` bei hoher Threadzahl
- gelegentlich `LockSupport.parkNanos(...)`
- Backoff abhängig von Retry-Tiefe
- Backoff abhängig von Hotspot-Level

Aber:

```text
Backoff-Tuning kann helfen, ersetzt aber keine strukturelle Entlastung.
```

---

### 16.4 Read/Write-Trennung für `findInTree(...)`

`findInTree(...)` nutzt bereits Read-Locks:

```java
current.lockRead();
```

Das ist gut für read-heavy Workloads.

Für write-heavy Benchmarks hilft das aber kaum.

Wenn gemischte Benchmarks später relevant sind, kann hier weiter optimiert werden.

---

### 16.5 Deferred Repair / Relaxed AVL

Eine größere architektonische Option wäre:

```text
Insert schnell machen,
Balance später / teilweise / opportunistisch reparieren.
```

Das wäre eher ein Relaxed AVL oder Chromatic Tree Ansatz.

Vorteil:

- weniger Insert-Latenz
- weniger Rotation direkt im Insert-Pfad

Nachteil:

- deutlich komplexer
- Validierung schwieriger
- Tree kann temporär stärker unbalanciert werden
- Korrektheit unter Concurrency anspruchsvoller

---

### 16.6 CSLM wirklich schlagen?

Um `ConcurrentSkipListMap` zu erreichen, müsste die AVL-Struktur wahrscheinlich wesentlich lock-freier oder lock-ärmer werden.

Mögliche Richtungen:

1. optimistic traversal mit Versionen
2. lock-free oder obstruction-free Insert-Pfade
3. relaxed balancing
4. Helping-Protokoll für laufende Rotationen
5. weniger Restart-from-root
6. Update-Fast-Path für existierende Keys
7. weniger volatile/lock overhead

Das ist möglich als Forschungs-/Experimentierprojekt, aber wahrscheinlich nicht mehr nur durch kleine lokale Änderungen an `insertWithWriteLocks(...)`.

---

## 17. Wichtigste bisherige Erkenntnisse

### Erkenntnis 1

Klassische AVL-Early-Stop-Regeln gelten unter Concurrency nicht ohne Zusatzbedingungen.

### Erkenntnis 2

Unveränderte Höhe bedeutet nicht automatisch AVL-Balance.

### Erkenntnis 3

Nach Rotation abbrechen ist wichtig und performant.

### Erkenntnis 4

Nach Nicht-Rotation weiter nach oben zu gehen ist aktuell notwendig, um Dirty Ancestors zu reparieren.

### Erkenntnis 5

`RepairStep<K,V>` war unnötig.

### Erkenntnis 6

`LocalRebalanceStatus.RETRY` wurde durch greedy Repair Locking überflüssig.

### Erkenntnis 7

Blocking Locking in Repair ist möglich, aber nicht an der Parent/Current-Kante.

### Erkenntnis 8

`current.tryLockWrite()` in `rebalanceOneLevelWithWriteLocks(...)` ist wichtig gegen Deadlocks.

### Erkenntnis 9

Insert muss bei dieser Strategie `tryLockWrite()` verwenden und bei Konflikten retryen.

### Erkenntnis 10

Die aktuelle Implementierung erreicht ungefähr `Collections.synchronizedMap(new TreeMap<>())`-Niveau, aber CSLM bleibt deutlich schneller.

---

## 18. Aktueller relevanter Code-Zustand

### `LocalRebalanceStatus`

```java
private enum LocalRebalanceStatus {
    ROTATED,
    BALANCED
}
```

---

### `rebalanceOneLevelWithWriteLocks(...)`

Wichtig:

```java
parent.lockWrite();
```

aber:

```java
if (!current.tryLockWrite()) {
    retryBackoff(++retryCount);
    continue;
}
```

Nach Rotation:

```java
return null;
```

Nach Balance ohne Rotation:

```java
return (Node<K, V>) current.parent;
```

---

### `insertWithWriteLocks(...)`

Insert verwendet:

```java
tryLockWrite()
```

und bei Fehlschlag:

```java
Node.retryBackoff(++retryCount);
continue retryInsert;
```

---

## 19. Mögliche nächste konkrete Aufgabe

Als nächster sinnvoller Schritt bietet sich an:

```text
Instrumentation einbauen, um Retry-, Lock-Failure-, Repair- und Rotation-Counter zu messen.
```

Noch keine Optimierung blind umsetzen.

Erst messen:

- Wo entstehen die meisten Retries?
- Wie oft startet Insert von Root neu?
- Wie viele Repairs laufen bis weit nach oben?
- Wie viele Operationen sind echte Inserts?
- Wie viele Operationen sind Updates?
- Wie stark konzentriert sich Contention auf obere Tree-Level?

Danach kann entschieden werden, ob der beste nächste Hebel ist:

1. Update-Fast-Path
2. lokaler Retry statt Root-Restart
3. Backoff-Tuning
4. relaxed/deferred repair
5. optimistische Traversierung mit Versionierung

---

## 20. Kurzfazit

Die bisherige Optimierung war erfolgreich:

```text
AVL liegt nun ungefähr auf SyncTree/JDK-synchronized-TreeMap-Niveau.
```

CSLM-Niveau ist mit der aktuellen Lock-basierten AVL-Struktur jedoch schwierig, weil `ConcurrentSkipListMap` architektonisch besser für hochparallele Writes geeignet ist.

Der wahrscheinlich beste nächste Schritt ist nicht sofort eine weitere Lock-Änderung, sondern gezielte Messung der verbliebenen Contention.
```

Wenn du möchtest, kann ich dir als Nächstes auch eine **kürzere Commit-/PR-taugliche Version** daraus machen, z.B. als `ROTATION_ANALYSIS.md`-Ergänzung oder als `docs/concurrent-avl-notes.md`.