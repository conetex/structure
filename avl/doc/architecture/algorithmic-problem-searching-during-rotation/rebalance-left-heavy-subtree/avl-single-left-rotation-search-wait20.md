# Single left rotation: three concurrent searches

This thought experiment adds three search threads to the [single-left-rotation baseline](avl-single-left-rotation.md). Thread `C` follows the baseline unchanged. `S10`, `S30`, and `S45` search for keys `10`, `30`, and `45`, respectively.

**Search model for this experiment only:** A search waits at its current node while that node is structurally write-marked (red). Once the mark is cleared, the search resumes at the same node object and reads its current child links. There is no restart, parent-edge validation, or recovery. This does not describe the actual `optimisticSearch()` implementation. Thread annotations use ✓ for success and ✗ for failure in this experiment only.

## Frame 08: All three searches wait at node 20

At [baseline frame 06](avl-single-left-rotation.md#06-45lockstructurestable), the three searches are reading `60`. By [baseline frame 07](avl-single-left-rotation.md#07-60lockedmarkstructureon), they have followed `60.left` to `20`, and no search has descended beyond `20`. At [baseline frame 08](avl-single-left-rotation.md#08-20lockedmarkstructureon), `C` calls `20.lockedMarkStructureOn()`. All three searches observe the odd `structureVersion` at `20` and wait there.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space G20["👷 C 🔨<br/>🕵 S10 ⏳<br/>🕵 S30 ⏳<br/>🕵 S45 ⏳"] space N40(("🔒C 40")) space:2
    space:4 N30(("🔒C 30")) space N45(("🔒C 45")) space
    space:7 N47(("🔓_ 47"))

    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N10,N40,N30,N45 stable
    class N60,N20 write
    class G20 note
```

The searches remain at `20` while `C` marks `40` ([baseline frame 09](avl-single-left-rotation.md#09-40lockedmarkstructureon)), rewires the tree ([baseline frame 10](avl-single-left-rotation.md#10-rotateleftlocked-returns)), and clears `40`'s mark ([baseline frame 11](avl-single-left-rotation.md#11-40lockedmarkstructureoff)). None of those steps clears `20`'s mark.

## Frame 12: The searches resume at node 20

At [baseline frame 12](avl-single-left-rotation.md#12-20lockedmarkstructureoff), `C` calls `20.lockedMarkStructureOff()`. Node `20` turns blue: `C` still holds the structure lock, but `structureVersion` is even. The searches wait only on red, so they can resume without waiting for `unlockStructure()`. They do not go back to `60`, which is still red.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔒C 45")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨<br/>🕵 S10 👓<br/>🕵 S30 👓<br/>🕵 S45 👓"] N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space

    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    N20 -.- G20

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N20,N45,N10,N30 stable
    class N60 write
    class G20 note
```

## Frame 12a: Two successes and one false negative

Frame 12a is an experiment-only frame between [baseline frame 12](avl-single-left-rotation.md#12-20lockedmarkstructureoff) and [baseline frame 13](avl-single-left-rotation.md#13-60lockedmarkstructureoff). In the schedule shown, the searches finish before `C` clears `60`'s mark. The tree and lock colors are still those of frame 12.

| Thread | Path after resuming at `20`             | Result                                           |
|--------|-----------------------------------------|--------------------------------------------------|
| `S10`  | `20.left → 10`                          | ✓ Success                                       |
| `S30`  | `20.right → 30`                         | ✓ Success                                       |
| `S45`  | `20.right → 30`, then `30.right → null` | ✗ Failed; node `30` was the last node inspected |

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔒C 45")) space:2
    N10(("🔒C 10")) space N30(("🔒C 30")) space:3 N47(("🔓_ 47")) space
    G10["🕵 S10 ✓"] space G30["🕵 S30 ✓<br/>🕵 S45 ✗"] space:5

    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    N10 -.- G10
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N20,N45,N10,N30 stable
    class N60 write
    class G10,G30 note
```

**Waiting for `20` to become readable does not make `20` a valid place to continue every search.** After the rotation, `45` is still reachable via `60 → 40 → 45`, but is no longer reachable via child links from `20`. Letting `C` finish unlocking before the searches resume would not change these outcomes.
