# KI010: Search-range correctness contract (design draft)

- Status: **working correctness requirements; not proven or implemented**. A protocol direction has been selected
  separately, but this contract is protocol-independent.
- Branch: `feature/017-protocol-investigation`.
- Scope: shared optimistic search for lookup, insertion/update and arbitrary-key deletion, including commit/publication
  validation.
- Updated: 2026-12-11.

## Evidence and motivation

Two deterministic tests demonstrate false-negative delete results after deep successor and predecessor transplantation.
The successor terminal trace was `key=60 current=65 expectedParent=80 cmp=-1 selectedChild=null`; both local structural
versions and range generations matched their snapshots. The original key 60 remained reachable at the promoted position.
A locally stable empty edge therefore did not justify global absence.

A third deterministic regression, `Ki010DuplicateInsertTest`, demonstrates **duplicate insertion** when successor 60 has
inward child 62. After `delete(50)` transplants the original 60, a stale `insert(60)` publishes another distinct node
under `62.left`. JUnit diagnostics: 16 reachable nodes, two distinct reachable key-60 objects, and a strict BST-order
violation. Therefore, search-range validity is a **publication and uniqueness** obligation as well as a negative-search
obligation.

The production protocol aims to preserve useful traversal progress after structural changes. A root-wide lock or
unconditional restart on every rotation is not an acceptable default design.

## Abstract membership and linearization (working contract)

- **Abstract membership (`Present`):** a ghost set/map of live keys and their logical node identities. It is not defined
  by instantaneous reachability from `RootSentinel`.
- **Structural reachability:** the graph of nodes reachable by child pointers from the sentinel. During deep
  transplantation, the extreme successor/predecessor may be temporarily unreachable between cutting its old edge and
  installing it at the deleted target's parent, while remaining in `Present`.
- **Identity and uniqueness:** a live key must correspond to one live node identity. Deleting key X must not delete or
  duplicate the successor/predecessor key S. A later reinsertion of a truly deleted key must honor the existing
  node-lifetime and detached-return contracts.
- **Candidate insert LP:** publication of a new child pointer (or root child); existing-key update at the value write.
  These are hypotheses requiring validation against concurrent deletion and update paths.
- **Candidate delete LP:** replacement of the deleted target X in its parent's child slot. For deep transplantation this
  removes only X from `Present`; S remains present throughout. These LP assignments are not yet a full linearizability
  proof.
- **Positive lookup:** a reported match must correspond to a live matching key at some point during the operation, with
  node/identity validation appropriate to the API.
- **Negative lookup or delete result:** an accepted `NOT_FOUND` must have a point during its operation when the key was
  absent from `Present`. A stable local null edge is insufficient if historical routing assumptions have changed.
- **Insert/update:** if K is already in `Present` at the operation's applicable LP, insertion must not publish another
  live K. Commit validation must cover recovery from a stale traversal and the publication node, not just the initial
  search result.

An additional lost-update-on-detached-node interleaving was proposed during review but has not been deterministically
reproduced; track separately rather than assuming it is established.

## Required contract

- **Search interval:** Every optimistic descent carries an *assumed admissible key interval* established by previously
  validated ancestry. The interval is a logical proof obligation, not necessarily stored as explicit key bounds.
- **Structural snapshot:** Before using a node/edge, traversal must establish the relevant structural snapshot's
  validity. This alone does not prove the assumed interval remains valid.
- **Historical interval validity:** A retained subtree can justify absence only if no intervening structural operation
  invalidated the interval assumption under which traversal entered it. The proof must cover nonlocal
  successor/predecessor transplantation and rotations.
- **Negative result:** Missing is permitted only at a validated empty edge *and* with a valid historical interval
  argument. If validity cannot be established, recover or retry rather than return missing.
- **Positive result:** Found must be validated for a live matching key/identity under the operation's contract; a
  detached or relocated node cannot be accepted solely because its key compares equal.
- **Publication and retirement:** Insert/update/delete must revalidate their commit target under relevant ownership
  rules. Search correctness and commit correctness are separate obligations. Preserve one live node per key.
- **Recovery:** An anchor is admissible only if its structural relationships and historical key-range suitability are
  established. Prefer the closest provably valid anchor; restart at root when no local proof is available.
