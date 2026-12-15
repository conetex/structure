# Abweichungsanalyse: Insert/Repair in `AvlTree` gegenüber dem Ziel „kürzester Repair-Pfad, minimale Retries“

> Begleitdokument zu [`optimize.md`](optimize.md). Hier steht der **Ist-Zustand** mit Begründung; die Maßnahmen stehen in `optimize.md`.

## 0. Stand und Kennzeichnung

- Code-Stand: `../../../../src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java`, Branch `011-optimize`, HEAD `86032bb` („feat: added synchronized to repair path“). Alle Zeilennummern beziehen sich auf diesen Stand.
- Gelesen wurden:
  - `AvlTree2mfr2.java`;
  - `AvlTreeConcurrentInsertRotationInterleavingTest.java` und die zugehörigen Hooks in `InstrumentedAvlTreeSupport.java`;
  - alle Markdown-Dateien des Projekts außer `summary.md`.
- Kennzeichnung:
  - **[Code]**: am Quelltext verifiziert;
  - **[Doku]**: in der Projektdokumentation festgehalten;
  - **[Hypothese]**: abgeleitet, noch nicht gemessen oder durch einen Test belegt.
- Für die aktuelle Revision gibt es **keine Messung** der Retry-, Root-Neustart- oder Repair-Pfad-Häufigkeiten.
  - Das einzige Profil (VisualVM, `../../../legacy/SESSION_HANDOFF_2026-10-24.md` §6) ist älter als lokale Recovery, Stable-Ownership und der KI001-Fix.
  - Häufigkeitsaussagen sind deshalb Hypothesen (siehe `optimize.md`, Phase 0).

## 1. Referenzmodell (Soll)

### 1.1 Sequentielles Einfügen: der kritische Knoten S

Nach Knuth (TAOCP Bd. 3, 6.2.3, Algorithmus A) sei S der tiefste Knoten des Suchpfads mit Balance ≠ 0.

- Alle Pfadknoten unterhalb von S haben Balance 0 und wachsen um 1.
- An S wird entweder **absorbiert** (Einfügung in den kürzeren Teilbaum: Balance → 0, Höhe unverändert)
  oder es folgt **genau eine** Einfach- oder Doppelrotation, die die Teilbaumhöhe auf den Vorher-Wert zurücksetzt.
- Oberhalb von S ändert sich nichts.

Der ideale Repair-Pfad reicht also vom neuen Blatt bis S (plus Prüfung des Parents von S) und enthält höchstens eine Rotation. Er ist schon beim Abstieg bestimmbar.

### 1.2 Nebenläufige Traversierung: wann ist eine Position gültig?

Eine Traversierungsposition „Knoten X für Schlüssel k“ ist genau dann gültig, wenn k im Schlüsselbereich (Range) von X liegt. Rotationen verändern Ranges so:

| Rolle in der Rotation | Einfachrotation | Doppelrotation | Range | Kindzeiger werden geschrieben | `downRotationGeneration++` [Code] |
|---|---|---|---|---|---|
| P (äußerer Parent) | bleibt | bleibt | unverändert | ja (ein Zeiger) | nein |
| C (rotierter Knoten) | rutscht ab | rutscht ab | **schrumpft** | ja | ja (1012, 1056, 1110, 1164) |
| H (schweres Kind) | steigt auf | wird Kind des Pivots | wächst / **schrumpft** | ja | nur Doppelrotation (1103, 1160) |
| Pivot (innerer Enkel) | – | steigt auf | wächst | ja | nein |
| Transfer-Teilbaum (`H.inner` bzw. Pivot-Kinder) | Parent wechselt | Parent wechselt | unverändert | nein | nein |
| leichtes Kind von C, äußerer Enkel `H.outer` | bleibt | bleibt | unverändert | nein | nein |

Folgerungen:

- Eine Position wird nur ungültig, wenn **ihr eigener Knoten schrumpft**. Genau das zeigt `downRotationGeneration` an.
  - Der Name ist leicht irreführend: H rutscht in der Doppelrotation nicht tiefer, sein Range schrumpft aber trotzdem. Der Code erhöht die Generation dort korrekt.
