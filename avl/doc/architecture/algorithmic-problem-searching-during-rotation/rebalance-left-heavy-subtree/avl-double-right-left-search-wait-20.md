# Right-left double rotation: searches waiting at 20

See the [right-left baseline](avl-double-right-left-rotation.md). This case starts at [frame 10](avl-double-right-left-rotation.md#frame-10), just after `20.lockedMarkStructureOn()`. One `S<key>` thread per strict descendant of `20` in the pre-rotation tree. This covers the original branch below the wait node, including intermediate targets, while excluding a trivial search for the wait node itself. The threads already hold a reference to `20` before it is marked, without reading a child edge from it. They have passed any ancestor that was marked earlier. This is a separate schedule from the other wait-node cases.

**Experiment only:** wait at a red current node, then resume at that same node object and read the current child links. No restart, edge validation, or recovery. Blue does not block a search. `✓` means success; `✗` means the search reached `null`; it is attached to the last node inspected. This is not the behavior claimed for `optimisticSearch()`.

## Initial wait

Thread `C` continues along the baseline. The searches stay at `20` through the topology writes in [frame 13](avl-double-right-left-rotation.md#frame-13). No thread follows a pre-rotation child link out of the wait node.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space G20["👷 C 🔨<br/>🕵 S10 ⏳<br/>🕵 S30 ⏳<br/>🕵 S35 ⏳<br/>🕵 S40 ⏳<br/>🕵 S50 ⏳<br/>🕵 S55 ⏳"] space N50(("🔒C 50")) space:2
    space:4 N35(("🔒C 35")) space N55(("🔒C 55")) space
    space:3 N30(("🔒C 30")) space N40(("🔒C 40")) space:2

    %% Tree edges
    N60 --- N20
    N20 --- N10
    N20 --- N50
    N50 --- N35
    N50 --- N55
    N35 --- N30
    N35 --- N40

    %% Thread group associations
    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N10,N50,N35,N55,N30,N40 stable
    class N60,N20 write
    class G20 note
```

## After baseline frame 16

One schedule: after [frame 16](avl-double-right-left-rotation.md#frame-16), run each search until it finishes or meets a red node, before `C` advances to [frame 17](avl-double-right-left-rotation.md#frame-17). `S10` ✓ at `10`; `S30` ✓ at `30`; `S35` ✗ at `30`; `S40` ✗ at `30`; `S50` ✗ at `30`; `S55` ✗ at `30`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N35(("🔒C 35")) space:4
    space N20(("🔒C 20")) space:3 N50(("🔒C 50")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨"] N30(("🔒C 30")) space N40(("🔒C 40")) space N55(("🔒C 55")) space
    G10["🕵 S10 ✓"] space G30["🕵 S30 ✓<br/>🕵 S35 ✗<br/>🕵 S40 ✗<br/>🕵 S50 ✗<br/>🕵 S55 ✗"] space:5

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
    N10 -.- G10
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef deleted fill:none,stroke:#888,stroke-width:2px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N35,N20,N50,N10,N30,N40,N55 stable
    class N60 write
    class G20,G10,G30 note
```

## Results

| Thread | Path after resuming | Result                                   |
|--------|---------------------|------------------------------------------|
| `S10`  | `20 → 10`           | ✓ Success                               |
| `S30`  | `20 → 30`           | ✓ Success                               |
| `S35`  | `20 → 30 → null`    | ✗ False negative; key still in the tree |
| `S40`  | `20 → 30 → null`    | ✗ False negative; key still in the tree |
| `S50`  | `20 → 30 → null`    | ✗ False negative; key still in the tree |
| `S55`  | `20 → 30 → null`    | ✗ False negative; key still in the tree |

Later scheduling can remove a second wait, but it does not change the result in this double-rotation experiment with no further mutations.
