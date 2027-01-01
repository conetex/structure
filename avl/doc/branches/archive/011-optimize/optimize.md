# Optimization Plan: Avoid Insert Retries, Shorten the Repair Path

> Current-state analysis and rationale: [`optimize-docu.md`](optimize-docu.md). Line numbers refer to
> `AvlTree2mfr2.java` @ `86032bb` (branch `011-optimize`).

## 0. Summary

There are two largely independent opportunities.

**Opportunity 1 – Validate by key ranges rather than neighboring-node versions** (Goals 1, 2, 3, 5)

- A traversal position is valid as long as its node has not shrunk (`downRotationGeneration` is unchanged).
- `structureVersion` becomes a local seqlock for the child pointers of *one* node. It is odd only while those pointers
  or the range are changing.
- This is well supported in theory. Risk: an earlier failed attempt, probably confounded by KI001 (2026-10-24).

**Opportunity 2 – Make repair obligations explicit** (Goal 4)

- Option A (incremental): close leaks, add an obligation stack, then early exit.
- Option B (redesign): lock the critical segment top-down following Knuth. Publication and repair become atomic; at most
  one rotation per insert by construction.

**Order:** measure → version hygiene → range-based traversal → close leaks → early exit → optional prototype for Option
B.

| Goal                            | Measures         | Expected result                                                                                          | Confidence                                                          |
|---------------------------------|------------------|----------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------|
| 1 Root retry                    | V1–V4, T4        | Root restart only if all saved ancestors have shrunk; spin on `rootSentinel` only during a root rotation | High (theory); effect size unknown                                  |
| 2 Version                       | V1–V5            | Bumps only when a pointer changes or a range shrinks; windows without waiting or user code               | High; revalidation needed because of 2026-10-24                     |
| 3 Retry without change          | V1–V3, T2, T3    | Class U3 eliminated                                                                                      | High                                                                |
| 5 Retry after irrelevant change | T1, T2, T4       | Class U5 eliminated; N and brief W remain                                                                | High                                                                |
| 4 Repair termination            | Option A (O1–O5) | Without interference, path to S, ≤ 1 rotation; adoption remains under interference                       | Medium (KI003 history, "healing" test contract)                     |
| 4 Repair termination            | Option B         | ≤ 1 rotation per insert by construction                                                                  | Concept is viable; implementation and performance risks remain open |

Retry classes (N, W, U3, U5, R) and rotation roles (P, C, H, pivot, transfer) are defined in section 1 of
`optimize-docu.md`.

## 1. Metrics

| ID | Metric                                                                                                                | Source                                        |
|----|-----------------------------------------------------------------------------------------------------------------------|-----------------------------------------------|
| M1 | Root restarts per insert (`continue retryInsertAtRoot`), by trigger                                                   | Analysis counters (Phase 0)                   |
| M2 | Local recoveries per insert, by anchor level                                                                          | Analysis counters                             |
| M3 | Retries per insert by class N/W/U3/U5; current node generation changed = N, otherwise U                               | Analysis counters                             |
| M4 | Version bumps per insert, by location and outcome (rotation, height correction, descent, publication success/failure) | Analysis counters                             |
| M5 | Repair iterations per publication; fast-path ascents; proportion of runs to the root                                  | Test-only via `TestNode.repairLocalIteration` |
| M6 | Rotations per insert; ratio to a sequential replay of the same key set                                                | Rotation hook and replay                      |
| M7 | Descents (KI001) and retries per repair                                                                               | test-only                                     |
| M8 | Durchsatz `single-create`, `parallel-create`, `parallel-replace`, `parallel-atomic-update`                            | `benchmark-commits`                           |

## 2. New Guiding Invariants

- **I1 Range.** A position (node X, generation g) is valid as long as `X.downRotationGeneration == g`.
    - The generation increases only for nodes whose range shrinks (always C, and H in a double rotation), and only
      within their write window.
    - This is already true today (1012, 1056, 1103/1110, 1160/1164).
- **I2 Seqlock.** `X.structureVersion` is odd exactly when X's child pointers are written or X's generation increases.
  Heights and `parent` pointers do not need marking.
- **I3 Ownership unchanged.** Field-writing permissions remain as they are today:
    - A node's links may be written only under its exclusive structure ownership;
    - top-down order;
    - check the relationship after every blocking acquisition.
- **I4 Obligation.** Anyone who writes X's height or child pointers checks X's parent under lock or continues there.
  Obligations are never implicitly dropped.