- Aufstieg, Transfer und Änderungen an Geschwistern oder am Parent lassen eine laufende Traversierung korrekt.
- Das ist die Regel aus Ziel 5: Ein Insert darf in einem Knoten weitermachen, solange dieser nicht nach unten rotiert (geschrumpft) ist. Sonst würde er den nach oben rotierten Knoten überspringen, den ein späterer Insert desselben Schlüssels besuchen würde.

### 1.3 Klassifikation von Retries

| Klasse | Bedeutung | Bewertung |
|---|---|---|
| N | Range des aktuellen Knotens ist geschrumpft | notwendig |
| W | Knoten ist gerade in einem Schreibfenster (ungerade Version) | lokales Warten; unvermeidbar, sollte aber kurz sein |
| U3 | Version geändert, obwohl sich kein Zeiger und kein Range geändert hat | überflüssig (Ziel 3) |
| U5 | echte Zeigeränderung, die die Position nicht betrifft | überflüssig (Ziel 5) |
| R | Recovery findet keinen Anker → Neustart an der Wurzel | Ziel 1; nur nötig, wenn alle bekannten Vorfahren geschrumpft sind |

## 2. Ist: Insert-Pfad

### 2.1 Ablauf [Code]

| Schritt | Zeilen | Aktion | bei Fehlschlag |
|---|---|---|---|
| Root-Start | 1497–1508 | `rootSentinel`-Version gerade? Nach dem Lesen von `rootSentinel.right` unverändert? | Neustart der äußeren Schleife (`retryRootBusy`, `retryEdgeChanged`) |
| leerer Baum | 1510–1523 | `lockStructureWrite(rootSentinel)`, ValueFactory, Publikation | Neustart |
| 1 | 1537 | Version von `current` ungerade? | Spin am selben Knoten (`retryNodeBusy`) |
| 2 | 1544 | Version des erwarteten Parents unverändert? | Recovery, sonst Root-Neustart |
| 3 | 1559 | bidirektionale Kante Parent ↔ `current`? | Recovery, sonst Root-Neustart |
| 4 | 1574–1577 | `cmp`, Kind und dessen Generation lesen | – |
| 5 | 1581 | Version von `current` unverändert? | gleiche Generation: selber Knoten; sonst Recovery ab Parent |
| 6 | 1599 | Parent-Version erneut unverändert? | Recovery, sonst Root-Neustart |
| 7 | 1614 | `cmp == 0`: Wert ersetzen oder aktualisieren | – |
| 8 | 1624 | Abstieg | – |
| 9 | 1636 | `lockStructureWrite(current)`, Version wird ungerade | – |
| 10 | 1639 | Version == gelesene + 1? | gleiche Generation: selber Knoten; sonst Recovery ab Parent |
| 11 | 1658 | Parent-Version und Kante unverändert? | Recovery ab Parent |
| 12 | 1675 | Zielkante noch leer? | selber Knoten |
| 13 | 1680–1693 | `insertedAsOnlyChild`, **ValueFactory**, Publikation, dann Repair oder lokale Höhenneuberechnung | – |

### 2.2 Was die Prüfungen schützen – und wann sie unnötig auslösen

| Prüfung | eigentlicher Schutzzweck | löst unnötig aus bei |
|---|---|---|
| `current` ungerade (1537) | konsistentes Lesen der Kindzeiger | Lock-only-Markierungen (3.2) und markierten Fenstern mit Wartezeiten (2.3) → W wird aufgebläht |
| Parent-Version (1544, 1599, 1658) | Stellvertreter für „`current` ist seit dem Lesen der Kante nicht geschrumpft“ | **jedem** Version-Bump des Parents: Rotation an seiner anderen Seite, Parent als leichtes Kind/äußerer Enkel/Transfer gesperrt, Publikation an seiner anderen Kante, fehlgeschlagene Publikation dort, Markierung bei reiner Höhenkorrektur oder Abstieg, Aufstieg des Parents → U3/U5 |
| Kante bidirektional (1559, 1659) | derselbe Stellvertreter | `current` stieg auf (H in Einfachrotation: `C.left != H`) oder wurde transferiert (Range unverändert) → U5 |
| Version von `current` erneut (1581) | Kindzeiger wurde im Schreibfenster gelesen | Lock-only-Bumps an `current` → U3 (billig: selber Knoten) |
| Publikation: Version == v + 1 (1639) | Ziel seit dem Lesen unverändert | Änderung an der **anderen** Kante, Lock-only-Bump durch Repair, fehlgeschlagener Publikationsversuch eines anderen Inserts → U3/U5 |
| Revalidierung vor `cmp == 0` (1581–1612) | – | einem gefundenen Schlüssel, der ohne Deletion (KI005) immer korrekt ist → U3/U5 |

