# Pass 4 — P2 sweep (Flixvora 13.3, code 82)

P1 is closed (see `10-pass3-findings.md`). This pass takes the P2 band: the items pass 2
listed as P2 are re-checked in code, and the paths they touch are read again for the bugs
that survived.

Legend — **P0** dead feature, **P1** unreliable/silently ignored, **P2** wrong behaviour,
**P3** cosmetic.

## Re-check of the pass-2 P2 claims

| ID | Claim | Verified in code |
|---|---|---|
| N-01 | one profile rule | Yes — only `core/ProfileVisibility` decides; remaining `ProfileType.KIDS` hits are copy/route logic, not filtering |
| N-06 | LRU + disk cache | Yes — `LruResponseCache` + `DiskResponseCache` own both tiers, no raw map left |
| N-07 | stale search dropped | Yes — result is compared against the live query before publishing |
| N-08 | fan-out pool closed | Yes — `try/finally` around the join in `/search` |
| N-10 | toast after write | Yes — result decides the toast |
| N-11 | download qualities on demand | Yes |
| N-12 | `DownloadMath` | Yes — size + chunk bar derive from it |
| N-15 | error classification | Yes — `UpstreamErrorPolicy` on both home paths |

## New P2 findings

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| N-21 | P2 | Widget posters are decoded at full size and cached in an unbounded map, and the row builder fetches them over the network on the binder thread. Twelve 1080p posters is tens of MB of bitmaps that are never evicted, and a cold widget waits on twelve HTTP calls. | `widget/ContinueWatchingWidget.kt` `WidgetPosters.load`, `ContinueWatchingWidgetService.getViewAt` | Downsample on decode to row size (`core/ImageSizing`), bound the cache to 24 entries (LRU), prefetch in `onDataSetChanged` with a budget, and let `getViewAt` read the cache only |
| N-22 | P2 | "Load more" dies for the rest of the session: if a page request is in flight when the query changes, the stale branch returns early without clearing `searchLoadingMore`, and the guard then blocks every later page. `updateSearchQuery` does not clear the flag either. | `FlixvoraViewModel.loadMoreSearch`, `updateSearchQuery` | Every page response clears the flag; the merge decision moved to `core/SearchPaging` so "has more" is a tested rule |
| N-23 | P2 | Only page 1 records restricted ids (`rememberRestricted`). A restricted title that first appears on page 2 is never remembered, so it comes back through id-only surfaces (history, downloads, widget). | `FlixvoraViewModel.loadMoreSearch` | Remember the ids of every page, before the profile filter drops them |
| N-24 | P2 | `liveCatalog` is appended to on every search page and deep link with no cap, and each append rebuilds the list through `distinctBy`. A long session does O(n²) work and keeps every title it ever saw. | `FlixvoraViewModel` — four `liveCatalog = (current.liveCatalog + …).distinctBy` sites | One `core/CatalogPool.merge` with a 600-title cap, used by all four sites |
| N-25 | P2 | Deep links check the feed flags but not the remembered restricted ids, so a link to a title whose flag the feed no longer sets opens for a Kids profile. | `FlixvoraViewModel.openDeepLinkedTitle` | Same two gates as `openDetail` |
| N-26 | P2 | "Download on Wi-Fi only" parked the task as `PAUSED` with "Waiting for Wi-Fi" and stopped the pump, but nothing watched the network: turning Wi-Fi back on left the download stuck until the user found it and tapped resume. The copy promised an automatic resume that never happened. | `DownloadService.runPump`, `onCreate` | A default network callback resumes parked tasks as soon as an unmetered network is available; the marker string is one constant; the callback is unregistered on destroy |
| N-27 | P2 | Tapping the same widget row twice did nothing the second time: `onNewIntent` set the same id into a `mutableStateOf`, Compose saw no change and `LaunchedEffect(id)` never re-ran. | `MainActivity.onNewIntent`, `FlixvoraApp` deep-link effects | Every intent bumps `deepLinkSeq`, and both effects key on it |

### N-26 detail

The park had to survive three things to be worth anything: the service stopping (a parked task is
not QUEUED or RUNNING, so the idle check used to shut the service down and take the network
callback with it), the process dying (the marker was not persisted, so a restored task looked
like a user pause), and the notification (it said "Preparing downloads…" while nothing moved).
All three are handled: the idle check treats a parked task as work in progress, `error` is
persisted and restored, and the notification reads "Waiting for Wi-Fi · <title>".

## Test coverage added

| Test | Covers |
|---|---|
| `core/ImageSizingTest` | N-21: power-of-two sample size, never below 1, huge sources |
| `core/SearchPagingTest` | N-22: stale detection, merge dedupe, "has more" false when a page adds nothing |
| `core/CatalogPoolTest` | N-24: order kept, dedupe prefers the newer copy, cap keeps the newest |

N-23 and N-25 are single-call-site guards; they are covered by the existing
`ProfileVisibilityTest` rule plus the read-time `safe*` tests, and by code review here.
