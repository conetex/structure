# Work per repair iteration

## Scope and objective

The repair loop must retain conservative convergence. The failed early-exit experiment and KI-AVL-001 history show that
local height consistency does not prove that all repair obligations have converged.

The optimization target is therefore:

> Preserve every current continuation target, but reduce unnecessary work performed while selecting or executing that
> target.

This analysis separates:

- unavoidable synchronization and validation;
- repeated reads that may be consolidated safely;
- diagnostic work that should not remain on the production hot path;
- state that helpers already know but discard;
- risky apparent duplication that protects convergence.

## Current iteration phases

One ordinary repair iteration performs these phases:

```text
1. derive live parent
2. enter parent monitor
3. acquire parent stable ownership
4. validate current-parent relation
5. enter current monitor
6. acquire current stable ownership
7. validate relation again
8. compute current actual height and balance
9a. fast path: maybe repair current height and return parent
9b. marked path:
    mark parent/current odd
    lock children
    validate heavy-side inputs
    maybe lock grandchildren
    maybe rotate or choose descendTo
    unlock descendants
    mark parent/current even
10. post-work continuation scan:
    current
    current.parent
    original parent
11. release current and parent
12. notify test observation hook outside iteration locks
```

The expensive work is not one arithmetic expression. It is the accumulated monitor/ownership transitions, volatile
topology reads, descendant lock acquisitions, and repeated local-state reconstruction.

## Cost ledger by path

### Fast path

Before returning without marked rebalance, the iteration has already paid for:

- parent intrinsic monitor entry;
- parent `lockStructureStable()`;
- relation validation;
- current intrinsic monitor entry;
- current `lockStructureStable()`;
- relation validation again;
- four child-reference/height observations in the current code shape:
    - left/right for `max`;
    - left/right again for balance;
- optional `recalculateHeightLocked()`, which reads both child heights again;
- two explicit structure unlocks and monitor exits.

If height correction is required, the current node's child heights can therefore be read three times in one iteration.

### Marked path without rotation

The marked path additionally pays for:

- odd/even version transitions on parent and current;
- snapshot of left/right;
- explicit write ownership acquisition of both non-null children;
- relation/snapshot revalidation;
- heavy-side validity checks;
- height repair inside rebalance;
- descendant unlocks;
- post-work scan of current, current parent, and original parent.

### Rotation path

A rotation can additionally acquire:

- heavy child;
- both children of the heavy child;
- for double rotation, both children of the inner grandchild.

The code validates rotation preconditions after those acquisitions. This is correctness-critical KI-AVL-001 work and
must not be reduced without an equivalent proof.

## Finding 1: repeated child-height reads are real but individually small

The common pattern is:

```java
int actualHeight = Math.max(heightOf(node.left), heightOf(node.right)) + 1;
int actualBalance = heightOf(node.left) - heightOf(node.right);
```

This reads `node.left` and `node.right` twice and reads each selected child's stored height twice.

A local value object or four primitive locals could compute both facts from one snapshot:

```java
Node left = node.left;
Node right = node.right;
int leftHeight = heightOf(left);
int rightHeight = heightOf(right);
int actualHeight = Math.max(leftHeight, rightHeight) + 1;
int actualBalance = leftHeight - rightHeight;
```

This is safe only while the node's structure ownership guarantees that its direct children cannot change. For
parent/current under current repair ownership, that is true. For unlocked nodes it is not automatically true.

### Expected impact

The arithmetic savings are small. The meaningful benefit is fewer volatile/reference reads and a clearer statement that
height and balance belong to one topology snapshot.

This is a good cleanup, but not yet the best isolated performance experiment.

## Finding 2: `recalculateHeightLocked()` causes a third read after height is already known

On the pre-rebalance path:

```java
actualCurrentHeight = ...;
if (actualCurrentHeight != current.height) {
    current.recalculateHeightLocked();
}
```

The method recalculates the same result by reading children again.

Because the caller already holds stable structure ownership and computed `actualCurrentHeight`, a direct assignment
through an ownership-checked helper would avoid duplicated reads:

