# Pass 2 findings — Flixvora 13.3 (code 82)

Second audit pass, run against the current tree after the 13.3 fix log. Each item was
found by reading the source and then reproduced as a failing behaviour in the code path
named under **Evidence**. Nothing here is speculative: every entry names the exact
function that behaves wrongly.

Legend — **P0** dead feature / nothing plays, **P1** unreliable or silently ignored,
**P2** wrong behaviour, **P3** cosmetic.

## Findings and status

| ID | Sev | Finding | Evidence | Fix | Status |
|---|---|---|---|---|---|
| N-01 | P2 | The profile rule existed in three places (`safeCatalog`, `visibleForProfile`, shorts) and they disagreed: `safeCatalog` checked `ageRating` for KIDS, `visibleForProfile` did not, so a rail could show a title the grid hid. | `FlixvoraViewModel.kt` `safeCatalog`, `visibleForProfile`, `loadShorts` | One rule in `core/ProfileVisibility`; all three call it | Fixed + tested |
| N-02 | P2 | The overlay (Settings, Shorts, History, Rank…) was `remember`-ed, so rotating the phone dropped the user back on Home. | `FlixvoraApp.kt` `var overlay by remember` | `rememberSaveable` | Fixed |
| N-03 | **P1** | Casting only connected the device. Nothing called `RemoteMediaClient.load()`, so the TV stayed on the idle screen while the phone kept playing. | `ui/components/CastRouteButton.kt` (connect only) | New `cast/CastController` pushes the current stream on session start, and on every title change while connected | Fixed |
| N-04 | **P1** | Profile filtering covered the catalogue and rails only. Watchlist, history, downloads, shorts and deep links still exposed restricted titles to a Kids profile, and the "restricted" ids were only known while the feed was loaded. | `FlixvoraViewModel.kt` `observeWatchlist`, `observeHistory`, `observeDownloads`, `openDeepLinkedTitle` | Restricted ids persisted (`restrictedTitleIds`), `isVisibleId()` applied to all row lists, `openDetail` and deep links guarded | Fixed |
| N-05 | **P1** | The on-device proxy was created in `MainActivity.onCreate` and stopped in `onDestroy`: every rotation killed the server, dropped in-flight catalogue calls and rotated the LAN token. | `MainActivity.kt`, `FlixvoraApplication.kt` | Server owned by `FlixvoraApplication` via `core/ServerLifecycle` | Fixed + tested |
| N-06 | P2 | Proxy cache was an unbounded map plus a SharedPreferences file that was never pruned; every write re-serialised the whole file and expired bodies stayed for the life of the install. | `LocalMovieBoxServer.kt` `responseCache`, `diskCachePrefs` | `core/LruResponseCache` (200 entries / 8 MB / 5 min) + `core/DiskResponseCache` (60 entries, pruned on start) | Fixed + tested |
| N-07 | P2 | A cancelled search could still publish its results: the in-flight call finished after the query changed and overwrote the newer list. | `FlixvoraViewModel.kt` `updateSearchQuery` | Result is dropped unless it still matches the current query | Fixed |
| N-08 | P2 | The search fan-out created a 4-thread pool per request and only shut it down on the happy path, leaking four threads per failed search. | `LocalMovieBoxServer.kt` `/search` route | `try/finally` around the join | Fixed |
| N-09 | P3 | The server logged `Server started on 127.0.0.1:$port` while binding `0.0.0.0` (LAN reachable), and a failed bind left `isRunning = true` so no retry ever happened. | `LocalMovieBoxServer.kt` `start()` | Honest log line, 5 bind attempts, `isRunning = false` on failure | Fixed |
| N-10 | P2 | "Saved to Watchlist" toasted before the write, so a failed insert looked like success and the heart flipped back on the next collection. | `FlixvoraViewModel.kt` `toggleWatchlist` | Toast follows the write result | Fixed |
| N-11 | P2 | Opening any detail fired a play-info request to fill the download sheet, even for users who never download. | `FlixvoraViewModel.kt` `openDetail` | `loadDownloadQualities()` runs only when the sheet opens | Fixed |
| N-12 | P2 | Download rows faked six chunks and a size from `totalBytes` alone, so HLS downloads (unknown total) showed `1 MB` and a chunk bar that never moved. | `FlixvoraViewModel.kt` `mapDownload` | `core/DownloadMath` + the service's own percentage for HLS | Fixed + tested |
| N-13 | P3 | The accent chips sat in a plain `Row`, so the last accents were clipped on narrow screens. | `FlixSettingsScreen.kt` appearance section | `FlowRow` (wraps) | Fixed |
| N-14 | **P1** | The language picker offered Arabic, Spanish, French and Portuguese but only `values-hi` ships, so those choices silently rendered English. Hindi was also missing three widget strings. | `FlixSettingsScreen.kt` `SUPPORTED_LANGUAGES`, `res/values-hi/strings.xml` | Picker lists only shipped locales; missing Hindi strings added | Fixed |
| N-15 | P2 | Every rail request swallowed its exception, so an empty home always said "check your connection" — even when the cause was a 403, a timeout or a profile filter that removed everything. | `FlixvoraViewModel.kt` `loadHome` | `core/UpstreamErrorPolicy` classifies the collected failures | Fixed + tested |
| N-16 | P3 | `FileProvider` declared no `files-path`, so anything stored under `filesDir` (downloads) could not be shared. | `res/xml/file_paths.xml` | `<files-path>` added | Fixed |

## Test coverage added in this pass

| Test | Covers |
|---|---|
| `core/ProfileVisibilityTest` | N-01, N-04 (grid, rail, history, watchlist, downloads, blank ids) |
| `core/LruResponseCacheTest` | N-06 memory tier |
| `core/DiskResponseCacheTest` | N-06 disk tier: TTL, pruning on start, malformed rows, size cap, overwrite |
| `core/DownloadMathTest` | N-12 |
| `core/PinPolicyTest` | salted PBKDF2, legacy hash upgrade, attempt limiter |
| `core/UpstreamErrorPolicyTest` | N-15 classification |
| `core/ServerLifecycleTest` | N-05 single instance |
| `core/CastMediaPolicyTest` | N-03 content type + load guard |

Full suite: **95 tests, 0 failures** (`./gradlew testDebugUnitTest`).
