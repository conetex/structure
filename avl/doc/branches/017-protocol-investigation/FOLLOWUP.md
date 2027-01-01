# 017 Protocol investigation: follow-up

Branch: `feature/017-protocol-investigation`
Scope: KI010 investigation. Both deep-transplant false negatives are now reproduced; paused before protocol design. No
production correction has been implemented.

## Objective

Investigate intermittent `delete(key) == null` while a subsequent `get(key)` returns the value for a key exclusively
owned by one writer. `AvlTreeMixedOperationsStressTest` detects this; `validateTree(map)` passed after the failed run.
Structural validity does not establish correct operation results.

## Work plan

- [x] Establish initial traversal correctness requirements (T1-T4); refine into a proof obligation for negative
  outcomes.
- [x] Audit `optimisticSearch()` terminal branches and the caller's handling of `false`.
- [x] Identify the `removedLeft`/`removedRight` insert-only guard and its asymmetry with delete/find.
- [x] Reproduce deep successor and predecessor transplant false negatives with controlled interleaving; both regressions
  fail at the expected delete-result assertion. The full general invalidation proof remains open.
- [ ] Audit direct-neighbor replacement and 0/1-child unlink for equivalent negative-search gaps.
- [x] Capture the successor terminal false-negative trace: current=65, parent=80, selectedChild=null, matching
  structural versions and range generations. Diagnostic instrumentation was subsequently removed.
- [ ] Design a complete range-validity/invalidation rule and prove when a nearest safe recovery anchor can be used;
  treat replacement references as optional hints.
- [x] Construct a deterministic reproduction of the deep-successor false-negative delete:
  `AvlTreeDeepSuccessorFalseNegativeTest` fails at the expected node-identity assertion (`delete(60)` returns `null`).
- [ ] **NEXT: Protocol design.** Compare historical range certificates, old-spine invalidation, and transplant-aware
  forwarding; establish correctness and overhead before selecting a solution.
- [ ] After implementation, validate both deterministic regressions, mixed stress, and strict membership/AVL invariants;
  do not weaken known failing assertions.

## Audit checkpoint: 2026-12-10

- Confirmed the two-child delete selects the minimum from the right subtree unless the left subtree is strictly taller;
  otherwise it selects the maximum from the left subtree.
- Confirmed deep extraction is parameterized by `smallest`, so the direct extraction logic has a predecessor mirror. The
  complete ancestor-spine generation update must still be verified independently.
- Confirmed the local `false` return in `Node.optimisticSearch()` does not directly compare the captured current-node
  generation with the live generation. A changed generation alone is not proof of an invalid negative result: the
  required key-range history and linearization point must also be established.
- Identified a concrete schedule to analyze next: a search for the promoted extreme key already inside its old spine,
  concurrent transplant, then a locally stable empty edge in the old subtree. Check whether parent version or
  range-generation invalidation necessarily forces recovery before `false`.
- No protocol correction or deterministic counterexample has yet been proven.

## Next investigation

1. For each transplant direction, identify precisely which nodes' accepted key ranges shrink, and which nodes receive
   `rangeShrinkGeneration` updates.
2. Track a search that has already descended below the old successor/predecessor spine. Check both its last recorded
   generation and the conditions of its terminal `false` return.
3. Analyze the interval between an empty-edge snapshot and a concurrent transplant. State a linearization argument or an
   explicit counterexample.
4. Do not infer the bug's cause merely from a passing `validateTree()`.

## Checkpoint criteria

A useful result must identify the exact path, expected-versus-actual invariant, mutation schedule, and the observed code
branch. A plausible weakness without a concrete schedule remains a hypothesis.

## Source authority

`AvlTree.java` and `optimistic-traversal.md` were read as SharePoint-rendered semantic content. The exact Git commit on
`feature/017-protocol-investigation` has not been independently verified. The two documentation files were reported as
zero-byte files by current SharePoint metadata before this patch. Patch validation is against a zero-byte local
baseline, not against the user's checkout.

## Confirmed KI010 regression checkpoint (2026-12-10)

- `AvlTreeDeepSuccessorFalseNegativeTest.deleteOfPromotedSuccessorMustNotReturnNullFromOldSpine` deterministically
  failed: expected the original node for key `60`, received `null`.
- The test pauses `delete(60)` while comparing with node `80`, performs `delete(50)` and verifies the original node `60`
  is reachable after successor transplantation, then resumes `delete(60)`. No other operation deletes key `60`.
- This proves an operational false negative for that interleaving, not the precise internal control-flow path or the
  adequacy of a proposed fix.
- Next: instrument the `optimisticSearch()` terminal `false` decision in test-only code or under a narrowly scoped
  diagnostic to record the current node, expected parent, versions and range generations. Confirm whether the failure
  arises from an unchanged local edge or a failed recovery.
- Keep the failing regression assertion. No production behavior changes yet. After identifying the precise mechanism,
  test the symmetric predecessor case.

## Pause / resume checkpoint: ready for protocol design (2026-12-10)

- **Confirmed:** `AvlTreeDeepSuccessorFalseNegativeTest` fails because `delete(60)` returns `null` after successor 60 is
  transplanted from the old right spine of deleted key 50.
- **Confirmed:** `AvlTreeDeepPredecessorFalseNegativeTest` fails symmetrically because `delete(40)` returns `null` after
  predecessor 40 is transplanted. Both tests verify that the promoted original node remains reachable before resuming
  the stale search.
- **Observed successor trace:** `key=60 current=65 parent=80 cmp=-1 selectedChild=null retries=1`; current structure
  version `6/6`, parent version `4/4`, current range generation `-2147483647/-2147483647`, parent range generation
  `-2147483648/-2147483648` (snapshot/live). A check of those same local generations alone cannot reject this execution.
- The temporary `017-ki010-negative-trace.patch` was reversed after collecting the trace. Production behavior remains
  unmodified.
- **Design work is next, not another near-duplicate regression.** Define how a search proves historical key-range
  validity after nonlocal movement; how a transplant publishes invalidation; how the nearest safe recovery anchor is
  validated; and how the protocol remains correct under multiple overlapping structural changes.
- Consider the three alternatives in `KI010-recovery-design-analysis.md`. Do not adopt `removedLeft`/`removedRight` as a
  standalone correctness proof.
- ADR-006 restricts production dependencies to package-local concrete types and external interfaces, with stated
  language/runtime exceptions.
- `HANDOFF.md` is the durable merge handoff: update it with decisions, implementation evidence and remaining limitations
  when work resumes. **KI010 is unresolved; this branch is not ready to merge as a fix.**