```java
current.lockedSetHeight(actualCurrentHeight);
```

or:

```java
current.recalculateHeightLocked(leftHeight, rightHeight);
```

### Risk

The current helper may encode ownership assertions or future instrumentation. Bypassing it with direct field assignment
would be undesirable. A dedicated checked helper is preferable.

### Recommendation

This is the strongest low-risk first candidate:

> Reuse the already computed height for the fast-path height correction, while retaining the same ownership checks and
> continuation target.

It changes no repair decision.

## Finding 3: production diagnostic comparisons remain in the rotation hot path

`rebalanceWithLockedChildren(...)` calculates diagnostic-only values around both left and right rotation paths:

```java
int before = abs(height(left) - height(right));
int heavyHeightBefore = heavy.height;
...
int after = abs(height(current.left) - height(current.right));
if (after > before) {
    System.err.println(...many further reads...);
}
```

It also checks whether the current node still occupies its old parent edge and prints:

```text
Hey did we not rotate? this can not be
```

Even when no error occurs, every successful rotation pays for:

- pre-rotation balance-magnitude calculation;
- heavy-child height capture;
- post-rotation balance-magnitude calculation;
- branch checks for diagnostics;
- old-edge relation checks.

These values do not affect continuation or correctness.

### Recommendation

This is the clearest first production cleanup:

> Remove or move rotation diagnostics behind a disabled debug/test hook.

Unlike height-value reuse, this removes work from every successful rotation without touching algorithmic state.

### Why this should come first

- no continuation change;
- no lock-set change;
- no validation change;
- no topology change;
- easy to test;
- directly reduces work on the low-collision create path where rotations matter.

Benchmark effect may still be modest because only rotating iterations benefit, but causal attribution is excellent.

## Finding 4: heavy-child heights are read more than necessary

The code commonly does:

```java
int ll = heightOf(left.left);
int lr = heightOf(left.right);
```

then later re-evaluates:

```java
heightOf(leftRight) > heightOf(leftLeft)
```

although equivalent `lr > ll` primitives are already available, and later re-reads direct child/grandchild heights for
diagnostics.

The same pattern exists symmetrically on the right.

### Recommendation

After removing diagnostics, replace repeated heavy-child decision reads with already captured primitives where the
corresponding child snapshots are still locked and validated.

This is safe only within the same validated lock scope.

## Finding 5: post-rebalance scan repeats current state that helpers may already know

After `lockChildrenAndRebalance(...)`, repair recomputes current height and balance, then may inspect:

- `current`;
- live `current.parent`;
- original `parent`.

This scan is conservative and must remain in the first optimization stages.

However, the helper already knows some facts:

- it returned `descendTo` because a specific rotation input was invalid;
- it recalculated current height when no rotation was required;
- it knows whether left or right rotation logic ran;
- rotation helpers recalculate specific nodes' heights.

That information is currently collapsed into a single nullable `Node descendTo`.

### Possible future result

A richer internal result could distinguish:

```text
DESCEND_TO_INVALID_INPUT(node)
NO_ROTATION_HEIGHT_REPAIRED
ROTATION_COMPLETED
NO_LOCAL_CHANGE
```

But the failed early-exit experiment warns against using such a result to skip the conservative continuation scan
immediately.

The first purpose of a richer result should be to avoid reconstructing already-known local facts, not to terminate
earlier.

## Finding 6: current-parent and original-parent may be the same node

After local work:

```java
Node currentParent = (Node) current.parent;
```

The code checks `currentParent`, then checks the original `parent` separately.

When no rotation changed the relationship:

```text
currentParent == parent
```

the same node's height and balance can be computed twice.

### Safe consolidation

Conceptually:

```java
if (currentParent invalid) {
    next = currentParent;
}
else if (parent != currentParent && parent invalid) {
    next = parent;
}
else {
    next = null;
}
```

This preserves the exact continuation order while avoiding duplicate work when both references are identical.

### Risk

The original code may intentionally recompute the same node after prior reads as a weak freshness check. But
parent/current remain stable-owned during this block, so direct structure changes to those nodes should be excluded.
Child heights can still reflect children owned/changed by other repair activity depending on the exact lock
neighborhood.

