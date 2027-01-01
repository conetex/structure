# Right-left double rotation: baseline

One successful local repair iteration, inferred from `AvlTree.java`. `C` denotes insert-origin repair; the incoming
height snapshot is illustrative, not a claim that a lone insert into a quiescent tree produced it. No contention or
retries are assumed. Ancestors and unrelated branches are omitted. The implementation calls **one**
`rotateRightLeftLocked()` with all four marks held, not two separately exposed single rotations.

**Code anchors:** `repairLocalIterationWithParentMonitor`, `repairLocalIterationWithParentAndCurrentMonitors`,
`lockChildrenAndRebalance`, `rebalanceRightHeavyLocked`, `rebalanceRightHeavyLockedImp1`,
`rebalanceRightHeavyLockedImp2`, `rotateRightLeftLocked()`, and `replaceChildLocked`.

`parent=60`, `current=20`, heavy child `50`, inner grandchild/pivot `35`. The outer child of `current` is `10`, the
outer child of the heavy child is `55`, and the transfer roots are `30` and `40`. At rotation selection, the heavy and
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
| `10` | 20 → 20                             | No                         | No                                             |
| `20` | 60 → 35                             | Yes                        | [Yes](avl-double-right-left-search-wait-20.md) |
| `30` | 35 → 20                             | No                         | No, never marked                               |
| `35` | 50 → 60                             | Yes                        | [Yes](avl-double-right-left-search-wait-35.md) |
| `40` | 35 → 50                             | No                         | No, never marked                               |
| `50` | 20 → 35                             | Yes                        | [Yes](avl-double-right-left-search-wait-50.md) |
| `55` | 50 → 50                             | No                         | No                                             |
| `60` | outside fragment → outside fragment | Yes                        | No, parent unchanged                           |

## Frame 00

**Before local repair acquires locks**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔓_ 60"))
    space:3 N20(("🔓_ 20")) space:4
    space N10(("🔓_ 10")) space:3 N50(("🔓_ 50")) space:2
    space:4 N35(("🔓_ 35")) space N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N20,N10,N50,N35,N55,N30,N40 free
```

## Frame 01

**60.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔓_ 20")) space:3 G60["👷 C 🔨"]
    space N10(("🔓_ 10")) space:3 N50(("🔓_ 50")) space:2
    space:4 N35(("🔓_ 35")) space N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N10,N50,N35,N55,N30,N40 free
    class N60 stable
    class G60 note
```

## Frame 02

**20.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔓_ 10")) space G20["👷 C 🔨"] space N50(("🔓_ 50")) space:2
    space:4 N35(("🔓_ 35")) space N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N50,N35,N55,N30,N40 free
    class N60,N20 stable
    class G20 note
```

## Frame 03

**10.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔓_ 50")) space:2
    space G10["👷 C 🔨"] space:2 N35(("🔓_ 35")) space N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N10 -.- G10

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N35,N55,N30,N40 free
    class N60,N20,N10 stable
    class G10 note
```

## Frame 04

**50.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔓_ 35")) G50["👷 C 🔨"] N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N55,N30,N40 free
    class N60,N20,N10,N50 stable
    class G50 note
```

## Frame 05

**35.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔓_ 55")) space
    space:3 N30(("🔓_ 30")) G35["👷 C 🔨"] N40(("🔓_ 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N30,N40 free
    class N60,N20,N10,N50,N35 stable
    class G35 note
```

## Frame 06

**55.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔓_ 30")) space N40(("🔓_ 40")) G55["👷 C 🔨"] space

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N40 free
    class N60,N20,N10,N50,N35,N55 stable
    class G55 note
```

## Frame 07

**30.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔓_ 40")) space:2
    space:3 G30["👷 C 🔨"] space:4

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40 free
    class N60,N20,N10,N50,N35,N55,N30 stable
    class G30 note
```

## Frame 08

**40.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔒C 40")) space:2
    space:5 G40["👷 C 🔨"] space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N20,N10,N50,N35,N55,N30,N40 stable
    class G40 note
```

## Frame 09

**60.lockedMarkStructureOn ()**

Version deltas (nonzero only): `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:3 G60["👷 C 🔨"]
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N10,N50,N35,N55,N30,N40 stable
    class N60 write
    class G60 note
```

## Frame 10

**20.lockedMarkStructureOn ()**

Version deltas (nonzero only): `20: +1`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space G20["👷 C 🔨"] space N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N50,N35,N55,N30,N40 stable
    class N60,N20 write
    class G20 note
```

## Frame 11

**50.lockedMarkStructureOn ()**

Version deltas (nonzero only): `20: +1`, `50: +1`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) G50["👷 C 🔨"] N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N35,N55,N30,N40 stable
    class N60,N20,N50 write
    class G50 note
