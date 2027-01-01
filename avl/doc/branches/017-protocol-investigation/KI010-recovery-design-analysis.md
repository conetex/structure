# KI010: Historical range invalidation and recovery options

Status: historical investigation completed; **refined Idea 4 selected for a controlled implementation**, not yet
implemented or proven correct. Branch: `feature/017-protocol-investigation`. Updated: 2026-12-11.

## Evidence

The deterministic `AvlTreeDeepSuccessorFalseNegativeTest` fails when a search for key 60 pauses at node 80, another
thread deletes 50 and promotes successor 60, and the search resumes. The observed terminal diagnostic was:

```
key=60 current=65 parent=80 cmp=-1 selectedChild=null
currentVersionSnapshot=6 currentVersionNow=6
parentVersionSnapshot=4 parentVersionNow=4
currentRangeSnapshot=-2147483647 currentRangeNow=-2147483647
parentRangeSnapshot=-2147483648 parentRangeNow=-2147483648
retries=1
```

This proves that checking only the final current/parent pair and their recorded range generations cannot reject this
particular stale search. It does not prove which earlier ancestor validation was omitted or which replacement hint would
be safe.

The symmetric deterministic `AvlTreeDeepPredecessorFalseNegativeTest` also reproduces a false negative for predecessor
40 after deletion of 50.

**Confirmed duplicate insertion:** `Ki010DuplicateInsertTest` uses successor 60 with inward child 62. A concurrent
insert of key 60 resumes through the old extraction subtree and publishes a second node 60 under `62.left`, although the
original 60 has moved to `RootSentinel.right`. The JUnit diagnostics report 16 reachable nodes, **two distinct reachable
objects with key 60**, and a strict BST-order violation. The existing `removedLeft` check at 65 does not cover
publication at 62.

Executable `Ki010ModelChecker` experiments reproduce both baseline false negatives. Early M3 successor/predecessor state
spaces (28,135 / 29,502 states) were exhausted without a violation; a later model revision produced 28,105 / 29,472
states, also exhausted. A focused rotation/recovery/transplant witness was rejected by M3, but the unrestricted M3
rotation exploration reached its 500,000-state limit and is inconclusive. Model runs are evidence for their bounded
abstractions, **not a general correctness proof**, and do not fully model insertion publication.

## Fundamental obligation

For a negative search result, a stable empty edge is insufficient unless the search also establishes that its *retained
search interval* is still valid. A node can remain locally attached and unchanged while a nonlocal transplant removes a
key from its historical subtree. The correctness condition must hold for Insert, Delete, and Lookup, not only
publication.

Abstract key membership is distinct from temporary structural reachability: deleting 50 removes key 50, not its promoted
successor 60, even while 60 is temporarily unreachable during transplantation. Insertion must not publish a second live
node for a key already abstractly present. Candidate linearization points and the full concurrency proof remain open;
see `KI010-search-range-contract.md`.

## Candidate mechanisms

### A. Validate a historical path certificate

Retain enough ancestor/version/range information to show that the search's original interval remains valid. At the
terminal decision, reject a certificate invalidated by any intervening transplant, and recover from the closest valid
recorded ancestor.

This was investigated as **M3**, retaining two historical turn ancestors (`A_R`, `A_L`) and their versions. The focused
model detects the rotation/recovery/transplant witness by a changed historical ancestor version. General correctness,
arbitrarily deep or overlapping mutations, and insert-publication safety are unproven. Questions remain: How many
ancestors suffice? Can a certificate be validated without a root-to-leaf recheck? How are updates ordered so a search
never observes a committed transplant without its invalidation marker?

### B. Transplant-aware forwarding / removed-edge hints

Publish a redirect from the old extraction edge toward the promoted successor/predecessor. A search that discovers the
old edge can follow the hint, then validate the target's current location and key-range suitability. This may avoid a
root restart.

A search paused *above* the extraction edge might not encounter the redirect if it terminates at a different locally
stable empty edge. Multiple transplants, rotations and retired redirects remain difficult. Hints alone do not prove
absence. This mechanism was not selected as a standalone fix.

### C. Mark every affected old-spine range

Update a generation or equivalent marker for every subtree whose accepted key interval shrinks. A search needs to
remember and validate the marker relevant to the range assumption it used when entering the subtree. Incrementing only
the terminal node's generation cannot repair a missing historical certificate.

This corresponds to the owner's **original Idea 4**, later discussed as **B0**. The initial conservative B0 formulation
would acquire stable ownership of the complete straight extraction path and mark all intermediate spine nodes before
transplantation. Source-level reviews found no counterexample in the examined search and duplicate-insertion schedules,
but did not prove deadlock freedom or general correctness.

**Selected refinement: delayed, sequential invalidation.** Acquire `lockStructureStable()` top-down along the complete
straight path from `sideRoot` to the extreme node without marking intermediate spine nodes. Perform transplantation
while retaining the critical write markings, including the immediate extreme parent. Then, while retaining all stable
ownership and critical markings, visit the other affected spine nodes **one at a time**, briefly mark each node,
increment its `rangeShrinkGeneration`, and unmark it. Only after all required invalidations are complete may the
critical markings and stable ownership be released. The exact order and safety of the post-transplant/pre-invalidation
interval require proof. This is **not** simultaneous whole-spine marking.

### Other explored mechanisms

- **M1, downward target rotations:** rotate the two-child target downward until it can be locally unlinked. Shared AVL
  repair can reverse a demotion rotation, posing a concrete progress/livelock risk without additional coordination.
- **M2, routing tombstones:** retain a two-child deleted node as a routing splitter. Keeping the original node attached
  violates the current detached-node return contract; a separate replacement tombstone could preserve identity but
  introduces unproven replacement, extreme-search and reclamation behavior.

For the detailed A/O investigation, see `KI010-AO-investigation.md`. For the chosen sequencing, see
`KI010-protocol-decision.md`.

## Evaluation outcome and decision

The owner selected **refined Idea 4 with stable path ownership and delayed sequential spine invalidation** as the
direction for a controlled implementation. It directly targets the old-spine range-shrink defect while aiming to
preserve optimistic reader progress during path acquisition. It is **not an accepted correctness proof or production
fix**.

Open obligations:

1. Establish the precise order of stable-lock acquisition, edge validation, transplantation, RSG increments, mark/unmark
   and release, including the predecessor mirror and an inward child.
2. Prove or refute the **post-transplant, pre-invalidation window**, particularly readers already below the marked
   extreme parent and stale insertion publication.
3. Analyze concurrent rotations, shared repair, overlapping deletes, intrinsic monitors and `writeOwnerThread` for
   safety and progress.
4. Clarify how transient marking of otherwise unchanged spine nodes fits structural-version invariant I2.
5. Preserve the original detached-node return contract and avoid root-wide serialization.

## Next controlled experiment and implementation gate

First specify and review the exact sequential protocol against current `AvlTree.java`. Only then implement a minimal
prototype and run the deterministic deep-successor and deep-predecessor false-negative regressions and
`Ki010DuplicateInsertTest` (successor 60 with inward child 62). Follow with deterministic rotation/delete overlap,
delete/delete overlap, bounded mixed stress and performance comparison. Never weaken failing assertions to obtain a
pass.

## Scope and provenance

The original analysis used `017-AvlTree-source.patch.txt` and deterministic JUnit traces. This update adds the reported
subsequent A/O analyses and user-executed tests. SharePoint-rendered source is semantic, not byte-exact current Git
content; source claims must be checked against the current checkout before implementation. `FOLLOWUP.md` tracks the
session and `HANDOFF.md` the durable branch handoff.
