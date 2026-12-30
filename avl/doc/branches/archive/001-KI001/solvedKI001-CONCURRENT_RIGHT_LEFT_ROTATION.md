# Known Issue: Concurrent Right-Left rotation can leave the rotated-down node unbalanced

## Purpose

This document describes a deterministically reproduced correctness defect in the concurrent AVL repair implementation in
`AvlTree2mfr2.java`. It is intended as a handoff for another agent or developer who will implement and validate the
production fix.

The repository is `com-conetex-datastructures`. The relevant branch at the time of investigation was
`noReadLocksDrefactor-Correctness-repair-diagnostics`.

## Executive summary

A concurrent repair can temporarily leave an inner grandchild unbalanced because the repair direction suppresses the
required rotation on its first attempt. Before that repair performs its normal unrestricted retry, another repair can
use the still-unbalanced node as the inner grandchild of a Right-Left double rotation.

The double rotation recalculates stored heights correctly, but it can leave the node rotated downward with AVL balance
`-2`. Neither active repair subsequently takes responsibility for that rotated-down node. The final tree therefore
contains a node whose stored height equals its actual height, but whose child-height difference violates the AVL
invariant.

The defect has been reproduced deterministically by:

```java
rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode()
```

in:

```text
src/test/java/org/conetex/runtime/instrument/collection/test/
AvlTreeConcurrentInsertRotationInterleavingTest.java
```

The regression test should remain disabled while the known issue is unfixed, so the standard Maven build remains green.
When implementing the fix, remove `@Disabled` and make this test pass without weakening its final AVL assertions.

## Observable failure

The deterministic test reaches the following state immediately after the foreign Right-Left rotation:

```text
foreign right-left rotation left rotated-down key 60 at balance -2
```

The relevant resulting subtree is:

```text
        40
       /  \
     20    60
          /  \
        50    80
              ...
```

For node `60`:

```text
leftHeight  = 1
rightHeight = 3
balance     = -2
storedHeight == actualHeight == 4
```

After both concurrent repairs finish, node `60` is still unbalanced. The regression test fails at the final invariant
check with a message equivalent to:

```text
AVL balance error at key 60: left height = 1, right height = 3
```

## Production evidence

The deterministic test was derived from a real failure captured by bounded repair tracing in the high-parallelism test:

```java
AvlTreeConcurrencyInsertTest
    #a1_concurrentMapInsertSharedQueueHighParallelFastMulti3
```

The decisive production trace used these runtime keys:

```text
final failed node:       41246
unbalanced inner node:   41244
outer rotation root:     41239
heavy child:             41246
outer parent:            41252
```

### Repair that left the inner grandchild temporarily unbalanced

Repair `839681` recorded:

```text
nodeKey=41244
parentKey=41246
phase=HEIGHT_CHANGED
oldHeight=3
newHeight=4
leftHeight=3
rightHeight=1
balance=+2
incomingRepairDirection=+1
```

It then recorded:

```text
nodeKey=41244
phase=UNBALANCED_WITHOUT_ROTATION
balance=+2
incomingRepairDirection=+1
reason=DIRECTION_SUPPRESSED_OR_RELATION_CHANGED
```

This first non-rotation can be legitimate in isolation: the direction restriction may suppress the rotation and the
repair loop normally schedules an unrestricted retry at the same node.

### Foreign Right-Left rotation

Before the unrestricted retry repaired `41244`, repair `839684` performed:

```text
rotationType=RIGHT_LEFT
outerParentKey=41252
originalRootKey=41239
heavyChildKey=41246
innerGrandchildKey=41244
newLocalRootKey=41244
rotatedDownKey=41246
```

Immediately after the rotation:

```text
rotatedDownKey=41246
rotatedDownParentKey=41244
rotatedDownLeftHeight=1
rotatedDownRightHeight=3
rotatedDownBalance=-2
rotatedDownHeight=4
```

The final validator failure reported the same state for `41246`:

```text
storedHeight=4
actualHeight=4
storedLeftHeight=1
storedRightHeight=3
actualLeftHeight=1
actualRightHeight=3
parent=41244
```

This establishes direct causality: the Right-Left rotation itself exposes the final failed node in its invalid,
height-consistent state.

## Deterministic interleaving

The regression test reduces the runtime keys to stable structural roles:

```text
R = original outer root        = 20
H = right-heavy child          = 60
I = inner grandchild           = 40
```

Initial shape:

```text
                  20 (R)
                 /  \
               10    60 (H)
                    /  \
              40 (I)   80 (height 3)
              /  \
     30 (height 3) 50 (height 1)
```

`I=40` is already left-heavy:

```text
height(I.left)  = 3
height(I.right) = 1
balance(I)      = +2
```

### Repair A

Repair A begins below `I`, from its right side. It reaches `I` with:

```text
incomingRepairDirection = +1
balance(I)               = +2
```

The direction restriction suppresses the required right rotation on the first attempt. The repair selects `I` for its
normal unrestricted retry. A test hook pauses Repair A after this decision and before the retry begins.

### Repair B

While Repair A is paused, Repair B repairs `R=20`. It observes a Right-Left configuration:

```text
R.right       = H
H.left        = I
```

It performs the Right-Left rotation:

```text
newLocalRoot = I = 40
rotatedDown  = H = 60
```

Because `I` was already unbalanced, the usual double-rotation assumptions do not hold. The subtree transferred from
`I.right` to `H.left` is too short relative to `H.right`, so `H` remains at balance `-2` after its height is
recalculated.

### Completion

Repair A resumes. Its planned retry at `I` is no longer sufficient to repair `H`. Repair B continues toward the
ancestors of the new local root. Neither repair selects the rotated-down node `H=60` as its next local repair target.

The final tree is height-consistent but violates the AVL balance invariant at `60`.

## Why earlier hypotheses were insufficient

Several related scenarios were implemented as deterministic tests and remained green:

- Right-Left rotation under an unchanged outer parent.
- Growth of the new local root while another repair is paused.
- Moving an already selected outer parent through a foreign rotation.
- Re-growing a moved parent to balance `+2`.
- The same moved parent with `storedHeight == actualHeight`.
- A direction-suppressed first attempt followed by an unrestricted retry.
- A foreign parent rotation between the suppressed attempt and the retry.
- A relation retry that must preserve an unbalanced replacement ancestor.

These tests established that the defect is narrower: it requires a double rotation that consumes an inner grandchild
which is already temporarily unbalanced, and the resulting rotated-down node is not adopted by either repair
continuation.

## Likely root cause

The Right-Left rotation implementation recalculates the heights of its directly modified nodes, but its continuation
logic assumes that the double rotation leaves the local subtree AVL-valid.

That assumption is valid only if the input nodes satisfy the usual AVL preconditions. Under concurrent repair, the inner
grandchild can temporarily have balance `+2` because its first rotation attempt was direction-suppressed.

After the double rotation:

```text
newLocalRoot = innerGrandchild
rotatedDown  = former heavy child
```

The `rotatedDown` node can remain unbalanced even though its stored height is correct. The normal repair continuation
proceeds from the new local root toward its ancestors, not into the rotated-down child. The other repair's
stale/unrestricted retry is invalidated by the structural change and also does not adopt the rotated-down node.

## Fix requirements

A correct fix must satisfy all of the following:

1. Preserve the normal fast path for valid single and double rotations.
2. Detect when a rotation leaves a directly involved node with `abs(balance) >= 2`.
3. Ensure that such a node becomes an effective local repair target before repair continues only toward ancestors.
4. Avoid losing repair responsibility when another concurrent repair changes the node's parent relation.
5. Preserve lock ordering and avoid introducing read locks or deadlocks.
6. Keep all existing deterministic interleaving tests green.
7. Make the disabled regression test pass after `@Disabled` is removed.
8. Pass the high-parallelism Multi3 test without leaving a balance error.

## Suggested minimal fix direction

The most focused approach is to make double-rotation continuation aware of residual local imbalance.

