# KI010 deep successor false-negative storyboard

Test: `AvlTreeDeepSuccessorFalseNegativeTest.deleteOfPromotedSuccessorMustNotReturnNullFromOldSpine`.

**Evidence limitation:** The test establishes the latch interleaving, but the implementation-level lock/mark order below
is illustrative, not verified from `AvlTree.java`. The pointer transplant is combined into one conceptual frame, so this
is **not yet** the requested exact mutation-by-mutation execution record.

**Legend:** 🥷 A deletes 60; 🥷 B deletes 50; 🔓 free; 🔒 blue stable; 🔒 red write-marked; 🪦 deleted and disconnected; ⏳
paused; ⚙️ active. A remains paused at 80 in every B frame. Thread annotations have transparent backgrounds
(`fill:none`), are grouped by target node, and are placed by the skill generator.

## 00 Initial tree

Initial topology (illustrative pending source verification).

```mermaid
block-beta
    columns 11

    space:3 N50(("🔓_ 50")) space:7
    space N30(("🔓_ 30")) space:5 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space:3 N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N20,N40,N65,N90,N60,N70,N85,N95 free
```

## 01 A searches

A starts delete (60).

```mermaid
block-beta
    columns 11

    space:3 N50(("🔓_ 50")) space:7
    space N30(("🔓_ 30")) space G50["🥷 A 🔍"] space:3 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space:3 N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N20,N40,N65,N90,N60,N70,N85,N95 free
    class G50 note
```

## 02 A paused

A is suspended at compare (80).

```mermaid
block-beta
    columns 11

    space:3 N50(("🔓_ 50")) space:7
    space N30(("🔓_ 30")) space:5 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N20,N40,N65,N90,N60,N70,N85,N95 free
    class G80 note
```

## 03 B starts

B begins delete (50); A stays paused at 80.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔓_ 50")) space:7
    space N30(("🔓_ 30")) space G50["🥷 B 🔍"] space:3 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N50 -.- G50
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N20,N40,N65,N90,N60,N70,N85,N95 free
    class G50,G80 note
```

## 04 Lock 50

Illustrative: B acquires stable ownership of 50, one lock transition per frame.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔓_ 30")) space G50["🥷 B ⚙️"] space:3 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N50 -.- G50
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N80,N20,N40,N65,N90,N60,N70,N85,N95 free
    class N50 stable
    class G50,G80 note
```

## 05 Lock 30

Illustrative: B acquires stable ownership of 30, one lock transition per frame.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) G30["🥷 B ⚙️"] N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N30 -.- G30
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N80,N20,N40,N65,N90,N60,N70,N85,N95 free
    class N50,N30 stable
    class G30,G80 note
```

## 06 Lock 80

Illustrative: B acquires stable ownership of 80, one lock transition per frame.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔓_ 65")) space G80["🥷 A ⏳<br/>🥷 B ⚙️"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N65,N90,N60,N70,N85,N95 free
    class N50,N30,N80 stable
    class G80 note
```

## 07 Lock 65

Illustrative: B acquires stable ownership of 65, one lock transition per frame.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔓_ 60")) G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N60,N70,N85,N95 free
    class N50,N30,N80,N65 stable
    class G80,G65 note
```

## 08 Lock 60

Illustrative: B acquires stable ownership of 60, one lock transition per frame.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔒B 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:4 G60["🥷 B ⚙️"] space:6

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N50,N30,N80,N65,N60 stable
    class G80,G60 note
```

## 09 Mark 50

Illustrative: B write-marks 50.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space G50["🥷 B ⚙️"] space:3 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔒B 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N50 -.- G50
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80,N65,N60 stable
    class N50 write
    class G50,G80 note
```

## 10 Mark 60

Illustrative: B write-marks 60.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔒B 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:4 G60["🥷 B ⚙️"] space:6

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80,N65 stable
    class N50,N60 write
    class G80,G60 note
```

## 11 Mark 65

Illustrative: B write-marks 65.

