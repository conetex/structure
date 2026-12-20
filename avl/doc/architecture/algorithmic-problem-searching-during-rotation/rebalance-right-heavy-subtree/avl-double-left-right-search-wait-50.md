# Left-right double rotation: searches waiting at 50

See the [left-right baseline](avl-double-left-right-rotation.md). This case starts at [frame 11](avl-double-left-right-rotation.md#frame-11), just after `50.lockedMarkStructureOn()`. One `S<key>` thread per strict descendant of `50` in the pre-rotation tree. This covers the original branch below the wait node, including intermediate targets, while excluding a trivial search for the wait node itself. The threads already hold a reference to `50` before it is marked, without reading a child edge from it. They have passed any ancestor that was marked earlier. This is a separate schedule from the other wait-node cases.

**Experiment only:** wait at a red current node, then resume at that same node object and read the current child links. No restart, edge validation, or recovery. Blue does not block a search. `✓` means success; `✗` means the search reached `null`; it is attached to the last node inspected. This is not the behavior claimed for `optimisticSearch()`.

## Initial wait

Thread `C` continues along the baseline. The searches stay at `50` through the topology writes in [frame 13](avl-double-left-right-rotation.md#frame-13). No thread follows a pre-rotation child link out of the wait node.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) G50["👷 C 🔨<br/>🕵 S45 ⏳<br/>🕵 S60 ⏳<br/>🕵 S65 ⏳<br/>🕵 S70 ⏳"] N65(("🔒C 65")) space:4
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

## After baseline frame 15

One schedule: after [frame 15](avl-double-left-right-rotation.md#frame-15), run each search until it finishes or meets a red node, before `C` advances to [frame 16](avl-double-left-right-rotation.md#frame-16). `S45` ✓ at `45`; `S60` ✓ at `60`; `S65` ✗ at `60`; `S70` ✗ at `60`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) G50["👷 C 🔨"] N60(("🔒C 60")) space N70(("🔒C 70")) space N90(("🔒C 90"))
    space G45["🕵 S45 ✓"] space G60["🕵 S60 ✓<br/>🕵 S65 ✗<br/>🕵 S70 ✗"] space:4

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
    N45 -.- G45
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N45,N60,N70,N90 stable
    class N40,N80 write
    class G50,G45,G60 note
```

## Results

| Thread | Path after resuming | Result                                   |
|--------|---------------------|------------------------------------------|
| `S45`  | `50 → 45`           | ✓ Success                               |
| `S60`  | `50 → 60`           | ✓ Success                               |
| `S65`  | `50 → 60 → null`    | ✗ False negative; key still in the tree |
| `S70`  | `50 → 60 → null`    | ✗ False negative; key still in the tree |

Later scheduling can remove a second wait, but it does not change the result in this double-rotation experiment with no further mutations.
