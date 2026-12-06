# Session Handoff: KI-AVL-001 — Fix der residualen Unbalance nach Doppelrotation

**Stand:** 2026-11-13
**Projekt:** `com-conetex-datastructures`
**Primärdatei:** `../../../../src/main/java/org/conetex`
**Status:** Ursache identifiziert und behoben. Aufräumarbeiten und Dokumentation offen.

---

## 1. Kurzfassung

Die Ursache von `KI-AVL-001` ist gefunden und behoben.

**Der Defekt:** Bei einer Doppelrotation ist der **innere Enkel** die Drehachse. Seine
AVL-Validität ist Voraussetzung dafür, dass die Rotation höhen- und balancekorrekt
ist. Diese Voraussetzung wurde nirgends geprüft. Unter Nebenläufigkeit kann der
innere Enkel temporär unbalanciert sein (publiziertes, noch nicht propagiertes
Insert). Die Rotation läuft dann auf undefinierter Eingabe und hinterlässt einen
Knoten mit `|balance| >= 2` bei konsistenter gespeicherter Höhe.

**Der Fix:** Vor einer Doppelrotation prüfen, ob der innere Enkel valide ist. Wenn
nicht: nicht rotieren, sondern zu ihm absteigen und ihn zuerst reparieren.

Nach dem Fix: 10 Wiederholungen von
`a1_concurrentMapInsertSharedQueueHighParallelFastMulti3` ohne Balance-Fehler.
Performance unverändert (Details in Abschnitt 6).

---

## 2. Der Weg zur Diagnose (für das Verständnis wichtig)

Drei Hypothesen wurden geprüft und verworfen oder relativiert:

| Hypothese | Ergebnis |
|---|---|
| Residuale Unbalance nach Rotation nachträglich einsammeln | Symptombehandlung, verworfen |
| Richtungsunterdrückung ist die Ursache | **Fehldiagnose**, siehe Abschnitt 5 |
| Insert-Pfad propagiert Höhen nicht | widerlegt durch Experiment |
| Repair-Loop bricht Aufstieg zu früh ab | nicht belegbar, Messung war Rauschen |

**Methodischer Hinweis:** Die Durchläufe-bis-Fehler (1 → 7 → 25 → 36) wurden
zeitweise als Fortschrittsmaß interpretiert. Das ist bei einer geometrisch
verteilten Größe mit Einzelmessungen **nicht zulässig**. Künftig: mehrere Läufe
pro Variante, Median betrachten.

**Was tatsächlich zum Ziel führte:** eine Instrumentierung in
`rebalanceWithLockedChildren`, die Balance vor und nach der Rotation vergleicht
und bei Verschlechterung die Entscheidungsgrundlage ausgibt:

```
WORSE-R key=32465 before=2 after=3 right=32476 rightHeight=5 rl=4 rr=3
        doubleRotation=true curL=3 curR=0 curParent=32470
```

Daraus ableitbar: `right` war valide (Balance +1, Höhe konsistent), die
Precondition auf dem schweren Kind griff also korrekt. Der innere Enkel
`right.left` hatte Höhe 4 bei Kindern 0 und 3, also **Balance −3** — bei
konsistenter gespeicherter Höhe `max(0,3)+1 = 4`. Keine Höhenprüfung hätte das
gefunden.

---

## 3. Der implementierte Fix

In `rebalanceWithLockedChildren`, jeweils nach der bestehenden Precondition auf
dem schweren Kind und vor dem Rotationsaufruf.

**Rechter Zweig:**

```java
if (rl > rr) {
    Node<K, V> innerGrandchild = right.left;
    int gl = heightOf(innerGrandchild.left);
    int gr = heightOf(innerGrandchild.right);
    if (gl - gr > 1 || gl - gr < -1
            || Math.max(gl, gr) + 1 != innerGrandchild.height) {
        return innerGrandchild;
    }
}
```

**Linker Zweig:**

```java
if (lr > ll) {
    Node<K, V> innerGrandchild = left.right;
    int gl = heightOf(innerGrandchild.left);
    int gr = heightOf(innerGrandchild.right);
    if (gl - gr > 1 || gl - gr < -1
            || Math.max(gl, gr) + 1 != innerGrandchild.height) {
        return innerGrandchild;
    }
}
```

