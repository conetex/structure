# Single right rotation: baseline

One successful local repair iteration inferred from `AvlTree.java`. `C` denotes insert-origin repair. No contention or
retries are assumed. Ancestors and unrelated branches are omitted. Node keys mirror the single-left example
(`k → 100 - k`), but the lock and write order follows the actual right-rotation path.

**Code anchors:** `repairLocalIterationWithParentMonitor`, `repairLocalIterationWithParentAndCurrentMonitors`,
`lockChildrenAndRebalance`, `rebalanceLeftHeavyLocked`, `rebalanceLeftHeavyLockedImpl1`, `rotateRightLocked`, and
`replaceChildLocked`.

`parent=40`, `current=80`, `left=60`, `right=90`, `leftLeft=55`, `leftRight=70`. Node `53` is `55.left` and is not
locked in this iteration. The child heights at `80` are 3 and 1; the child heights at `60` are 2 and 1. The heavy child
is balanced and its left subtree is taller, so this takes the single-right path. Assume `80.height` is still 3 before
repair; the other subtree heights used for the decision are current. No write to `40.height` is claimed.

Black: free. Blue: `C` holds the structure lock and the version is even. Red: `C` holds the structure lock and the
version is odd. Version deltas are relative to each node's starting even value; monitor state is not encoded. A `C` note
points to the event target, not the whole lock set. The final row, when present, puts notes below the deepest leaves.
Solid edges show child references only.

| Node | `.parent` before → after            | `lockedMarkStructureOn()`? | Search wait case?                         |
|------|-------------------------------------|----------------------------|-------------------------------------------|
| `40` | outside fragment → outside fragment | Yes                        | No, parent unchanged                      |
| `53` | 55 → 55                             | No                         | No                                        |
| `55` | 60 → 60                             | No                         | No                                        |
| `60` | 80 → 40                             | Yes                        | [Yes](avl-single-right-search-wait-60.md) |
| `70` | 60 → 80                             | No                         | No, never marked                          |
| `80` | 40 → 60                             | Yes                        | [Yes](avl-single-right-search-wait-80.md) |
| `90` | 80 → 80                             | No                         | No                                        |

## Frame 00

