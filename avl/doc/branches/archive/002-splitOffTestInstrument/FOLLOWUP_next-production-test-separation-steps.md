# Next production/test separation steps for `AvlTree`

- **Status:** Proposed work plan
- **Date:** 2026-11-18
- **Scope:** `AvlTree` only
- **Branch context:** `feature/splitOffTestInstrument`

## Context

The current branch has already removed or relocated major test, analysis, and diagnostic concerns from production:

- test-only rotation counters;
- skip-repair control;
- explicit test repair entry;
- traversal printing;
- rotation debug printing;
- bounded repair tracing;
- AVL validation.

The remaining separation work is less about moving complete helper classes and more about classifying production
diagnostics, removing obsolete analysis calculations, and recording visibility debt introduced by cross-module test
instrumentation.

This plan intentionally ignores `AvlTree1`, `AvlTree3`, and historical/experimental variants because those classes are
expected to be removed later.

## Decision summary

The next refactoring will proceed in this order:

1. Remove rotation-analysis calculations and output from production.
2. Classify every remaining console diagnostic.
3. Convert mandatory lock-contract diagnostics into production exceptions.
4. Delete impossible conditions and dead commented diagnostics.
5. Postpone visibility narrowing to a dedicated cleanup.
6. Later replace test-only uses of `MapNode` and `MapLeafNode` before removing those production classes.

## 1. Remove rotation-analysis output

The first target is analysis-only output embedded in rebalance paths, including messages such as:

```text
WORSE-L
WORSE-R
Hey did we not rotate?
this never should be
```

The associated variables and calculations should also be removed when they exist only to generate those messages, for
example:

```java
before
after
lhBefore
rhBefore
currentWasLeft
```

This work should not change tree behavior. It should only remove retrospective analysis calculations and console output
from production hot paths.

### Verification

```powershell
git grep -n `
    -e 'WORSE-L' `
    -e 'WORSE-R' `
    -e 'Hey did we not rotate' `
    -e 'this never should be' `
    -- src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java
```

Expected: no output.

Then run:

```powershell
git diff --check
mvn clean test
```

### Suggested commit

```text
refactor: remove rotation analysis output from production
```

## 2. Classify all remaining console diagnostics

Inventory:

```powershell
git grep -n `
    -e 'System.err.println' `
    -e 'System.out.println' `
    -- src/main/java/org/conetex/runtime/instrument/collection/AvlTree2mfr2.java
```

Each occurrence must be assigned to one of these categories.

### Category A: analysis-only output

Examples include comparative rotation quality messages and informal investigation output.

Action:

- remove the output;
- remove calculations used only by the output;
- preserve any actual structural mutation or decision logic.

### Category B: mandatory production contract

Examples include checks that a rotation participant is write-locked:

```java
if (!right.isLockWrite()) {
    System.err.println("not locked");
}
```

Continuing after such a failure is unsafe because production mutates structure despite a violated lock precondition.

Action:

- replace output with an exception;
- prefer `IllegalMonitorStateException` for missing lock ownership;
- include the affected role in the message, such as `parent`, `current`, `right`, `leftRight`, or transfer subtree.

Example:

```java
if (!right.isLockWrite()) {
    throw new IllegalMonitorStateException(
            "right rotation participant must be write-locked");
}
```

This is production invariant enforcement, not test code.

### Category C: recoverable runtime warning

If a condition is genuinely recoverable and expected under concurrency, do not convert it mechanically into an
exception.

Action:

- first establish the retry/recovery contract;
- remove print-only behavior if the algorithm already retries safely;
- otherwise route through a future production logging policy.

No logging framework should be introduced solely for this separation branch.

### Category D: impossible or contradictory condition

Example pattern:

```java
heightOf(leftRight) > heightOf(leftLeft) && leftRight == null
```

Because `heightOf(null)` is zero and valid node heights are non-negative, such a branch cannot be reached under the
stated expression.

Action:

- delete the branch;
- do not move it to tests;
- add a focused assertion test only if the deleted branch represented a meaningful invariant.

### Category E: commented diagnostics

Action:

- delete obsolete commented `System.err` and `System.out` code;
- retain comments only when they explain an algorithmic invariant or historical design decision still relevant to the
  current implementation.

## 3. Lock-contract enforcement in rotation methods

The following production methods require a later focused pass:

```java
rotateLeftLocked(...)
rotateRightLocked(...)
rotateLeftRightLocked(...)
rotateRightLeftLocked(...)
replaceChildLocked(...)
```

