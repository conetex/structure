## Tree structure and stable node identity

This document explains why the concurrent tree uses a sentinel, stable node objects, and bidirectional parent/child links.

### Why the tree uses a self-parented root sentinel

`rootSentinel` is structural infrastructure, not a map entry. Its right child is the real root and its parent points to itself.

```text
rootSentinel (sentinel, parent == self)
    \
     real root
      /   \
   entries ...
```

The sentinel gives the real root an ordinary, lockable parent. First-root publication, root replacement during rotation, upward repair, and stopping above the root can therefore use the same parent/child protocol as every other level. Without the sentinel, root publication and root rotation would need a separate global-root algorithm and separate synchronization rules.

```mermaid
flowchart TD
    S[rootSentinel sentinel] -->|right| R[real root]
    R --> L[left subtree]
    R --> Q[right subtree]
    S -->|parent| S
```

### Why rotations preserve node identity

Rotations rewire node objects; they do not swap keys and values between objects. A node therefore continues to represent the same logical entry before and after a rotation.

Stable identity is required because:

- the node-local value-update monitor must stay attached to the same logical entry;
- optimistic recovery anchors refer to nodes that may move without ceasing to exist;
- parent references can describe the node's new live ancestry;
- value updates may overlap structural repair because rotation changes topology, not entry identity; extreme deletion also preserves the detached object identity and payload, while ending its membership in the live tree.

```text
before rotation                 after rotation

      A                                  B
     / \                                / \
    x   B        objects move          A   y
       / \      links are rewired     / \
      m   y                          x   m

A still represents A; B still represents B; m stays the same subtree object.
```

### Why nodes keep a parent reference

Repair must move through the **current** topology rather than an operation's historical search path. For insertion, repair starts at the publication target (not the fresh leaf); for extreme-descendant deletion, repair starts at the removed candidate's former parent. In both cases `current.parent` lets each iteration rediscover the live predecessor after concurrent rotations or other structural changes.

The reverse link is also part of validation. An edge is accepted only when the parent points to the child and the child points back to the same parent. Rotations update both directions inside one protected structural mutation.

```mermaid
flowchart LR
    P[parent] -->|left or right| C[child]
    C -->|parent| P
    P -. both directions must agree .-> C
```

Without the parent field, the implementation would need a different algorithm for stable ancestry discovery, repair continuation, reconnecting rotated subtrees, and detecting stale relationships. Removing the field is therefore an algorithm redesign, not a local memory optimization.


### Extreme-descendant removal and detached node identity

The node-level `deleteSmallestDescendant()` and `deleteLargestDescendant()` operations remove only a strict extreme descendant of their receiver. They do not replace the receiver and do not copy a successor/predecessor key or value into another node.

The selected minimum has no left child and at most one right child. The selected maximum has no right child and at most one left child. The optional inward child is transplanted into the selected node's former parent edge. This preserves the identity of every surviving node and leaves the transplanted subtree in the same child position and key interval.

After a successful unlink, the removed object is deliberately retained as a detached node:

```text
removed.parent == null
removed.left   == null
removed.right  == null
```

Its key, value, and stored height are retained. The height is historical metadata on the detached object; it is not part of the live tree's post-delete height invariant. No live parent edge may continue to point to the removed object.

The receiver remains live and keeps its identity. Passing the root sentinel or an already detached node as receiver is rejected with `IllegalStateException`; a live receiver with no strict descendants returns `null` without mutation. The operation returns the detached node after repair completes.

The former parent is the lowest still-live node whose child edge changed. It therefore becomes the repair seed. This also explains the limited cursor-retirement handoff: if a concurrent extreme deletion removes a node already selected as another repair's cursor, the deleting operation clears that node's parent while holding its lock and starts a new repair at the node's former parent. The old repair sees a retired cursor (`parent == null`) and stops; the newer operation owns the live-tree repair obligation. This handoff is specific to one-child extreme removal and is not a general protocol for arbitrary two-child deletion.

### Why every sampled relation is revalidated after blocking

Reading a reference and later acquiring the referenced node's lock are separate events. Another rotation may change the edge between those events.

```text
Thread A                         Thread B
read current.left = X
                                 rotate; current.left = Y
lock X
revalidate current.left == X  -> false, discard and retry
```

Locks stabilize the nodes that were actually acquired; they do not retroactively prove that a previously sampled edge is still live. Every blocking acquisition is therefore followed by relation validation before the node is used as a publication or rotation input.
