Partial answer 1 / Brief conclusion:

Under one important assumption, I cannot initially construct the failure case you suspect:

Assumptions:
- Rotations are correctly atomic with respect to all participating nodes and links.
- Parent pointers are updated consistently.
- A repair thread actually follows the current parent path.
- A rotation repairs the node at which it is performed.
- No thread makes decisions based on stale balance or height values.

The intuition is as follows:

A node X that became unbalanced after an insertion cannot simply "disappear from the repair path" as a result of another thread's rotation unless one of the following happens:

1. The other thread rotates BELOW X.
   X remains an ancestor of the inserted node.
   The upward repair path therefore still includes X.

2. The other thread rotates AT X itself.
   X has just been repaired.
   It is not a problem if X is no longer on the path afterward.

3. The other thread rotates ABOVE X.
   X remains inside the rotated subtree.
   For a node below X, X remains on the parent path.

4. The other thread performs a single rotation at X's parent.
   X may change position relative to its parent, but if X itself is unbalanced, it does not simply disappear from the path of a node in its own subtree.

The specific suspected failure:

    "A node that needs rebalancing is rotated out of the current repair path
     by a concurrent rotation and is therefore missed."

therefore does not appear possible under these assumptions.

Important:
This does NOT mean the algorithm is correct.
It only means that, assuming properly atomic rotations, the specific mechanism you described, "a necessary rotation is suddenly no longer on the current path," does not look like the actual problem.

A different failure mechanism is much more likely:

    The sequential AVL property
        "At most one rotation is needed after an insertion"
    applies only to exactly ONE insertion in a consistent state.

With concurrent insertions, a thread can no longer safely assume after its own rotation:

    "Nothing above me can still be wrong."

While that thread was repairing the tree, other threads may have changed heights in neighboring or descendant subtrees.

So the possible problem is more likely:

    Not:
        "The node that needs repair is no longer on my current path."

    But rather:
        "I stop after my first rotation even though concurrent changes
         have since left the tree unbalanced further up."

As a next step, I would try to construct a concrete ASCII example with heights for this exact case.