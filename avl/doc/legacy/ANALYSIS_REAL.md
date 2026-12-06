# Tiefgehende Analyse: Concurrent AVL Tree Race Condition

## 1. AVL-BASIC ALGORITHMUS - Theorie

### Single-Threaded AVL Insert + Repair

```
Insert: root -> down (finding position)
Repair: leaf -> up (rebalancing)
  Loop auf aktuellem Knoten:
    1. Berechne Balance
    2. Wenn |Balance| > 1:
       - Führe rotation/double-rotation durch
       - parent.height bleibt gleich (!) -> STOP
    3. Wenn |Balance| <= 1:
       - recalculate height
       - Wenn height nicht geändert -> STOP
       - Wenn height geändert -> continue zu parent
```

**KEY INSIGHT**: Nach einer Rotation bleibt die Höhe des Eltern-Knotens gleich!
Das ist das Fundament für "max 1 rotation pro insert".

### Multi-Threaded AVL Insert + Repair (Concurrent)

**Annahmen des aktuellen Designs:**
- Jeder Thread repariert seinen Insert-Pfad von inserted node zu root
- Via parent-Referenzen (nicht Callstack)
- Max eine rotation/doppelrotation pro Thread nötig
- Andere Threads können parallel auf anderen Pfaden arbeiten

**Kritische Frage**: Gelten die Single-Threaded Regeln auch im Multi-Threaded Fall?

---

## 2. LOCK-STRATEGIE ANALYSE

### Lock-Hierarchie (aus Code)
```java
// rebalanceOneLevelWithWriteLocks(current, grandchild)
parent.lockWrite();                      // Line 627
current.lockWrite();                     // Line 640
// In rebalanceAtLocked(parent, current):
left.lockWrite();                        // Line 716
right.lockWrite();                       // Line 720
```

### Was ist gesichert (protected)?

1. **Parent-Referenzen**: Nur änderbar wenn parent AND child beide gelockt
   - `current.parent` ist sicher während parent + current locked
   - Ein neuer parent kann `current` nur als child setzen wenn BEIDE gelockt

2. **Child-Referenzen**: Nur änderbar wenn parent AND child beide gelockt
   - `current.left` ist sicher während current gelockt IF:
     - current ist gelockt UND
     - Die Operation, die current.left ändert, hat auch left gelockt
   - ABER: Wenn left selbst rotiert wird (left wird parent), ändert sich current.left!
     - Dies ist nur möglich wenn current AND left beide gelockt sind

3. **Heights**: Sind volatile, gelesen in verschiedenen Kontexten
   - `parent.height` gespeichert vor Lock (Zeile 537: `parentHeightOld`)
   - Nach rebalance wird neu berechnet (Zeile 658: `parent.recalculateHeightLocked()`)
   - Aber: Heights können von anderen Threads geändert werden!

---

## 3. KRITISCHE CODE-STELLEN

### A. repairWithWriteLocks - Abbruch-Bedingung

```java
// Line 537: Speichere parent height VOR Reparatur
int parentHeightOld = parent.height;

// Line 539: Repariere einen Level
Node<K, V> whatever = rebalanceOneLevelWithWriteLocks(current, start);

// Line 540-556: Nach Rotation
if(whatever == null) {
    // Rotation gemacht
    if(current.parent == parent) {
        if(parentHeightOld == parent.height) {
            current = null;  // STOP
        }
    } else {
        current = null;  // STOP (parent hat sich geändert)
    }
    start = null;
}
// Line 558-609: Nach NO-Rotation
else {
    // Kein rotation gemacht
    // ... sehr komplexe Logik ...
    start = current;
    current = (Node<K, V>) current.parent;  // Continue zu parent
}
```

**PROBLEM 1**: Zeile 537: `parentHeightOld` wird gelesen, BEVOR parent gelockt ist!
- parent ist zu diesem Zeitpunkt nicht gelockt
- Ein anderer Thread könnte parent in der Zwischenzeit rotieren!
- Dann ist `parentHeightOld` stale vor wir parent überhaupt sperren

