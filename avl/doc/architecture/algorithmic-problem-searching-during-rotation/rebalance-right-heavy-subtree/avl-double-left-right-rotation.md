# Left-right double rotation: baseline

One successful local repair iteration, inferred from `AvlTree.java`. `C` denotes insert-origin repair; the incoming
height snapshot is illustrative, not a claim that a lone insert into a quiescent tree produced it. No contention or
retries are assumed. Ancestors and unrelated branches are omitted. The implementation calls **one**
`rotateLeftRightLocked()` with all four marks held, not two separately exposed single rotations.

**Code anchors:** `repairLocalIterationWithParentMonitor`, `repairLocalIterationWithParentAndCurrentMonitors`,
`lockChildrenAndRebalance`, `rebalanceLeftHeavyLocked`, `rebalanceLeftHeavyLockedImpl1`,
`rebalanceLeftHeavyLockedImpl2`, `rotateLeftRightLocked()`, and `replaceChildLocked`.

`parent=40`, `current=80`, heavy child `50`, inner grandchild/pivot `65`. The outer child of `current` is `90`, the
outer child of the heavy child is `45`, and the transfer roots are `70` and `60`. At rotation selection, the heavy and
outer subtrees at `current` have stored heights 3 and 1; the heavy child's inner and outer subtrees have heights 2 and
1. The pivot's children both have height 1 and its stored height is 2. These satisfy the double-rotation selection and
input checks. For the ledger assume `current.height` is still 3 before the repair and that the other shown subtree
heights are correct. No height change at `parent` is claimed in this rotation call.

Black: free. Blue: `C` holds the structure lock and the version is even. Red: `C` holds the structure lock and the
version is odd. Version deltas are relative to each node's starting even value; monitor state is not encoded. A `C` note
points to the event target, not the whole lock set. The final row, when present, puts notes below the deepest leaves.
Solid edges show child references only.

| Node | `.parent` before → after            | `lockedMarkStructureOn()`? | Search wait case?                              |
|------|-------------------------------------|----------------------------|------------------------------------------------|
| `40` | outside fragment → outside fragment | Yes                        | No, parent unchanged                           |
| `45` | 50 → 50                             | No                         | No                                             |
| `50` | 80 → 65                             | Yes                        | [Yes](avl-double-left-right-search-wait-50.md) |
| `60` | 65 → 50                             | No                         | No, never marked                               |
| `65` | 50 → 40                             | Yes                        | [Yes](avl-double-left-right-search-wait-65.md) |
| `70` | 65 → 80                             | No                         | No, never marked                               |
| `80` | 40 → 65                             | Yes                        | [Yes](avl-double-left-right-search-wait-80.md) |
| `90` | 80 → 80                             | No                         | No                                             |

## Frame 00

**Before local repair acquires locks**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔓_ 40")) space:7
    space:4 N80(("🔓_ 80")) space:3
    space:2 N50(("🔓_ 50")) space:3 N90(("🔓_ 90")) space
    space N45(("🔓_ 45")) space N65(("🔓_ 65")) space:4
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N80,N50,N90,N45,N65,N60,N70 free
```

## Frame 01

**40.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N80(("🔓_ 80")) space:3
    space:2 N50(("🔓_ 50")) space:3 N90(("🔓_ 90")) space
    space N45(("🔓_ 45")) space N65(("🔓_ 65")) space:4
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N80,N50,N90,N45,N65,N60,N70 free
    class N40 stable
    class G40 note
```

## Frame 02

**80.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔓_ 50")) space G80["👷 C 🔨"] space N90(("🔓_ 90")) space
    space N45(("🔓_ 45")) space N65(("🔓_ 65")) space:4
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N90,N45,N65,N60,N70 free
    class N40,N80 stable
    class G80 note
```

## Frame 03

**50.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔓_ 90")) space
    space N45(("🔓_ 45")) G50["👷 C 🔨"] N65(("🔓_ 65")) space:4
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N90,N45,N65,N60,N70 free
    class N40,N80,N50 stable
    class G50 note
```

## Frame 04

**90.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔓_ 45")) space N65(("🔓_ 65")) space:2 G90["👷 C 🔨"] space
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N45,N65,N60,N70 free
    class N40,N80,N50,N90 stable
    class G90 note
```

## Frame 05

**45.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔓_ 65")) space:4
    space G45["👷 C 🔨"] N60(("🔓_ 60")) space N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N45 -.- G45

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N60,N70 free
    class N40,N80,N50,N90,N45 stable
    class G45 note
```

## Frame 06

**65.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔓_ 60")) G65["👷 C 🔨"] N70(("🔓_ 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N70 free
    class N40,N80,N50,N90,N45,N65 stable
    class G65 note
```

## Frame 07

**60.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) space N70(("🔓_ 70")) space:3
    space:2 G60["👷 C 🔨"] space:5

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N70 free
    class N40,N80,N50,N90,N45,N65,N60 stable
    class G60 note
```

## Frame 08

