# Correctness analysis of the concurrent AVL repair algorithm

I analyzed the described core idea as an abstract concurrent AVL algorithm, independently of any specific Java implementation.

## Short answer

**The fact that a concurrent rotation changes the current parent path alone probably does not allow us, under sound assumptions, to construct a case where a node no longer on the path still needs to rotate because of that insertion.**

The reason is an important structural property of a rotation:

> If a rotation removes a node from the current ancestor path of an insertion, then after the rotation the inserted node is no longer in that node's subtree either. Its height can therefore no longer affect the removed node.

**However,** the statement

> "Repair can always stop after a rotation"

is not correct in the concurrent case without an additional invariant.

The classical AVL proof (“at most one rotation per insertion”) assumes that exactly **one** insertion is performed on an AVL-correct tree.

With multiple concurrent insertions, a rotation can create a locally AVL-correct subtree whose height is still greater than its height in the initial state. Repair would then need to continue upward.

That seems to me a much more likely source of a conceptual error.

---

# 1. Why a rotation cannot “hide” a relevant ancestor

Consider a right rotation around `z`.

Before:

```text
          z
         / \
        y   D
       / \
      A   B
```

After:

```text
          y
         / \
        A   z
           / \
          B   D
```

Let the inserted node be `x`.

## Case A: x is in A

Before:

```text
x ... A -> y -> z -> ...
```

After:

```text
x ... A -> y -> ...
```

`z` is no longer an ancestor of `x`.

But for precisely that reason, a height change in `x` can no longer affect the balance of `z`.

Thus, `z` is not “overlooked”; rather, `z` is simply no longer relevant.

---

## Case B: x is in B

Before:

```text
x ... B -> y -> z -> ...
```

After:

```text
x ... B -> z -> y -> ...
```

`z` remains on the path.

---

## Case C: x is in D

Before:

```text
x ... D -> z -> ...
```

After:

```text
x ... D -> z -> y -> ...
```

Here too, `z` remains on the path.

---

## Consequence

If

* parent pointers are always consistent,
* the rotation is published atomically,
* repair always follows the **current** parent pointers,

then a rotation cannot remove a node from the repair path while the inserted node remains in that node's subtree.

A scenario of the form

```text
rotation changes the path
    ->
important ancestor disappears from the path
    ->
and is therefore overlooked
```

is structurally impossible.

---

# 2. Where the classical AVL proof breaks down in the concurrent case

The sequential AVL proof is:

1. The initial tree is AVL-correct.
2. Exactly one insertion occurs.
3. The first unbalanced node is found.
4. A rotation is performed there.
5. The rotation restores the original subtree height.
6. Therefore, no new error can occur farther up.

Step 5 is the key.

In the concurrent case, the subtree may already have grown due to several simultaneous insertions.

Then:

```text
lokal AVL-korrekt
    !=
original height restored
```

As a result, a parent farther up may remain unbalanced.

---

# 3. Concrete state

We use:

```text
height(null) = 0
height(leaf) = 1
balance(v) = height(left) - height(right)
```

Initial state:

```text
                    p
                   / \
                  L   z
                     / \
                    y   d
                   / \
                  a   b
```

Heights:

```text
height(a) = 1
height(b) = 1
height(d) = 1

height(y) = 2
height(z) = 3
height(L) = 2
```

Therefore:

```text
balance(p) = 2 - 3 = -1
```

The tree is AVL-correct.

---

# 4. Two concurrent insertions

Thread T1 inserts below `a`.

Thread T2 inserts below `b`.

Afterward:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Heights:

```text
height(a) = 2
height(b) = 2

height(y) = 3
height(d) = 1

height(z) = 4
```

Balance factors:

```text
balance(y) = 0
balance(z) = +2
```

The interesting part is:

```text
balance(z)      = +2
balance(z.left) =  0
```

This state can occur with multiple concurrent insertions, but it is not the classical sequential insertion case.

---

# 5. Rotation at z

Thread T1 rotates `z` to the right.

Before:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

After:

```text
              y
             / \
            a   z
           /   / \
         a1   b   d
               \
                b1
```

New heights:

```text
height(a) = 2
height(b) = 2
height(d) = 1

height(z) = 3
height(y) = 4
```

Balance factors:

```text
balance(z) = +1
balance(y) = -1
```

The subtree is locally AVL-correct.

---

# 6. The actual problem

The subtree still has height 4.

Before:

```text
subtree height = 3
```

