# `AvlTree` locking findings

## Source pin

`AvlTree2mfr2.java`, SHA-256 `317a79e6ffb14e1b37a3dcf5ac52da53b5227784462d20582800fc5bf18697be`, analyzed 2026-11-25.

This replaces findings derived from the former read/write protocol.

## 1. Read-lock findings are obsolete

The implementation no longer contains reader ownership, upgrades, downgrades, repair-read acquisition, or reader/writer admission interaction. `findInTree()` is a naive non-concurrent helper. Previous findings about `tryLockRead()`, upgrade self-deadlock, and read-lock contention do not apply to this revision.

## 2. The remaining ownership protocol is small

Node-local ownership now has one foreign-owner exclusion condition, one reentrant hold count, and two modes: value-only and structurally marked. This is a better basis for insert optimization because dormant reader state no longer influences the hot path.

## 3. Two synchronization domains remain

Repair still combines `synchronized(node)` with custom ownership under `nodeLock`. This is now the largest protocol-level complexity unrelated to optimistic validation. Any optimization changing repair acquisition order must analyze both resource types.

## 4. Manual structural promotion is a caller obligation

`lockedMarkStructureOn/Off()` do not check ownership or balanced state. Final `unlockWrite()` restores even parity if marking remains active, but multi-node exception paths must still be audited. A scoped abstraction could reduce misuse while preserving value-only staging.

## 5. Commit-time validation is essential

Optimistic traversal does not reserve an edge. The validation after target write acquisition closes the race with concurrent insertion and rotation. It must not be removed merely because the same fields were checked during traversal.

## 6. Version and generation checks are complementary

Version equality detects mutation intervals. `downRotationGeneration` detects stale recovery anchors after a node moved downward. Neither mechanism fully replaces the other.

## 7. Value-only writes intentionally avoid structural invalidation

Existing-key updates and early repair work can remain invisible to structural traversal only while they do not change navigable topology. Any optimization broadening value-only work must state why optimistic snapshots remain valid.

## 8. Rotation safety has two audiences

Multi-node write ownership excludes competing mutation and repair. Structural versions and generation increments invalidate lock-free optimistic traversal. Reducing the neighborhood or the validation set requires separate arguments for both audiences.

## 9. Interrupts do not cancel acquisition

`waitForWriteLock()` restores interrupt status only after ownership is obtained. This is an explicit semantic choice. Introducing cancellation requires cleanup rules for partially acquired multi-node repair sets.

## 10. Fairness is unspecified

`notifyAll()` plus monitor competition provides no FIFO order or starvation guarantee. With reader admission removed, contention is exclusively among writers, but long-tail acquisition behavior still needs measurement under parallel insert.

## 11. `isLockWrite()` is an ownership query

It answers whether the current thread owns the node, not whether any thread owns it. Correct use in repair wrappers and diagnostics depends on that distinction.

## 12. The repair wrapper can consume caller ownership

`rebalanceRepairWithWriteLocksParentUnlock()` may release a write lock already held on `current.parent`. This is unusual ownership transfer and should remain explicit in both documentation and any refactoring.

## 13. Current optimization candidates

Most plausible targets are now:

- optimistic traversal/recovery cost;
- target commit contention and retries;
- dual monitor/custom-lock repair coordination;
- breadth and duration of rotation-neighborhood locking;
- manual value-to-structural promotion;
- repair continuation and repeated local snapshots.

The removed read-lock machinery is no longer an optimization candidate.

## Priority questions

1. Which retry reason dominates optimistic insertion?
2. How much time is spent before publication versus repair?
3. How often does repair require no rotation, single rotation, double rotation, or descent into an invalid heavy child?
4. Which node in the rotation set dominates write-lock wait time?
5. Can one synchronization domain in repair be removed without weakening relation stability?
6. Can structural marking be narrowed without allowing a valid stale optimistic snapshot?
