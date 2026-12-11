# Agent prompt — Task 1.1: arbitrary-delete contract tests

You are working in merge branch `feature/016-delete-any-node` of the Java repository.

Before changing anything, read `../../../../../../AGENTS.md` and `CONTRIBUTING.md`. Project language is English.

## Scope

Add a new test class:
`src/test/java/com/conetex/structure/avl/test/AvlTreeDeleteAnyNodeContractTest.java`

The proposed API under test is:
`AvlTree.AbstractTree.delete(K keyToDelete)`, returning the detached
`AvlTree.Node<K,V>` or `null` when the key is absent.

The detached target retains its key, value, and stored height; `parent`, `left`, and `right`
are null. Do not change production code in this task.

Test at minimum:
1. absent key is a no-op and returns null;
2. deleting a leaf below the root;
3. deleting the root leaf;
4. deleting a target with only a left child;
5. deleting a target with only a right child;
6. deleting a root with one child;
7. target identity is returned and no surviving identity is replaced;
8. the live tree remains a valid BST/AVL tree after every operation.

Use `InstrumentedAvlTreeSupport.TestMap`, `TestNode`, and `AvlTreeValidator` where suitable.
Construct fixtures with reciprocal parent pointers. Keep tests deterministic and focused.

## Restrictions

- Do not modify `AvlTree.java` or other production sources.
- Do not implement two-child deletion in this task.
- Do not run JUnit tests; `../../../../../../AGENTS.md` requires the owner to approve test scope first.
- Do not run a full build unless requested.
- Report files changed, coverage, assumptions, and any issue with the proposed API.
