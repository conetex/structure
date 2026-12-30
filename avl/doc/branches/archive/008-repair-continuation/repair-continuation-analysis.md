# Repair continuation and early-exit analysis

## Purpose

The optimization goal is to stop insertion-triggered AVL repair as soon as the insertion can no longer affect an
ancestor.

This document analyzes how the current repair loop chooses between four outcomes:

```text
STOP
ASCEND
RETRY_CURRENT
DESCEND
```

The analysis deliberately precedes instrumentation and production changes. Its first task is to distinguish classical
insertion propagation from conservative concurrent recovery.

## Source scope

The analysis is based on the current repair implementation available for `AvlTree2mfr2.java`, source SHA-256:

```text
06ad4c3281a033890299e3da7384be775b573ad21cfbbc543e8917db4e691a00
```

Later value-lock and replacement/update commits did not intentionally change the repair lifecycle. Before writing a
production patch, repeat the line-level review against the latest file on `perf/repair-continuation` and replace this
hash.

## Classical insertion invariant

For ordinary sequential AVL insertion, an ancestor can only be affected through a change in the externally visible
height of its child subtree.

Therefore:

```text
repaired child-subtree height unchanged
→ ancestor balance unchanged
→ ancestor height unchanged
→ no higher ancestor can be affected by this insertion
→ repair may stop
```

This is the key early-exit theorem.

A rotation often restores the affected subtree to its pre-insertion height, which also permits upward repair to stop.
However, this implementation is more general than a simple sequential insertion repair: it can encounter stale heights,
changed relationships, and locally invalid heavy children. The theorem may be used only when the repaired subtree and
propagated height are identified reliably.

## Current loop structure

`rebalanceRepairWithWriteLocksImpl(current)` loops while `current` is non-null and not above the root:

```text
repairLocalIteration(current, incomingDirection)
→ LocalRepairResult(nextToBalance, previousParent, localRebalanceWasExecuted, descending)
→ selectRepairContinuationDirection(...)
→ current = nextToBalance
```

The loop stops only when `nextToBalance == null` or the cursor becomes the over-root sentinel.

`incomingRepairDirection` tracks whether the preceding cursor was observed as the next node's left or right child. A
descending result resets the direction to `NONE`.

## Current result model

```java
LocalRepairResult(
    Node nextToBalance,
    Node previousParent,
    boolean localRebalanceWasExecuted,
    boolean descending)
```

Only `nextToBalance` and `descending` directly control the loop. `previousParent` and `localRebalanceWasExecuted` are
useful to hooks/tests, but the result does not explicitly state:

- whether the repaired subtree height changed;
- whether upward propagation is complete;
- whether the iteration was a normal insertion-path step or recovery work;
- whether a rotation restored the subtree's former height;
- why continuation was selected.

Consequently, continuation is reconstructed indirectly from live post-rebalance nodes.

## Phase 1: relation acquisition and retry

Each iteration derives `parent` from live `current.parent`, enters `synchronized(parent)`, acquires stable structure
ownership, validates the direct relation, then repeats the process for `current`.

If the relation is invalid after locking parent or current, the local method returns `null` to its parent wrapper, which
retries the same logical iteration after deriving a fresh parent.

This is not upward propagation. It is:

```text
RETRY_CURRENT
```

An early-exit optimization must not confuse relation retry with completion.

## Phase 2: pre-rebalance fast path

The iteration computes:

```java
actualCurrentHeight = max(height(left), height(right)) + 1;
actualCurrentBalance = height(left) - height(right);
```

It then takes the fast path when:

```java
actualCurrentHeight < 3
|| (
    actualCurrentHeight == current.height
    && balance is within [-1, 1]
)
```

If the stored height differs, it recalculates it, then returns:

```java
new LocalRepairResult<>(parent, null, false, false)
```

### Case A: balanced and height unchanged

Condition:

```text
actualCurrentHeight == current.height
and current balanced
```

Classical AVL reasoning says propagation can stop. The child subtree presented to `parent` has not changed height.

But the current implementation returns `parent`, which means:

```text
ASCEND
```

This is the clearest candidate for an earlier stop.

### Case B: `actualCurrentHeight < 3`

