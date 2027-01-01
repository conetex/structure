# AVL delete baseline: deep-successor transplant with a longer spine

The same uncontended `delete(50)` path, with two extra spine nodes between `80` and `60`: `70` with right child `75`,
and `65` with right child `67`. All other nodes and roles are unchanged. This is a source-derived illustration of the
commit path, using a deliberately unbalanced BST, not an observed JVM execution. `D` is the only active thread.

## Starting tree and notation

- Descent: `80.left = 70`, `70.left = 65`, `65.left = 60`, `60.left = 55`. The historical `spine` list is
  `[80, 70, 65, 60]`; the helper's `owned` list is `[70, 65, 60, 55]`.
- `candidateParent = 100`, `target = 50`, `sideRoot = 80`, helper `parent = 60`, `extreme = 55`, `replacingChild = 57`.
  Stored heights are assumed to match the starting topology (`30.height = 3`, `80.height = 6`, `50.height = 7`). The
  sentinel and the unrelated right side of `100` are omitted.
- Black means unlocked; blue means `D` holds the structure lock and the version is even; red means `D` holds it and the
  version is odd. These colors do not describe Java monitor state. All deltas are relative to each node's starting
  value; omitted entries are zero. Thread notes indicate the current event. A note below a deepest leaf needs one final
  row.
- Solid edges show live child links. The far-right column is reserved for an off-tree node: temporarily unreachable `55`
  during extraction, then detached `50` after transplant. Only unlocked, detached `50` gets the gray tombstone.
  Historical references are described separately.

## Event index

