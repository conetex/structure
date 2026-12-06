# Applying the 016 starter package

This is a full source/documentation snapshot for the new work branch
`feature/016-delete-any-node`, based on merge 015 plus the `AvlTree.java` supplied for merge
016 and the initial planning/test artifacts.

1. Check out your local branch `feature/016-delete-any-node`.
2. Unzip this archive into a temporary directory.
3. Review `doc/branches/016-delete-any-node/FOLLOWUP.md` and `DESIGN-REVIEW.md`.
4. Copy the archive's `src/` and `doc/` trees into your repository, preserving directory
   structure. The archive's `AGENTS.md`, `CONTRIBUTING.md`, and `pom.xml` are included as
   reference snapshots; do not overwrite local changes to those files unless you intend to.
5. The test contract currently references the proposed `AbstractTree.delete(K)` API, which
   has not yet been implemented. Do not expect the project to compile until the production
   implementation step adds that method.
6. The two-child replacement is the inclusive minimum of `target.right` (in-order successor).
   The plan additionally requires a deterministic stale-insert test for the changed lower
   key-range boundary on the successor's former left spine.
7. No JUnit tests have been executed as part of this starter package.

The archive does not contain `.git/` or build output.
