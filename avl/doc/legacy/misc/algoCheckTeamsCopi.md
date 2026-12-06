# Analyse der Korrektheit des Concurrent-AVL-Reparaturalgorithmus

Ich habe die beschriebene Grundidee als abstrakten Concurrent-AVL-Algorithmus analysiert, unabhängig von einer konkreten Java-Implementierung.

## Kurzantwort

**Allein dadurch, dass eine konkurrierende Rotation den aktuellen Parent-Pfad verändert, lässt sich unter sauberen Voraussetzungen wahrscheinlich kein Fall konstruieren, in dem ein nun nicht mehr auf dem Pfad liegender Knoten wegen genau dieser Einfügung noch rotiert werden müsste.**

Der Grund ist eine wichtige strukturelle Eigenschaft einer Rotation:

> Wird ein Knoten durch eine Rotation aus dem aktuellen Vorfahrenpfad der Einfügung entfernt, dann liegt der eingefügte Knoten nach der Rotation auch nicht mehr in dessen Teilbaum. Seine Höhe kann diesen entfernten Knoten daher nicht mehr beeinflussen.

**Aber:** Die Aussage

> "Nach einer Rotation kann der Repair immer beendet werden"

ist im nebenläufigen Fall nicht ohne zusätzliche Invariante korrekt.

Der klassische AVL-Beweis ("pro Einfügung maximal eine Rotation") setzt voraus, dass genau **eine** Einfügung auf einem AVL-korrekten Baum durchgeführt wird.

Bei mehreren gleichzeitig ablaufenden Einfügungen kann eine Rotation zwar lokal einen AVL-korrekten Teilbaum erzeugen, dessen Höhe gegenüber dem Ausgangszustand aber dennoch vergrößert bleibt. Dann müsste oberhalb weiter repariert werden.

Das erscheint mir als deutlich wahrscheinlichere konzeptionelle Fehlerquelle.

---

# 1. Warum eine Rotation keinen relevanten Vorfahren „verstecken“ kann

Betrachten wir eine Rechtsrotation um `z`.

Vorher:

```text
          z
         / \
        y   D
       / \
      A   B
```

Nachher:

```text
          y
         / \
        A   z
           / \
          B   D
```

Der eingefügte Knoten sei `x`.

## Fall A: x liegt in A

Vorher:

```text
x ... A -> y -> z -> ...
```

Nachher:

```text
x ... A -> y -> ...
```

`z` ist kein Vorfahr von `x` mehr.

Aber genau deshalb kann eine Höhenänderung von `x` auch zukünftig nicht mehr die Balance von `z` beeinflussen.

`z` wird also nicht "übersehen"; vielmehr ist `z` schlicht nicht mehr relevant.

---

## Fall B: x liegt in B

Vorher:

```text
x ... B -> y -> z -> ...
```

Nachher:

```text
x ... B -> z -> y -> ...
```

`z` bleibt auf dem Pfad.

---

## Fall C: x liegt in D

Vorher:

```text
x ... D -> z -> ...
```

Nachher:

```text
x ... D -> z -> y -> ...
```

Auch hier bleibt `z` auf dem Pfad.

---

## Konsequenz

Wenn

* die Parent-Pointer stets konsistent sind,
* die Rotation atomar veröffentlicht wird,
* der Repair immer den **aktuellen** Parent-Pointern folgt,

dann kann eine Rotation keinen Knoten aus dem Repair-Pfad entfernen, während der eingefügte Knoten gleichzeitig noch in dessen Teilbaum verbleibt.

Ein Szenario der Form

```text
Rotation ändert Pfad
    ->
wichtiger Vorfahr verschwindet vom Pfad
    ->
wird daher übersehen
```

ist strukturell nicht möglich.

---

# 2. Wo der klassische AVL-Beweis im Concurrent-Fall bricht

Der sequentielle AVL-Beweis lautet:

1. Ausgangsbaum ist AVL-korrekt.
2. Genau eine Einfügung erfolgt.
3. Der erste unbalancierte Knoten wird gefunden.
4. Dort wird rotiert.
5. Die Rotation stellt die ursprüngliche Teilbaumhöhe wieder her.
6. Weiter oben kann deshalb kein neuer Fehler entstehen.

Der entscheidende Punkt ist Schritt 5.

Im Concurrent-Fall kann der Teilbaum bereits durch mehrere Einfügungen gleichzeitig gewachsen sein.

Dann gilt:

```text
lokal AVL-korrekt
    !=
ursprüngliche Höhe wiederhergestellt
```

Dadurch kann ein Elternknoten oberhalb weiterhin unbalanciert werden.

---

# 3. Konkreter Zustand

Wir verwenden:

