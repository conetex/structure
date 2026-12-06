# KI008: iterator strategies are mixed and confusing

**Status:** Open design-cleanup issue.

**Problem:**

- `AvlTraversal` currently contains two competing iterator strategies:
  - `Snapshot`: materializes all nodes into a linked list before iteration.
  - `pushLeft`/`pushRight`: performs lazy traversal using a temporary stack.
- Both approaches are valid on their own, but keeping both as parallel defaults makes behavior, memory profile, and implementation intent harder to reason about.

**Why this matters:**

- More code paths for the same feature increase maintenance and review effort.
- Iterator semantics become less transparent (eager vs. lazy, allocation profile, failure shape).
- Future iterator fixes must be implemented and verified in multiple places.

**Possible direction:**

- Consolidate around one primary traversal model.
- Evaluate a third variant that navigates via `parent` references and therefore needs neither snapshot list nor explicit stack.
- Keep the API surface stable while reducing internal strategy duplication.

**Follow-up expectations:**

- Document target iterator semantics explicitly (`next()` contract, ordering, concurrent-modification assumptions).
- Decide whether snapshots remain as a dedicated API feature or are fully replaced internally.
- Add focused tests to lock in behavior for ascending/descending set/map iterators.

**References:** `../../src/main/java/org/conetex`

