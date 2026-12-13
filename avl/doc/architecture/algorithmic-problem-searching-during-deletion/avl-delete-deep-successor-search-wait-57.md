# Deep-successor delete: searches waiting at 57

Use the [long-spine baseline](avl-delete-deep-successor-long-spine-baseline.md) unchanged. This schedule starts just after `57.lockedMarkStructureOn()` in [frame 14](avl-delete-deep-successor-long-spine-baseline.md#frame-14). All searches already hold this node reference before the mark, without comparing the key or choosing a child at this node. One thread per original strict descendant in the shown fragment, plus the explicitly identified controls.

`57` is a leaf, so there are no strict-descendant targets. `S57` is an explicit self-match control. It could reach `57` along the old `55.right` before `55` was marked, then pause before comparing the key. Its own mark clears before the transplant.

**Search model:** an `S<key>` thread holds its current node object, waits only while that node is red, and then compares its key and follows the current child link. Blue is readable. No restart, edge or liveness validation, `removedLeft` traversal, generation check, or recovery. `⏳` means waiting, `✓` means key equality, `✗` means a null child. A terminal note stays at the last inspected node. Repair does not run in the experiment. This is not a trace of `optimisticSearch()`.

## Initial wait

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
    space:7 G57["🧌 D 🔨<br/>🕵 S57 ⏳"] space:10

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

## After baseline frame 16

After [frame 16](avl-delete-deep-successor-long-spine-baseline.md#frame-16), each search runs until it finishes or meets a red node, before `D` takes the next step. Changes: `S57` ✓ at `57`.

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
    space:6 G57["🧌 D 🔨<br/>🕵 S57 ✓"] space:11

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

## Results

| Thread | Path from wait node | Model result | Finish in shown schedule                                              | Other possible wait nodes |
|--------|---------------------|--------------|-----------------------------------------------------------------------|---------------------------|
| `S57`  | `57`                | ✓ Live hit  | [frame 16](avl-delete-deep-successor-long-spine-baseline.md#frame-16) | None                      |

Other eligible schedules can change which red nodes a search actually waits at, not the result within this fixed baseline and model. The table is checked by allowing a search step or a pause at each baseline boundary. Writes inside the ledger are not exposed as traversable intermediate child links: their changed child owners are red.
