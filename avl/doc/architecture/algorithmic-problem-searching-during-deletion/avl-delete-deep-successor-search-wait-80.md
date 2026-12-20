# Deep-successor delete: searches waiting at 80

Use the [long-spine baseline](avl-delete-deep-successor-long-spine-baseline.md) unchanged. This schedule starts just after `80.lockedMarkStructureOn()` in [frame 19](avl-delete-deep-successor-long-spine-baseline.md#frame-19). All searches already hold this node reference before the mark, without comparing the key or choosing a child at this node. One thread per original strict descendant in the shown fragment, plus the explicitly identified controls.

This is the right-subtree root. `80.parent` changes while blue; the wait here is on the later metadata-only mark, not the parent write. A search can have reached `80` via the old path before the outer marks, or via `55.right` once that path becomes readable (after this mark has cleared).

**Search model:** an `S<key>` thread holds its current node object, waits only while that node is red, and then compares its key and follows the current child link. Blue is readable. No restart, edge or liveness validation, `removedLeft` traversal, generation check, or recovery. `⏳` means waiting, `✓` means key equality, `✗` means a null child. A terminal note stays at the last inspected node. Repair does not run in the experiment. This is not a trace of `optimisticSearch()`.

## Initial wait

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space G80["🧌 D 🔨<br/>🕵 S55 ⏳<br/>🕵 S57 ⏳<br/>🕵 S60 ⏳<br/>🕵 S62 ⏳<br/>🕵 S65 ⏳<br/>🕵 S67 ⏳<br/>🕵 S70 ⏳<br/>🕵 S75 ⏳<br/>🕵 S85 ⏳<br/>🕵 S90 ⏳"] space N90(("🔓_ 90")) space:2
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

## After baseline frame 20

After [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20), each search runs until it finishes or meets a red node, before `D` takes the next step. Changes: `S55` ⏳ at `60`; `S57` ⏳ at `60`; `S60` ⏳ at `60`; `S62` ⏳ at `60`; `S65` ✓ at `65`; `S67` ✓ at `67`; `S70` ✓ at `70`; `S75` ✓ at `75`; `S85` ✓ at `85`; `S90` ✓ at `90`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space G80["🧌 D 🔨"] space N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🕵 S70 ✓"] N75(("🔓_ 75")) space N85(("🔓_ 85")) G90["🕵 S90 ✓"] space:2
    space:7 N60(("🔒D 60")) space G65["🕵 S65 ✓"] N67(("🔓_ 67")) space G75["🕵 S75 ✓"] space G85["🕵 S85 ✓"] space:3
    space:6 N57(("🔓_ 57")) G60["🕵 S55 ⏳<br/>🕵 S57 ⏳<br/>🕵 S60 ⏳<br/>🕵 S62 ⏳"] N62(("🔓_ 62")) space G67["🕵 S67 ✓"] space:7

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
    N60 -.- G60
    class G60 note
    N65 -.- G65
    class G65 note
    N67 -.- G67
    class G67 note
    N70 -.- G70
    class G70 note
    N75 -.- G75
    class G75 note
    N85 -.- G85
    class G85 note
    N90 -.- G90
    class G90 note
```

## After baseline frame 28

After [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28), each search runs until it finishes or meets a red node, before `D` takes the next step. Changes: `S55` ✗ at `57`; `S57` ✓ at `57`; `S60` ✓ at `60`; `S62` ✓ at `62`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🕵 S70 ✓"] N75(("🔓_ 75")) space N85(("🔓_ 85")) G90["🕵 S90 ✓"] space:2
    space:7 N60(("🔒D 60")) space G65["🕵 S65 ✓"] N67(("🔓_ 67")) space G75["🕵 S75 ✓"] space G85["🕵 S85 ✓"] space:3
    space:6 N57(("🔓_ 57")) G60["🧌 D 🔨<br/>🕵 S60 ✓"] N62(("🔓_ 62")) space G67["🕵 S67 ✓"] space:7
    space:6 G57["🕵 S55 ✗<br/>🕵 S57 ✓"] space G62["🕵 S62 ✓"] space:9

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
    N57 -.- G57
    class G57 note
    N62 -.- G62
    class G62 note
    N65 -.- G65
    class G65 note
    N67 -.- G67
    class G67 note
    N70 -.- G70
    class G70 note
    N75 -.- G75
    class G75 note
    N85 -.- G85
    class G85 note
    N90 -.- G90
    class G90 note
```

## Results

| Thread | Path from wait node             | Model result                      | Finish in shown schedule                                              | Other possible wait nodes |
|--------|---------------------------------|-----------------------------------|-----------------------------------------------------------------------|---------------------------|
| `S55`  | `80 → 70 → 65 → 60 → 57 → null` | ✗ False negative: key still live | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`, `70`                |
| `S57`  | `80 → 70 → 65 → 60 → 57`        | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`, `70`                |
| `S60`  | `80 → 70 → 65 → 60`             | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`, `70`                |
| `S62`  | `80 → 70 → 65 → 60 → 62`        | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`, `70`                |
| `S65`  | `80 → 70 → 65`                  | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | `65`, `70`                |
| `S67`  | `80 → 70 → 65 → 67`             | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | `65`, `70`                |
| `S70`  | `80 → 70`                       | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | `70`                      |
| `S75`  | `80 → 70 → 75`                  | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | `70`                      |
| `S85`  | `80 → 90 → 85`                  | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | None                      |
| `S90`  | `80 → 90`                       | ✓ Live hit                       | [frame 20](avl-delete-deep-successor-long-spine-baseline.md#frame-20) | None                      |

Other eligible schedules can change which red nodes a search actually waits at, not the result within this fixed baseline and model. The table is checked by allowing a search step or a pause at each baseline boundary. Writes inside the ledger are not exposed as traversable intermediate child links: their changed child owners are red.
