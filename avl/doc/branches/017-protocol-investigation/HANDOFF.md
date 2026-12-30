# 017 Protocol investigation: handoff

## Context

The concurrent AVL tree separates optimistic search, structural commit, and shared repair. Search tries to preserve
valid progress after rotations using `structureVersion`, reciprocal edges, `rangeShrinkGeneration`, and recovery
anchors. Arbitrary-key deletion may transplant a deep successor or predecessor, changing nonlocal search ranges.

## Observed failure

- `AvlTreeMixedOperationsStressTest`: a writer deleting a key in its exclusive range sometimes receives `null`; a
  subsequent `map.get(key)` found the value (observed examples: keys 65 and 91).
- `AvlTreeValidator.validateTree(map)` passed after one failure. This checks structural invariants, not expected key
  membership or operation linearizability.
- The exact invalidating concurrent operation has **not** been identified. Do not present a successor-transplant
  hypothesis as a verified cause.

## Initial invariants to prove

- **T1 Structural stability:** an optimistic step observes a stable node/edge snapshot (versions and reciprocal
  parent/child links).
- **T2 Range validity:** a retained subtree must still cover the target key under the historical traversal assumption.
- **T3 Recovery validity:** a chosen recovery anchor must satisfy structural and key-range requirements.
- **T4 Terminal validity:** `found` and especially `missing` must correspond to a valid search snapshot; a locally
  stable empty edge alone may not establish global absence.

## Source audit (semantic content, not branch-byte-verified)

In `../../../src/main/java/com/conetex/structure/avl/AvlTree.java` as rendered from SharePoint:

- `Node.optimisticSearch`: `false` for an empty root edge at lines 113-115; `false` for an empty selected child at lines
  221-223. The latter path checks current/expected-parent structural versions but does not directly compare the retained
  `expectedCurrentRangeShrinkGeneration` with the live current generation at the terminal decision.
- `AbstractTree.delete`: returns `null` on negative initial search (lines 1867-1869), and after a negative fresh search
  when a found candidate was detached (lines 1877-1883).
- Insert's publication validation consults `removedLeft`/`removedRight` (lines 1743-1758); tree-level delete/find do not
  have an equivalent final empty-edge guard. This asymmetry is real, but causality is unproven.
- The two-child delete selects successor **or predecessor** according to subtree heights (lines 1922-1927). Deep
  extraction uses `deleteExtremeDescendantLocked` (lines 1960-1971).
- `extractExtremeChildLocked` changes the old extreme edge and moves the extracted node to the target position (lines
  251-325). `rangeShrinkGeneration` is incremented at the former extreme parent (line 321); the complete old-spine
  marking/increment sequence must be traced before judging coverage.
- `tryCreateRecoveryAnchor` validates the candidate's generation, parent relation and versions (lines 2000-2032);
  `findRecoveryAnchor` tries up to four candidates (lines 2033-2050).

## Findings classification

**Verified:** Negative search results propagate directly to delete's `null`; insert has an additional removed-edge
guard; final structural validation can pass despite a failed operation assertion.

**Hypothesis:** A transplant changes the accepted key range of a retained subtree without causing the local terminal
empty-edge checks to reject the stale traversal. This may also affect find; deterministic delete failures in both
transplant directions have now been proven (see confirmed results below).

**Not established:** That all `rangeShrinkGeneration` updates are incomplete, that `removedLeft`/`removedRight` are
sufficient as a fix, or that the whole protocol must be redesigned.

## Deep-transplant audit checkpoint (2026-12-10)

### Verified source-level observations

1. In `AbstractTree.delete`, the two-child path selects `smallest = !(candidate.left.height > candidate.right.height)`,
   and uses `sideRoot = candidate.right` for successor or `candidate.left` for predecessor. Direct-neighbor and
   deep-neighbor paths are distinct.
2. Deep-neighbor extraction calls `sideRoot.deleteExtremeDescendantLocked(candidate, smallest)`. The helper searches an
   extreme, revalidates its parent edge under locks, and calls
   `candidateParent.extractExtremeChildLocked(nodeToBeReplacedByExtracted, candidate)` under structural marking. The
   extraction code uses `extractLeft` to handle both directions.
3. When the extracted extreme has no inward child, the old parent records `removedLeft` or `removedRight` and clears the
   edge. The former parent's `rangeShrinkGeneration` is updated during extraction. The complete ancestor-spine update is
   described in the 016 branch documentation, but the exact current implementation and its concurrency ordering require
   further inspection.
