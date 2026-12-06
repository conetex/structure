# Rotation-completion hook migration

Apply on top of the committed construction scaffold AND its module-package fix.
The baseline is reconstructed from those two supplied patches; no OneDrive sync
was required. This package does not modify your repository or SharePoint itself.

## Apply from repository root

    git apply --check rotation-hook-migration.patch
    git apply rotation-hook-migration.patch
    mvn -Dtest=AvlTreeTestNodeConstructionTest,AvlTreeRotationHookMigrationTest,AvlTreeConcurrentInsertRotationInterleavingTest test
    mvn -Dtest=AvlTreeConcurrencyInsertTest test

Quote the entire -Dtest argument in PowerShell.

## Changes

Remove the rotation callback interface, field, setters, notifier and four call sites
from production. Production repair-ID activation now depends only on tracing.
TestNode and TestRootSentinel override the four rotation operations and invoke the
callback after successful super return, before caller-owned locks are released.
Original event argument ordering and node roles are copied exactly, including the
different rotatedDown roles for double rotations.
Both test receiver classes wrap rebalanceRepairWithWriteLocksImpl to allocate
positive per-repair IDs when a test hook is installed, restoring nested context in
finally. Test IDs are a separate namespace from production trace IDs; they are
not numerically correlated with trace events. No production test-ID accessor added.
The hook remains global/static in TEST support, matching existing test lifecycle.
As before, these tests should not run concurrently with conflicting hook setters.

Both hook-consuming test classes now use TestMap and TestNode throughout, so
manually assembled fixtures and newly inserted nodes are intercepted. This also
means AvlTreeConcurrencyInsertTest measures instrumented trees, not a production
performance baseline. No assertions were removed from the existing tests.
Other hooks, rotation counters and trace infrastructure remain for later work.

## Verification here

Modified production class and test support compiled with javac using temporary
AvlTree.Entry and visualizer dependency stubs. A standalone smoke run passed eight
callbacks across four rotation kinds and both insertion modes, checking positive
unique repair IDs, callback node state, stored heights, lock ownership, and absence
of callbacks from ordinary production trees. Lock inspection used reflection ONLY
in the temporary smoke runner, which is not shipped.
The added JUnit test compiled with a temporary Test annotation stub; it checks
state, IDs, rotation coverage and production isolation without reflection.
The two migrated existing test classes, full modular Maven build, deterministic
suite, stress tests and performance benchmarks have NOT been run here.

Only the patch and this README are shipped; no temporary stubs or runner included.
