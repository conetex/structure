# ADR: Centralize AVL validation without coupling it to the test-node hierarchy

- **Status:** Proposed
- **Date:** 2026-11-18
- **Scope:** `AvlTree`, test instrumentation, future node hierarchy
- **Branch context:** `feature/splitOffTestInstrument`

## Context

The current refactoring separates production behavior from test, analysis, diagnostic, and benchmark code.

Validation is currently needed by tests, not by the production collection API. The validation logic should therefore
move to test sources. At the same time, the implementation should remain centralized so that ordering, height, and
AVL-balance checks are not duplicated across test node classes.

The current production hierarchy is roughly:

```text
AbstractNode<K,V>
└── Node<K,V>
    ├── MapNode<K,V>
    ├── MapLeafNode<K,V>
    └── RootSentinel<K,V>
```

The active implementation still primarily constructs plain `Node<K,V>` instances. `MapNode` and `MapLeafNode` exist, but
are not yet the effective production taxonomy.

The current test hierarchy is roughly:

```text
AvlTree2mfr2.Node<K,V>
└── InstrumentedAvlTreeSupport.TestNode<K,V>
    └── RotationStressTreeSupport.StressNode<K,V>

AvlTree2mfr2.RootSentinel<K,V>
└── InstrumentedAvlTreeSupport.TestRootSentinel<K,V>
    └── RotationStressTreeSupport.StressRootSentinel<K,V>
```

`TestMap` injects `TestRootSentinel`, which creates `TestNode` children. `StressMap` injects `StressRootSentinel`, which
creates `StressNode` children.

A possible design was to introduce a common base test node containing validation and let all test node implementations
inherit from it. This is not a good fit for the current hierarchy and would constrain the intended future production
design.

## Decision

### 1. Validation will be implemented as a centralized test-side structural algorithm

Validation will be moved to a dedicated test-source class, for example:

```text
src/test/java/org/conetex/runtime/instrument/collection/test/
    AvlTreeValidationTestSupport.java
```

The validator will operate on the minimal structural API of `AvlTree2mfr2.AbstractNode<K,V>`:

```java
key();
value();
height();
left();
right();
```

It will recursively validate:

- binary-search-tree ordering using inherited minimum and maximum bounds;
- stored height against the recursively calculated height;
- AVL balance using the difference between left and right subtree heights;
- optional analysis checks that are still genuinely required by tests.

The validator will not depend on concrete classes such as `TestNode`, `TestRootSentinel`, `StressNode`, `MapNode`,
`SetNode`, or leaf variants.

### 2. Validation will not be introduced through a common test-node superclass

A new `BaseTestNode` will not be added merely to host validation.

Java single inheritance prevents `TestNode` and `TestRootSentinel` from sharing such a superclass while they must extend
different production classes:

```java
TestNode extends AvlTree2mfr2.Node
TestRootSentinel extends AvlTree2mfr2.RootSentinel
```

Inserting a new test-specific inheritance layer into production would couple production architecture to test
requirements and further entrench the current `rootSentinel` design.

Validation is a whole-tree structural operation, not intrinsic behavior of an individual map, set, branch, leaf,
sentinel, or stress node. Composition through a validator is therefore preferred over inheritance.

### 3. Test convenience may be provided without duplicating validation

If convenient calls such as `testMap.validateTree()` are desired, a test-only interface may delegate to the centralized
validator:

```java
interface ValidatableTestTree<K extends Comparable<K>, V> {

    AvlTree2mfr2.AbstractNode<K, V> validationRoot();

    default int validateTree() {
        return AvlTreeValidationTestSupport.validateTree(validationRoot());
    }
}
```

`TestMap` and `TestSet` may implement this interface. Ordinary production maps used in isolation tests will be validated
explicitly:

```java
AvlTreeValidationTestSupport.validateTree(ordinary.getRoot());
```

Production classes will not implement a test-validation interface.

## Production node architecture implications

### Map and set node specialization

The intended longer-term production direction is reasonable:

```text
structural node behavior
├── MapNode<K,V>  stores key and independent value
└── SetNode<K>    stores key; value() returns key
```

A validator based on `AbstractNode` remains compatible with this direction because it observes structure and metrics
rather than concrete storage classes.

### Leaf specialization and stable node identity

True compact leaf classes without `left` and `right` storage conflict with the current stable-node-identity rotation
model.

The current rotation design keeps node identities stable and redistributes content and links instead of replacing
subtree-root objects. Consequently:

- a leaf can become an internal node after insertion or rotation;
- an internal node can become a leaf after structural changes;
- a Java class without child storage cannot become an internal node without object replacement or external child
  storage.

A physical `MapLeafNode` or `SetLeafNode` that actually saves child fields therefore requires one of these architectural
changes:

1. permit node replacement during leaf-to-branch and branch-to-leaf transitions;
2. store child links outside the node object;
3. retain child fields in leaf subclasses, making the distinction semantic rather than memory-saving;
4. relax the stable-identity invariant.

Leaf specialization will be postponed until the stable-identity requirement is explicitly reviewed.

## RootSentinel assessment

