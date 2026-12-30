# 016 — Arbitrary-node deletion: design review

## Summary

The project owner's clarified two-child replacement is the in-order successor: the smallest
node in `target.right`, **including `target.right` itself**. This is the standard AVL/BST
transplant. The existing strict-descendant APIs remain unchanged and are not called as
standalone operations during the arbitrary-delete commit, because they would unlink and repair
before the target replacement is complete.

The high-level design is viable:

- locate the target using the existing shared `optimisticSearch()`;
- validate and lock the found target's live parent relation;
- handle leaf / one-child targets by direct transplant;
- for two children, lock and select the inclusive successor from the right subtree;
- perform one combined, I2-marked transplant commit;
- release all mutation locks;
- invoke the existing shared repair at the first live node whose subtree height may have changed.

There is no fundamental obstacle to a staged parent-first (paste-before-cut) commit. It must not
be interpreted as assigning the successor's final right subtree before cutting it out of the old
right subtree: that naive ordering creates a cycle. The implementation sequence is specified below and is intentionally
successor-subtree-first.

## Case split

### 1. Target is a leaf

Replace the target edge in its parent with `null`, clear `target.parent`, and repair from the
former parent. If the target is the root, the parent is the root sentinel and no real AVL ancestor
needs repair.

### 2. Target has exactly one child

Replace the target edge in its parent with that child; update the child's parent; clear the
target's parent and child references. Repair from the former parent. If the target is the root,
the existing child subtree remains the root subtree.

### 3. Target has two children — in-order successor

Use the smallest node in `target.right`, **inclusive of `target.right`**. The successor has no
left child and may have one right child.

Let:

- `T` be the target;
- `G` be T's former parent;
- `L` and `R` be T's left and right subtree roots;
- `S` be the successor, found by following left edges from `R`;
- `P` be S's former parent (either `T` for a direct successor, or a node below `R`);
- `C` be S's optional right child.

The final shape is:

- `G` points to `S`;
- `S.left` points to `L`;
- if `P != T`, `S.right` points to the original `R`, after S has been cut from its old position;
- if `P == T`, `S.right` remains `C` (S was already `R`);
- if `P != T`, `P.left` points to `C`;
- `L.parent` and (when `P != T`) `R.parent` point to `S`;
- `T.parent`, `T.left`, and `T.right` are `null`;
- `S.height` initially receives `T.height`.

If `P == T`, repair starts at `S`, because `T` (the former parent of S) is retired. Otherwise
repair starts at `P`, whose left edge lost S.

## Lock acquisition

Acquire in root-to-leaf order. Do not lock the successor neighborhood first and then move upward
to the target neighborhood.

