# HANDOFF: KI010 delayed extraction-spine invalidation checkpoint

Date: 2026-12-11
Branch: `feature/016-delete-any-node`
Status: implementation validated in selected tests; final branch review and merge approval pending.

## Implementation

The original complete-extraction-path proposal (Idea 4) was refined to acquire stable structural ownership top-down over
the full deep successor/predecessor path while leaving intermediate spine nodes unmarked. The actual transplant keeps
critical write markings (including the extreme parent) until every affected intermediate spine node has been
individually marked, had `rangeShrinkGeneration` incremented, and been unmarked. Stable locks are then released before
shared AVL repair. The optimistic search and repair algorithms remain unchanged. Exception cleanup was improved for
nested critical markings and the inward replacement child. No rollback of partially completed pointer mutations is
implemented.

## Observed evidence (owner-reported Maven runs)

- Before implementation, deep successor false negative, deep predecessor false negative and duplicate insertion with
  successor inward child all failed at their intended assertions (3/3).
- After the prototype and test correction, all three regressions passed. Duplicate insertion diagnostics showed exactly
  one reachable original node with key 60, value updated to 61, and no BST-order violation.
- Existing rotation/insertion interleaving: 26 tests passed; existing delete/delete repair interleaving: 1 passed.
- New deterministic rotation-before-extraction test: passed. Two insertions changed the successor-side topology before
  path acquisition; deletion used the live topology.
- New overlapping deep-delete test: passed. A competing deletion replaced the observed side root before the paused
  deletion resumed.
- Temporary stable-lock-contention test: passed while instrumentation was installed; its test hooks were subsequently
  removed by reversing the instrumentation patch. This test is **not** part of the final retained test set.
- Bounded mixed insert/delete/lookup stress: passed in the reported run.
- After removing hooks, a focused Maven run of six tests (the three KI010 regressions, rotation-before-extraction,
  overlapping deep deletes and mixed stress) passed: `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`.

These are selected runs, not one exhaustive suite execution or a proof of linearizability/liveness. The owner also
reported `git diff --check` passing after cleanup.

## Independent review and limitations

An independent source review (Model O) found no executable counterexample to the delayed sequential invalidation or
overlapping path ownership in the examined code. It identified concrete hazards in temporary global test hooks
(removed), and a general risk that a fatal exception during pointer writes can leave a partially completed transplant.
It did not establish a complete proof for all rotations/repair interleaving, lock-order combinations, or root-restart
progress. Do not present this review as a formal proof.

The separate suspected lost-update-on-detached-node issue is tracked as
`../../KIs/KI011-concurrent-update-after-delete-may-be-lost.md`; it is not deterministically confirmed and must not be
reported as a verified defect.

## Before merge

1. Inspect the actual branch diff and confirm only intended source/tests/docs are present.
2. Check historical ADR/KI/HANDOFF documents are append-only, with timestamped 016 annotations and no historical
   rewriting.
3. Reconcile architecture/locking/optimistic traversal documentation with the implemented delayed sequential
   invalidation; do not retain outdated claims that every spine node is marked for the entire transplant.
4. Verify the current `FOLLOWUP.md` records the tests, hook removal and remaining obligations; keep unfinished work
   open.
5. Confirm owner-approved merge number/tag and final test scope. Do not merge or tag automatically.

This file is a new supplemental `HANDOFF*` log entry. It does not rewrite the existing `HANDOFF.md`.