**PROBLEM 2**: Nach Rotation (Zeile 542): `if(current.parent == parent)`
- Wir vergleichen mit dem alten parent
- Aber wenn ein anderer Thread current selbst rotiert hat, ist dies parent falsch!
- Die Rotation muss aber current durch parent gehen, was requires parent+current locks

Moment - wenn parent+current locked sind, kann kein anderer Thread current rotieren! 

**Revision**: Zeile 537 ist OUTSIDE der locks von rebalanceOneLevelWithWriteLocks
- Dort sind parent+current NICHT gelockt
- Ein anderer Thread könnte einen Knoten ÜBER dem aktuellen parent rotieren
- Das würde parent.height ändern
- Aber nicht current.parent (denn das würde current's locks need)

**Also**: `parentHeightOld` ist parent.height BEFORE any lock is acquired.

### B. rebalanceOneLevelWithWriteLocks - Lock-Order

```java
// Line 620-625: Lese parent OHNE Lock
if (!(current.parent instanceof Node<?, ?> parentUntyped)) {
    return null;
}
Node<K, V> parent = (Node<K, V>) parentUntyped;

// Line 627: Lockiere parent - jetzt parent references sind stabil
parent.lockWrite();
int oldHeight = parent.height;  // Line 628
boolean parentLocked = true;

// Line 631: Prüfe ob current ist noch valid child von parent
if (current.parent != parent || !isDirectChild(parent, current)) {
    // Pfad hat sich geändert -> retry
    continue;
}

// Line 640: Lockiere current
current.lockWrite();

// Jetzt: parent + current beide gelockt!
// -> Keine anderen Threads können ihre Beziehung ändern
```

**CRITICAL**: Zeile 631 Prüfung ist RICHTIG!
- Sie catch den Fall wo zwischen Zeile 625 (Lesen von current.parent) 
  und Zeile 627 (Lockieren von parent) sich die Dinge geändert haben

### C. rebalanceAtLocked - Abbruch-Logik

```java
private static <K extends Comparable<K>, V> LocalRebalanceStatus rebalanceAtLocked(
    Node<K, V> parent,  // parent + current sind gelockt beim Aufruf
    Node<K, V> current
) {
    Node<K, V> left = current.left;   // Line 711 - current ist gelockt!
    Node<K, V> right = current.right; // Line 712 - current ist gelockt!
    
    if (left != null) {
        left.lockWrite();  // Line 716
    }
    if (right != null) {
        right.lockWrite();  // Line 720
    }
    
    // Jetzt: parent + current + left + right sind alle gelockt!
    
    try {
        int balance = heightOf(left) - heightOf(right);  // Line 739
        
        if (balance > 1 && left != null) {
            return rebalanceLeftHeavyLocked(parent, current, left);
        }
        if (balance < -1 && right != null) {
            return rebalanceRightHeavyLocked(parent, current, right);
        }
        
        current.recalculateHeightLocked();  // Line 750
        // ...
        return status;
    }
    finally {
        right.unlockWrite();  // Line 758
        left.unlockWrite();   // Line 761
    }
}
```

**ANALYSE**: 
- Line 711-712: left/right werden gelesen während current gelockt ist
- Können sie sich ändern? NUR wenn left/right selbst rotiert werden
- Rotation von left würde erfordern: current + left beiden gelockt
- Wir haben current gelockt, aber left noch NICHT gelockt!
- **RACE**: Zwischen Line 711 (Lesen von current.left) und Line 716 (Lockieren von left)
  könnte ein anderer Thread left selbst rotieren!
- **ABER**: Das würde erfordern dass der andere Thread left rotiert
  - Was wiederum erfordert: grandparent + current + left locked
  - Wir haben aber bereits current gelockt!
  - Der andere Thread braucht auch current gelockt!
  - **DEADLOCK?** Nein - der andere Thread ist auf einem anderen Pfad

**KEY INSIGHT**: Der andere Thread arbeitet auf SEINEM insert path!
- Sein Reparatur-Pfad geht nicht durch current.left (oder right)
- Ausser sein insert war in dem Subtree von current.left

---

## 4. HYPOTHESE: Wo ist der Bug?

### Hypothese 1: Height ist nicht aktuell

**Szenario:**
1. Thread A: Insert in left subtree von current
   - Repariert left subtree
   - Am Ende rechnet left.height neu aus
   - left.height ändert sich!
   
2. Thread B: Arbeitet auf current
   - Zeile 537: Speichert `parentHeightOld = parent.height` (nicht gelockt!)
   - parent ist zu dieser Zeit nicht gelockt
   - Thread A könnte parallel parent.height in einer Rotation ändern!
   
3. Dann: Thread B lockt parent, und vergleicht alte height mit neuer
   - Aber die alte height ist stale!

**Konkret:**
```
Thread A (auf left subtree):
  ...repariere left...
  -> left.height wird zu 5
  -> left.parent ist current
  -> current.height wird zu 6 (via recalculation)
  
Thread B (auf current):
  Line 537: parentHeightOld = parent.height  // parent.height war 3, current wird parent
  // Moment: parent ist NICHT current hier, parent ist current.parent!
  // Also parent ist der Großeltern-Knoten
  
  Dann:
  Line 539: rebalanceOneLevelWithWriteLocks(current, ...)
    -> Dort wird current + parent(=grandparent) gelockt
    -> current wird rebalanciert
    -> current.height neu berechnet
    
  Line 658: parent.recalculateHeightLocked()
    -> aber parent hier ist wieder der Großeltern-Knoten!
```

Wait, lass mich den Code nochmal ganz genau lesen...

---

## 5. GENAUE TRACE DURCH CODE

### Scenario: Two concurrent inserts affecting parent.height check

```
Tree state before inserts:
    G (parent)
    |
    C (current)
   / \
  L   R
```

**Thread A** (inserts in L subtree):
```
1. repairWithWriteLocks(L) aufgerufen
2. current = L
3. parent = C (Line 536: current.parent)
4. parentHeightOld = C.height (zB 3) - LINE 537, C IST NICHT GELOCKT
5. rebalanceOneLevelWithWriteLocks(L, ...) wird aufgerufen mit L gelockt+C gelockt
6. In rebalanceAtLocked(C, L):
   - L ist unbalanciert
   - Rotation wird gemacht
   - C.height wird neuberechnet -> jetzt 4 (statt 3)
   - return null (rotated)
7. Zurück in repairWithWriteLocks:
   - rebalanceStatus == null (rotated)
   - Line 542: if(L.parent == C) -> TRUE
   - Line 543: if(parentHeightOld == C.height) -> if(3 == 4) -> FALSE
   - Daher: current = null, STOP
```

Bis hier: Normal, kein Problem.

**Thread B** (parallel insert in R subtree):
```
1. repairWithWriteLocks(R) aufgerufen
2. current = R
3. parent = C (Line 536: current.parent)
4. parentHeightOld = C.height (zB 4, denn Thread A hat's auf 4 gesetzt!) - LINE 537
5. rebalanceOneLevelWithWriteLocks(R, ...) wird aufgerufen
6. In rebalanceAtLocked(C, R):
   - R ist balanced (denn nur L wurde rotiert)
   - current.recalculateHeightLocked() (R)
   - R.height bleibt 2
   - return BALANCED_HEIGHT_NOT_CHANGED
7. Zurück in repairWithWriteLocks:
   - rebalanceStatus != null (NOT rotated)
   - Line 560-606: Sehr komplexe Logik...
   - Line 565-572: current == parent.right (R == C.right) -> TRUE
   - Line 566: start = current (= R)
   - Line 567: current = current.parent (= C)
   - CONTINUE LOOP!
   
8. Nächste Iteration:
   - current = C (der alte parent)
   - parent = G (C.parent)
   - parentHeightOld = G.height - NICHT GELOCKT!
   - ...
```

**ABER WARTE**: In Iteration 8, wo wurde start benutzt?

Looking at Line 539: `rebalanceOneLevelWithWriteLocks(current, start)`

start wird als grandchild Parameter übergeben. Was macht der damit?

```java
private static <K extends Comparable<K>, V> Node<K, V> rebalanceOneLevelWithWriteLocks(
    Node<K, V> current, 
    Node grandchild  // <- Das ist der start!
) {
    // ...
    Line 643: if(grandchild != null && grandchild.parent != current){
        // Prüfe: ist der alte insert-punkt noch unten von mir?
        // Wenn nicht: pfad hat sich geändert, mach retry weiter unten
        return rebalanceOneLevelWithWriteLocks((Node<K, V>)grandchild.parent, grandchild);
    }
```

Ah! Also der `grandchild` (start) dient dazu zu prüfen:
"War der ursprüngliche insert noch unten von mir, oder wurde der pfad oben rotiert?"

Wenn grandchild.parent != current, bedeutet: Rotation hat den Pfad ändert.

---

## 6. KONKRETE THESE

### These: Die Abbruch-Bedingung bei Zeile 665 ist FALSCH

**Code:**
```java
if (       parent.height > 2
        && oldHeight == parent.height
        && rebalanceStatus == LocalRebalanceStatus.BALANCED_HEIGHT_NOT_CHANGED
) {
    return null;  // STOP REPAIR
}
```

**Problem:**
- `oldHeight` wurde zu Beginn von repairWithWriteLocks Zeile 537 gelesen
- Zu dieser Zeit waren parent und current NICHT gelockt!
- Ein anderer Thread könnte parent.height in der Zwischenzeit geändert haben!
- Dann ist der Vergleich oldHeight == parent.height möglicherweise falsch

**Beispiel Race:**
```
Zeitpunkt 1: Thread B liest parentHeightOld = 3

Zeitpunkt 2: Thread A macht Rotation oberhalb von current
            -> parent.height ändert sich zu 4

Zeitpunkt 3: Thread B lockt parent+current
            -> rebalanciert current (keine rotation)
            -> parent.recalculateHeightLocked() -> parent.height bleibt 4

Zeitpunkt 4: Thread B Zeile 665: if(oldHeight == parent.height)
            -> if(3 == 4) -> FALSE
            -> Repair wird NICHT abgebrochen, obwohl it should

ODER:

Zeitpunkt 1: Thread A: parentHeightOld = 5

Zeitpunkt 2: Thread B macht Rotation oberhalb
            -> parent.height ändert sich zu 4

Zeitpunkt 3: Thread A lockt, rebalanciert
            -> parent.height wird zu 4

Zeitpunkt 4: Thread A: if(oldHeight == parent.height)
            -> if(5 == 4) -> FALSE
            -> Repair wird NICHT abgebrochen

ABER: eigentlich sollte repair abgebrochen werden!
      Denn: die höhe oberhalb von current hat sich durch
            die rotation von thread B geändert.
            Das ist nicht mein Problem - mein insert wurde
            schon kompensiert!
```

### These 2: Höhen sind im Multithread nicht konsistent

Die Entscheidung "abbrechen oder weitermachen" hängt von heights ab:
- Nach rotation: "parent.height hat sich nicht geändert -> STOP"
- Nach no-rotation: "current.height hat sich geändert -> continue"

Aber: Heights können von vielen Threads parallel geändert werden!

**Szenario:**
```
current = C
parent = G

Thread A: Repariert in linkem Subtree von C
Thread B: Repariert C

A: C.height wird 5
B: (noch vor A's recalc) liest C.height als 4, speichert oldHeight=4

Nach rebalance von B: C wird zu 5
B: if(oldHeight==C.height) -> if(4==5) -> FALSE
   -> B macht continue zum parent G
   
Aber: Die höhen-änderung von 4->5 wurde durch A gemacht!
      B sollte nicht B's insert-reparatur zu parent weitermachen!
      Es war A's insert das C's höhe geändert hat!
```

---

## 7. LOGGING / VERIFICATION STRATEGY

Um diese These zu verifizieren:

1. **Zeige alle leser von heights ohne Lock**
2. **Zeige alle Schreiber zu heights**
3. **Zeige wenn oldHeight != newHeight nach rebalance**
4. **Zeige wenn oldHeight außerhalb des locks gelesen wurde, aber dann genutzt für Entscheidung**