```text
height(null) = 0
height(leaf) = 1
balance(v) = height(left) - height(right)
```

Ausgangszustand:

```text
                    p
                   / \
                  L   z
                     / \
                    y   d
                   / \
                  a   b
```

Höhen:

```text
height(a) = 1
height(b) = 1
height(d) = 1

height(y) = 2
height(z) = 3
height(L) = 2
```

Damit:

```text
balance(p) = 2 - 3 = -1
```

Der Baum ist AVL-korrekt.

---

# 4. Zwei gleichzeitige Einfügungen

Thread T1 fügt unter `a` ein.

Thread T2 fügt unter `b` ein.

Danach:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Höhen:

```text
height(a) = 2
height(b) = 2

height(y) = 3
height(d) = 1

height(z) = 4
```

Balancefaktoren:

```text
balance(y) = 0
balance(z) = +2
```

Interessant ist:

```text
balance(z)      = +2
balance(z.left) =  0
```

Dieser Zustand tritt bei mehreren gleichzeitigen Einfügungen auf, ist aber nicht der klassische sequentielle Insert-Fall.

---

# 5. Rotation bei z

Thread T1 rotiert `z` nach rechts.

Vorher:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Nachher:

```text
              y
             / \
            a   z
           /   / \
         a1   b   d
               \
                b1
```

Neue Höhen:

```text
height(a) = 2
height(b) = 2
height(d) = 1

height(z) = 3
height(y) = 4
```

Balancefaktoren:

```text
balance(z) = +1
balance(y) = -1
```

Der Teilbaum ist lokal AVL-korrekt.

---

# 6. Das eigentliche Problem

Der Teilbaum hat weiterhin Höhe 4.

Vorher:

```text
Teilbaumhöhe = 3
```

Nach beiden Einfügungen und trotz Rotation:

```text
Teilbaumhöhe = 4
```

Also:

```text
Rotation ausgeführt
aber
Teilbaumhöhe nicht zurückgesetzt
```

Der Elternknoten `p` sieht nun:

```text
              p
             / \
            L   y
```

mit:

```text
height(L) = 2
height(y) = 4

balance(p) = -2
```

`p` ist damit unbalanciert.

---

# 7. Führt das automatisch zu einem Fehler?

Nein.

Wenn T2 seinen Repair fortsetzt, sieht sein aktueller Pfad jetzt:

```text
b1 -> b -> z -> y -> p -> ...
```

Dann kann T2 `p` erkennen und reparieren.

Der Zustand beweist also lediglich:

> Nach einer Rotation darf der rotierende Thread nicht automatisch schließen, dass oberhalb nichts mehr zu tun ist.

---

# 8. Wann entsteht ein dauerhafter Balancefehler?

Der Fehler bleibt bestehen, wenn alle verbleibenden Repair-Threads vorzeitig aufhören.

Beispielsweise:

```text
T1 fügt a1 ein
T2 fügt b1 ein
```

Danach:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Ablauf:

```text
T2 untersucht y
T2 wird unterbrochen
```

Dann:

```text
T1 erreicht z
T1 erkennt balance(z)=+2
T1 rotiert z
T1 beendet Repair
```

Jetzt:

```text
              p
             / \
            L   y
               / \
              a   z
                 / \
                b   d
```

mit:

```text
balance(p) = -2
```

Wenn T2 nach Wiederaufnahme aufgrund einer Versionsänderung, eines Parent-Wechsels oder einer Ownership-Regel abbricht, repariert niemand mehr `p`.

Dann bleibt ein AVL-Fehler dauerhaft bestehen.

---

# 9. Sichere Abbruchbedingung

Unsicher:

```java
if (rotationPerformed) {
    return;
}
```

Sicherer wäre konzeptionell:

```java
if (rotationPerformed &&
    subtreeHeightDidNotIncrease) {
    return;
}
```

Die eigentliche Bedingung lautet:

> Nach einer Rotation darf nur dann abgebrochen werden, wenn die Höhe des reparierten Teilbaums nicht größer ist als die Höhe, die nach oben propagiert werden müsste.

---

# 10. Weitere verdächtige Stellen

## a) Großelternknoten

Die Verbindung

```text
grandparent -> oldRoot
```

muss atomar zu

```text
grandparent -> newRoot
```

werden.

Andernfalls können korrekt rotierte Teilbäume falsch in den Gesamtbaum eingebunden sein.

---

## b) Parent-Pointer

Eine Rotation ändert mehrere Pointer gleichzeitig:

```text
child
parent
grandparent
```

Repair darf niemals eine Mischung aus altem und neuem Zustand akzeptieren.

---

## c) Höhenwerte

Wenn Höhen außerhalb der Rotationslocks verändert werden können, können Entscheidungen auf inkonsistenten Höhen beruhen.

