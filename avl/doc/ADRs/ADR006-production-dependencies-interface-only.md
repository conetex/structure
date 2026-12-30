# ADR-006: Keep AVL production code independent of external concrete classes

- Status: Accepted
- Date: 2026-12-10
- Scope: Production sources in `avl/src/main/java/com/conetex/structure/avl/` and their production dependency graph
- Context: The AVL tree is used in instrumentation, where minimizing dependencies is a design requirement.

## Context

The concurrent AVL implementation is intended to be usable in instrumentation and other environments where additional
classes, libraries, initialization paths, and class-loading dependencies are undesirable. Even a dependency that is
convenient for application code can increase the risk and deployment cost of an instrumentation component.

## Decision

1. Production code in `com.conetex.structure.avl` must not depend on concrete classes declared outside
   `com.conetex.structure.avl` (the exact package, not its subpackages). External types used as dependencies must be
   interfaces.
2. This applies to imports **and** fully qualified type references, fields, parameters, return types, inheritance,
   object creation, static calls, method references, and other direct source-level uses. Omitting an `import` must not
   circumvent the rule.
3. Production code may declare and use its own concrete classes inside the AVL package. An external interface is
   permitted only when its use does not require instantiating or otherwise directly depending on an external concrete
   implementation.
4. Do not introduce third-party runtime dependencies into the AVL production implementation. Prefer standard JDK
   interfaces and locally implemented behavior.
5. Test, benchmark, and diagnostic sources are outside this restriction, provided their concrete dependencies do not
   leak into production code or its runtime dependency graph.
6. Java language features and unavoidable VM-provided fundamentals (for example `java.lang.Object`, `String`,
   `Throwable`, and exception types) are treated as intrinsic language/runtime facilities, not as permission to add
   arbitrary external concrete collaborators. Any other necessary exception must be explicitly recorded in a subsequent
   ADR amendment rather than silently introduced.

## Rationale

Instrumentation needs a small and predictable runtime footprint. Depending on external interfaces rather than concrete
implementations reduces class-loading coupling and keeps implementation choices inside the AVL package. The intent is
dependency minimization, not merely import-list aesthetics.

## Consequences

- Review new production references for concrete types outside the AVL package, including references written without
  imports.
- Prefer package-local implementations over external utility classes when the latter would violate the decision.
- Keep validation, logging, benchmarking, and test instrumentation out of the production dependency graph.
- Existing violations, if any, require a separate inventory and migration decision; this ADR does not claim the current
  code already complies.
- This decision is architectural guidance; a mechanical enforcement check may be added separately after assessing
  unavoidable JDK dependencies.

## Alternatives considered

- **Allow any JDK class:** Rejected because the requirement is to minimize dependencies even within the JDK surface.
- **Ban only non-JDK libraries:** Rejected as too weak for instrumentation usage.
- **Ban imports alone:** Rejected because fully qualified names and indirect concrete references would bypass the
  intent.