4. The final empty-edge return in `Node.optimisticSearch()` follows checks of `state.current.structureVersion` and
   `state.expectedParent.structureVersion`, but does **not directly compare** `state.current.rangeShrinkGeneration`
   against `state.expectedCurrentRangeShrinkGeneration`. Recovery-anchor construction *does* compare generations.

### Candidate schedule to prove or disprove

- Search for the successor key `S.key` begins before the deletion of target `T` and descends into `T.right` toward the
  old minimum `S`.
- Another thread transplants `S` to `T`'s position, changing the old spine's accepted key range. For predecessor
  selection, mirror left/right and upper/lower range boundaries.
- The original search resumes inside the old spine. Can it accept a now-empty child edge as a valid `missing` result
  without observing a changed parent version or generation?

**Unresolved proof obligation:** At the terminal `false` branch, enumerate the exact captured
`(current, expectedParent, versions, generations)` and the nodes marked/incremented by the transplant. If any
expected-parent version changes, existing recovery may prevent the false negative. A missing direct generation
comparison is suspicious but **not sufficient by itself to prove the bug**.

### Alternative mechanisms to keep in scope

- Direct-neighbor transplant has no deep old spine, but rewrites the target's parent edge and successor/predecessor
  child edge.
- Zero/one-child deletion rewrites the former parent edge and retires the target. Local reciprocal-edge validation may
  be sufficient for these cases, but this remains to be demonstrated.
- Rotation-only invalidation and concurrent repair may also be relevant. The mixed-stress failure has not been
  attributed to any particular mutation.

## Next action

The initial audit and two deterministic counterexamples are complete. Next, design a complete range-validity and
recovery protocol, without prematurely changing production behavior. See the final status section below.

## Working rules

- Keep `FOLLOWUP.md` for plan/status and `HANDOFF.md` for durable findings.
- Distinguish observed behavior, source facts, hypotheses and proposed corrections.
- Prefer focused tests and avoid duplicate scenarios.
- Generate Git patches only with repository-relative paths (`avl/...`), validate all headers and destinations, and never
  include `/mnt/data` prefixes.

## Confirmed deterministic counterexample (2026-12-10)

### Observed and asserted

`AvlTreeDeepSuccessorFalseNegativeTest.deleteOfPromotedSuccessorMustNotReturnNullFromOldSpine` failed with:

```text
delete(60) must not return null after successor 60 moved above its old search path
expected: original TestNode for key 60
actual: null
```

The test's controlled order is:

1. Initialize keys `{20,30,40,50,60,65,70,80,85,90,95}` and validate the initial tree.
2. Start `delete(60)` and pause during comparison against node `80`.
3. Complete `delete(50)`, promoting successor `60` into target `50`'s position. Verify the same original node for key
   `60` is reachable.
4. Resume `delete(60)`. It returns `null` instead of the original node.

Because no competing operation deletes `60`, the result violates the expected delete contract. This is a deterministic
reproduction of **a** KI010 failure mechanism; it does not prove that every intermittent mixed-stress failure has the
same cause.

### Source-level mechanism and remaining uncertainty

The supplied `017-AvlTree-source.patch.txt` is a UTF-16-encoded Git snapshot of `AvlTree.java` (not a direct
byte-for-byte source file). In `Node.optimisticSearch`, the terminal empty-edge branch assigns `state.currentVersion`,
`state.cmp` and returns `false` without an explicit historical-range comparison. In `AbstractTree.delete`, a negative
search result directly returns `null`. In `extractExtremeChildLocked`, the former extreme parent updates
`rangeShrinkGeneration`; this is not an all-ancestor invalidation proof.

**Verified:** The deterministic test reaches the false-negative outcome, and the source has a terminal `false` path
capable of propagating to `delete`'s `null`.

**Not yet verified:** Which exact `optimisticSearch` node/edge state and recovery branches were executed in the failing
thread. The observed result alone does not prove that a particular terminal branch or generation check was bypassed. Do
not label an inferred internal trace as observed.

### Next proof obligation

Capture
`(key, current.key, expectedParent.key, currentVersion, expectedParentVersion, expectedCurrentRangeShrinkGeneration, current.rangeShrinkGeneration, selectedChild, cmp)`
immediately before any negative terminal decision for the failing thread, without changing the traversal's
synchronization semantics. Compare with the transplant's exact structural markings and generation updates. Then derive
the minimal validity condition and evaluate nearest-safe-anchor recovery.

