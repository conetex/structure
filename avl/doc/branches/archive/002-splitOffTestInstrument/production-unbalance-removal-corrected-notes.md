# Corrected production unbalance removal

Apply only after the corrected stress-node introduction patch is applied and verified.

## Removes from production

- `LocalRebalanceStatus`
- `unbalanceRepairWithWriteLocks(...)`
- both `unbalanceAtLocked(...)` overloads
- `unbalanceLeftHeavyLocked(...)`
- `unbalanceRightHeavyLocked(...)`

## Apply and verify

```powershell
git apply --check C:\Users\cb3fias\Downloads\production-unbalance-removal-corrected.patch
git apply C:\Users\cb3fias\Downloads\production-unbalance-removal-corrected.patch
git diff --check
mvn clean '-Dtest=AvlTreeConcurrencyInsertWithRotationStressTest' test
mvn '-Dtest=AvlTreeTestNodeConstructionTest,AvlTreeRotationHookMigrationTest,AvlTreeChildPublicationHookMigrationTest,AvlTreeLocalRebalanceHookMigrationTest,AvlTreeRepairContinuationHookMigrationTest,AvlTreeConcurrentInsertRotationInterleavingTest' test
mvn '-Dtest=AvlTreeConcurrencyInsertTest' test
git grep -n 'unbalanceRepairWithWriteLocks\|unbalanceAtLocked\|unbalanceLeftHeavyLocked\|unbalanceRightHeavyLocked' -- src/main
```

The final grep should return no matches. Patch B passed sequential applicability against Patch A in an isolated Git
checkout.