---

## d) Revalidierung nach Lock-Erwerb

Nach dem Warten auf einen Write-Lock sollten sämtliche Annahmen erneut geprüft werden:

```text
parent unverändert?
child unverändert?
Teilbaumwurzel unverändert?
Version unverändert?
```

---

## e) Optimierung "Geschwister wurde eingefügt"

Die Aussage

```text
Geschwister eingefügt
=> keine Reparatur nötig
```

ist sequentiell plausibel.

Im Concurrent-Fall muss aber garantiert sein, dass:

* beide Kinder tatsächlich die angenommenen Höhen besitzen,
* keine parallele Einfügung stattgefunden hat,
* keine Rotation gleichzeitig aktiv war.

Sonst kann fälschlich ein Height-Change verworfen werden.

---

# Fazit

Meine aktuelle Einschätzung:

1. **Ein rein durch Pfadänderung „versteckter“ notwendiger Rotationskandidat lässt sich bei korrekten Rotationen nicht konstruieren.**
2. **Die Regel „nach einer Rotation ist Schluss“ ist im Concurrent-Fall wesentlich fragwürdiger als im sequentiellen AVL-Baum.**
3. Besonders kritisch sind Zustände der Form

```text
balance(z)      = ±2
balance(child)  = 0
```

die durch mehrere gleichzeitige Höhenänderungen entstehen können.

4. In solchen Situationen kann eine Rotation den Teilbaum lokal reparieren, ohne dessen ursprüngliche Höhe wiederherzustellen.
5. Dadurch kann oberhalb eine weitere Rotation notwendig werden.
6. Der Fehler wird dauerhaft, wenn alle zuständigen Repair-Threads vor dieser weiteren Rotation terminieren.

**Meine stärkste Vermutung ist deshalb nicht ein „Pfad-Verlust-Problem“, sondern ein „Height-Propagation-/Repair-Terminierungs-Problem“.**

# NEXT...

Ja, genau an der Stelle wird die Idee interessant.

Wenn ich von

> subtreeHeightDidNotIncrease

gesprochen habe, meinte ich nicht die Höhe von z selbst nach der Rotation, sondern die Höhe des gesamten rotierten Teilbaums aus Sicht des ehemaligen Parents von z.

Also praktisch:

```text
      p
      |
      z
     / \
    y   D
   / \
  A   B
```

Nach Rechtsrotation:

```text
      p
      |
      y
     / \
    A   z
       / \
      B   D
```

Die relevante Frage ist:

> Ist die Höhe des Teilbaums mit Wurzel y nach der Rotation größer als die Höhe des Teilbaums mit Wurzel z vor der Einfügung?

Denn nur diese Information propagiert sich zu p.

---

## Warum das im sequentiellen AVL automatisch funktioniert

Der klassische AVL-Beweis benutzt implizit:

```text
Höhe(vor Einfügen)
    ->
Einfügen
    ->
erste unausgeglichene Stelle z
    ->
Rotation
    ->
Höhe(nach Rotation)
=
Höhe(vor Einfügen)
```

Das ist der eigentliche Grund, warum man oberhalb von z sofort aufhören darf.

Nicht weil rotiert wurde.

Sondern weil die Höhe des reparierten Teilbaums wieder exakt auf den vorherigen Wert zurückfällt.

Dadurch kann sich bei p nichts geändert haben.

---

## Konkret für deinen Concurrent-Fall

Angenommen:

```text
p
|
z
```

und Thread T1 macht eine Rotation bei z.

Wenn T1 danach einfach sagt:

```java
return;
```

dann setzt er implizit voraus:

```text
height(subtree_after_rotation)
<=
height(subtree_before_insertion)
```

Falls stattdessen gilt:

```text
height(subtree_after_rotation)
=
height(subtree_before_insertion)+1
```

dann hat p sehr wohl noch eine Höhenänderung gesehen.

Dann könnte jetzt gelten:

```text
BF(p) = ±2
```

und eine weitere Rotation oberhalb werden notwendig.

---

## Der interessante Concurrent-Gegenfall

Stell dir vor:

```text
T1 fügt links unten ein
T2 fügt rechts unten ein
```

beide unterhalb desselben größeren Teilbaums.

Der sequentielle Beweis betrachtet immer nur:

```text
eine Einfügung
```

und deshalb steigt entlang eines Pfades die Höhe höchstens um 1.

Bei zwei konkurrierenden Einfügungen kann aber passieren:


# NEXT...

Die Kernaussage meiner letzten Antwort war:

> **Allein dadurch, dass konkurrierende Rotationen den aktuellen Parent-Pfad verändern, scheint sich kein Fall konstruieren zu lassen, in dem ein eigentlich notwendiger Rotationskandidat dauerhaft vom Repair-Pfad verschwindet und deshalb übersehen wird.**

