# Left-right double rotation: searches waiting at 80

See the [left-right baseline](avl-double-left-right-rotation.md). This case starts at [frame 10](avl-double-left-right-rotation.md#frame-10), just after `80.lockedMarkStructureOn()`. One `S<key>` thread per strict descendant of `80` in the pre-rotation tree. This covers the original branch below the wait node, including intermediate targets, while excluding a trivial search for the wait node itself. The threads already hold a reference to `80` before it is marked, without reading a child edge from it. They have passed any ancestor that was marked earlier. This is a separate schedule from the other wait-node cases.

**Experiment only:** wait at a red current node, then resume at that same node object and read the current child links. No restart, edge validation, or recovery. Blue does not block a search. `✓` means success; `✗` means the search reached `null`; it is attached to the last node inspected. This is not the behavior claimed for `optimisticSearch()`.

## Initial wait

Thread `C` continues along the baseline. The searches stay at `80` through the topology writes in [frame 13](avl-double-left-right-rotation.md#frame-13). No thread follows a pre-rotation child link out of the wait node.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space G80["👷 C 🔨<br/>🕵 S45 ⏳<br/>🕵 S50 ⏳<br/>🕵 S60 ⏳<br/>🕵 S65 ⏳<br/>🕵 S70 ⏳<br/>🕵 S90 ⏳"] space N90(("🔒C 90")) space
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

## After baseline frame 16

One schedule: after [frame 16](avl-double-left-right-rotation.md#frame-16), run each search until it finishes or meets a red node, before `C` advances to [frame 17](avl-double-left-right-rotation.md#frame-17). `S45` ✗ at `70`; `S50` ✗ at `70`; `S60` ✗ at `70`; `S65` ✗ at `70`; `S70` ✓ at `70`; `S90` ✓ at `90`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) G80["👷 C 🔨"] N90(("🔒C 90"))
    space:5 G70["🕵 S45 ✗<br/>🕵 S50 ✗<br/>🕵 S60 ✗<br/>🕵 S65 ✗<br/>🕵 S70 ✓"] space G90["🕵 S90 ✓"]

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
    N70 -.- G70
    N90 -.- G90

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N80,N45,N60,N70,N90 stable
    class N40 write
    class G80,G70,G90 note
```

## Results

| Thread | Path after resuming | Result                                   |
|--------|---------------------|------------------------------------------|
| `S45`  | `80 → 70 → null`    | ✗ False negative; key still in the tree |
| `S50`  | `80 → 70 → null`    | ✗ False negative; key still in the tree |
| `S60`  | `80 → 70 → null`    | ✗ False negative; key still in the tree |
| `S65`  | `80 → 70 → null`    | ✗ False negative; key still in the tree |
| `S70`  | `80 → 70`           | ✓ Success                               |
| `S90`  | `80 → 90`           | ✓ Success                               |

Later scheduling can remove a second wait, but it does not change the result in this double-rotation experiment with no further mutations.
