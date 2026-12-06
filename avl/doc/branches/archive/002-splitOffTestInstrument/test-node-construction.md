# Test-node construction scaffold

Scope: construction and subclass access only. Existing hooks, counters, repair IDs,
locking and repair decisions remain unchanged. No existing tests were migrated.

## Apply from repository root

    git apply --check test-node-construction.patch
    git apply test-node-construction.patch
    mvn -Dtest=AvlTreeTestNodeConstructionTest test

Apply the patch OR copy the included source files, not both.
The patch is based on the supplied AvlTree2mfr2.java snapshot.

## Design

Node.create evaluates ValueFactory once and delegates construction to the parent's
protected createChildNode. Ordinary parents create ordinary nodes; test sentinels
and test nodes create TestNode instances. Publication stays at the original sites.
Node and RootSentinel constructors and four rotation methods become protected.
Map and Set are no longer final and accept an injected fresh empty sentinel through
protected constructors. No overridable method is called during tree construction.
Test support lives in src/test/java in the production package. Manually assembled
fixtures must explicitly use TestNode when migrated. No global factory switch.

## Verification here

Production and test-support javac compilation passed. Three construction test
bodies passed in BOTH optimistic and recursive insertion modes, including all four
rotation shapes. Minimal temporary dependency stubs were used for AvlTree.Entry,
AvlTreeVisualizer and JUnit assertions; the actual AVL algorithm was executed.
This is NOT a full Maven/JUnit project run. Existing interleaving/stress tests and
benchmarks remain to be run locally. No SharePoint write, repository edit, commit
or push was performed. Temporary stubs are not included in this archive.
