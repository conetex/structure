# Session Handoff: KI-AVL-001 — Validating Rotation Inputs Under Locks

**Date:** <DATE>
**Branch:** <BRANCH>
**Project:** `com-conetex-datastructures`
**Primary file:** `../../../../src/main/java/org/conetex`
**Status:** Root cause fixed, checks moved under locks, tests adapted.
Documentation and cleanup remain open.

---

## 1. Summary

**The defect:** A rotation is only height- and balance-correct if its inputs are
AVL-valid. Two nodes matter:

- the **heavy child** (`right` or `left`)
- for a double rotation additionally the **inner grandchild**
  (`right.left` or `left.right`) — it is the pivot and redistributes its
  subtrees onto `current` and the heavy child

Neither was validated before rotating. Under concurrency both can be
temporarily unbalanced: a published but not yet propagated insert, or a foreign
rotation below them. The rotation then ran on undefined input and left a node at
`|balance| >= 2` with a consistent stored height — and no repair took
responsibility for it afterwards.

**The fix:** Before rotating, check whether heavy child and inner grandchild are
valid. If not, do not rotate; descend to that node and repair it first. Both
checks run **under the locks of the nodes being checked**.

---

## 2. Implementation

### 2.1 Return channel

`rebalanceLeftHeavyLocked`, `rebalanceRightHeavyLocked`,
`rebalanceWithLockedChildren` and `lockChildrenAndRebalance` now return
`Node<K,V>`:

- `null` = rotation was performed, or none was needed
- non-null = **no rotation happened**; the repair must descend to this node

### 2.2 Heavy child check

In `rebalanceRightHeavyLocked`, as the first statement of the outer `try`, i.e.
after `rightLeft.lockWrite()` and `rightRight.lockWrite()`:

```java
int rl2 = heightOf(rightLeft);
int rr2 = heightOf(rightRight);
if (rl2 - rr2 > 1 || rl2 - rr2 < -1) {
    return right;
}
```

Mirrored on the left.

**Balance only, deliberately without a height term.** A stale stored height on
the heavy child does not affect the single/double rotation decision, which reads
the children's heights. And `recalculateHeightLocked()` fixes it during the
rotation anyway.

### 2.3 Inner grandchild check

In `rebalanceRightHeavyLocked`, inside the double-rotation branch, after
`innerLeft.lockWrite()` and `innerRight.lockWrite()`, immediately before
`rotateRightLeftLocked`:

```java
int gl = heightOf(rightLeft.left);
int gr = heightOf(rightLeft.right);
if (gl - gr > 1 || gl - gr < -1
        || Math.max(gl, gr) + 1 != rightLeft.height) {
    lockedRecheckDescendCount.incrementAndGet();
    return rightLeft;
}
```

Mirrored on the left with `leftRight`.

**Here the height term is included.** The inner grandchild is the pivot; its
subtrees are redistributed onto `current` and the heavy child, so a stale height
can misplace them.

### 2.4 Repair loop

```java
Node<K, V> descendTo = lockChildrenAndRebalance(parent, current, incomingRepairDirection, "i");
...
if (descendTo != null) {
    descending = true;
    nextToBalance = descendTo;
} else if (actualCurrentHeight != current.height
        || actualCurrentBalance > 1 || actualCurrentBalance < -1) {
    nextToBalance = current;
} else {
    // existing cascade currentParent -> parent -> null
}
```

At the end of the loop body:

```java
if (descending) {
    incomingRepairDirection = REPAIR_DIRECTION_NONE;
} else if (nextToBalance != null) {
    // existing direction derivation
}
```

### 2.5 Why this is lock-safe

Nothing is repaired inside the rotation. The node becomes an ordinary `current`
of the next loop iteration, where `parent` is re-derived from `current.parent`,
locks are taken in the established order, and `isDirectChild(...)` is validated.
If a foreign thread moved the node in the meantime, the existing
`PARENT_RELATION_RETRY` path applies. No new lock order, no deadlock risk,
termination bounded by tree height.

The descent happens **before** the rotation: topology is unchanged, the target
is a direct descendant of `current`, and the subsequent ascent necessarily
passes through `current` again.

---

## 3. Empirical evidence for the TOCTOU windows

Before the move, both checks were performed unlocked in
`rebalanceWithLockedChildren`. Instrumentation at the locked position recorded
how often the unlocked precheck reported "valid" while the node was already
invalid by the time its lock was acquired — per run of 128,000 inserts:

| Check | Hits per run |
|---|---|
| inner grandchild | 10–50 |
| heavy child | 0–10, median 2–3 |

For the heavy child roughly 40 % of those were stale height with correct
balance only — hence restricting that check to balance.

