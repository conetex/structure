Yes—in this Ask mode I cannot create the file directly, but here is the complete content for `NOTES_COPILOT_SESSION.md` to use as context tomorrow.

```markdown
# NOTES_COPILOT_SESSION.md

Datum: 2026-09-08  
Projekt: `C:\PRO_GITHUB\com-conetex-datastructures`  
Hauptdatei: `src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java`  
Wichtiger Test: `src/test/java/org/conetex/runtime/instrument/collection/AvlTreeConcurrencyTest.java`

## Background

This concerns an experimental concurrent AVL tree implementation in Java: `AvlTree`.

The tree uses parent references. Inserts originally followed this path:

- `insertRecursiveNEW3(...)`
- then `repair(...)` moved upward through parent references
- rotations were not supposed to block globally
- goal: high insert concurrency

Problems before the session:

- Heavy multithreading violated AVL/BST invariants.
- The tree was sometimes balanced but not correctly ordered.
- Nodes were physically still in the tree but could no longer be found through `findInTree(key)`.
- Livelocks/deadlocks occurred around:
    - `passLockedForInsertBarrier`
    - `blockedByRepair`
    - `blockedByInsert`

## Analysis of the original failures

Important problems found:

1. `blockedByRepair` und `blockedByInsert` waren kein atomar gekoppeltes Protokoll.
2. `passLockedForInsertBarrier()` could wait/spin while monitors were held.
3. `insertRecursiveNEW3(...)` could continue into a subtree that had been moved by a rotation.
4. Lock/unlock operations for `blockedByInsert` were not consistently paired with `try/finally`.
5. Concrete bugs were found:
    - The left repair branch sometimes set `thizChild.blockedByRepair = false` when `true` was likely required.
    - A right repair branch sometimes failed to reset `thiz.blockedByRepair = false`.
6. The assumption “one rotation per insert is enough” holds sequentially, but not automatically for concurrent inserts
   with repair decoupled through parent references.

## First proposed variant C

An attempt was made to introduce a `ReentrantReadWriteLock` per node.

New/adjusted concepts:

- `Node.nodeLock`
- `lockRead()`
- `unlockRead()`
- `lockWrite()`
- `unlockWrite()`
- `tryLockWrite()`
- `heightOf(...)`
- `recalculateHeightLocked()`

The public insert path was changed:

- `AbstractTree.insertRecursiveNEW(...)`
    - now calls `insertWithWriteLocks(...)`
    - then calls `Node.repairWithWriteLocks(...)`

The read path was also adjusted:

- `AbstractTree.findInTree(...)`
    - uses lock-coupled read locks

## Deadlock in the first variant-C implementation

The first implementation caused a deadlock.

Cause:

Repair held several write locks simultaneously and blocked while waiting for deeper locks:

```text
parent.lockWrite()
current.lockWrite()
left.lockWrite()
right.lockWrite()
...
```

Deadlock scenario:

```text
Repair hält parent/current und wartet auf child
Insert hält child oder läuft in diesem Subtree
Insert/anderer Repair braucht wiederum einen von Repair gehaltenen Lock
```

This could create a cycle.

## Deadlock correction

The deadlock was corrected as follows:

- Insert continues to use top-down lock coupling with write locks.
- Repair acquires only the first parent lock with blocking.
- All subsequent repair locks are acquired through `tryLockWrite()`.
- If a lock is not immediately available:
    - release all locks already acquired
    - retry repair
    - never wait while holding multiple locks

An additional small backoff was added:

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

Important: The first `tryLock` correction briefly had a lock leak when, for example, the first child lock succeeded but the second `tryLock` failed. This was then corrected: whenever `tryLock` fails, all locks previously acquired in the same method are released.

## Current key methods in `../../../src/main/java/org/conetex`

Important new/changed locations:

- `Node.nodeLock`
- `Node.lockRead()`
- `Node.unlockRead()`
- `Node.lockWrite()`
- `Node.tryLockWrite()`
- `Node.unlockWrite()`
- `Node.heightOf(...)`
- `Node.retryBackoff(...)`
- `Node.recalculateHeightLocked()`
- `Node.repairWithWriteLocks(...)`
- `Node.rebalanceOneLevelWithWriteLocks(...)`
- `Node.rebalanceAtLocked(...)`
- `Node.rebalanceLeftHeavyLocked(...)`
- `Node.rebalanceRightHeavyLocked(...)`
- `Node.rotateLeftLocked(...)`
- `Node.rotateRightLocked(...)`
- `Node.rotateLeftRightLocked(...)`
- `Node.rotateRightLeftLocked(...)`
- `AbstractTree.insertRecursiveNEW(...)`
- `AbstractTree.insertWithWriteLocks(...)`
- `AbstractTree.findInTree(...)`

## Aktuelles Locking-Modell

### Insert

`insertWithWriteLocks(...)`:

- startet bei `rootSentinel`
- nimmt Write-Lock auf aktuellem Knoten
- nimmt Write-Lock auf Kind
- gibt Parent frei
- steigt weiter ab
- fügt Blatt unter gehaltenem Parent-Lock ein
- gibt Startknoten für Repair zurück

Damit ist Insert top-down lock-coupled.

### Repair

`repairWithWriteLocks(...)`:

- startet am Parent des eingefügten Blattes bzw. am Knoten, dessen Höhe geändert wurde
- läuft bottom-up über Parent-Referenzen
- pro Ebene:
    - Parent wird blockierend gelockt
    - Current wird per `tryLockWrite()` gelockt
    - Kinder/Enkel werden ebenfalls nur per `tryLockWrite()` gelockt
    - bei Konflikt: alles freigeben und retry
- Parent/Child-Beziehung wird nach dem Locking validiert:

```java
if (current.parent != parent || !isDirectChild(parent, current)) {
    retry
}
```

### Rotationen

Neue Rotationsmethoden arbeiten mit bereits gehaltenen Write-Locks:

- `rotateLeftLocked(...)`
- `rotateRightLocked(...)`
- `rotateLeftRightLocked(...)`
- `rotateRightLeftLocked(...)`

Sie aktualisieren:

- Child-Links
- Parent-Links
- Höhen der betroffenen Knoten

## Tests, die während der Session gelaufen sind

Der vom User gewünschte Test lief erfolgreich:

```powershell
cd "C:\PRO_GITHUB\com-conetex-datastructures"
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertKeepsAllKeys test
```

Ergebnis:

```text
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Weitere erfolgreich gelaufene Tests:

