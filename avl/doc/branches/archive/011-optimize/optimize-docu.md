# Deviation Analysis: Insert/Repair in `AvlTree` Versus the Goal of "Shortest Repair Path, Fewest Retries"

> Companion document to [`optimize.md`](optimize.md). This describes the **current state** and rationale; the measures
> are in `optimize.md`.

## 0. State and Labels

- Code state: `../../../../src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java`, branch
  `011-optimize`, HEAD `86032bb` ("feat: added synchronized to repair path"). All line numbers refer to this state.
- Files reviewed:
    - `AvlTree2mfr2.java`;
    - `AvlTreeConcurrentInsertRotationInterleavingTest.java` and its associated hooks in
      `InstrumentedAvlTreeSupport.java`;
    - all Markdown files in the project except `summary.md`.
- Labels:
    - **[Code]**: verified against source code;
    - **[Docs]**: recorded in project documentation;
    - **[Hypothesis]**: inferred, not yet measured or verified by a test.
- For the current revision, there are **no measurements** of retry, root-restart, or repair-path frequencies.
    - The only profile (VisualVM, `../../../legacy/SESSION_HANDOFF_2026-10-24.md` §6) predates local recovery, stable
      ownership, and the KI001 fix.
    - Frequency statements are therefore hypotheses (see `optimize.md`, Phase 0).

## 1. Reference Model (Target)

### 1.1 Sequential Insertion: Critical Node S

According to Knuth (TAOCP vol. 3, 6.2.3, Algorithm A), let S be the lowest node on the search path with balance ≠ 0.

- All path nodes below S have balance 0 and grow by 1.
- At S, the change is either **absorbed** (insertion into the shorter subtree: balance → 0, height unchanged),
  or **exactly one** single or double rotation restores the subtree to its previous height.
- Nothing changes above S.