`rootSentinel` is currently a full `Node` used as a sentinel and root anchor. It has null key/value state, points its
parent to itself, stores the real root as a child, participates as a rotation parent, and can receive repair operations.

This design simplifies current algorithms because every real node, including the root, has a node-shaped parent.
However, it also:

- introduces a non-entry object into the entry/node hierarchy;
- requires `TestRootSentinel` and `StressRootSentinel` subclasses;
- duplicates test instrumentation between normal nodes and the sentinel;
- complicates future `MapNode` and `SetNode` specialization;
- makes validation and traversal code account for a fake node.

Removing `rootSentinel` is not part of the current production/test separation. It is a core concurrency and
root-publication refactoring.

The preferred long-term replacement is a dedicated non-entry root holder:

```java
final class RootAnchor<K extends Comparable<K>, V> {
    volatile Node<K, V> root;
    // Root publication, locking, and version state as required.
}
```

In that model:

```text
AbstractTree
└── RootAnchor
    └── root: Node | null

Node
├── parent: Node | null
├── left: Node | null
└── right: Node | null
```

A real root would have `parent == null`. Root insertion and root rotations would update `RootAnchor.root` atomically
under a dedicated lock/version protocol.

This change must be handled on a separate architecture branch because it affects:

- empty-tree insertion;
- root publication;
- root rotations;
- repair termination;
- parent-link invariants;
- `isOverRoot()` semantics;
- lock acquisition and optimistic version validation;
- test fixture construction.

## Test instrumentation implications

The current subclass-based instrumentation remains acceptable for the present separation branch:

- `TestNode` observes production node operations;
- `TestRootSentinel` handles the current sentinel-specific paths;
- `StressNode` extends `TestNode` for deliberate stress behavior;
- production trees remain free of active test hooks and test state.

A per-tree instrumentation collaborator could reduce override duplication, but it would add instrumentation references
and calls to production hot paths. That would conflict with the current goal of removing test and analysis concerns from
production. It is therefore not selected.

## Consequences

### Positive

- Validation is centralized in one implementation.
- Production node classes no longer contain test-only validation behavior.
- Validation remains compatible with future `MapNode` and `SetNode` variants.
- Test design does not further entrench `rootSentinel`.
- `StressNode` and future specialized test nodes require no validation overrides.
- The validator can also check ordinary production trees used in isolation tests.

### Negative

- Ordinary production maps in tests require an explicit static validator call unless wrapped by test support.
- The current `TestNode`/`TestRootSentinel` override duplication remains until `rootSentinel` is redesigned.
- Internal node structure must remain visible enough for the test module to inspect it during this coarse separation
  phase.

### Risks

- Moving validation without preserving all existing checks could reduce diagnostic coverage.
- Concurrent validation without a stable snapshot can observe transient states; tests must validate only after worker
  completion or under suitable synchronization.
- A later node hierarchy refactor could accidentally bypass test node factories; construction tests must continue to
  assert the actual node family.

## Implementation plan

### Current branch

1. Create `AvlTreeValidationTestSupport` under `src/test`.
2. Move the strict `AbstractTree.validateTree()/validateNode(...)` logic into the centralized validator.
3. Move any still-required `AbstractNode.validateNode(..., skipBalance)` analysis behavior into the same test support,
   keeping the two validation modes clearly named.
4. Add an optional test-only convenience interface for `TestMap`, `TestSet`, and `StressMap`.
5. Replace validation calls on ordinary production maps with explicit calls to `AvlTreeValidationTestSupport`.
6. Remove validation methods from `AvlTree` production code.
7. Run focused hook, stress, interleaving, concurrency, and full Maven test suites.

### Separate future architecture branch

1. Specify whether stable node identity remains a hard production invariant.
2. Replace `rootSentinel` with a non-entry `RootAnchor` if the concurrency design permits it.
3. Introduce the intended `MapNode` and `SetNode` production representation.
4. Decide whether physical leaf specialization is compatible with identity and memory goals.
5. Rebuild test construction and instrumentation around the revised production hierarchy.

## Rejected alternatives

### Put validation in `TestNode`

Rejected because validation would be duplicated or unavailable for `TestRootSentinel`, ordinary production nodes, future
set nodes, and other node families.

### Add a shared `BaseTestNode`

Rejected because Java single inheritance prevents it from cleanly serving both `TestNode` and `TestRootSentinel`, and
because it would shape production inheritance around test concerns.

### Keep validation in production for convenience

Rejected for the current separation goal because all known validation consumers are tests and the validator is not part
of normal collection behavior.

### Add a production instrumentation collaborator

Rejected for now because it would reintroduce test-oriented calls and state into production hot paths.

### Implement compact leaf subclasses immediately

Rejected until stable identity and leaf-to-branch transition semantics are decided.

## Decision summary

Validation will be centralized in test sources as a structural algorithm over `AbstractNode`, optionally exposed through
test-only tree convenience interfaces. Validation will not be placed in a common test-node superclass. `rootSentinel`
will remain temporarily but is recorded as a candidate for replacement by a dedicated `RootAnchor` in a separate
architecture refactoring. Future `MapNode`/`SetNode` specialization remains compatible with this decision; physical leaf
specialization depends on a separate decision about stable node identity.
