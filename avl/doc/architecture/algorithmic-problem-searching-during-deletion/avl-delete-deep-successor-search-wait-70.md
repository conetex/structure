# Deep-successor delete: searches waiting at 70

Use the [long-spine baseline](avl-delete-deep-successor-long-spine-baseline.md) unchanged. This schedule starts just after `70.lockedMarkStructureOn()` in [frame 21](avl-delete-deep-successor-long-spine-baseline.md#frame-21). All searches already hold this node reference before the mark, without comparing the key or choosing a child at this node. One thread per original strict descendant in the shown fragment, plus the explicitly identified controls.

This is the first added spine node. Its child edges never change, but the path from it to `55` is lost lower down at `60.left`.

**Search model:** an `S<key>` thread holds its current node object, waits only while that node is red, and then compares its key and follows the current child link. Blue is readable. No restart, edge or liveness validation, `removedLeft` traversal, generation check, or recovery. `⏳` means waiting, `✓` means key equality, `✗` means a null child. A terminal note stays at the last inspected node. Repair does not run in the experiment. This is not a trace of `optimisticSearch()`.

## Initial wait

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🧌 D 🔨<br/>🕵 S55 ⏳<br/>🕵 S57 ⏳<br/>🕵 S60 ⏳<br/>🕵 S62 ⏳<br/>🕵 S65 ⏳<br/>🕵 S67 ⏳<br/>🕵 S75 ⏳"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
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

## After baseline frame 22

After [frame 22](avl-delete-deep-successor-long-spine-baseline.md#frame-22), each search runs until it finishes or meets a red node, before `D` takes the next step. Changes: `S55` ⏳ at `60`; `S57` ⏳ at `60`; `S60` ⏳ at `60`; `S62` ⏳ at `60`; `S65` ✓ at `65`; `S67` ✓ at `67`; `S75` ✓ at `75`.

```mermaid
block-beta
    columns 18

    space:16 N100(("🔒D 100")) N50(("🔒D 50"))
    space:5 N55(("🔒D 55")) space:12
    space:2 N30(("🔓_ 30")) space:10 N80(("🔒D 80")) space:4
    space N20(("🔓_ 20")) space N40(("🔓_ 40")) space:7 N70(("🔒D 70")) space:3 N90(("🔓_ 90")) space:2
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space G70["🧌 D 🔨"] N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space G65["🕵 S65 ✓"] N67(("🔓_ 67")) space G75["🕵 S75 ✓"] space:5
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
    N60 -.- G60
    class G60 note
    N65 -.- G65
    class G65 note
    N67 -.- G67
    class G67 note
    N75 -.- G75
    class G75 note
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
    N10(("🔓_ 10")) space:3 N45(("🔓_ 45")) space:4 N65(("🔒D 65")) space:2 N75(("🔓_ 75")) space N85(("🔓_ 85")) space:3
    space:7 N60(("🔒D 60")) space G65["🕵 S65 ✓"] N67(("🔓_ 67")) space G75["🕵 S75 ✓"] space:5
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
    N75 -.- G75
    class G75 note
```

## Results

| Thread | Path from wait node        | Model result                      | Finish in shown schedule                                              | Other possible wait nodes |
|--------|----------------------------|-----------------------------------|-----------------------------------------------------------------------|---------------------------|
| `S55`  | `70 → 65 → 60 → 57 → null` | ✗ False negative: key still live | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`                      |
| `S57`  | `70 → 65 → 60 → 57`        | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`                      |
| `S60`  | `70 → 65 → 60`             | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`                      |
| `S62`  | `70 → 65 → 60 → 62`        | ✓ Live hit                       | [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28) | `65`                      |
| `S65`  | `70 → 65`                  | ✓ Live hit                       | [frame 22](avl-delete-deep-successor-long-spine-baseline.md#frame-22) | `65`                      |
| `S67`  | `70 → 65 → 67`             | ✓ Live hit                       | [frame 22](avl-delete-deep-successor-long-spine-baseline.md#frame-22) | `65`                      |
| `S75`  | `70 → 75`                  | ✓ Live hit                       | [frame 22](avl-delete-deep-successor-long-spine-baseline.md#frame-22) | None                      |

Other eligible schedules can change which red nodes a search actually waits at, not the result within this fixed baseline and model. The table is checked by allowing a search step or a pause at each baseline boundary. Writes inside the ledger are not exposed as traversable intermediate child links: their changed child owners are red.
