# AVL naming and semantics inventory

**Status: working inventory, not an approved glossary.** This document records
how terms are used in the implementation, repository documentation, and
algorithmic thought experiments. Related terms are not automatically synonyms.
Where a definition or contract is still unclear, the Notes / TODOs column keeps
the question open.

## Tree structure and references

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| `Node`, `MapNode`, `MapLeafNode` | Node types used by the AVL implementation. | TODO: distinguish Java type from a node's current leaf status. |
| `RootSentinel`, logical root, start node | The sentinel holds the logical root as its right child. A start node is the node from which a particular traversal begins. | A recovered traversal may start somewhere other than the sentinel. |
| `parent`, `left`, `right` | Back pointer and child links. In a valid BST, keys in the left subtree are smaller and keys in the right subtree are larger. | Parent and child fields are written separately. A transient reference graph need not be a valid tree. |
| Live child-link reachability | Reachability from the logical root by following current `left` and `right` links. | Does not include parent fields, historical references, or thread-local references. |
| `removedLeft`, `removedRight`; historical reference | Fields that retain references to former children. | Not live child links. TODO: trace all writers, readers, and lifetimes. |
| Detached deletion target | Old target object after it has been taken out of the live topology and its links have been cleared in the modeled commit. | In the example, this is `50`, not the temporarily unreachable successor `55`. Detachment does not establish reclaimability or a linearization point. |
| `height`; stored height; structural height; AVL balance | `height` is stored metadata. Structural height is derived from the links in a specified topology. AVL balance compares child subtree heights. | An even `structureVersion` does not establish height consistency or balance. |
| `key`, `value`, `nodeValueLock` | Key and value are the node payload; `nodeValueLock` belongs to the separate value-update synchronization domain. | TODO: document exactly-once update semantics and linearization separately from topology changes. |

## Structural locking and validation

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| `writeOwnerThread`; structure owner | Records the thread holding the node's exclusive, non-reentrant structure lock. | Non-null means some thread holds it. Equality with `Thread.currentThread()` means the current thread holds it. |
| `lockStructureStable()`, `waitForWriteLock(false)` | Acquire the structure lock without changing `structureVersion`. | This is an acquisition operation, not a synonym for a state or for durable ownership. |
| Stable-locked; structure-stable | The structure lock is held and `structureVersion` is even. | Prose labels remain under review. Java monitor ownership alone does not establish this state. |
| `tLockStructureWrite()`, `waitForWriteLock(true)` | Acquire the structure lock and enter a marked mutation window. | Distinguish combined acquisition and marking from marking a lock already held. |
| `lockedMarkStructureOn()` | The existing owner increments an even `structureVersion` to odd. | Does not acquire a new lock. A mark can protect a metadata update as well as a child-link write. |
| Structurally write-marked | The structure lock is held and `structureVersion` is odd. | This is a state, not the operation that enters it. |
| `lockedMarkStructureOff()` | Ends the marked window by incrementing the odd version to even. | Does not release the structure lock. |
| `unlockStructure()` | Releases the structure lock. | TODO: document preconditions and behavior for each release path. |
| `structureVersion`; even / odd parity | Version used to validate optimistic structural observations. Odd denotes a structural mark. | Even does not establish whether the node is unlocked, live, balanced, or still covers a searched key. TODO: document wraparound assumptions. |
| `isStructureLockedByCurrentThread()` | Tests ownership by the calling thread. | Not a general locked-state test. |
| `structureIsNotMarkedByCurrentThread()` | True if the calling thread is not the owner or the version is even. | Does not imply that the node is globally unmarked. |
| `synchronized(this)`; intrinsic monitor | Java monitor used in parts of acquisition, waiting, and repair admission. | Monitor ownership and `writeOwnerThread` ownership are distinct. |
| `rangeShrinkGeneration` | Traversal recovery metadata used when a structural change can narrow a node's accepted key range. | Not repair state. An upper spine node can lose access to a key while its own child links stay unchanged. TODO: inventory increment sites, checks, and wraparound. |
| Invariant I2 | The source describes structural marking around child-pointer writes or range-shrink generation increments. | TODO: reconcile precise transition boundaries with all writers. Do not infer a mark solely from a parent-field write. |

