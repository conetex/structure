# Mermaid Graph and Thread: Visual Notation Legend (block-beta)

This legend replaces the older **flowchart/subgraph** notation. It describes the visual language of the current
`mermaid-graph-and-thread` skill, **not** the AVL locking algorithm or a proof of concurrency correctness.

## 1. Tree and layout

- Use Mermaid **`block-beta`** with an explicit `columns N` grid. Do not use `flowchart TD` or invisible `subgraph`
  containers.
- Each tree node is a **circular block** (`N50(("🔓_ 50"))`). Tree edges connect nodes directly: `N50 --- N30` and
  `N50 --- N80`.
- A parent appears above its children; the smaller-key child appears left and the larger-key child right. Undirected
  tree edges indicate parent/child relationships by position, not arrowheads.
- Empty grid cells use `space` or `space:n`; never introduce fake nodes to force alignment.
- The layout is **calculated**, not placed intuitively: starting width `W = 2^max(D,1)`, root column `W/2`, child offset
  `max(1, floor(W / 2^(d+2)))` at depth `d`. Double W on collisions, then remove only globally unused columns. Preserve
  a shared grid across storyboard frames.
- The canonical nine-node example uses four tree-depth rows and eight columns. A thread group is positioned in the next
  existing row where a free cell is available; a group below a deepest leaf necessarily adds a final row.

`N` denotes Node: `N50` identifies node `50`. Never use `N` as a thread name or lock-owner abbreviation.

## 2. Node states

| State                  | Label    | Outline        | Interpretation                                                                                                                                                                |
|------------------------|----------|----------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Free                   | `🔓_ 50` | Black `#333`   | No structural ownership or marking shown.                                                                                                                                     |
| Structure-stable       | `🔒D 50` | Blue `#2563eb` | The node is stable-locked; `D` holds the structure lock and `structureVersion` is even.                                                                                       |
| Structure-write-marked | `🔒D 50` | Red `#dc2626`  | The node is structurally write-marked; `D` holds the structure lock and `structureVersion` is odd. The outline, not the padlock, distinguishes this state from stable-locked. |
| Deleted / detached     | `🪦_ 50` | Gray `#888`    | Historical detached, unlocked node, **not** a live child in the tree.                                                                                                         |

Node labels follow `<lock-symbol><owner-or-_> <key>`: no space between symbol and owner, one space before key. Node
fills are transparent (`fill:none`). A red outline does not imply the stable lock has been released. The tombstone is a
visual state; if a historical link is shown, it must be explicitly distinguished from a live tree edge.

