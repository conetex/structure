## Repair convergence

Repair converges shared live state after publication; it is not a sequential AVL unwind owned exclusively by its
originating insertion.

### Where repair starts

Publication makes repair necessary only if the publication target's height changes (see next section). The inserting
thread still owns the target after publishing. It releases the target and starts repair **at the target**, not at the
fresh leaf. The leaf is trivially consistent, and a seed iteration there would only transfer responsibility to the
target.

```mermaid
flowchart BT
    N[new leaf] -.->|no seed iteration| T[publication target: height changed]
    T -->|height changed: ascend| P[parent]
    P -->|consistent and unchanged| S((stop))
    P -->|changed or rotated| G[higher ancestor]
```

Other entry points (`repairNodeForTest`, stress-test repair threads) start at the given node. The fresh node was
unreachable before publication, so no other insert could already own or block it.

### When publication starts repair

Adding the first child changes the publication parent's actual height from `1` to `2` and may affect every ancestor.
Full repair therefore starts.

Adding a second leaf to a parent that already has one leaf normally leaves the parent's height at `2`. That case starts
no repair. This is a safe early-start optimization because it is decided at the validated publication edge, not inferred
later from a locally stable repair snapshot.

The decision compares the target's computed and stored height after publication. If an in-flight repair has already
raised the other child's stored height, the second leaf changes the target's height as well, and full repair starts.
Updating the height locally without repair would drop the obligation towards the target's parent.

### Responsibility transitions

| Target                      | Meaning                                                                           |
|-----------------------------|-----------------------------------------------------------------------------------|
| `null`                      | obligation complete (local stop, or early stop at the first unchanged ancestor)   |
| same node                   | retry after concurrent relation/topology change                                   |
| live parent                 | ascend                                                                            |
| invalid child or grandchild | descend and repair an unsafe rotation input first (defers the current obligation) |

### Why repair sometimes moves downward

Rotation assumes that the heavy child, and for a double rotation the inner pivot, is locally usable. Concurrent
publication or overlapping repair can leave such a node reachable but temporarily unbalanced or height-inconsistent.

```text
current is left-heavy
        |
        v
inspect heavy child
   | valid                 | invalid
   v                       v
rotate safely       transfer responsibility downward
                            |
                            v
                    repair child/pivot first
```

Rotating through an invalid premise may preserve or amplify corruption. Descent is therefore prerequisite repair and
responsibility transfer, not ordinary traversal and not an attempt to keep each thread on only its own insertion path.

### Termination: stop at the first unchanged ancestor

A locally balanced node with matching stored and computed height is **not by itself** a termination proof (KI003). It
can coexist with an outstanding obligation elsewhere in the involved topology. The failed unchanged-height experiment
lost such obligations through leaks.

Branch 011 closed the leaks. Repair now stops at a node that is consistent and unchanged only if all three **run
conditions** hold:

| Condition    | Meaning                                                                                                                          | Prevents                                                        |
|--------------|----------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------|
| changed      | the run has already processed a non-`consistentUnchanged` iteration (height correction, rotation, or deferred prerequisite work) | stop at the seed or at an untouched start node                  |
| ascended     | the previous iteration ascended to this node                                                                                     | stop after a retry or after continuing to a new local root (L5) |
| not deferred | no descent to an invalid rotation input and no retry after a rotation                                                            | losing the postponed `current` (L4) or the outer parent (L3)    |

- A deferred obligation makes the rest of the run behave as before: it continues to the root.
- The conditions are three local booleans in `rebalanceRepairWithWriteLocksImpl`. No obligation stack is needed, because
  open obligations always lie on the cursor's ancestor path.
- The publication-side leaks L1 (second-child height change) and L2 (height written before a descent) are closed in the
  code.

**Invariant I4:** Whoever writes a node's height or child pointers checks that node's parent under lock or continues
there. A run therefore discharges exactly the obligations it carries. Foreign obligations are carried by the runs that
created them.

### Applicability to decreasing heights (deletion)

The repair loop's height-propagation and termination predicates are **direction-neutral**. The implementation does not
test whether a height increased or decreased:

- `hasOutstandingRepair(node)` reports an obligation when the recomputed height differs from the stored height, or the
  balance factor is outside `[-1, +1]`.
- `repairLocalIterationWithParentAndCurrentMonitors` recalculates a stale height and transfers the obligation to the
  parent. It also enters local rebalance when the height is unchanged but the balance is invalid. The height comparison
  therefore detects a shrink just as it detects a growth.