The unlocked prechecks were removed afterwards.

---

## 4. Separate change: direction suppression removed

Already committed: <COMMIT-HASH-OR-DESCRIPTION>

The conditions `incomingRepairDirection <= REPAIR_DIRECTION_NONE` and
`>= REPAIR_DIRECTION_NONE` in `rebalanceWithLockedChildren` were dropped.

**Not correctness-relevant.** With the preconditions in place, no balance errors
occurred with or without suppression. It still produces temporarily invalid
nodes, but nobody rotates through them anymore.

**Rationale for removing it:**

- `KI-AVL-003` (stale direction) becomes moot
- one concept and one state field less in the repair loop
- its original purpose is architecturally unreachable: the repair walks
  `current.parent` on the *current* path and inevitably meets foreign nodes
- performance was not an argument, see section 6

---

## 5. Correction of an earlier misdiagnosis

`solvedKI001-CONCURRENT_RIGHT_LEFT_ROTATION.md` and earlier session
notes named direction suppression as the root cause. **That is wrong.** It was
only one source of temporarily invalid nodes; the second one (published but not
propagated insert) exists independently.

Only validating the rotation inputs fixed the defect. Removing suppression
merely broke the deterministically reproduced path — the production failures in
Multi3 persisted.

An earlier approach that collected residual imbalance **after** the rotation was
also discarded. It treated the symptom.

These corrections belong in the known-issue document.

---

## 6. Performance

### Topic1TraversalStateBenchmark

<INSERT MEASUREMENTS>

### AvlTreePerformanceTest

<INSERT MEASUREMENTS>

### Assessment of direction suppression

Four runs per variant showed alternating signs, including the single-threaded
scenario where suppression can hardly ever apply. The ±5–10 % are therefore
noise. The only directly comparable pair (64T, 4M ops, keyRange 400k, no
prefill) showed −19 % for the variant without suppression in Topic1 S3, but only
−7 % in AvlPerf.

**No regression against the baseline.** That was the requirement.

---

## 7. Test status

### New tests

<INSERT LIST, e.g.:>
- `repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt`
- `repairDescendsToInvalidHeavyChildBeforeRotatingAtAncestor`
- `repairFromLeftChildStillRotatesRightHeavyParent`
- `randomizedStressFindsConcurrentInvariantViolations`

### Removed tests

<INSERT LIST, e.g.:>
- `foreignRotationBetweenSuppressedAttemptAndRetryReevaluatesMovedNode` —
  characterized the window between a direction-suppressed attempt and the
  unrestricted retry; that window no longer exists. Remaining content is covered
  by `foreignRotationCanMoveAndBalanceSelectedOuterParentBeforePausedRepairResumes`.

### Renamed tests

<INSERT LIST>

### Recurring repair patterns

Two patterns appeared in almost every adapted test.

**Invalid starting tree.** Hand-built trees violated the heavy-child invariant.
What used to be harmless now correctly leads to a descent instead of a rotation.
Rule of thumb: for every node where a test expects a rotation, the heavy child
and — for a double rotation — the inner grandchild must satisfy

```
|balance| <= 1
max(leftHeight, rightHeight) + 1 == height
```

Typical fix: add one missing child so the heavy child is balanced.

**Pinned tree shape.** Assertions such as
`assertEquals(20, map.rootSentinel.right.key())` fix one specific valid AVL shape.
Under concurrency several valid shapes are possible depending on when heights
were propagated. Replace with shape-independent checks:

```java
assertStoredHeightsMatchActualHeights(map.getInternalRootForTest());
assertNoBalanceFactorTwo(map.getInternalRootForTest());
```

### HookObserver

Interleaving tests pause via hooks. If a hook never fires because the code path
disappeared, `awaitOrFail` only reports a timeout — indistinguishable from a
deadlock. `HookObserver` records every hook invocation and, on timeout, reports
what was observed instead of the expected condition.

Two pitfalls when wiring it up:

- do **not** filter the `record(...)` call by thread; the filter would hide
  exactly the cases of interest
- if an assertion inside the hook throws, the latch is never counted down;
  wrap it and call `recordMatchFailure(...)` before rethrowing

---

## 8. Known remaining gap: balance detection

`RotationInvariantDetector` in `AvlTreeConcurrencyInsertTest` checks, inside
every rotation and under its locks, that each participating node has a stored
height consistent with its children.

**It deliberately does not check balance.** A single rotation may legitimately
leave a node at `|balance| >= 2` if it started at `>= 3`; the repair loop
corrects this in a following iteration. Three attempts to formulate a predicate
that separates such legal intermediate states from the KI-AVL-001 failure class
all produced false positives.

The KI-AVL-001 node had `storedHeight == actualHeight` and `balance == -2`. The
detector in its current form would **not** have found it.

