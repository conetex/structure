# ADR-004: Reuse shared AVL repair for extreme-descendant deletion

- **Status:** Accepted
- **Date:** 2026-12-06
- **Scope:** `AvlTree.Node.deleteSmallestDescendant()`, `AvlTree.Node.deleteLargestDescendant()`, structural unlink, and
  shared repair
- **Branch context:** `015-delete-extreme-descendants`;
  see [FOLLOWUP.md](../branches/015-delete-extreme-descendants/FOLLOWUP.md)

## Context

The project needed node-level deletion operations before attempting a general `delete(key)` implementation. The selected
first scope is deliberately narrow: remove the smallest or largest **strict descendant** of a receiver. Such an extreme
candidate has no child on its extreme side and can have at most one child on the inward side. The operation therefore
unlinks a leaf or transplants one replacement subtree; it does not require the general two-child successor/predecessor
replacement problem.

The existing AVL repair loop was originally justified and optimized for insertion. Its run-level early exit is
conditional and its local continuation logic can perform more than one rotation. The question was whether decreasing
heights require a distinct repair loop or whether the existing convergence logic can discharge a deletion-created
obligation without weakening the insert path.

A second question was how to handle an overlapping repair invocation whose next cursor is itself removed by a later
extreme-descendant deletion. The repair driver releases node locks between local iterations, so cursor retirement must
transfer the outstanding live-tree obligation rather than leave an old repair retrying on a detached node.

## Decision

### 1. Keep the public deletion scope bounded

`Node.deleteSmallestDescendant()` and `Node.deleteLargestDescendant()` remove one strict descendant of the receiver.
They:

- return the detached node, or `null` when the receiver has no strict descendants;
- reject a root sentinel or an already detached receiver with `IllegalStateException`;
- retain the removed node's key, value, and stored height;
- clear the removed node's parent and child links;
- preserve node identity rather than copying the candidate's key/value into another node.

This decision does not implement arbitrary-key deletion, two-child deletion, `AvlMap.remove()`, or `AvlMap.clear()`.

### 2. Use the existing repair algorithm unchanged

After unlink, both operations invoke `rebalanceRepairWithWriteLocksImpl` at the candidate's former parent, after
releasing all mutation locks. Repair is invoked even if the former parent's stored height is unchanged because its
balance may have become invalid.

The existing predicates are direction-neutral:

- an actual/recomputed height mismatch represents either growth or shrinkage;
- an unchanged height with an invalid balance remains an outstanding repair;
- rotation continuation can select a higher ancestor, so multiple rotations may occur in one run;
- the run-level early exit remains conditional on `changed`, `ascended`, `!deferred`, and `consistentUnchanged`;
- `consistentUnchanged` means equal recomputed/stored height **and** a valid balance.

Do not add a delete-specific repair loop, disable the production early exit for deletion, or introduce an unconditional
stop after the first rotation. Preserve the existing I4 responsibility rule.

### 3. Preserve the node-local mutation protocol

The unlink follows a top-down acquisition order: receiver's parent, receiver, the selected extreme path, the candidate,
and the optional inward replacement child. Relations are revalidated after potentially blocking acquisitions. If the
receiver-parent snapshot is stale, it is released and retried before acquiring the receiver, avoiding a possible
lock-order inversion.

The former parent's child-pointer write is marked according to I2. If the candidate's inward child pointer must be
cleared, that pointer write is separately marked on the candidate. Parent links are updated under stable ownership. The
candidate's `parent` is set to `null` before releasing its structure lock. No tree-wide structural gate is introduced.

### 4. Transfer a retired repair cursor through the former parent

If a later extreme deletion removes a node already selected as an older repair's cursor, the later unlinker also starts
repair at that removed node's former parent. This transfers the outstanding live-tree height/balance obligation to a
repair rooted at the changed live edge.

The detached cursor has `parent == null` before its lock is released. An older repair that had sampled the former parent
fails reciprocal-link validation, retries, observes the null parent, and terminates that retired cursor. The later
deletion's repair owns the live-tree obligation. This is a scoped handoff for extreme-descendant deletion, not a generic
retirement or cursor-redirection protocol.

### 5. Keep optimistic traversal semantics explicit

Tree-level `findNodeInTree()` and `findInTree()` use optimistic topology validation. They do not pin a returned node's
lifetime; a lookup that validates before an overlapping unlink can return a node/value that is detached by the time the
caller uses it. Recovery rejects a retired candidate via the parent/version/reciprocal-edge checks and can fall back to
a live ancestor or restart.

Direct recursive `Node.find()` and live `AvlMap` iterators are not made safe for concurrent structural mutation by this
decision and require external synchronization.

## Consequences

**Positive:**

- Smallest and largest deletion share the existing repair and rotation implementation.
- The insert repair path and its conditional early exit remain unchanged.
- Inserts, both extreme-delete directions, and optimistic tree-level lookups can overlap under the node-local
  locking/version protocol; no per-tree read/write gate is required for this bounded scope.
- The removed node remains a stable object for the caller, with payload and pre-removal height retained, while no longer
  belonging to the live tree.

**Constraints and remaining work:**

- The proof assumes a previously valid AVL tree with correct stored heights and that all structural writers preserve I2
  and I4.
- The cursor-handoff argument depends on the extreme candidate having at most one inward replacement child and on repair
  starting at the former parent.
- Arbitrary-key deletion, two-child deletion, map removal/clear, generic node retirement, and concurrent direct
  `Node.find()` / live iterators remain out of scope.
- The branch owner reported all existing and new tests green on 2026-12-06, including deterministic rotation/repair,
  cursor-handoff, mutation interleaving, stress, and optimistic traversal-retirement coverage. These tests validate the
  implemented cases and schedules; they do not prove every possible concurrent execution.

## Verification references

- [Known issue KI005](../KIs/solved/KI005-concurrent-deletion-is-incomplete.md)
- [ADR003: conditional early repair termination](ADR003-early-repair-termination.md)
- [Architecture overview](../architecture/architecture.md)
- [Locking protocol](../architecture/locking-protocol.md)
- [Repair convergence](../architecture/repair-convergence.md)
- [Optimistic traversal](../architecture/optimistic-traversal.md)
- [Branch work plan and validation log](../branches/015-delete-extreme-descendants/FOLLOWUP.md)
