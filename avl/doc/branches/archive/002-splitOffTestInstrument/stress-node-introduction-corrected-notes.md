# Corrected stress-node introduction

Replaces the withdrawn Patch A. The support class now stays in the existing test-module package
`com.conetex.structure.avl.test`, avoiding a JPMS split package.

## Changes

- Adds `RotationStressTreeSupport` with `StressNode`, `StressRootSentinel`, and `StressMap`.
- `StressNode` extends the existing general-purpose `InstrumentedAvlTreeSupport.TestNode`.
- Migrates `AvlTreeConcurrencyInsertWithRotationStressTest` to `StressMap`.
- Adds a protected root-accepting `TestMap` constructor.
- Adds narrow protected static subclass bridges for lock ownership, lock/unlock, height recalculation, and real
  rotations.
- Leaves production `unbalance*` temporarily for a safe two-stage migration.

## Apply and verify

```powershell
git apply --check C:\Users\cb3fias\Downloads\stress-node-introduction-corrected.patch
git apply C:\Users\cb3fias\Downloads\stress-node-introduction-corrected.patch
git diff --check
mvn clean '-Dtest=AvlTreeConcurrencyInsertWithRotationStressTest' test
mvn '-Dtest=AvlTreeTestNodeConstructionTest,AvlTreeRotationHookMigrationTest,AvlTreeChildPublicationHookMigrationTest,AvlTreeLocalRebalanceHookMigrationTest,AvlTreeRepairContinuationHookMigrationTest,AvlTreeConcurrentInsertRotationInterleavingTest' test
```

Only after both test commands are green, apply corrected Patch B.
