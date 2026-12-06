# Session 3: Concurrent AVL Tree Race Condition Analysis

## Problem Statement

The concurrent AVL tree implementation (`AvlTree`) experiences intermittent balance errors under heavy multithreading (128 threads, 1000 inserts each). The test `ac_concurrentMapSizeInvariants` and other concurrency tests fail sporadically with errors like:

```
AVL-Balance-Fehler bei Knoten 21006: Linke Höhe = 3, Rechte Höhe = 1
```

The symptom indicates that either:
- A required rotation was skipped, OR
- Two rotations cancelled each other out when they shouldn't have

Heights are calculated correctly, suggesting the issue is in the lock strategy, not height computation.

## Key Design Principles

1. **One Rotation Per Insert**: The AVL design assumes at most one rotation (or double rotation) per insert
2. **Parent-Driven Repair**: Each thread repairs only its insert path by walking up via `current.parent` pointers
3. **Parent Lock Requirements**: A parent-reference can only be changed when BOTH parent AND child are locked
4. **Lock Hierarchy**: When locking, acquire parent first, then current, then current's children

## Race Conditions Identified and Fixed

### Issue 1: Stale `start` Parameter After Concurrent Rotations

**Location**: `rebalanceOneLevelWithWriteLocks` (lines 556, 583, 603)

**Problem**: 
The `start` parameter (passed as `grandchild` to track where to resume repair) was not reset when the repair path became invalid due to concurrent rotations above the current node. This caused subsequent iterations to use invalid `start` values, leading to incorrect balance decisions.

**Root Cause**:
When another thread performed a rotation above `current`, the path changed, but the code continued with stale `start` values.

**Fix**:
```java
start = null;  // Reset when path becomes invalid
```

Applied at:
- Line 556: After rotation completes (path above us changed)
- Line 584: When parent reference unexpectedly changes  
- Line 603: When path diverges

**Status**: ✓ Improved stability, but intermittent failures persisted

---

### Issue 2: Race Between Reading References and Acquiring Locks

**Location**: `rebalanceAtLocked`, `rebalanceLeftHeavyLocked`, `rebalanceRightHeavyLocked`

**Problem**:
The critical bug pattern occurred when reading child references WITHOUT locks, then acquiring locks:

```java
// UNSAFE PATTERN (old code)
Node<K,V> left = current.left;      // Read left WITHOUT lock on current
left.lockWrite();                    // Acquire lock on left

// Between read and lock, another thread could change current.left!
// Now we have locked the OLD left reference, but current.left points to NEW left
```

Example race:
1. Thread A reads `left = current.left` → Node X
2. Thread B performs a rotation that changes `current.left` → Node Y (and locks Y)
3. Thread A acquires lock on Node X (the old value)
4. Thread A proceeds with balance logic using wrong references

**Root Cause**:
References were read before locks were acquired. Concurrent rotations could invalidate these references between the read and lock operations.

**Fix**:
Implement retry loops that detect when references have changed:

```java
while (true) {
    Node<K,V> left = current.left;
    Node<K,V> right = current.right;
    boolean leftLocked = false;
    boolean rightLocked = false;
    
    if (left != null) {
        left.lockWrite();
        leftLocked = true;
    }
    if (right != null) {
        right.lockWrite();
        rightLocked = true;
    }
    
    // After acquiring locks, check if references changed
    if (current.left != left || current.right != right) {
        // Path changed - unlock what we locked and retry
        if (rightLocked) {
            right.unlockWrite();
        }
        if (leftLocked) {
            left.unlockWrite();
        }
        continue;  // Retry with fresh references
    }
    
    // Now safe to proceed - current.left/right match our locked nodes
    // ...
}
```

**Applied To**:
- `rebalanceAtLocked`: Retry loop for left/right references
- `rebalanceLeftHeavyLocked`: Retry loop for leftLeft/leftRight and inner children  
- `rebalanceRightHeavyLocked`: Retry loop for rightLeft/rightRight and inner children

**Status**: ✓ Improved but not complete - tests pass ~80% of the time

---

## Key Insights from User Feedback

1. **Parent references are immutable when both nodes are locked**: "die parent-referenz in node wird nur gesetzt wenn sowohl parent, als auch child gelockt sind"
   - This means locks protect against parent/child relationship changes
   - But siblings' references (current.left, current.right) can change if a sibling is involved in a rotation

2. **The `start`/`grandchild` parameter is NOT locked**
   - Just because we read a reference doesn't mean it's stable
   - Another thread can modify it after we read but before we use it

3. **Height calculations are correct**
   - The bug is not in height computation
   - The bug is in which nodes get rotated or whether rotations happen at all

4. **One rotation per insert is guaranteed**
   - But this guarantee depends on correct identification of unbalanced nodes
   - If references are stale, we might not identify or execute the correct rotation

---

## Remaining Issues

Despite the fixes, tests still fail intermittently (~20% failure rate). This suggests:

1. **Possible additional race window**: May be in how heights are read relative to rotations
2. **Concurrent rotations above and below**: Complex interaction when multiple rotations happen on the same path simultaneously
3. **Height recalculation timing**: Heights might be read after a rotation invalidates them

## Test Results

- **First fix (reset `start`)**: All tests passed in first run, but failures reappeared in subsequent runs
- **Second fix (retry mechanisms)**: More stable - approximately 4 out of 5 test runs pass
  - Tests still fail intermittently under stress (128 threads, 1000 inserts)
  - Error example: "AVL-Balance-Fehler bei Knoten 4868(5) : Linke Höhe = 2 (2 stored), Rechte Höhe = 4 (4 stored)"

## Code Changes Made

### Commit 1: Reset `start` Parameter
- Lines 556, 584, 603: Set `start = null` when path becomes invalid

### Commit 2: Add Retry Mechanisms  
- `rebalanceAtLocked` (line 711): Wrapped in while(true) with reference validation
- `rebalanceLeftHeavyLocked` (line 768): Wrapped in while(true) with two retry levels
- `rebalanceRightHeavyLocked` (line 837): Wrapped in while(true) with two retry levels

## Next Steps for Investigation

1. **Inspect height reads**: Check if heights are read at the right time (after locks acquired, before locks released)
2. **Trace concurrent rotations**: Add detailed logging to see if multiple rotations on same path interfere
3. **Review rotation logic**: Verify that rotations correctly maintain height invariants
4. **Consider timeout guards**: Add loop counters to detect infinite retry loops

## Files Modified

- `../../../src/main/java/org/conetex`
  - `rebalanceAtLocked()` - line 710
  - `rebalanceLeftHeavyLocked()` - line 768
  - `rebalanceRightHeavyLocked()` - line 837

## Test Files

- `../../../src/test/java/com`
  - `ac_concurrentMapSizeInvariants()` - Primary stress test for finding race conditions
  - `a_concurrentMapInsertPerfMediumParallelSpeed1()` - Also occasionally fails

---

**Status**: ⚠️ Work in Progress - Improved but not fully resolved

The concurrent repair race condition has been significantly improved with retry mechanisms,
but a deeper race condition likely remains in the interaction between concurrent rotations,
height reads, and the lock strategy.