1. `G` (the target's observed parent);
2. `T`;
3. `T.left`, then `T.right`, when present (same sibling order as repair);
4. start at `R` and descend its left spine, locking each next node while retaining its parent;
5. lock `C` (`S.right`), if present.

`R` is already locked as T's right child, so it is the first node of the successor path. Retain the
entire acquired path until commit is complete. Validate every parent/child edge after any
potentially blocking acquisition. If the target's observed relation changed or it was retired,
release all locks and restart `optimisticSearch()`; if the key is then absent, return `null`.

This lock order subsumes the requested neighborhoods around the successor (`P`, `S`, `C`) and
target (`G`, `T`, `L`, `R`) without a bottom-up acquisition.

The implemented sequence first installs T's child subtrees under S, then pastes S at G, then cuts
S from P's left edge. The successor remains reachable at G before the old edge is removed.

A parent-first commit is possible, but the first paste stage must only attach S at T's old parent;
it must **not** yet assign `S.right = R` while S is still linked from P. Otherwise
`S -> R -> ... -> S` is a cycle.

With all mutation locks held:

1. Acquire stable ownership for the complete lock set. Start I2 marking on every distinct node
   whose child pointer will be written (`G`, `T`, `S`, and `P` when `P != T`). Keep all these
   marks active through the whole commit.
2. **Parent-first attachment:** replace `G`'s edge `T -> S` and set `S.parent = G`. At this
   intermediate point S still has its original children (`left == null`, `right == C`); do not
   attach L or R yet.
3. **Cut S from its old position last:** if `P != T`, set `P.left = C` and `C.parent = P` when
   non-null. If `P == T`, set `T.right = null`; S is already at G and its right child C remains
   attached to S.
4. **Finish the paste:** set `S.left = L`; if `P != T`, set `S.right = R`. Update the moved
   subtree roots' parent fields. In the direct-successor case leave `S.right == C` unchanged.
5. Clear `T.left`, `T.right`, and `T.parent`; copy the old target height to `S`.
6. Close the I2 marks only after every child/parent relation is reciprocal again, then release all
   structure locks in reverse acquisition order.

The first stage temporarily leaves the former target subtree disconnected from G, and (for a
non-direct successor) S has two incoming child references until step 3. This is not a valid
published topology. It is safe only as an internal commit interval: every affected child-pointer
owner remains marked odd, every mutation participant is locked, and traversal-range invalidation
below is applied before the interval is released. Optimistic readers must never accept an anchor
whose old key-range assumptions cross this transplant.

A simpler cut-before-paste commit can also be used if it shares the same invalidation protocol.
The project owner's preference is the staged parent-first order above, so implementation should
use it unless a deterministic test demonstrates a concrete problem. The staged commit must not
assign S's final right subtree until S has been cut from P's left edge; doing so before the cut
would form a cycle. The test/implementation contract in `../FOLLOWUP.md` preserves this precise order.

## Critical optimistic traversal issue: changed key-range boundary

This is the part that is **not** solved by mechanically extracting
`unlinkExtremeDescendant()`.

When S (the minimum of T's right subtree) moves to T's position, the lower key bound of the
successor's former left spine changes from `T.key` to `S.key`. For keys in
`(T.key, S.key)`, the correct post-delete route is now through `S.left` (the old L subtree),
whereas an in-flight insert that searched before the transplant went into the left spine of R.

`optimisticSearch()` retains only a bounded set of recent recovery anchors. Insert publication
revalidates `state.current` and its direct expected parent; it does not revalidate every ancestor
back to the root. A search may therefore be deep in the successor's former left spine while the
changed boundary at T has fallen out of its retained ancestor context. If those intermediate
spine nodes retain their old versions/generations, a stale insert could wait for their locks,
validate an unchanged local edge, and publish a key in the right subtree even though that key now
belongs to S's left subtree.

Required response:

- deterministically test an insert for a key strictly between `T.key` and `S.key`;
- pause it after it has traversed into a sufficiently deep node on the successor's former left
  spine;
- transplant T, then resume the insert;
- require the insert to restart/recover to the root and publish into the correct side of S;
- validate the complete BST/AVL structure afterward.

The private metadata is generalized to `rangeShrinkGeneration`. It participates in I2 marking
when raised and invalidates retained anchors after a key-range shrink. Rotations increment the
participants whose accepted ranges shrink. A deep successor transplant increments every node
from `target.right` through the successor's former parent, excluding `S`, within the combined
I2-marked commit.

For a direct successor (`S == R`, `P == T`), there is no deeper successor spine. T and S are
changed/marked nodes, so the ordinary current/parent version validation covers the direct case.

## Repair handoff

Release every mutation lock before starting repair.

- leaf / one-child target: former parent G;
- two-child target, deeper successor: successor's former parent P;
- direct successor: S, because T (S's former parent) is retired.

Copy `T.height` to S before unlocking. Repair recomputes S's actual height/balance (direct case) or
propagates from P through the updated right subtree to S (deeper case), then continues upward with
the existing shared convergence algorithm.

## API contract

`AbstractTree.delete(K keyToDelete)` returns the detached target node, or `null` if absent. The
detached target retains key, value, and pre-delete stored height; `parent`, `left`, and `right` are
cleared. The replacement is the existing successor node identity; no key/value copying is used.

## Task 2.3 validation evidence

A strict quiescent validator checks BST bounds, node identity uniqueness, cycle/repeated-node
absence, reciprocal parent/child edges, root/sentinel relation, duplicate keys, exact reachable
count, recomputed versus stored height, and AVL balance. It throws an assertion with the offending
key or relationship instead of printing and continuing.

The focused contract class and successor-range interleaving class were executed with Maven. Their
combined result was 12 tests, zero failures/errors/skips. The same-key deterministic overlap calls
`delete(K)` directly and uses explicit latches and bounded joins. The stress workload is fixed-seed and mutually
exclusive. The owner subsequently reported
`AvlTreeConcurrencyDeleteStressTest` passed with 127 tests, zero failures/errors/skips; this supersedes
the earlier statement that the class had not been run.

## Scope boundary

This branch implements the tree-level arbitrary-key deletion primitive. Wiring `AvlMap.remove`,
`AvlMap.clear`, and collection bulk-removal APIs is not assumed unless explicitly added to the plan.
Concurrent safety for legacy `Node.find()` and live iterators remains outside the tree-level
optimistic lookup contract.