- **I5 Stop.** Repair may end when its set of obligations is empty—not because of a local state (KI003 remains valid).

## 3. Measures

### 3.1 Goal 2 – Maintain the Structure Version

**V1 Publication: first acquire a stable lock; mark only while writing pointers.**

- Use `lockStructureStable()` instead of `lockStructureWrite()` (1636; likewise 1513 for the first insert).
- Validate; on failure, unlock without a bump.
- Run the ValueFactory under exclusive but version-silent ownership.
- Then `lockedMarkStructureOn()` → `publishChildLocked` → `lockedMarkStructureOff()`.
- Validation then expects `version == v` instead of `v + 1` (or T2).

Effect:

- Failed attempts no longer cause a cascade.
- User code is no longer inside the write window.
- Exactly-once behavior and mutual exclusion with repair remain. The test factory traps still block repairs because
  repairs wait for **ownership**, not the version.
- `ChildPublishedTestHook` still runs within the marked window as long as the caller marks around `publishChildLocked`.

**V2 Acquire the repair lock set without changing versions.**

- Acquire children, grandchildren, and pivot children with `lockStructureStable()` instead of `lockStructureWrite()`
  (539–865).
- Immediately before `rotate*Locked`—after all locks are held and inputs validated—mark exactly the nodes whose child
  pointers change or whose range shrinks:
    - Single rotation: P, C, and H (H conservatively, because its child pointer changes);
    - double rotation: P, C, H, and pivot.
- Turn marking off immediately after the rotation.
- Never mark: light child, outer grandchild, or transfer subtrees.

**V3 Do not mark P and C before making the decision.**

- Remove `lockedMarkStructureOn` (490/491) and `lockedMarkStructureOff` (493/494) from this point; move marking into the
  rotation branches (V2).
- Height correction and descent alone no longer mark anything.
- Write windows will then contain neither lock waits nor user code.

**V4 `rootSentinel`.** Follows from V1–V3: odd only on the first insert and when writing the root pointer during a root
rotation.

**V5 Enforce the invariant.**

- Document I2 in Javadoc on `structureVersion` and the rotation methods.
- In test mode, verify that every node whose child pointers are written in `rotate*Locked` or `publishChildLocked` is
  odd. This can be done by overriding in `TestNode` without production cost.

**Correctness argument.**

- V1–V3 change only *which optimistic readers* are invalidated, **not** who is allowed to write (I3).
- A reader can be affected in only two ways:
    - (a) it reads a child pointer while that pointer changes;
    - (b) its node shrinks.

  Beides bleibt markiert.
- This also applies to the current traversal protocol: if a transfer node's `parent` pointer changes, the old parent is
  always marked because its child pointer changes. Checks 1544 and 1559 therefore still apply.
- Repair decisions read only locked, stored heights. A traversing insert never changes them (documentation section 3.3).

**Risk and mitigation.**

- Risk: the failed attempt from 2026-10-24 (documentation section 3.3).
- Make V1, V2, and V3 separate commits.
- For each commit:
    - run deterministic tests (section 5);
    - run `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3` at least 100 times (the KI001 history shows failures
      at intervals of 1–36 runs);
    - run stress tests.

### 3.2 Goals 3 and 5 – Validate Traversal by Ranges

**T1 Step validation.**

- Remove the parent-version and edge checks (1544, 1559, 1599).
- Instead, check that the generation of `current` matches the value read at the parent
  (`expectedCurrentDownRotationGeneration`), within `current`'s version window.
- For `rootSentinel`, the child is always `right`.

```java
long v = cur.structureVersion;
if ((v & 1L) != 0L) { retryNodeBusy(...); continue; }       // W: wait locally
if (cur.downRotationGeneration != expectedGen) {            // N: range shrunk
    recover(); continue;                                    // T4
}
int cmp = key.compareTo(cur.key);
if (cmp == 0) { valueOperation(cur); return; }              // T3
Node child = cmp < 0 ? cur.left : cur.right;
int childGen = child == null ? 0 : child.downRotationGeneration;
if (cur.structureVersion != v) { continue; }                // Seqlock: retry at the same node
if (child != null) { remember(cur, expectedGen); cur = child; expectedGen = childGen; continue; }
publish(cur, expectedGen, cmp);                             // T2
```

**T2 Validate publication under lock.**

- Under ownership of the target, an unchanged generation and empty target edge are sufficient.
- Remove the version comparison (1639) and parent check (1658).
- If the edge is occupied, retry at the same node; if the generation changed, recover.

**T3 Check `cmp == 0` first.**

