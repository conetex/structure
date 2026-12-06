# Session-Handoff: Concurrent AVL ohne Read-Lock

Stand: 2026-10-24  
Repository: `com-conetex-datastructures`  
Branch-HEAD: `2754f2b` (`no read locks 1`, 2026-10-23 19:36:12 +0200)

## 1. Aktueller Workspace-Stand

Noch **nicht committed**:

```text
 M src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java
?? src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java.cleanup-backup
```

Diff der Produktionsdatei gegenüber `HEAD`:

```text
AvlTree2mfr2.java | 66 Zeilen geändert: 53 hinzugefügt, 13 entfernt
```

`AvlTree2mfr2.java.cleanup-backup` existierte bereits und wurde nicht verändert.

Die temporären Harness-Dateien liegen unter `target` und sind nicht versioniert:

- `target/ValueUpdateHarness.java`
- `target/value-update-harness/`

## 2. Ziel und Architekturentscheidung

Ausgangspunkt war ein Concurrent AVL Tree mit per Node selbst implementiertem Read-/Write-Lock auf Basis von:

- `synchronized (nodeLock)`
- `wait()` / `notifyAll()`
- Writer-/Upgrader-Präferenz
- Hand-over-hand Read-Locks beim Insert
- Write-Locks bei Child-Publikation, Rebalance und Rotation

Die selbstgebaute Read-Lock-Variante war etwa 30–50 % langsamer als die frühere `ReentrantReadWriteLock`-Variante und benötigte eine `IdentityHashMap<Thread, Integer>` für Reader-Holds.

Deshalb wurde ein neuer Insert-Pfad implementiert:

- Traversierung ohne Read-Locks
- optimistische Validierung über `structureVersion`
- Write-Locks nur für Mutation beziehungsweise Value-Update
- bestehende Rebalance-/Rotationslogik bleibt unter Write-Locks
- alter Read-Lock-Insert bleibt vorerst als Fallback erhalten

Aktiver Standardpfad:

```text
AbstractTree.insert(...)
  -> insertOptimistically(...)
```

Fallback:

```java
AvlTree2mfr2.AbstractTree.setUseOptimisticInsert(false);
```

Zurück zum optimistischen Pfad:

```java
AvlTree2mfr2.AbstractTree.setUseOptimisticInsert(true);
```

## 3. Optimistische Versionierung

Jeder `Node` besitzt:

```java
private volatile long structureVersion;
```

Semantik:

- gerade Version: optimistisch lesbarer, stabiler Zustand
- ungerade Version: strukturell relevanter Writer aktiv
- äußerster struktureller Write-Lock: gerade → ungerade
- letzter Unlock: ungerade → nächste gerade Version

Ein Reader liest die Version vor und nach seinem Snapshot. Dadurch erkennt er sowohl einen aktiven Writer als auch einen Writer, der vollständig zwischen beiden Prüfungen gelaufen ist. Ein einzelnes `volatile boolean isWriteLocked` hätte dieses ABA-/TOCTOU-Problem nicht gelöst.

Die optimistische Traversierung validiert:

- Root-Version
- Version des aktuellen Nodes
- erwartete Parent-Version
- exakte linke beziehungsweise rechte Parent-Child-Kante
- `child.parent == expectedParent`
- alle Annahmen erneut nach Erwerb des Write-Locks

Vor Mutation wird immer exklusiv gesperrt und erneut validiert.

## 4. Wichtiger gefundener Fehler und Fix

Der erste optimistische Entwurf validierte nur die Version des aktuellen Nodes. `AvlTreeConcurrencyInsertTest#b_concurrentMapInsertKeepsAllKeys` fand daraufhin einen echten Sortierfehler und einen fehlenden Key.

Fix:

- beim Abstieg wird `expectedParentVersion` mitgeführt
- außerdem `expectedLeft`, also die exakte erwartete Kante
- Parent-Version und Kante werden vor dem Abstieg und nach Write-Lock-Erwerb geprüft