After a Right-Left or Left-Right rotation, inspect all nodes whose child relationships changed, especially the node
rotated downward. For the reproduced Right-Left case:

```text
newLocalRoot = I
rotatedDown  = H
```

If:

```java
Math.abs(heightOf(rotatedDown.left) - heightOf(rotatedDown.right)) >= 2
```

then the repair must process `rotatedDown` before it abandons the local subtree for ancestor repair.

Possible implementation strategies include:

- Return a richer rotation result containing both `newLocalRoot` and an optional `residualRepairNode`.
- Store the residual node as the next repair target while retaining a later continuation to the ancestor.
- Perform an immediate bounded local follow-up repair while the required locks can be acquired safely.
- Add a local repair queue/stack for directly affected rotation nodes, with ancestor continuation resumed only after the
  local queue is empty.

Do not simply launch an unrelated new repair or recursively repair the entire subtree without analyzing lock ownership.
The solution must respect the existing write-lock protocol and repair-loop semantics.

## Risks and failure modes for the fix

### Lock ordering

Immediately repairing the rotated-down node may require locks different from those held by the double rotation. Reusing
stale locks or acquiring them in a different order can deadlock.

### Parent relation changes

By the time a follow-up begins, the rotated-down node may already have moved. The same parent-relation validation used
by the normal repair loop should be applied.

### Double processing

Another concurrent repair may already own a path through the rotated-down node. Extra repair work should be idempotent
and must not rely on exclusive logical ownership beyond the actual locks.

### Ancestor propagation

Repairing the rotated-down node can change the height of the new local root. Ancestor propagation must use the
post-follow-up height, not the height immediately after the original double rotation.

### Symmetry

The mirrored Left-Right case should be reviewed even though the production and deterministic reproductions currently
demonstrate the Right-Left case.

## Regression test instructions

The regression test should be committed in disabled form while the issue is known:

```java
@Test
@Disabled(
        "Known issue: concurrent Right-Left rotation with an unbalanced "
                + "inner grandchild can leave the rotated-down node at balance -2")
void rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode()
        throws Exception {
    ...
}
```

When implementing the production fix:

1. Remove `@Disabled`.
2. Run only the regression test:

```powershell
mvn `
  '-Dtest=AvlTreeConcurrentInsertRotationInterleavingTest#rightLeftRotationWithUnbalancedInnerGrandchildMustRepairRotatedDownNode' `
  test
```

3. Run the entire deterministic class:

```powershell
mvn `
  '-Dtest=AvlTreeConcurrentInsertRotationInterleavingTest' `
  test
```

4. Run the high-parallelism reproduction workload:

```powershell
mvn `
  '-Dtest=AvlTreeConcurrencyInsertTest#a1_concurrentMapInsertSharedQueueHighParallelFastMulti3' `
  test
```

5. Run the broader Maven test suite required by the project before merging.

## Acceptance criteria

The fix is complete when:

- The regression test passes without `@Disabled`.
- The `RotationCompletedTestHook` still observes the same controlled Right-Left interleaving, but the final tree is
  AVL-valid.
- No node remains with `abs(leftHeight - rightHeight) >= 2`.
- Stored heights match recursively calculated heights.
- Parent links remain consistent.
- All existing deterministic interleaving tests remain green.
- Multi3 no longer reproduces the known balance failure under repeated high-parallelism runs.
- No deadlocks, worker leaks, test timeouts, or large live trace output are introduced.

## Relevant files

```text
src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java

src/test/java/org/conetex/runtime/instrument/collection/test/
AvlTreeConcurrentInsertRotationInterleavingTest.java

src/test/java/org/conetex/runtime/instrument/collection/test/
AvlTreeConcurrencyInsertTest.java
```

## Current status

- The production failure has been captured by bounded tracing.
- The causal Right-Left rotation has been identified.
- A deterministic regression test reproduces the same invariant violation.
- The regression test is intended to be committed disabled as a documented known issue.
- The production fix has not yet been implemented.