**Kernbefund [Code].** Das exakte Kriterium liegt bereits vor, wird aber nicht genutzt:

- `childDownRotationGeneration` wird am Parent innerhalb seines Versionsfensters gelesen (1576) und als `expectedCurrentDownRotationGeneration` mitgeführt.
- Im regulären Schritt wird es **nicht** geprüft, sondern nur in den Fehlerzweigen (1583, 1641) und in der Recovery.
- Stattdessen nutzt der reguläre Schritt den groben Stellvertreter „Parent-Version + Kante“.

### 2.3 Was in den ungeraden Fenstern steckt [Code]

- **Publikation:** Das Fenster reicht von `tLockStructureWrite` (1636) über die Validierung, die **benutzerdefinierte ValueFactory** (`Node.create`, 1681) und die Publikation bis zum Unlock (`rebalanceRepairWithWriteLocksParentUnlock`, 360, bzw. `finally`).
  - Benutzercode läuft also im Schreibfenster.
  - Die Interleaving-Tests bauen darauf auf: „A blocking ValueFactory pauses an insert after the insertion target has been write-locked“ (Klassen-Javadoc).
- **Markierte Repair-Iteration:** P und C werden markiert (490/491), **bevor** `lockChildrenAndRebalance` per `tLockStructureWrite` sperrt:
  - Kinder (539–560),
  - Kinder des schweren Kindes (667–686, 793–810),
  - Pivot-Kinder (725–744, 846–865).

  Jede dieser Akquisitionen kann blockieren (`wait()`), etwa auf einen Insert in seiner ValueFactory. P und C bleiben bis 493/494 ungerade.
- **Folge:** Schreibfenster enthalten blockierendes Warten und Benutzercode.
  - Traversierungen spinnen dort (`retryBackoff`: `onSpinWait`, alle 64 Versuche `yield`).
  - Die Recovery verwirft ungerade Anker (2.4).

### 2.4 Recovery und Root-Neustart [Code]

- `findRecoveryAnchor` (1442) prüft höchstens vier Kandidaten: current, Parent, Großparent, Urgroßparent (in einigen Zweigen ohne current).
- `tryCreateRecoveryAnchor` (1409–1440) verwirft:
  - `null` und **`rootSentinel`**;
  - **ungerade Kandidaten**;
  - Kandidaten mit geänderter Generation;
  - Kandidaten mit ungeradem Parent oder inkonsistenter Kante.
- Ein Kandidat mit unveränderter Generation – also gültigem Range – wird verworfen, nur weil er gerade ungerade ist. Ergebnis: R statt W.
- Wirkung einer markierten Repair-Iteration mit Lock-Set {P, C, L, R, LL, LR, ggf. Pivot-Kinder}:
  - Eine Traversierung, die im Lock-Set oder eine Ebene darunter validiert, findet typischerweise **nur ungerade Kandidaten** → `continue retryInsertAtRoot`.
  - Beispiel Iteration an der echten Wurzel (Parent = `rootSentinel`):
    - `rootSentinel` ist ungerade, neue Inserts spinnen in `retryRootBusy`;
    - Traversierungen in Tiefe 1–4 (bei Doppelrotation bis 5) auf der schweren Seite starten neu an der Wurzel und spinnen dort weiter.
- Nach dem Fenster sind die Versionen wieder gerade, dann gelingt die lokale Recovery.
- R konzentriert sich also auf die Schreibfenster. Deren Länge (2.3) und Breite (3.2) sind der Haupttreiber.

## 3. Ist: `structureVersion`

### 3.1 Alle Inkrementstellen [Code]