`innerGrandchild` ist nie `null`: `rl > rr >= 0` impliziert `rl >= 1`.

**Rückgabewert-Semantik:** `rebalanceWithLockedChildren` und
`lockChildrenAndRebalance` geben jetzt `Node<K,V>` zurück statt `void`.
`null` = Rotation wurde ausgeführt oder war nicht nötig.
Non-null = **es wurde nicht rotiert**, der Repair muss zu diesem Knoten absteigen.

Im Repair-Loop:

```java
Node<K, V> descendTo = lockChildrenAndRebalance(parent, current, incomingRepairDirection, "i");
...
if (descendTo != null) {
    descending = true;
    nextToBalance = descendTo;
} else if (actualCurrentHeight != current.height
        || actualCurrentBalance > 1 || actualCurrentBalance < -1) {
    nextToBalance = current;
} else {
    // bestehende Kaskade currentParent -> parent -> null
}
```

und am Schleifenende:

```java
if (descending) {
    incomingRepairDirection = REPAIR_DIRECTION_NONE;
} else if (nextToBalance != null) {
    // bestehende Richtungsableitung
}
```

**Warum lock-sicher:** Es wird nicht innerhalb der Rotation repariert, sondern der
Knoten wird normaler `current` der nächsten Schleifeniteration. Dort werden
`parent` neu aus `current.parent` abgeleitet, Locks in etablierter Reihenfolge
genommen und `isDirectChild(...)` validiert. Bei zwischenzeitlicher Verschiebung
greift der vorhandene `PARENT_RELATION_RETRY`-Pfad. Keine neue Lock-Reihenfolge,
kein Deadlock-Risiko. Die Terminierung ist durch die Baumhöhe begrenzt.

**Zusätzlich implementiert** (wirkt ergänzend, war aber nicht hinreichend):
Precondition auf dem schweren Kind selbst, gleiche Struktur:

```java
if (rl - rr > 1 || rl - rr < -1 || Math.max(rl, rr) + 1 != right.height) {
    return right;
}
```

---

## 4. Offene Entscheidung: Richtungsunterdrückung

Aktuell ist sie **wieder eingebaut** (Stand der letzten Messung).

Ursprüngliche Absicht: verhindern, dass ein Thread ein Ungleichgewicht repariert,
das ein anderer verursacht hat. Implementiert als:

```java
if (incomingRepairDirection <= REPAIR_DIRECTION_NONE && ... balance > 1)
else if (incomingRepairDirection >= REPAIR_DIRECTION_NONE && ... balance < -1)
```

**Befund:** Nach dem Enkel-Fix ist sie korrektheitsneutral. Mit und ohne
Unterdrückung traten in 10 bzw. 20 Multi3-Wiederholungen keine Balance-Fehler auf.
Sie erzeugt zwar weiterhin temporär invalide Knoten, aber niemand rotiert mehr
durch sie hindurch.

**Argumente für Entfernen:**
- `KI-AVL-003` (stale direction) wird gegenstandslos
- ein Konzept und ein Zustandsfeld weniger im Repair-Loop
- vier charakterisierende Tests können entfallen statt umgeschrieben zu werden
- der ursprüngliche Zweck ist architektonisch nicht erreichbar: der Repair läuft
  über `current.parent` auf dem *aktuellen* Pfad und trifft zwangsläufig fremde Knoten

**Argumente für Behalten:**
- kleineres Diff
- ursprüngliche Entwurfsabsicht bleibt im Code sichtbar

**Performance ist kein Argument** (siehe Abschnitt 6).

---

## 5. Korrektur einer Fehldiagnose

In `solvedKI001-CONCURRENT_RIGHT_LEFT_ROTATION.md` und in früheren
Sessionnotizen wurde die Richtungsunterdrückung als Ursache benannt. **Das ist
falsch.** Sie war nur *eine* Quelle für temporär invalide Knoten; die zweite
(publiziertes, nicht propagiertes Insert) existiert unabhängig davon.

Geheilt hat ausschließlich die Precondition auf dem inneren Enkel. Das Entfernen
der Richtungsunterdrückung hat lediglich den deterministisch reproduzierten Pfad
unterbrochen — die Produktionsfehler in Multi3 blieben bestehen.

Diese Korrektur gehört in die Known-Issue-Datei.

---

## 6. Performance