There is currently no early indicator for that failure class without false
positives. The remaining safeguards are the production-side preconditions and
`validateTree()` after a run.

---

## 9. Open items

1. Remove remaining instrumentation (`System.err.println` with `RECHECK` or
   `WORSE`), or convert to counters.
2. Add a second counter for heavy-child descents next to
   `lockedRecheckDescendCount`.
3. Update `KI-AVL-001-...md`: correct the root cause, record the misdiagnosis
   from section 5, mark as fixed.
4. Clean up dead parameters in a separate commit: `incomingRepairDirection` and
   `info` in `lockChildrenAndRebalance` / `rebalanceWithLockedChildren`.
5. Increase confidence: run Multi3 100+ times, ideally on different hardware.
   The failure distances observed before the fix (1, 7, 25, 36 runs) are in the
   same order of magnitude as the ~10 runs verified so far, so the current
   evidence is encouraging but not conclusive.
6. `KI-AVL-002` (possible double unlock in invariant-mismatch branches) remains
   untouched and open.
7. Consider whether the inner-grandchild check also works with balance only, as
   the heavy-child check now does. The argument is less obvious there because of
   the `middleLeft`/`middleRight` redistribution — worth its own measurement
   cycle if the descent rate ever becomes a concern.

---

## 10. Methodological notes

Two lessons from this session that are worth keeping.

**Run counts are not a progress metric.** Failure distances of 1 → 7 → 25 → 36
runs looked like improvement but are indistinguishable from noise for a
geometrically distributed quantity sampled once. Several hypotheses were
evaluated on that basis and may have been judged wrongly. Use medians over
multiple runs per variant.

**Ring-buffer tracing was useless for Multi3.** `repairTrace` holds 131,072
events, `rotationTrace` 16,384; with millions of inserts across 42 sub-runs the
buffers are overwritten long before validation. Also, `traceRotation(...)` is
only called from `rotateRightLeftLocked`, so left-right and single rotations
never appear at all. Only `FAILED_NODE` and `PARENT_CHAIN` were usable, because
they read the tree directly at failure time.

**Targeted before/after instrumentation found the bug in two runs**, after
tracing and hypothesis-guessing had produced nothing for days. The decisive
output was a single line:

```
WORSE-R key=32465 before=2 after=3 right=32476 rightHeight=5 rl=4 rr=3
        doubleRotation=true curL=3 curR=0 curParent=32470
```

From it: the heavy child was valid, so the heavy-child precondition had worked;
the inner grandchild had height 4 with children 0 and 3, i.e. balance −3 with a
*consistent* stored height. No height check could have caught it.

When instrumenting, be careful where the measurement reads. An earlier variant
measured after the rotation helpers had released their descendant locks in
`finally`, which produced impossible values such as `curL=4` below a pivot of
height 2. Those were measurement artifacts, not defects.

---

## 11. Validation order before committing

1. `mvn compile`
2. `AvlTreeTest`
3. `AvlTreeConcurrentInsertRotationInterleavingTest` — complete
4. `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3`, repeated
5. `b_concurrentMapInsertKeepsAllKeys`, `bc_concurrentMapSizeInvariants`
6. `Topic1TraversalStateBenchmark`, paired against the previous state
7. `AvlTreeImplementationsPerformance`

Useful commands:

```powershell
mvn '-Dtest=AvlTreeConcurrencyInsertTest#a1_concurrentMapInsertSharedQueueHighParallelFastMulti3' test

mvn '-Dtest=Topic1TraversalStateBenchmark' '-Dtopic1.scenarios=S3_PARALLEL_HIGH_CONTENTION,S4_PARALLEL_HIGH_CONTENTION_PREFILLED' test
```

Capturing stderr to a file:

```powershell
mvn '-Dtest=...' test 2>&1 | Tee-Object -FilePath run.log
```

Surefire also writes the full output to
`target/surefire-reports/<TestClass>-output.txt`.

---

## 12. Local artifacts, do not commit

```text
do_not_lock_on_balance___.patch
local-repository/
AvlTree2mfr2.java.cleanup-backup
trace.log
trace-relevant.log
run.log
```

The benchmark harness and `../../../legacy/BENCHMARK_TOPIC1.md` are versioned intentionally.

---

# What remains unresolved?

The broader direction-policy change also remains: incoming repair direction no longer restricts which heavy-side rotation can execute. The new checks improve local validation but do not independently justify that policy change

## One nuance to think of: the optimization is not applied consistently yet

Although the new helper-level recheck ignores a stale heavy-child height, the earlier check in rebalanceWithLockedChildren(...) still contains:

Math.max(rl, rr) + 1 != right.height

