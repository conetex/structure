# Optimierungsplan: Insert-Retries vermeiden, Repair-Pfad verkürzen

> Ist-Analyse und Begründungen: [`optimize-docu.md`](optimize-docu.md). Zeilenangaben beziehen sich auf `AvlTree2mfr2.java` @ `86032bb` (Branch `011-optimize`).

## 0. Zusammenfassung

Es gibt zwei weitgehend unabhängige Hebel.

**Hebel 1 – Gültigkeit über Schlüsselbereiche statt über Versionen der Nachbarn** (Ziele 1, 2, 3, 5)

- Eine Traversierungsposition ist gültig, solange ihr Knoten nicht geschrumpft ist (`downRotationGeneration` unverändert).
- `structureVersion` wird zum lokalen Seqlock für die Kindzeiger *eines* Knotens. Sie ist nur noch ungerade, während sich diese Zeiger oder der Range ändern.
- Das ist theoretisch gut begründet. Risiko: ein früher gescheiterter, vermutlich durch KI001 verfälschter Versuch (2026-10-24).

**Hebel 2 – Repair-Pflichten explizit machen** (Ziel 4)

- Option A (inkrementell): Lecks schließen, Pflichten-Stack, dann Early Exit.
- Option B (Neuentwurf): kritisches Segment nach Knuth top-down sperren. Publikation und Repair werden atomar; höchstens eine Rotation pro Insert per Konstruktion.

**Reihenfolge:** messen → Versionshygiene → Range-basierte Traversierung → Lecks schließen → Early Exit → optional Prototyp für Option B.

| Ziel | Maßnahmen | erwartbar | Sicherheit |
|---|---|---|---|
| 1 Root-Retry | V1–V4, T4 | Root-Neustart nur, wenn alle gespeicherten Vorfahren geschrumpft sind; Spin an `rootSentinel` nur während einer Wurzelrotation | hoch (Theorie); Effektgröße unbekannt |
| 2 Version | V1–V5 | Bumps nur bei Zeigeränderung oder Range-Schrumpfung; Fenster ohne Warten und ohne Benutzercode | hoch; Re-Validierung wegen 2026-10-24 nötig |
| 3 Retry ohne Änderung | V1–V3, T2, T3 | Klasse U3 entfällt | hoch |
| 5 Retry bei irrelevanter Änderung | T1, T2, T4 | Klasse U5 entfällt; es bleiben N und kurzes W | hoch |
| 4 Repair-Abbruch | Option A (O1–O5) | ohne Interferenz Pfad bis S, ≤ 1 Rotation; unter Interferenz bleibt Adoption | mittel (KI003-Historie, Testvertrag „Heilen“) |
| 4 Repair-Abbruch | Option B | ≤ 1 Rotation pro Insert per Konstruktion | Konzept tragfähig; Implementierungs- und Performance-Risiko offen |

Retry-Klassen (N, W, U3, U5, R) und Rotationsrollen (P, C, H, Pivot, Transfer) sind in `optimize-docu.md`, Abschnitt 1 definiert.

## 1. Messgrößen

| ID | Größe | Quelle |
|---|---|---|
| M1 | Root-Neustarts pro Insert (`continue retryInsertAtRoot`), nach Auslöser | Analyse-Zähler (Phase 0) |
| M2 | lokale Recoveries pro Insert, nach Anker-Ebene | Analyse-Zähler |
| M3 | Retries pro Insert nach Klasse N/W/U3/U5; Generation des aktuellen Knotens geändert = N, sonst U | Analyse-Zähler |
| M4 | Version-Bumps pro Insert, nach Stelle und Ergebnis (Rotation, Höhenkorrektur, Abstieg, Publikation erfolgreich/fehlgeschlagen) | Analyse-Zähler |
| M5 | Repair-Iterationen pro Publikation; Fast-Path-Aufstiege; Anteil der Läufe bis zur Wurzel | test-only über `TestNode.repairLocalIteration` |
| M6 | Rotationen pro Insert; Verhältnis zu einem sequentiellen Replay derselben Schlüsselmenge | Rotation-Hook und Replay |
| M7 | Abstiege (KI001) und Retries pro Repair | test-only |
| M8 | Durchsatz `single-create`, `parallel-create`, `parallel-replace`, `parallel-atomic-update` | `benchmark-commits` |

