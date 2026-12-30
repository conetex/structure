## Optimistic traversal and recovery

Optimistic traversal reads volatile topology without structure ownership. Correctness comes from validating versions,
bidirectional relations, and historical movement before acting on a snapshot.

### Shared search phase (insert and find)

Insert and `findInTree` share one private search phase, `optimisticSearch`. It performs the descent, the validation and
the recovery described below and reports one of two outcomes:

- **found:** `state.current` is the node holding the key;
- **missing:** the traversal state describes the validated empty edge (current node, its version, the comparison result
  that selected the edge). The tree is empty when the state has no current node; insert then publishes the first node
  below the root sentinel.

The traversal state records the validated snapshot, so the caller can continue from it. Insert revalidates it under
stable ownership and publishes. If its publication validation fails, it resumes the search at the recovered anchor
instead of restarting at the root; a restart at the root happens only when no anchor can be recovered.

`findInTree` returns the value of the found node, or `null` for a missing key. `findNodeInTree` exposes the node, which
distinguishes a missing key from a key mapped to `null`. Find never takes structure ownership and never repairs. The
value is read with a volatile read, so it observes the last completed replacement or atomic update of that node
([value-semantics.md](value-semantics.md)). It makes no statement about concurrent inserts of other keys that complete
after the search validated its snapshot.

### Snapshot contract

A usable traversal step requires all of the following:

- the observed structural versions are even and unchanged;
- the parent still points to the expected child;
- the child still points back to that parent;
- the retained recovery anchor has not moved downward since it was recorded.

Failure causes local recovery from a validated anchor or restart at the root. Measured rates are low: at most 0.0003
parent/edge retries per insert, and at most 0.02 root restarts per 1000 inserts even with 64 threads or a slow value
factory (`../branches/archive/011-optimize`).

### Why `structureVersion` is not enough

`structureVersion` answers whether topology changed during a sampled mutation interval. After mutation finishes, parity
becomes even again. A node can therefore be stable now but occupy a different ancestry position than when an insert
retained it.

#### Why optimistic recovery needs rangeShrinkGeneration

A downward rotation can invalidate the positional meaning of a retained node even after structural versions are even
again.

```mermaid
sequenceDiagram
    participant I as Optimistic insert
    participant R as Repair/rotation
    participant N as Retained node

    I->>N: record recovery anchor and generation g
    R->>N: rotate N downward
    R->>N: increment rangeShrinkGeneration to g+1
    R-->>I: mutation completes, versions are even again
    I->>N: validate generation
    N-->>I: g+1 != g, anchor rejected
```

Version parity protects **mutation-time stability**. The generation protects the **historical ancestry assumption**
carried by a recovery anchor. Neither mechanism proves AVL balance or repair completion.

The generation is raised for every node whose key range shrinks in a rotation: the rotated node, and in a double
rotation also the heavy child, which becomes a child of the pivot. Nodes that move up or are transferred keep their
range and their generation.

### Optimistic traversal while an extreme descendant is retired

Extreme-descendant deletion does not require a separate traversal generation. Its unlink protocol makes the removal
visible through the existing edge-validation protocol:

1. The former parent's child pointer is replaced inside that parent's odd/even `structureVersion` window (I2).
2. The optional inward replacement child is linked to the former parent while the same parent window is active.
3. The removed candidate's `parent` is set to `null`; its key, value, and stored height are retained on the detached
   object.

An optimistic traversal that sampled the candidate before unlink cannot silently accept that stale edge. Before
returning a found node or descending from the candidate, `optimisticSearch` rechecks the candidate's version and the
expected parent's version. The parent version changes across the unlink. The reciprocal check in `isExpectedChild` also
requires both `parent.child == candidate` and `candidate.parent == parent`, so it fails after the candidate has been
detached.

Recovery anchors apply the same rule. `tryCreateRecoveryAnchor` rejects a candidate whose parent is no longer an AVL
node (including the normal retired state `parent == null`). If a racing read still observes the old parent reference,
the former parent's changed version and no-longer-reciprocal child pointer reject that anchor. `findRecoveryAnchor` then
tries the next recorded ancestor and restarts at the root if none remains valid. This also covers a chain in which both
the current cursor and its immediate parent have been retired: a still-live higher ancestor may be used, otherwise
traversal starts again at the sentinel.

A surviving subtree transplanted from an extreme candidate remains in the same child position and within the same BST
interval. The minimum candidate has no left child and can only be replaced by its right subtree; the maximum candidate
has no right child and can only be replaced by its left subtree. Thus the surviving subtree does not undergo a range
shrink tracked by `rangeShrinkGeneration`. The replacement root's changed parent relation is validated as an ordinary
parent/child edge. Extreme-descendant deletion therefore does not increment `rangeShrinkGeneration`.

The tree-level `findNodeInTree` and `findInTree` methods use this optimistic protocol. Their semantics are
snapshot-based, not lifetime-pinning: if a lookup validates its result before an overlapping unlink, it may return the
old node (or its value) even if that node is detached before the caller uses the result. A lookup that observes the
completed unlink rejects the retired node and recovers or restarts. These methods do not promise that a returned `Node`
remains attached after return.

