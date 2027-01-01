# KI008: iterator strategies are mixed and confusing

**Status:** Open design-cleanup issue.

**Problem:**

- `AvlTraversal` currently contains two competing iterator strategies:
    - `Snapshot`: materializes all nodes into a linked list before iteration.
    - `pushLeft`/`pushRight`: performs lazy traversal using a temporary stack.
- Both approaches are valid on their own, but keeping both as parallel defaults makes behavior, memory profile, and
  implementation intent harder to reason about.

**Why this matters:**

- More code paths for the same feature increase maintenance and review effort.
- Iterator semantics become less transparent (eager vs. lazy, allocation profile, failure shape).
- Future iterator fixes must be implemented and verified in multiple places.

**Possible direction:**

- Consolidate around one primary traversal model.
- Evaluate a third variant that navigates via `parent` references and therefore needs neither snapshot list nor explicit
  stack.
- Keep the API surface stable while reducing internal strategy duplication.

**Follow-up expectations:**

- Document target iterator semantics explicitly (`next()` contract, ordering, concurrent-modification assumptions).
- Decide whether snapshots remain as a dedicated API feature or are fully replaced internally.
- Add focused tests to lock in behavior for ascending/descending set/map iterators.

**References:** `../../src/main/java/org/conetex`

> **Begin annotation — 019-baseline — 2027-01-01T22:03:06+01:00**
>
> **Resolved for collection traversal.** `AvlMap` and `AvlSet` now use the same
> [parent-pointer iterators](../../../src/main/java/com/conetex/structure/avl/AvlTraversal.java) without a snapshot
> list or stack. Iterators require a structurally stable tree and throw `NoSuchElementException` on exhaustion.
> `AvlMap.keySet()` is a live view; `values()` and `entrySet()` intentionally retain their snapshot behavior as
> collection APIs, not as alternative iterator implementations. Production and test code no longer call the
> old implementation. See the [019 handoff](../../branches/019-improve-map-and-set/HANDOFF.md) for verification.
>
> **End annotation — 019-baseline**