## Traversal, search, and lookup

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| Traverse / traversal | Navigate the tree by following links. | Navigation is distinct from an operation's result or return contract. |
| `optimisticSearch()` | Internal search phase that reads and validates structural observations and can retry or recover. | TODO: map keyed and extreme-descendant variants, callers, and negative-return conditions. |
| `findInTree()` | Node-level lookup. | TODO: document its result and validation contract separately from the map API. |
| `get(key)` | Map-level value lookup. | TODO: document absence and concurrent value observation. |
| Search, find, lookup | Prose terms used for locating a key, node, or value. | Observed usage, not approved aliases. Specify whether the text means navigation, the internal search phase, a node lookup, or a value lookup. |
| `expectedParentVersion`, `expectedCurrentRangeShrinkGeneration`; snapshot | Recorded expectations checked against later observations. | Say which fields were captured and when. A local snapshot is not necessarily a snapshot of the whole tree. |
| Retry; restart; recovery anchor; `findRecoveryAnchor()` | Retrying an observation, restarting a traversal, and selecting a node from which to resume are distinct actions. | TODO: document the conditions for each and the guarantees a retained anchor must satisfy. |
| `retryRootBusy`, `retryNodeBusy`, `retryEdgeChanged` | Named retry paths used by optimistic traversal. | Keep odd-version observations separate from failed edge validation. |
| `initial-negative` | Diagnostic branch reported in KI012. | A diagnostic label, not an explanation of the defect. Equal parent version and generation in a diagnostic do not establish that a retained path still covered the key. |

## Publication, repair, and rotation

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| Publication; publication commit; empty edge | Insert installs a fresh node at an empty child edge in a short structurally owned step. | Distinct from subsequent repair. TODO: identify the precise linearization point. |
| Repair; repair invocation; repair obligation; convergence | Balancing work after publication or deletion. A repair invocation can address inconsistencies exposed by other operations. | Local balance or a completed rotation does not establish that all repair work is complete. |
| `repairLocalIteration()`; local repair | One local attempt that can retry, ascend, or descend into invalid rotation input. | TODO: inventory result variants and the conditions for passing work to another node. |
| Right-heavy; left-heavy | Input imbalance categories. Right-heavy uses single left or double right-left; left-heavy uses single right or double left-right. | The heavy side is not the rotation direction at the original subtree root. |
| `rotateLeftLocked()`; single left rotation | Promotes the right child and transfers its left subtree. | Use the baseline for the actual lock, mark, pointer, and height-write order. |
| `rotateRightLocked()`; single right rotation | Promotes the left child and transfers its right subtree. | Verify the actual write and lock order rather than assuming exact symmetry. |
| `rotateRightLeftLocked()`, `rotateLeftRightLocked()`; double rotation | The reviewed implementation rewires each double rotation in one call with its structural marks held. | Not two separately exposed single rotations with an intervening unmark. |
| Promoted pivot | In the double-rotation storyboards, the inner grandchild that becomes the local subtree root. | Storyboard usage; not an alias for every promoted node. |
| Demoted node | A node that moves below the promoted node during rotation. | A topology role, not a lock state. |
| Transfer root | Root of a subtree that is assigned a different parent during rewiring. | A parent change alone does not establish that the node is marked. |
| Attachment parent | Node whose child edge attaches the affected subtree to the rest of the tree in the storyboard. | Distinguish this role from changing parent roles inside the subtree. |
| `replaceChildLocked()` | Updates the attachment edge during a structural change. | Distinguish the child-field write from the replacement node's parent-field write. |