- Keys are `final`, and nodes are never (yet) removed. A found key is therefore correct without revalidation.
- This applies only without deletion (KI005). Future deletion support needs a "removed" state and must re-evaluate
  T1–T4.

**T4 Recovery.**

- An anchor is valid iff its generation is unchanged. Parity, parent version, and edge do not matter.
- An odd anchor is not discarded; the normal step waits on it (W instead of R).
- `rootSentinel` is the always-valid final anchor. "Restart at the root" thus becomes a special case of recovery.
- The state fields `expectedParent`, `expectedParentVersion`, and `expectedLeft` become unnecessary. Only a history of
  (node, generation) remains.

**T5 (optional, only if M1 warrants it).** Use history deeper than four levels, e.g. a ring buffer with eight entries.
Avoid per-insert allocation; create is demonstrably allocation-sensitive (`..`).

**Intentionally not pursued: locally "rescuing" shrunk nodes.**

- Idea: keep using a shrunk node if k is still on its side of the current parent.
- Counterexample:
    1. X shrinks once under N1 and thereby gets the new lower bound n1.
    2. Then X becomes a child of C′ as a transfer subtree.
    3. The check against the direct parent (k < c′) misses the condition k > n1.
- Such local rescue rules are subtle; falling back to an ancestor is inexpensive enough.

**Correctness sketch (induction over descent).**

1. When reading edge X → Y at parent X: X's version is even and unchanged, and X's generation matches the expected
   value ⇒ Range (X) ∋ k, and the child pointer read is consistent.
2. Y's generation is read in the same window. If Y shrinks, X is marked because X is P or C in that rotation.
3. At Y: unchanged generation ⇒ Range (Y) ⊇ Range at the time the edge was read ∋ k, because only shrinking reduces
   ranges (documentation section 1.2).
4. Under target ownership, its generation is stable. With an empty edge, publication is correct.

This structure matches version-based optimistic validation from the literature, which invalidates only when ranges
shrink (section 8).

### 3.3 Goal 1 – Root Retry

- Goal 1 follows mainly from V1–V4 and T4: a root restart is needed only if all saved ancestors have shrunk.
- At most two adjacent nodes (C and H) shrink per rotation. With four levels, recovery therefore fails only after
  multiple rotations within the same window.
- A spin on `rootSentinel` remains while the root pointer is written (a few field accesses).
- Option A or B in section 3.4 further reduces the number of repair iterations at the root.
- Consider T5 only if M1 remains significant afterward.

### 3.4 Goal 4 – End Repair as Early as Possible

#### Option A – Incremental Changes to the Existing Model

**O0 Measure without production changes.** Count iterations, result types, and runs to the root in tests only:

- the `TestNode.repairLocalIteration` override sees both fast **and** marked iterations;
- add the rotation hook;
- reference: `../../planned/001-test-only-classification-of-repair-iterations/FOLLOWUP.md`.

**O1 Close leaks – correctness-neutral as long as ascent remains unconditional.**

- **L1:** If `recalculateHeightLocked()` changes the height in the second-child branch (1693), start repair at the
  target (target/parent iteration) after unlocking. This adds work only in the rare case.
- **L2:** In `rebalanceWithLockedChildren`, write the height only in the "no rotation needed" branch (584).
    - Rotations recalculate the height anyway.
    - On descent, C's height remains stale. The later visit to C then takes the marked path and checks P.
- **L3:** See O2 (P remains an open obligation if C is retried after a rotation).

**O2 Obligations without an additional data structure (Variant A).** Replaces the initially planned obligation stack.

- All open obligations in a run lie on the cursor's ancestor path; the `parent` references already represent this path.
- Three local flags in `rebalanceRepairWithWriteLocksImpl` are sufficient: `changed`, `ascended`, `deferred`.
- `deferred` (after descent or rotation + retry of C) switches to today's behavior for the rest of the run: no early
  exit, and stops become ascents. Phase 0 indicates this is rare (3–7 descents per 4M inserts, 0 rotations + retries).
- Recursion would only be a hidden stack and would provide no correctness benefit.
- **O2b (optional):** Save the seed iteration; start at the target only in the publication path, rather than at the
  leaf. `repairNodeForTest` must continue to start at the supplied node.

**O3 Early Exit.** The fast path ends when `current` is consistent and unchanged **and** the run has already changed
something (`changed`), ascended to this node (`ascended`), and has no deferred obligation (`!deferred`).

- Rationale for each condition, additional leaks (L4, L5), and code skeleton: [
  `session_handoff.md`](session_handoff.md), section 4.