This branch combines several subcases:

- leaf, actual height 1;
- one-level internal node, actual height 2;
- stored height already correct;
- stored height stale and corrected.

If stored height is unchanged, classical propagation can stop.

If stored height changes, upward propagation may be required.

The current combined condition does not expose this distinction in the result. It always returns `parent`.

### Corrected finding: unchanged height is not sufficient on the seed iteration

The repair wrapper is called with the newly inserted leaf:

```java
state.current.rebalanceRepairWithWriteLocks(inserted);
```

when the insertion target previously had no children (`insertedAsOnlyChild`). The loop therefore starts with:

```text
current = inserted leaf
incomingRepairDirection = NONE
```

For that leaf:

```text
actualCurrentHeight = 1
current.height = 1
balanced = true
```

Its own height is unchanged, but the parent edge changed from:

```text
null subtree height 0
→ inserted leaf height 1
```

The parent may therefore increase in height and must be visited. Stopping merely because the leaf's height is unchanged
would terminate every ordinary repair at the seed leaf and is incorrect.

This invalidates the first draft's proposed unconditional early exit.

## Why repair starts only for `insertedAsOnlyChild`

The publication path distinguishes:

```java
boolean insertedAsOnlyChild =
        inserted on left ? current.right == null : current.left == null;
```

If the insertion target had no previous child, adding the first child changes its actual height from 1 to 2 and may
propagate upward. Repair starts at the inserted leaf so the loop can ascend into that target.

If the target already had the opposite child, adding a second leaf normally leaves target height at 2. The code
recalculates the target locally and does not start the repair loop.

This is already an important early-start optimization:

```text
first child inserted → height may grow → run repair
second child inserted → height unchanged → local height update only
```

## Role of `incomingRepairDirection`

After each iteration, `selectRepairContinuationDirection` classifies the relationship between the old cursor and the
next cursor:

```text
old current is next.left  → REPAIR_FROM_LEFT
old current is next.right → REPAIR_FROM_RIGHT
next == current           → NONE
DESCEND                   → NONE
```

This provides exactly the missing distinction:

- `NONE` at the initial inserted-leaf seed;
- left/right while causally ascending from a child into its parent;
- `NONE` after descent or same-node retry/recovery.

The direction checks inside `rebalanceWithLockedChildren` are currently commented out, but the state is still calculated
and propagated.

## Safe early-exit candidate, refined

The classical height-propagation theorem can be applied when all of the following hold:

```text
incomingRepairDirection is LEFT or RIGHT
and current is balanced
and actualCurrentHeight == current.height
```

In that state:

1. the loop reached `current` by ascending from a child subtree;
2. the current node's stored height already equals its actual height;
3. current is balanced;
4. therefore the incoming child-side change did not alter the height current presents to its parent;
5. no higher ancestor can be affected by this causal insertion propagation.

The likely early exit is therefore:

```java
if (incomingRepairDirection != REPAIR_DIRECTION_NONE
        && actualCurrentHeight == current.height
        && actualCurrentBalance >= -1
        && actualCurrentBalance <= 1) {
    return new LocalRepairResult<>(null, null, false, false);
}
```

The exact implementation should preserve hook/result conventions and use the existing style.

## Why `incomingRepairDirection != NONE` matters

It excludes:

- the inserted-leaf seed iteration;
- a same-node retry after the current node remains invalid;
- descent into an invalid heavy child;
- recovery paths where causal height propagation is not established.

In these cases, unchanged local height alone does not prove that repair may stop.

## Current fast-path case table

| State                                            | Direction  | Height relation     | Current behavior        | Proposed behavior |
|--------------------------------------------------|------------|---------------------|-------------------------|-------------------|
| Inserted leaf seed                               | `NONE`     | unchanged, height 1 | ascend to parent        | keep ascending    |
| Ascending causal step, balanced                  | LEFT/RIGHT | unchanged           | ascend                  | **stop**          |
| Ascending causal step, balanced                  | LEFT/RIGHT | changed             | recalc/continue         | keep ascending    |
| Recovery/descent cursor                          | `NONE`     | unchanged           | continue conservatively | keep              |
| Any cursor unbalanced                            | any        | any                 | rebalance/recovery      | keep              |
| Low node (`height < 3`) with stale stored height | any        | changed             | recalc/ascend           | keep              |