After both insertions, even after the rotation:

```text
subtree height = 4
```

Thus:

```text
rotation performed
but
subtree height not restored
```

Parent node `p` now sees:

```text
              p
             / \
            L   y
```

with:

```text
height(L) = 2
height(y) = 4

balance(p) = -2
```

Therefore, `p` is unbalanced.

---

# 7. Does this automatically cause an error?

No.

If T2 continues its repair, its current path is now:

```text
b1 -> b -> z -> y -> p -> ...
```

T2 can then find and repair `p`.

The state therefore proves only that:

> After a rotation, the rotating thread must not automatically conclude that there is nothing left to do above it.

---

# 8. When does a permanent balance error occur?

The error persists if all remaining repair threads stop prematurely.

Beispielsweise:

```text
T1 inserts a1
T2 inserts b1
```

Danach:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Sequence:

```text
T2 examines y
T2 is interrupted
```

Then:

```text
T1 reaches z
T1 detects balance(z)=+2
T1 rotates z
T1 stops repair
```

Now:

```text
              p
             / \
            L   y
               / \
              a   z
                 / \
                b   d
```

with:

```text
balance(p) = -2
```

If T2 aborts after resuming because of a version change, a parent change, or an ownership rule, no one repairs `p`.

An AVL error then persists.

---

# 9. Safe termination condition

Unsicher:

```java
if (rotationPerformed) {
    return;
}
```

Conceptually, this would be safer:

```java
if (rotationPerformed &&
    subtreeHeightDidNotIncrease) {
    return;
}
```

The actual condition is:

> After a rotation, repair may stop only if the repaired subtree's height is no greater than the height that would otherwise need to be propagated upward.

---

# 10. Other suspicious areas

## a) Grandparent node

The connection

```text
grandparent -> oldRoot
```

must be changed atomically to

```text
grandparent -> newRoot
```

be changed atomically.

Otherwise, correctly rotated subtrees may be attached incorrectly to the overall tree.

---

## b) Parent pointers

A rotation changes several pointers at once:

```text
child
parent
grandparent
```

Repair must never accept a mixture of the old and new states.

---

## c) Height values

If heights can be changed outside the rotation locks, decisions may be based on inconsistent heights.

---

## d) Revalidation after acquiring locks

After waiting for a write lock, all assumptions should be checked again:

```text
parent unchanged?
child unchanged?
subtree root unchanged?
version unchanged?
```

---

## e) Optimization: “a sibling was inserted”

The statement

```text
A sibling was inserted
=> no repair is needed
```

is plausible sequentially.
In the concurrent case, however, it must be guaranteed that:

* both children actually have the assumed heights,
* no concurrent insertion occurred,
* no rotation was active at the same time.

Otherwise, a height change may be incorrectly discarded.

---

# Conclusion

My current assessment:

1. **A required rotation candidate “hidden” solely by a path change cannot be constructed if rotations are correct.**
2. **The rule “stop after a rotation” is much more questionable in the concurrent case than in a sequential AVL tree.**
3. States of the following form are especially critical:

```text
balance(z)      = ±2
balance(child)  = 0
```

which can arise from multiple simultaneous height changes.

4. In such situations, a rotation can repair the subtree locally without restoring its original height.
5. This can make another rotation necessary above it.
6. The error becomes permanent if all responsible repair threads terminate before performing that additional rotation.

**My strongest hypothesis is therefore not a “path-loss problem,” but a “height-propagation/repair-termination problem.”**

# NEXT...

Yes, this is exactly where the idea becomes interesting.

When I referred to

> subtreeHeightDidNotIncrease

I did not mean the height of `z` itself after rotation, but the height of the entire rotated subtree from the perspective of `z`'s former parent.

In practical terms:

```text
      p
      |
      z
     / \
    y   D
   / \
  A   B
```

After the right rotation:

```text
      p
      |
      y
     / \
    A   z
       / \
      B   D
```

The relevant question is:

> Is the height of the subtree rooted at y after the rotation greater than the height of the subtree rooted at z before insertion?

Because only this information propagates to p.

---

## Why this works automatically in a sequential AVL tree

The classical AVL proof implicitly uses:

```text
height(before insertion)
    ->
insert
    ->
erste unausgeglichene Stelle z
    ->
rotation
    ->
height(after rotation)
=
height(before insertion)
```

That is the actual reason one may stop immediately above z.

Not simply because a rotation occurred.

Rather, it is because the repaired subtree's height returns exactly to its previous value.

