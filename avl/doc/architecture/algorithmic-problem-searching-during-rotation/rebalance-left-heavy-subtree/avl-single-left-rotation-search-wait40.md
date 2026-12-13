# Single left rotation: search experiment variant 2

**All three searches succeed.** Unlike in the [first experiment](avl-single-left-rotation-search-wait20.md), `S30` and `S45` have already passed `20` and wait at `40`, whose subtree contains both targets after the rotation. `S10` has already found `10`.

`C` follows the [single-left-rotation baseline](avl-single-left-rotation.md) unchanged. The search rules remain those of the thought experiment: wait only at a red node, then resume at the same node and use its current child links. There is no restart, parent-edge validation, or recovery. This is not a trace of the actual `optimisticSearch()` implementation. `✓` denotes success, `✗` failure.

## Frame 09: S30 and S45 wait at 40

`S10` is already successful at `10`. `S30` and `S45` passed `20` before [baseline frame 08](avl-single-left-rotation.md#08-20lockedmarkstructureon) marked it. This snapshot starts just after `40.lockedMarkStructureOn()` in [baseline frame 09](avl-single-left-rotation.md#09-40lockedmarkstructureon), before the first pointer write. They remain at `40` through [baseline frame 10](avl-single-left-rotation.md#10-rotateleftlocked-returns).

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N20(("🔒C 20")) space:4
    space N10(("🔒C 10")) space:3 N40(("🔒C 40")) space:2
    space G10["🕵 S10 ✓"] space:2 N30(("🔒C 30")) G40["👷 C 🔨<br/>🕵 S30 ⏳<br/>🕵 S45 ⏳"] N45(("🔒C 45")) space
    space:7 N47(("🔓_ 47"))

    N60 --- N20
    N20 --- N10
    N20 --- N40
    N40 --- N30
    N40 --- N45
    N45 --- N47

    N10 -.- G10
    N40 -.- G40

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N10,N30,N45 stable
    class N60,N20,N40 write
    class G10,G40 note
```

## Frame 11a: S45 finishes, S30 waits again

This is an experiment-only frame between [baseline frame 11](avl-single-left-rotation.md#11-40lockedmarkstructureoff) and [baseline frame 12](avl-single-left-rotation.md#12-20lockedmarkstructureoff). After `40.lockedMarkStructureOff()`, `40` is blue and both searches can resume. `S45` follows `40.right` to `45` and succeeds. `S30` follows the new `40.left` to `20`. In the schedule shown, `20` is still red, so `S30` waits there.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space G40["👷 C 🔨"] space N45(("🔒C 45")) space:2
    N10(("🔒C 10")) G20["🕵 S30 ⏳"] N30(("🔒C 30")) space:2 G45["🕵 S45 ✓"] N47(("🔓_ 47")) space
    G10["🕵 S10 ✓"] space:7

    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    N40 -.- G40
    N20 -.- G20
    N45 -.- G45
    N10 -.- G10

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N45,N10,N30 stable
    class N60,N20 write
    class G40,G20,G45,G10 note
```

## Frame 12a: S30 finishes

This is an experiment-only frame between [baseline frame 12](avl-single-left-rotation.md#12-20lockedmarkstructureoff) and [baseline frame 13](avl-single-left-rotation.md#13-60lockedmarkstructureoff). After `20.lockedMarkStructureOff()`, `S30` resumes at `20` and follows `20.right` to `30`. All searches can finish while `60` is still red. If `S30` first reaches `20` after its mark is cleared, it skips the second wait and still succeeds. The final annotation row places success notes directly below `10` and `30`.

```mermaid
block-beta
    columns 8

    space:7 N60(("🔒C 60"))
    space:3 N40(("🔒C 40")) space:4
    space N20(("🔒C 20")) space:3 N45(("🔒C 45")) space:2
    N10(("🔒C 10")) G20["👷 C 🔨"] N30(("🔒C 30")) space:2 G45["🕵 S45 ✓"] N47(("🔓_ 47")) space
    G10["🕵 S10 ✓"] space G30["🕵 S30 ✓"] space:5

    N60 --- N40
    N40 --- N20
    N40 --- N45
    N20 --- N10
    N20 --- N30
    N45 --- N47

    N20 -.- G20
    N45 -.- G45
    N10 -.- G10
    N30 -.- G30

    classDef free fill:none,stroke:#333,stroke-width:2px,color:inherit
    classDef stable fill:none,stroke:#2563eb,stroke-width:2px,color:inherit
    classDef write fill:none,stroke:#dc2626,stroke-width:3px,color:inherit
    classDef note fill:none,stroke:#888,color:inherit
    class N47 free
    class N40,N20,N45,N10,N30 stable
    class N60 write
    class G20,G45,G10,G30 note
```

| Thread | Path from the starting snapshot                                 | Result                                                    |
|--------|-----------------------------------------------------------------|-----------------------------------------------------------|
| `S10`  | Already at `10`                                                 | ✓ Success                                                |
| `S30`  | Wait at `40`, follow `40.left` to `20`, then `20.right` to `30` | ✓ Success; a second wait if `20` is still red on arrival |
| `S45`  | Wait at `40`, then follow `40.right` to `45`                    | ✓ Success                                                |

**What changes the result for `S45` is its position, not the waiting rule.** In the first experiment it resumed at `20`, whose subtree no longer contained `45`. Here it resumes at `40`, and the edge `40.right` to `45` is unchanged.