Ich hatte aber auf eine andere mögliche Schwachstelle hingewiesen:

> **Die Annahme „nach der ersten Rotation kann der Repair immer beendet werden“ ist im nebenläufigen Fall nicht automatisch durch den klassischen AVL-Beweis gedeckt. Der Beweis „maximal eine Rotation pro Einfügung“ gilt für eine einzelne Einfügung auf einem AVL-korrekten Baum, nicht zwangsläufig für mehrere gleichzeitig laufende Einfügungen.**

Anschließend hatte ich argumentiert:

- Wenn eine Rotation einen Knoten aus dem aktuellen Vorfahrenpfad entfernt, dann liegt der eingefügte Knoten danach auch nicht mehr in dessen Teilbaum.
- Damit kann die Höhenänderung des eingefügten Knotens diesen entfernten Knoten anschließend nicht mehr beeinflussen.
- Deshalb erscheint ein reines „Pfad-Verlust-Problem“ eher unwahrscheinlich.

Stattdessen ist folgende Möglichkeit deutlich interessanter:

- Mehrere Einfügungen können gleichzeitig Höhenänderungen innerhalb desselben Bereichs des Baums verursachen.
- Eine Rotation kann dann zwar lokal wieder einen AVL-korrekten Teilbaum erzeugen.
- Dennoch kann die Höhe dieses Teilbaums größer bleiben als die Höhe vor den konkurrierenden Änderungen.
- Dadurch kann ein Vorfahr oberhalb der Rotation weiterhin unbalanciert werden.
- Wenn der rotierende Thread danach sofort beendet und kein anderer Thread die Höhenänderung weiter nach oben propagiert, kann ein Balancefehler dauerhaft bestehen bleiben.

Kurz gesagt:

> **Ein verlorener Repair-Pfad wirkt weniger verdächtig als ein Fehler in der Annahme, dass nach der ersten erfolgreichen Rotation generell Schluss ist.**

Das legt nahe, die Korrektheit der Terminierungsbedingung des Repairs genauer zu untersuchen:

```java
if (rotationPerformed) {
    return;
}
```

Im sequentiellen AVL-Baum ist diese Regel korrekt.

Im Concurrent-Fall könnte stattdessen eine stärkere Bedingung nötig sein, etwa:

```java
if (rotationPerformed &&
    subtreeHeightDidNotIncrease) {
    return;
}
```

Die wesentliche Frage lautet also:

> Ist nach einer Rotation garantiert, dass keine relevante Höhenänderung mehr nach oben propagiert werden muss?

Falls die Antwort „nein“ lautet, dann ist ein dauerhafter Balancefehler prinzipiell möglich, auch wenn alle einzelnen Rotationen selbst korrekt und durch Write-Locks geschützt durchgeführt



# NEXT...

# Schrittweise Analyse von Beispiel 8

Ja. Ich verwende das Beispiel aus der hochgeladenen Datei algoCheckTeamsCopi.md und rechne die tatsächlichen Höhen, Balancefaktoren und Repair-Pfade Schritt für Schritt durch. 【1-779c93】

Dabei zeigt sich:

> Der beschriebene Baumzustand ist mathematisch möglich. Die beiden Einfügungen und die Rotation können `p` tatsächlich unbalanciert zurücklassen.

Aber:

> Damit daraus ein **dauerhafter** Balancefehler wird, ist zusätzlich eine konkrete Abbruch-, Ownership- oder Validierungsregel erforderlich, durch die der zweite Repair-Thread nicht mehr bis `p` weiterläuft.

---

# 1. Definitionen

Wir verwenden:

```text
height(null) = 0
height(leaf) = 1

balance(v) =
    height(v.left) - height(v.right)
```

Damit gilt:

```text
balance(v) ∈ {-1, 0, +1}
```

für einen AVL-korrekten Knoten.

---

# 2. Ausgangsbaum

Der Ausgangsbaum ist:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
```

Die Teilbäume beziehungsweise Knoten haben folgende Höhen:

```text
height(a) = 1
height(b) = 1
height(d) = 1

height(y)
    = 1 + max(height(a), height(b))
    = 1 + max(1, 1)
    = 2

height(z)
    = 1 + max(height(y), height(d))
    = 1 + max(2, 1)
    = 3

height(L) = 2
```

Somit gilt für `p`:

```text
balance(p)
    = height(L) - height(z)
    = 2 - 3
    = -1
```

Der Ausgangsbaum ist also AVL-korrekt.

Auch `y` und `z` sind balanciert:

```text
balance(y)
    = height(a) - height(b)
    = 1 - 1
    = 0