Therefore, nothing about p can have changed.

---

## Specifically for your concurrent case

Assume:

```text
p
|
z
```

and thread T1 performs a rotation at z.

If T1 simply says afterward:

```java
return;
```

then it implicitly assumes:

```text
height(subtree_after_rotation)
<=
height(subtree_before_insertion)
```

If instead:

```text
height(subtree_after_rotation)
=
height(subtree_before_insertion)+1
```

then p has indeed seen a height change.

The following may then hold:

```text
BF(p) = ±2
```

and another rotation above may become necessary.

---

## The interesting concurrent counter-case

Imagine:

```text
T1 inserts at the lower left
T2 inserts at the lower right
```

both below the same larger subtree.

The sequential proof considers only:

```text
one insertion
```

so the height increases by at most 1 along a path.

With two concurrent insertions, however, the following can happen:


# NEXT...

The main point of my previous answer was:

> **The fact that concurrent rotations change the current parent path alone does not seem to allow a case where a required rotation candidate permanently disappears from the repair path and is therefore overlooked.**

However, I also pointed out another possible weakness:

> **The assumption that “repair can always stop after the first rotation” is not automatically supported by the classical AVL proof in the concurrent case. The proof that “at most one rotation is needed per insertion” applies to a single insertion into an AVL-correct tree, not necessarily to multiple concurrent insertions.**

I then argued:

- If a rotation removes a node from the current ancestor path, the inserted node is no longer in that node's subtree afterward.
- Therefore, the inserted node's height change can no longer affect that removed node.
- For this reason, a pure “path-loss problem” seems unlikely.

Instead, the following possibility is much more interesting:

- Multiple insertions can cause height changes in the same part of the tree at the same time.
- A rotation may then create a locally AVL-correct subtree.
- Nevertheless, that subtree may remain taller than it was before the concurrent changes.
- As a result, an ancestor above the rotation may remain unbalanced.
- If the rotating thread then stops immediately and no other thread propagates the height change upward, a balance error may persist permanently.

In short:

> **A lost repair path seems less suspicious than an error in the assumption that repair always ends after the first successful rotation.**

This suggests examining the correctness of the repair termination condition more closely:

```java
if (rotationPerformed) {
    return;
}
```

This rule is correct in a sequential AVL tree.

In the concurrent case, a stronger condition may be needed instead, such as:

```java
if (rotationPerformed &&
    subtreeHeightDidNotIncrease) {
    return;
}
```

The essential question is:

> After a rotation, is it guaranteed that no relevant height change needs to be propagated upward?

If the answer is “no,” then a permanent balance error is possible in principle, even if every individual rotation is correct and protected by write locks.



# NEXT...

# Step-by-step analysis of example 8

Yes. I will use the example from the uploaded file algoCheckTeamsCopi.md and work through the actual heights, balance factors, and repair paths step by step. 【1-779c93】

This shows that:

> The described tree state is mathematically possible. The two insertions and the rotation can indeed leave `p` unbalanced.

However:

> For this to become a **permanent** balance error, an additional concrete termination, ownership, or validation rule must prevent the second repair thread from continuing to `p`.

---

# 1. Definitions

We use:

```text
height(null) = 0
height(leaf) = 1

balance(v) =
    height(v.left) - height(v.right)
```

Therefore:

```text
balance(v) ∈ {-1, 0, +1}
```

for an AVL-balanced node.

---

# 2. Initial tree

The initial tree is:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
```

The subtrees/nodes have the following heights:

```text
height(a) = 1
height(b) = 1
height(d) = 1

height(y)
    = 1 + max(height(a), height(b))
    = 1 + max(1, 1)
    = 2

height(z)
    = 1 + max(height(y), height(d))
    = 1 + max(2, 1)
    = 3

height(L) = 2
```

Therefore, for `p`:

```text
balance(p)
    = height(L) - height(z)
    = 2 - 3
    = -1
```

Thus, the initial tree is AVL-correct.

Both `y` and `z` are balanced as well:

```text
balance(y)
    = height(a) - height(b)
    = 1 - 1
    = 0

balance(z)
    = height(y) - height(d)
    = 2 - 1
    = +1
```

---

# 3. Thread T1 inserts `a1`

Thread `T1` inserts a new node below `a`:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
           /
         a1
```

The heights then change along the path:

```text
a1 -> a -> y -> z -> p
```

The new height of `a` is:

```text
height(a)
    = 1 + max(height(a1), height(null))
    = 1 + max(1, 0)
    = 2
```

If only T1's insertion were visible at this point, we would get:

```text
height(y)
    = 1 + max(2, 1)
    = 3

balance(y)
    = 2 - 1
    = +1
```

`y` would still be balanced.

For `z`, we get:

```text
height(z)
    = 1 + max(3, 1)
    = 4

balance(z)
    = 3 - 1
    = +2
```

`z` would already be unbalanced.

If `T1` rotated now without contention, this would be the classical LL case.

---

# 4. Thread T2 concurrently inserts `b1`

Thread `T2` inserts a new node below `b`:

```text
              p
             / \
            L   z
               / \
              y   d
             / \
            a   b
           /     \
         a1       b1
```

Now:

```text
height(a) = 2
height(b) = 2
```

Therefore:

```text
height(y)
    = 1 + max(2, 2)
    = 3

balance(y)
    = 2 - 2
    = 0
```

For `z`:

```text
height(z)
    = 1 + max(3, 1)
    = 4

balance(z)
    = 3 - 1
    = +2
```

We therefore obtain the important concurrent state:

```text
balance(z)      = +2
balance(z.left) = balance(y) = 0
```

This state does not arise here from a single sequential insertion into an AVL-correct tree. It results from combining two height changes.

---

# 5. Possible sequence for the two repair threads

Assume the following sequence:

```text
1. T1 inserts a1 below a.
2. T2 inserts b1 below b.
3. Both insertions are structurally published.
4. T2 begins repair at b or y.
5. T2 untersucht y.
6. T2 finds that y is balanced with balance(y) = 0.
7. T2 is interrupted.
8. T1 continues upward and reaches z.
9. T1 finds balance(z) = +2.
10. T1 rotates z to the right.
```

Step 6 is important:

```text
balance(y) = 0
```

This does not mean that the height of `y` has not changed.

Before the insertions:

```text
height(y) = 2
```

After both insertions:

```text
height(y) = 3
```

Thus, `y` is locally perfectly balanced, but its height has still increased by one.

This is a crucial distinction:

```text
balance unchanged or valid
```

does not mean:

```text
height unchanged
```

---

# 6. T1 rotates at `z`

Before the rotation, the relevant subtree looks like this:

```text
              z
             / \
            y   d
           / \
          a   b
         /     \
       a1       b1
```

Given:

```text
balance(z) = +2
balance(y) = 0
```

`T1` performs a single right rotation at `z`.

After the rotation:

```text
              y
             / \
            a   z
           /   / \
         a1   b   d
               \
                b1
```

The parent relationships change from:

```text
parent(z) = p
parent(y) = z
parent(b) = y
```

to:

```text
parent(y) = p
parent(z) = y
parent(b) = z
```

The connection from `p` must also be updated:

```text
p.right = y
```

---

# 7. Heights after the rotation

The height of `a` remains:

```text
height(a) = 2
```

The height of `b` remains:

```text
height(b) = 2
```

The height of `z` after the rotation is:

```text
height(z)
    = 1 + max(height(b), height(d))
    = 1 + max(2, 1)
    = 3
```

The balance factor of `z` is:

```text
balance(z)
    = height(b) - height(d)
    = 2 - 1
    = +1
```

Thus, `z` is AVL-correct.

The new subtree root `y` has height:

```text
height(y)
    = 1 + max(height(a), height(z))
    = 1 + max(2, 3)
    = 4
```

The balance factor of `y` is:

```text
balance(y)
    = height(a) - height(z)
    = 2 - 3
    = -1
```

`y` is also AVL-correct.

The entire rotated subtree is therefore locally AVL-correct:

```text
balance(z) = +1
balance(y) = -1
```

---

# 8. Comparing subtree heights

Before the two insertions, the subtree under `p.right` had height:

```text
height(z_before) = 3
```

After both insertions and the rotation, the same logical subtree has height:

```text
height(y_after) = 4
```

Therefore:

```text
height(subtree_after_rotation)
    =
height(subtree_before_insertions) + 1
```

The rotation balanced the subtree locally but did not restore its original height.

This is exactly where the usual sequential inference fails:

```text
rotation performed
    =>
subtree height restored to its previous value
    =>
nothing can have happened above
```

In this concurrent state, only the following holds:

```text
rotation performed
    =>
rotated subtree locally AVL-correct
```

But the following does not hold:

```text
rotation performed
    =>
height change fully absorbed
```

---