| Stelle | Zeilen | aufgerufen für | Topologie ändert sich? |
|---|---|---|---|
| `tLockStructureWrite` (`waitForWriteLock(true)`) | 138–170, 185 | Publikationsziel (1636), `rootSentinel` beim ersten Insert (1513), Kinder L/R (539–560), Kinder des schweren Kindes (667–686, 793–810), Pivot-Kinder (725–744, 846–865) | nur: Ziel bei erfolgreicher Publikation, H bei Rotation, Pivot bei Doppelrotation |
| `lockedMarkStructureOn` | 207; 490/491 | P und C in jeder markierten Iteration | nur bei tatsächlich ausgeführter Rotation |
| `lockedMarkStructureOff` | 226; 493/494 | P und C | – |
| `unlockStructure`, falls ungerade | 246 | jedes Freigeben einer markierten Ownership | – |

### 3.2 Lock-only-Bumps: Annahme bestätigt

Die Version steigt um 2, ohne dass sich ein Kindzeiger oder ein Range ändert:

1. **Fehlgeschlagene Publikation** (1639/1658/1675 → `continue`): Lock und Unlock. Traversierungen mit diesem Knoten als Parent scheitern dadurch ebenfalls – eine Kaskade.
2. **Markierte Iteration ohne Rotation** (reine Höhenkorrektur oder Abstieg zu ungültigem Rotationsinput): P und C. Die Kinder werden hier zusätzlich mit Bump gesperrt, nur um ihre Höhen zu lesen.
3. **Leichtes Kind von C:** immer; seine Links ändern sich nie.
4. **Äußerer Enkel (`H.outer`):** immer.
5. **Transfer-Teilbaum** (`H.inner` bei Einfach-, Pivot-Kinder bei Doppelrotation): Nur ihr `parent`-Zeiger ändert sich. Leser sind dabei bereits durch die Markierung des alten Parents geschützt, dessen Kindzeiger sich ändert.
6. **Alle Kinder und Enkel**, wenn das Ergebnis Abstieg oder „keine Rotation“ ist.

Bilanz pro markierter Iteration:

- Bis zu acht Knoten werden gebumpt (P, C, L, R, LL, LR, zwei Pivot-Kinder).
- Nötig sind bei Einfachrotation P und C (H konservativ), bei Doppelrotation P, C, H und Pivot.

Herkunft [Doku]: Die versionsstille Stable-Ownership wurde für Repair-Parent und -Current eingeführt (`..`). Kinder und Enkel behielten `tLockStructureWrite` aus dem früheren Write-Lock-Design.

### 3.3 Früherer Versuch „nur echte Zeigeränderungen versionieren“

[Doku] `../../../legacy/SESSION_HANDOFF_2026-10-24.md` §7:

- Strukturphasen wurden nur um die Publikation und die vier Rotationen gelegt.
- Ergebnis: Balance-Fehler („Knoten 300: Linke Höhe = 2, Rechte Höhe = 0“); der Umbau wurde vollständig zurückgenommen.
- Damalige Folgerung: „Ein Rebalance-Write-Lock stabilisiert nicht nur Kanten. Seine ungerade Version verhindert auch, dass parallele Inserts während laufender Höhen- und Balanceentscheidungen durch denselben Bereich traversieren.“

Einordnung [Hypothese]:

- Der Versuch lag **vor** dem KI001-Fix (2026-11-13).
  - KI001 erzeugt genau diese Fehlerklasse: Balance-Fehler bei konsistent gespeicherter Höhe.
  - Der Fehler trat damals sporadisch auf (Abstände von 1, 7, 25 und 36 Läufen).
- Mehr gleichzeitiger Durchlauf durch Repair-Bereiche erhöht die Zahl von „published-not-propagated“-Zuständen und damit die Rate dieses damals unbehandelten Fehlers.
- Heute entscheidet Repair nur auf gesperrten, gespeicherten Höhen. Ein Insert ändert gespeicherte Höhen nie direkt und publiziert nur unter exklusiver Ownership des Ziels. Ein durchlaufender Insert kann eine laufende Entscheidung daher nicht verfälschen.
- Die Folgerung von 2026-10-24 ist deshalb **nicht ungeprüft übertragbar**, aber auch nicht widerlegt. `optimize.md` sieht eine gezielte Re-Validierung vor.

## 4. Ist: Repair-Pfad

