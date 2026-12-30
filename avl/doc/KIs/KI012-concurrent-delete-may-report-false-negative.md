# KI012: Concurrent delete may report a false negative for a present key

Status: **Open, reproduced**
First observed: 2026-12-13
Area: `avl` concurrent arbitrary-key deletion / optimistic traversal
Not the previously solved KI010: the mechanism has **not** been established.

## Symptom

A `delete(key)` / `AvlMap.remove(key)` operation sometimes returns `null` although the workload expects the key to be
present. An immediate `get(key)` in the same worker has returned the stored value (`v0`). This has occurred in the full
benchmark and in a JUnit stress test without the benchmark runner.

The benchmark uses a deterministic, precomputed per-worker insert/delete plan. Each worker owns a disjoint congruence
class of keys, and the same worker executes each key's insert and delete calls sequentially. The plan never schedules a
second delete of a key without an intervening insert. Thus, assuming completed operations respect their contracts, the
delete should find its key. Other workers may still rotate or transplant shared ancestor nodes.

## Observed frequency (2026-12-13)

Across two identical-revision calibration sessions with 16 workers, 200,000 keys and 16 million mixed insert/delete
operations per measurement, five unsuccessful deletions were reported among 464,086,188 delete attempts.

Observed rate: approximately 1.08 × 10⁻⁸ per delete attempt, or one failure per 92.8 million attempts.

This is a workload-specific empirical observation, not a general probability estimate. The defect remains reproducible
independently through AvlTreeMixedOperationsStressTest#benchmarkEquivalentInsertDeleteReportsFirstFalseNegative.

## Reproduction (JUnit)

Test:
`com.conetex.structure.avl.test.AvlTreeMixedOperationsStressTest#benchmarkEquivalentInsertDeleteReportsFirstFalseNegative`

From repository root, PowerShell 5.1:

```powershell
mvn -pl avl "-Dtest=AvlTreeMixedOperationsStressTest#benchmarkEquivalentInsertDeleteReportsFirstFalseNegative" test
```

The added method is a **new `@Test`**, not a replacement of the original mixed-operations test. It reproduces the
`parallel-create-delete.properties` workload independently of `benchmark-commits/run.ps1`: 16 workers, key range
200,000, approximately half-prefilled, 16,000,000 planned operations, seed 12345, disjoint worker key partitions, random
membership-valid insert/delete choices. A shorter run may be selected with `-Davl.mixedRepro.operations=...`; this does
not guarantee reproduction. interleaving remain nondeterministic.

Observed failure on 2026-12-13, first run of a ten-run attempt:

```text
AVL_DELETE_NEGATIVE key=60917 branch=initial-negative thread=benchmark-repro-5
  parentKey=60924 expectedParentVersion=4 observedParentVersion=4
  expectedParentRsg=-2147483647 observedParentRsg=-2147483647
  currentKey=60920 currentVersion=8 currentRsg=-2147483646
  secondSearch=FOUND secondIdentity=807599562
BENCHMARK_REPRO_DELETE_MISS worker=5 opIndex=3817 key=60917 immediateGet=v0
```

JUnit reported one failed test, zero errors, at 0.543 seconds. This failure is **observed**, not guaranteed on every
run.

Earlier benchmark observations:

- 2026-12-13: one missed deletion out of 8,001,486 attempts in a measured run; final size still 97,028.
- `worker=7 opIndex=788232 key=36855 immediateGet=v0`.
- `worker=5 opIndex=854184 key=57941 immediateGet=v0`.
- `key=10551 branch=initial-negative secondSearch=FOUND` in an instrumented benchmark run.

## What is established and what is not

- **Established:** a delete reports `null` for a key expected present; a following lookup has found the key. The JUnit
  reproducer fails independently of the benchmark runner.
- **Established:** for key 60917, the diagnostic branch was `initial-negative`; the recorded expected/observed parent
  version and RSG were equal at the diagnostic observation.
- **Not established:** the exact concurrent rotation/transplant interleaving, linearization point, or whether the
  negative search validation, recovery, or another mechanism is responsible. A second lookup returning FOUND does not by
  itself prove continuous reachability during the earlier delete.
- **Not established:** that this is a regression of KI010. KI010 remains solved.

## Investigation / acceptance

1. Preserve failing Surefire output and the relevant commit hash and test command.
2. Trace the actual `optimisticSearch()` negative-return path, recovery anchors, structural versions, RSG and concurrent
   pointer changes.
3. Construct a deterministic interleaving reproducer once the specific schedule is known.
4. Fix the identified cause without weakening the JUnit assertion; verify this reproducer and existing
   deletion/insert/lookup interleaving tests.

## Related investigation: search during a deep-successor transplant

The [long-spine deletion baseline](../architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-long-spine-baseline.md)
traces the implementation's extraction, transplant, and delayed spine invalidation.
The [search experiment index](../architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-experiments.md)
overlays a wait-only traversal that deliberately omits the validation and recovery in `optimisticSearch()`. These are
investigation scenarios, not KI012 reproductions or evidence that a transplant caused the observed failure.

- [Resume on the old extraction spine](../architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-wait-80.md):
  `S55` eventually reaches `57.left == null`, although the promoted successor is reachable above the old spine. Use this
  to check whether a retained recovery anchor still covers the searched key: the local child edge at an upper spine node
  can be unchanged even though the reachable key range shrank.
- [Resume on the detached target](../architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-wait-50.md):
  a traversal holding old node `50` can miss surviving descendants once its child links are cleared. Contrast this
  with [resuming at the live attachment parent](../architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-wait-100.md),
  which follows the replacement edge and finds the surviving keys in the model.

For the real `initial-negative` path, check whether the observed `null` child is accepted from a node that is still live
and whose subtree still covers the key. Capture the anchor identity, relevant parent/child edges, `structureVersion`,
and `rangeShrinkGeneration` at snapshot, recovery, and negative-return validation, and correlate them with the
concurrent rewiring. Equal parent version and generation in the existing diagnostic do not establish that the retained
search path was valid. If the protocol requires a check that the code skips or misapplies, investigate an implementation
defect; if an execution obeying all protocol checks can still accept the false negative, investigate a protocol gap.
Neither is established yet.

## Benchmark policy

The mixed benchmark may continue as a **performance workload**, but if its strict `successfulDeletes == deleteAttempts`
assertion is removed, it must still report attempts, successes, failures and final size. Do **not** relabel an
unsuccessful delete as successful or claim the workload is guaranteed-successful in the observed implementation. Treat
performance results as provisional while KI012 is open; do not use them to establish concurrency correctness.