- After a rotation, continuation selection checks the rotated-down `current`, the new live parent of `current`, and
  (when different) the former parent. An outstanding node is returned as the next target. An invalid rotation input is
  returned as a downward target.
- The outer loop has no “stop after first rotation” rule. A rotation contributes to `changed`; the loop can continue to
  another ancestor and rotate there. If a rotation leaves `current` to be retried, or repair descends to an invalid
  rotation input, `obligationDeferred` becomes true. `deferred` is sticky for the rest of the run and prevents the
  run-level early exit; if local continuation otherwise returns `null`, the loop falls back to the previous parent and
  continues upward.

The run-level early exit remains conditional. `earlyRepairExitAllowed()` is sampled once at the beginning of the run
(production default: `true`; test fixtures can disable it to force conservative ascent). When enabled, the loop stops
only at a node reported as `consistentUnchanged`—recomputed height equals stored height **and** the node is
balanced—after this run has already processed a non-unchanged iteration, after the previous iteration ascended to this
node, and with no deferred obligation. An unchanged height with an invalid balance is not an absorbing point.

This also gives the deletion termination argument. Assume a previously valid AVL tree with correct stored heights, and
consider one deletion whose structural change is committed at a node's former parent. That former parent is the lowest
still-live node whose child edge has changed, so it is the correct repair seed; the removed node is no longer a live
repair target. Repair must be invoked even if the former parent's stored height is numerically unchanged, because the
balance factor can have changed and can now require a rotation (as node `2` does in the example below).

For an extreme-node splice in a valid AVL tree, the candidate has no child on the extreme side and at most one child on
the other side. AVL balance bounds that surviving child to height at most `1`, so the splice creates a one-level height
reduction at the former parent. As that reduction is propagated upward, an ancestor whose recomputed height is smaller
must update its height and pass the obligation upward; an ancestor whose height is unchanged but whose balance is
invalid must rotate. The first ancestor reached by upward propagation whose recomputed height equals its old stored
height and whose balance is valid is absorbing: its subtree has the same height as before the deletion, so the parent
sees the same child height as before and this deletion creates no new height/balance obligation above it. This reasoning
is independent of whether the propagated height change is positive or negative.

#### Example: deleting the smallest descendant can require multiple rotations

The following valid AVL subtree can be built by inserting `5, 7, 2, 11, 1, 4, 6, 9, 10, 3, 12, 8` in that order. The
receiver is node `5`; its smallest strict descendant is the leaf `1`.

```text
                  5 (h=5)
                /        \
           2 (h=3)       10 (h=4)
           /    \       /      \
       1 (h=1) 4 (h=2) 7 (h=3) 11 (h=2)
                 /     /   \             \
             3 (h=1) 6 (h=1) 9 (h=2)      12 (h=1)
                                  /
                              8 (h=1)
```

After unlinking `1`, node `2` still recomputes to height `3`, but its balance is `-2`. It is therefore **not**
`consistentUnchanged` and must be rotated. A right-left rotation at `2` makes `3` the local root and reduces that
subtree's height from `3` to `2`. The continuation check then finds node `5` still unbalanced: its left subtree has
height `2`, its right subtree height `4`. A second right-left rotation at `5` is required. The resulting root is `7` and
the whole subtree has height `4`.

```text
                  7 (h=4)
                /        \
           5 (h=3)       10 (h=3)
           /    \       /      \
       3 (h=2) 6 (h=1) 9 (h=2) 11 (h=2)
        /   \          /             \
    2 (h=1) 4 (h=1) 8 (h=1)         12 (h=1)
```

In the current code, the first rotation's local continuation selects the former parent `5` because
`hasOutstandingRepair(5)` is true. The same repair invocation therefore performs the second rotation. No “one rotation
per run” limit is present. In this example there is no unchanged, balanced real ancestor before the top-level rotation;
repair then reaches the `RootSentinel` and exits above it.

#### Preconditions for reusing this loop after deletion

The direction-neutral argument proves reuse of the **repair algorithm**, not the correctness of a deletion
implementation. A deletion path must still:

1. Commit each child-pointer change under stable structure ownership and mark exactly the affected child-pointer writer
   nodes as required by I2.
2. Start or transfer repair responsibility at the removed node's former parent, so every changed subtree height is
   checked above the mutation (I4). It must invoke repair even when the former parent's stored height is unchanged,
   because its balance may have become invalid.