### 4.1 Schleife [Code]

`rebalanceRepairWithWriteLocks` (352) gibt das Publikationsziel frei (360) und startet `rebalanceRepairWithWriteLocksImpl` (380) am **neuen Blatt**. Jede Iteration:

1. `synchronized(parent)`, `lockStructureStable(parent)`, Relation validieren;
2. `synchronized(current)`, `lockStructureStable(current)`, Relation validieren;
3. Fast Path oder markierter Pfad;
4. Fortsetzung wählen, Ownership und Monitore freigeben.

**Seed-Iteration:** Die erste Iteration (Blatt, Ziel) ist immer Fast Path (Höhe 1 < 3) und überträgt nur auf das Ziel. Das ist eine volle Iteration (2 Monitore, 2 Stable-Locks) für ein bekanntes Ergebnis.

### 4.2 Der Fast Path steigt immer auf [Code 479–488]

- Bedingung: berechnete Höhe < 3, oder gespeicherte == berechnete Höhe und balanciert.
- Ergebnis: `return new LocalRepairResult<>(parent, null, false)`, also **bedingungsloser Aufstieg**.
- Nur der markierte Pfad kann stoppen (506, 510), und zwar wenn der Parent nach der lokalen Arbeit konsistent ist.
- Folge: Erreicht ein Repair einen konsistenten Knoten, läuft er bis zur echten Wurzel durch. Die letzte Iteration ist (Wurzel, `rootSentinel`); danach endet die Schleife über `isOverRoot()`.

Wann passiert das schon sequentiell? Genau dann, wenn der absorbierende Knoten U der **Parent des Publikationsziels T** ist:

- T wächst im Fast Path von 1 auf 2 (berechnete Höhe 2 < 3, dabei keine Prüfung des Parents).
- U wird als `current` besucht und ist konsistent, wenn das Geschwister S von T Höhe 2 hat.

```text
        U (h=3)                 Insert unter T:
       /       \                T: 1 → 2  (Fast Path, steigt auf)
   T (h=1)     S (h=2)          U: max(2,2)+1 = 3 = gespeichert → konsistent
               /   \               → Fast Path → steigt auf → … → Wurzel
             …      …
```

- Absorbiert ein höherer Knoten oder wird rotiert, prüft die markierte Iteration den Parent unter Lock und stoppt.
- Iterationen im Ist: Seed + T + U + Tiefe(U) Fast-Path-Aufstiege, also O(log n) statt O(1).
  - Bei 200 000 Schlüsseln (Benchmark-Größe) sind das grob 15–20 zusätzliche Iterationen pro betroffenem Insert (Schätzung).
- Jede dieser Iterationen holt Monitor und Stable-Ownership, die letzte die von `rootSentinel` und der Wurzel.
  - Repair-Läufe werden so an der Wurzel serialisiert [Hypothese: relevant für `parallel-create`; zu messen].

### 4.3 Markierter Pfad [Code 490–512]

- Wird betreten, wenn die berechnete Höhe ≥ 3 ist und (Höhe geändert oder unbalanciert).
- Markiert P und C vor jeder Lock-Akquisition (3.2).
- Ergebnisse: reine Höhenkorrektur, Abstieg zu ungültigem H/Pivot (KI001) oder Rotation.
- Fortsetzung, in dieser Reihenfolge:
  1. Abstieg → ungültiger Input;
  2. `current` offen → `current` erneut;
  3. Live-Parent offen → Live-Parent;
  4. Live-Parent == Parent → Stopp;
  5. Parent offen → Parent;
  6. sonst Stopp.
- Nach einer Rotation werden geprüft:
  - C – selbst noch gesperrt, seine Kinder nicht mehr;
  - der neue lokale Root L – nicht mehr gesperrt, weil `lockChildrenAndRebalance` bereits zurückgekehrt ist.
  
  Das sind faktisch ungesperrte „Hilfs“-Prüfungen für fremde Arbeit. Nur P wird unter Lock geprüft.
- Ein Stopp nach einer Rotation ist möglich (L und P konsistent). Ohne Interferenz gilt damit „eine Rotation, dann Ende“.

### 4.4 Warum „maximal eine Rotation pro Insert“ nicht gilt

