# KI007: the value factory runs under structure ownership of the publication target

**Status:** Open API-contract issue. Pre-existing; identified during the 011 review; improved by V1 (`ba6896d`).

**Behavior:**

- For a new key, `ValueFactory.create()` runs exactly once, while the inserting thread owns the publication target
  (stable ownership, even version).
- Since V1, optimistic traversals through the target are no longer blocked.
- Repair iterations and publications that need the target still wait.
- A waiting repair keeps holding its own parent's ownership, so a slow factory can stall repairs along the path.

**Re-entrancy** (code analysis, not covered by tests): A factory that inserts into the same tree is unsupported.

- If the nested insert publishes at the owned target, the non-reentrant acquisition throws
  `IllegalMonitorStateException`.
- If the nested insert's repair needs the owned target as the repair parent, `repairLocalIterationWithParentMonitor`
  skips acquisition, because the thread already owns it. Its `finally` then releases the outer insert's ownership. The
  outer insert fails at `lockedMarkStructureOn()` without publishing.

**Rule:**

- Factories must be short, must not block, and must not access the same tree.
- Document this in the public API.
- Consider making the conditional parent acquisition unconditional, so re-entrancy fails fast (FOLLOWUP 011).

**References:** [value-semantics.md](../architecture/value-semantics.md), [locking-at-insert-path.md](../architecture/locking-at-insert-path.md).