3. Avoid writing ancestor heights or child pointers without checking that node's parent under lock or continuing there.
   The run-level early exit is sound only while I4 holds for **all** writers, including deletion.
4. Define the repair-cursor lifecycle for nodes that an overlapping extreme-descendant deletion retires. The restricted
   handoff protocol is described below; it does not establish a general retirement protocol for arbitrary-key deletion.
5. Start from a valid, height-consistent tree. Early-exit repair is not a general healer for pre-existing corruption
   (KI006).

Subject to these preconditions, the existing repair loop is reused for a deletion-induced downward height change
**without disabling its conditional early exit and without introducing a delete-specific repair loop**. The
extreme-descendant operation performs the documented cursor handoff when it retires a node that another repair may have
selected. The project owner reported all existing and new tests green on 2026-12-06, including the corrected
`AvlTreeOptimisticTraversalRetirementTest`. The focused evidence includes both cursor-handoff lock-winner orders,
delete/insert and delete/rotation interleaving, same-receiver and opposite-end deletes, bounded stress with
inserts/deletes/lookups, and optimistic find/insert recovery after retiring the current candidate and its immediate
parent. Exact IDE command lines were not retained in the session. These tests cover the implemented operations and
exercised schedules; they are not a proof of all possible executions or arbitrary-key deletion. KI005 remains open for
general deletion and all behavior outside the explicitly implemented extreme-descendant scope.

#### Repair-cursor retirement and responsibility handoff

The shared repair driver releases its parent/current structure locks after each local iteration and retains the next
target as a node reference. An overlapping extreme-descendant deletion can therefore remove a node that an older repair
invocation has selected as its next cursor. For the restricted operation shape, this does not require a tree-wide gate
or a generic cursor-redirect structure, provided the unlink and repair handoff obey all of the following rules:

1. The unlinker holds the removed candidate's former-parent path and the candidate itself under stable structure
   ownership. If the candidate has its sole replacement child, the replacement child is locked as well.
2. The unlink commit changes the former parent's child pointer under its I2 mark, updates the replacement child's
   `parent` when present, and sets the removed candidate's `parent` to `null` before releasing the candidate lock. The
   candidate's own child pointer is cleared under its own I2 mark when a replacement child is transplanted.
3. The unlinker releases every mutation lock before starting repair. It then invokes the shared
   `rebalanceRepairWithWriteLocksImpl` at the removed candidate's former parent, even if that parent's stored height is
   numerically unchanged. This repair owns the height/balance obligation created at the live parent edge.
4. An older repair that had already sampled the candidate's former parent but was waiting for its locks fails the
   reciprocal parent/child validation after the unlink and retries. On the next pass it observes
   `candidate.parent == null` and terminates that retired cursor. A repair that reaches the cursor only after detachment
   observes the same null parent and terminates immediately.
5. If the former parent is itself retired by a still later extreme-descendant deletion before an older repair can
   process it, the later unlinker repeats the same protocol and starts repair at that node's former parent. The
   responsibility is thereby transferred along the live ancestor chain.

In `repairLocalIteration`, a null `current.parent` is consequently an intentional terminal state for a retired cursor,
not an impossible condition or a retry target. This local termination is safe only because the unlinker has taken over
the live-tree obligation by starting repair at the former parent. It is not a generic rule that arbitrary callers may
detach repair cursors without initiating that handoff. The arbitrary-key delete implementation has its own documented
repair seeds, but its full overlap with already-running repair cursors remains part of the open concurrency validation.

This handoff is scoped to extreme-descendant deletion: the candidate has no child on the selected extreme side and has
at most one replacement child on the opposite side. It must not be generalized to two-child deletion without a separate
proof. `AvlTreeExtremeDeleteCursorHandoffTest` specifies both lock-winner orders for a prepared pending-repair cursor.
`AvlTreeExtremeDeleteInterleavingTest` additionally covers delete-versus-insert, delete-versus-rotation, same-receiver
deletes, opposite-end deletes, and optimistic tree-level lookup after candidate detachment.
`AvlTreeExtremeDeleteStressTest` combines inserts, both deletion directions, and optimistic lookups under a bounded
concurrent workload. The project owner reported all existing and new project tests green on 2026-12-06, including the
corrected `AvlTreeOptimisticTraversalRetirementTest`. The focused evidence includes both cursor-handoff lock-winner
orders, delete/insert and delete/rotation interleaving, same-receiver and opposite-end deletes, bounded stress with
inserts/deletes/lookups, and optimistic find/insert recovery after retiring the current candidate and its immediate
parent. Exact IDE command lines were not retained in the session. These tests cover the implemented operations and
exercised schedules; they are not a proof of all possible executions or arbitrary-key deletion.

