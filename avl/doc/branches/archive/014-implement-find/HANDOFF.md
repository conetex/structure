# Handoff: Merge `feature/12-refactoring2` into `main` (014-implement-find)

> Open items: [`FOLLOWUP.md`](FOLLOWUP.md). Benchmark run: [
`HANDOFF-benchmark-20261203-214042`](HANDOFF-benchmark-20261203-214042/summary.md).

## 1. Merge

- **Source and target:** The source is `feature/12-refactoring2`, the target is `main`, and the merge base is `7b4108d`.
- **Merge tag:** `014-implement-find` on the commit to be merged.
- **Included merge numbers:** The branch also carries the already tagged work `012-refactor-split-off-legacy`
  (`af85511`) and `013-refactor-drop-legacy` (`acbaf15`). Merge numbers must be consecutive: tag `012` and `013` are
  merged first (or together), then `014`.
- **Documentation layout:** Merged branch folders were moved from `../../..` to `../archive` (001-010) and `../..`
  (011-014). References were updated mechanically.

## 2. Changes included in the merge

### Production (`AvlTree.java`)

- The optimistic search phase was extracted from `insertOptimistically` into the private helper
  `optimisticSearch(key, state)`. It returns `true` if the key was found (`state.current`), otherwise `false` with the
  state describing the validated empty edge (`state.current == null`: empty tree).
- `findInTree` and `findNodeInTree` use this helper instead of a plain child-pointer walk. Find takes no structure
  ownership and does not repair.
- `insertOptimistically` consumes the helper result before the publication commit. Publication and repair semantics are
  unchanged. The root-first insert recalculates the sentinel height directly after publication.
- English translation of a German block comment in `rebalanceLeftHeavyLockedImpl1`.

### Production (`AvlMap`, `AvlSet`, `AvlTraversal`) and tests, from the preceding commit `5ddb072`

- `AvlMap` / `AvlSet` implement the `Map` / `Set` operations that do not need deletion; deleting operations throw
  `UnsupportedOperationException` (KI005). Views are snapshots (KI008).
- New benchmark operations `find` and `read-insert`, with the scenario files `not-calibrated_single-find`,
  `not-calibrated_parallel-find`, and `not-calibrated_parallel-read-insert`.

> **Begin annotation — 019-baseline — 2027-01-01T22:03:06+01:00**
>
> The historical traversal described above was superseded by
> [`AvlTraversal`](../../../../src/main/java/com/conetex/structure/avl/AvlTraversal.java). `AvlMap.keySet()` now returns
> a live view; `values()` and `entrySet()` remain snapshots. See the [019 handoff](../../019-improve-map-and-set/HANDOFF.md).
>
> **End annotation — 019-baseline**

### Tests and build

- `src/test/java/module-info.java`: fixed so the test module path starts. `mvn clean test` previously failed with
  `InvalidModuleDescriptorException: Package com.conetex.structure.avl not found in module`.
- Harness classes renamed:

  | Old                           | New                                              |
    |-------------------------------|--------------------------------------------------|
  | `AvlTreeScenario`             | `AvlTreeCommitsPerformanceComparatorTest`        |
  | `AvlTreePerformanceTest`      | `AvlTreeImplementationsPerformanceTest`          |
  | `AvlTreeScenarioTest`         | `AvlTreeCommitPerformanceComparatorTest`         |
  | `AvlTreeScenarioFallbackTest` | `AvlTreeCommitPerformanceComparatorFallbackTest` |

- `../../../../benchmark-commits` and `../../../avl/benchmark-commits` use the new names.
- `AvlTreeConcurrencyRotationAnalyseTest` and `AvlTreeCommitsPerformanceComparatorTest` /
  `AvlTreeImplementationsPerformanceTest` are only run on explicit request (system properties `analysis.rotation`,
  `benchmark.implementations`, `benchmark.scenarios`); a plain `mvn test` skips them. German comments and one output
  label in these files were translated.

### Documentation

- `../../../architecture/architecture.md`, `optimistic-traversal.md`, `value-semantics.md`: shared search phase, find
  semantics, collection views.

## 3. Verification

- `mvn clean test` (full suite): 77 tests, 0 failures, 0 skipped, `BUILD SUCCESS`. Run before the last comment-only
  edits.
- After the last edits (comments and documentation only): compile check only, as required by `../../../../../AGENTS.md`.
- Benchmark `HANDOFF-benchmark-20261203-214042`: HEAD against HEAD (A/A), not calibrated. `parallel-find` -2.37 %,
  `parallel-read-insert` -7.59 % mean, both inconclusive. It is a noise check, not a performance comparison with `main`.

## 4. Known limitations

- No dedicated concurrency tests for find yet.
- `AvlSet.add` is check-then-insert (not atomic).
- Remaining German comments and messages in older tests.
- Details and further items: [`FOLLOWUP.md`](FOLLOWUP.md).

