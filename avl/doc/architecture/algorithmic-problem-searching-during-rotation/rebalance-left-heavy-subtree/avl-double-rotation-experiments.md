# Double rotations: baseline and search experiments

Two source-derived baselines and six illustrative search schedules. Keep these nine Markdown files together so the relative frame links resolve. The baselines preserve the Java lock and write order. The searches intentionally replace the real optimistic traversal with the earlier wait-only rule.

A **wait node** must both receive `lockedMarkStructureOn()` and change its `.parent`. The attachment parent is marked but does not move. The two transfer roots move but are never marked. Neither qualifies. In each case, one search thread per original strict descendant starts at the chosen wait node.

- [Right-left baseline](avl-double-right-left-rotation.md)

| Rotation   | Wait node                                     | Success      | False negatives            |
|------------|-----------------------------------------------|--------------|----------------------------|
| right-left | [20](avl-double-right-left-search-wait-20.md) | `S10`, `S30` | `S35`, `S40`, `S50`, `S55` |
| right-left | [50](avl-double-right-left-search-wait-50.md) | `S40`, `S55` | `S30`, `S35`               |
| right-left | [35](avl-double-right-left-search-wait-35.md) | `S30`, `S40` | None                       |

The promoted pivot retains all its original descendants in these examples. A demoted node can lose descendants from its subtree. Waiting for its mark to clear does not make those keys reachable from it again. These are false negatives in the simplified search model, not a reproduction of an implementation defect.
