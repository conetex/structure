# Double rotations: baseline and search experiments

Two source-derived baselines and six illustrative search schedules. Keep these nine Markdown files together so the relative frame links resolve. The baselines preserve the Java lock and write order. The searches intentionally replace the real optimistic traversal with the earlier wait-only rule.

A **wait node** must both receive `lockedMarkStructureOn()` and change its `.parent`. The attachment parent is marked but does not move. The two transfer roots move but are never marked. Neither qualifies. In each case, one search thread per original strict descendant starts at the chosen wait node.

- [Left-right baseline](avl-double-left-right-rotation.md)

| Rotation   | Wait node                                     | Success      | False negatives            |
|------------|-----------------------------------------------|--------------|----------------------------|
| left-right | [80](avl-double-left-right-search-wait-80.md) | `S70`, `S90` | `S45`, `S50`, `S60`, `S65` |
| left-right | [50](avl-double-left-right-search-wait-50.md) | `S45`, `S60` | `S65`, `S70`               |
| left-right | [65](avl-double-left-right-search-wait-65.md) | `S60`, `S70` | None                       |

The promoted pivot retains all its original descendants in these examples. A demoted node can lose descendants from its subtree. Waiting for its mark to clear does not make those keys reachable from it again. These are false negatives in the simplified search model, not a reproduction of an implementation defect.