This guarantee does **not** extend to direct recursive `Node.find` or to live iterators from `AvlMap.iterator()` /
`reverseIterator()`. Those traversals do not validate structural versions and reciprocal parent/child relations on every
step; the iterator implementation itself documents that concurrent structural modification is unsupported. Use the
tree-level optimistic find methods when lookups may overlap extreme deletion. Snapshot creation/iteration remains
subject to its own API contract and is not made live or pinned by this change.

#### Optimistic traversal across an in-order successor transplant

Arbitrary-key deletion with a two-child target changes more than one local parent/child edge. Let
`T` be the target, `R = T.right`, and `S` the minimum node in R. When S is deeper than R, moving
S to T's position tightens the lower key bound of every node on the old left spine from R through
S's former parent. A key in `(T.key, S.key)` must belong on the left side of the promoted S after
the deletion, even though an in-flight insert may already have descended into that old right-side
spine.

The direct edge at a deep retained anchor may be unchanged, and `structureVersion` is even again
after the commit. Therefore edge/version validation alone cannot prove that the anchor's historical
key-range assumption remains valid. During the combined I2-marked transplant commit,
`rangeShrinkGeneration` is incremented for every node on the old left spine from R through S's
former parent, inclusive, excluding S. Any retained recovery anchor containing one of those nodes
is rejected when the insert resumes. The insert then recovers through another valid anchor or
restarts at the root.

The deterministic interleaving test pauses an insert for key `55` at old-spine node `61`, deletes
target `50`, and promotes successor `60`. On resumption, the next comparison is against the new
root `60`; the inserted key is published on S's left side. The strict quiescent validator then
checks BST order, identity uniqueness, reciprocal links, stored heights, and AVL balance.

For a direct successor (`S == R`), there is no deeper old left spine to invalidate. The target,
successor, and parent pointer owners are included in the I2-marked commit, and ordinary current/
parent version validation protects the changed local relations.

This test establishes the specified successor-range restart schedule. It does not establish all
delete-vs-delete, delete-vs-rotation, or lookup-vs-transplant schedules; those remain separate
concurrency validation items.

#### Why stable topology does not imply repaired metadata

The following facts are independent:

```mermaid
flowchart TD
    A[Topology stable]
    B[Stored height correct]
    C[Node balanced]
    D[Repair obligation complete]

    A -. does not imply .-> B
    A -. does not imply .-> C
    A -. does not imply .-> D
```

Publication can make a descendant reachable before height propagation reaches every ancestor. Repair can also encounter
overlapping work. An even `structureVersion` therefore permits optimistic topology reads, but readers must not infer
metadata convergence from it.

### Publication validation

At an empty edge, insert temporarily leaves the read-only optimistic mode and acquires stable, version-silent ownership
of the target. It then:

1. revalidates the unchanged version, the live parent relation, and the empty edge;
2. creates the value exactly once;
3. marks the target odd only while it writes the child pointer.

A failed validation therefore releases ownership without changing the version, and traversals through the target are not
invalidated while the value factory runs. This commit is the narrow insert-side exception to repair priority.

### What an odd version means (invariant I2)

Since branch 011, a node's `structureVersion` is odd exactly while its child pointers are written (publication,
rotation) or its `rangeShrinkGeneration` is raised. Plain stable ownership never changes the version: repair inspection,
height correction, descent, rotation-input validation, and the value factory.

Heights and `parent` fields need no marking:

- optimistic readers do not use heights;
- a `parent` change of a transferred subtree is always accompanied by a child-pointer change of its old parent, which is
  marked.

An earlier attempt to mark only pointer writes (2026-10-24) produced a balance error and was reverted. It predates the
KI001 fix, which addressed the same failure class.

The 011 implementation passed these checks:

- the interleaving suite;
- 100 runs of `a1_concurrentMapInsertSharedQueueHighParallelFastMulti3` per step;
- test hooks that assert the marks of all nodes whose child pointers change.

See [ADR](../ADRs/ADR002-structural-marking-only-for-pointer-writes.md).

### 016 implementation update — 2026-12-06

The current two-child transplant captures the old successor left spine before any pointer rewiring.
Those exact nodes are structurally marked under I2 and receive their `rangeShrinkGeneration`
increments during the locked commit. The implementation does not rediscover the spine by traversing
`target.right` after the transplant, because that path has already changed. The owner reported
`AvlTreeConcurrencyDeleteStressTest`: 127 tests, zero failures/errors/skips; this is class-level evidence,
not a full-suite run.

## KI010: current deep-transplant recovery protocol (2026-12-11)

The earlier description of a combined, continuously I2-marked whole-spine transplant and the 2026-12-06 implementation
note above are superseded. The writer stabilizes the full old extraction spine top-down without marking intermediate
nodes. It transplants while keeping the target, target parent, extracted extreme and its former parent marked. It then
visits the affected intermediate spine nodes one by one: mark, increment `rangeShrinkGeneration`, unmark. The critical
marks remain active until this pass finishes, so a traversal cannot safely accept an obsolete negative result or publish
at a stale range during the transition. Afterward stale recovery anchors are rejected by version/RSG validation or
traversal restarts. This is the selected protocol argument, supported by deterministic KI010 regressions, not a formal
proof of every interleaving.

The successor/predecessor false-negative regressions and duplicate insertion with inward successor child passed after
implementation. Recovery is not required to revisit any particular intermediate anchor: a root restart is valid.
Temporary contention test hooks were removed; KI011 separately tracks an unconfirmed update/delete hypothesis.
