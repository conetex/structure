# Production unbalance removal

## Purpose

Delete deliberate tree-damaging logic from `AvlTree2mfr2.Node` after the stress test has moved to
`RotationStressTreeSupport.StressNode`.

## Prerequisite

Apply and verify `stress-node-introduction.patch` first. This patch is based on the Patch A result.

## Removes from production

- `LocalRebalanceStatus`
- `unbalanceRepairWithWriteLocks(...)`
- both `unbalanceAtLocked(...)` overloads
- `unbalanceLeftHeavyLocked(...)`
- `unbalanceRightHeavyLocked(...)`

Production rebalance and rotation implementations remain unchanged.

## Apply

```powershell
git apply --check C:\Users\cb3fias\Downloads\production-unbalance-removal.patch
git apply C:\Users\cb3fias\Downloads\production-unbalance-removal.patch
```

## Verify

```powershell
mvn clean '-Dtest=AvlTreeConcurrencyInsertWithRotationStressTest' test
mvn '-Dtest=AvlTreeTestNodeConstructionTest,AvlTreeRotationHookMigrationTest,AvlTreeChildPublicationHookMigrationTest,AvlTreeLocalRebalanceHookMigrationTest,AvlTreeRepairContinuationHookMigrationTest,AvlTreeConcurrentInsertRotationInterleavingTest' test
mvn '-Dtest=AvlTreeConcurrencyInsertTest' test
git grep -n 'unbalanceRepairWithWriteLocks\|unbalanceAtLocked\|unbalanceLeftHeavyLocked\|unbalanceRightHeavyLocked' -- src/main
```

The final `git grep` should return no matches.

## Rollback before commit

```powershell
git apply -R C:\Users\cb3fias\Downloads\production-unbalance-removal.patch
git apply -R C:\Users\cb3fias\Downloads\stress-node-introduction.patch
```

Do not use `git reset --hard` while `../../../../../.gitignore` has an unrelated local modification.

## Preparation validation

Sequential `git apply --check` and whitespace checks passed. A full Maven build was not run in the isolated preparation
environment.