# 9. Effect on `p`

After the rotation, the overall tree is:

```text
              p
             / \
            L   y
               / \
              a   z
             /   / \
           a1   b   d
                 \
                  b1
```

For `p` now:

```text
height(L) = 2
height(y) = 4
```

Therefore:

```text
balance(p)
    = height(L) - height(y)
    = 2 - 4
    = -2
```

`p` is unbalanced.

The rotation at `z` was therefore insufficient. Further repair is required above it.

This is exactly the state described in section 8 of the file. 【1-779c93】

---

# 10. May T1 stop after its rotation?

If T1's algorithm is:

```java
rotateRight(z);
return;
```

then `T1` ends immediately after the rotation.

This is problematic in this sequence because, from `p`'s perspective, the height of its right subtree is still increased:

```text
before: 3
after: 4
```

Therefore, `T1` must either continue to `p` itself or reliably ensure that another repair thread propagates this height change.

The condition:

```java
if (rotationPerformed) {
    return;
}
```

is not sufficiently justified for this concurrent state.

---

# 11. Can T2 still repair the error?

Yes.

The sequence so far does not prove a permanent error.

After the rotation, `b1` is on the following current parent path:

```text
b1 -> b -> z -> y -> p
```

If `T2` correctly follows the current parent pointers after being interrupted, it can eventually reach `p`:

```text
T2 untersucht z
T2 untersucht y
T2 untersucht p
T2 sees balance(p) = -2
T2 repariert p
```

In this case, the temporary AVL error at `p` is transient.

Therefore:

> The rotation at `z` can cause or leave behind a second required rotation at `p`. This alone does not prove that the second rotation is permanently omitted.

---

# 12. When does the error become permanent?

The error becomes permanent only if `T2` does not continue to `p`.

This requires a concrete rule in the algorithm. For example, after the rotation `T2` might observe:

```text
The parent relationship expected by T2 is no longer valid.
```

Before the rotation:

```text
parent(y) = z
```

After the rotation:

```text
parent(y) = p
parent(z) = y
```

Different situations can arise depending on what `T2` stored while moving upward.

---

## Variant A: T2 reads the current parent of `y`

If `T2` was interrupted at `y` and resumes after the rotation by executing:

```java
current = current.parent;
```

with `current == y`, it reads:

```text
parent(y) = p
```

T2 reaches `p` directly and can detect the error.

This variant does not produce a permanent error.

---

## Variant B: T2 has already cached the old parent `z`

Assume `T2` executed the following before being interrupted:

```java
next = current.parent;
```

At that point:

```text
current = y
next = z
```

T1 then rotates.

If `T2` now continues with the cached `z`, `z` is no longer an ancestor of `y`; instead, `z` is a child of `y`.

T2 is therefore no longer following the current path upward:

```text
previously cached step:

y -> z
```

Actual current path:

```text
y -> p
```

If T2 then reads the current parent of `z`, it gets:

```text
parent(z) = y
```

This can create a traversal sequence such as:

```text
y -> z -> y
```

A correct algorithm must handle this case through versioning, revalidation, markers, or a restart.

If the response is instead:

```java
if (parentChanged) {
    return;
}
```

then `T2` ends its repair without reaching `p`.

Since `T1` also stopped after its rotation, the following remains:

```text
balance(p) = -2
```

permanently.

---

## Variant C: T2 loses its repair ownership

Perhaps each thread is responsible only for a particular repair path or height change.

After the rotation, T2 might determine:

```text
The current node or subtree is no longer
part of my original repair path.
```

If the ownership rule then requires it to stop, the following sequence occurs:

```text
T1 rotates z.
T1 stops because “one rotation is enough.”
T2 detects the structural change.
T2 stops because it lost ownership.
No one examines p.
```

Ergebnis:

```text
balance(p) = -2
```

The error persists permanently.

---

## Variant D: T2 stops at `y`

Another critical possibility would be a termination rule such as:

```java
if (balance(current) == 0) {
    return;
}
```

For a sequential AVL insertion, a balance factor of `0` while moving upward may mean that the subtree height has not increased further.

Here, however, that is not true.

Before the insertions:

```text
height(y) = 2
balance(y) = 0
```

After both insertions:

```text
height(y) = 3
balance(y) = 0
```

The balance factor is again `0`, but the height has still increased.

If `T2` therefore stops at `y`:

```text
T2 sees balance(y) = 0
T2 mistakenly assumes that no height change is being propagated
T2 stops
```

