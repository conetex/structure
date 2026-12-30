# KI004: `parallel-create` benchmark regimes

**Status:** Open measurement issue.

Identical revisions may enter substantially different throughput regimes. Use full hashes and duplicate revisions; use
this scenario for large regressions/correctness, not unsupported micro-performance claims.

**Observation (branch 011):**

- Large effects were resolvable despite the regimes: O3 measured `parallel-create` +28.2 %, CI 25.7–30.6 %.
- Effects of a few percent (O1, V2, V3, and O2b compared with O3) stayed inconclusive or noisy; one control entry
  measured +1.5 % against itself.
- `single-create` was the more informative scenario for repair changes.

The issue remains open.