## Interaction with the current `actualCurrentHeight < 3` shortcut

The existing condition:

```java
actualCurrentHeight < 3
|| (height unchanged and balanced)
```

conflates seed/low-height handling with causal propagation.

A clear implementation should order the decisions semantically:

```text
1. If causal ascent and balanced height unchanged → STOP.
2. Else if low-height or balanced height already stable → repair stored height if needed, ASCEND.
3. Else perform marked local rebalance/recovery.
```

For the seed leaf, step 1 is excluded by direction `NONE`, and step 2 ascends as before.

## Post-rebalance continuation

After marked local work, the code still chooses among:

1. descend to invalid heavy child;
2. retry current if it remains inconsistent;
3. repair live current parent if inconsistent;
4. repair original parent if inconsistent;
5. stop if all checked nodes are stable.

This conservative scan should remain unchanged in the first experiment. It handles recovery states that are broader than
normal causal ascent.

## Rotation-based early exit

The classical rule that insertion rotation usually restores subtree height remains promising, but the current helper
return (`descendTo` or null) does not distinguish:

- height-only recalculation;
- no rotation;
- single rotation;
- double rotation;
- recovery completion.

Do not implement `rotation → stop` yet. First validate the direction-qualified fast-path exit.

## Recommended first production experiment

Change only the pre-rebalance fast path:

```text
causal ascent (LEFT/RIGHT)
+ balanced current
+ actual height equals stored height
→ STOP
```

Keep all of these unchanged:

- seed-leaf ascent;
- stored-height correction and ascent;
- relation retries;
- same-node retry;
- heavy-child descent;
- marked rebalance;
- post-rebalance continuation scan;
- rotation behavior.

## Required tests

### Focused existing gate

```powershell
mvn -Dtest=AvlTreeConcurrencyInsertTest test
```

### Targeted cases

1. **Seed leaf still ascends:** first-child insertion must repair its parent.
2. **Second level with unchanged height stops:** once causal ascent reaches a balanced node whose height is unchanged,
   no higher repair iteration occurs.
3. **Height growth continues:** causal ascent must continue while each visited node's height increases.
4. **LL/LR/RR/RL rotations:** all remain valid.
5. **Descent recovery:** `descending=true` resets direction to `NONE` and must not trigger the new exit.
6. **Same-node retry:** `nextToBalance == current` must remain conservative.
7. **Concurrent insertion suite:** no final height, balance, parent, or ordering violation.

Use existing iteration hooks if available to assert visited cursors. Avoid production counters in the first patch.

## Benchmark hypothesis

Primary:

```text
parallel-create
single-create
```

Controls:

```text
parallel-replace
parallel-atomic-update
```

Expected signature:

- create improves if the current loop commonly ascends beyond the first unchanged-height ancestor;
- controls remain neutral;
- improvement may appear in both single and parallel create because fewer monitor/ownership acquisitions and height
  reads occur per inserted node.

Use the merge checkpoint and candidate as adjacent resolved hashes, duplicated for plausibility.

## Follow-up after experiment 1

If correct and beneficial, enrich rebalance results enough to analyze rotation termination. Useful semantic outcomes
would include:

```text
DESCEND_INVALID_CHILD
RETRY_CURRENT
ROTATED_HEIGHT_RESTORED
ROTATED_PROPAGATE
HEIGHT_REPAIRED_ASCEND
STOP_HEIGHT_UNCHANGED
```

Only add a formal enum/result field if the next optimization genuinely needs it.

## Instrumentation policy

Do not add broad instrumentation first.

If performance is neutral and we need frequency data, count only:

```text
seed ascent
causal height-changed ascent
causal height-unchanged stop
recovery direction NONE
heavy-child descent
post-rebalance stop/retry/ascend
```

Keep counters outside persistent node state and remove them before benchmark candidates.

## Final conclusions