and T1 later rotates at `z` and also stops, neither thread reaches `p`.

This variant would be a particularly direct permanent failure.

---

# 13. Complete failing sequence

A fully concrete sequence could therefore look like this:

```text
Initial state:
    height(L) = 2
    height(z) = 3
    balance(p) = -1

1. T1 inserts a1 below a.

2. T2 inserts b1 below b.

3. Then:
       height(a) = 2
       height(b) = 2
       height(y) = 3
       balance(y) = 0
       height(z) = 4
       balance(z) = +2

4. T2 begins repairing upward from b1.

5. T2 reaches y.

6. T2 sees:
       balance(y) = 0

7. T2 stops because of an unsuitable rule:
       "balance == 0, so no further propagation"

8. T1 reaches z.

9. T1 sees:
       balance(z) = +2
       balance(y) = 0

10. T1 performs a right rotation at z.

11. After the rotation:
        balance(z) = +1
        balance(y) = -1
        height(y) = 4

12. T1 stops because of the rule:
        "Repair is complete after a rotation."

13. p now has:
        height(L) = 2
        height(y) = 4
        balance(p) = -2

14. No active repair thread remains.

15. The AVL error at p persists permanently.
```

This sequence is a genuine counterexample **if** your algorithm has the two termination rules described:

```text
T2:
balance == 0
    =>
Repair beenden

T1:
rotation performed
    =>
Repair beenden
```

---

# 14. What exactly must be checked?

The relevant height is not simply the new height of `z`.

After the rotation, `z` is no longer the root of the repaired subtree.

The comparison must be:

```text
H_before =
    the height of the entire subtree
    that was under p before the concurrent insertions

H_after =
    the height of the entire subtree
    that is under p after the rotation
```

Im Beispiel:

```text
H_before = height(z_before) = 3
H_after  = height(y_after)  = 4
```

Therefore, the height change must be propagated to `p`:

```text
deltaHeight = H_after - H_before = +1
```

The practical problem, however, is:

> How can `T1` reliably know `H_before` in the concurrent case?

The height of `z` read immediately before the rotation is not suitable for this:

```text
height(z_immediately_before_rotation) = 4
height(y_after_rotation)              = 4
```

Comparing these two values would yield:

```text
4 == 4
```

and would falsely suggest that no height change needs to be propagated upward.

For `p`, however, the relevant comparison is:

```text
original visible height = 3
new visible height      = 4
```

Therefore, the safe solution cannot simply be:

```java
int oldHeight = height(z);   // immediately before rotation
rotate(z);
int newHeight = height(newRoot);

if (newHeight == oldHeight) {
    return;
}
```

Because here:

```text
oldHeight = 4
newHeight = 4
```

even though `p` has seen an increase from `3` to `4` compared with its previously stable state.

---

# 15. Most precise conclusion

The example shows three distinct facts:

## Statement 1: The rotation itself is correct

After the rotation, `y` and `z` are locally AVL-correct:

```text
balance(y) = -1
balance(z) = +1
```

## Statement 2: Another rotation may be necessary above

The repaired subtree remains one level taller than in the initial state:

```text
3 -> 4
```

This makes:

```text
balance(p) = -2
```

## Statement 3: Whether the error is permanent depends on the termination rules

The error persists only if all remaining repair threads stop before any of them checks `p`.

This example is therefore not a complete proof against every concurrent AVL algorithm.

But it is a concrete counterexample to the general rule:

```text
A successful rotation always means
that no further repair is needed above.
```

This rule does not hold in the concurrent scenario described.

---

# Result

The original hypothesis can now be stated more precisely:

> The rotation at `z` is not incorrect. The incorrect assumption would be that this rotation necessarily absorbs the entire relevant height change.

The critical sequence is:

```text
z is repaired locally
    ->
the rotated subtree remains taller than in the initial state
    ->
p becomes unbalanced
    ->
T1 stops after the rotation
    ->
T2 stops because of a balance, version, parent, or ownership rule
    ->
no one repairs p
```

You should therefore check the following in your implementation:

```text
1. Under exactly what condition does repair stop at a node
   with balance == 0?

2. Does repair read the parent each time, or use a parent cached
   before a rotation?

3. What happens if the parent changes during repair?

4. Does failed revalidation stop repair or cause a
   restart from the current node?

5. Does the rotating thread always stop after the first rotation?

6. Is there guaranteed ownership to propagate a remaining
   height change to the first stable ancestor?
```
