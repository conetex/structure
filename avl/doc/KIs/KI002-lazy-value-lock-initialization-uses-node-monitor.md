# KI002: lazy value-lock initialization uses the node monitor


**Status:** Accepted design debt.

The first `insertOrUpdate` initializes `nodeValueLock` inside `synchronized (this)`. The node monitor otherwise belongs to repair admission and structure-ownership coordination, so this is a short exception to strict value/structure separation.

The monitor is held only while publishing one stable lock identity; the user callback executes later under `nodeValueLock`. Create and `insertOrReplace` do not initialize it. Risk is limited to brief first-update contention with repair admission.

**Deferred alternative:** striped value locks remove per-node lock allocation but add hashing, false contention, and infrastructure. Reconsider only if atomic-update locking becomes a measured bottleneck.