Rationale and alternatives: [ADR003: early repair termination](../ADRs/ADR003-early-repair-termination.md). The bounded
deletion decision and cursor-handoff protocol are recorded
in [ADR-004](../ADRs/ADR004-extreme-descendant-deletion-shares-repair.md). Historical insert-only context remains in
ADR003 and [KI005](../KIs/solved/KI005-concurrent-deletion-is-incomplete.md); the later annotations and ADR-004 clarify
the restricted extreme-descendant applicability without rewriting those historical records.

#### Arbitrary-key deletion repair handoff

The arbitrary-key primitive `AbstractTree.delete(K)` reuses this shared repair loop; it does not
introduce a deletion-specific repair algorithm. Its repair seed is the lowest live node whose
child edge or subtree shape changed:

| Delete case                                      | Repair seed               | Reason                                                          |
|--------------------------------------------------|---------------------------|-----------------------------------------------------------------|
| Leaf or one-child target                         | target's former parent    | its child edge was replaced                                     |
| Two children, successor deeper than target.right | successor's former parent | its left edge lost the successor                                |
| Two children, successor is target.right          | successor                 | the target, which was the successor's former parent, is retired |

The successor receives the target's stored height before mutation locks are released. Every
mutation lock is released before the shared repair routine is invoked. Repair is invoked even when
the seed's stored height is numerically unchanged, because its balance may have become invalid.
The direction-neutral height and balance predicates described above handle a deletion-induced
height reduction as well as insertion-induced growth.

The structural commit and optimistic traversal invalidation are separate from repair convergence:
I2 protects the pointer-write interval, and `rangeShrinkGeneration` invalidates stale key-range
anchors on the old left spine for a deep successor transplant. Neither mechanism discharges the
height/balance obligation; the shared repair routine does that after the commit.

The focused validation for this primitive currently includes sequential delete contract cases, a
deterministic same-key delete overlap, and the successor-range insert interleaving. The bounded
mixed stress test and full suite were not run in that validation scope. Ancestor/descendant and
successor-path delete conflicts, delete-vs-rotation schedules beyond the successor-range boundary,
and optimistic lookup overlap during transplant remain open. In particular, the restricted
repair-cursor retirement handoff specified for extreme-descendant deletion must not be assumed to
prove every arbitrary-delete cursor-retirement interleaving without dedicated tests.

### Review invariant

Every iteration discharges its obligation or transfers it to an explicit target. No branch may silently discard
responsibility because one local predicate appears stable. Every new writer of heights or child pointers must keep I4,
and the run conditions must not be simplified.

### 016 arbitrary-delete validation update — 2026-12-06

The arbitrary two-child delete now shares the extreme-descendant operation through
`replaceNodeToDeleteByExtremeDescendant(boolean smallest, Node nodeToDelete)`. The null parameter
preserves strict-extreme unlink behavior; the non-null parameter performs the successor replacement
commit. The successor's target subtrees are installed first, it is pasted at the target's former
position second, and it is cut from its old parent last. Repair still begins only after mutation
locks are released. The owner reports `mvn -Dtest=AvlTreeConcurrencyDeleteTest test` passed with
127 tests and zero failures/errors/skips. This does not mean the complete Maven suite was run or
prove every possible concurrent execution; KI005 remains open for the scope listed there.

## KI010 deep-transplant repair handoff update (2026-12-11)

The shared repair algorithm and its seed-selection rules remain unchanged. For deep successor/predecessor
transplantation, stable ownership covers the full old extraction path. Critical child-pointer owners remain I2-marked
during transplantation and the following sequential RSG invalidation of intermediate spine nodes. Each intermediate node
is marked only briefly while its generation is raised. The critical marks and all mutation locks are released before
shared repair begins. This invalidation protects historical optimistic search ranges; it does not discharge the
height/balance repair obligation.

The earlier statement that deep arbitrary-delete overlap and mixed stress had not been exercised is historical: later
targeted rotation-before-extraction, overlapping-deletion, KI010 regressions and bounded mixed-operation stress passed.
The tests do not establish complete cursor-retirement or liveness correctness for every possible concurrent schedule.