and the symmetric condition for left. If this earlier test detects a stale stored height, it returns the heavy child before the new helper-level logic is reached.

Therefore:

the new comment says that descending for a merely stale heavy-child height is unnecessary;
but the caller still performs exactly that descent.

This is not a correctness defect. It is conservative behaviour. It means only that one claimed optimization has not actually been implemented end to end.

Because you report unchanged performance, I would not broaden the PR merely to remove that redundancy. For this bug fix, the conservative caller check is safer than weakening it without a dedicated stale-height proof and test.

# Code-review findings

## Required before merge

- Run the complete deterministic interleaving suite:

  ```powershell
  mvn "-Dtest=AvlTreeConcurrentInsertRotationInterleavingTest" test
  ```

- Confirm that the deterministic test for the locked inner-grandchild branch actually increments `lockedRecheckDescendCount`.

- Add or identify a deterministic test for the new heavy-child helper recheck. The test should prove that:
    1. the heavy child becomes invalid after the earlier assessment;
    2. the helper-level locked recheck detects this;
    3. no rotation is performed through the invalid child;
    4. repair continues at the heavy child with `REPAIR_DIRECTION_NONE`;
    5. the final tree has correct parent links, stored heights, BST ordering, and AVL balance.

- Confirm that no test leaves static hooks or counters contaminated between test methods. In particular, reset or clear:
    - rotation counters;
    - `lockedRecheckDescendCount`;
    - `ChildPublishedTestHook`;
    - `LocalRebalanceCompletedTestHook`;
    - `RepairContinuationSelectedTestHook`;
    - `RotationCompletedTestHook`.

- Remove or resolve the top-level `TODO: remove System.err.println` before treating the implementation as production-ready. The repair path still contains diagnostic output such as:
    - `WORSE-L`;
    - `WORSE-R`;
    - lock-ownership diagnostics;
    - `this can not happen` / `this can not be` branches.

  Expected invariant violations should preferably throw a specific exception in test or debug mode. Production code should not silently continue after detecting a supposedly impossible structural state.

## Recommended cleanup

- Replace the long German explanatory block in `rebalanceLeftHeavyLocked(...)` with the concise English explanation already used in the symmetric right-heavy method.

- Remove the commented-out obsolete early inner-grandchild checks after the deterministic tests confirm the new locked-check structure.

- Rename `lockedRecheckDescendCount` to:

  ```java
  lockedInnerGrandchildRecheckDescendCount
  ```

  The current counter records descent caused by the inner-grandchild recheck, but not descent caused by the newly introduced heavy-child recheck.

- Add a separate counter or test hook for the new heavy-child branch, for example:

  ```java
  private static final AtomicInteger lockedHeavyChildRecheckDescendCount =
          new AtomicInteger();
  ```

  Alternatively, report an explicit reason through a test hook:

  ```text
  LOCKED_HEAVY_CHILD_BALANCE_RECHECK
  LOCKED_INNER_GRANDCHILD_RECHECK
  ```

- Extract the repeated validity expressions into named helpers, for example:

  ```java
  private static boolean isBalanced(Node<?, ?> node) {
      return Math.abs(heightOf(node.left) - heightOf(node.right)) <= 1;
  }

  private static boolean hasCorrectStoredHeight(Node<?, ?> node) {
      return node.height
              == Math.max(heightOf(node.left), heightOf(node.right)) + 1;
  }
  ```

  This makes the deliberate distinction between **balanced** and **stored height correct** explicit during review.

- Clarify the comment around the helper-level heavy-child check. The caller still conservatively descends when the heavy child has a stale stored height, while the helper deliberately rechecks only balance. A precise comment would be:

  ```java
  /*
   * Under this complete lock set, only the heavy child's balance must
   * be rechecked. A stored-height mismatch is checked conservatively
   * by the caller and need not be repeated here.
   */
  ```

## Suggested merge gate

Merge 3a3 only when all of the following are true:

- [ ] The complete deterministic interleaving suite is green.
- [ ] A deterministic test proves execution of the locked inner-grandchild recheck.
- [ ] A deterministic test proves execution of the new locked heavy-child recheck.
- [ ] Final parent links, BST ordering, stored heights, and AVL balance are asserted in those tests.
- [ ] Static hooks and counters are reset reliably between tests.
- [ ] The broader concurrency and rotation suites are green.
- [ ] Repeated stress runs complete without timeout, worker exception, or invariant violation.
- [ ] Diagnostic `System.err.println` statements are removed, converted to controlled debug logging, or replaced by explicit invariant failures where appropriate.
- [ ] Obsolete commented-out code is removed.
- [ ] The reported unchanged performance is documented with the benchmark configuration and comparison results.