Danach liefen die relevanten Insert-Tests wiederholt erfolgreich.

## 5. Aktuell uncommittete Retry-Diagnostik

Die generischen Backoff-Aufrufe im optimistischen Insert wurden für VisualVM in vier Kategorien getrennt. Alle delegieren unverändert an `Node.retryBackoff(retryCount)`:

- `retryRootBusy`
  - Root-Version ist ungerade
- `retryNodeBusy`
  - aktueller Node hat ungerade Version
- `retryEdgeChanged`
  - Root-/Parent-/Current-Version oder Parent-Child-Kante änderte sich während des Snapshots
- `retryAfterWriteValidation`
  - Validierung nach Write-Lock-Erwerb schlug fehl oder ein erwartetes `null`-Kind existiert inzwischen

Die Backoff-Strategie wurde noch nicht verändert:

```java
if ((retryCount & 63) == 0) {
    Thread.yield();
}
else {
    Thread.onSpinWait();
}
```

## 6. VisualVM-Ergebnisse

Vor Aufteilung der Retry-Ursachen:

```text
Node.retryBackoff                 609.350 ms Self-Time
Thread.yield                      609.350 ms Self-Time
rebalanceRepairWithWriteLocksImpl  52.548 ms Self-Time
waitForWriteLock                    4.784 ms Self-Time
unlockWrite                         2.359 ms Self-Time
```

Viele Worker waren `RUNNABLE` (grün), nicht überwiegend blockiert.

Nach Aufteilung:

```text
Node.retryBackoff                 55.738 ms
AbstractTree.retryRootBusy        33.769 ms
AbstractTree.retryNodeBusy        21.969 ms
```

`retryEdgeChanged` und `retryAfterWriteValidation` waren extrem selten.

Interpretation:

- Hauptkosten entstehen durch Nodes mit aktivem Writer, nicht durch fehlschlagende Kanten- oder Post-Write-Validierung.
- `Thread.yield()` beziehungsweise die Retry-Strategie ist der dominante Profilpunkt.
- Write-Lock-Wartezeit und `notifyAll()` sind vergleichsweise klein.

## 7. Versuch, False Invalidations allgemein zu entfernen

Es wurde versucht, `structureVersion` vom allgemeinen Write-Lock zu entkoppeln und nur während echter `parent`-/`left`-/`right`-Mutationen ungerade zu setzen.

Dafür waren kurzzeitig explizite Strukturphasen um Insert-Publikationen und alle vier Rotationen implementiert.

Dieser breite Ansatz war **nicht korrekt**. Der Shared-Queue-Test meldete:

```text
AVL-Balance-Fehler bei Knoten 300:
Linke Höhe = 2, Rechte Höhe = 0
```

Erkenntnis:

> Ein Rebalance-Write-Lock stabilisiert nicht nur Kanten. Seine ungerade Version verhindert auch, dass parallele Inserts während laufender Höhen- und Balanceentscheidungen durch denselben Bereich traversieren.

Der breite Rotations-/Strukturphasen-Umbau wurde vollständig zurückgenommen. Die Rotationimplementierungen entsprechen wieder dem Stand vor diesem Versuch.

Eine allgemeine Entfernung dieser Invalidierungen benötigt ein stärkeres Protokoll, beispielsweise separate Balance-/Repair-Epochen oder Reservierungen. Nur Kantenänderungen zu versionieren reicht nicht.

## 8. Sichere, aktuell uncommittete Teiloptimierung

Reine Value-Updates verändern weder Struktur noch Balance. Deshalb gibt es jetzt zwei exklusive Lock-Modi:

### Normaler `lockWrite()`

- exklusiv
- markiert `structureVersion` ungerade
- für Insert, Rebalance und Rotation

### Neuer `lockValueWrite()`

- ebenfalls exklusiv
- verändert `structureVersion` nicht
- ausschließlich im optimistischen `cmp == 0`-Pfad
- andere Inserts dürfen während eines Value-Updates optimistisch durch den Node traversieren
- zwei Updates desselben Nodes bleiben serialisiert