| Phase                                                 | Frames                             |
|-------------------------------------------------------|------------------------------------|
| Optimistic descent and target selection               | [00](#frame-00) to [01](#frame-01) |
| Stable lock acquisition down to the successor         | [02](#frame-02) to [08](#frame-08) |
| Marking and cutting the successor out of its old edge | [09](#frame-09) to [17](#frame-17) |
| Transplant and top-down spine invalidation            | [18](#frame-18) to [24](#frame-24) |
| Mark clearing and lock release                        | [25](#frame-25) to [35](#frame-35) |
| Shared repair entry                                   | [36](#frame-36)                    |

## Frame 00

**Read `100` during `optimisticSearch(50, state)`**

Start at the omitted root sentinel and follow its right edge. At `100`, select the left edge.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔓_ 100")) space
    space:5 N50(("🔓_ 50")) space:10 G100["🧌 D 👓"] space
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N100 -.- G100

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N100,N50,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class G100 note
```

## Frame 01

**Find `50`**

The search returns `true` with `state.current = 50`; `delete` reads its observed parent `100`.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔓_ 100")) space
    space:5 N50(("🔓_ 50")) space:12
    space:2 N30(("🔓_ 30")) space:2 G50["🧌 D 👓"] space:7 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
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
    class N100,N50,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class G50 note
```

## Frame 02

**`100.lockStructureStable()`**

Validate the reciprocal edge to `50`.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔓_ 50")) space:10 G100["🧌 D 🔨"] space
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N100 -.- G100

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class N100 stable
    class G100 note
```

## Frame 03

**`50.lockStructureStable()`**

Stored child heights 3 and 6 select the successor side.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:2 G50["🧌 D 🔨"] space:7 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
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
    class N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class N100,N50 stable
    class G50 note
```

## Frame 04

**`80.lockStructureStable()`**

The non-null inner child `70` selects the deep path. `80` stays locked on entry to the helper.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space G80["🧌 D 🔨"] space N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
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
    class N30,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class N100,N50,N80 stable
    class G80 note
```

## Frame 05

**`70.lockStructureStable()`**

Validate `80.left == 70` and `70.parent == 80`. `70.left` exists, so add `70` to `spine` and descend.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space G70["🧌 D 🔨"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N65,N75,N85,N60,N67,N55,N62,N57 free
    class N100,N50,N80,N70 stable
    class G70 note
```

## Frame 06

**`65.lockStructureStable()`**

Validate `70.left == 65` and `65.parent == 70`. `65.left` exists, so add `65` to `spine` and descend.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space G65["🧌 D 🔨"] N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N60,N67,N55,N62,N57 free
    class N100,N50,N80,N70,N65 stable
    class G65 note
```

## Frame 07

**`60.lockStructureStable()`**

Validate `65.left == 60` and `60.parent == 65`. `60.left` exists, so add `60` to `spine` and descend.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔓_ 55")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N55,N62,N57 free
    class N100,N50,N80,N70,N65,N60 stable
    class G60 note
```

## Frame 08

**`55.lockStructureStable()`**

Validate `60.left == 55` and `55.parent == 60`. `55.left == null`, so `55` is `extreme`; it is not added to `spine`.

`structureVersion` deltas: none. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:6 G55["🧌 D 🔨"] N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62,N57 free
    class N100,N50,N80,N70,N65,N60,N55 stable
    class G55 note
```

## Frame 09

**`60.lockedMarkStructureOn()`**

`structureVersion` deltas: `60: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62,N57 free
    class N100,N50,N80,N70,N65,N55 stable
    class N60 write
    class G60 note
```

## Frame 10

**`55.lockedMarkStructureOn()`**

`structureVersion` deltas: `55: +1`, `60: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:6 G55["🧌 D 🔨"] N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62,N57 free
    class N100,N50,N80,N70,N65 stable
    class N60,N55 write
    class G55 note
```

## Frame 11

**`100.lockedMarkStructureOn()`**

`structureVersion` deltas: `55: +1`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:10 G100["🧌 D 🔨"] space
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N100 -.- G100

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62,N57 free
    class N50,N80,N70,N65 stable
    class N100,N60,N55 write
    class G100 note
```

## Frame 12

**`50.lockedMarkStructureOn()`**

`structureVersion` deltas: `50: +1`, `55: +1`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:2 G50["🧌 D 🔨"] space:7 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔓_ 57")) space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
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
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62,N57 free
    class N80,N70,N65 stable
    class N100,N50,N60,N55 write
    class G50 note
```

## Frame 13

**`57.lockStructureStable()`**

Inside `extractExtremeChildLocked(50, 55, true)`, after all four outer marks.

`structureVersion` deltas: `50: +1`, `55: +1`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔒D 57")) space:10
    space:7 G57["🧌 D 🔨"] space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N57 -.- G57

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62 free
    class N80,N70,N65,N57 stable
    class N100,N50,N60,N55 write
    class G57 note
```

## Frame 14

**`57.lockedMarkStructureOn()`**

The helper marks `57` even though `57` itself receives only a parent-pointer write.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +1`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N55(("🔒D 55")) space N62(("🔓_ 62")) space:9
    space:7 N57(("🔒D 57")) space:10
    space:7 G57["🧌 D 🔨"] space:10

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N55
    N60 --- N62
    N55 --- N57

    %% Thread group associations
    N57 -.- G57

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62 free
    class N80,N70,N65 stable
    class N100,N50,N60,N55,N57 write
    class G57 note
```

## Frame 15

**Cut `55` out of its former position**

Order: `60.removedLeft = 55`, `60.left = 57`, `57.parent = 60`. `55` temporarily has no incoming live child edge.
`60.removedLeft` and `D` still reference it. `55.parent` still points to `60`, and `55.right` still points to `57`.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +1`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N55(("🔒D 55"))
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔒D 57")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62 free
    class N80,N70,N65 stable
    class N100,N50,N60,N57 write
    class G60 note
    class N55 write
```

## Frame 16

**`57.lockedMarkStructureOff()`**

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N55(("🔒D 55"))
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔒D 57")) space N62(("🔓_ 62")) space:9
    space:6 G57["🧌 D 🔨"] space:11

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N57 -.- G57

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N62 free
    class N80,N70,N65,N57 stable
    class N100,N50,N60 write
    class G57 note
    class N55 write
```

## Frame 17

**`57.unlockStructure()`**

`57` is unlocked before the successor takes over the target position.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: none.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N55(("🔒D 55"))
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9
    space:6 G57["🧌 D 🔨"] space:11

    %% Tree edges
    N100 --- N50
    N50 --- N30
    N50 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N57 -.- G57

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N50,N60 write
    class G57 note
    class N55 write
```

### Ordered writes between frames 17 and 18

`60`, `55`, `100`, and `50` stay red. `targetAlreadyMarked` is true, so the helper does not mark the target or target
parent again. The intermediate references are listed rather than rendered as a valid tree.

| Order | Write                                               |
|-------|-----------------------------------------------------|
| 1     | `55.left = null` (already null)                     |
| 2     | `55.right = null`                                   |
| 3     | `55.left = 30`                                      |
| 4     | `30.parent = 55` (unlocked)                         |
| 5     | `55.right = 80`                                     |
| 6     | `80.parent = 55` (blue)                             |
| 7     | `100.left = 55` (live incoming child edge restored) |
| 8     | `55.parent = 100`                                   |
| 9     | `55.height = 50.height` (copy stored height 7)      |
| 10    | `50.left = null`                                    |
| 11    | `50.right = null`                                   |
| 12    | `50.parent = null`                                  |
| 13    | `60.lockedIncrementRangeShrinkGeneration()` (red)   |

## Frame 18

**`extractExtremeChildLocked(...)` returns**

`55` has replaced `50`; the four outer marks are still held.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `100: +1`. `rangeShrinkGeneration` deltas: `60: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N55,N60 write
    class G60 note
    class N50 write
```

## Frame 19

**`80.lockedMarkStructureOn()`**

The top-down spine loop next calls `80.lockedIncrementRangeShrinkGeneration()` while this mark is active. No child or
parent edge changes here.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `80: +1`, `100: +1`. `rangeShrinkGeneration` deltas:
`60: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space G80["🧌 D 🔨"] space N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N70,N65 stable
    class N100,N55,N80,N60 write
    class G80 note
    class N50 write
```

## Frame 20

**`80.lockedMarkStructureOff()`**

The generation increment is now reflected below. `80` remains stable-locked.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `80: +2`, `100: +1`. `rangeShrinkGeneration` deltas:
`60: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space G80["🧌 D 🔨"] space N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N55,N60 write
    class G80 note
    class N50 write
```

## Frame 21

**`70.lockedMarkStructureOn()`**

The top-down spine loop next calls `70.lockedIncrementRangeShrinkGeneration()` while this mark is active. No child or
parent edge changes here.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `70: +1`, `80: +2`, `100: +1`.
`rangeShrinkGeneration` deltas: `60: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🧌 D 🔨"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N65 stable
    class N100,N55,N70,N60 write
    class G70 note
    class N50 write
```

## Frame 22

**`70.lockedMarkStructureOff()`**

The generation increment is now reflected below. `70` remains stable-locked.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `70: +2`, `80: +2`, `100: +1`.
`rangeShrinkGeneration` deltas: `60: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🧌 D 🔨"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N55,N60 write
    class G70 note
    class N50 write
```

## Frame 23

**`65.lockedMarkStructureOn()`**

The top-down spine loop next calls `65.lockedIncrementRangeShrinkGeneration()` while this mark is active. No child or
parent edge changes here.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `65: +1`, `70: +2`, `80: +2`, `100: +1`.
`rangeShrinkGeneration` deltas: `60: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space G65["🧌 D 🔨"] N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70 stable
    class N100,N55,N65,N60 write
    class G65 note
    class N50 write
```

## Frame 24

**`65.lockedMarkStructureOff()`**

The generation increment is now reflected below. `65` remains stable-locked. The loop skips `60`: extraction already
incremented its generation.

`structureVersion` deltas: `50: +1`, `55: +1`, `57: +2`, `60: +1`, `65: +2`, `70: +2`, `80: +2`, `100: +1`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space G65["🧌 D 🔨"] N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N55,N60 write
    class G65 note
    class N50 write
```

## Frame 25

**`50.lockedMarkStructureOff()`**

`structureVersion` deltas: `50: +2`, `55: +1`, `57: +2`, `60: +1`, `65: +2`, `70: +2`, `80: +2`, `100: +1`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:11 G50["🧌 D 🔨"]
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N80,N70,N65 stable
    class N100,N55,N60 write
    class N50 stable
    N50 -.- G50
    class G50 note
```

## Frame 26

**`100.lockedMarkStructureOff()`**

`structureVersion` deltas: `50: +2`, `55: +1`, `57: +2`, `60: +1`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:10 G100["🧌 D 🔨"] space
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N100 -.- G100

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N100,N80,N70,N65 stable
    class N55,N60 write
    class G100 note
    class N50 stable
```

## Frame 27

**`55.lockedMarkStructureOff()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +1`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:2 G55["🧌 D 🔨"] space:7 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N100,N55,N80,N70,N65 stable
    class N60 write
    class G55 note
    class N50 stable
```

## Frame 28

**`60.lockedMarkStructureOff()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N100,N55,N80,N70,N65,N60 stable
    class G60 note
    class N50 stable
```

## Frame 29

**`55.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:2 G55["🧌 D 🔨"] space:7 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N20,N40,N90,N10,N45,N75,N85,N67,N57,N62 free
    class N100,N80,N70,N65,N60 stable
    class G55 note
    class N50 stable
```

## Frame 30

**`60.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N20,N40,N90,N10,N45,N75,N85,N60,N67,N57,N62 free
    class N100,N80,N70,N65 stable
    class G60 note
    class N50 stable
```

## Frame 31

**`65.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space G65["🧌 D 🔨"] N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N20,N40,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class N100,N80,N70 stable
    class G65 note
    class N50 stable
```

## Frame 32

**`70.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space G70["🧌 D 🔨"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class N100,N80 stable
    class G70 note
    class N50 stable
```

## Frame 33

**`80.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space G80["🧌 D 🔨"] space N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class N100 stable
    class G80 note
    class N50 stable
```

## Frame 34

**`50.unlockStructure()`**

The detached target is now unlocked; render its tombstone.

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🪦_ 50"))
    space:5 N55(("🔓_ 55")) space:11 G50["🧌 D 🔨"]
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class N100 stable
    class N50 deleted
    N50 -.- G50
    class G50 note
```

## Frame 35

**`100.unlockStructure()`**

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔓_ 100")) N50(("🪦_ 50"))
    space:5 N55(("🔓_ 55")) space:10 G100["🧌 D 🔨"] space
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) space N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N100 -.- G100

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N100,N55,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class G100 note
    class N50 deleted
```

## Frame 36

**Enter shared repair at `60`**

The helper returns `ExtremeDeletionCommit(55, 60)`. The same `D` calls `60.rebalanceRepairWithWriteLocksImpl(60)` using
`formerParent`, not the promoted successor. The baseline stops before the first repair lock.

`structureVersion` deltas: `50: +2`, `55: +2`, `57: +2`, `60: +2`, `65: +2`, `70: +2`, `80: +2`, `100: +2`.
`rangeShrinkGeneration` deltas: `60: +1`, `65: +1`, `70: +1`, `80: +1`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔓_ 100")) N50(("🪦_ 50"))
    space:5 N55(("🔓_ 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔓_ 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔓_ 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔓_ 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔓_ 60")) space:2 N67(("🔓_ 67")) space:7
    space:6 N57(("🔓_ 57")) G60["🧌 D 🔨"] N62(("🔓_ 62")) space:9

    %% Tree edges
    N100 --- N55
    N55 --- N30
    N55 --- N80
    N30 --- N20
    N30 --- N40
    N80 --- N70
    N80 --- N90
    N20 --- N10
    N40 --- N45
    N70 --- N65
    N70 --- N75
    N90 --- N85
    N65 --- N60
    N65 --- N67
    N60 --- N57
    N60 --- N62

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N100,N55,N30,N80,N20,N40,N70,N90,N10,N45,N65,N75,N85,N60,N67,N57,N62 free
    class G60 note
    class N50 deleted
```

## What the extra spine nodes show

1. Stable locks accumulate on the descent: `80`, `70`, `65`, `60`, then `55`. The descent itself does not increment
   `structureVersion`.
2. `60` gets its `rangeShrinkGeneration` increment in extraction. After the transplant, the loop marks, increments, and
   unmarks `80`, then `70`, then `65`, one node at a time. `75` and `67` remain unlocked and unmarked throughout.
3. All the spine locks remain held until the invalidation loop and outer mark clearing are finished. The helper releases
   `55`, `60`, `65`, `70`; the caller then releases `80`, `50`, `100`.

The transfer order and temporary gap in live child reachability of `55` are unchanged. Repair is outside the graphical
scope; this example does not predict its rotations or claim that repair restores balance from an arbitrary starting BST.
