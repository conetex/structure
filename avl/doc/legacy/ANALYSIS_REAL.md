# In-Depth Analysis: Concurrent AVL Tree Race Condition

## 1. AVL BASIC ALGORITHM - Theory

### Single-Threaded AVL Insert + Repair

```
Insert: root -> down (finding position)
Repair: leaf -> up (rebalancing)
  Loop on current node:
    1. Calculate balance
    2. If |Balance| > 1:
       - Perform rotation/double rotation
       - parent.height remains the same (!) -> STOP
    3. If |Balance| <= 1:
       - recalculate height
       - If height did not change -> STOP
       - If height changed -> continue to parent
```

**KEY INSIGHT**: After a rotation, the parent node's height remains unchanged!
This is the foundation for "at most 1 rotation per insert".

### Multi-Threaded AVL Insert + Repair (Concurrent)

**Assumptions of the current design:**
- Each thread repairs its insert path from the inserted node to the root
- Via parent references (not the call stack)
- At most one rotation/double rotation per thread is needed
- Other threads can work on different paths in parallel

**Critical question**: Do the single-threaded rules also apply in the multithreaded case?

---

## 2. LOCK STRATEGY ANALYSIS

### Lock Hierarchy (from the Code)
```java
// rebalanceOneLevelWithWriteLocks(current, grandchild)
parent.lockWrite();                      // Line 627
current.lockWrite();                     // Line 640
// In rebalanceAtLocked(parent, current):
left.lockWrite();                        // Line 716
right.lockWrite();                       // Line 720
```

### What Is Protected?

1. **Parent references**: Can only be changed when both parent AND child are locked
   - `current.parent` is safe while parent + current are locked
   - A new parent can set `current` as a child only when BOTH are locked

2. **Child references**: Can only be changed when both parent AND child are locked
   - `current.left` is safe while current is locked IF:
     - current is locked AND
     - the operation that changes `current.left` also locks `left`
   - BUT: If left itself is rotated (left becomes the parent), `current.left` changes!
     - This is only possible when both current AND left are locked

3. **Heights**: Are volatile and read in different contexts
   - `parent.height` is saved before locking (line 537: `parentHeightOld`)
   - Recalculated after rebalancing (line 658: `parent.recalculateHeightLocked()`)
   - However, heights can be changed by other threads!

---

## 3. CRITICAL CODE LOCATIONS

### A. repairWithWriteLocks - Termination Condition

```java
// Line 537: Save parent height BEFORE repair
int parentHeightOld = parent.height;

// Line 539: Repair one level
Node<K, V> whatever = rebalanceOneLevelWithWriteLocks(current, start);

// Line 540-556: After rotation
if(whatever == null) {
    // Rotation performed
    if(current.parent == parent) {
        if(parentHeightOld == parent.height) {
            current = null;  // STOP
        }
    } else {
        current = null;  // STOP (parent changed)
    }
    start = null;
}
// Line 558-609: After NO rotation
else {
    // No rotation performed
    // ... very complex logic ...
    start = current;
    current = (Node<K, V>) current.parent;  // Continue to parent
}
```

**PROBLEM 1**: Line 537: `parentHeightOld` is read BEFORE parent is locked!
- parent is not locked at this point
- Another thread could rotate parent in the meantime!
- Then `parentHeightOld` is stale before we even lock parent

**PROBLEM 2**: After rotation (line 542): `if(current.parent == parent)`
- We compare against the old parent
- But if another thread rotated current itself, this parent is wrong!
- However, the rotation must pass through current's parent, which requires parent+current locks

Wait—if parent+current are locked, no other thread can rotate current!

