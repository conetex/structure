# KI010: Protocol investigation with Models A and O

Status: investigation record, 2026-12-11. Branch: `feature/017-protocol-investigation`.

## Scope and evidence discipline

A proposed mechanisms and executable-model extensions; O independently challenged reachability, locking, search behavior
and API contracts. Their source-level claims were based on the Java code discussed in the sessions, but were not
independently re-audited against a pinned repository commit in this document. Distinguish observed JUnit failures,
model-checker results, reasoned hypotheses and open proof obligations. No production fix has been implemented.

## Confirmed production failures

1. **Deep successor false negative:** deterministic `AvlTreeDeepSuccessorFalseNegativeTest` pauses `delete(60)` on an
   old search path while `delete(50)` transplants successor 60. The first delete returns `null` although the original
   node 60 remains reachable.
2. **Deep predecessor false negative:** symmetric `AvlTreeDeepPredecessorFalseNegativeTest`, involving predecessor 40.
3. **Duplicate insertion with inward child:** deterministic `Ki010DuplicateInsertTest` pauses insertion of key 60 at
   node 80; `delete(50)` extracts successor 60 whose right child is 62, placing 62 under 65. The stale insertion resumes
   via 80, 65 and 62, then publishes a second node 60 at `62.left`. Observed JUnit diagnostics: 16 reachable nodes, two
   distinct objects with key 60, original at `RootSentinel.right` (value 60), duplicate under 62 (value 600); strict BST
   order fails. This is a confirmed observable duplicate, not merely a theoretical schedule.

The current `removedLeft` check can force a restart when successor 60 is a leaf and `65.left` becomes null; with inward
child 62, publication occurs at `62.left` and that guard does not cover it.

## Mechanism

A deep transplant moves a successor/predecessor upward across intermediate extraction-spine nodes. Their historical
accepted key ranges shrink, but the current code increments `rangeShrinkGeneration` (RSG) only at the immediate parent
of the extracted extreme node. A reader can validate a locally stable edge and return `NOT_FOUND`, or an inserter can
publish in a stale range. Stable structural ownership, odd `structureVersion` marking, and RSG are distinct mechanisms.

## Executable model-checking record

`Ki010ModelChecker.java` resides at `../../../src/test/java/com/conetex/structure/avl/test/Ki010ModelChecker.java`.

| Experiment                      | Visited states | Outcome                                                |
|---------------------------------|---------------:|--------------------------------------------------------|
| Baseline successor              |          9,228 | Violation reproduced                                   |
| Baseline predecessor            |          9,259 | Violation reproduced                                   |
| Early M3 successor              |         28,135 | Exhausted, no violation                                |
| Early M3 predecessor            |         29,502 | Exhausted, no violation                                |
| Later M3 successor              |         28,105 | Exhausted, no violation; graph changed                 |
| Later M3 predecessor            |         29,472 | Exhausted, no violation; graph changed                 |
| Unrestricted rotation baseline  |        122,008 | Violation, but counterexample did not execute rotation |
| Unrestricted rotation M3        |        500,000 | State limit reached; inconclusive                      |
| Focused ordered witness, M3 off |            154 | Witness: false negative                                |
| Focused ordered witness, M3 on  |            155 | Witness: certificate rejects false negative            |

Focused witness: reader descends `50 -> 80 -> 75 -> 70 -> 65`; a legitimate single-right rotation moves 65 above 70;
reader recovers at 65 with parent 75; writer transplants 60 into 50's position; reader reaches an empty edge. Without M3
it accepts `NOT_FOUND`; with M3, historical `A_R=50@0` (actual version 2) rejects and requests root restart. These are
bounded modeled executions, not a general correctness proof. The modeled writer extreme search is simplified; concurrent
repair, overlapping writers and full insertion publication were not exhaustively modeled.

## Candidate review

- **B0 / original Idea 4:** stable ownership of the complete straight extraction path, spine invalidation via structural
  marking and RSG. A and O found no counterexample in the examined search/duplicate scenarios. Lock-cycle freedom, mark
  ordering, overlap with rotations and other deletions remain unproven. This is a refinement of the owner's original
  Idea 4, not an independently invented algorithm.
- **M1:** rotate the deletion target downward until local unlink. A and O identified a concrete opposing-rotation risk:
  an AVL repair may rotate the target back upward. Needs demotion/repair coordination and progress proof.
- **M2:** retain deleted two-child nodes as routing tombstones. Keeping the original node attached conflicts with
  `delete(K)` returning that exact detached object. A separate tombstone replacement could preserve identity, but
  concurrent replacement, extreme searches and reclamation remain unproven.
- **M3:** reader retains historical turn ancestors `A_R/A_L` and validates versions before a negative result. Focused
  models pass; general range-certificate invariant and insert publication safety are unproven. Additional reader work
  and retries are expected.

## Common correctness contract (working, not fully proven)

Abstract key membership is separate from temporary root reachability. `delete(X)` removes only X's key; the transplanted
extreme key S stays logically present, even while temporarily unreachable between extraction and root replacement.
Candidate linearization points: new insert at child publication, update at value write, delete at target-parent edge
replacement. Every accepted negative lookup requires a moment of absence during its call. Insertion must not create two
live nodes for the same key. An additional lost-update-after-detachment schedule was raised but not tested; track
separately.

## Outcome

Following the comparison, the owner chose to **implement a refined version of their original Idea 4**, not to adopt M3.
The precise selected sequencing and unresolved race checks are documented in `KI010-protocol-decision.md`.
Implementation planning is next; no production modification has been made.
