# Right-left double rotation: searches waiting at 35

See the [right-left baseline](avl-double-right-left-rotation.md). This case starts at [frame 12](avl-double-right-left-rotation.md#frame-12), just after `35.lockedMarkStructureOn()`. One `S<key>` thread per strict descendant of `35` in the pre-rotation tree. This covers the original branch below the wait node, including intermediate targets, while excluding a trivial search for the wait node itself. The threads already hold a reference to `35` before it is marked, without reading a child edge from it. They have passed any ancestor that was marked earlier. This is a separate schedule from the other wait-node cases.

**Experiment only:** wait at a red current node, then resume at that same node object and read the current child links. No restart, edge validation, or recovery. Blue does not block a search. `✓` means success; `✗` means the search reached `null`; it is attached to the last node inspected. This is not the behavior claimed for `optimisticSearch()`.

## Initial wait

Thread `C` continues along the baseline. The searches stay at `35` through the topology writes in [frame 13](avl-double-right-left-rotation.md#frame-13). No thread follows a pre-rotation child link out of the wait node.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) G35["👷 C 🔨<br/>🕵 S30 ⏳<br/>🕵 S40 ⏳"] N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N35 -.- G35

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N55,N30,N40 stable
    class N60,N20,N50,N35 write
    class G35 note
```

## After baseline frame 14

One schedule: after [frame 14](avl-double-right-left-rotation.md#frame-14), run each search until it finishes or meets a red node, before `C` advances to [frame 15](avl-double-right-left-rotation.md#frame-15). `S30` ⏳ at `20`; `S40` ⏳ at `50`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space G35["👷 C 🔨"] space N50(("🔒C 50")) space:2
    N10(("🔒C 10")) G20["🕵 S30 ⏳"] N30(("🔒C 30")) space N40(("🔒C 40")) G50["🕵 S40 ⏳"] N55(("🔒C 55")) space

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N35 -.- G35
    N20 -.- G20
    N50 -.- G50

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N10,N30,N40,N55 stable
    class N60,N20,N50 write
    class G35,G20,G50 note
```

## After baseline frame 15

One schedule: after [frame 15](avl-double-right-left-rotation.md#frame-15), run each search until it finishes or meets a red node, before `C` advances to [frame 16](avl-double-right-left-rotation.md#frame-16). `S30` ⏳ at `20`; `S40` ✓ at `40`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) G20["🕵 S30 ⏳"] N30(("🔒C 30")) space N40(("🔒C 40")) G50["👷 C 🔨"] N55(("🔒C 55")) space
    space:4 G40["🕵 S40 ✓"] space:3

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N20 -.- G20
    N50 -.- G50
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N50,N10,N30,N40,N55 stable
    class N60,N20 write
    class G20,G50,G40 note
```

## After baseline frame 16

One schedule: after [frame 16](avl-double-right-left-rotation.md#frame-16), run each search until it finishes or meets a red node, before `C` advances to [frame 17](avl-double-right-left-rotation.md#frame-17). `S30` ✓ at `30`; `S40` ✓ at `40`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨"] N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space
    space:2 G30["🕵 S30 ✓"] space G40["🕵 S40 ✓"] space:3

    %% Tree edges
    N60 --- N35
    N35 --- N20
    N35 --- N50
    N20 --- N10
    N20 --- N30
    N50 --- N40
    N50 --- N55

    %% Thread group associations
    N20 -.- G20
    N30 -.- G30
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N20,N50,N10,N30,N40,N55 stable
    class N60 write
    class G20,G30,G40 note
```

## Results

| Thread | Path after resuming | Result                             |
|--------|---------------------|------------------------------------|
| `S30`  | `35 → 20 → 30`      | ✓ Success; can wait again at `20` |
| `S40`  | `35 → 50 → 40`      | ✓ Success; can wait again at `50` |

Later scheduling can remove a second wait, but it does not change the result in this double-rotation experiment with no further mutations.