The ideal repair path therefore runs from the new leaf to S (plus a check of S's parent) and contains at most one
rotation. It can already be determined during descent.

### 1.2 Concurrent Traversal: When Is a Position Valid?

A traversal position "node X for key k" is valid exactly when k lies in X's key range. Rotations change ranges as
follows:

| Role in rotation                               | Single rotation | Double rotation              | Range               | Child pointers are written | `downRotationGeneration++` [Code] |
|------------------------------------------------|-----------------|------------------------------|---------------------|----------------------------|-----------------------------------|
| P (outer parent)                               | stays           | stays                        | unchanged           | yes (one pointer)          | no                                |
| C (rotated node)                               | moves down      | moves down                   | **shrinks**         | yes                        | yes (1012, 1056, 1110, 1164)      |
| H (heavy child)                                | moves up        | becomes a child of the pivot | grows / **shrinks** | yes                        | double rotation only (1103, 1160) |
| Pivot (inner grandchild)                       | –               | moves up                     | grows               | yes                        | no                                |
| Transfer subtree (`H.inner` or pivot children) | parent changes  | parent changes               | unchanged           | no                         | no                                |
| Light child of C, outer grandchild `H.outer`   | stays           | stays                        | unchanged           | no                         | no                                |

Consequences:

- A position becomes invalid only if **its own node shrinks**. That is exactly what `downRotationGeneration` indicates.
    - The name is slightly misleading: H does not move down in a double rotation, but its range still shrinks. The code
      correctly increments the generation there.
- An ascent, transfer, or change to a sibling or parent leaves a traversal in progress valid.
- This is the rule for Goal 5: an insert may continue at a node as long as it has not been rotated down (shrunk).
  Otherwise, it would skip the node rotated upward that a later insert of the same key would visit.

### 1.3 Retry Classification

| Klasse | Bedeutung                                               | Bewertung                                                 |
|--------|---------------------------------------------------------|-----------------------------------------------------------|
| N      | Current node's range has shrunk                         | necessary                                                 |
| W      | Node is currently in a write window (odd version)       | local wait; unavoidable, but should be brief              |
| U3     | Version changed even though no pointer or range changed | unnecessary (Goal 3)                                      |
| U5     | Actual pointer change that does not affect the position | unnecessary (Goal 5)                                      |
| R      | Recovery finds no anchor → restart at the root          | Goal 1; necessary only if all known ancestors have shrunk |

## 2. Current State: Insert Path

### 2.1 Flow [Code]

| Step       | Lines     | Action                                                                                          | On failure                                                      |
|------------|-----------|-------------------------------------------------------------------------------------------------|-----------------------------------------------------------------|
| Root start | 1497–1508 | Is the `rootSentinel` version even? Is it unchanged after reading `rootSentinel.right`?         | Restart outer loop (`retryRootBusy`, `retryEdgeChanged`)        |
| Empty tree | 1510–1523 | `lockStructureWrite(rootSentinel)`, ValueFactory, publication                                   | Restart                                                         |
| 1          | 1537      | Is `current`'s version odd?                                                                     | Spin at same node (`retryNodeBusy`)                             |
| 2          | 1544      | Is the expected parent's version unchanged?                                                     | Recovery, otherwise root restart                                |
| 3          | 1559      | Is the edge bidirectional between parent and `current`?                                         | Recovery, otherwise root restart                                |
| 4          | 1574–1577 | Read `cmp`, child, and its generation                                                           | –                                                               |
| 5          | 1581      | Is `current`'s version unchanged?                                                               | Same generation: retry same node; otherwise recover from parent |
| 6          | 1599      | Is the parent version still unchanged?                                                          | Recovery, otherwise root restart                                |
| 7          | 1614      | `cmp == 0`: replace or update the value                                                         | –                                                               |
| 8          | 1624      | Descend                                                                                         | –                                                               |
| 9          | 1636      | `lockStructureWrite(current)`, version becomes odd                                              | –                                                               |
| 10         | 1639      | Version == value read + 1?                                                                      | Same generation: retry same node; otherwise recover from parent |
| 11         | 1658      | Are parent version and edge unchanged?                                                          | Recover from parent                                             |
| 12         | 1675      | Is the target edge still empty?                                                                 | Retry same node                                                 |
| 13         | 1680–1693 | `insertedAsOnlyChild`, **ValueFactory**, publication, then repair or local height recalculation | –                                                               |

### 2.2 What the Checks Protect—and When They Trigger Unnecessarily

| Check                                      | Actual purpose                                               | Triggers unnecessarily when                                                                                                                                                                                                                    |
|--------------------------------------------|--------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `current` odd (1537)                       | Consistent reads of child pointers                           | Lock-only markings (3.2) and marked windows with waits (2.3) → inflates W                                                                                                                                                                      |
| Parent version (1544, 1599, 1658)          | Proxy for "`current` has not shrunk since the edge was read" | **Any** parent version bump: rotation on its other side, parent locked as light child/outer grandchild/transfer, publication on its other edge, failed publication there, marking for height correction or descent only, parent ascent → U3/U5 |
| Bidirectional edge (1559, 1659)            | Same proxy                                                   | `current` moved up (H in a single rotation: `C.left != H`) or was transferred (range unchanged) → U5                                                                                                                                           |
| Re-read `current` version (1581)           | Child pointer was read during the write window               | Lock-only bumps on `current` → U3 (cheap: retry same node)                                                                                                                                                                                     |
| Publication: version == v + 1 (1639)       | Target unchanged since it was read                           | Change to the **other** edge, lock-only bump by repair, failed publication attempt by another insert → U3/U5                                                                                                                                   |
| Revalidation before `cmp == 0` (1581–1612) | –                                                            | A found key that is always valid without deletion (KI005) → U3/U5                                                                                                                                                                              |

**Key finding [Code].** The exact criterion is already available but is not used:

- `childDownRotationGeneration` is read at the parent within its version window (1576) and carried as
  `expectedCurrentDownRotationGeneration`.
- The regular step does **not** check it; it is checked only in error branches (1583, 1641) and during recovery.
- Instead, the regular step uses the coarse proxy "parent version + edge".

### 2.3 What Happens in Odd Windows [Code]

- **Publication:** The window spans from `tLockStructureWrite` (1636), through validation, the **custom ValueFactory**
  (`Node.create`, 1681), and publication, until unlock (`rebalanceRepairWithWriteLocksParentUnlock`, 360, or `finally`).
    - User code therefore runs inside the write window.
    - The interleaving tests rely on this: "A blocking ValueFactory pauses an insert after the insertion target has been
      write-locked" (class Javadoc).
- **Marked repair iteration:** P and C are marked (490/491) **before** `lockChildrenAndRebalance` acquires locks through
  `tLockStructureWrite`:
    - children (539–560),
    - children of the heavy child (667–686, 793–810),
    - pivot children (725–744, 846–865).

  Each acquisition can block (`wait()`), for example on an insert inside its ValueFactory. P and C remain odd until
  493/494.
- **Consequence:** Write windows contain blocking waits and user code.
    - Traversals spin there (`retryBackoff`: `onSpinWait`, with `yield` every 64 attempts).
    - Recovery discards odd anchors (2.4).

### 2.4 Recovery and Root Restart [Code]

- `findRecoveryAnchor` (1442) checks at most four candidates: current, parent, grandparent, and great-grandparent (in
  some branches without current).
- `tryCreateRecoveryAnchor` (1409–1440) discards:
    - `null` and **`rootSentinel`**;
    - **odd candidates**;
    - candidates with a changed generation;
    - candidates with an odd parent or inconsistent edge.
- A candidate with unchanged generation—and thus a valid range—is discarded only because it is currently odd. Result: R
  instead of W.
- Effect of a marked repair iteration with lock set {P, C, L, R, LL, LR, possibly pivot children}:
    - A traversal validating within the lock set or one level below typically finds **only odd candidates** →
      `continue retryInsertAtRoot`.
    - Example: iteration at the actual root (parent = `rootSentinel`):
        - `rootSentinel` is odd, so new inserts spin in `retryRootBusy`;
        - traversals at depths 1–4 (up to 5 for a double rotation) on the heavy side restart at the root and continue
          spinning there.
- After the window, versions become even again and local recovery succeeds.
- R therefore concentrates around write windows. Their length (2.3) and breadth (3.2) are the main drivers.

## 3. Current State: `structureVersion`

### 3.1 All Increment Locations [Code]

| Location                                         | Lines        | Called for                                                                                                                                                           | Does topology change?                                                                   |
|--------------------------------------------------|--------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------|
| `tLockStructureWrite` (`waitForWriteLock(true)`) | 138–170, 185 | publication target (1636), `rootSentinel` on first insert (1513), children L/R (539–560), heavy-child children (667–686, 793–810), pivot children (725–744, 846–865) | only: target on successful publication, H during rotation, pivot during double rotation |
| `lockedMarkStructureOn`                          | 207; 490/491 | P and C in each marked iteration                                                                                                                                     | only when a rotation is actually performed                                              |
| `lockedMarkStructureOff`                         | 226; 493/494 | P and C                                                                                                                                                              | –                                                                                       |
| `unlockStructure`, if odd                        | 246          | each release of marked ownership                                                                                                                                     | –                                                                                       |

### 3.2 Lock-Only Bumps: Assumption Confirmed

The version increases by 2 without any child pointer or range changing:

1. **Failed publication** (1639/1658/1675 → `continue`): lock and unlock. Traversals with this node as parent fail too—a
   cascade.
2. **Marked iteration without rotation** (height correction only or descent to invalid rotation input): P and C.
   Children are also locked with a bump here, just to read their heights.
3. **Light child of C:** always; its links never change.
4. **Outer grandchild (`H.outer`):** always.
5. **Transfer subtree** (`H.inner` in a single rotation, pivot children in a double rotation): Only its `parent` pointer
   changes. Readers are already protected by marking the old parent, whose child pointer changes.
6. **All children and grandchildren** when the result is descent or "no rotation".

Per marked iteration:

- Up to eight nodes are bumped (P, C, L, R, LL, LR, and two pivot children).
- A single rotation needs P and C (plus H conservatively); a double rotation needs P, C, H, and the pivot.

Origin [Docs]: Version-silent stable ownership was introduced for repair-parent and -current (`..`). Children and
grandchildren retained `tLockStructureWrite` from the earlier write-lock design.

### 3.3 Earlier Attempt to "Version Only Actual Pointer Changes"

[Docs] `../../../legacy/SESSION_HANDOFF_2026-10-24.md` §7:

- Structure phases were placed only around publication and the four rotations.
- Result: balance error ("Node 300: left height = 2, right height = 0"); the change was fully reverted.
- Conclusion at the time: "A rebalance write lock does not only stabilize edges. Its odd version also prevents parallel
  inserts from traversing the same area while height and balance decisions are being made."

Interpretation [Hypothesis]:

- The attempt predated the KI001 fix (2026-11-13).
    - KI001 produces exactly this class of error: balance errors with consistently stored heights.
    - The error occurred sporadically at the time (after 1, 7, 25, and 36 runs).
- More concurrent traversal through repair regions increases the number of "published-not-propagated" states and
  therefore the rate of this then-unhandled error.
- Repair now makes decisions only using locked, stored heights. An insert never directly changes stored heights and
  publishes only under exclusive ownership of the target. A traversing insert therefore cannot corrupt an ongoing
  decision.
- The 2026-10-24 conclusion is therefore **not transferable without verification**, but is not disproven either.
  `optimize.md` calls for targeted revalidation.

## 4. Current State: Repair Path

### 4.1 Loop [Code]

`rebalanceRepairWithWriteLocks` (352) releases the publication target (360) and starts
`rebalanceRepairWithWriteLocksImpl` (380) at the **new leaf**. Each iteration:

1. `synchronized(parent)`, `lockStructureStable(parent)`, validate relationship;
2. `synchronized(current)`, `lockStructureStable(current)`, validate relationship;
3. choose fast path or marked path;
4. choose continuation, release ownership and monitors.

**Seed iteration:** The first iteration (leaf, target) is always the fast path (height 1 < 3) and only transfers to the
target. That is a full iteration (2 monitors, 2 stable locks) for a known result.

### 4.2 The Fast Path Always Ascends [Code 479–488]

- Condition: calculated height < 3, or stored height == calculated height and balanced.
- Result: `return new LocalRepairResult<>(parent, null, false)`, i.e. **unconditional ascent**.
- Only the marked path can stop (506, 510), when the parent is consistent after local work.
- Consequence: once a repair reaches a consistent node, it continues to the actual root. The final iteration is (root,
  `rootSentinel`); the loop then ends through `isOverRoot()`.

When does this already happen sequentially? Exactly when the absorbing node U is the **parent of the publication target
T**:

- T grows from 1 to 2 in the fast path (calculated height 2 < 3, without checking the parent).
- U is visited as `current` and is consistent if T's sibling S has height 2.

```text
        U (h=3)                 Insert under T:
       /       \                T: 1 → 2  (Fast Path, ascends)
   T (h=1)     S (h=2)          U: max(2,2)+1 = 3 = gespeichert → konsistent
               /   \               → Fast Path → ascends → … → root
             …      …
```

- If a higher node absorbs the change or is rotated, the marked iteration checks the parent under lock and stops.
- Current iterations: seed + T + U + fast-path ascents from U's depth, i.e. O (log n) instead of O (1).
    - With 200,000 keys (benchmark size), this is roughly 15–20 additional iterations per affected insert (estimate).
- Each iteration acquires a monitor and stable ownership; the last acquires those of `rootSentinel` and the root.
    - Repair runs are thereby serialized at the root [hypothesis: relevant for `parallel-create`; needs measurement].

### 4.3 Marked Path [Code 490–512]

- Entered when the calculated height is ≥ 3 and (height changed or unbalanced).
- Marks P and C before each lock acquisition (3.2).
- Outcomes: height correction only, descent to invalid H/pivot (KI001), or rotation.
- Continuation, in this order:
    1. Descent → invalid input;
    2. `current` is open → retry `current`;
    3. Live parent is open → live parent;
    4. Live parent == parent → stop;
    5. Parent is open → parent;
    6. Otherwise stop.
- After a rotation, the following are checked:
    - C – still locked itself, but its children are no longer locked;
    - the new local root L – no longer locked because `lockChildrenAndRebalance` has already returned.

  These are effectively unlocked "helper" checks for another operation. Only P is checked under lock.
- Stopping after a rotation is possible (L and P are consistent). Without interference, this gives "one rotation, then
  stop".

### 4.4 Why "At Most One Rotation per Insert" Does Not Hold

- **Publication before repair:** A new leaf is visible before heights are propagated (test
  `repairDoesNotLosePublishedHeightIncreaseBeforePropagation`). Other repairs see partially propagated states.

1. **Rotation using stale heights:** `waitingRepairUsesStaleHeightForDoubleRotationClassification` shows a double
   rotation based on a stale height, followed by another rotation from the insert's repair.
2. **Adopted work:** Descent to invalid H or pivot (KI001) fulfills an obligation belonging to another repair that is
   still running.
3. **"Healing" test contract:** Several tests start repairs on artificially damaged trees that no single insert can
   produce:
    - `repairDescendsToInvalidInnerGrandchildInsteadOfRotatingThroughIt`: root 20 starts with balance −4.
    - `repairDescendsToInvalidHeavyChildBeforeRotatingAtAncestor` and `repairFromLeftChildStillRotatesRightHeavyParent`:
      node 50 starts with balance +3.
    - `AvlTreeConcurrencyRotationAnalyseTest` builds with `skipRepair` and then repairs random nodes.
    - `AvlTreeConcurrencyInsertWithRotationStressTest` runs with imbalance threads.
    - `AbortAfterPublication` and `AbortLowerRepairBeforeAncestor` deliberately drop obligations and expect other
      repairs to fulfill them.

   These tests require "Shared Convergence", i.e. unconditional ascent. It is therefore not merely an implementation
   detail, but **part of the tested contract**.

### 4.5 Obligation Leaks: Explanatory Hypothesis for KI003

**Definition.** Anyone who writes a node X's height or child pointer must check X's parent under lock or continue there
(an "obligation"). A **leak** is such a write without passing on the obligation.

**L1 – Second-child shortcut (1690–1693) [Code].** `recalculateHeightLocked()` can change T's height without starting a
repair.

```text
        U (h=3)
       /       \
   T (h=2)     S (h=2)
   /
  A (h=1)
```

1. Insert X publishes below A. Its repair raises A to 2 and pauses between iterations (A done, T not yet).
2. Insert Y publishes `T.right`. Since `insertedAsOnlyChild == false`, it calculates `T.h = max(2,1)+1 = 3`—without
   repair.
3. Repair X reaches T: stored 3 == calculated 3, balanced → fast path.
    - Today: ascends, and U is corrected.
    - With early exit: stops; U remains at 3 instead of 4.

**L2 – Height written before descent (584 before `return left/right`) [Code].**

- `rebalanceWithLockedChildren` writes `current.height` before deciding to descend; continuation proceeds downward.
- If another operation later makes C consistent again (e.g. its light side grows), no one sees C's height change that
  should have propagated to P.

**L3 – Rotation plus retry at `current` (499) [Code].**

- After a rotation, P has a new child pointer; interference may have changed the subtree height.
- If C is still open, C is retried; P is not checked in this iteration.
- If correcting C does not change its height, L is consistent—and no one checks P again.

**Common cause: a single cursor.** `LocalRepairResult` carries exactly one target. Parallel obligations (C and P; H and
C's parent) are lost.

**The safety net.** Unconditional ascent in the fast path later picks up lost obligations: every subsequent run through
these nodes continues to the root and finds stale heights.

- For L2, such a run is even guaranteed because an invalid H implies a repair is still running below H.
- A local early exit removes this safety net. This is consistent with the KI003 symptoms: "stale heights and severe
  residual imbalance".
- [Hypothesis; verify with deterministic tests, see `optimize.md`, Option A.]

### 4.6 Cost per Iteration [Code]

- Each iteration: 2 monitor entries, 2 stable acquisitions through its own `wait/notifyAll` path, 2 relationship checks,
  height reads.
- Marked path additionally: 2 mark-ons, up to 6 more lock acquisitions with version bumps, corresponding unlocks, 2
  mark-offs.

## 5. Deviation Matrix

| #   | Deviation                                                             | Goal | Effect                                                       | Cause                                                                                                             | Code                    |
|-----|-----------------------------------------------------------------------|------|--------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------|-------------------------|
| A1  | Version bump without a change                                         | 2, 3 | Unnecessary traversal and publication retries, root restarts | Children/grandchildren use `tLockStructureWrite`; P/C marked before decision; failed publication under write lock | 490, 539–865, 1636      |
| A2  | Write windows contain waits and user code                             | 1, 3 | Long spins, discarded anchors                                | Marking before lock acquisition; ValueFactory under write lock                                                    | 490, 1681               |
| A3  | Parent version and edge used as a proxy for range                     | 5    | Retries on irrelevant changes                                | Traversal design                                                                                                  | 1544, 1559, 1599, 1658  |
| A4  | Publication requires unchanged version                                | 3, 5 | Retries on changes to the other edge                         | Validation by version instead of generation + edge                                                                | 1639                    |
| A5  | Recovery discards odd anchors; max. 4 levels; `rootSentinel` excluded | 1    | Root restarts instead of local waits                         | Anchor validation by parity and parent                                                                            | 1409–1440               |
| A6  | Fast path always ascends                                              | 4    | O(log n) iterations, root hotspot                            | Safety net for obligation leaks                                                                                   | 479–488                 |
| A7  | Seed iteration at the leaf                                            | 4    | +1 iteration per repair                                      | Uniform loop entry                                                                                                | 352–381                 |
| A8  | Obligation leaks; single cursor                                       | 4    | Prevents early exit (KI003)                                  | Height/pointer writes without obligation propagation                                                              | 584, 496–512, 1690–1693 |
| A9  | Repair on partially propagated states; adoption                       | 4    | > 1 rotation per insert, descents                            | Publication before repair (architecture)                                                                          | –                       |
| A10 | `cmp == 0` revalidated like a descent                                 | 3    | A few unnecessary retries                                    | Check ordering                                                                                                    | 1581–1614               |

## 6. Intentional Mechanisms – Not Deviations

- Validate rotation inputs under lock and descend on invalid input (KI001).
- Top-down lock order and relationship check after every blocking acquisition.
- Outer `synchronized` blocks as a measured performance workaround (`locking-protocol.md`).
- Separation of value and structure domains.
- Separate lifetimes for ownership and marking (`lockedMarkStructureOff` before continuation analysis).

## 7. Not Measured

- Frequency of each retry class (N/W/U3/U5/R) per insert.
- Proportion of repair runs that reach the root; iterations per publication.
- Rotations per insert compared with a sequential replay of the same keys.
- Descent and retry rates during repair; duration of write windows.

These metrics determine prioritization in `optimize.md` (Phase 0).
