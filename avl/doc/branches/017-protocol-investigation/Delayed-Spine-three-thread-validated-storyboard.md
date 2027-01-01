# Long-spine walkthrough: Delayed Sequential Extraction-Spine Invalidation

**Illustrative source-informed walkthrough.** D deletes key 50, successor 55 has inward child 57. R searches for 55
through the old left spine; U searches 95 in the unaffected right subtree. This is a focused BST topology, not an
AVL-balanced fixture or captured execution trace.

## What to watch

- **Blue:** stable ownership without odd version. A reader can still traverse, although an operation needing the same
  structural lock may wait.
- **Red:** short-lived odd `structureVersion` marking, or retained critical mark.
- **Order:** `80 → 70 → 65` are invalidated sequentially **after** transplantation; immediate parent `60` is handled in
  the extraction commit.
- **Independent path:** `80 → 90 → 95` does not traverse the invalidated left spine. U can continue while D owns the
  spine. Operations requiring a D-owned ancestor or later AVL repair may still contend.

## Frames

**Thread tracks:** 🥷 D = `delete(50)`; 🕵 R = `lookup(55)` through the historical spine; 🕵 U = `lookup(95)` through the
unaffected right subtree. R and U remain visible in every frame.

### 00. Initial optimistic routes

R follows an older path toward key 55. U reads key 95 in the unaffected right subtree. Versions are even; RSG values are
baseline g.

```mermaid
block-beta
    columns 13

    space N50(("🔓_ 50")) space:11
    N30(("🔓_ 30")) G50["🥷 D ⚙️<br/>🕵 R 🔍<br/>🕵 U 🔍"] space:7 N80(("🔓_ 80")) space:3
    space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space
    space:5 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:6
    space:2 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N70,N90,N65,N75,N85,N95,N60,N67,N55,N62,N57 free
    class G50 note
```

### 01. Stable lock 50

D owns target 50 (and omitted parent G). Stable ownership alone leaves structureVersion even.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) G50["🥷 D ⚙️<br/>🕵 R 🔍"] space:7 N80(("🔓_ 80")) space:3
    space:7 N70(("🔓_ 70")) space G80["🕵 U 🔍"] space N90(("🔓_ 90")) space
    space:5 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:6
    space:2 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N50 -.- G50
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N80,N70,N90,N65,N75,N85,N95,N60,N67,N55,N62,N57 free
    class N50 stable
    class G50,G80 note
```

### 02. Stable lock 80

D owns 80 but 90, 85, 95 are not locked by D. U can continue its lookup.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) space:8 N80(("🔒D 80")) space:3
    space:7 N70(("🔓_ 70")) space G80["🥷 D ⚙️<br/>🕵 R 🔍<br/>🕵 U 🔍"] space N90(("🔓_ 90")) space
    space:5 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:6
    space:2 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N70,N90,N65,N75,N85,N95,N60,N67,N55,N62,N57 free
    class N50,N80 stable
    class G80 note
```

### 03. Stable lock 70

R can traverse stable-owned 70 optimistically because its structureVersion remains even.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) space:8 N80(("🔒D 80")) space:3
    space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:5 N65(("🔓_ 65")) space G70["🥷 D ⚙️<br/>🕵 R 🔍"] N75(("🔓_ 75")) space N85(("🔓_ 85")) G90["🕵 U 🔍"] N95(("🔓_ 95"))
    space:3 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:6
    space:2 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N70 -.- G70
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N65,N75,N85,N95,N60,N67,N55,N62,N57 free
    class N50,N80,N70 stable
    class G70,G90 note
```

### 04. Stable lock 65

The right child 75 of 70 and right child 67 of 65 are not owned by D.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) space:8 N80(("🔒D 80")) space:3
    space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:5 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) G90["🕵 U 🔍"] N95(("🔓_ 95"))
    space:3 N60(("🔓_ 60")) space G65["🥷 D ⚙️<br/>🕵 R 🔍"] N67(("🔓_ 67")) space:6
    space:2 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N90 -.- G90
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N60,N67,N55,N62,N57 free
    class N50,N80,N70,N65 stable
    class G90,G65 note
```

### 05. Stable lock 60

The right child 62 of 60 remains outside the straight extraction spine.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) space:8 N80(("🔒D 80")) space:3
    space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:5 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space:2 N55(("🔓_ 55")) G60["🥷 D ⚙️<br/>🕵 R 🔍"] N62(("🔓_ 62")) space:8
    space:3 N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N55,N62,N57 free
    class N50,N80,N70,N65,N60 stable
    class G95,G60 note
```

### 06. Stable lock extreme 55

D reaches extreme successor 55, whose inward child is 57. All spine nodes are stable-owned, not globally write-marked.

```mermaid
block-beta
    columns 13

    space N50(("🔒D 50")) space:11
    N30(("🔓_ 30")) space:8 N80(("🔒D 80")) space:3
    space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:5 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space:2 N55(("🔒D 55")) space N62(("🔓_ 62")) space:8
    space:2 G55["🥷 D ⚙️<br/>🕵 R ⏳"] N57(("🔓_ 57")) space:9

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N95 -.- G95
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N62,N57 free
    class N50,N80,N70,N65,N60,N55 stable
    class G95,G55 note
