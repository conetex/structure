# Branch 018: Naming and Semantics - FOLLOWUP

## Purpose

Establish an explicit, source-grounded inventory of names and semantics used in the concurrent AVL implementation and
its documentation. Resolve ambiguity through review, not through spontaneous renaming or invented synonyms. Preserve
implementation behavior, established terminology, and historical documentation unless an explicit change is approved.

This file is the living plan and session handoff for `avl/doc/branches/018-naming-and-semantics/`. It is not the
immutable merge `HANDOFF.md` required at merge time.

## Session handoff - 2026-12-14

### Why this branch exists

While preparing a Mermaid Graph and Thread storyboard for a left rotation in `AvlTree.java`, the assistant introduced
the thread name `R` (Rotation), although the visualization conventions use default thread identities `S` (Search), `C`
(Create/Insert), and `D` (Delete). It then incorrectly treated `N` (Node) as a thread identity, and used the phrase
"stable ownership" in place of the established state terminology. This was misleading, especially for concurrency
semantics. The user requires strict preservation of existing terminology and explicit handling of ambiguity instead of
stylistic improvisation.

### Decisions and working rules

1. Do not silently invent, substitute, normalize, or reinterpret technical terms, names, invariants, or synchronization
   states.
2. Code establishes actual runtime behavior; documentation records intended conventions; tests provide execution
   evidence. Disagreements must be surfaced, not concealed.
3. `N` denotes a node, never a thread. Diagram default thread identities are `S`, `C`, and `D`. A thread retains its
   initiating-operation identity through traversal, repair, rotation, and release.
4. For node colors, blue denotes structural ownership without an active structural mark (even `structureVersion`), red
   denotes ownership with an active structural mark (odd `structureVersion`). Java monitor ownership alone is not
   sufficient to assign either color.
5. Do not declare a canonical name simply because a name appears in code, documentation, or an assistant explanation.
   Collect names, meanings, conflicts, and open TODOs first; review before standardizing.
6. Continue using inline Mermaid code blocks for iterations. Downloadable final artifacts are appropriate after review.

### Work performed

- Inspected the provided `AvlTree.java` snapshot and `../../graph-and-thread-legend.md`, plus repository-root
  `CONTRIBUTING.md`.
- Identified the key protocol fields and operations: `writeOwnerThread`, `structureVersion`,
  `waitForWriteLock(false/true)`, `lockStructureStable()`, `tLockStructureWrite()`, `lockedMarkStructureOn()`,
  `lockedMarkStructureOff()`, and `unlockStructure()`.
- Drafted `avl/doc/naming-and-semantics.md` as a **three-column working inventory**: designation (s), meaning (s),
  notes/TODOs. It intentionally does not declare all entries canonical.
- Added links in `CONTRIBUTING.md` to `avl/doc/naming-and-semantics.md` and `../../graph-and-thread-legend.md`.
- Produced `naming-and-semantics-foundation.patch`. Patch application and `git diff --check` passed in a local fixture
  based on the supplied `CONTRIBUTING.md` file; application to the user's actual branch has **not** been confirmed.
- Earlier, revised the Mermaid Graph and Thread v5 skill to reserve `N` for nodes and make `S/C/D` thread defaults
  explicit. That skill package is a separate artifact; do not assume it was installed in the user's environment.
- Created a preliminary four-frame left-rotation storyboard, but it is **not** an exact step-by-step execution trace and
  should not be treated as final.

### Files and links

- Repository: `conetex/structure`, AVL module: `avl/`.
- Branch documentation folder: `avl/doc/branches/018-naming-and-semantics/`.
- Project-wide contribution rules: `CONTRIBUTING.md`.
- Proposed inventory: `avl/doc/naming-and-semantics.md`.
- Visualization conventions: `../../graph-and-thread-legend.md`.
- Patch produced this session: `naming-and-semantics-foundation.patch` (downloaded separately, not automatically
  committed).

### Next session: priority steps

1. Check the actual branch checkout and whether `naming-and-semantics-foundation.patch` was applied; do not assume it
   was.