Dafür existiert:

```java
private boolean writeLockMarksStructure;
```

Reentranzfälle sind berücksichtigt:

- Value → Value: keine Versionsänderung
- Structural → Value: Version bleibt ungerade
- Value → Structural: Promotion; Version wird ungerade
- letzter Unlock erhöht die Version nur bei strukturellem Writer

Die Post-Lock-Validierung bei `cmp == 0` erwartet deshalb:

```text
current.structureVersion == currentVersion
```

Bei Child-Publikation bleibt es bei:

```text
current.structureVersion == currentVersion + 1
```

## 9. Testergebnisse

Nur Insert-Tests wurden verwendet; die sehr langen Rotationstests ausdrücklich nicht.

Erfolgreich gelaufen:

- `sequentialRoundRobinInsertKeepsAllKeysFast`
- `b_concurrentMapInsertKeepsAllKeys`, mehrfach
- `bb_concurrentMapInsertNeverUpdatesUniqueKeys`
- `concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates`
- `a0_concurrentMapInsertSharedQueueHighParallelFast2`, mehrfach

Temporärer Same-Key-Harness:

- 32 Threads
- 20.000 Updates pro Thread
- insgesamt 640.000 Updates auf denselben Key
- exaktes Ergebnis:

```text
Value update harness passed: 640000
```

Finaler Stand kompiliert erfolgreich mit:

```powershell
& 'C:\DEV\maven-coba-3.9.9-distributable\maven-3.9.9\bin\mvn.cmd' -q -DskipTests compile
```

IDE-Diagnostik enthält zahlreiche bestehende Warnungen, aber keine neuen Compilefehler.

## 10. Performance-Ergebnisse des optimistischen Inserts

Benchmark gegen `ConcurrentSkipListMap`, 4.000.000 Operationen, ohne Debugger ebenfalls bestätigt.

Beispiele:

```text
Heavy update, 64 Threads, hohe Kollision:
CSLM 2.157 ms | AVL 1.168 ms

Heavy update, 24 Threads, große Keyrange:
CSLM 7.707 ms | AVL 2.950 ms

Heavy create, 64 Threads, große Keyrange:
CSLM 2.719 ms | AVL 11.527 ms
```

Ergebnis:

- Updates sind teilweise deutlich schneller als `ConcurrentSkipListMap`.
- Create-lastige Szenarien bleiben wegen Insert, Höhenreparatur, Write-Locks und Rotationen langsamer.
- Gegenüber der früheren Read-Lock-Lösung ist die Create-Performance deutlich verbessert.

Die neue value-only Optimierung sollte vor allem Update-Szenarien weiter verbessern. Create-Retries werden dadurch voraussichtlich kaum reduziert.

## 11. Aktuelle offene Punkte

Empfohlene Reihenfolge beim Fortsetzen:

1. Aktuellen Stand erneut benchmarken:
   - Create und Update getrennt betrachten
   - VisualVM-Kategorien vergleichen
2. Prüfen, ob `retryNodeBusy`/`retryRootBusy` im Update-Szenario deutlich sinken.
3. Bei stabilen Ergebnissen aktuellen Stand committen.
4. Danach Backoff-Strategie separat experimentieren:
   - Yield zunächst alle 1.024 statt alle 64 Retries
   - 24 und 64 Threads vergleichen
   - erst später eventuell 4.096 oder kein Yield
5. Vor algorithmischen Änderungen Retry-Ursachen weiter getrennt beobachten.
6. Legacy-Read-Lock-Fallback und `IdentityHashMap` noch nicht entfernen, bis der optimistische Pfad langfristig stabil ist.
7. Allgemeine Rebalance-Invalidierungen nicht ohne neues Balance-/Repair-Protokoll entfernen.

## 12. Erwartete nächste Messung

In VisualVM getrennte Snapshots für:

- Heavy create
- Heavy update

Relevant:

- `retryRootBusy`
- `retryNodeBusy`
- `retryEdgeChanged`
- `retryAfterWriteValidation`
- `Thread.yield`
- `waitForWriteLock`
- `rebalanceRepairWithWriteLocksImpl`

Erwartung nach `lockValueWrite()`:

- Update: deutlich weniger Root-/Node-Busy-Retries
- Create: ungefähr unverändert

## 13. Status des früheren Wiederaufnahme-Prompts

Die in der früheren Fassung dieses Abschnitts gestellte Frage, ob jeder veraltete
Snapshot einen Neustart an der Root benötigt, wurde am 26. Oktober 2026 bearbeitet.
Die daraus entstandene lokale Recovery ist in den folgenden Abschnitten beschrieben.

## 14. Implementierte lokale Insert-Recovery

Geänderte Produktionsdatei:

```text
src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java
```

Relevante Bereiche im derzeitigen Arbeitsstand:

- `OptimisticInsertPosition`: ungefähr Zeilen 2769-2786
- `tryRecoveryPosition(...)`: ungefähr Zeilen 2788-2819
- `findRecoveryPosition(...)`: ungefähr Zeilen 2821-2838
- `insertOptimistically(...)`: ungefähr Zeilen 2860-3117
- `downRotationGeneration`: Feld ungefähr Zeile 82
- Inkremente in den vier Rotationspfaden: ungefähr Zeilen 2123, 2164, 2206/2213 und 2258/2262

Die Zeilennummern können sich durch spätere Edits verschieben; die Symbolnamen sind maßgeblich.

### 14.1 Gespeicherter Pfad

`insertOptimistically(...)` hält während des Abstiegs Snapshots für höchstens vier lokale
Recovery-Kandidaten:

1. `current`
2. `expectedParent`
3. `expectedGrandParent`
4. `expectedGreatGrandParent`

Für jeden gespeicherten Knoten wird die beim validierten Abstieg beobachtete
`downRotationGeneration` mitgeführt. `OptimisticInsertPosition` repräsentiert dagegen
nicht die ganze Kette, sondern nur einen bereits neu validierten Startpunkt mit seinem
aktuellen Parent, der Parent-Version, beiden relevanten Generationen und der exakten
Links-/Rechts-Kante.

### 14.2 Validierung eines Recovery-Kandidaten

`tryRecoveryPosition(...)` akzeptiert einen Kandidaten nur, wenn:

- er weder `null` noch `rootSentinel` ist,
- seine `structureVersion` gerade ist,
- seine `downRotationGeneration` noch dem alten Pfad-Snapshot entspricht,
- sein aktueller Parent verfügbar ist und eine gerade `structureVersion` besitzt,
- `candidate.parent == parent` gilt,
- exakt `parent.left == candidate` oder `parent.right == candidate` gilt,
- Candidate-Version, Candidate-Generation und Parent-Version nach dem Lesen der Kante
  unverändert geblieben sind.

Damit wird ein frischer, seqlock-artig validierter Parent-/Edge-Snapshot erzeugt.
Eine geänderte `structureVersion` gegenüber dem alten Snapshot disqualifiziert den
Kandidaten nicht grundsätzlich: Ein abgeschlossener Rebalance-Schreibvorgang ist lokal
unschädlich, solange der Knoten seit dem alten Pfadbeweis nicht nach unten rotiert wurde
und seine aktuelle Parent-Kante neu stabil validiert werden kann.

### 14.3 Bedeutung von `downRotationGeneration`

Ein Knoten, der nach unten rotiert, kann nicht ohne Weiteres als Startpunkt für denselben
Such-Key wiederverwendet werden: Sein neuer Teilbaum muss nicht mehr den gesamten früheren
Suchbereich enthalten. Deshalb wird seine Generation bei jeder solchen Rotation erhöht.

Ein unveränderter Generation-Wert bedeutet hier nicht, dass überhaupt keine Rotation
stattgefunden hat. Ein Knoten darf nach oben gewandert oder intern verändert worden sein.
Er darf trotzdem als Recovery-Anker dienen, wenn seine aktuelle Parent-Kante und die
Versionen erneut stabil gelesen wurden. Entscheidend unsicher ist das seit dem Snapshot
erfolgte Wandern nach unten.

