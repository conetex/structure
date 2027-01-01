# Delayed Sequential Extraction-Spine Invalidation: Delete + Delete

Illustrative source-informed concurrency storyboard, not a captured execution trace. The shown BST slice omits some AVL
nodes and the detached target after transplantation.

**Efficiency point:** The path 80 → 65 → 60 is stabilized, but the disjoint branch 80 → 90 → 95 remains available for
local work. A writer needing lock 80, or repair that reaches 80, may still wait.

Black = free, blue = stable-owned, red = structure-marked. Thread notes have transparent backgrounds.

## Frame 1: Initial search

D begins delete (50). T starts delete (60). U starts delete (95) on the unaffected right branch.

```mermaid
block-beta
    columns 9

    space N50(("🔓_ 50")) space:7
    N30(("🔓_ 30")) G50["🥷 D ⚙️"] space:3 N80(("🔓_ 80")) space:3
    space:3 N65(("🔓_ 65")) space G80["🥷 T 🔍"] space N90(("🔓_ 90")) space
    space:2 N60(("🔓_ 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:3 N62(("🔓_ 62")) space:4 G95["🥷 U ⚙️"]

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95
    N60 --- N62

    %% Thread group associations
    N50 -.- G50
    N80 -.- G80
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N50,N30,N80,N65,N90,N60,N70,N85,N95,N62 free
    class G50,G80,G95 note
```

## Frame 2: Stable path ownership

D owns the straight extraction spine, not the right subtree rooted at 90. An independent leaf deletion below 90 can
commit with local locks; subsequent repair may contend.

```mermaid
block-beta
    columns 9

    space N50(("🔒D 50")) space:7
    N30(("🔓_ 30")) space:4 N80(("🔒D 80")) space:3
    space:3 N65(("🔒D 65")) space G80["🥷 T 🔍"] space N90(("🔓_ 90")) space
    space:2 N60(("🔒D 60")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:2 G60["🥷 D ⚙️"] N62(("🔓_ 62")) space:4 G95["🥷 U ⚙️"]

    %% Tree edges
    N50 --- N30
    N50 --- N80
    N80 --- N65
    N80 --- N90
    N65 --- N60
    N65 --- N70
    N90 --- N85
    N90 --- N95
    N60 --- N62

    %% Thread group associations
    N80 -.- G80
    N60 -.- G60
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N70,N85,N95,N62 free
    class N50,N80,N65,N60 stable
    class G80,G60,G95 note
```

## Frame 3: Transplant committed

60 replaces 50; 62 replaces 60 under 65. The critical marked set also includes omitted sentinel G and detached target X.
U remains in the unaffected right branch.

```mermaid
block-beta
    columns 9

    space N60(("🔒D 60")) space:7
    N30(("🔓_ 30")) space:4 N80(("🔒D 80")) space:3
    space:3 N65(("🔒D 65")) space:3 N90(("🔓_ 90")) space
    space:2 N62(("🔓_ 62")) G65["🥷 D ⚙️<br/>🥷 T ⏳"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:8 G95["🥷 U ⚙️"]

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N80 --- N65
    N80 --- N90
    N65 --- N62
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N65 -.- G65
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N62,N70,N85,N95 free
    class N80 stable
    class N60,N65 write
    class G65,G95 note
```

## Frame 4: Sequential RSG invalidation

D briefly marks 80, increments its RSG and unmarks it. Critical markings remain until all intermediate nodes have been
invalidated.

```mermaid
block-beta
    columns 9

    space N60(("🔒D 60")) space:7
    N30(("🔓_ 30")) space:4 N80(("🔒D 80")) space:3
    space:3 N65(("🔒D 65")) space G80["🥷 D ⚙️"] space N90(("🔓_ 90")) space
    space:2 N62(("🔓_ 62")) G65["🥷 T ⏳"] N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:8 G95["🥷 U ⚙️"]

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N80 --- N65
    N80 --- N90
    N65 --- N62
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N80 -.- G80
    N65 -.- G65
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N30,N90,N62,N70,N85,N95 free
    class N60,N80,N65 write
    class G80,G65,G95 note
```

## Frame 5: Release and recovery

D releases critical marks and stable ownership. T revalidates; U was not blocked merely by path ownership.

```mermaid
block-beta
    columns 9

    space N60(("🔓_ 60")) space:7
    N30(("🔓_ 30")) G60["🥷 T ⚙️"] space:3 N80(("🔓_ 80")) space:3
    space:3 N65(("🔓_ 65")) space:3 N90(("🔓_ 90")) space
    space:2 N62(("🔓_ 62")) space N70(("🔓_ 70")) space N85(("🔓_ 85")) space N95(("🔓_ 95"))
    space:8 G95["🥷 U ⚙️"]

    %% Tree edges
    N60 --- N30
    N60 --- N80
    N80 --- N65
    N80 --- N90
    N65 --- N62
    N65 --- N70
    N90 --- N85
    N90 --- N95

    %% Thread group associations
    N60 -.- G60
    N95 -.- G95

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N60,N30,N80,N65,N90,N62,N70,N85,N95 free
    class G60,G95 note
```

## Outcome

T must revalidate and locate the promoted 60 before deleting it; later repair topology is not invented.

**Note:** Frames summarize selected lock transitions, not every atomic acquisition or marking event.