## 2. Neue Leitinvarianten

- **I1 Range.** Eine Position (Knoten X, Generation g) ist gültig, solange `X.downRotationGeneration == g`.
  - Die Generation steigt genau für Knoten, deren Range schrumpft (C immer, H bei Doppelrotation), und nur innerhalb ihres Schreibfensters.
  - Das gilt heute bereits (1012, 1056, 1103/1110, 1160/1164).
- **I2 Seqlock.** `X.structureVersion` ist genau dann ungerade, wenn Kindzeiger von X geschrieben werden oder die Generation von X steigt. Höhen und `parent`-Zeiger brauchen keine Markierung.
- **I3 Ownership unverändert.** Wer welches Feld schreiben darf, bleibt wie heute:
  - Links eines Knotens nur unter seiner exklusiven Structure-Ownership;
  - Top-down-Reihenfolge;
  - Relationsprüfung nach jeder blockierenden Akquisition.
- **I4 Pflicht.** Wer Höhe oder Kindzeiger von X schreibt, prüft den Parent von X unter Lock oder setzt dort fort. Pflichten werden nie implizit fallen gelassen.
- **I5 Stopp.** Ein Repair darf enden, wenn seine Pflichtmenge leer ist – nicht aufgrund eines lokalen Zustands (KI003 bleibt gültig).

## 3. Maßnahmen

### 3.1 Ziel 2 – Strukturversion führen

**V1 Publikation: erst stabil sperren, nur zum Zeigerschreiben markieren.**

- `lockStructureStable()` statt `lockStructureWrite()` (1636; analog 1513 für den ersten Insert).
- Validieren; bei Fehlschlag Unlock ohne Bump.
- ValueFactory unter exklusiver, aber versionsstiller Ownership.
- Dann `lockedMarkStructureOn()` → `publishChildLocked` → `lockedMarkStructureOff()`.
- Die Validierung erwartet dann `version == v` statt `v + 1` (oder T2).

Wirkung:

- Fehlgeschlagene Versuche erzeugen keine Kaskade mehr.
- Benutzercode liegt nicht mehr im Schreibfenster.
- Exactly-once und der wechselseitige Ausschluss mit Repair bleiben. Die Factory-Fallen der Tests blockieren Repairs weiterhin, weil Repairs auf **Ownership** warten, nicht auf die Version.
- Der `ChildPublishedTestHook` läuft weiterhin im markierten Fenster, solange der Aufrufer um `publishChildLocked` markiert.

**V2 Repair-Lock-Set versionsstill sperren.**

- Kinder, Enkel und Pivot-Kinder per `lockStructureStable()` statt `lockStructureWrite()` (539–865).
- Unmittelbar vor `rotate*Locked` – nachdem alle Locks gehalten und die Inputs validiert sind – genau die Knoten markieren, deren Kindzeiger sich ändern oder deren Range schrumpft:
  - Einfachrotation: P, C und H (H konservativ, weil sich sein Kindzeiger ändert);
  - Doppelrotation: P, C, H und Pivot.
- Direkt nach der Rotation Mark-off.
- Nie markiert: leichtes Kind, äußerer Enkel, Transfer-Teilbäume.

**V3 P und C nicht vor der Entscheidung markieren.**

- `lockedMarkStructureOn` (490/491) und `lockedMarkStructureOff` (493/494) entfallen an dieser Stelle; die Markierung wandert in die Rotationszweige (V2).
- Reine Höhenkorrektur und Abstieg markieren gar nicht mehr.
- Schreibfenster enthalten damit weder Warten auf Locks noch Benutzercode.

**V4 `rootSentinel`.** Folgt aus V1–V3: ungerade nur beim ersten Insert und beim Schreiben des Wurzelzeigers einer Wurzelrotation.

**V5 Invariante absichern.**