2. Inspect the full current AVL source, supporting classes, architecture/locking/repair/deletion documentation, and
   relevant tests. The initial inventory only reflects a subset of available files.
3. Expand the three-column inventory with every relevant name, observed meaning, competing usage, and source reference.
   Separate verified behavior, documented intent, assumptions, and unresolved conflicts.
4. Review terminology with the project owner. Propose canonical terms only after ambiguities have been explicitly
   resolved; do not perform code renames or semantic changes without approval.
5. Reconcile the Graph and Thread legend and skill with approved terminology. Keep visualization conventions distinct
   from protocol correctness.
6. Only after the naming groundwork is sufficiently reviewed, return to the left-rotation storyboard and trace
   individual lock acquisitions, marking transitions, pointer writes, metadata updates, unmarking, and releases from the
   actual source. Preserve the initiating thread identity.
7. Maintain this `FOLLOWUP.md` as the living session handoff. Prepare `HANDOFF.md` separately when the branch is ready
   to merge, following `CONTRIBUTING.md`'s log-entry rules. When all follow-up work is completed, rename `FOLLOWUP.md`
   to `DONE.md` and update references.

### Known limitations and risks

- The initial terminology inventory is **not exhaustive** and is **not an approved semantic specification**.
- The source snapshots and OneDrive-rendered content may differ from the current local checkout; inspect the actual
  files before generating code-content patches.
- No test run or code-level verification of the entire AVL implementation is claimed here.
- A diagram can pass Mermaid layout validation while still depicting incorrect concurrency behavior; verify event
  ordering separately.
- The `018-naming-and-semantics` folder was reported empty when inspected during this session. This handoff is created
  as a local downloadable file for the user to place there, not uploaded into SharePoint.

## Current status

**Open.** First inventory patch drafted; broader source review, terminology decisions, integration into the branch, and
exact rotation storyboard remain outstanding.

**Pending: package `mermaid-graph-and-thread-v6` from a copy of v5.** The approved default is `flowchart TD`:
undirected, unlabeled child edges, red (`#b91c1c`) for `.left` and green (`#15803d`) for `.right`, using `linkStyle`
indices from the final edge order. Keep lock-state outlines, thread identities, grouped annotations, and neutral dotted
associations. Update `SKILL.md`, the default example, validation guidance, and package metadata together; treat the old
`block-beta` scripts as legacy and do not promise grid placement for flowcharts. Test both child colors and a dotted
association in one frame, then package the full bundle as `skill.zip`. No v6 package exists yet.

so todo: create `mermaid-graph-and-thread-v6`.** The approved rendering convention is settled, but v5 was not changed
and no v6 package was produced. When file tooling is available, inspect the actual v5 bundle and update a copy. Make
`flowchart TD` with `linkStyle` the v6 default: draw live child edges as undirected `---`, with red strokes (`#b91c1c`)
for `parent.left` and green strokes (`#15803d`) for `parent.right`. Derive colors from the child fields, never from
screen position. Use no edge labels, colored dots, or arrowheads. Preserve node lock-state outlines, thread identities,
and one grouped annotation per node; keep thread associations dotted and neutral. Compute zero-based `linkStyle` indices
from the final edge declaration order, including thread associations. The undirected edge does not assert that the
child's `.parent` field agrees. Update the renderer instructions in `SKILL.md`, the default example, validation
guidance, package name, and UI metadata together. Keep the v5 `block-beta` scripts explicitly legacy-only if retained.
Do not promise exact grid placement or notes directly below nodes in flowchart output. Test a frame with both child
edges and a dotted thread association, report only the checks actually run, and deliver the full v6 bundle as
`skill.zip`. If manual edits are needed, give exact find-and-replace text from the inspected files, not guessed line
numbers.

- **v6 thread statuses:** Include `Success` and `No Success` in `mermaid-graph-and-thread-v6`. Use the default symbols
  defined in the [Graph and Thread legend](../../graph-and-thread-legend.md#3-thread-roles-and-statuses).****
