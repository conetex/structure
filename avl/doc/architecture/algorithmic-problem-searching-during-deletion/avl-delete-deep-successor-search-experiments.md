# Searching during a deep-successor transplant

These eight experiments overlay search threads on
the [long-spine delete baseline](avl-delete-deep-successor-long-spine-baseline.md). `D` follows that baseline unchanged.
No mirrored predecessor case is needed.

**Search model:** an `S<key>` thread holds its current node object, waits only while that node is red, and then compares
its key and follows the current child link. Blue is readable. No restart, edge or liveness validation, `removedLeft`
traversal, generation check, or recovery. `⏳` means waiting, `✓` means key equality, `✗` means a null child. A terminal
note stays at the last inspected node. Repair does not run in the experiment. This is not a trace of
`optimisticSearch()`.

There is one case for each marked node, not just nodes whose parent changes. Delete can change a search outcome by
detaching a node (`50`), moving a live subtree (`55`), changing a child edge (`60`), or later marking an unchanged local
edge on the extraction spine (`80`, `70`, `65`). `100` is the live-entry control and `57` is the marked leaf control.
Unless stated otherwise, a case tests every original strict descendant shown below its wait node.

| Wait node and experiment                            | Live hits                                                                                                      | False negatives                                                                                                | Other outcome            |
|-----------------------------------------------------|----------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------|--------------------------|
| [100](avl-delete-deep-successor-search-wait-100.md) | `S10`, `S20`, `S30`, `S40`, `S45`, `S55`, `S57`, `S60`, `S62`, `S65`, `S67`, `S70`, `S75`, `S80`, `S85`, `S90` | None                                                                                                           | Correct miss for `S50`   |
| [50](avl-delete-deep-successor-search-wait-50.md)   | None                                                                                                           | `S10`, `S20`, `S30`, `S40`, `S45`, `S55`, `S57`, `S60`, `S62`, `S65`, `S67`, `S70`, `S75`, `S80`, `S85`, `S90` | Detached match for `S50` |
| [55](avl-delete-deep-successor-search-wait-55.md)   | `S55`, `S57`                                                                                                   | None                                                                                                           | None                     |
| [57](avl-delete-deep-successor-search-wait-57.md)   | `S57`                                                                                                          | None                                                                                                           | None                     |
| [60](avl-delete-deep-successor-search-wait-60.md)   | `S57`, `S62`                                                                                                   | `S55`                                                                                                          | None                     |
| [80](avl-delete-deep-successor-search-wait-80.md)   | `S57`, `S60`, `S62`, `S65`, `S67`, `S70`, `S75`, `S85`, `S90`                                                  | `S55`                                                                                                          | None                     |
| [70](avl-delete-deep-successor-search-wait-70.md)   | `S57`, `S60`, `S62`, `S65`, `S67`, `S75`                                                                       | `S55`                                                                                                          | None                     |
| [65](avl-delete-deep-successor-search-wait-65.md)   | `S57`, `S60`, `S62`, `S67`                                                                                     | `S55`                                                                                                          | None                     |

## What the schedules distinguish

- **Live entry at `100`:** `100` unmarks at [frame 26](avl-delete-deep-successor-long-spine-baseline.md#frame-26). A
  search then takes `100.left` to `55`, waits
  until [frame 27](avl-delete-deep-successor-long-spine-baseline.md#frame-27) if scheduled early, and can hit every
  surviving target. `S50` correctly misses.
- **Old target at `50`:** from [frame 25](avl-delete-deep-successor-long-spine-baseline.md#frame-25), the old object is
  readable but has no children. Every surviving target misses there. A naive `S50` match is a detached match. It is not
  evidence by itself of an invalid result for an overlapping real operation.
- **Successor at `55` versus the old spine:** from `55`, `S55` can match the live successor. From `80`, `70`, `65`, or
  `60`, `S55` eventually reaches `57.left == null`. The key `55` still exists above that subtree; waiting alone does not
  redirect the search. The direct successor child `57` stays reachable and can finish its own search
  after [frame 16](avl-delete-deep-successor-long-spine-baseline.md#frame-16), before publication
  at [frame 18](avl-delete-deep-successor-long-spine-baseline.md#frame-18).
- **Timing of the descent:** the tables show the earliest progress between baseline events. A slower `S57` in the `80`
  case may reach `70` while red at [frame 21](avl-delete-deep-successor-long-spine-baseline.md#frame-21), then `65`
  while red at [frame 23](avl-delete-deep-successor-long-spine-baseline.md#frame-23), then `60`
  before [frame 28](avl-delete-deep-successor-long-spine-baseline.md#frame-28). Taking those additional waits does not
  turn a miss into a hit or vice versa. Likewise a search arriving at a spine node before its delayed mark can pass it
  while blue. The result matrix is for the stated starting references and fixed delete schedule, not every possible
  lookup start, key, or repair interleaving.

Keep this index, the eight experiment files, and the baseline in the same directory. `D` notes and tree layouts are
preserved from the baseline. A note under a deepest leaf requires a final annotation row. The diagrams show the onset of
the wait and each changed search status or location under the chosen schedule; follow the relative links for intervening
`D`-only frames.