- I2 als Javadoc an `structureVersion` und an den Rotationsmethoden festhalten.
- Im Testmodus prüfen, dass jeder Knoten, dessen Kindzeiger in `rotate*Locked` oder `publishChildLocked` geschrieben wird, ungerade ist. Das geht per Override in `TestNode` ohne Produktionskosten.

**Korrektheitsargument.**

- V1–V3 ändern nur, *welche optimistischen Leser* invalidiert werden, **nicht**, wer schreiben darf (I3).
- Ein Leser kann nur auf zwei Arten geschädigt werden:
  - (a) er liest einen Kindzeiger, während dieser sich ändert;
  - (b) sein Knoten schrumpft.
  
  Beides bleibt markiert.
- Das gilt auch für das heutige Traversierungsprotokoll: Ändert sich der `parent`-Zeiger eines Transfer-Knotens, wird immer der alte Parent markiert, weil sich dessen Kindzeiger ändert. Die Prüfungen 1544 und 1559 greifen also weiterhin.
- Repair-Entscheidungen lesen nur gesperrte, gespeicherte Höhen. Ein durchlaufender Insert ändert diese nie (Docu 3.3).

**Risiko und Gegenmaßnahme.**

- Risiko: der gescheiterte Versuch vom 2026-10-24 (Docu 3.3).
- V1, V2 und V3 als getrennte Commits.
- Pro Commit:
  - deterministische Tests (Abschnitt 5);
  - `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3` mindestens 100-mal (die KI001-Historie zeigt Fehlerabstände von 1–36 Läufen);
  - Stress-Tests.

### 3.2 Ziele 3 und 5 – Traversierung über Ranges validieren

**T1 Schrittvalidierung.**

- Die Prüfungen von Parent-Version und Kante (1544, 1559, 1599) entfallen.
- Stattdessen wird geprüft: Generation von `current` == die am Parent gelesene (`expectedCurrentDownRotationGeneration`), und zwar innerhalb des Versionsfensters von `current`.
- Für `rootSentinel` ist das Kind immer `right`.

```java
long v = cur.structureVersion;
if ((v & 1L) != 0L) { retryNodeBusy(...); continue; }       // W: lokal warten
if (cur.downRotationGeneration != expectedGen) {            // N: Range geschrumpft
    recover(); continue;                                    // T4
}
int cmp = key.compareTo(cur.key);
if (cmp == 0) { valueOperation(cur); return; }              // T3
Node child = cmp < 0 ? cur.left : cur.right;
int childGen = child == null ? 0 : child.downRotationGeneration;
if (cur.structureVersion != v) { continue; }                // Seqlock: selber Knoten erneut
if (child != null) { remember(cur, expectedGen); cur = child; expectedGen = childGen; continue; }
publish(cur, expectedGen, cmp);                             // T2
```

**T2 Publikationsvalidierung unter Lock.**

- Unter Ownership des Ziels genügt: Generation unverändert und Zielkante leer.
- Der Versionsvergleich (1639) und die Parent-Prüfung (1658) entfallen.
- Kante belegt → selber Knoten erneut; Generation geändert → Recovery.

**T3 `cmp == 0` zuerst.**

- Schlüssel sind `final`, und Knoten werden (noch) nie entfernt. Ein gefundener Schlüssel ist daher ohne Revalidierung korrekt.
- Das gilt nur ohne Deletion (KI005). Eine künftige Deletion braucht einen „removed“-Zustand und muss T1–T4 erneut prüfen.

**T4 Recovery.**

- Ein Anker ist gültig ⇔ seine Generation ist unverändert. Parität, Parent-Version und Kante spielen keine Rolle.
- Ein ungerader Anker wird nicht verworfen; der normale Schritt wartet an ihm (W statt R).
- `rootSentinel` ist der immer gültige letzte Anker. „Neustart an der Wurzel“ wird damit zum Spezialfall der Recovery.
- Die Zustandsfelder `expectedParent`, `expectedParentVersion` und `expectedLeft` werden überflüssig. Es bleibt eine Historie aus (Knoten, Generation).

