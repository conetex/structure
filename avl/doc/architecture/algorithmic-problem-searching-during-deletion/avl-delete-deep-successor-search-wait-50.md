# Deep-successor delete: searches waiting at 50

Use the [long-spine baseline](avl-delete-deep-successor-long-spine-baseline.md) unchanged. This schedule starts just after `50.lockedMarkStructureOn()` in [frame 12](avl-delete-deep-successor-long-spine-baseline.md#frame-12). All searches already hold this node reference before the mark, without comparing the key or choosing a child at this node. One thread per original strict descendant in the shown fragment, plus the explicitly identified controls.

The old target object survives in the search threads. After detachment, both children are null. `S50` is an explicit self-match control: equality alone reports found at the detached object, not at a live node. Because the calls overlap, that observation alone does not establish a linearizability violation.

**Search model:** an `S<key>` thread holds its current node object, waits only while that node is red, and then compares its key and follows the current child link. Blue is readable. No restart, edge or liveness validation, `removedLeft` traversal, generation check, or recovery. `⏳` means waiting, `✓` means key equality, `✗` means a null child. A terminal note stays at the last inspected node. Repair does not run in the experiment. This is not a trace of `optimisticSearch()`.

## Initial wait

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) space
    space:5 N50(("🔒D 50")) space:12
    space:2 N30(("🔓_ 30")) space:2 G50["🧌 D 🔨<br/>🕵 S10 ⏳<br/>🕵 S20 ⏳<br/>🕵 S30 ⏳<br/>🕵 S40 ⏳<br/>🕵 S45 ⏳<br/>🕵 S50 ⏳<br/>🕵 S55 ⏳<br/>🕵 S57 ⏳<br/>🕵 S60 ⏳<br/>🕵 S62 ⏳<br/>🕵 S65 ⏳<br/>🕵 S67 ⏳<br/>🕵 S70 ⏳<br/>🕵 S75 ⏳<br/>🕵 S80 ⏳<br/>🕵 S85 ⏳<br/>🕵 S90 ⏳"] space:7 N80(("🔒D 80")) space:4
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

## After baseline frame 25

After [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25), each search runs until it finishes or meets a red node, before `D` takes the next step. Changes: `S10` ✗ at `50`; `S20` ✗ at `50`; `S30` ✗ at `50`; `S40` ✗ at `50`; `S45` ✗ at `50`; `S50` ✓ at `50`; `S55` ✗ at `50`; `S57` ✗ at `50`; `S60` ✗ at `50`; `S62` ✗ at `50`; `S65` ✗ at `50`; `S67` ✗ at `50`; `S70` ✗ at `50`; `S75` ✗ at `50`; `S80` ✗ at `50`; `S85` ✗ at `50`; `S90` ✗ at `50`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:11 G50["🧌 D 🔨<br/>🕵 S10 ✗<br/>🕵 S20 ✗<br/>🕵 S30 ✗<br/>🕵 S40 ✗<br/>🕵 S45 ✗<br/>🕵 S50 ✓<br/>🕵 S55 ✗<br/>🕵 S57 ✗<br/>🕵 S60 ✗<br/>🕵 S62 ✗<br/>🕵 S65 ✗<br/>🕵 S67 ✗<br/>🕵 S70 ✗<br/>🕵 S75 ✗<br/>🕵 S80 ✗<br/>🕵 S85 ✗<br/>🕵 S90 ✗"]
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

## Results

| Thread | Path from wait node | Model result                       | Finish in shown schedule                                              | Other possible wait nodes |
|--------|---------------------|------------------------------------|-----------------------------------------------------------------------|---------------------------|
| `S10`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S20`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S30`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S40`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S45`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S50`  | `50`                | ✓ Detached match (not a live hit) | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S55`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S57`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S60`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S62`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S65`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S67`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S70`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S75`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S80`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S85`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |
| `S90`  | `50 → null`         | ✗ False negative: key still live  | [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25) | None                      |

Other eligible schedules can change which red nodes a search actually waits at, not the result within this fixed baseline and model. The table is checked by allowing a search step or a pause at each baseline boundary. Writes inside the ledger are not exposed as traversable intermediate child links: their changed child owners are red.
