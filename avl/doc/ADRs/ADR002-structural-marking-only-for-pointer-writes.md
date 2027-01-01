# ADR: Mark structure versions only while child pointers are written

- **Status:** Accepted
- **Date:** 2026-12-01
- **Scope:** `structureVersion` marking in publication and repair (`AvlTree`)
- **Branch context:** `010b-tryout-optimize`; documents in `../branches/archive/011-optimize`

## Context

Phase 0 found that 62.8 % of all version increments were lock-only. Their sources:

- the publication lock, including failed publication attempts;
- the repair parent and current, which were marked before the rebalance decision;
- all children and grandchildren of the rotation neighbourhood, which were acquired with `lockStructureWrite()`.

Odd windows therefore contained waits for descendant locks and the user value factory.

An earlier attempt to mark only pointer writes (2026-10-24) produced a balance error and was reverted. It predates the
KI001 fix, which addressed the same failure class.

## Decision

**Invariant I2:** A node's `structureVersion` is odd exactly while its child pointers are written or its
`downRotationGeneration` is raised. Height and `parent` writes need no marking.

1. **V1 – Publication:** acquire `lockStructureStable()` and validate the unchanged version. Create the value under
   stable ownership. Mark only around the child-pointer write. The first-root publication works the same way.
2. **V2 – Repair lock set:** acquire children, grandchildren and pivot children with `lockStructureStable()`. Mark only
   the nodes whose child pointers change, immediately around `rotate*Locked`: the heavy child and, in a double rotation,
   the pivot.
3. **V3 – Repair parent and current:** mark them only inside the rotation branches. Height correction and descent never
   mark.
4. **V5 – Documentation and verification:** document I2 on `structureVersion` and on the rotation methods. Test nodes
   assert the marks of all nodes whose child pointers change, before every rotation and publication
   (`isStructureMarkedByCurrentThread()`).

`lockStructureWrite()` remains available but is used only by test support.

## Rejected and deferred alternatives

- **Keep broad marking (status quo):** unnecessary invalidations, and user code inside the odd window.
- **Range-based traversal validation** (`downRotationGeneration` as the exact criterion, plan items T1–T4): deferred.
  Measured insert retries are negligible (≤ 0.0003 per insert), so there is no throughput lever.

## Consequences

**Positive:**

- Odd windows contain only pointer writes.
- A running value factory no longer blocks traversal through the target (test
  `valueFactoryDoesNotBlockTraversalThroughTarget`).
- No measured throughput change, as Phase 0 predicted: V1 and V2 equivalent; V3 `single-create` +5.2 % / +3.4 %,
  inconclusive.

**Negative:**

- Correctness of optimistic traversal now depends on every future pointer writer (for example deletion) keeping I2. The
  test hooks guard the existing writers.