**O4 After a rotation, check only P (under lock).** The unlocked checks of C and L support other obligations; remove
them or make them optional.

**O5 (optional) Height correction without child locks.** The fast path already works this way today for heights < 3.
Under I4, a later writer of a child height carries the obligation for the node itself.

**Expected behavior without interference.**

- The path runs from the target to S, with at most one rotation.
- Example from documentation section 4.2 (absorbing node U): 2 iterations (target/U, U/parent) instead of today's seed +
  T + U + depth (U).

**Contract decision (open, D1).** The healing tests (documentation section 4.4) require unconditional ascent. Options:

- (a) use a separate healing entry point with today's conservative continuation, e.g. a flag only for test- and
  stress-initiated repairs;
- (b) change test setups to "valid AVL tree + pending changes";
- (c) both.

**Gate.** The deterministic leak tests (section 5) must **fail** with a naive early exit and pass with O1–O3. Only then
is the KI003 hypothesis from documentation section 4.5 considered confirmed.

#### Option B – Critical Segment (Knuth's S): "Sequential Repair Through Appropriate Locking"

**Procedure.**

1. Perform optimistic descent according to T1. Determine the balance of each path node from stored heights; remember S
   (the lowest node with balance ≠ 0) and its parent P_S.
2. At the empty edge, acquire stable locks top-down:
    - P_S → S → path to the target;
    - when inserting on S's heavy side, also lock the rotation neighborhood: S's light child, H's other child, and, for
      a double rotation, the pivot's other child.
3. Validate under the locks:
    - edges are unchanged and the target edge is empty;
    - S still has balance ≠ 0. If a lower path node now has balance ≠ 0, that is harmless—the repair simply ends there.
    - If S is now balanced, release everything and restart from a valid anchor.
4. Publish, update heights in the segment from bottom to top, absorb at S or perform exactly one rotation. Mark only
   while writing pointers.
5. Release locks.

**Properties.**

- No "published-not-propagated" state is visible to other repairs; they would need the same locks.
- Outside locked segments, stored heights always represent a valid AVL state.
    - KI001 inputs cannot arise.
    - Descent logic and shared convergence become unnecessary for inserts; retain them as assertions.
- Knuth's result holds per insert: at most one rotation, with a path to S.
- Deadlock-free because, as today, locks are acquired only top-down.

**Open issues.**

- ValueFactory: running it while all segment locks are held increases lock duration; running it before locking changes
  semantics (the value may be discarded) → decision D2.
- Retry if S became balanced between descent and locking.
- Serialization when S is high (all path nodes are balanced; rare).
- Deletion (KI005) needs its own design because AVL deletion may require O (log n) rotations.

**Recommendation.** Build it as a separate prototype (e.g. `AvlTree2mfr3`) with the same tests and benchmarks—only after
phases 0–2.

## 4. Phase Plan

| Phase | Contents                             | Branch                                                       | Gate                                                               |
|-------|--------------------------------------|--------------------------------------------------------------|--------------------------------------------------------------------|
| 0     | Measure M1–M7 as baseline            | `analysis/…`, disposable; production counters are not merged | Report with results for 1/16/24 threads, unique and high-collision |
| 1     | V1, V2, V3, V4, V5 – one commit each | `perf/…`                                                     | Tests from section 5; Multi3 ≥ 100×; benchmark each commit         |
| 2     | T1–T4                                | `perf/…`                                                     | As in phase 1; M1/M3 before and after                              |
| 3     | O1 + deterministic leak tests        | `perf/…`                                                     | behavior-neutral; full suite green                                 |
| 4     | O2–O5 + decision D1                  | `perf/…`                                                     | leak tests; M5/M6; healing tests according to D1                   |
| 5     | Option B as a prototype              | `experiment/…`                                               | Same suite; A/B benchmark against the state after phase 4          |

### Phase 0 in Detail

- **Counter locations** (static `LongAdder`, analysis branch only):
    - each retry location (1499, 1506, 1537, 1544, 1559, 1581, 1599, 1639, 1658, 1675);
    - anchor result at each level or root restart;
    - classify N/U using `current.downRotationGeneration != expectedCurrentDownRotationGeneration` at the failure point;
    - each version increment location and result type;
    - optionally, duration of marked windows.
- **Repair metrics** in tests only (O0).
- **Sequential replay** of the same keys for M6.
- **Decision rules:**
    - A high proportion of runs to the root or iterations per publication significantly above 3 → prioritize phases 3/4.
    - R and U dominate → phases 1/2 first (default).
    - High descent rate → evaluate Option B earlier.

