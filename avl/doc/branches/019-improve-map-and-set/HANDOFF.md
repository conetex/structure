# 019 — Baseline and collection traversal

Branch: `feature/019-baseline`. Merge number: `019`. The predecessor tag `018-naming-and-semantics` is present on the
local `main` history. The branch also contains the preceding formatting and Sonar cleanup commits.

## Changes and compatibility

- [`AvlTraversal`](../../../src/main/java/com/conetex/structure/avl/AvlTraversal.java) implements in-order, reverse
  in-order, pre-order, and post-order traversal via parent and child links. The root's `getParent()` returns `null`
  instead of exposing the sentinel. Iterators use constant auxiliary space and throw `NoSuchElementException` on
  exhaustion. They do not support concurrent structural changes or iterator removal.
- `AvlMap` and `AvlSet` extend `AvlTree.AbstractTree` directly and use the new traversal for iteration and `size()`.
  `AvlSet.toArray()` now collects elements from the iterator instead of recursively calling itself.
- `AvlMap.keySet()` now returns a cached O(1) live view, not a copied set. Direct removal updates the map, including
  for `null` values; adding and bulk removal remain unsupported. `values()` and `entrySet()` remain unmodifiable
  snapshots. See [collection traversal and views](../../architecture/value-semantics.md#collection-traversal-and-views).
- [KI008](../../KIs/solved/KI008-iterator-strategies-are-mixed-and-confusing.md) is resolved: the public collections
  share one traversal implementation and no production or test callers remain on the old one.

## Verification

- 2027-01-01: `mvn -B -pl avl clean test` on Windows with Temurin 21, compiling for Java 18: 235 reported,
  53 skipped, 182 passed, no failures or errors. This run preceded removal of the unused traversal class.
- `AvlTraversalTest`, `AvlTraversalSmokeTest`, and `ApiTest` cover ordering, iterator exhaustion, the key view, and
  the repaired array conversions. `InsertStressTest` uses current traversal for its lookup diagnostics.

## Before merge

- Repository owner: remove the unused old traversal class using IDE refactoring. The historical mentions in KI008
  and the 014 handoff are preserved and annotated; they are not code dependencies.
- Recheck references and run validation on the final state after deletion. Commit the changes and apply the merge tag
  according to the [contribution rules](../../../../CONTRIBUTING.md). No performance claim is made beyond the
  algorithmic space and time bounds above; benchmark comparisons were not part of this verification.

