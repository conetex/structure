# Benchmarking subproject follow-up

This file records work deliberately left open after `feature/improveBenchmarking56`. Items here are not merge blockers
unless explicitly marked.

## Experimental scenarios

### Parallel create/update

`not-calibrated_parallel-create-update.properties` targets an aggregate create/update mix from an initially empty map.
The deterministic profile used during calibration produced approximately 30% successful creates and 70% updates, but
unchanged identical-revision confirmations showed unstable whole-JVM regimes and did not consistently satisfy the
configured MRE.

Possible future work:

- resume identical-revision calibration only when this workload is needed;
- keep the create/update expectation documented in profile comments rather than adding harness complexity prematurely;
- revisit operation-mix instrumentation when delete operations are introduced, because final size alone will no longer
  recover the full create/update/delete mix.

### Single update

`not-calibrated_single-update.properties` performs single-threaded updates against a prefilled map. Tests with different
operation counts, JFR diagnostics, and increased preconditioning did not produce reproducible equivalence across
unchanged confirmation sessions.

Possible future work:

- investigate machine/JVM regime changes rather than continuing blind profile tuning;
- use system-level evidence for CPU frequency, Windows scheduling, endpoint-security activity, and thermal behavior;
- keep the scenario excluded from normal performance conclusions until repeated ordinary controls pass.

## Throughput visualization

The summary currently uses Mermaid because it keeps reports self-contained. Mermaid `xychart-beta` has important
limitations:

- renderer-dependent or missing legends;
- no reliable point labels;
- no true scatter plots;
- no robust grouped-bar spacing and labeling.

Do not keep adding increasingly indirect Mermaid workarounds. If the chart must show several commits unambiguously in
one plot, generate a proper SVG/PNG chart using a dedicated plotting implementation and keep the statistical tables
authoritative.

## Historical-revision compatibility

The runner overlays `AvlTreeScenario.java` and benchmark-owned `AvlTreeValidator.java`, and normalizes test-module
`opens` directives in temporary clones.

Future old revisions may still expose real compatibility boundaries, for example:

- changed or missing `AvlTree` types;
- different map constructors or insertion methods;
- missing `size()` or root/node access required by validation;
- incompatible Maven/JDK/module layout.

Preferred response order:

1. test the revision with `smoke.properties`;
2. isolate whether the failure is harness support or production API incompatibility;
3. add a benchmark-side adapter only when the measured operation remains semantically equivalent;
4. never silently patch the measured production algorithm;
5. clearly label any result based on `historical commit + compatibility adaptation`.

## Delete workloads

Delete operations are intentionally deferred. Adding deletes changes workload accounting and validation:

- final size no longer determines successful create count;
- update/create/delete ratios need explicit counters or deterministic expectations;
- expected final-size bounds and correctness checks must be redesigned;
- scenarios need clear semantics for existing versus missing-key deletes.

Treat this as a separate design increment rather than extending current insert/update scenarios ad hoc.

## Statistical and reporting improvements

Potential follow-ups, not current requirements:

- record machine/JDK/Maven metadata in a compact, reviewable form if needed for retained results;
- consider formal paired equivalence testing such as TOST only if the project wants to replace the current conservative
  95% CI containment rule;
- define a policy for multiple candidates/scenarios if results move from exploratory engineering use to formal decision
  gates;
- consider independent confirmation sessions as an explicit report-level concept rather than only a calibration
  practice;
- review the hard-coded Student-t lookup if scenarios ever use more than 30 pairs.

## Documentation cleanup

- Update any remaining references to old names such as `Topic1TraversalStateBenchmarkTest`, `TraversalStateBenchmark`,
  `AvlTreeScenarioBenchmark`, versioned runner filenames, or legacy CLI overrides.
- Review root-level historical documents such as `../../../legacy/BENCHMARK_TOPIC1.md`; archive or mark them obsolete if
  they conflict with the current benchmark subproject.
- Keep the scenario inventory in `../../../../../readme.md` synchronized with actual filenames and calibration status.
- The current `../../../../../readme.md` still contains some stale names in examples and CLI references; perform one
  final terminology pass after the merge if not completed beforehand.

## Optional runner improvements

- Make the canonical invocation parameter order deterministic instead of relying on hashtable key order.
- Improve early failure messages for harness-bundle and JPMS normalization problems.
- Consider retaining a minimal provenance record for the harness commit when running from an unclean worktree, or refuse
  retained benchmark runs unless the harness checkout is clean.
- Keep temporary-clone mutations visible in console diagnostics when debugging compatibility, but avoid publishing
  unnecessary manifest or hash artifacts.

## Deliberately out of scope

- Exact reproducibility of absolute throughput.
- Replacing this repository-specific harness with JMH without a concrete need.
- Treating CV thresholds as external standards.
- Using JFR-enabled timings as final benchmark evidence.
- Encoding scenario parameter values into filenames.