**T5 (optional, nur wenn M1 es verlangt).** Tiefere Historie als vier Ebenen, z. B. ein Ringpuffer mit acht Einträgen. Per-Insert-Allokation vermeiden; Create ist nachweislich allokationsempfindlich (`..`).

**Bewusst nicht verfolgt: geschrumpfte Knoten lokal „retten“.**

- Idee: einen geschrumpften Knoten weiter verwenden, wenn k noch auf seiner Seite des aktuellen Parents liegt.
- Gegenbeispiel:
  1. X schrumpft einmal unter N1 und erhält damit die neue Untergrenze n1.
  2. Danach wird X als Transfer-Teilbaum Kind von C′.
  3. Die Prüfung gegen den direkten Parent (k < c′) übersieht die Bedingung k > n1.
- Solche lokalen Rettungsregeln sind subtil; der Rückfall auf einen Vorfahren ist billig genug.

**Korrektheitsskizze (Induktion über den Abstieg).**

1. Beim Lesen der Kante X → Y am Parent X: Version von X gerade und unverändert, Generation von X == erwartet ⇒ Range(X) ∋ k, und der gelesene Kindzeiger ist konsistent.
2. Die Generation von Y wird im selben Fenster gelesen. Schrumpft Y, ist X markiert, denn X ist P oder C dieser Rotation.
3. Bei Y: Generation unverändert ⇒ Range(Y) ⊇ Range zum Zeitpunkt des Kantenlesens ∋ k, denn nur Schrumpfen verkleinert Ranges (Docu 1.2).
4. Unter Ownership des Ziels ist dessen Generation stabil. Mit leerer Kante ist die Publikation korrekt.

Die Struktur entspricht der versionsbasierten optimistischen Validierung aus der Literatur, die nur bei schrumpfenden Ranges invalidiert (Abschnitt 8).

### 3.3 Ziel 1 – Root-Retry

- Ziel 1 folgt im Wesentlichen aus V1–V4 und T4: Ein Root-Neustart ist nur noch nötig, wenn alle gespeicherten Vorfahren geschrumpft sind.
- Pro Rotation schrumpfen höchstens zwei benachbarte Knoten (C und H). Mit vier Ebenen scheitert die Recovery daher nur bei mehreren Rotationen im selben Fenster.
- Es bleibt ein Spin an `rootSentinel`, solange der Wurzelzeiger geschrieben wird (wenige Feldzugriffe).
- Option A bzw. B aus 3.4 senkt zusätzlich die Zahl der Repair-Iterationen an der Wurzel.
- Erst wenn M1 danach noch relevant ist: T5.

### 3.4 Ziel 4 – Repair so früh wie möglich beenden

#### Option A – inkrementell im bestehenden Modell

**O0 Messen ohne Produktionsänderung.** Iterationen, Ergebnisarten und Läufe bis zur Wurzel werden test-only gezählt:

- das Override `TestNode.repairLocalIteration` sieht Fast- **und** markierte Iterationen;
- dazu der Rotation-Hook;
- Vorlage: `../../planned/001-test-only-classification-of-repair-iterations/FOLLOWUP.md`.

**O1 Lecks schließen – korrektheitsneutral, solange der Aufstieg bedingungslos bleibt.**

- **L1:** Ändert `recalculateHeightLocked()` im Zweites-Kind-Zweig (1693) die Höhe, nach dem Unlock einen Repair ab dem Ziel starten (Iteration Ziel/Parent). Das ist nur im seltenen Fall zusätzliche Arbeit.
- **L2:** In `rebalanceWithLockedChildren` die Höhe nur noch im Zweig „keine Rotation nötig“ schreiben (584).
  - Rotationen berechnen die Höhe ohnehin neu.
  - Beim Abstieg bleibt die Höhe von C veraltet. Der spätere Besuch von C nimmt dann den markierten Pfad und prüft P.
- **L3:** siehe O2 (P als offene Pflicht, wenn nach einer Rotation C wiederholt wird).

**O2 Pflichten ohne zusätzliche Datenstruktur (Variante A).** Ersetzt den zunächst geplanten Pflichten-Stack.