1. The original unconditional `height unchanged → stop` proposal was wrong because repair begins at the inserted leaf.
2. `insertedAsOnlyChild` explains why repair is started only when publication may increase the target subtree height.
3. `incomingRepairDirection` distinguishes causal upward propagation from seed, retry, and descent states.
4. The first credible early exit is direction-qualified: LEFT/RIGHT plus balanced and unchanged current height.
5. Recovery and post-rebalance logic should remain untouched in the first experiment.
6. Rotation-based early exit remains a later, separate proof problem.

# Historical KI-AVL-001 evidence and correction of the early-exit hypothesis

## Evidence source

The historical KI-AVL-001 handoffs explain why locally plausible AVL termination rules are unsafe in this concurrent
repair protocol.

The eventual root cause was not simply stale height propagation or direction suppression. A concurrent rotation could
consume a heavy child or, for a double rotation, an inner grandchild that was temporarily AVL-invalid. The rotation
would then run outside its mathematical preconditions and could leave a height-consistent but unbalanced rotated-down
node. Neither active repair necessarily retained responsibility for that node.

The production fix therefore changed repair from a purely upward propagation loop into a convergence protocol:

```text
validate rotation inputs under their locks
→ if heavy child or inner grandchild is invalid, do not rotate
→ return that node as descendTo
→ make it the next ordinary repair cursor
→ later ascend through current again
```

## Meaning of `LocalRepairResult`

`LocalRepairResult` is not merely a container for an optimization-friendly next ancestor. It helps carry repair
responsibility across four qualitatively different transitions:

```text
ASCEND
RETRY_CURRENT
DESCEND_INVALID_ROTATION_INPUT
STOP_AFTER_LOCAL_CONVERGENCE
```

In particular, the `descending` bit existed to reset stale direction state after selecting a lower invalid node. The
returned `nextToBalance` may therefore represent recovery work created by a foreign concurrent operation, not the causal
path of the insertion that started this repair.

## Meaning of `incomingRepairDirection`

Historical documentation records that direction-based rotation suppression was removed and was ultimately a misdiagnosis
of KI-AVL-001. The current source still computes and passes `incomingRepairDirection`, but the actual balancing
conditions contain the former direction checks only as comments.

Therefore, `incomingRepairDirection` does not establish causal ownership of a height delta and must not be used as proof
for early termination.

This directly invalidates the attempted direction-qualified early exit.

## Why the failed early-exit experiment reproduced the old failure class

The experiment stopped after encountering a locally balanced node whose stored and actual heights matched. Under
concurrent repair, that local fact does not prove that all outstanding repair responsibility above or around the node
has converged.

The observed result was cascading stale heights and severe residual imbalance. This is consistent with the historical
defect class:

```text
local node appears height-consistent
but another node affected by overlapping publication/rotation
still requires repair responsibility
```

The key lesson is:

> Height consistency is not equivalent to completion of concurrent repair responsibility.

The repair loop currently acts as a distributed healing/convergence mechanism, not as a private sequential insertion
stack unwind.

## Consequence for early termination

Do not pursue early exit based on any bounded local predicate such as:

- current height unchanged;
- current and parent balanced;
- one rotation completed;
- one double rotation completed;
- incoming direction left/right;
- stored height equals actual height.

All of these facts can hold while another directly involved or moved node still needs repair.

A safe early-exit redesign would need an explicit, reliable ownership model for outstanding repair obligations. The
current protocol does not expose such a proof token.

## Revised next step

Retain conservative continuation. Shift the current branch from “fewer repair levels” to “less work per required repair
iteration.”

The safest first cleanup candidate is the direction machinery that historical documentation already identifies as dead
after direction suppression was removed:

```text
incomingRepairDirection
REPAIR_DIRECTION_NONE / LEFT / RIGHT
selectRepairContinuationDirection(...)
descending in LocalRepairResult
incomingRepairDirection parameters passed through repair/rebalance helpers
commented-out direction predicates
```

This should be treated as a clarity refactor first, not as a claimed performance optimization. Removing it would make
the actual continuation protocol easier to analyze:

```text
next node null    → stop
next node current → retry current
next node child   → descend recovery
next node parent  → ascend/converge
```

After that cleanup, analyze repeated calculations and duplicated validity checks while preserving every continuation
target.