### Topic1TraversalStateBenchmark (3 Läufe je Variante, Mio. ops/s, Median)

| Szenario | MIT | OHNE |
|---|---|---|
| S1 (1T) | 0,378 | 0,367 |
| S2 (64T low) | 1,434 | 1,573 |
| S3 (64T high) | 4,348 | 5,337 |
| S4 (prefilled) | 7,324 | 7,059 |

### AvlTreePerformanceTest (4 Läufe je Variante, AVL-Spalte, ms, Median)

| Szenario | MIT | OHNE |
|---|---|---|
| HC 64T create | 1023 | 951 |
| HC 64T update | 504 | 528 |
| HC 24T create | 786 | 826 |
| HC 24T update | 509 | 478 |
| HC 1T create | 3502 | 3596 |
| HC 1T update | 2174 | 2383 |
| LC 64T create | 2922 | 2974 |
| LC 64T update | 1169 | 1017 |
| LC 24T create | 2733 | 2862 |
| LC 24T update | 1048 | 1058 |
| LC 1T create | 10700 | 11062 |
| LC 1T update | 4733 | 4871 |

**Bewertung:** Das Vorzeichen wechselt beliebig, auch bei 1 Thread — wo die
Unterdrückung praktisch nie greifen kann. Die ±5–10 % sind dort definitionsgemäß
Rauschen und damit auch in den parallelen Szenarien nicht interpretierbar.

Das direkt vergleichbare Paar (64T, 4M ops, keyRange 400k, kein Prefill) zeigt in
Topic1 S3 −19 % für OHNE, in AvlPerf nur −7 %. Richtung konsistent, Betrag
deutlich kleiner. Eine frühere Aussage von +23 % für OHNE beruhte auf drei
Messungen und war überzogen.

**Fazit:** Keine Regression gegenüber dem Ausgangsstand — das war die
Anforderung, und sie ist erfüllt. Ein schwacher Vorteil für OHNE im
insert-lastigen High-Contention-Fall ist plausibel, aber nicht belastbar
nachgewiesen.

---

## 7. Aktuell im Code enthaltene Instrumentierung

Diese ist **nicht produktionsreif** und muss vor dem Abschluss entfernt werden:

```java
// in rebalanceWithLockedChildren, beide Zweige
int before = Math.abs(heightOf(current.left) - heightOf(current.right));
int rhBefore = right.height;
rebalanceRightHeavyLocked(parent, current, right);
int after = Math.abs(heightOf(current.left) - heightOf(current.right));
if (after > before) {
    System.err.println("WORSE-R key=" + current.key + " ...");
}
```

**Bekannte Messungenauigkeit:** `after` wird gelesen, nachdem
`rebalanceRightHeavyLocked` seine Kind- und Enkel-Locks im `finally` freigegeben
hat. Ein fremder Thread kann den Teilbaum in diesem Fenster verändern. Vereinzelte
`WORSE`-Meldungen mit unmöglichen Werten (z. B. `curL=4` bei innerem Enkel der
Höhe 2) sind deshalb Messartefakte, kein Defekt.

Wer die Instrumentierung schärfen will, muss die Messung **in**
`rebalanceLeftHeavyLocked` / `rebalanceRightHeavyLocked` verlegen, vor die
`finally`-Freigabe der Enkel-Locks.

---

## 8. Tests: aktueller Zustand

### Durch den Fix gegenstandslos geworden

Diese Tests pausieren einen Repair über den Unterdrückungs-Hook
(`incomingRepairDirection != 0`, keine Rotation, `nextToBalance == current`).
Bei entfernter Unterdrückung feuert der Hook nie, `awaitOrFail` läuft nach 10 s
in ein Timeout:

```
rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode
oppositeDirectionRepairRetriesUnrestrictedAtSameUnbalancedNode
unexpectedRelationshipCarriesStaleDirectionButRetriesUnrestricted
foreignRotationBetweenSuppressedAttemptAndRetryReevaluatesMovedNode
relationRetryPreservesRepairOfUnbalancedReplacementAncestor
```

Mit wieder eingebauter Unterdrückung laufen sie vermutlich wieder — das wurde
nach dem Enkel-Fix **nicht erneut geprüft**.

Behandlung je nach Entscheidung aus Abschnitt 4:

- **Unterdrückung bleibt:** Tests erneut laufen lassen; vermutlich grün.
- **Unterdrückung entfällt:** Tests entfernen oder auf das neue Verhalten
  umschreiben. Für `rightLeftRotation...` bietet sich an, den Startbaum zu
  behalten, die Pausierung zu streichen und nur die Endinvarianten zu prüfen:

```java
map.repairNodeForTest(innerRight);
assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
assertNoBalanceFactorTwo(map.getInternalRootForTest());
assertParentLinks(map.getInternalRootForTest(), map.rootSentinel);
AvlTreeValidator.validateTree(map);
```

### Schwäche im Testdesign

Die Hooks koppeln an Implementierungsdetails der Repair-Entscheidung. Bei
Änderungen an `rebalanceWithLockedChildren` hängen solche Tests stumm in Timeouts,
statt klar zu scheitern. Künftige Interleaving-Tests sollten bei nicht gefeuertem
Hook eine aussagekräftige Meldung liefern
(„hook never fired — suppression path may no longer exist").

---

## 9. Tracing: Brauchbarkeit

Der eingebaute Trace (`-Davltree.repairTrace=true`) ist für Multi3 **nicht
brauchbar**:

- `repairTrace` fasst 131 072 Events, `rotationTrace` 16 384 — bei mehreren
  Millionen Inserts über 42 Teilläufe sind die Ringpuffer zum Validierungszeitpunkt
  längst mehrfach überschrieben.
- `traceRotation(...)` wird **nur** in `rotateRightLeftLocked` aufgerufen.
  Left-Right sowie die einfachen Rotationen erscheinen gar nicht im Rotationspuffer.

Brauchbar waren allein `FAILED_NODE` und `PARENT_CHAIN`, weil diese zum
Fehlerzeitpunkt direkt aus dem Baum gelesen werden.

**Empfehlung für künftige Fehlersuche:** gezielte Fail-Fast- oder
Vorher/Nachher-Instrumentierung an der verdächtigen Stelle statt Ringpuffer-Tracing.
Das hat in dieser Session innerhalb von zwei Läufen zum Ziel geführt, nachdem
Tracing über mehrere Runden nichts hergab.

---

## 10. Offene Punkte

1. **Entscheidung Richtungsunterdrückung** (Abschnitt 4). Rein konzeptionell, nicht
   durch Messung erzwungen.
2. **Instrumentierung entfernen** (Abschnitt 7).
3. **Tests bereinigen** (Abschnitt 8) — abhängig von Punkt 1.
4. **`KI-AVL-001-...md` aktualisieren**: Ursache korrigieren (innerer Enkel statt
   Richtungsunterdrückung), Fehldiagnose aus Abschnitt 5 festhalten, Status auf
   behoben setzen.
5. **Tote Parameter aufräumen** in separatem Commit: `incomingRepairDirection` und
   `info` in `lockChildrenAndRebalance` / `rebalanceWithLockedChildren`, falls die
   Unterdrückung entfällt.
6. **Belastbarkeit erhöhen**: Multi3 über 100+ Durchläufe, idealerweise auf anderer
   Hardware. 10 Läufe liegen in derselben Größenordnung wie die früheren
   Fehlerabstände (1, 7, 25, 36) und sind noch kein Beweis.
7. **`KI-AVL-002`** (möglicher Double-Unlock in Invariant-Mismatch-Zweigen) bleibt
   unverändert offen.

---

## 11. Empfohlene Validierungsreihenfolge vor dem Commit

1. `mvn compile`
2. `AvlTreeTest` (11 Tests)
3. `AvlTreeConcurrentInsertRotationInterleavingTest` — vollständig, mit bewusster
   Behandlung der fünf Tests aus Abschnitt 8
4. `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3`, mehrfach wiederholt
5. `b_concurrentMapInsertKeepsAllKeys`, `bc_concurrentMapSizeInvariants`
6. `Topic1TraversalStateBenchmark`, gepaart gegen HEAD
7. `AvlTreeImplementationsPerformance`

---

## 12. Lokale Artefakte, nicht committen

```text
do_not_lock_on_balance___.patch
local-repository/
AvlTree2mfr2.java.cleanup-backup
trace.log
trace-relevant.log
```

Benchmark-Harness und `../../../legacy/BENCHMARK_TOPIC1.md` sind dagegen absichtlich versioniert.