balance(z)
    = height(y) - height(d)
    = 2 - 1
    = +1
```

---

# 3. Thread T1 fügt `a1` ein

Thread `T1` fügt einen neuen Knoten unter `a` ein:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
           /
         a1
```

Danach ändern sich die Höhen entlang des Pfades:

```text
a1 -> a -> y -> z -> p
```

Die neue Höhe von `a` ist:

```text
height(a)
    = 1 + max(height(a1), height(null))
    = 1 + max(1, 0)
    = 2
```

Wenn zu diesem Zeitpunkt nur die Einfügung von `T1` sichtbar wäre, ergäbe sich:

```text
height(y)
    = 1 + max(2, 1)
    = 3

balance(y)
    = 2 - 1
    = +1
```

`y` wäre weiterhin balanciert.

Für `z` ergäbe sich:

```text
height(z)
    = 1 + max(3, 1)
    = 4

balance(z)
    = 3 - 1
    = +2
```

`z` wäre damit bereits unbalanciert.

Würde `T1` jetzt ohne Konkurrenz eine Rotation durchführen, läge der klassische LL-Fall vor.

---

# 4. Thread T2 fügt gleichzeitig `b1` ein

Thread `T2` fügt unter `b` einen neuen Knoten ein:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
           /     \
         a1       b1
```

Nun gilt:

```text
height(a) = 2
height(b) = 2
```

Damit wird:

```text
height(y)
    = 1 + max(2, 2)
    = 3

balance(y)
    = 2 - 2
    = 0
```

Für `z` ergibt sich:

```text
height(z)
    = 1 + max(3, 1)
    = 4

balance(z)
    = 3 - 1
    = +2
```

Wir erhalten also den wichtigen Concurrent-Zustand:

```text
balance(z)      = +2
balance(z.left) = balance(y) = 0
```

Dieser Zustand entsteht hier nicht durch eine einzelne sequentielle Einfügung in einen AVL-korrekten Baum. Er entsteht durch die Kombination zweier Höhenänderungen.

---

# 5. Möglicher Ablauf der beiden Repair-Threads

Nehmen wir folgenden Ablauf an:

```text
1. T1 fügt a1 unter a ein.
2. T2 fügt b1 unter b ein.
3. Beide Einfügungen sind strukturell veröffentlicht.
4. T2 beginnt seinen Repair bei b beziehungsweise y.
5. T2 untersucht y.
6. T2 stellt fest, dass y mit balance(y) = 0 balanciert ist.
7. T2 wird unterbrochen.
8. T1 läuft weiter nach oben und erreicht z.
9. T1 stellt balance(z) = +2 fest.
10. T1 rotiert z nach rechts.
```

Wichtig ist Schritt 6:

```text
balance(y) = 0
```

Das bedeutet nicht, dass sich die Höhe von `y` nicht geändert hat.

Vor den Einfügungen galt:

```text
height(y) = 2
```

Nach beiden Einfügungen gilt:

```text
height(y) = 3
```

`y` ist also lokal perfekt balanciert, aber seine Höhe ist trotzdem um eins gewachsen.

Das ist ein entscheidender Unterschied:

```text
balance unverändert oder korrekt
```

bedeutet nicht:

```text
Höhe unverändert
```

---

# 6. T1 rotiert bei `z`

Vor der Rotation sieht der relevante Teilbaum so aus:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Da gilt:

```text
balance(z) = +2
balance(y) = 0
```

führt `T1` eine einfache Rechtsrotation bei `z` aus.

Nach der Rotation:

```text
              y
             / \
            a   z
           /   / \
         a1   b   d
               \
                b1
```

Die Parent-Beziehungen ändern sich dabei von:

```text
parent(z) = p
parent(y) = z
parent(b) = y
```

zu:

```text
parent(y) = p
parent(z) = y
parent(b) = z
```

Zusätzlich muss die Verbindung von `p` angepasst werden:

```text
p.right = y
```

---

# 7. Höhen nach der Rotation

Die Höhe von `a` bleibt:

```text
height(a) = 2
```

Die Höhe von `b` bleibt:

```text
height(b) = 2
```

Die Höhe von `z` nach der Rotation ist:

```text
height(z)
    = 1 + max(height(b), height(d))
    = 1 + max(2, 1)
    = 3
```

Der Balancefaktor von `z` ist:

```text
balance(z)
    = height(b) - height(d)
    = 2 - 1
    = +1
```

`z` ist damit AVL-korrekt.

Die neue Teilbaumwurzel `y` hat die Höhe:

```text
height(y)
    = 1 + max(height(a), height(z))
    = 1 + max(2, 3)
    = 4
```

Der Balancefaktor von `y` ist:

```text
balance(y)
    = height(a) - height(z)
    = 2 - 3
    = -1