1. **Publikation vor Repair:** Ein neues Blatt ist sichtbar, bevor die Höhen propagiert sind (Test `repairDoesNotLosePublishedHeightIncreaseBeforePropagation`). Andere Repairs sehen teilweise propagierte Zustände.
2. **Rotation auf veralteten Höhen:** `waitingRepairUsesStaleHeightForDoubleRotationClassification` zeigt eine Doppelrotation auf Basis einer veralteten Höhe, gefolgt von einer weiteren Rotation durch das Repair des Inserts.
3. **Adoptierte Arbeit:** Der Abstieg zu ungültigem H oder Pivot (KI001) erledigt die Pflicht eines anderen, noch laufenden Repairs.
4. **Testvertrag „Heilen“:** Mehrere Tests starten Repairs auf künstlich beschädigten Bäumen, die kein einzelner Insert erzeugen kann:
   - `repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt`: Wurzel 20 hat zu Beginn Balance −4.
   - `repairDescendsToInvalidHeavyChildBeforeRotatingAtAncestor` und `repairFromLeftChildStillRotatesRightHeavyParent`: Knoten 50 hat zu Beginn Balance +3.
   - `AvlTreeConcurrencyRotationAnalyse` baut mit `skipRepair` und repariert dann Zufallsknoten.
   - `AvlTreeConcurrencyInsertWithRotationStressTest` läuft mit Unbalance-Threads.
   - `AbortAfterPublication` und `AbortLowerRepairBeforeAncestor` lassen Pflichten absichtlich fallen und erwarten, dass andere Repairs sie erledigen.
   
   Diese Tests verlangen „Shared Convergence“, also den bedingungslosen Aufstieg. Er ist damit nicht nur ein Implementierungsdetail, sondern **Teil des getesteten Vertrags**.

### 4.5 Pflicht-Lecks: Erklärungshypothese für KI003

**Definition.** Wer Höhe oder Kindzeiger eines Knotens X schreibt, muss den Parent von X unter Lock prüfen oder dort weitermachen („Pflicht“). Ein **Leck** ist ein solcher Schreibzugriff ohne Weitergabe der Pflicht.

**L1 – Zweites-Kind-Abkürzung (1690–1693) [Code].** `recalculateHeightLocked()` kann die Höhe von T ändern, ohne einen Repair zu starten.

```text
        U (h=3)
       /       \
   T (h=2)     S (h=2)
   /
  A (h=1)
```

1. Insert X publiziert unter A. Sein Repair erhöht A auf 2 und steht zwischen den Iterationen (A fertig, T noch nicht).
2. Insert Y publiziert `T.right`. Da `insertedAsOnlyChild == false`, rechnet er `T.h = max(2,1)+1 = 3` – ohne Repair.
3. Repair X erreicht T: gespeichert 3 == berechnet 3, balanciert → Fast Path.
   - Heute: Aufstieg, U wird korrigiert.
   - Mit Early Exit: Stopp; U bleibt auf 3 statt 4.

**L2 – Höhe vor dem Abstieg geschrieben (584 vor `return left/right`) [Code].**

- `rebalanceWithLockedChildren` schreibt `current.height`, bevor über den Abstieg entschieden wird; die Fortsetzung geht nach unten.
- Wird C danach durch fremde Arbeit wieder konsistent (z. B. wächst seine leichte Seite), sieht niemand mehr die Höhenänderung von C, die nach P propagiert werden müsste.

**L3 – Rotation plus Retry an `current` (499) [Code].**

- Nach einer Rotation hat P einen neuen Kindzeiger; unter Interferenz kann sich die Teilbaumhöhe geändert haben.
- Ist C noch offen, wird C wiederholt; P wird in dieser Iteration nicht geprüft.
- Ändert die Korrektur von C dessen Höhe nicht, ist L konsistent – und niemand prüft mehr P.

**Gemeinsame Ursache: ein einziger Cursor.** `LocalRepairResult` trägt genau ein Ziel. Parallele Pflichten (C und P; H und der Parent von C) gehen verloren.

**Das Sicherheitsnetz.** Der bedingungslose Aufstieg im Fast Path sammelt verlorene Pflichten später wieder ein: Jeder spätere Lauf über diese Knoten geht bis zur Wurzel und findet veraltete Höhen.