```powershell
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertNeverUpdatesUniqueKeys test
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates test
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertPerfHighParallelSpeed0MoreKeysBenchmark test
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertAlternatingWaitHighParallel test
```

Alle liefen grün.

Einmal gab es bei einem schnellen Mehrfach-Maven-Loop einen transienten Surefire/JUnit-Discovery-Fehler:

```text
NoClassDefFoundError: org/conetex/runtime/instrument/collection/AvlTree2mfr2$Map
```

Danach wurde geprüft:

```powershell
Get-ChildItem -Path "target\classes\org\conetex\runtime\instrument\collection" -Filter "AvlTree2mfr2*"
```

`AvlTree2mfr2$Map.class` existierte. Direkt danach liefen die Einzeltests wieder erfolgreich. Dieser Fehler wurde daher als Maven/Surefire/Classpath-Transient und nicht als AVL-Invariantenfehler betrachtet.

## Aktueller Status

Stand Ende Session:

- Kein bekannter Compile-Fehler in `../../../src/main/java/org/conetex`.
- IDE meldete nur Warnungen, viele davon Altbestand.
- Zieltest `concurrentMapInsertKeepsAllKeys()` läuft erfolgreich.
- Mehrere zusätzliche Insert-Concurrency-Tests laufen erfolgreich.
- Der von der ersten Variante-C-Umsetzung erzeugte Deadlock wurde durch `tryLock`-basiertes Repair entschärft.

## Wichtige Einschränkung

Deletes sind in `AvlTree` weiterhin nicht wirklich implementiert bzw. relevant:

```java
public int deleteRecursiveNEW(...) {
    return 1;
}
```

Die bisherigen grünen Tests betreffen im Wesentlichen Insert-/Find-/Validate-Pfade.

Die Stress-Tests mit Delete-Anteilen sollten erst ernsthaft bewertet werden, wenn Delete korrekt implementiert oder aus den Tests herausgenommen ist.

## Morgen fortsetzen: empfohlene nächste Schritte

1. `git diff` auf `../../../src/main/java/org/conetex` anschauen.
2. Prüfen, ob die alte `insertRecursiveNEW3(...)` / `repair(...)`-Logik komplett entfernt oder als Legacy stehen bleiben soll.
3. Falls Ziel saubere Variante C ist:
    - alte `blockedByRepair`
    - `blockedByInsert`
    - `passLockedForInsertBarrier`
    - alte synchronized-Reparaturmethoden
    - alte `rotateLeftNEW` / `rotateRightNEW`
      aufräumen oder klar als Legacy markieren.
4. Mehrfach-Loop für die wichtigsten Tests laufen lassen, idealerweise mit sauberem Maven-Zustand:

```powershell
cd "C:\PRO_GITHUB\com-conetex-datastructures"
mvn clean test -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertKeepsAllKeys
```

5. Danach ggf. mehrfach:

```powershell
cd "C:\PRO_GITHUB\com-conetex-datastructures"
for ($i = 1; $i -le 10; $i++) {
    Write-Host "RUN $i"
    mvn -q -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertKeepsAllKeys test
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
```

6. Wenn Stabilität weiter geprüft werden soll, auch:

```powershell
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates test
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertAlternatingWaitHighParallel test
mvn -Dtest=AvlTreeConcurrencyTest#concurrentMapInsertPerfHighParallelSpeed0MoreKeysBenchmark test
```

## Kurze Zusammenfassung für neuen Chat

User implementiert einen concurrent AVL Tree in Java. Ursprünglicher Insert lief über `insertRecursiveNEW3`, Repair über Parent-Referenzen. Es gab Sortierfehler und Livelocks durch races zwischen Insert und Rotation. Eine erste Variante-C-Umsetzung mit per-node `ReentrantReadWriteLock` erzeugte Deadlock, weil Repair mehrere Locks blockierend hielt. Danach wurde Repair so geändert, dass nur der erste Parent-Lock blockierend genommen wird und alle tieferen Locks per `tryLockWrite()` genommen werden; bei Konflikt wird freigegeben und retryt. `insertRecursiveNEW` nutzt jetzt `insertWithWriteLocks`, `findInTree` nutzt Read-Lock-Coupling. Mehrere Insert-Concurrency-Tests liefen grün.
```

Wenn du willst, kannst du morgen einfach diese Datei bzw. den Inhalt als Kontext geben mit:  
„Bitte lies `NOTES_COPILOT_SESSION.md` und setze an der Stelle weiter.“