```

## Frame 12

**35.lockedMarkStructureOn ()**

Version deltas (nonzero only): `20: +1`, `35: +1`, `50: +1`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) G35["👷 C 🔨"] N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N55,N30,N40 stable
    class N60,N20,N50,N35 write
    class G35 note
```

## Ordered writes between frames 12 and 13

All four nodes stay red throughout this ledger. Intermediate child references need not form a tree, so they are recorded
as writes instead of rendered as valid tree snapshots. Both transfer roots stay blue even when their `.parent` changes.
`replaceChildLocked` expands into the write to the attachment edge followed by the pivot parent write.

| Step | Write                        |
|------|------------------------------|
| 1    | `20.right = 30`              |
| 2    | `30.parent = 20`             |
| 3    | `50.left = 40`               |
| 4    | `40.parent = 50`             |
| 5    | `35.left = 20`               |
| 6    | `20.parent = 35`             |
| 7    | `35.right = 50`              |
| 8    | `50.parent = 35`             |
| 9    | `50.rangeShrinkGeneration++` |
| 10   | `60.left = 35`               |
| 11   | `35.parent = 60`             |
| 12   | `20.rangeShrinkGeneration++` |
| 13   | `20.height = 2`              |
| 14   | `50.height = 2`              |
| 15   | `35.height = 3`              |

## Frame 13

**rotateRightLeftLocked () returned**

Version deltas (nonzero only): `20: +1`, `35: +1`, `50: +1`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space G35["👷 C 🔨"] space N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N30,N40,N55 stable
    class N60,N35,N20,N50 write
    class G35 note
```

## Frame 14

**35.lockedMarkStructureOff ()**

Version deltas (nonzero only): `20: +1`, `35: +2`, `50: +1`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space G35["👷 C 🔨"] space N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N10,N30,N40,N55 stable
    class N60,N20,N50 write
    class G35 note
```

## Frame 15

**50.lockedMarkStructureOff ()**

Version deltas (nonzero only): `20: +1`, `35: +2`, `50: +2`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space N40(("🔒C 40")) G50["👷 C 🔨"] N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N50,N10,N30,N40,N55 stable
    class N60,N20 write
    class G50 note
```

## Frame 16

**20.lockedMarkStructureOff ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +1`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨"] N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N20,N50,N10,N30,N40,N55 stable
    class N60 write
    class G20 note
```

## Frame 17

**60.lockedMarkStructureOff ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:3 G60["👷 C 🔨"]
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N35,N20,N50,N10,N30,N40,N55 stable
    class G60 note
```

## Frame 18

**40.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space N40(("🔓_ 40")) space N55(("🔒C 55")) space
    space:4 G40["👷 C 🔨"] space:3

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40 free
    class N60,N35,N20,N50,N10,N30,N55 stable
    class G40 note
```

## Frame 19

**30.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔒C 55")) space
    space:2 G30["👷 C 🔨"] space:5

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N40 free
    class N60,N35,N20,N50,N10,N55 stable
    class G30 note
```

## Frame 20

**55.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔓_ 55")) space
    space:6 G55["👷 C 🔨"] space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N40,N55 free
    class N60,N35,N20,N50,N10 stable
    class G55 note
```

## Frame 21

**35.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔓_ 35")) space:4
    space N20(("🔒C 20")) space G35["👷 C 🔨"] space N50(("🔒C 50")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔓_ 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N30,N40,N55 free
    class N60,N20,N50,N10 stable
    class G35 note
```

## Frame 22

**50.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔓_ 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔓_ 50")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) G50["👷 C 🔨"] N55(("🔓_ 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N50,N30,N40,N55 free
    class N60,N20,N10 stable
    class G50 note
```

## Frame 23

**10.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔓_ 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔓_ 50")) space:2
    N10(("🔓_ 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔓_ 55")) space
    G10["👷 C 🔨"] space:7

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N10 -.- G10

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N50,N10,N30,N40,N55 free
    class N60,N20 stable
    class G10 note
```

## Frame 24

**20.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔓_ 35")) space:4
    space N20(("🔓_ 20")) space:3 N50(("🔓_ 50")) space:2
    N10(("🔓_ 10")) G20["👷 C 🔨"] N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔓_ 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N20,N50,N10,N30,N40,N55 free
    class N60 stable
    class G20 note
```

## Frame 25

**60.unlockStructure ()**

Version deltas (nonzero only): `20: +2`, `35: +2`, `50: +2`, `60: +2`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔓_ 60"))
    space:3 N35(("🔓_ 35")) space:3 G60["👷 C 🔨"]
    space N20(("🔓_ 20")) space:3 N50(("🔓_ 50")) space:2
    N10(("🔓_ 10")) space N30(("🔓_ 30")) space N40(("🔓_ 40")) space N55(("🔓_ 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N35,N20,N50,N10,N30,N40,N55 free
    class G60 note
```