```mermaid
block-beta
    columns 11

    space:3 N50(("🔒B 50")) space:7
    space N30(("🔒B 30")) space:5 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space:2 N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 N60(("🔒B 60")) G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80 stable
    class N50,N65,N60 write
    class G80,G65 note
```

## 12 Transplant

Conceptual combined pointer update, NOT an atomic source-verified operation. Node 50 is detached and shown separately.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space G60["🥷 B ⚙️"] space:2 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N60 -.- G60
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80 stable
    class N60,N65 write
    class G60,G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 13 Invalidate 80

Illustrative range-shrink invalidation of old spine.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳<br/>🥷 B ⚙️"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30 stable
    class N60,N80,N65 write
    class G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 14 Unmark 80

Illustrative completion of invalidation.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳<br/>🥷 B ⚙️"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80 stable
    class N60,N65 write
    class G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 15 Unmark 65

Illustrative removal of write mark 65.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N30,N80,N65 stable
    class N60 write
    class G80,G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 16 Unmark 60

Illustrative removal of write mark 60.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space G60["🥷 B ⚙️"] space:2 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N60 -.- G60
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N60,N30,N80,N65 stable
    class G60,G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 17 Unmark 50

Illustrative removal of write mark 50.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔒B 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N40,N90,N70,N85,N95 free
    class N60,N30,N80,N65 stable
    class G80,G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 18 Unlock 60

Illustrative stable ownership release 60.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔒B 30")) space G60["🥷 B ⚙️"] space:2 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔒B 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N60 -.- G60
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N20,N40,N90,N70,N85,N95 free
    class N30,N80,N65 stable
    class G60,G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 19 Unlock 65

Illustrative stable ownership release 65.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔒B 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N20,N40,N65,N90,N70,N85,N95 free
    class N30,N80 stable
    class G80,G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 20 Unlock 80

Illustrative stable ownership release 80.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔒B 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space G80["🥷 A ⏳<br/>🥷 B ⚙️"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N80,N20,N40,N65,N90,N70,N85,N95 free
    class N30 stable
    class G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 21 Unlock 30

Illustrative stable ownership release 30.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔓_ 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) G30["🥷 B ⚙️"] N40(("🔓_ 40")) space N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N30 -.- G30
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N20,N40,N65,N90,N70,N85,N95 free
    class G30,G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 22 Unlock 50

Illustrative stable ownership release 50.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔓_ 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space G80["🥷 A ⏳"] space N90(("🔓_ 90")) space
    space:4 G65["🥷 B ⚙️"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N20,N40,N65,N90,N70,N85,N95 free
    class G80,G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 23 A resumes

The test releases A after B completes; A continues its old descent.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔓_ 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space G80["🥷 A 🔍"] space N90(("🔓_ 90")) space
    space:5 N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N20,N40,N65,N90,N70,N85,N95 free
    class G80 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 24 A at 65

Historical failing stale path: A reaches 65.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔓_ 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space:3 N90(("🔓_ 90")) space
    space:4 G65["🥷 A 🔍"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N20,N40,N65,N90,N70,N85,N95 free
    class G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## 25 Historical false negative

Historical bug: A could return null despite promoted 60. Corrected KI010 behavior retries rather than accepting this
false negative.

```mermaid
block-beta
    columns 10

    space:3 N60(("🔓_ 60")) space:6
    space N30(("🔓_ 30")) space:4 N80(("🔓_ 80")) space:3
    N20(("🔓_ 20")) space N40(("🔓_ 40")) space N65(("🔓_ 65")) space:3 N90(("🔓_ 90")) space
    space:4 G65["🥷 A ⏳"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N65
    N80 --- N90
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N20,N40,N65,N90,N70,N85,N95 free
    class G65 note

    %% Detached node, not part of the reachable tree
    N50(("🪦_ 50"))
    class N50 deleted
```

## Verification needed

The exact current `AvlTree.java` is needed to verify pointer mutation order, locking, marking, range-generation
increments, and AVL repair. The disconnected node is rendered as a standalone Mermaid block; its exact on-screen
position has not been renderer-verified.