- Alle offenen Pflichten eines Laufs liegen auf dem Vorfahrenpfad des Cursors; die `parent`-Referenzen bilden diesen Pfad bereits.
- Drei lokale Flags in `rebalanceRepairWithWriteLocksImpl` genügen: `changed`, `ascended`, `deferred`.
- `deferred` (nach Abstieg oder Rotation + Retry von C) schaltet für den Rest des Laufs auf das heutige Verhalten: kein früher Abbruch, Stopps werden zu Aufstiegen. Laut Phase 0 ist das selten (Abstiege 3–7 pro 4 M Inserts, Rotation + Retry 0).
- Rekursion wäre nur ein versteckter Stack und bringt keinen Korrektheitsgewinn.
- **O2b (optional):** Seed-Iteration sparen; nur im Publikationspfad am Ziel statt am Blatt starten. `repairNodeForTest` muss weiter am übergebenen Knoten starten.

**O3 Early Exit.** Der Fast Path endet, wenn `current` konsistent und unverändert ist **und** der Lauf schon etwas geändert hat (`changed`), in diesen Knoten aufgestiegen ist (`ascended`) und keine Pflicht zurückgestellt hat (`!deferred`).

- Begründung jeder Bedingung, zusätzliche Lecks (L4, L5) und Code-Gerüst: [`session_handoff.md`](session_handoff.md), Abschnitt 4.

**O4 Nach einer Rotation nur P prüfen (unter Lock).** Die ungesperrten Prüfungen von C und L sind Hilfe für fremde Pflichten; sie entfallen oder werden optional.

**O5 (optional) Reine Höhenkorrektur ohne Kind-Locks.** So arbeitet der Fast Path heute schon für Höhe < 3. Ein späterer Schreiber einer Kindhöhe trägt nach I4 selbst die Pflicht für den Knoten.

**Erwartung ohne Interferenz.**

- Der Pfad reicht vom Ziel bis S, mit höchstens einer Rotation.
- Beispiel aus Docu 4.2 (absorbierender Knoten U): 2 Iterationen (Ziel/U, U/Parent) statt heute Seed + T + U + Tiefe(U).

**Vertragsentscheidung (offen, D1).** Die Heil-Tests (Docu 4.4) verlangen den bedingungslosen Aufstieg. Möglichkeiten:

- (a) separater Heil-Einstieg mit der heutigen konservativen Fortsetzung, z. B. ein Flag nur für test- und stress-gestartete Repairs;
- (b) Testaufbauten auf „gültiger AVL-Baum + ausstehende Änderungen“ umstellen;
- (c) beides.

**Gate.** Die deterministischen Lecktests (Abschnitt 5) müssen mit naivem Early Exit **fehlschlagen** und mit O1–O3 bestehen. Erst dann gilt die KI003-Hypothese aus Docu 4.5 als bestätigt.

#### Option B – kritisches Segment (Knuth S): „sequentieller Repair durch geeignetes Locken“

**Ablauf.**

1. Optimistischer Abstieg nach T1. Dabei aus den gespeicherten Höhen die Balance jedes Pfadknotens bestimmen; S (tiefster Knoten mit Balance ≠ 0) und dessen Parent P_S merken.
2. Am leeren Rand top-down und stabil sperren:
   - P_S → S → Pfad bis zum Ziel;
   - bei Einfügung auf der schweren Seite von S zusätzlich das Rotationsumfeld: leichtes Kind von S, anderes Kind von H, bei Doppelrotation das andere Pivot-Kind.
3. Unter den Locks validieren:
   - Kanten unverändert, Zielkante leer;
   - S hat weiterhin Balance ≠ 0. Hat ein tieferer Pfadknoten inzwischen Balance ≠ 0, ist das unkritisch – der Repair endet dann eben dort.
   - Ist S inzwischen balanciert: alles freigeben und ab einem gültigen Anker neu beginnen.
4. Publizieren, Höhen im Segment von unten aktualisieren, an S absorbieren oder genau einmal rotieren. Markiert wird nur während der Zeigerschreibvorgänge.
5. Freigeben.

**Eigenschaften.**