- **Concurrency:** Invalidation publication and reader validation order must remain correct across overlapping
  rotations, successive transplants, multiple writers and searches. An even `structureVersion` alone cannot certify
  historical interval validity.
- **Visibility and progress:** State which writes and volatile observations establish the necessary happens-before/order
  relationships. Avoid unsupported assumptions of atomic whole-path marking; every mark, generation increment and unlock
  is a distinct operation.

## Minimal counterexample obligations

### False-negative successor and predecessor

For successor, the search was admitted to the old right subtree of 50 for key 60. After successor 60 replaced 50, the
old subtree rooted at 80 no longer contained 60. Search could reach the empty left edge below 65 and return missing with
locally matching versions/generations. The predecessor regression mirrors this directionally.

A candidate protocol must explain **which retained state** is invalidated and **which validation before terminal
return** observes that invalidation. Comparing only the unchanged current/parent generations cannot repair the observed
schedule.

### Duplicate insertion with inward child

When 60 has right child 62, deep extraction replaces `65.left = 60` with `65.left = 62`. A stale insertion can recover
at 80, descend through 65 and 62, and publish a second 60 at `62.left`. The `removedLeft` hint on 65 does not guard the
new publication slot on 62. A candidate must prevent duplicate publication **without relying on the immediate-parent
removed-edge hint alone**.

## Candidate designs and open proof obligations

### Historical ancestry certificate

Retain a compact certificate for the key interval under which the current subtree was entered. The writer invalidates
that certificate on operations removing keys from the historical interval; the reader validates it before accepting a
terminal outcome.

- Define a bounded/compressed certificate sound for arbitrary transplant depth.
- Prove publication/observation ordering without global serialization.
- Validate insertion's post-search publication path, not just terminal `NOT_FOUND`.
- Determine whether terminal checks can be constant-time or require path revalidation.

### Old-spine invalidation

Invalidate every node/edge whose historical accepted range shrinks, with a generation or equivalent, so a search cannot
use stale range assumptions.

- Quantify writer-side cost and prove the exact ordering of marking, mutation, RSG update and release.
- Prove readers cannot bypass an invalidated ancestor by retaining a deeper, locally stable node.
- In particular, a **delayed, sequential invalidation** design must prove safety of the post-transplant/pre-invalidation
  window while critical extraction-parent markings remain held. The selected implementation direction is documented
  separately in `KI010-protocol-decision.md`; it is not part of this contract.

### Validated forwarding

`removedLeft`/`removedRight` or another redirect may shortcut to a promoted extreme node after invalidation is detected.

- Forwarding is **not** sufficient as an invalidation proof; a stale search may terminate without seeing the old
  extraction edge.
- A forwarded anchor needs reachability, range and later-rotation/transplant validation.

## Decision criteria

- Correctness for **all three deterministic regressions**: successor false negative, predecessor false negative and
  duplicate insertion with inward child.
- Shared lookup/insert/update/delete linearizability, abstract membership and unique live identity.
- No hidden root-wide serialization; local progress preserved when provably valid.
- Explicit worst-case metadata-update, lock-hold, traversal-validation and recovery costs.
- Clear version/generation wraparound and memory-visibility reasoning, or explicit documented bounds.
- Correctness under overlapping rotations, transplants, repair and multiple writers; no new deadlock or livelock.
- No new production concrete dependencies outside `com.conetex.structure.avl` (ADR-006).

## Next design task

Review a concrete, fully ordered writer protocol against current `AvlTree.java`. Trace the three deterministic
regressions, including the post-transplant/pre-invalidation interval, and then overlapping deletions and rotation. Only
after this review implement and test the selected prototype. This document defines the criteria and does **not** certify
any particular candidate.

## Status and provenance

The owner selected a refined version of their original Idea 4 as an **implementation direction**, recorded in
`KI010-protocol-decision.md`; no production fix or general linearizability proof has been reported.
`KI010-AO-investigation.md` records the candidate investigation. `FOLLOWUP.md` tracks current work and `HANDOFF.md`
remains the durable branch handoff. Existing SharePoint content was retrieved semantically; this updated document is a
proposed replacement, not a byte-validated Git patch against the current checkout.