**70.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) space N70(("🔒C 70")) space:3
    space:4 G70["👷 C 🔨"] space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N80,N50,N90,N45,N65,N60,N70 stable
    class G70 note
```

## Frame 09

**40.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) space N70(("🔒C 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N80,N50,N90,N45,N65,N60,N70 stable
    class N40 write
    class G40 note
```

## Frame 10

**80.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space G80["👷 C 🔨"] space N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) space N70(("🔒C 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N90,N45,N65,N60,N70 stable
    class N40,N80 write
    class G80 note
```

## Frame 11

**50.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`, `50: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) G50["👷 C 🔨"] N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) space N70(("🔒C 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N90,N45,N65,N60,N70 stable
    class N40,N80,N50 write
    class G50 note
```

## Frame 12

**65.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`, `50: +1`, `65: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) G65["👷 C 🔨"] N70(("🔒C 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N90,N45,N60,N70 stable
    class N40,N80,N50,N65 write
    class G65 note
```

## Ordered writes between frames 12 and 13

All four nodes stay red throughout this ledger. Intermediate child references need not form a tree, so they are recorded
as writes instead of rendered as valid tree snapshots. Both transfer roots stay blue even when their `.parent` changes.
`replaceChildLocked` expands into the write to the attachment edge followed by the pivot parent write.

| Step | Write                        |
|------|------------------------------|
| 1    | `50.right = 60`              |
| 2    | `60.parent = 50`             |
| 3    | `80.left = 70`               |
| 4    | `70.parent = 80`             |
| 5    | `65.left = 50`               |
| 6    | `50.parent = 65`             |
| 7    | `50.rangeShrinkGeneration++` |
| 8    | `65.right = 80`              |
| 9    | `80.parent = 65`             |
| 10   | `40.right = 65`              |
| 11   | `65.parent = 40`             |
| 12   | `80.rangeShrinkGeneration++` |
| 13   | `50.height = 2`              |
| 14   | `80.height = 2`              |
| 15   | `65.height = 3`              |

## Frame 13

**rotateLeftRightLocked () returned**

Version deltas (nonzero only): `40: +1`, `50: +1`, `65: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space G65["👷 C 🔨"] space N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N45,N60,N70,N90 stable
    class N40,N65,N50,N80 write
    class G65 note
```

## Frame 14

**65.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +1`, `50: +1`, `65: +2`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space G65["👷 C 🔨"] space N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N45,N60,N70,N90 stable
    class N40,N50,N80 write
    class G65 note
```

## Frame 15

**50.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +1`, `50: +2`, `65: +2`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) G50["👷 C 🔨"] N60(("🔒C 60")) space N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N45,N60,N70,N90 stable
    class N40,N80 write
    class G50 note
```

## Frame 16

**80.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +1`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) G80["👷 C 🔨"] N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N80,N45,N60,N70,N90 stable
    class N40 write
    class G80 note
```

## Frame 17

**40.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N65,N50,N80,N45,N60,N70,N90 stable
    class G40 note
```

## Frame 18

**70.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔓_ 70")) space N90(("🔒C 90"))
    space:5 G70["👷 C 🔨"] space:2

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N70 free
    class N40,N65,N50,N80,N45,N60,N90 stable
    class G70 note
```

## Frame 19

**60.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔒C 90"))
    space:3 G60["👷 C 🔨"] space:4

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N70 free
    class N40,N65,N50,N80,N45,N90 stable
    class G60 note
```

## Frame 20

**65.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔓_ 65")) space:3
    space:2 N50(("🔒C 50")) space G65["👷 C 🔨"] space N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N60,N70 free
    class N40,N50,N80,N45,N90 stable
    class G65 note
```

## Frame 21

**45.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔓_ 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔓_ 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔒C 90"))
    space G45["👷 C 🔨"] space:6

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N45 -.- G45

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N45,N60,N70 free
    class N40,N50,N80,N90 stable
    class G45 note
```

## Frame 22

**90.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔓_ 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔓_ 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔓_ 90"))
    space:7 G90["👷 C 🔨"]

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N45,N60,N70,N90 free
    class N40,N50,N80 stable
    class G90 note
```

## Frame 23

**50.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔓_ 65")) space:3
    space:2 N50(("🔓_ 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔓_ 45")) G50["👷 C 🔨"] N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N45,N60,N70,N90 free
    class N40,N80 stable
    class G50 note
```

## Frame 24

**80.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔓_ 65")) space:3
    space:2 N50(("🔓_ 50")) space:3 N80(("🔓_ 80")) space
    space N45(("🔓_ 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) G80["👷 C 🔨"] N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N80,N45,N60,N70,N90 free
    class N40 stable
    class G80 note
```

## Frame 25

**40.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `50: +2`, `65: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔓_ 40")) space:7
    G40["👷 C 🔨"] space:3 N65(("🔓_ 65")) space:3
    space:2 N50(("🔓_ 50")) space:3 N80(("🔓_ 80")) space
    space N45(("🔓_ 45")) space N60(("🔓_ 60")) space N70(("🔓_ 70")) space N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N65,N50,N80,N45,N60,N70,N90 free
    class G40 note
```

