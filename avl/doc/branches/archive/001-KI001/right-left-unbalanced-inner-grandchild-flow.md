# `rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode`

## Purpose

This document visualizes the historical deterministic interleaving behind KI001. The test reproduced a concurrency
defect in which one repair left the inner grandchild temporarily unbalanced and a second repair then used that node as
the pivot of a Right-Left double rotation.

The historical regression method is no longer present in the current test class. The current implementation prevents the
failing rotation by validating the heavy child and inner grandchild and transferring repair responsibility downward when
either rotation input is not AVL-valid.

## Structural roles

| Role | Key | Meaning                                           |
|------|----:|---------------------------------------------------|
| `R`  |  20 | Original root of the foreign Right-Left rotation  |
| `H`  |  60 | Right-heavy child of `R`; later rotated down      |
| `I`  |  40 | Inner grandchild and pivot of the double rotation |
| `A`  |  10 | Left subtree of `R`                               |
| `IL` |  30 | Tall left subtree of `I`, height 3                |
| `IR` |  50 | Short right subtree of `I`, height 1              |
| `HR` |  80 | Tall right subtree of `H`, height 3               |

## Initial state

```text
                         20 (R)
                        /      \
                  10 (A)        60 (H)
                               /      \
                         40 (I)        80 (HR, h=3)
                        /      \
                 30 (IL,h=3)   50 (IR,h=1)
```

The inner grandchild `I=40` is already invalid:

```text
height(I.left)  = 3
height(I.right) = 1
balance(I)      = +2
```

This temporary state was created by Repair A. In the historical implementation, direction-sensitive logic suppressed the
required rotation at `I` on the first attempt and selected `I` for a later unrestricted retry.

## Event timeline

```mermaid
sequenceDiagram
    autonumber
    participant A as Repair A
    participant Tree as Shared tree
    participant B as Repair B
    participant Check as Final validation

    A->>Tree: Reach I=40 from its right side
    A->>Tree: Observe balance(I)=+2
    A->>Tree: Historical direction rule suppresses rotation
    A->>Tree: Select I=40 for same-node retry
    Note over A,Tree: Test hook pauses A before the retry

    B->>Tree: Repair R=20
    B->>Tree: Observe R.right=H=60 and H.left=I=40
    B->>Tree: Classify Right-Left double rotation
    B->>Tree: Rotate right at H=60 around I=40
    B->>Tree: Rotate left at R=20 around I=40
    Note over B,Tree: I=40 becomes new local root, H=60 is rotated down

    B->>Tree: Recalculate directly modified heights
    B->>Tree: Continue toward ancestors of I=40
    A->>Tree: Resume planned retry at I=40
    A->>Tree: Retry no longer reaches rotated-down H=60
    Check->>Tree: Validate final AVL invariants
    Tree-->>Check: H=60 has balance -2 although stored height is correct
```

## Structural mutations in exact order

### 1. Repair A creates the dangerous precondition

Repair A does not change topology at this point. The important event is **missing topology repair**:

```text
I=40 remains reachable with balance +2.
Repair A still intends to retry I later.
```

This is the interleaving window used by Repair B.

### 2. Repair B begins the Right-Left rotation at `R=20`

Before rotation:

```text
        R=20
           \
            H=60
           /
        I=40
```

The ordinary Right-Left transformation assumes `I` is a valid rotation pivot. That premise is false here because
`balance(I)=+2`.

### 3. First half: rotate `H=60` right around `I=40`

The subtree `I.right=50` is transferred to `H.left`:

```text
Before                         After first half

      H=60                           I=40
     /    \                             \
  I=40    HR=80                         H=60
 /   \                                  /   \
IL=30 IR=50                           IR=50 HR=80
```

Pointer publications, conceptually:

```text
H.left   = I.right     // 60.left = 50
I.right  = H           // 40.right = 60
```

Parent references are updated with the child links.

### 4. Second half: rotate `R=20` left around `I=40`

The subtree `I.left=30` becomes `R.right`, and `I` replaces `R` below the outer parent:

```text
Before second half               After complete Right-Left rotation

        R=20                                  I=40
       /    \                                /    \
    A=10     I=40                         R=20     H=60
            /    \                       /   \    /   \
         IL=30    H=60                A=10 IL=30 IR=50 HR=80
                  /  \
               IR=50 HR=80
```

Pointer publications, conceptually:

```text
R.right            = I.left      // 20.right = 30
I.left             = R           // 40.left = 20
outerParent.child  = I           // 40 replaces 20 locally
```

The completed rotation reports:

```text
newLocalRoot = I = 40
rotatedDown  = H = 60
```

## Why the rotated-down node remains invalid

After the double rotation:

```text
        40
       /  \
     20    60
          /  \
        50    80 (h=3)
```

For `H=60`:

```text
leftHeight  = 1   // node 50
rightHeight = 3   // subtree rooted at 80
balance     = -2
height      = 4
```

The stored height can therefore be fully correct while the AVL invariant is still false:

```text
storedHeight(H) == actualHeight(H)

but

abs(balance(H)) == 2
```

That is why “stored height equals computed height” is not a repair-completion proof.

## Lost repair responsibility

```mermaid
flowchart TD
    A1[Repair A owns obligation at I=40] --> A2[Plans same-node retry]
    A2 --> PAUSE[Repair A paused]
    PAUSE --> B1[Repair B rotates through I]
    B1 --> B2[I becomes new local root]
    B2 --> B3[H=60 becomes rotated-down and remains balance -2]
    B3 --> B4[Repair B continues toward ancestors]
    B4 --> A3[Repair A resumes at I]
    A3 --> A4[I retry no longer selects H]
    A4 --> LOST[No repair owns the remaining obligation at H=60]
```

The defect was not that heights were forgotten. The defect was that **repair responsibility for `H=60` was lost** after
the foreign double rotation.

## Current fixed behavior

The current implementation prevents this sequence before topology mutation:

```mermaid
flowchart TD
    R[Repair examines R=20] --> H[Lock and validate heavy child H=60]
    H --> I[Lock and validate inner grandchild I=40]
    I --> Q{Is I AVL-valid?}
    Q -- No, balance +2 --> D[Do not rotate R]
    D --> T[Transfer repair responsibility downward to I=40]
    T --> F[Repair I first]
    F --> U[Re-evaluate R/H/I from live topology]
    Q -- Yes --> ROT[Right-Left rotation is allowed]
```

The current deterministic test `repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt` constructs `I=40` with
balance `+2`, starts repair below it, and asserts that no Right-Left rotation uses that invalid pivot. Final checks
require consistent heights, parent links, and AVL balance.

## Core lesson

A double rotation is safe only when its heavy child and pivot satisfy the local AVL premises expected by the rotation.
Under concurrent repair, those premises cannot be inferred merely from the outer node’s balance classification.

When an involved rotation input is temporarily invalid, the repair must:

1. avoid the rotation;
2. transfer repair responsibility to the invalid child or grandchild;
3. repair that prerequisite node;
4. re-evaluate the original rotation from current topology.

## Sources

- `AvlTreeConcurrentInsertRotationInterleavingTest.java`, current tests
  `repairDescendsToInvalidHeavyChildBeforeRotatingAtAncestor` and
  `repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt`.
- `solvedKI001-CONCURRENT_RIGHT_LEFT_ROTATION.md`, historical deterministic interleaving and failure analysis.
