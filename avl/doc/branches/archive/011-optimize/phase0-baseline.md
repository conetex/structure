# Phase 0: Baseline Measurements (Retries, Versions, Repair Path)

> Plan: [`optimize.md`](optimize.md), section 4 (Phase 0). Raw data: [`phase0-metrics-raw.md`](phase0-metrics-raw.md).

## Setup

- Measured code: `ea2a3a1` (identical to `86032bb`), instrumented on the disposable branch
  `analysis/010b-phase0-metrics` (commit `496e80d`).
    - Counters: static `LongAdder` instances in `AvlTree2mfr2.Phase0` at every retry, recovery, lock, marking, rotation,
      and repair point.
    - The instrumentation is **not** being merged.
- Driver: `AvlTreePhase0MetricsAnalyse` (runs only when explicitly invoked). It uses the benchmark harness load pattern:
  `SplittableRandom(12345 + worker)`, `nextInt(keyRange)`, insert-or-replace, production `Map`.
- After each load, `AvlTreeValidator.validateTree` checks the tree; every run was valid.
- Classification of a parent/edge retry:
    - **N** (necessary) if the current node's `downRotationGeneration` changed since the edge was read;
    - otherwise **U** (unnecessary).
- Two runs; the metrics were reproducible. The table shows run 2, with retry values as a range across both runs.

## Results

| Load                                          | Root restarts / 1000 inserts | Recovery searches / 1000 | Parent/edge retries / 1000 (N / U) | Spins / insert | Iter. / repair | of which after 1st consistent node | Repairs to root | Rotations / node | L1 / L2 / L3  |
|-----------------------------------------------|------------------------------|--------------------------|------------------------------------|----------------|----------------|------------------------------------|-----------------|------------------|---------------|
| single-create-like (1 T, 2 M)                 | 0                            | 0                        | 0 / 0                              | 0              | 6,89           | 3,09 (44,8 %)                      | 17,8 %          | 0,465            | 0 / 0 / 0     |
| parallel-create-like (16 T, 4 M)              | 0,0005–0,0018                | 0,041–0,055              | 0,006–0,009 / 0,031–0,047          | 0,0016         | 7,06           | 3,26 (46,1 %)                      | 17,7 %          | 0,466            | 3–4 / 3–7 / 0 |
| 24 Threads                                    | 0,0035–0,0038                | 0,035–0,054              | 0,004–0,007 / 0,029–0,046          | ≤ 0,0036       | 7,07           | 3,26 (46,2 %)                      | 17,8 %          | 0,466            | 9–10 / 3 / 0  |
| 64 Threads                                    | 0,0048                       | 0,086                    | 0,012 / 0,072                      | 0,0018         | 7,06           | 3,26 (46,1 %)                      | 17,7 %          | 0,466            | 10 / 4 / 0    |
| ValueFactory 2 µs (16 T, 1 M)                 | 0,020                        | 0,313                    | 0,028 / 0,279                      | 0,0054         | 6,71           | 2,91 (43,3 %)                      | 17,8 %          | 0,465            | 11 / 4 / 0    |
| high-contention-create (16 T, keyRange 400 k) | 0,0035–0,0040                | 0,048–0,050              | 0,004–0,005 / 0,042–0,045          | ≤ 0,0026       | 6,47           | 2,67 (41,2 %)                      | 17,7 %          | 0,465            | 7 / 4–6 / 0   |
| parallel-replace-like (200k prefilled)        | 0                            | 0                        | 0 / 0                              | 0              | –              | –                                  | –               | –                | –             |

Additional values, identical across all create loads:

- **Version bumps:** 62.8% of node bumps are lock-only. There are about 7.1 bumps per published node, of which 2.6 are
  necessary. Breakdown:

  | Source                           | Lock-only share              |
    |----------------------------------|------------------------------|
  | Publikation                      | ≈ 0 %                        |
  | P/C marking                      | 67% (height correction only) |
  | Child and grandchild write locks | 79%                          |

- **Repair:** 0.857 calls per published node (14% second children without repair), or ≈ 6.0 iterations per published
  node. Of these:
    - 0.86 seed iterations;
    - ≈ 2.8 iterations after the first consistent node.
- **Marked iterations:** ⅓ rotations, ⅔ height corrections only.
- **Rare:** descents to invalid rotation inputs (KI001), 3–7 per 4M inserts; relation retries during repair, 21–116 per
  4M.

## Assessment by Goal

**Goals 1, 3, 5 (insert retries): theory confirmed, volume negligible.**

- 77–91% of parent/edge retries are unnecessary (U). Anchors are often discarded simply because they are currently odd,
  even though their generation is unchanged.
- In absolute terms, however, there are at most 0.0003 retries per insert, even with 64 threads or a 2-µs factory. Root
  restarts occur at most 0.02 times per 1000 inserts.
- A throughput gain from T1–T4 is therefore **not expected** for the benchmark scenarios. The benefit would be
  simplification and robustness.

**Goal 2 (structure version): assumption confirmed.**

- Nearly two-thirds of all version bumps are lock-only.
- Because few retries occur, their main cost is additional writes to read nodes (cache invalidation). The effect is
  probably small, but inexpensive to address (V1–V3).

**Goal 4 (repair path): greatest opportunity.**

- 17.8% of repairs reach a consistent node and then continue to the root. These runs account for **≈ 46% of all repair
  iterations**; one seed iteration per repair (≈ 14%) is added to that.
- Early exit plus eliminating the seed iteration (O2/O3) could therefore address up to ≈ 60% of repair iterations and
  the hotspot at `rootSentinel` and the root.
- Leak triggers L1 and L2 do occur (3–11 per 1–4M inserts); L3 was not observed. An early exit without O1 would
  therefore occasionally leave stale heights. This is consistent with the rare but fatal KI003 failure mode.

**"At most one rotation per insert": already satisfied on average.**

- 0.465 rotations per published node, in both single-threaded and multithreaded runs. This matches the known average for
  sequential AVL insertion.
- Concurrency does not produce measurable additional rotations. The main advantage of Option B (≤ 1 rotation by
  construction) therefore has no measurable effect here.

## Consequences for Ordering (Proposal)

The Phase 0 decision rule applies: iterations per publication ≈ 6 ≫ 3, and a large share of runs reaches the root.

1. **Prioritize Phases 3 + 4:** O1 (close leaks L1/L2, behavior-neutral) → O2/O3/O4 (remove seed, add early exit, check
   only P after rotation). Decide on the healing contract (D1) first.
2. **Then Phase 1 (V1–V3):** inexpensive version hygiene; measure the effect.
3. **Defer Phase 2 (T1–T4):** no throughput opportunity for the measured loads; pursue only if needed for
   simplification.
4. **Defer Option B:** no measurable rotation problem; Option A can achieve the path benefit.

## Benchmark

In Phase 0 on `011-optimize`, only documentation was committed; production code is unchanged. A benchmark comparison is
therefore meaningful only starting with the first code phase. The instrumented analysis branch is not a candidate; a
benchmark there would measure only counter overhead.
