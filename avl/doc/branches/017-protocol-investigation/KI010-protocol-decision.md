# KI010 protocol decision: delayed spine invalidation (refined Idea 4)

Date: 2026-12-11. Status: **owner-selected implementation direction; detailed protocol and correctness validation
pending**. Branch: `feature/017-protocol-investigation`.

## Decision and rationale

Implement the owner's original **Idea 4**, refined to minimize time during which optimistic readers see structurally
marked nodes. This is related to B0, but differs from the conservative variant that marks the entire spine before
transplantation. Do not call it proven or production-ready.

For a deep successor extraction, let `X=50`, `sideRoot=80`, `P=65` and extreme successor `S=60`, with straight path
`80 -> 65 -> 60`. The predecessor case is symmetric.

## Intended sequential phases

1. **Acquire stable ownership top-down.** Retain existing locks around target X and its parent. Acquire
   `lockStructureStable()` along the full straight path from sideRoot to extreme S, validating each next child edge
   under its parent's ownership. Intermediate spine nodes remain unmarked, so optimistic readers can still traverse
   them. Concurrent writers may work in sufficiently distant subtrees if their lock sets do not conflict.
2. **Transplant with critical write markings retained.** Apply the existing local write-marking discipline at the
   extreme parent P, S, target X and target parent, as appropriate. Perform extraction and transplantation. Keep the
   critical write markings, including P, active throughout the following invalidation phase. Retain stable ownership of
   the full path.
3. **Invalidate the remaining spine sequentially.** While critical transplant markings remain active, visit stable-owned
   spine nodes in a carefully specified order, briefly mark each node structurally, increment its RSG, then unmark it. P
   already has the required write marking and must receive its RSG update before its final unmark. Do not release any
   stable ownership before all required RSG updates are complete.
4. **Finish and release.** Once all affected spine nodes have been invalidated, unmark the remaining critical nodes and
   release structural ownership (bottom-up is the current proposal). Start normal AVL repair only after the mutation
   locks have been released.

**Important:** No phase is atomic across nodes. A single thread takes locks, marks nodes and releases them **one node at
a time**. The correctness argument must account for every interleaving and exact order. The owner's design intentionally
avoids pre-marking the whole spine. The exact invalidation order (including whether top-down is sufficient) is a
design/proof obligation, not yet a verified fact.

## Mechanisms kept distinct

- `lockStructureStable()`: writer ownership that stabilizes the node's structural mutation rights; does not itself make
  `structureVersion` odd.
- `lockedMarkStructureOn/Off()`: transient odd/even `structureVersion` visible to optimistic readers.
- `lockedIncrementRangeShrinkGeneration()`: records historical range contraction so stale recovery anchors are rejected;
  must execute under the required structural mark.

The intent is to preserve optimistic reader progress during path acquisition and much of the commit, while using the
still-marked extraction parent as a barrier during delayed spine invalidation. This barrier's sufficiency has **not**
been proven for readers already past P, readers recovering above/below P, or inserts in the inward-child case.

## Non-goals and constraints

- Do not change public `delete(K)` semantics: return the original detached node, preserving key, value and pre-delete
  stored height.
- Do not copy keys/values, add a tree-wide gate, or alter the shared AVL repair algorithm without separately justified
  evidence.
- Preserve the successor/predecessor choice made by the current implementation and its direct-neighbor and 0/1-child
  behavior.
- Maintain ADR-006 production dependency boundary.
- Do not weaken existing deterministic failing tests.

## Mandatory implementation-planning checks

1. Trace actual source lock and mark/unmark order, including Java monitors and `writeOwnerThread`; check overlapping
   deletes and repair for deadlock and livelock.
2. Prove or refute the delayed invalidation window using exact `optimisticSearch`, `tryCreateRecoveryAnchor`, and
   `insertOptimistically` steps. In particular, can a reader already below P return a stale negative before its
   validation becomes visible?
3. Establish the precise order of RSG increments relative to the transplant linearization point and to release of P/X/S
   markings. Avoid a gap where stale negative results or duplicate publication are possible.
4. Account for S with an inward child R, concurrent rotations and repair, and both successor and predecessor directions.
5. Decide whether and how intermediate spine versions can be temporarily odd without contradicting the documented I2
   interpretation. Record any invariant refinement explicitly.
6. Specify safe abort/retry behavior when a path edge changes during acquisition; never wait upward while holding
   descendant locks.

## Validation gates

1. Deterministic deep-successor false-negative regression.
2. Deterministic deep-predecessor false-negative regression.
3. Deterministic `Ki010DuplicateInsertTest` with successor 60 and inward child 62; assert exactly one reachable key 60,
   original identity, BST order and reciprocal links.
4. Deterministic overlapping rotation and delete/delete interleaving; structural invariants and operation results.
5. Bounded reproducible mixed insert/delete/lookup stress; then performance and contention comparison with a pinned
   baseline commit.

Stop and revisit the design if any correctness or progress counterexample is found. No production implementation or
validation of this chosen variant has yet been reported.
