# Left-right double rotation: searches waiting at 65

See the [left-right baseline](avl-double-left-right-rotation.md). This case starts at [frame 12](avl-double-left-right-rotation.md#frame-12), just after `65.lockedMarkStructureOn()`. One `S<key>` thread per strict descendant of `65` in the pre-rotation tree. This covers the original branch below the wait node, including intermediate targets, while excluding a trivial search for the wait node itself. The threads already hold a reference to `65` before it is marked, without reading a child edge from it. They have passed any ancestor that was marked earlier. This is a separate schedule from the other wait-node cases.

**Experiment only:** wait at a red current node, then resume at that same node object and read the current child links. No restart, edge validation, or recovery. Blue does not block a search. `✓` means success; `✗` means the search reached `null`; it is attached to the last node inspected. This is not the behavior claimed for `optimisticSearch()`.

## Initial wait

Thread `C` continues along the baseline. The searches stay at `65` through the topology writes in [frame 13](avl-double-left-right-rotation.md#frame-13). No thread follows a pre-rotation child link out of the wait node.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N80(("🔒C 80")) space:3
    space:2 N50(("🔒C 50")) space:3 N90(("🔒C 90")) space
    space N45(("🔒C 45")) space N65(("🔒C 65")) space:4
    space:2 N60(("🔒C 60")) G65["👷 C 🔨<br/>🕵 S60 ⏳<br/>🕵 S70 ⏳"] N70(("🔒C 70")) space:3

    %% Tree edges
    N40 --- N80
    N80 --- N50
    N80 --- N90
    N50 --- N45
    N50 --- N65
    N65 --- N60
    N65 --- N70

    %% Thread group associations
    N65 -.- G65

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N90,N45,N60,N70 stable
    class N40,N80,N50,N65 write
    class G65 note
```

## After baseline frame 14

One schedule: after [frame 14](avl-double-left-right-rotation.md#frame-14), run each search until it finishes or meets a red node, before `C` advances to [frame 15](avl-double-left-right-rotation.md#frame-15). `S60` ⏳ at `50`; `S70` ⏳ at `80`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space G65["👷 C 🔨"] space N80(("🔒C 80")) space
    space N45(("🔒C 45")) G50["🕵 S60 ⏳"] N60(("🔒C 60")) space N70(("🔒C 70")) G80["🕵 S70 ⏳"] N90(("🔒C 90"))

    %% Tree edges
    N40 --- N65
    N65 --- N50
    N65 --- N80
    N50 --- N45
    N50 --- N60
    N80 --- N70
    N80 --- N90

    %% Thread group associations
    N65 -.- G65
    N50 -.- G50
    N80 -.- G80

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N45,N60,N70,N90 stable
    class N40,N50,N80 write
    class G65,G50,G80 note
```

## After baseline frame 15

One schedule: after [frame 15](avl-double-left-right-rotation.md#frame-15), run each search until it finishes or meets a red node, before `C` advances to [frame 16](avl-double-left-right-rotation.md#frame-16). `S60` ✓ at `60`; `S70` ⏳ at `80`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) G50["👷 C 🔨"] N60(("🔒C 60")) space N70(("🔒C 70")) G80["🕵 S70 ⏳"] N90(("🔒C 90"))
    space:3 G60["🕵 S60 ✓"] space:4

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
    N80 -.- G80
    N60 -.- G60

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N45,N60,N70,N90 stable
    class N40,N80 write
    class G50,G80,G60 note
```

## After baseline frame 16

One schedule: after [frame 16](avl-double-left-right-rotation.md#frame-16), run each search until it finishes or meets a red node, before `C` advances to [frame 17](avl-double-left-right-rotation.md#frame-17). `S60` ✓ at `60`; `S70` ✓ at `70`.

```mermaid
block-beta
    columns 8

    N40(("🔒C 40")) space:7
    space:4 N65(("🔒C 65")) space:3
    space:2 N50(("🔒C 50")) space:3 N80(("🔒C 80")) space
    space N45(("🔒C 45")) space N60(("🔒C 60")) space N70(("🔒C 70")) G80["👷 C 🔨"] N90(("🔒C 90"))
    space:3 G60["🕵 S60 ✓"] space G70["🕵 S70 ✓"] space:2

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
    N60 -.- G60
    N70 -.- G70

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N65,N50,N80,N45,N60,N70,N90 stable
    class N40 write
    class G80,G60,G70 note
```

## Results

| Thread | Path after resuming | Result                             |
|--------|---------------------|------------------------------------|
| `S60`  | `65 → 50 → 60`      | ✓ Success; can wait again at `50` |
| `S70`  | `65 → 80 → 70`      | ✓ Success; can wait again at `80` |

Later scheduling can remove a second wait, but it does not change the result in this double-rotation experiment with no further mutations.