- Bei L2 ist ein solcher Lauf sogar garantiert, denn ein ungültiges H setzt ein noch laufendes Repair unterhalb von H voraus.
- Ein lokaler Early Exit entfernt dieses Netz. Das passt zu den Symptomen in KI003: „stale heights and severe residual imbalance“.
- [Hypothese; Nachweis über deterministische Tests, siehe `optimize.md`, Option A.]

### 4.6 Kosten pro Iteration [Code]

- Jede Iteration: 2 Monitor-Eintritte, 2 Stable-Akquisitionen über den eigenen `wait/notifyAll`-Pfad, 2 Relationsprüfungen, Höhen-Lesezugriffe.
- Markierter Pfad zusätzlich: 2 Mark-on, bis zu 6 weitere Lock-Akquisitionen mit Version-Bump, die zugehörigen Unlocks, 2 Mark-off.

## 5. Abweichungsmatrix

| # | Abweichung | Ziel | Wirkung | Ursache | Code |
|---|---|---|---|---|---|
| A1 | Version-Bump ohne Änderung | 2, 3 | unnötige Traversierungs- und Publikations-Retries, Root-Neustarts | Kinder/Enkel per `tLockStructureWrite`; P/C vor der Entscheidung markiert; fehlgeschlagene Publikation unter Write-Lock | 490, 539–865, 1636 |
| A2 | Schreibfenster enthalten Warten und Benutzercode | 1, 3 | lange Spins, verworfene Anker | Markierung vor Lock-Akquisition; ValueFactory unter Write-Lock | 490, 1681 |
| A3 | Parent-Version und Kante als Stellvertreter für den Range | 5 | Retries bei irrelevanten Änderungen | Traversierungsdesign | 1544, 1559, 1599, 1658 |
| A4 | Publikation verlangt unveränderte Version | 3, 5 | Retries bei Änderungen an der anderen Kante | Validierung über Version statt Generation + Kante | 1639 |
| A5 | Recovery verwirft ungerade Anker; max. 4 Ebenen; `rootSentinel` ausgeschlossen | 1 | Root-Neustarts statt lokalem Warten | Anker-Validierung über Parität und Parent | 1409–1440 |
| A6 | Fast Path steigt immer auf | 4 | O(log n) Iterationen, Hotspot an der Wurzel | Sicherheitsnetz für Pflicht-Lecks | 479–488 |
| A7 | Seed-Iteration am Blatt | 4 | +1 Iteration pro Repair | einheitlicher Schleifeneinstieg | 352–381 |
| A8 | Pflicht-Lecks; einziger Cursor | 4 | verhindert Early Exit (KI003) | Höhen-/Zeigerschreiben ohne Pflichtweitergabe | 584, 496–512, 1690–1693 |
| A9 | Repair auf teilpropagierten Zuständen; Adoption | 4 | > 1 Rotation pro Insert, Abstiege | Publikation vor Repair (Architektur) | – |
| A10 | `cmp == 0` wird wie ein Abstieg revalidiert | 3 | wenige unnötige Retries | Reihenfolge der Prüfungen | 1581–1614 |

## 6. Bewusste Mechanismen – keine Abweichungen

- Validierung der Rotationsinputs unter Lock und Abstieg bei ungültigem Input (KI001).
- Top-down-Lock-Reihenfolge und Relationsprüfung nach jeder blockierenden Akquisition.
- Äußere `synchronized`-Blöcke als gemessener Performance-Workaround (`locking-protocol.md`).
- Trennung von Wert- und Struktur-Domäne.
- Getrennte Lebensdauer von Ownership und Markierung (`lockedMarkStructureOff` vor der Fortsetzungsanalyse).

## 7. Nicht gemessen

- Häufigkeit jeder Retry-Klasse (N/W/U3/U5/R) pro Insert.
- Anteil der Repair-Läufe bis zur Wurzel; Iterationen pro Publikation.
- Rotationen pro Insert im Vergleich zu einem sequentiellen Replay derselben Schlüssel.
- Abstiegs- und Retry-Raten im Repair; Dauer der Schreibfenster.

Diese Größen bestimmen die Priorisierung in `optimize.md` (Phase 0).