- Kein „published-not-propagated“-Zustand ist für andere Repairs sichtbar; sie bräuchten dieselben Locks.
- Außerhalb gesperrter Segmente bilden die gespeicherten Höhen immer einen gültigen AVL-Zustand.
  - KI001-Inputs können nicht entstehen.
  - Abstiegslogik und Shared Convergence werden für Inserts überflüssig; sie bleiben als Assertion erhalten.
- Knuths Satz gilt pro Insert: höchstens eine Rotation, Pfad bis S.
- Deadlock-frei, weil – wie heute – nur top-down gesperrt wird.

**Offene Punkte.**

- ValueFactory: Unter allen Segment-Locks verlängert sie die Haltezeit; vor den Locks ändert sie die Semantik (Wert kann verworfen werden) → Entscheidung D2.
- Neuer Versuch, wenn S zwischen Abstieg und Locking balanciert wurde.
- Serialisierung, wenn S hoch liegt (alle Pfadknoten balanciert; selten).
- Deletion (KI005) braucht ein eigenes Konzept, denn AVL-Löschen kann O(log n) Rotationen erfordern.

**Empfehlung.** Als separater Prototyp (z. B. `AvlTree2mfr3`) mit denselben Tests und Benchmarks – erst nach Phase 0–2.

## 4. Phasenplan

| Phase | Inhalt | Branch | Gate |
|---|---|---|---|
| 0 | Messung M1–M7 als Baseline | `analysis/…`, verwerfbar; Produktionszähler werden nicht gemergt | Bericht mit Zahlen für 1/16/24 Threads, unique und high-collision |
| 1 | V1, V2, V3, V4, V5 – je ein Commit | `perf/…` | Tests aus Abschnitt 5; Multi3 ≥ 100×; Benchmark je Commit |
| 2 | T1–T4 | `perf/…` | wie Phase 1; M1/M3 vorher/nachher |
| 3 | O1 + deterministische Lecktests | `perf/…` | verhaltensneutral; volle Suite grün |
| 4 | O2–O5 + Entscheidung D1 | `perf/…` | Lecktests; M5/M6; Heil-Tests gemäß D1 |
| 5 | Option B als Prototyp | `experiment/…` | gleiche Suite; A/B-Benchmark gegen den Stand nach Phase 4 |

### Phase 0 im Detail

- **Zählstellen** (statische `LongAdder`, nur im Analyse-Branch):
  - jede Retry-Stelle (1499, 1506, 1537, 1544, 1559, 1581, 1599, 1639, 1658, 1675);
  - Anker-Ergebnis je Ebene bzw. Root-Neustart;
  - Klassifikation N/U über `current.downRotationGeneration != expectedCurrentDownRotationGeneration` zum Fehlerzeitpunkt;
  - jede Inkrementstelle der Version samt Ergebnisart;
  - optional die Dauer markierter Fenster.
- **Repair-Größen** test-only (O0).
- **Sequentielles Replay** derselben Schlüssel für M6.
- **Entscheidungsregeln:**
  - Hoher Anteil von Läufen bis zur Wurzel bzw. Iterationen pro Publikation deutlich über 3 → Phasen 3/4 vorziehen.
  - R und U dominieren → Phasen 1/2 zuerst (Default).
  - Hohe Abstiegsrate → Option B früher prüfen.

### Benchmark je Phase

- `../../../../benchmark-commits` mit benachbarten, vollständigen Commit-Hashes; doppelte Einträge als Plausibilitätskontrolle.
- Szenarien: `single-create`, `parallel-create`, `parallel-replace`, `parallel-atomic-update`.
- `parallel-create` zeigt Regime-Wechsel (KI004) und taugt nur für große Effekte; für kleine Repair-Änderungen ist `single-create` aussagekräftiger.

## 5. Teststrategie

Neue deterministische Tests in `AvlTreeConcurrentInsertRotationInterleavingTest` – Hooks, Latches und Endinvarianten wie in den bestehenden Tests:

| Test (Arbeitstitel) | belegt |
|---|---|
| `insertTraversesRepairLockSetDuringDecisionAndPublishesBelow` | V2/V3 sind sicher: Durchlauf während der Entscheidung verfälscht nichts |
| `failedPublicationDoesNotChangeStructureVersion` | V1 |
| `valueFactoryDoesNotBlockTraversalThroughTarget` | V1 (Repair wartet weiterhin auf Ownership) |
| `insertAtTransferredSubtreeContinuesAfterSingleRotation` | T1: U5 entfällt |
| `insertAtShrunkNodeRecoversFromParentAnchor` | T1/T4: N wird erkannt |
| `publicationIsNotInvalidatedByRotationOnSiblingSide` | T2 |
| `oddAnchorIsWaitedForInsteadOfRootRestart` | T4 |
| `secondChildPublicationCarriesHeightChange` | L1 |
| `descendDoesNotLoseParentHeightObligation` | L2 |
| `rotationFollowedByRetryStillVerifiesOuterParent` | L3 |
| `repairStopsAtAbsorbingParentOfTarget` | O3: Pfadlänge |
| `singleInsertPerformsAtMostOneRotation` | O3/O4: Rotationen pro Repair-ID |

Bestehende Tests:

- Alle müssen nach den Phasen 1–3 unverändert grün bleiben.
- Das Klassen-Javadoc („write-locked“) nach V1 auf „structure-owned“ anpassen.
- In Phase 4 die Heil-Tests nach D1 behandeln.

Prüfreihenfolge je Commit:

1. `mvn -Dtest=AvlTreeConcurrentInsertRotationInterleavingTest test`
2. `mvn -Dtest=AvlTreeConcurrencyInsertTest test`, Multi3 wiederholt
3. Stress- und Analyse-Tests
4. `mvn test`, `git diff --check`

## 6. Risiken und offene Entscheidungen

| ID | Frage | Optionen |
|---|---|---|
| D1 | Ist Repair ein allgemeiner „Heiler“ oder nur für Pflichten aus Publikationen und Rotationen zuständig? | (a) separater Heil-Einstieg, (b) Tests anpassen, (c) beides |
| D2 | Wo läuft die ValueFactory? | unter versionsstiller Ownership (V1, empfohlen) / vor allen Locks (Semantikänderung) |
| D3 | Wird der größere Umbau von `insertOptimistically` (T1–T4) akzeptiert? | ja / schrittweise im Analyse-Branch vorab erproben |
| D4 | Option B verfolgen? | nach Phase 0–2 entscheiden |
| D5 | `rootSentinel` vs. `RootAnchor` (ADR) | unabhängig davon; T4 behandelt `rootSentinel` bereits als normalen, nie schrumpfenden Anker |

Weitere Risiken:

- Deletion (KI005) bricht T3 und I1, solange es keinen „removed“-Zustand gibt.
- Benchmark-Rauschen (KI004).
- Hook-basierte Tests laufen bei verschwundenen Codepfaden in Timeouts, statt klar zu scheitern (KI001-Notizen). Gegenmittel: das `HookObserver`-Muster.

## 7. Was ausdrücklich bleibt

- Validierung der Rotationsinputs unter Lock (KI001).
- Top-down-Lock-Reihenfolge.
- Äußere `synchronized`-Blöcke (Performance-Workaround; eigenes Thema).
- Trennung von Wert- und Struktur-Domäne.
- Nicht-reentrante Structure-Ownership.

## 8. Literatur

In dieser Sitzung nicht online gegengeprüft.

- D. E. Knuth: *The Art of Computer Programming*, Bd. 3, Abschnitt 6.2.3, Algorithmus A – kritischer Knoten S, höchstens eine Rotation pro Einfügung.
- N. G. Bronson, J. Casper, H. Chafi, K. Olukotun: *A Practical Concurrent Binary Search Tree*, PPoPP 2010 – optimistische Validierung mit Versionen, die nur bei schrumpfenden Ranges invalidieren; Vorbild für T1/T4.
- K. S. Larsen: *AVL Trees with Relaxed Balance* – Rebalancing als lokal abarbeitbare, entkoppelte Pflichten; Hintergrund für I4/O2.