```

Auch `y` ist AVL-korrekt.

Der komplette rotierte Teilbaum ist somit lokal AVL-korrekt:

```text
balance(z) = +1
balance(y) = -1
```

---

# 8. Vergleich der Teilbaumhöhe

Vor den beiden Einfügungen hatte der Teilbaum unter `p.right` die Höhe:

```text
height(z_before) = 3
```

Nach den beiden Einfügungen und der Rotation hat derselbe logische Teilbaum die Höhe:

```text
height(y_after) = 4
```

Also:

```text
height(subtree_after_rotation)
    =
height(subtree_before_insertions) + 1
```

Die Rotation hat den Teilbaum lokal balanciert, aber nicht auf seine ursprüngliche Höhe zurückgebracht.

Genau hier versagt die übliche sequentielle Schlussfolgerung:

```text
Rotation durchgeführt
    =>
Teilbaumhöhe wieder wie vorher
    =>
oberhalb kann nichts passiert sein
```

In diesem Concurrent-Zustand gilt nur:

```text
Rotation durchgeführt
    =>
rotierter Teilbaum lokal AVL-korrekt
```

Es gilt aber nicht:

```text
Rotation durchgeführt
    =>
Höhenänderung vollständig absorbiert
```

---

# 9. Auswirkung auf `p`

Nach der Rotation ist der Gesamtbaum:

```text
              p
             / \
            L   y
               / \
              a   z
             /   / \
           a1   b   d
                 \
                  b1
```

Für `p` gilt nun:

```text
height(L) = 2
height(y) = 4
```

Damit:

```text
balance(p)
    = height(L) - height(y)
    = 2 - 4
    = -2
```

`p` ist unbalanciert.

Die Rotation bei `z` hat somit nicht ausgereicht. Oberhalb ist eine weitere Reparatur erforderlich.

Das ist genau der Zustand aus Abschnitt 8 der Datei. 【1-779c93】

---

# 10. Darf T1 nach seiner Rotation aufhören?

Wenn der Algorithmus von `T1` lautet:

```java
rotateRight(z);
return;
```

dann endet `T1` unmittelbar nach der Rotation.

Das ist in diesem Ablauf problematisch, denn aus Sicht von `p` ist die Höhe seines rechten Teilbaums weiterhin erhöht:

```text
vorher: 3
nachher: 4
```

`T1` müsste daher entweder selbst bis `p` weiterlaufen oder zuverlässig sicherstellen, dass ein anderer Repair-Thread diese Höhenänderung weiterträgt.

Die Bedingung:

```java
if (rotationPerformed) {
    return;
}
```

ist für diesen Concurrent-Zustand nicht ausreichend begründet.

---

# 11. Kann T2 den Fehler noch reparieren?

Ja.

Der bisherige Ablauf beweist noch keinen dauerhaften Fehler.

Nach der Rotation befindet sich `b1` auf folgendem aktuellen Parent-Pfad:

```text
b1 -> b -> z -> y -> p
```

Wenn `T2` nach seiner Unterbrechung den jeweils aktuellen Parent-Pointern korrekt folgt, kann es schließlich `p` erreichen:

```text
T2 untersucht z
T2 untersucht y
T2 untersucht p
T2 sieht balance(p) = -2
T2 repariert p
```

In diesem Fall ist der zwischenzeitliche AVL-Fehler bei `p` nur temporär.

Somit gilt:

> Die Rotation bei `z` kann eine zweite notwendige Rotation bei `p` verursachen beziehungsweise übrig lassen. Das allein beweist aber noch nicht, dass die zweite Rotation dauerhaft ausgelassen wird.

---

# 12. Wann wird der Fehler dauerhaft?

Der Fehler wird nur dann dauerhaft, wenn `T2` nicht mehr bis `p` weiterläuft.

Dafür braucht es eine konkrete Regel im Algorithmus. Beispielsweise könnte `T2` nach der Rotation feststellen:

```text
Die von T2 erwartete Parent-Beziehung stimmt nicht mehr.
```

Vor der Rotation war:

```text
parent(y) = z
```

Nach der Rotation ist:

```text
parent(y) = p
parent(z) = y
```

Je nachdem, was `T2` beim Aufstieg gespeichert hat, können verschiedene Situationen entstehen.

---

## Variante A: T2 liest den aktuellen Parent von `y`

Wenn `T2` bei `y` unterbrochen wurde und nach der Rotation erneut ausführt:

```java
current = current.parent;
```

wobei `current == y`, dann liest es:

```text
parent(y) = p
```

T2 erreicht direkt `p` und kann den Fehler erkennen.

In dieser Variante entsteht kein dauerhafter Fehler.

---

## Variante B: T2 hat den alten Parent `z` bereits zwischengespeichert

Angenommen, `T2` hat vor seiner Unterbrechung ausgeführt:

```java
next = current.parent;
```

Dabei war:

```text
current = y
next = z
```

Danach rotiert `T1`.

Wenn `T2` nun mit dem zwischengespeicherten `z` weiterarbeitet, ist `z` inzwischen kein Vorfahr von `y` mehr. Stattdessen ist `z` ein Kind von `y`.

T2 folgt damit nicht mehr dem aktuellen Pfad nach oben:

```text
alter gespeicherter Schritt:

y -> z
```

Tatsächlicher aktueller Pfad:

```text
y -> p
```

Wenn T2 anschließend bei `z` wieder den aktuellen Parent liest, erhält es:

```text
parent(z) = y
```

Damit kann eine Traversierungsfolge entstehen wie:

```text
y -> z -> y
```

Ein korrekter Algorithmus muss diesen Fall durch Versionierung, Revalidierung, Markierungen oder einen Neustart behandeln.

Wenn die Reaktion stattdessen lautet:

```java
if (parentChanged) {
    return;
}
```

dann beendet `T2` seinen Repair, ohne `p` zu erreichen.

Da auch `T1` nach seiner Rotation beendet wurde, bleibt:

```text
balance(p) = -2
```

dauerhaft bestehen.

---

## Variante C: T2 verliert seine Repair-Ownership

Möglicherweise besitzt jeder Thread nur die Verantwortung für einen bestimmten Repair-Pfad oder eine bestimmte Höhenänderung.

Nach der Rotation könnte T2 feststellen:

```text
Der aktuelle Knoten beziehungsweise Teilbaum gehört nicht mehr
zu meinem ursprünglichen Repair-Pfad.
```

Wenn die Ownership-Regel daraufhin einen Abbruch verlangt, entsteht folgender Ablauf:

```text
T1 rotiert z.
T1 beendet wegen "eine Rotation reicht".
T2 erkennt Strukturänderung.
T2 beendet wegen Ownership-Verlust.
Niemand untersucht p.
```

Ergebnis:

```text
balance(p) = -2
```

Der Fehler bleibt dauerhaft.

---

## Variante D: T2 beendet bereits bei `y`

Eine weitere kritische Möglichkeit wäre eine Abbruchregel wie:

```java
if (balance(current) == 0) {
    return;
}
```

Für eine sequentielle AVL-Einfügung kann ein Balancefaktor von `0` beim Aufstieg bedeuten, dass die Teilbaumhöhe nicht weiter gestiegen ist.

Hier ist das jedoch nicht richtig.

Vor den Einfügungen:

```text
height(y) = 2
balance(y) = 0
```

Nach beiden Einfügungen:

```text
height(y) = 3
balance(y) = 0
```

Der Balancefaktor ist wieder `0`, aber die Höhe ist trotzdem gewachsen.

Wenn `T2` deshalb bei `y` beendet:

```text
T2 sieht balance(y) = 0
T2 nimmt irrtümlich an, dass keine Höhenänderung propagiert wird
T2 beendet
```

und `T1` später bei `z` rotiert und ebenfalls beendet, erreicht keiner der beiden Threads `p`.

Diese Variante wäre ein besonders direkter dauerhafter Fehler.

---

# 13. Vollständiger fehlerhafter Ablauf

Ein vollständig konkreter Ablauf könnte daher so aussehen:

```text
Ausgangszustand:
    height(L) = 2
    height(z) = 3
    balance(p) = -1

1. T1 fügt a1 unter a ein.

2. T2 fügt b1 unter b ein.

3. Danach:
       height(a) = 2
       height(b) = 2
       height(y) = 3
       balance(y) = 0
       height(z) = 4
       balance(z) = +2

4. T2 beginnt Repair von b1 nach oben.

5. T2 erreicht y.

6. T2 sieht:
       balance(y) = 0

7. T2 beendet aufgrund einer ungeeigneten Regel:
       "balance == 0, also keine weitere Propagation"

8. T1 erreicht z.

9. T1 sieht:
       balance(z) = +2
       balance(y) = 0

10. T1 führt eine Rechtsrotation bei z durch.

11. Nach der Rotation:
        balance(z) = +1
        balance(y) = -1
        height(y) = 4

12. T1 beendet aufgrund der Regel:
        "Nach einer Rotation ist Repair abgeschlossen."

13. p hat jetzt:
        height(L) = 2
        height(y) = 4
        balance(p) = -2

14. Es existiert kein aktiver Repair-Thread mehr.