Do not use the free state to stand for an unknown or unobserved lock state. An off-tree node keeps its lock-state
outline while its lock is held; moving off the live child links does not make it a gray tombstone. Java monitor
ownership alone does not determine the outline. For implementation terminology,
see [structural locking and validation](naming-and-semantics.md#structural-locking-and-validation).

## 3. Thread roles and statuses

| Role                          | Symbol | Default Thread Name |
|-------------------------------|--------|---------------------|
| Find (just Searching, Lookup) | 🕵     | S                   |
| Insert (Create or Update )    | 👷     | C                   |
| Delete                        | 🧌     | D                   |

| Status                                 | Symbol | Meaning                                                                                                                                                 |
|----------------------------------------|--------|---------------------------------------------------------------------------------------------------------------------------------------------------------|
| Reading                                | 👓     | The thread is just reading atm. E.g. an optimistic search or traversal is in progress.                                                                  |
| Waiting                                | ⏳     | The thread is waiting or unable to proceed at this point.                                                                                               |
| Writing (creating, updating, deleting) | 🔨     | The thread is executing work at the indicated node.                                                                                                     |
| Success / positive outcome             | ✅     | The thread is successful. That doesn't necessarily mean there is no failure. A positive outcome may be unexpected. The meaning depends on the context.  |
| No Success / negative outcome          | ❌     | The thread is not successful. That doesn't necessarily mean there is a failure. A negative outcome may be expected. The meaning depends on the context. |

A thread's role does not imply that it holds a node lock. The node border and owner label represent lock/mark state
independently of the thread status. Thread names in annotations are actual actor identifiers; the group block ID is
**not** a thread name.

Example role and status combinations:

| Role   | Thread Name | Status  | Representation |
|--------|-------------|---------|----------------|
| Find   | S           | Reading | `🕵 S 👓`      |
| Insert | C           | Writing | `👷 C 🔨`      |
| Delete | D           | Writing | `🧌 D 🔨`      |

The initiating thread keeps its identity during repair and rotation.

## 4. One grouped annotation per accessed node

**Current convention:** All threads accessing the same node appear in **one** annotation block, e.g. `G80`, with **one
thread per line**:

```text
🕵 S 👓
🧌 D ⏳
👷 C 🔨
```

- Even a single thread uses one group block; never create separate layout blocks for R, D and I at the same node.
- The group belongs **exactly one tree-depth row below its target node and in the same grid column**. For example, a
  group associated with root 50 occupies the second grid row, in the gap between children 30 and 80.
- The association is the **dotted** edge `N80 -.- G80`. It means *annotation belongs to node 80*, **not** a wait, lock,
  search, or historical tree pointer.
- The group background is **transparent** (`fill:none`), with gray `#888` border. Do not use the former pale-yellow fill
  `#fff8dc`.
- Group declarations must be inside the calculated `block-beta` grid row. A dotted edge alone **does not position the
  box**. Never append a floating `G80[...]` block after the grid.
- If a target is at the deepest tree level, the additional row required for its note is intentional and should be
  identified in the caption.

**Retired syntax:** `T --x N50`, `T === N50` and `T --- N50` were used for separate thread-to-node edges in the old
flowchart mode. They are **not** the current representation of thread status. Use ⏳, 🔨 and 👓 inside the grouped note
instead.

## 5. Connection types

| Mermaid syntax | Meaning                                                                                                        |
|----------------|----------------------------------------------------------------------------------------------------------------|
| `N50 --- N30`  | Undirected live tree parent/child connection.                                                                  |
| `N50 -.- G50`  | Dotted association to the grouped thread note.                                                                 |
| `N50 -.- N30`  | Only if explicitly annotated as a *historical/non-live* relationship; do not mistake it for a live child edge. |

The old container edges `C50 --- C30` and `C50 -.- C30` are obsolete in block-beta mode.

## 6. Reading multi-frame storyboards

1. Read frames in order and track node topology, owner, blue/red/black/gray outlines, and each actor's position/status.
2. A structural lock acquisition, release, or version-mark transition changes **one node at a time** in the underlying
   execution. A storyboard may summarize intermediate steps only when the caption clearly says so.
3. Keep node identifiers and the shared calculated grid stable between frames. Avoid apparent movement caused merely by
   a change of thread status.
4. Show threads consistently, including waiting, recovery, retry and final outcomes; do not let a thread silently
   disappear.
5. Distinguish an **observed test trace**, a **source-inferred schedule**, and an **illustrative scenario**. Do not
   invent repair rotations or imply a proof from a diagram.
6. A stable-owned node with an even structure version can still be traversed optimistically; a write-marked odd-version
   node may force validation failure/retry. This is a protocol-dependent interpretation, not a universal property of all
   algorithms.

A source-derived baseline follows a specified source path. An illustrative scenario adds scheduling or other
assumptions; only an observed trace records an actual execution.

### Wait-only search experiments

These terms interpret
the [rotation](architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-long-spine-baseline.md)
and [deletion](architecture/algorithmic-problem-searching-during-deletion/avl-delete-deep-successor-search-experiments.md)
storyboards. The experiment-specific `✓` and `✗` symbols below refine the general outcome symbols in section 3;
interpret them according to the stated model.

| Designation(s)        | Meaning(s)                                                                                                                                                                                                    | Notes / TODOs                                                                                                                                         |
|-----------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------|
| Wait node             | Current node at which a search waits for a structural mark to clear in a storyboard.                                                                                                                          | Rotation cases selected marked nodes whose parent changes; deletion cases covered every marked node. Those are case-selection rules, not definitions. |
| Wait-only search      | Thought-experiment traversal that waits only on a red node, then resumes at that same object and follows its current child links.                                                                             | Omits restart, edge or liveness validation, generation checks, and recovery. Not the implementation of `optimisticSearch()`.                          |
| `S<key>`; `✓` / `✗` | Experiment notation: the name identifies the target key; terminal marks mean key equality or a selected null child, respectively.                                                                             | A symbol alone does not establish a live hit or a correct miss.                                                                                       |
| Live hit              | A modeled key match at a node in the live tree.                                                                                                                                                               | Not the same as matching a detached object by equality.                                                                                               |
| Correct miss          | A modeled miss for a key absent from the live tree at the relevant point in the experiment.                                                                                                                   | Example: `S50` resumes at live attachment parent `100` after deletion.                                                                                |
| False negative        | In the model, a miss for a key that is still live. [KI012](KIs/KI012-concurrent-delete-may-report-false-negative.md) separately records an observed delete reporting a miss for a key expected to be present. | Qualify model outcome versus observed symptom. The thought experiments do not establish the KI012 mechanism.                                          |
| Detached match        | In the model, equality at an object that is no longer reachable through live child links.                                                                                                                     | Not a live hit. By itself, it does not prove a linearizability violation for an overlapping real operation.                                           |

## 7. Generation and quality gate

Use the current skill's `scripts/block_tree.py` to calculate grid positions from the tree and per-node `threads` lists.
Before delivery run `scripts/validate_storyboard.py` on the **final Markdown**. Reject any diagram where:

- a row does not occupy exactly `columns` cells;
- a thread group is floating, colliding, or not directly below its node;
- an association edge is missing;
- a note uses a nontransparent fill.

The validator checks **structural layout**, not browser rendering or algorithm correctness. Visually inspect Mermaid
rendering when a renderer is available. The skill's regression test specifically checks the root-50 /
children-30-and-80 / D-and-T-group placement.

## 8. Minimal example specification

This is the input shape for the generator, not a hand-positioned Mermaid substitute:

```json
{
  "nodes": [
    {"id":"50", "left":"30", "right":"80", "threads":[
      {"name":"D", "symbol":"🧌", "status":"🔨"},
      {"name":"S", "symbol":"🕵", "status":"👓"}
    ]},
    {"id":"30"},
    {"id":"80", "state":"stable", "owner":"D"}
  ]
}
```

The generated group `G50` belongs in the **second grid row**, directly below `N50`, between `N30` and `N80`. It uses a
transparent background and a dotted association edge. No independent actor boxes or invisible containers are introduced.

---

**Review note:** This revision also corrects the original legend's ambiguous phrase *“structure-stable (
read-protected)”*: stable ownership is not a reader lock and does not, by itself, block optimistic reads. The legend
intentionally avoids claiming that a deleted node remains part of the live tree or that a dotted annotation edge has
synchronization semantics.
