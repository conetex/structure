# Single left rotation: Graph and Thread

This is an illustrative execution of the normal single-left repair path, derived from `AvlTree.java` (repair admission
and child locks: lines 717-843; right-heavy path: 870-880 and 1033-1129; writes: 1159-1174 and 1499-1520). No concurrent
interference or retry is assumed. The example is insert-origin repair, so the thread stays `C`. Scope: one repair
iteration, not publication of the inserted node or subsequent repair iterations.

`parent=60`, `current=20`, `left=10`, `right=40`, `rightLeft=30`, `rightRight=45`. Node 47 is the right child of 45 and
is not locked in this iteration. At entry, the child heights of 20 are 1 and 3; the child heights of 40 are 1 and 2, so
the code selects a single left rotation. Assume 20's stored height is still 3 (after the insertion and before its
repair). Both 45 and 40 already have updated heights.

Black: free. Blue: `writeOwnerThread == C`, even `structureVersion`. Red: `writeOwnerThread == C`, odd
`structureVersion`. `+n` is relative to each node's own even starting version. A thread note identifies the target of
the frame's just-completed action, not the entire lock set. Java monitor entry/exit does not change these colors. Solid
edges depict child references in the connected topology snapshots, not independently verified `.parent` fields.

### 00. Before the repair iteration

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔓_ 60"))
    space:3 N20(("🔓_ 20")) space:4
    space N10(("🔓_ 10")) space:3 N40(("🔓_ 40")) space:2
    space:4 N30(("🔓_ 30")) space N45(("🔓_ 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N20,N10,N40,N30,N45,N47 free
```

### 01. 60.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔓_ 20")) space:3 G60["👷 C 🔨"]
    space N10(("🔓_ 10")) space:3 N40(("🔓_ 40")) space:2
    space:4 N30(("🔓_ 30")) space N45(("🔓_ 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N20,N10,N40,N30,N45,N47 free
    class N60 stable
    class G60 note
```

### 02. 20.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔓_ 10")) space G20["👷 C 🔨"] space N40(("🔓_ 40")) space:2
    space:4 N30(("🔓_ 30")) space N45(("🔓_ 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N40,N30,N45,N47 free
    class N60,N20 stable
    class G20 note
```

### 03. 10.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔓_ 40")) space:2
    space G10["👷 C 🔨"] space:2 N30(("🔓_ 30")) space N45(("🔓_ 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N10 -.- G10

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N30,N45,N47 free
    class N60,N20,N10 stable
    class G10 note
```

### 04. 40.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space:4 N30(("🔓_ 30")) G40["👷 C 🔨"] N45(("🔓_ 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N45,N47 free
    class N60,N20,N10,N40 stable
    class G40 note
```

### 05. 30.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) space N45(("🔓_ 45")) space
    space:4 G30["👷 C 🔨"] space:2 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N45,N47 free
    class N60,N20,N10,N40,N30 stable
    class G30 note
```

### 06. 45.lockStructureStable ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +0 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) space N45(("🔒C 45")) space
    space:6 G45["👷 C 🔨"] N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N45 -.- G45

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N60,N20,N10,N40,N30,N45 stable
    class G45 note
```

### 07. 60.lockedMarkStructureOn ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +0 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:3 G60["👷 C 🔨"]
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) space N45(("🔒C 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N20,N10,N40,N30,N45 stable
    class N60 write
    class G60 note
```

### 08. 20.lockedMarkStructureOn ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +1 / +0 / +0 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space G20["👷 C 🔨"] space N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) space N45(("🔒C 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N10,N40,N30,N45 stable
    class N60,N20 write
    class G20 note
```

### 09. 40.lockedMarkStructureOn ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +1 / +0 / +1 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) G40["👷 C 🔨"] N45(("🔒C 45")) space
    space:7 N47(("🔓_ 47"))

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N10,N30,N45 stable
    class N60,N20,N40 write
    class G40 note
```

### Pointer and metadata writes between frames 09 and 10

Colors and lock owners do not change during these writes. These intermediate references are not all valid tree shapes,
so they are recorded explicitly rather than drawn as ordinary tree frames.

| Order | Write                        | Effect immediately after the write                                                                                       |
|-------|------------------------------|--------------------------------------------------------------------------------------------------------------------------|
| 1     | `20.right = 30`              | No child path from 60 to 40; both 20 and 40 reference 30.                                                                |
| 2     | `30.parent = 20`             | The duplicate child reference persists; 30's back pointer now points to 20.                                              |
| 3     | `40.left = 20`               | 40 still is not reachable via child links from 60; it now references 20, which is still `60.left`.                       |
| 4     | `20.parent = 40`             | 20's back pointer now points to 40, but `60.left` still points to 20.                                                    |
| 5     | `60.left = 40`               | Final child topology is in place; 40 still has its old parent field, creating a temporary `20.parent`/`40.parent` cycle. |
| 6     | `40.parent = 60`             | Reciprocal links agree again.                                                                                            |
| 7     | `20.rangeShrinkGeneration++` | Only 20's generation changes.                                                                                            |
| 8     | `20.height = 2`              | Recalculated from 10 and 30.                                                                                             |
| 9     | `40.height = 3`              | Recalculated from 20 and 45; same numeric value as before.                                                               |

### 10. rotateLeftLocked () returns

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +1 / +0 / +1 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space G40["👷 C 🔨"] space N45(("🔒C 45")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N45,N10,N30 stable
    class N60,N40,N20 write
    class G40 note
```

### 11. 40.lockedMarkStructureOff ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +1 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space G40["👷 C 🔨"] space N45(("🔒C 45")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N45,N10,N30 stable
    class N60,N20 write
    class G40 note
```

### 12. 20.lockedMarkStructureOff ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +1 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔒C 45")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨"] N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N20,N45,N10,N30 stable
    class N60 write
    class G20 note
```

### 13. 60.lockedMarkStructureOff ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:3 G60["👷 C 🔨"]
    space N20(("🔒C 20")) space:3 N45(("🔒C 45")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N60,N40,N20,N45,N10,N30 stable
    class G60 note
```

### 14. 45.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔓_ 45")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space:2 G45["👷 C 🔨"] N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N45 -.- G45

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N45,N47 free
    class N60,N40,N20,N10,N30 stable
    class G45 note
```

### 15. 30.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔓_ 45")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space:3 N47(("🔓_ 47")) space
    space:2 G30["👷 C 🔨"] space:5

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N45,N30,N47 free
    class N60,N40,N20,N10 stable
    class G30 note
```

### 16. 40.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔓_ 40")) space:4
    space N20(("🔒C 20")) space G40["👷 C 🔨"] space N45(("🔓_ 45")) space:2
    N10(("🔒C 10")) space N30(("🔓_ 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N45,N30,N47 free
    class N60,N20,N10 stable
    class G40 note
```

### 17. 10.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔓_ 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔓_ 45")) space:2
    N10(("🔓_ 10")) space N30(("🔓_ 30")) space:3 N47(("🔓_ 47")) space
    G10["👷 C 🔨"] space:7

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N10 -.- G10

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N45,N10,N30,N47 free
    class N60,N20 stable
    class G10 note
```

### 18. 20.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔓_ 40")) space:4
    space N20(("🔓_ 20")) space:3 N45(("🔓_ 45")) space:2
    N10(("🔓_ 10")) G20["👷 C 🔨"] N30(("🔓_ 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N40,N20,N45,N10,N30,N47 free
    class N60 stable
    class G20 note
```

### 19. 60.unlockStructure ()

`structureVersion` deltas (60 / 20 / 10 / 40 / 30 / 45 / 47): +2 / +2 / +0 / +2 / +0 / +0 / +0

```mermaid
block-beta
    columns 8

    space:7 N60(("🔓_ 60"))
    space:3 N40(("🔓_ 40")) space:3 G60["👷 C 🔨"]
    space N20(("🔓_ 20")) space:3 N45(("🔓_ 45")) space:2
    N10(("🔓_ 10")) space N30(("🔓_ 30")) space:3 N47(("🔓_ 47")) space

    %% Tree edges
    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    %% Thread group associations
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N40,N20,N45,N10,N30,N47 free
    class G60 note
```

