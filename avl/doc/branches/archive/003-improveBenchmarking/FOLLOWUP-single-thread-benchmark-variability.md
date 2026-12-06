# Why single-thread benchmark scenarios can still be noisy

## Observation

During calibration, the single-thread scenarios were unexpectedly difficult to stabilize. Intuitively, single-thread measurements should be among the cleanest cases:

- the benchmark operation sequence is deterministic for a fixed seed;
- there are no competing benchmark workers;
- there are no worker-to-worker interleavings;
- there is no waiting caused by benchmark workers blocking one another on parts of the tree;
- in a prefilled update scenario, even map occupancy is fixed.

This expectation is reasonable at the **algorithm and workload level**. The calibration results nevertheless showed that deterministic single-thread execution does not imply deterministic wall-clock performance.

## Workload determinism and machine determinism are different things

A single-thread benchmark removes important application-level sources of nondeterminism. It does not remove nondeterminism introduced by the JVM, operating system, processor, or other activity on the machine.

For a single benchmark worker, the measurement path is approximately:

```text
one benchmark worker
        ↓
one schedulable Java thread
        ↓
one logical CPU/core at a time
        ↓
wall-clock elapsed time
```

This makes the measured throughput directly sensitive to disturbances affecting that one execution stream.

For example, if a measured workload lasts 16 seconds and the benchmark thread effectively loses 300 ms of CPU time to scheduling or another disturbance, the disturbance already represents about:

```text
0.3 s / 16 s = 1.875%
```

A one-second disturbance represents:

```text
1 s / 16 s = 6.25%
```

There is no second benchmark worker that can continue producing useful throughput while the single worker is delayed.

## Why parallel workloads can sometimes look more stable

Parallel execution introduces its own nondeterminism:

- worker scheduling;
- concurrent tree operations;
- contention;
- different interleavings;
- possible waiting on shared structures.

However, aggregate throughput from several workers can also average some machine-level disturbances. If one of 16 workers temporarily receives less CPU time while the others continue, the disturbance need not reduce total throughput by the same relative amount as an equivalent interruption of the only worker in a single-thread benchmark.

This leads to a useful distinction:

> Parallel workloads introduce more algorithmic and scheduling interactions, but aggregate throughput can average some short-lived machine disturbances.

Conversely:

> Single-thread workloads minimize workload nondeterminism but can expose machine-level variability very directly.

## CPU frequency and power state are plausible contributors

A single CPU-bound Java worker does not normally saturate the complete CPU package. Modern processors dynamically change operating conditions such as:

- active core;
- clock and boost frequency;
- package power state;
- P-states and C-states;
- thermal limits.

A single-thread workload can therefore execute under different effective per-core conditions between JVM processes.

A sufficiently parallel workload drives more cores simultaneously and may move the machine into a more stable all-core operating regime. That regime can have lower per-core performance while still producing more reproducible aggregate behavior.

The calibration results are consistent with this hypothesis, but they do **not** prove CPU frequency or power management to be the specific cause.

## Core migration is another plausible source

The operating system can migrate the benchmark thread between logical CPUs. A migration can affect:

- private CPU caches;
- TLB state;
- local core frequency;
- scheduling latency;
- NUMA locality on larger machines.

With one benchmark worker, that worker is effectively the complete measured workload. With many workers, such effects are distributed across an aggregate measurement.

A useful future diagnostic experiment would therefore be to run a single-thread scenario with the JVM process pinned to a fixed logical CPU and compare identical-revision controls with and without processor affinity. Such an experiment should be treated as diagnosis first, not silently incorporated into the benchmark methodology.

## A single-thread benchmark is not a single-thread JVM

Even when the benchmark workload has only one worker, the JVM process has additional activity, including for example:

- garbage-collection threads;
- JIT compiler threads;
- VM service threads;
- reference processing;
- operating-system activity around the process.

For allocation-heavy workloads such as tree creation, JVM runtime activity can interfere with the only thread performing useful benchmark operations. A pause or scheduling disturbance therefore directly affects measured elapsed time.

## What calibration showed

The single-thread calibration sessions repeatedly produced whole-JVM performance regimes despite deterministic inputs and correct benchmark execution. The effects were sometimes too large to explain as small statistical fluctuations alone.

Increasing measured operation counts did not reliably eliminate the variation. Increasing preconditioning helped some sessions but did not guarantee reproducibility. JFR diagnostic runs also changed the timing distribution substantially in some cases, which confirms that diagnostic instrumentation itself can perturb the execution environment.

These observations shift the likely problem away from operation-sequence randomness and toward process-, JVM-, operating-system-, or machine-level effects.

## Why paired analysis still helps

The benchmark compares revisions within temporal rounds. If nearby baseline and candidate JVMs experience similar machine conditions, round-paired analysis can remove part of the shared variation even when the independent per-entry coefficient of variation is high.

This explains why some calibration sessions showed poor independent CV values while the paired effect estimate remained close to zero and its confidence interval stayed within the configured minimum relevant effect band.

Pairing cannot remove every disturbance. If machine conditions change between the two JVMs in one pair, the pair can still show a large delta. But the calibration experience supports keeping paired analysis as the primary comparison method and CV as a secondary repeatability diagnostic.

## Practical conclusion

The calibration experience suggests the following distinction:

> **Single-thread scenarios minimize workload nondeterminism but can maximize sensitivity to process- and machine-level variability.**

and, conversely:

> **Moderately parallel scenarios introduce workload concurrency but can average short-lived machine disturbances and may drive the CPU into a more stable operating regime.**

Therefore, unexpectedly noisy single-thread results should not automatically be interpreted as a defect in the deterministic workload or as insufficient operation count. Before repeatedly increasing operations, warmup, rounds, or preconditioning, investigate whether the machine is switching between different execution regimes.

## Possible future diagnostics

If the single-thread scenarios are revisited, useful diagnostic experiments include:

1. pinning the measured JVM process to one logical CPU;
2. recording effective CPU frequency and processor power state during the run;
3. correlating Windows scheduler and competing-process activity with slow JVMs;
4. checking endpoint-security activity during temporary clone and JVM execution;
5. comparing ordinary runs with JFR diagnostics while remembering that JFR itself perturbs timing;
6. repeating the same profile under controlled power and thermal conditions.

These investigations should precede another round of blind workload tuning.