### 14.4 Verhalten der Retry-Pfade

- Ändert sich nur `current.structureVersion`, bleibt aber seine gespeicherte
  `downRotationGeneration` gleich, darf derselbe Knoten lokal erneut gelesen werden.
- Hat sich auch die Generation geändert, wird `current` verworfen und bei seinen
  gespeicherten Vorfahren nach einem gültigen Anker gesucht.
- Bei geänderter Parent-Version oder verlorener exakter Parent-/Child-Kante werden
  `current`, Parent, Grandparent und Great-Grandparent der Reihe nach geprüft.
- Nach einer fehlgeschlagenen Write-Lock-Validierung wird dieselbe Generationregel
  ebenfalls angewendet.
- Während `current` selbst write-gelockt und deshalb ungerade ist, beginnt die Recovery
  bei den gespeicherten Vorfahren.
- Nur wenn kein Kandidat validiert werden kann, folgt weiterhin
  `continue retryInsertAtRoot`.

Root-Retry wurde somit nicht entfernt, sondern vom Standardverhalten zum sicheren
Fallback gemacht.

## 15. Korrektheitsgrenze der Vier-Ebenen-Recovery

Die Zahl vier ist ausschließlich ein begrenzter Fast Path und keine globale Aussage,
dass beliebige konkurrierende AVL-Rotationen immer nur vier Ebenen betreffen. Mehrere
nacheinander oder überlappend ausgeführte Rotationen können alle gespeicherten Kandidaten
ungültig machen. In diesem Fall wird nicht trotzdem lokal fortgesetzt, sondern an der
Root neu begonnen.

Die Argumentation setzt weiterhin voraus:

- Es gibt während dieses Pfads keine konkurrierende Löschung beziehungsweise kein
  Retire/Reclaim von Nodes.
- Alle Rotationen, bei denen ein Knoten nach unten wandert, erhöhen zuverlässig dessen
  `downRotationGeneration`.
- Parent-, Left- und Right-Updates bleiben innerhalb der vorhandenen strukturellen
  Versionierungs-/Lock-Phasen.
- Der Root-Sentinel bleibt der ultimative vertrauenswürdige Wiedereinstieg.

Bei Einführung konkurrierender Deletes wäre zusätzlich mindestens ein Removed-/Retired-
Zustand und ein geeignetes Lebenszeitprotokoll erforderlich.

## 16. Validierung der lokalen Recovery

Erfolgreich ausgeführt wurden:

- Maven-Compile
- `b_concurrentMapInsertKeepsAllKeys`
- `bb_concurrentMapInsertNeverUpdatesUniqueKeys`
- `concurrentMapInsertWithSlowValueFactoryKeepsAllKeysAndNeverUpdates`
- `a0_concurrentMapInsertSharedQueueHighParallelFast2` mehrfach, einschließlich fünf
  finaler Hochlastläufe
- die vollständige erlaubte Klasse `AvlTreeConcurrencyInsertTest`

Finaler Surefire-Bericht:

```text
Tests run: 23, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 375.0 s
```

Die vollständige Klasse überschritt zunächst das 300-Sekunden-Limit des aufrufenden
Terminals, lief im Surefire-Prozess aber weiter und wurde anschließend mit obigem
Ergebnis abgeschlossen.

Bewusst nicht ausgeführt wurden die sehr langen separaten Rotationstestklassen.
`git diff --check` ist für `AvlTree2mfr2.java` sauber. Die Handoff-Datei selbst hatte
vor dieser Aktualisierung bereits einzelne Whitespace-Stellen aus dem alten Prompt;
diese wurden beim Ersetzen des Abschnitts entfernt.

## 17. Noch nicht gemessene Eigenschaften

Die Tests bestätigen den aktuellen Stand innerhalb der Insert-Testabdeckung, aber noch
nicht den erwarteten Performancegewinn. Insbesondere wurde nach Einbau der lokalen
Recovery noch nicht separat gemessen:

- Anzahl erfolgreicher lokaler Recoveries gegenüber Root-Fallbacks
- CPU-Zeit in `retryRootBusy`, `retryNodeBusy`, `retryEdgeChanged` und
  `retryAfterWriteValidation`
- Heavy-create Durchsatz gegenüber Commit `d165293`
- Auswirkungen der zusätzlichen vier Generation-Snapshots und der nur im Fehlerpfad
  erzeugten `OptimisticInsertPosition`-Objekte

`retryEdgeChanged` und `retryAfterWriteValidation` waren vor diesem Umbau selten. Es ist
daher möglich, dass die lokale Recovery korrekt ist, aber im bisherigen Benchmark nur
einen begrenzten Gesamteffekt hat. Das muss gemessen und darf nicht angenommen werden.

## 18. Aktueller Git-/Workspace-Stand

Zum Zeitpunkt dieses Handoffs:

```text
HEAD: d165293 (noReadLocks, origin/noReadLocks) do sync not wait

 M SESSION_HANDOFF_2026-10-24.md
 M src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java
?? src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java.cleanup-backup
```

Die lokale Recovery ist noch nicht committed. Die Backup-Datei wurde nicht verändert.
Vor einem Restore oder Checkout unbedingt den Diff von `AvlTree2mfr2.java` sichern.

Der Produktionsdiff gegenüber `HEAD` umfasste bei der letzten Prüfung ungefähr:

```text
209 Zeilen Diff: 193 Einfügungen, 16 Löschungen
```

## 19. Empfohlene nächste Schritte

1. Aktuellen Stand committen oder zunächst als separaten Patch sichern.
2. Vor weiterer Algorithmusänderung Recovery-Diagnostik ergänzen, zum Beispiel getrennt:
   - Recovery auf `current`
   - Recovery auf Parent/Grandparent/Great-Grandparent
   - Recovery gescheitert, Root-Fallback
3. Heavy-create und Heavy-update getrennt ohne Debugger benchmarken.
4. Dieselben Szenarien in VisualVM vergleichen; besonders Root-/Node-Busy und
   `Thread.yield` beobachten.
5. Bei unveränderter oder schlechterer Performance prüfen, ob Objektallokation im seltenen
   Recovery-Pfad relevant ist; nicht vor der Messung mikrooptimieren.
6. Weitere vom Benutzer ausgeführte BST-/AVL-Invarianten- und Langzeittests abwarten.
7. Separate Rotationstestklassen weiterhin nur bewusst starten, da sie sehr lange laufen.
8. Legacy-Read-Lock-Fallback, `IdentityHashMap` und Root-Fallback noch nicht entfernen.

## 20. Neuer Wiederaufnahme-Prompt

Für eine neue Session:

> Lies `SESSION_HANDOFF_2026-10-24.md` vollständig und prüfe anschließend Git-Status und
> Diff von `AvlTree2mfr2.java`. Der uncommittete Stand implementiert in
> `insertOptimistically` eine generation-aware lokale Recovery über current, parent,
> grandparent und great-grandparent. Ein Kandidat darf nur wiederverwendet werden, wenn
> seine gespeicherte `downRotationGeneration` unverändert ist und seine aktuelle
> Parent-/Child-Kante mit stabilen geraden `structureVersion`-Snapshots validiert wurde;
> andernfalls bleibt Root-Retry der Fallback. `AvlTreeConcurrencyInsertTest` ist vollständig
> mit 23/23 Tests durchgelaufen. Als Nächstes bitte keine weitere Algorithmusänderung
> vornehmen, sondern zunächst Recovery-Erfolg versus Root-Fallback instrumentieren und
> danach Heavy-create/Heavy-update benchmarken. Verwende für die anfängliche Validierung
> weiterhin ausschließlich `AvlTreeConcurrencyInsertTest`; starte die langen
> Rotationstestklassen nur nach ausdrücklicher Absprache.