15. Der AVL-Fehler bei p bleibt dauerhaft bestehen.
```

Dieser Ablauf ist ein echtes Gegenbeispiel, **falls** dein Algorithmus die beiden genannten Abbruchregeln besitzt:

```text
T2:
balance == 0
    =>
Repair beenden

T1:
Rotation durchgeführt
    =>
Repair beenden
```

---

# 14. Was genau muss geprüft werden?

Die relevante Höhe ist nicht einfach die neue Höhe von `z`.

Nach der Rotation ist `z` nicht mehr die Wurzel des reparierten Teilbaums.

Verglichen werden muss:

```text
H_before =
    Höhe des gesamten Teilbaums,
    der vor den konkurrierenden Einfügungen unter p hing

H_after =
    Höhe des gesamten Teilbaums,
    der nach der Rotation unter p hängt
```

Im Beispiel:

```text
H_before = height(z_before) = 3
H_after  = height(y_after)  = 4
```

Deshalb muss die Höhenänderung zu `p` propagiert werden:

```text
deltaHeight = H_after - H_before = +1
```

Das praktische Problem ist allerdings:

> Woher kennt `T1` im Concurrent-Fall zuverlässig `H_before`?

Die unmittelbar vor der Rotation gelesene Höhe von `z` ist dafür nicht geeignet:

```text
height(z_immediately_before_rotation) = 4
height(y_after_rotation)              = 4
```

Ein Vergleich dieser beiden Werte würde ergeben:

```text
4 == 4
```

und fälschlich suggerieren, dass keine Höhenänderung nach oben propagiert werden muss.

Für `p` ist aber der relevante Vergleich:

```text
ursprünglich sichtbare Höhe = 3
neue sichtbare Höhe         = 4
```

Die sichere Lösung kann daher nicht ohne Weiteres nur lauten:

```java
int oldHeight = height(z);   // direkt vor Rotation
rotate(z);
int newHeight = height(newRoot);

if (newHeight == oldHeight) {
    return;
}
```

Denn hier wäre:

```text
oldHeight = 4
newHeight = 4
```

obwohl `p` gegenüber seinem zuvor stabilen Zustand eine Erhöhung von `3` auf `4` erfahren hat.

---

# 15. Präziseste Schlussfolgerung

Das Beispiel zeigt drei getrennte Sachverhalte:

## Aussage 1: Die Rotation selbst ist korrekt

Nach der Rotation sind `y` und `z` lokal AVL-korrekt:

```text
balance(y) = -1
balance(z) = +1
```

## Aussage 2: Eine weitere Rotation kann oberhalb notwendig sein

Der reparierte Teilbaum bleibt um eins höher als im Ausgangszustand:

```text
3 -> 4
```

Dadurch wird:

```text
balance(p) = -2
```

## Aussage 3: Der dauerhafte Fehler hängt von den Abbruchregeln ab

Der Fehler bleibt nur bestehen, wenn alle noch möglichen Repair-Threads abbrechen, bevor einer von ihnen `p` überprüft.

Damit ist das Beispiel kein vollständiger Beweis gegen jeden Concurrent-AVL-Algorithmus.

Es ist aber ein konkretes Gegenbeispiel gegen die allgemeine Regel:

```text
Eine erfolgreiche Rotation bedeutet immer,
dass oberhalb keine weitere Reparatur nötig ist.
```

Diese Regel gilt im beschriebenen Concurrent-Szenario nicht.

---

# Ergebnis

Die ursprüngliche Vermutung lässt sich jetzt genauer formulieren:

> Nicht die Rotation bei `z` ist falsch. Falsch wäre die Annahme, dass diese Rotation die gesamte relevante Höhenänderung zwingend absorbiert.

Der kritische Ablauf ist:

```text
z wird lokal repariert
    ->
der rotierte Teilbaum bleibt höher als im Ausgangszustand
    ->
p wird unbalanciert
    ->
T1 beendet nach der Rotation
    ->
T2 beendet wegen einer Balance-, Versions-, Parent- oder Ownership-Regel
    ->
niemand repariert p
```

Besonders prüfen solltest du deshalb in deiner Implementierung:

```text
1. Unter welcher exakten Bedingung beendet ein Repair einen Knoten
   mit balance == 0?

2. Liest der Repair den Parent jeweils neu oder verwendet er einen
   vor einer Rotation zwischengespeicherten Parent?

3. Was passiert, wenn sich der Parent während des Repairs ändert?

4. Führt eine fehlgeschlagene Revalidierung zum Abbruch oder zu einem
   Neustart am aktuellen Knoten?

5. Beendet der rotierende Thread immer nach der ersten Rotation?

6. Gibt es eine garantierte Zuständigkeit dafür, eine verbleibende
   Höhenänderung bis zum ersten stabilen Vorfahren weiterzutragen?
```
