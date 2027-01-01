# Known issues and hard-earned constraints

This is the central index. Full explanations live in one file per issue.

| ID                                                                       | Status                                           | Summary                                                                              |
|--------------------------------------------------------------------------|--------------------------------------------------|--------------------------------------------------------------------------------------|
| [KI001](solved/KI001-invalid-rotation-input-under-concurrent-repair.md)  | Fixed; regression-sensitive.                     | invalid rotation input under concurrent repair                                       |
| [KI002](KI002-lazy-value-lock-initialization-uses-node-monitor.md)       | Accepted design debt.                            | lazy value-lock initialization uses the node monitor                                 |
| [KI003](solved/KI003-local-stability-is-not-repair-termination-proof.md) | Solved in 011; guardrail remains.                | local stability alone is not a termination proof                                     |
| [KI004](KI004-parallel-create-benchmark-has-fast-slow-regimes.md)        | Open measurement issue.                          | `parallel-create` benchmark regimes                                                  |
| [KI005](solved/KI005-concurrent-deletion-is-incomplete.md)               | Open; general-key/two-child deletion incomplete. | extreme-descendant Node deletion is implemented; general deletion remains incomplete |
| [KI006](KI006-early-exit-repair-does-not-heal-pre-broken-trees.md)       | Accepted constraint (011).                       | early-exit repair does not heal pre-broken trees                                     |
| [KI007](KI007-value-factory-runs-under-structure-ownership.md)           | Open API contract.                               | value factory runs under structure ownership of the publication target               |
| [KI008](solved/KI008-iterator-strategies-are-mixed-and-confusing.md)     | Solved in 019.                                   | map and set use a single stackless parent-pointer traversal                           |

## Adding an issue

Create `KINNN-descriptive-kebab-name.md` and add one row above. Keep this index concise; the issue file owns the
explanation, tests, and references. Move solved issues to `solved` and record the resolution in the issue file.