**Revision**: Line 537 is OUTSIDE the locks of rebalanceOneLevelWithWriteLocks
- parent+current are NOT locked there
- Another thread could rotate a node ABOVE the current parent
- That would change parent.height
- But not current.parent (because that would require current's locks)

**Therefore**: `parentHeightOld` is parent.height BEFORE any lock is acquired.

### B. rebalanceOneLevelWithWriteLocks - Lock Order

```java
// Line 620-625: Read parent WITHOUT a lock
if (!(current.parent instanceof Node<?, ?> parentUntyped)) {
    return null;
}
Node<K, V> parent = (Node<K, V>) parentUntyped;

// Line 627: Lock parent - parent references are now stable
parent.lockWrite();
int oldHeight = parent.height;  // Line 628
boolean parentLocked = true;

// Line 631: Check whether current is still a valid child of parent
if (current.parent != parent || !isDirectChild(parent, current)) {
    // Path changed -> retry
    continue;
}

// Line 640: Lock current
current.lockWrite();

// Now: parent + current are both locked!
// -> No other threads can change their relationship
```

**CRITICAL**: The check on line 631 is CORRECT!
- It catches the case where things changed between line 625 (reading current.parent)
  and line 627 (locking parent)

### C. rebalanceAtLocked - Termination Logic

```java
private static <K extends Comparable<K>, V> LocalRebalanceStatus rebalanceAtLocked(
    Node<K, V> parent,  // parent + current are locked when called
    Node<K, V> current
) {
    Node<K, V> left = current.left;   // Line 711 - current is locked!
    Node<K, V> right = current.right; // Line 712 - current is locked!
    
    if (left != null) {
        left.lockWrite();  // Line 716
    }
    if (right != null) {
        right.lockWrite();  // Line 720
    }
    
    // Now: parent + current + left + right are all locked!
    
    try {
        int balance = heightOf(left) - heightOf(right);  // Line 739
        
        if (balance > 1 && left != null) {
            return rebalanceLeftHeavyLocked(parent, current, left);
        }
        if (balance < -1 && right != null) {
            return rebalanceRightHeavyLocked(parent, current, right);
        }
        
        current.recalculateHeightLocked();  // Line 750
        // ...
        return status;
    }
    finally {
        right.unlockWrite();  // Line 758
        left.unlockWrite();   // Line 761
    }
}
```

**ANALYSIS**:
- Lines 711-712: left/right are read while current is locked
- Can they change? ONLY if left/right themselves are rotated
- Rotating left would require both current + left to be locked
- We have current locked, but left is NOT locked yet!
- **RACE**: Between line 711 (reading current.left) and line 716 (locking left),
  another thread could rotate left itself!
- **BUT**: That would require the other thread to rotate left
  - Which in turn requires grandparent + current + left locked
  - But we already have current locked!
  - The other thread also needs current locked!
  - **DEADLOCK?** No—the other thread is on a different path

**KEY INSIGHT**: The other thread is working on ITS insert path!
- Its repair path does not go through current.left (or right)
- Unless its insert was in the current.left subtree

---

## 4. HYPOTHESIS: Where Is the Bug?

### Hypothesis 1: Height Is Not Current

**Scenario:**
1. Thread A: Inserts into the left subtree of current
   - Repairs the left subtree
   - Recalculates left.height at the end
   - left.height changes!
   
2. Thread B: Works on current
   - Line 537: Saves `parentHeightOld = parent.height` (without a lock!)
   - parent is not locked at this time
   - Thread A could change parent.height in a rotation concurrently!
   
3. Then: Thread B locks parent and compares the old height with the new one
   - But the old height is stale!

**Specifically:**
```
Thread A (on left subtree):
  ...repair left...
  -> left.height becomes 5
  -> left.parent is current
  -> current.height becomes 6 (via recalculation)
  
Thread B (on current):
  Line 537: parentHeightOld = parent.height  // parent.height was 3; current is the parent
  // Wait: parent is NOT current here; parent is current.parent!
  // So parent is the grandparent node
  
  Then:
  Line 539: rebalanceOneLevelWithWriteLocks(current, ...)
    -> There, current + parent(=grandparent) are locked
    -> current is rebalanced
    -> current.height is recalculated
    
  Line 658: parent.recalculateHeightLocked()
    -> but parent here is again the grandparent node!
```

Wait, let me read the code very carefully again...

---

## 5. EXACT TRACE THROUGH THE CODE

### Scenario: Two Concurrent Inserts Affecting the parent.height Check

```
Tree state before inserts:
    G (parent)
    |
    C (current)
   / \
  L   R
```

**Thread A** (inserts in L subtree):
```
1. repairWithWriteLocks(L) is called
2. current = L
3. parent = C (line 536: current.parent)
4. parentHeightOld = C.height (e.g. 3) - LINE 537, C IS NOT LOCKED
5. rebalanceOneLevelWithWriteLocks(L, ...) is called with L locked + C locked
6. In rebalanceAtLocked(C, L):
   - L is unbalanced
   - Rotation is performed
   - C.height is recalculated -> now 4 (instead of 3)
   - return null (rotated)
7. Back in repairWithWriteLocks:
   - rebalanceStatus == null (rotated)
   - Line 542: if(L.parent == C) -> TRUE
   - Line 543: if(parentHeightOld == C.height) -> if(3 == 4) -> FALSE
   - Therefore: current = null, STOP
```

So far: normal, no problem.

**Thread B** (parallel insert in R subtree):
```
1. repairWithWriteLocks(R) is called
2. current = R
3. parent = C (line 536: current.parent)
4. parentHeightOld = C.height (e.g. 4, because Thread A set it to 4!) - LINE 537
5. rebalanceOneLevelWithWriteLocks(R, ...) is called
6. In rebalanceAtLocked(C, R):
   - R is balanced (because only L was rotated)
   - current.recalculateHeightLocked() (R)
   - R.height remains 2
   - return BALANCED_HEIGHT_NOT_CHANGED
7. Back in repairWithWriteLocks:
   - rebalanceStatus != null (NOT rotated)
   - Lines 560-606: Very complex logic...
   - Lines 565-572: current == parent.right (R == C.right) -> TRUE
   - Line 566: start = current (= R)
   - Line 567: current = current.parent (= C)
   - CONTINUE LOOP!
   
8. Next iteration:
   - current = C (the old parent)
   - parent = G (C.parent)
   - parentHeightOld = G.height - NOT LOCKED!
   - ...
```

**BUT WAIT**: In iteration 8, where was start used?

Looking at Line 539: `rebalanceOneLevelWithWriteLocks(current, start)`

start is passed as the grandchild parameter. What does it do with it?

```java
private static <K extends Comparable<K>, V> Node<K, V> rebalanceOneLevelWithWriteLocks(
    Node<K, V> current, 
    Node grandchild  // <- This is start!
) {
    // ...
    Line 643: if(grandchild != null && grandchild.parent != current){
        // Check: is the old insert point still below me?
        // If not: the path changed, retry farther down
        return rebalanceOneLevelWithWriteLocks((Node<K, V>)grandchild.parent, grandchild);
    }
```

Ah! So `grandchild` (start) is used to check:
"Is the original insert point still below me, or was the path rotated above?"

If grandchild.parent != current, that means a rotation changed the path.

---

## 6. CONCRETE HYPOTHESIS

### Hypothesis: The Termination Condition at Line 665 Is WRONG

**Code:**
```java
if (       parent.height > 2
        && oldHeight == parent.height
        && rebalanceStatus == LocalRebalanceStatus.BALANCED_HEIGHT_NOT_CHANGED
) {
    return null;  // STOP REPAIR
}
```

**Problem:**
- `oldHeight` was read at the beginning of repairWithWriteLocks, line 537
- At that time, parent and current were NOT locked!
- Another thread could have changed parent.height in the meantime!
- The comparison oldHeight == parent.height may therefore be wrong

**Race Example:**
```
Time 1: Thread B reads parentHeightOld = 3

Time 2: Thread A performs a rotation above current
        -> parent.height changes to 4

Time 3: Thread B locks parent+current
        -> rebalances current (no rotation)
        -> parent.recalculateHeightLocked() -> parent.height remains 4

Time 4: Thread B, line 665: if(oldHeight == parent.height)
        -> if(3 == 4) -> FALSE
        -> Repair does NOT stop, although it should

OR:

Time 1: Thread A: parentHeightOld = 5

Time 2: Thread B performs a rotation above
        -> parent.height changes to 4

Time 3: Thread A locks and rebalances
        -> parent.height becomes 4

Time 4: Thread A: if(oldHeight == parent.height)
        -> if(5 == 4) -> FALSE
        -> Repair does NOT stop

BUT: repair should actually stop!
     Because the height above current changed due to
     thread B's rotation.
     That is not my problem—my insert has
     already been compensated for!
```

### Hypothesis 2: Heights Are Inconsistent in Multithreaded Execution

The "stop or continue" decision depends on heights:
- After a rotation: "parent.height did not change -> STOP"
- After no rotation: "current.height changed -> continue"

But heights can be changed concurrently by many threads!

**Scenario:**
```
current = C
parent = G

Thread A: Repairs the left subtree of C
Thread B: Repairs C

A: C.height becomes 5
B: (before A's recalculation) reads C.height as 4 and saves oldHeight=4

After B's rebalance: C becomes 5
B: if(oldHeight==C.height) -> if(4==5) -> FALSE
   -> B continues to parent G
   
But the height change from 4->5 was made by A!
B should not continue its insert repair to the parent!
It was A's insert that changed C's height!
```

---

## 7. LOGGING / VERIFICATION STRATEGY

To verify this hypothesis:

1. **Show all readers of heights without a lock**
2. **Show all writers of heights**
3. **Show when oldHeight != newHeight after rebalancing**
4. **Show when oldHeight was read outside the lock but then used for a decision**