### Benchmark for Each Phase

- Use `../../../../benchmark-commits` with adjacent, full commit hashes; duplicate entries serve as a plausibility
  check.
- Scenarios: `single-create`, `parallel-create`, `parallel-replace`, `parallel-atomic-update`.
- `parallel-create` shows a regime change (KI004) and is suitable only for large effects; `single-create` is more
  informative for small repair changes.

## 5. Test Strategy

Add new deterministic tests to `AvlTreeConcurrentInsertRotationInterleavingTest`, using hooks, latches, and final
invariants as in the existing tests:

| Test (Arbeitstitel)                                           | belegt                                                                  |
|---------------------------------------------------------------|-------------------------------------------------------------------------|
| `insertTraversesRepairLockSetDuringDecisionAndPublishesBelow` | V2/V3 are safe: traversal during the decision does not corrupt anything |
| `failedPublicationDoesNotChangeStructureVersion`              | V1                                                                      |
| `valueFactoryDoesNotBlockTraversalThroughTarget`              | V1 (repair still waits for ownership)                                   |
| `insertAtTransferredSubtreeContinuesAfterSingleRotation`      | T1: U5 is eliminated                                                    |
| `insertAtShrunkNodeRecoversFromParentAnchor`                  | T1/T4: N is detected                                                    |
| `publicationIsNotInvalidatedByRotationOnSiblingSide`          | T2                                                                      |
| `oddAnchorIsWaitedForInsteadOfRootRestart`                    | T4                                                                      |
| `secondChildPublicationCarriesHeightChange`                   | L1                                                                      |
| `descendDoesNotLoseParentHeightObligation`                    | L2                                                                      |
| `rotationFollowedByRetryStillVerifiesOuterParent`             | L3                                                                      |
| `repairStopsAtAbsorbingParentOfTarget`                        | O3: path length                                                         |
| `singleInsertPerformsAtMostOneRotation`                       | O3/O4: Rotationen pro Repair-ID                                         |

Existing tests:

- All must continue to pass unchanged after phases 1–3.
- After V1, change the class Javadoc from "write-locked" to "structure-owned".
- In phase 4, handle the healing tests according to D1.

Validation sequence for each commit:

1. `mvn -Dtest=AvlTreeConcurrentInsertRotationInterleavingTest test`
2. `mvn -Dtest=AvlTreeConcurrencyInsertTest test`, repeat Multi3
3. Stress and analysis tests
4. `mvn test`, `git diff --check`

## 6. Risks and Open Decisions

| ID | Question                                                                                          | Options                                                                               |
|----|---------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------|
| D1 | Is repair a general "healer" or responsible only for obligations from publications and rotations? | (a) separate healing entry point, (b) adapt tests, (c) both                           |
| D2 | Where does the ValueFactory run?                                                                  | under version-silent ownership (V1, recommended) / before all locks (semantic change) |
| D3 | Is the larger `insertOptimistically` redesign (T1–T4) acceptable?                                 | yes / trial it stepwise in the analysis branch first                                  |
| D4 | Pursue Option B?                                                                                  | Decide after phases 0–2                                                               |
| D5 | `rootSentinel` vs. `RootAnchor` (ADR)                                                             | independent; T4 already treats `rootSentinel` as a normal, never-shrinking anchor     |

Additional risks:

- Deletion (KI005) breaks T3 and I1 until there is a "removed" state.
- Benchmark noise (KI004).
- Hook-based tests time out when code paths disappear instead of failing clearly (KI001 notes). Mitigation: the
  `HookObserver` pattern.

## 7. What Explicitly Remains

- Validate rotation inputs under lock (KI001).
- Top-down lock order.
- Outer `synchronized` blocks (performance workaround; separate topic).
- Separation of value and structure domains.
- Non-reentrant structure ownership.

## 8. References

Not cross-checked online in this session.

- D. E. Knuth: *The Art of Computer Programming*, vol. 3, section 6.2.3, Algorithm A – critical node S, at most one
  rotation per insertion.
- N. G. Bronson, J. Casper, H. Chafi, K. Olukotun: *A Practical Concurrent Binary Search Tree*, PPoPP 2010 – optimistic
  validation with versions that invalidate only when ranges shrink; inspiration for T1/T4.
- K. S. Larsen: *AVL Trees with Relaxed Balance* – rebalancing as locally processable, decoupled obligations; background
  for I4/O2.
