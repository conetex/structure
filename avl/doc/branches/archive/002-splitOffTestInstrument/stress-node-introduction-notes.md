# Stress-node introduction

## Purpose

Move the rotation-stress test onto a dedicated test-only AVL family before deleting production `unbalance*` code.

## Baseline

Prepared against the manually uploaded current `AvlTree2mfr2.java`, `InstrumentedAvlTreeSupport.java`, and
`AvlTreeConcurrencyInsertWithRotationStressTest.java`. Do not apply against a stale OneDrive checkout.

## Changes

- Adds `RotationStressTreeSupport` in the test source set, production package.
- Adds `StressNode extends InstrumentedAvlTreeSupport.TestNode`, plus specialized root and map.
- Copies deliberate imbalance orchestration into `StressNode`, reusing real production rotations.
- Migrates the stress test to `StressMap` and `StressNode`.
- Adds a protected root-accepting `TestMap` constructor.
- Changes only `Node.isLockWrite()` from private to package-private. Placement in the production package avoids broader
  public/protected exposure while the class still exists only in `../../../../src/test`.

## Apply

```powershell
git apply --check C:\Users\cb3fias\Downloads\stress-node-introduction.patch
git apply C:\Users\cb3fias\Downloads\stress-node-introduction.patch
```

## Verify before Patch B

```powershell
mvn clean '-Dtest=AvlTreeConcurrencyInsertWithRotationStressTest' test
mvn '-Dtest=AvlTreeTestNodeConstructionTest,AvlTreeRotationHookMigrationTest,AvlTreeChildPublicationHookMigrationTest,AvlTreeLocalRebalanceHookMigrationTest,AvlTreeRepairContinuationHookMigrationTest,AvlTreeConcurrentInsertRotationInterleavingTest' test
```

Production `unbalance*` remains temporarily so the migration can be verified before deletion.

## Preparation validation

Patch structure and sequential applicability were checked. A full Maven build was not run in the isolated preparation
environment.