## Extreme extraction and transplant

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| Successor; predecessor; extreme node | In this delete path, the successor is the minimum below `target.right` and the predecessor is the maximum below `target.left`. `extreme` is the node selected by the helper. | The long-spine baseline shows successor extraction only. Do not infer predecessor write order from it. |
| Extraction spine (full descent) | Start at `target.right`, then follow only left child links to its minimum. For the predecessor, start at `target.left`, then follow only right child links to its maximum. | Example: `80 → 70 → 65 → 60 → 55`. Qualify bare *spine* where it could instead mean the code list. |
| `spine` | In the reviewed deep path, the list used for old-spine generation invalidation. Includes the side root and the former parent, but excludes the extreme. | Example: `[80, 70, 65, 60]`. List membership does not mean the increment occurs in the post-transplant loop. |
| `owned` | Nodes whose structure locks the helper acquires during descent and releases in reverse order. | Example: `[70, 65, 60, 55]`. The caller already holds `80`; this is not the complete held-lock set. |
| `sideRoot` | Child of the target on the selected extraction side. | `80` in the long-spine successor example. |
| `formerParent` | Parent of the extreme at its old edge. | `60` in the example; also the repair start for this path. |
| `replacingChild` | Optional inward child that takes over the extreme's old edge. | `57` takes over `60.left`. It does not replace deletion target `50`. |
| `target`, `targetParent`, `extreme`, `parent`, `current` | Local roles used in the delete and rotation routines. | Scope each identifier to its method. In the extraction helper, its `parent` is not necessarily `targetParent`. |
| Extraction | Cut the extreme from its old child edge and reconnect its inward child, if present. | `60.left` changes from `55` to `57`. This does not install `55` at the target edge. |
| Transplant | Install the same extreme node object at the target's former position. | `100.left` changes from `50` to `55`. The reviewed path cuts first; the terms themselves do not prescribe a write order. |
| `transplantExtremeWithStableSpine()`; stable spine | The helper acquires structure locks along its descent without marking each node on acquisition. | The prose label does not mean that the spine stays unmarked throughout the commit. |
| Delayed sequential extraction-spine invalidation | The former successor parent's generation is incremented during extraction. After the transplant, the remaining listed nodes are marked, incremented, and unmarked individually from top to bottom. | `60` increments first, then `80`, `70`, and `65` in the example. Marking and incrementing are separate operations. |
| Temporarily unreachable successor | The successor lacks a root-to-node live child path between the old-edge cut and new-edge attachment. | `60.removedLeft` and thread `D` still reference `55`. This is not the same as deleting key `55` or detaching target `50`. |

## Documentation and review rules

| Designation(s) | Meaning(s) | Notes / TODOs |
| --- | --- | --- |
| `HANDOFF*`, `KI*`, `ADR*`; log entries | Repository documentation classes with historical constraints described in `CONTRIBUTING.md`. | Follow those rules when annotating history. Do not retroactively rewrite entries to match new vocabulary. |

1. Record the exact identifier or prose usage and its source before proposing a rename.
2. Separate implementation behavior, documented intent, illustrative assumptions, and observed test evidence. If they disagree, record the discrepancy.
3. Keep unresolved terms in Notes / TODOs. Do not silently invent synonyms or infer stronger guarantees.
4. Review proposed canonical names and semantic changes before updating code, docs, tests, or diagrams.

## Sources in the repository

- `AvlTree.java`: reviewed implementation of structural locking, optimistic
  search, rotations, and deep extreme extraction.
- [Graph and Thread legend](graph-and-thread-legend.md): visual conventions.
- ../../CONTRIBUTING.md: documentation lifecycle and history.
- architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-long-spine-baseline.md:
  source-derived example for extraction, transplant, and spine invalidation.
- architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-experiments.md:
  wait-only model and its outcomes.
- architecture/algorithmic-problem-searching-during-rotation/:
  source-derived rotation examples and separate wait-only schedules.
- KIs/KI012-concurrent-delete-may-report-false-negative.md:
  observed symptom and open investigation, not a conclusion about the protocol.