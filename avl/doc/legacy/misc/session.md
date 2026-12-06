Ja — in diesem Ask-Modus kann ich die Datei nicht direkt anlegen, aber hier ist der fertige Inhalt für `NOTES_COPILOT_SESSION.md`, den du morgen als Kontext verwenden kannst.

```markdown
# NOTES_COPILOT_SESSION.md

Datum: 2026-09-08  
Projekt: `C:\PRO_GITHUB\com-conetex-datastructures`  
Hauptdatei: `src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java`  
Wichtiger Test: `src/test/java/org/conetex/runtime/instrument/collection/AvlTreeConcurrencyTest.java`

## Ausgangslage

Es geht um eine experimentelle concurrent AVL-Tree-Implementierung in Java: `AvlTree`.

Der Baum verwendet Parent-Referenzen. Inserts liefen ursprünglich über:

- `insertRecursiveNEW3(...)`
- danach `repair(...)` über Parent-Referenzen nach oben
- Rotationen sollten nicht global blockieren
- Ziel: hohe Parallelität bei Inserts

Problem vor der Session:

- Unter massivem Multithreading wurden AVL-/BST-Invarianten verletzt.
- Teilweise war der Baum zwar balanciert, aber nicht korrekt sortiert.
- Knoten waren physisch noch im Baum, aber über `findInTree(key)` nicht mehr auffindbar.
- Es gab Livelocks/Deadlocks rund um:
    - `passLockedForInsertBarrier`
    - `blockedByRepair`
    - `blockedByInsert`

## Analyse der ursprünglichen Fehler

Wichtige gefundene Probleme:

1. `blockedByRepair` und `blockedByInsert` waren kein atomar gekoppeltes Protokoll.
2. `passLockedForInsertBarrier()` wartete/spinnte potentiell während Monitore gehalten wurden.
3. `insertRecursiveNEW3(...)` konnte nach einer Rotation in einen inzwischen verschobenen Teilbaum weiterlaufen.
4. Lock/Unlock von `blockedByInsert` war nicht sauber paarig mit `try/finally` abgesichert.
5. Es gab konkrete Bugs:
    - im linken Repair-Zweig wurde zeitweise `thizChild.blockedByRepair = false` gesetzt, obwohl vermutlich `true` nötig
      war.
    - in einem rechten Repair-Zweig fehlte zeitweise ein Reset von `thiz.blockedByRepair = false`.
6. Die Annahme „eine Rotation pro Insert reicht“ gilt sequentiell, aber nicht automatisch bei parallel laufenden Inserts
   mit entkoppeltem Repair über Parent-Referenzen.

## Erste vorgeschlagene Variante C

Es wurde versucht, pro Node ein `ReentrantReadWriteLock` einzuführen.

Neue/angepasste Konzepte:

- `Node.nodeLock`
- `lockRead()`
- `unlockRead()`
- `lockWrite()`
- `unlockWrite()`
- `tryLockWrite()`
- `heightOf(...)`
- `recalculateHeightLocked()`

Der öffentliche Insert-Pfad wurde umgestellt:

- `AbstractTree.insertRecursiveNEW(...)`
    - ruft nun `insertWithWriteLocks(...)`
    - danach `Node.repairWithWriteLocks(...)`

Der Read-Pfad wurde ebenfalls angepasst:

- `AbstractTree.findInTree(...)`
    - nutzt lock-coupled Read-Locks

## Deadlock in erster Variante-C-Umsetzung

Die erste Umsetzung erzeugte einen Deadlock.

Ursache:

Repair hielt mehrere Write-Locks gleichzeitig und wartete blockierend auf tiefere Locks:

```text
parent.lockWrite()
current.lockWrite()
left.lockWrite()
right.lockWrite()
...
```

Deadlock-Szenario:

```text
Repair hält parent/current und wartet auf child
Insert hält child oder läuft in diesem Subtree
Insert/anderer Repair braucht wiederum einen von Repair gehaltenen Lock
```

Dadurch konnte ein Zyklus entstehen.

## Korrektur des Deadlocks

Die Deadlock-Korrektur bestand darin:

- Insert läuft weiterhin lock-coupled top-down mit Write-Locks.
- Repair nimmt nur den ersten Parent-Lock blockierend.
- Alle weiteren Locks im Repair werden per `tryLockWrite()` genommen.
- Wenn ein Lock nicht sofort verfügbar ist:
    - bereits genommene Locks werden freigegeben
    - Repair retryt
    - kein blockierendes Warten unter gehaltenen Multi-Locks

Zusätzlich wurde ein kleines Backoff eingebaut:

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

Wichtig: In der ersten `tryLock`-Korrektur gab es kurz einen Lock-Leak, wenn z. B. der erste Kind-Lock erfolgreich war, aber der zweite `tryLock` fehlschlug. Das wurde danach korrigiert: bei jedem `tryLock`-Fehlschlag werden vorher in derselben Methode erworbene Locks freigegeben.

## Aktuelle zentrale Methoden in `../../../src/main/java/org/conetex`

Wichtige neue/geänderte Stellen:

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