Keep production code unchanged until this trace is established.

## Pause checkpoint and future merge handoff (2026-12-10)

### Branch objective and relationship to other work

- Branch: `feature/017-protocol-investigation`. Investigate and eventually resolve KI010
  (`../../KIs/solved/KI010-delete-isnt-concurrancy-ready.md`).
- `feature/016-delete-any-node` is unfinished; its documentation must not be assumed to describe all implemented
  behavior. Source snapshots and observed tests take precedence.
- Architectural goal: keep local optimistic progress after rotations/transplants when valid, without global root locking
  or unconditional root restarts. Production dependency restriction: ADR-006.

### Confirmed correctness failures

1. **Deep successor:** `AvlTreeDeepSuccessorFalseNegativeTest.deleteOfPromotedSuccessorMustNotReturnNullFromOldSpine`
   pauses `delete(60)` at node 80, deletes 50, confirms the original successor node 60 is still reachable, then resumes.
   The delete returns `null`, violating its expected result.
2. **Deep predecessor:**
   `AvlTreeDeepPredecessorFalseNegativeTest.deleteOfPromotedPredecessorMustNotReturnNullFromOldSpine` mirrors the
   scenario: pause `delete(40)` at node 20, delete 50, confirm the original predecessor 40 is promoted and reachable,
   resume. `delete(40)` returns `null`.
3. **Mixed stress:** `AvlTreeMixedOperationsStressTest` intermittently reports `null` for a key owned by one writer,
   while a subsequent `get(key)` found a value. `validateTree(map)` passed in an observed failing run. It is **not
   proven** that every mixed-stress failure shares the deterministic transplant mechanism.

### Captured terminal successor trace

```text
KI010 NEGATIVE key=60 current=65 parent=80 cmp=-1 selectedChild=null
currentVersionSnapshot=6 currentVersionNow=6
parentVersionSnapshot=4 parentVersionNow=4
currentRangeSnapshot=-2147483647 currentRangeNow=-2147483647
parentRangeSnapshot=-2147483648 parentRangeNow=-2147483648 retries=1
```

The search accepted an empty edge below 65 although key 60 had been promoted outside the old subtree. The local
current/parent versions and range generations matched their snapshots. Therefore **merely rechecking those same local
generations at the terminal return would not fix this counterexample**. The exact earlier history of recovery attempts
is not established by this one terminal trace.

Temporary `017-ki010-negative-trace.patch` was applied for observation and subsequently reversed. It must not be merged
as production instrumentation.

### Established requirement versus design hypotheses

- **Established:** A negative search result needs a correctness argument for the historical key interval of the retained
  subtree, not only the final current/parent edge. Both deep transplant directions violate the current observable delete
  contract.
- **Open:** Which metadata and publication ordering can establish that historical validity under arbitrary overlapping
  rotations and transplants, without root-wide locking or repeated full-path validation?
- **Options under consideration:** historical ancestor/range certificate, generation invalidation along affected old
  spine, and validated transplant forwarding (`removedLeft`/`removedRight`). The forwarding references are hints,
  **not** an established standalone correctness mechanism. See `KI010-recovery-design-analysis.md`.
- **Unverified:** Lookup's corresponding false-negative schedule, full linearizability, direct-neighbor and
  zero/one-child cases, and any claim that a particular correction is sufficient.

### Resume plan: protocol design

1. Specify the search-range invariant and negative-result linearization obligation for Insert, Delete and Lookup.
2. Specify the writer-side invalidation/publication ordering for successor and predecessor transplants; include
   concurrent rotations and successive transplants.
3. Specify reader-side detection and a provably safe nearest recovery anchor; define a root fallback only when local
   proof fails.
4. Compare correctness, memory overhead, and read/write cost of candidate mechanisms before selecting one.
5. Implement a single isolated candidate on 017; keep the deterministic failing assertions intact. Run focused tests,
   then bounded repeated mixed stress, then broader validation at a checkpoint.
6. Before merge to `main`, update this handoff with the selected design, exact implementation changes, evidence (test
   names/results), unresolved limitations and any new ADRs. **Do not claim KI010 fixed or branch merge-ready until the
   tests support that conclusion.**

### Status at pause

**Investigation complete enough to enter protocol design. No protocol correction implemented. KI010 remains open.**