**Before local repair acquires locks**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔓_ 40")) space:7
    space:4 N80(("🔓_ 80")) space:3
    space:2 N60(("🔓_ 60")) space:3 N90(("🔓_ 90")) space
    space N55(("🔓_ 55")) space N70(("🔓_ 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N80,N60,N90,N55,N70,N53 free
```

## Frame 01

**40.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N80(("🔓_ 80")) space:3
    space:2 N60(("🔓_ 60")) space:3 N90(("🔓_ 90")) space
    space N55(("🔓_ 55")) space N70(("🔓_ 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N80,N60,N90,N55,N70,N53 free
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
    space:2 N60(("🔓_ 60")) space G80["👷 C 🔨"] space N90(("🔓_ 90")) space
    space N55(("🔓_ 55")) space N70(("🔓_ 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N90,N55,N70,N53 free
    class N40,N80 stable
    class G80 note
```

## Frame 03

**60.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔓_ 90")) space
    space N55(("🔓_ 55")) G60["👷 C 🔨"] N70(("🔓_ 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N90,N55,N70,N53 free
    class N40,N80,N60 stable
    class G60 note
```

## Frame 04

**90.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔒C 90")) space
    space N55(("🔓_ 55")) space N70(("🔓_ 70")) space:2 G90["👷 C 🔨"] space
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N70,N53 free
    class N40,N80,N60,N90 stable
    class G90 note
```

## Frame 05

**55.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔒C 90")) space
    space N55(("🔒C 55")) space N70(("🔓_ 70")) space:4
    N53(("🔓_ 53")) G55["👷 C 🔨"] space:6

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N70,N53 free
    class N40,N80,N60,N90,N55 stable
    class G55 note
```

## Frame 06

**70.lockStructureStable ()**

Version deltas (nonzero only): none.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔒C 90")) space
    space N55(("🔒C 55")) space N70(("🔒C 70")) space:4
    N53(("🔓_ 53")) space:2 G70["👷 C 🔨"] space:4

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N40,N80,N60,N90,N55,N70 stable
    class G70 note
```

## Frame 07

**40.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔒C 90")) space
    space N55(("🔒C 55")) space N70(("🔒C 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N80,N60,N90,N55,N70 stable
    class N40 write
    class G40 note
```

## Frame 08

**80.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space G80["👷 C 🔨"] space N90(("🔒C 90")) space
    space N55(("🔒C 55")) space N70(("🔒C 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N60,N90,N55,N70 stable
    class N40,N80 write
    class G80 note
```

## Frame 09

**60.lockedMarkStructureOn ()**

Version deltas (nonzero only): `40: +1`, `60: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N60(("🔒C 60")) space:3 N90(("🔒C 90")) space
    space N55(("🔒C 55")) G60["👷 C 🔨"] N70(("🔒C 70")) space:4
    N53(("🔓_ 53")) space:7

    %% Tree edges
    N40 --- N80
    N80 --- N60
    N80 --- N90
    N60 --- N55
    N60 --- N70
    N55 --- N53

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N90,N55,N70 stable
    class N40,N80,N60 write
    class G60 note
```

## Ordered writes between frames 09 and 10

All three marked nodes stay red throughout this ledger. Intermediate child references need not form a tree, so they are
recorded as writes instead of rendered as valid tree snapshots. Transfer root `70` stays blue when its `.parent`
changes. `replaceChildLocked` expands into the write to the attachment edge followed by the promoted node parent write.

| Step | Write                        |
|------|------------------------------|
| 1    | `80.left = 70`               |
| 2    | `70.parent = 80`             |
| 3    | `60.right = 80`              |
| 4    | `80.parent = 60`             |
| 5    | `40.right = 60`              |
| 6    | `60.parent = 40`             |
| 7    | `80.rangeShrinkGeneration++` |
| 8    | `80.height = 2`              |
| 9    | `60.height = 3`              |

## Frame 10

**rotateRightLocked () returned**

Version deltas (nonzero only): `40: +1`, `60: +1`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔒C 55")) space G60["👷 C 🔨"] space N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N55,N70,N90 stable
    class N40,N60,N80 write
    class G60 note
```

## Frame 11

**60.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +1`, `60: +2`, `80: +1`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔒C 55")) space G60["👷 C 🔨"] space N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N60,N55,N70,N90 stable
    class N40,N80 write
    class G60 note
```

## Frame 12

**80.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +1`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔒C 55")) space:3 N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔒C 70")) G80["👷 C 🔨"] N90(("🔒C 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N60,N55,N80,N70,N90 stable
    class N40 write
    class G80 note
```

## Frame 13

**40.lockedMarkStructureOff ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    G40["👷 C 🔨"] space:3 N60(("🔒C 60")) space:3
    space:2 N55(("🔒C 55")) space:3 N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔒C 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53 free
    class N40,N60,N55,N80,N70,N90 stable
    class G40 note
```

## Frame 14

**70.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔒C 55")) space:3 N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔓_ 70")) space N90(("🔒C 90"))
    space:5 G70["👷 C 🔨"] space:2

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N53,N70 free
    class N40,N60,N55,N80,N90 stable
    class G70 note
```

## Frame 15

**55.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔓_ 55")) space:3 N80(("🔒C 80")) space
    space N53(("🔓_ 53")) G55["👷 C 🔨"] space:2 N70(("🔓_ 70")) space N90(("🔒C 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N55 -.- G55

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N53,N70 free
    class N40,N60,N80,N90 stable
    class G55 note
```

## Frame 16

**90.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔒C 60")) space:3
    space:2 N55(("🔓_ 55")) space:3 N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔓_ 70")) space N90(("🔓_ 90"))
    space:7 G90["👷 C 🔨"]

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N55,N53,N70,N90 free
    class N40,N60,N80 stable
    class G90 note
```

## Frame 17

**60.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔓_ 60")) space:3
    space:2 N55(("🔓_ 55")) space G60["👷 C 🔨"] space N80(("🔒C 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔓_ 70")) space N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N55,N53,N70,N90 free
    class N40,N80 stable
    class G60 note
```

## Frame 18

**80.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N60(("🔓_ 60")) space:3
    space:2 N55(("🔓_ 55")) space:3 N80(("🔓_ 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔓_ 70")) G80["👷 C 🔨"] N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N55,N80,N53,N70,N90 free
    class N40 stable
    class G80 note
```

## Frame 19

**40.unlockStructure ()**

Version deltas (nonzero only): `40: +2`, `60: +2`, `80: +2`.

```mermaid
block-beta
    columns 8

    N40(("🔓_ 40")) space:7
    G40["👷 C 🔨"] space:3 N60(("🔓_ 60")) space:3
    space:2 N55(("🔓_ 55")) space:3 N80(("🔓_ 80")) space
    space N53(("🔓_ 53")) space:3 N70(("🔓_ 70")) space N90(("🔓_ 90"))

    %% Tree edges
    N40 --- N60
    N60 --- N55
    N60 --- N80
    N55 --- N53
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N60,N55,N80,N53,N70,N90 free
    class G40 note
```