Their Javadocs already state required lock ownership. Runtime checks should match those contracts.

### Required checks

Depending on the operation, verify write ownership for:

- `parent`;
- `current`;
- heavy child (`left` or `right`);
- inner pivot (`leftRight` or `rightLeft`);
- non-null transfer subtrees;
- `newChild` in `replaceChildLocked(...)`.

### Failure behavior

Use hard failure rather than console output:

```java
throw new IllegalMonitorStateException(...);
```

### Risk

This may expose paths that previously printed and continued. Therefore:

- perform this in a separate commit;
- run focused deterministic rotation/interleaving tests first;
- then run the full concurrency suite;
- finally run `mvn clean test`.

### Suggested commit

```text
refactor: enforce AVL rotation lock contracts
```

## 4. Visibility debt remains, but is postponed

Several production methods currently have widened visibility to support cross-module test instrumentation, including
repair entry and rotation operations.

Examples include:

```java
rebalanceRepairWithWriteLocks(...)
rebalanceRepairWithWriteLocksImpl(...)
rotateLeftLocked(...)
rotateRightLocked(...)
rotateLeftRightLocked(...)
rotateRightLeftLocked(...)
```

The current source already records that some methods are public only because test code resides in another
package/module.

For the current coarse separation branch, this is accepted technical debt.

### Future visibility cleanup goals

- use `protected` where subclass overrides require access;
- use package-private or private for implementation details where module/package architecture permits it;
- avoid public methods that are not supported production API;
- review module exports and test-module access before adding bridge methods;
- prefer semantically named production methods over `subclass*` bridge APIs.

This work should happen after the production/test behavior split is stable.

## 5. Public diagnostic state

Production exposes mutable diagnostic/coordination fields such as:

```java
blockedByInsert
blockedByBalance
```

These fields may participate in actual coordination and therefore cannot simply move to test code. However, exposing
mutable `AtomicInteger` instances publicly is an API leak.

### Future cleanup options

- keep fields private;
- expose read-only count methods if diagnostics still require the values;
- remove validator checks that no longer provide useful coverage;
- avoid allowing test code to mutate production coordination counters.

This is not part of the next commit.

## 6. `MapNode` and `MapLeafNode`

`MapNode` and `MapLeafNode` remain in production, while active insertion primarily uses generic `Node` construction.
Their active value appears to be manual analysis fixture construction rather than normal production insertion.

They should not be removed immediately because analysis code may still instantiate them.

### Future migration

1. Replace manual analysis fixtures with test-side node subclasses or factories.
2. Confirm no production path creates `MapNode` or `MapLeafNode`.
3. Remove the production classes if they are unused.
4. Revisit the intended future taxonomy separately:
    - `MapNode<K,V>`;
    - `SetNode<K>`;
    - optional leaf forms only after deciding the stable-node-identity constraint.

This work belongs after the diagnostic-output pass.

## 7. Test, benchmark, and analysis separation

The rename to an `Analyse` class is a useful semantic first step. The longer-term source layout may become:

```text
src/test/java       deterministic automated tests
src/jmh/java        JMH benchmarks
src/analysis/java   exploratory and diagnostic workloads
```

For now, naming is sufficient. Introducing new Maven source sets or modules is out of scope for this branch.

## Recommended sequence of commits

### Commit 1

```text
refactor: remove rotation analysis output from production
```

Scope:

- remove `WORSE-L` / `WORSE-R` calculations and output;
- remove post-rotation print assertions;
- remove impossible print-only branches;
- remove dead commented rotation diagnostics.

### Commit 2

```text
refactor: enforce AVL rotation lock contracts
```

Scope:

- replace `not locked` output with exceptions;
- align runtime checks with rotation Javadocs;
- retain behavior when all preconditions are satisfied.

### Commit 3

```text
refactor: remove obsolete AVL console diagnostics
```

Scope:

- handle remaining non-rotation print statements after classification;
- remove dead comments;
- retain only intentional production failure behavior.

## Completion criteria

The production/test separation pass is complete when:

- production contains no analysis-only console output;
- mandatory lock violations fail explicitly;
- no test-only mode, counter, trace, validator, visualizer, or manual repair API remains in production;
- remaining public/protected methods are recorded for later visibility cleanup;
- deterministic tests, concurrency tests, stress tests, and benchmarks remain green;
- `AvlTree` production behavior is unchanged for valid execution paths.
