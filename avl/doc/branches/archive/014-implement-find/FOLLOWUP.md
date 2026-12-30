# FOLLOWUP: 014-implement-find

Status: the branch work is complete and documented in [HANDOFF.md](HANDOFF.md). The items below remain open after the
merge. When an item is done, note it here with a reference to the HANDOFF.md of the branch that did it. When all items
are done, rename this file to `DONE.md` and update all references.

## Purpose

Implement `findInTree` on top of the same optimistic traversal and recovery logic already used by
`insertOptimistically`.

The direct requirement was:

- extract the search phase from `insertOptimistically`;
- reuse that extracted phase in `findInTree`;
- keep helper/state visibility private for now;
- keep the search shape reusable by later delete work.

## Outcome of the branch (summary)

- Shared private helper `optimisticSearch(key, state)`. It returns `true` if the key was found (`state.current`),
  otherwise `false` with `state` describing the validated empty edge.
- The shared state type is `OptimisticInsertTraversalState`. The planned search-neutral names
  (`OptimisticSearchTraversalState`, `OptimisticSearchResult`) were **not** introduced; see open item 2.
- `findInTree` and `findNodeInTree` use the helper; `insertOptimistically` consumes it before publication.
- Architecture documentation updated: `architecture.md`, `optimistic-traversal.md`, `value-semantics.md`.

## Open items

1. **Direct tests for find.** There is no dedicated concurrency test for `findInTree` / `findNodeInTree` (find racing
   with insert, rotation, and value update). The interleaving suite in `AvlTreeConcurrentInsertRotationInterleavingTest`
   is the natural place. Exposing the search helper to tests needs package/module visibility work (deliberately out of
   scope so far).
2. **Search-neutral naming.** Rename `OptimisticInsertTraversalState` to a search-neutral name and decide whether an
   explicit `OptimisticSearchResult` (found / missing edge) is worth introducing before delete reuses the helper.
3. **Delete on top of the shared search** ([KI005](../../../KIs/solved/KI005-concurrent-deletion-is-incomplete.md)).
   Deletion and node lifetime need their own concurrency model.
4. **`AvlSet.add` is not atomic** (check, then insert): two concurrent adds of the same new key can both return `true`.
   It needs an insert-if-absent primitive in the tree.
5. **Benchmark calibration.** The find scenarios (`not-calibrated_*` in `../../../../benchmark-commits`) are not calibrated
   (see `../../../avl/benchmark-commits`). The recorded run in `HANDOFF-benchmark-20261203-214042` compares HEAD against
   HEAD only (A/A noise check): `parallel-find` -2.37 % mean, `parallel-read-insert` -7.59 % mean, both inconclusive. A
   calibrated comparison of insert throughput against `013-refactor-drop-legacy` is still missing.
6. **Remaining German text in tests** (CONTRIBUTING: the project language is English). Comments and messages in
   `AvlTreeValidator`, `AvlTreeTest`, `AvlTreeConcurrencyInsertTest`, `AvlTreeConcurrencyDeleteStressTest` predate this
   branch. Translate them; check first whether any assertion matches on message text.
7. **Harness naming.** `AvlTreeCommitsPerformanceComparatorTest` (harness) versus
   `AvlTreeCommitPerformanceComparatorTest` / `...FallbackTest` (tests): the singular/plural difference is easy to
   confuse. Consider one spelling.
8. **[KI008](../../../KIs/solved/KI008-iterator-strategies-are-mixed-and-confusing.md):** resolved in
   [019](../../019-improve-map-and-set/HANDOFF.md). Map and set now share stackless traversal; `keySet()` is a live view.

## Session handoff notes

- Keep method/class names and comments in English.
- Run compile checks only after changes under `src/`; ask for the test scope before running tests (see
  `../../../../../AGENTS.md`).
- Last verified full run (before the final comment-only changes): `mvn clean test`, 77 tests, 0 failures.

## Session log

### 2026-12-03

- Implemented the private extraction in `AvlTree.AbstractTree` and rewired `findInTree`.
- Root-first-insert behavior preserved by recalculating the root sentinel height directly after first publication.
- Fixed `src/test/java/module-info.java` so the test module path starts (`mvn clean test` passed).
- Renamed benchmark harness classes; updated `../../../../benchmark-commits` and `readme.md` accordingly.
- Prepared the merge: architecture documentation, English-only comments in touched files, HANDOFF.md.