```

### 07. Critical marks and transplantation

Critical marks on G, detached X=50, P=60, S=55 stay odd. 57 is spliced under 60. R approaching the old extreme edge must
not accept a stale negative result.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🥷 D ⚙️<br/>🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N70,N65 stable
    class N55,N60 write
    class G95,G60 note
```

### 08. Invalidate 80: mark

80.structureVersion: even v -> odd v+1. While red, 80 is not a valid optimistic traversal checkpoint.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space G80["🥷 D ⚙️"] space N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N80 -.- G80
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N70,N65 stable
    class N55,N80,N60 write
    class G80,G95,G60 note
```

### 09. Invalidate 80: RSG and unmark

80.RSG: g -> g+1; 80.structureVersion: v+1 -> v+2 (even). Its historical anchor is invalidated. D still owns its stable
lock.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space G70["🥷 D ⚙️"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N70 -.- G70
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N70,N65 stable
    class N55,N60 write
    class G70,G95,G60 note
```

### 10. Invalidate 70: mark

70.structureVersion: even -> odd. A traversal through the unaffected right child 75 may briefly retry if it encounters
this marking.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space G70["🥷 D ⚙️"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N70 -.- G70
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N65 stable
    class N55,N70,N60 write
    class G70,G95,G60 note
```

### 11. Invalidate 70: RSG and unmark

70.RSG increments once; its version becomes even again. The 90 branch remains outside this invalidation.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) G65["🥷 D ⚙️"] N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N65 -.- G65
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N70,N65 stable
    class N55,N60 write
    class G65,G95,G60 note
```

### 12. Invalidate 65: mark

65.structureVersion becomes odd while its historical key range is invalidated.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) G65["🥷 D ⚙️"] N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N65 -.- G65
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N70 stable
    class N55,N65,N60 write
    class G65,G95,G60 note
```

### 13. Invalidate 65: RSG and unmark

65.RSG increments and its version returns to even. The immediate former extreme parent 60 was already handled during
extraction and remains critically marked.

```mermaid
block-beta
    columns 11

    space N55(("🔒D 55")) space:9
    N30(("🔓_ 30")) space:6 N80(("🔒D 80")) space:3
    space:5 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔒D 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) G60["🥷 D ⚙️<br/>🕵 R ⏳"] N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N95 -.- G95
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N75,N85,N95,N67,N57,N62 free
    class N80,N70,N65 stable
    class N55,N60 write
    class G95,G60 note
```

### 14. Release critical markings

After all intermediate invalidations, D unmarks S/P/X/G and releases stable locks. R rejects stale anchors and can find
promoted 55. U can still find 95.

```mermaid
block-beta
    columns 11

    space N55(("🔓_ 55")) space:9
    N30(("🔓_ 30")) G55["🕵 R ⚙️"] space:5 N80(("🔓_ 80")) space:3
    space:5 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space
    space:3 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 N60(("🔓_ 60")) space N67(("🔓_ 67")) space:5 G95["🕵 U ⚙️"]
    space N57(("🔓_ 57")) space N62(("🔓_ 62")) space:7

    %% Tree edges
    N55 --- N30
    N55 --- N80
    N80 --- N70
    N80 --- N90
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N90 --- N95
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N55 -.- G55
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N80,N70,N90,N65,N75,N85,N95,N60,N67,N57,N62 free
    class G55,G95 note
```

## Traversal implications

1. **Before marking:** stable ownership does not itself block an optimistic traversal. Readers can enter side branches
   without waiting on the structural lock.
2. **During each short marking:** readers whose validation includes that marked node may retry or wait. This does not
   make the entire subtree write-locked.
3. **After RSG increment:** an old recovery anchor at that node must fail generation validation, even after its
   structure version returns to even.
4. **Until the last increment:** retained odd versions on G, X, P and S prevent accepting the obsolete deep-successor
   route.
5. **After release:** R recovers from a valid anchor/root; U can use the unaffected right subtree. This is an
   illustrative correctness argument, not a complete linearizability proof.

## Observable outcomes (illustrative schedule)

- **D:** `delete(50)` returns the detached original node 50. The promoted 55 remains live.
- **R:** `lookup(55)` returns **FOUND (55)** after discarding an invalid historical route; R does not vanish during the
  invalidation frames.
- **U:** `lookup(95)` returns **FOUND (95)**. U crosses stable-owned 80 while its version is even and can finish on the
  unaffected 90 → 95 branch without a retry *caused by stable ownership*.
- **Boundary:** If U validates 80 during its short odd-version marking, U can retry. Our illustrated U has already
  passed 80 before that mark. Thus the contrast is conditional and accurately tied to timing.

## Fidelity and efficiency

- D marks critical nodes **before** transplantation; only intermediate spine nodes 80, 70, 65 receive their brief
  marking/RSG increment **after** transplantation.
- Stable ownership on the spine does not automatically block optimistic reads of the right branches. The right branch
  rooted at 90 is not write-marked by D.
- This is an illustrative source-informed schedule, not a captured Java execution trace or a proof of linearizability.
  Individual version writes and pointer assignments not shown as separate pictures are explained in captions.