This needs an interleaving review before implementation, but it is a plausible low-risk candidate.

## Finding 7: relation validation is duplicated intentionally

The current-parent relation is checked:

1. after parent ownership;
2. again after current ownership;
3. child snapshots are checked after child ownership;
4. heavy-child descendants are checked after their ownership.

This is not proven redundancy. Each check follows a blocking acquisition during which topology may have changed.

Do not remove these validations.

## Finding 8: marking all marked-path iterations may be broader than actual topology mutation

Parent/current are marked odd before calling `lockChildrenAndRebalance(...)`.

The helper can return an invalid heavy child without rotating. In that case, optimistic traversal was invalidated even
though this iteration may not have changed topology.

This looks potentially over-broad, but changing the marking boundary is risky:

- descendant locking and validation may rely on the mutation window;
- height writes versus topology writes have different visibility needs;
- a helper may rotate after several nested checks;
- moving mark-on later changes optimistic insertion interleaving.

Do not optimize this until simpler candidates are exhausted.

## Ranked candidates

### Candidate 1: remove unconditional production rotation diagnostics

Remove `before`, `after`, heavy-height captures used only in error messages, and the post-rotation old-edge print
checks, or gate them behind a disabled test/debug mechanism.

**Risk:** very low  
**Expected benefit:** small but direct on rotation-heavy create work  
**Correctness impact:** none intended

### Candidate 2: reuse computed fast-path height

Add an ownership-checked helper that assigns the already computed actual height instead of re-reading children in
`recalculateHeightLocked()`.

**Risk:** low  
**Expected benefit:** small on height-only iterations, likely frequent  
**Correctness impact:** no continuation change

### Candidate 3: consolidate height/balance snapshots

Capture direct children and their heights once per owned-node evaluation.

**Risk:** low to medium  
**Expected benefit:** small individually, broader frequency  
**Correctness impact:** must preserve one validated topology snapshot

### Candidate 4: skip duplicate original-parent scan when `current.parent == parent`

Preserve continuation order, avoid evaluating the same node twice.

**Risk:** medium  
**Expected benefit:** depends on frequency; potentially meaningful after non-rotation work  
**Correctness impact:** requires proof that duplicate evaluation is not an intentional freshness check

### Candidate 5: richer rebalance result

Return local outcome facts so the caller does not reconstruct them.

**Risk:** medium to high  
**Expected benefit:** unknown  
**Correctness impact:** easy to accidentally weaken convergence; defer

## Recommended next experiment

Start with Candidate 1 only:

> Remove production-only rotation diagnostics that compute `before`/`after` balance magnitudes and old-edge checks but
> do not influence behavior.

Why:

- the code itself labels some of this work as diagnostic;
- all tests can validate unchanged behavior;
- no repair result or synchronization contract changes;
- the diff should be easy to review;
- it simplifies later analysis of what the algorithm actually needs.

Do not benchmark immediately unless the code reduction is larger than expected. Run focused and full tests, commit as
cleanup, then proceed to Candidate 2.

## Test gates

For each candidate:

```powershell
mvn -Dtest=AvlTreeConcurrentInsertRotationInterleavingTest test
mvn -Dtest=AvlTreeConcurrencyInsertTest test
```

At each committed behavior-preserving checkpoint:

```powershell
mvn test
```

Benchmark only after a candidate changes enough hot-path work to plausibly exceed noise, or combine several
independently safe micro-cleanups into one measured candidate while retaining separate commits for attribution.

## Conclusion

The strongest immediate waste is not the conservative continuation scan. It is diagnostic and repeated local-state work
inside iterations whose continuation targets must remain unchanged.

The safe optimization sequence is:

```text
remove diagnostic rotation work
→ reuse already computed height
→ consolidate owned-node height/balance snapshots
→ review duplicate parent scan
→ only then consider richer rebalance results
```

This direction respects the KI-AVL-001 lesson: optimize iteration cost without weakening repair responsibility.
