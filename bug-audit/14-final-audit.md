# Final sweep — 2026-12-01 (13.3 / code 82)

Purpose: re-check every open item from `00-BUG-LIST.md` against the current tree before
claiming "all fixed", and record what is proven by code, by runtime, or still pending.

## Audit result for the 50 existing findings

| ID | Claim in fix log | Code re-check | Runtime |
|---|---|---|---|
| FLX-001 | failed source never repeated | `playNextStreamSource()` keeps `failedSourceIds`, no index-0 fallback | play tested, no repeat loop |
| FLX-002/003 | multi-subtitle + language preference | `PlayerSession.subtitleTracks`, `preferredSubtitle()`, overlay picks by pref | not tested (needs multi-language title) |
| FLX-004/034 | stream quality + data saver applied | `resolveStreams` target quality `= dataSaver ? 480p : defaultStreamQuality` | not tested |
| FLX-005 | AniFam duplicate sources | `distinct()` in `fetchAllAniFamEpisodes`/source map | detail+play tested |
| FLX-006/007 | sports: many candidates, error text | `resolveSportStreams()` collects all URLs, sets `lastPlayError` | **partial — see FLX-052** |
| FLX-008 | live TV mirrors | `getTvChannelStreams()` returns every mirror | **partial — see FLX-051** |
| FLX-009 | resume seek at any position | `if (resumeMs > 0 && near-end guard) seekTo(resumeMs)` | not tested |
| FLX-010 | next-episode outside home | `playerTitle` in state | code ok |
| FLX-011 | channel URLs persisted | `channelStreamUrls` + `persistChannelStream` (`tvStreamUrls` pref) | code ok |
| FLX-012 | progress write throttled | 15 s loop + `lastSavedProgress` delta check | code ok |
| FLX-013 | audio-first music | `MusicClassifier`, `audioOnly`, queue | code ok |
| FLX-014 | EPG honest now/next | provider publishes no schedule; UI says so, Refresh action exists | expected empty |
| FLX-015 | guide cache TTL | `channelGuideFetchedAt` freshness check | code ok |
| FLX-016 | live clock ticks | `clock` state + 30 s `LaunchedEffect` | code ok |
| FLX-017 | selection survives reload | `selectedId` keyed by id, empty list guarded | code ok |
| FLX-018/019/020 | 6-page cap, logos, audio-only | `liveNextPage`/`liveHasMore`, monogram fallback, always-visible action | code ok |
| FLX-021 | per-channel guide spinner | `guideLoadingIds` set | code ok |
| FLX-022/023/024 | home fan-out, rail keys | incremental rails, dedupe keys | home tested: 8 rails, 112 items |
| FLX-025/026 | browse paging + error state | `added > 0` end condition, `browseError` | code ok |
| FLX-027 | profile filtering everywhere | `titles()` + `safe*` getters on every surface | code ok |
| FLX-028 | search exhaustion | merged backends, dedupe | code ok |
| FLX-029 | home skeleton | placeholders present | code ok |
| FLX-030 | detail Play resumes last episode | `lastWatchedEpisode()` in `play()` | code ok |
| FLX-031 | detail race | keyed by id | code ok |
| FLX-032 | per-title caches bounded | `capCache()` | code ok |
| FLX-033 | download quality honoured | `defaultDownloadQuality` + data saver in `downloadTitle` | code ok |
| FLX-035 | auto-delete watched | `AutoDeletePolicy.shouldDelete` → `deleteDownloadedFilesFor` | code ok |
| FLX-036 | dead `activeCategories` pref | removed from UI path | n/a |
| FLX-037 | PIN gates restricted playback | `pendingRestrictedPlay` + `isRestricted` check | code ok |
| FLX-038 | subtitle size at start only | accepted as-is | n/a |
| FLX-039 | confirm before clearing | `AlertDialog` in downloads and history | code ok |
| FLX-040/041/042 | updater reads manifest, installs, verifies sha256 | `downloadUrl`/`sha256`/`versionCode`, `installApk()` via FileProvider, `sha256Of()` | code ok |
| FLX-043 | numeric version compare | `AppVersion.isNewer` per-segment numeric | unit test exists |
| FLX-044 | two download workers | `DownloadService` workers + abort ids | code ok |
| FLX-045 | HLS resume | segment resume state | code ok |
| FLX-046 | host overrides | `apiHostOverride` / `mediaHostOverride` | code ok |
| FLX-047 | error bodies not cached | `CacheableBodyTest` | unit test |
| FLX-048 | shorter timeouts | 5 s probe, 15/20 s reads | code ok |
| FLX-049 | manifest URL relative | `ManifestUrl` resolver + tests | unit test |
| FLX-050 | signing validation | `build.gradle.kts` key checks | release APK signed |

Nothing above regressed. Two behaviour gaps survived the audit:

---

## FLX-051 — A dead cached live mirror blocks every other mirror (P2)

**File:** `app/src/main/java/com/flixvora/ui/state/FlixvoraViewModel.kt` (`playChannel`)

**Behaviour:** when a channel's stream URL is already cached (`channelStreamUrls`), the
mirror list is built from that single entry only:

```kotlin
val cached = channelStreamUrls[channel.id]
val mirrors = when {
    !cached.isNullOrBlank() -> listOf(cached)   // ← no other mirror ever offered
    else -> runCatching { repository.getTvChannelStreams(channel.id) }...
}
```

The cache is written on the first successful tune and persisted to `tvStreamUrls`, so a
mirror that dies later keeps being the only source until the app data is cleared: the
player fails, `playNextStreamSource()` finds nothing, and the toast says the channel is
unavailable although the catalogue lists healthy mirrors.

**Fix:** resolve the catalogue mirrors on every tune and put the cached URL first, so fast
tuning is kept and a dead cache still has fallbacks behind it.

**Verify:** unit test on the ordering helper; runtime tune twice with the cache primed.

---

## FLX-052 — Sports pages: extension-less HLS and no Referer/Origin (P2)

**File:** `app/src/main/java/com/flixvora/data/repository/MovieRepository.kt`
(`resolveSportStreams`)

**Behaviour:** the page fetch sends only `User-Agent`, and the URL scan only accepts URLs
ending in `.m3u8`, `.mp4` or `.flv`. Many match pages publish
`https://cdn…/live/12345/index.m3u8?...` (fine) but also
`https://cdn…/hls/live/abc` with no extension at all; those matches were dropped, so the
match reported "sport page carried no media URL" while a stream existed.

**Fix:** send `Referer`/`Origin` (some CDNs answer 403 without them) and accept
extension-less HLS shapes (`/hls/`, `/live/`, `/stream/`, `m3u8` in the path or query)
while still rejecting ordinary page assets.

**Verify:** unit test over sample page bodies (extension-less HLS kept, `.css`/`.png`
dropped).

---

## Still not runtime-proven (no code gap found)

- FLX-002/003/004: needs a title whose `subTitleList` has several languages and a metered
  network to observe the quality clamp.
- FLX-014: the provider publishes no programme schedule, so the grid stays absent by
  design; the screen now says so.
- FLX-044/045: needs a real multi-GB download over a flaky link.

---

## Verification of this sweep (13.3 / code 82, rebuilt 2026-12-01)

- `:app:testDebugUnitTest` → **174 tests, 0 failures** (165 before + 9 new:
  `LiveMirrorOrderTest` 4, `SportStreamCandidatesTest` 5).
- `:app:assembleDebug` and `:app:assembleRelease` → **BUILD SUCCESSFUL**
  (JDK 21, compileSdk 36); both APKs report `versionCode=82 / versionName=13.3`;
  release signed `CN=Flixvora`, cert SHA-256 `8aa686f9…`.
- Emulator (android-33 aosp_atd x86_64, software TCG): fresh install of the rebuilt
  debug APK, no `FATAL EXCEPTION` and no `ANR in com.flixvora` in logcat during a
  five-tab sweep.
  - Home: rails, header actions, hero render.
  - Detail (`The Transformers`): Play / My list / Download / Party, genres,
    `Season 1 · 98 Episodes`; Play opens the full-screen player.
  - Live TV: 823 channels, channel search box, `Watch Live` + `Audio only`, EPG panel
    states "This channel has no published schedule right now" and offers Refresh.
  - Downloads: tabs, storage bar, empty state, Browse catalogue.
  - Me: profile card, watch time, watchlist/download counters, points, daily task.
  - Search: query filtering over the local catalogue (82 titles on that surface).
- Live playback of `4TV News (576p)`: master playlist resolved, the provider's own
  segment CDN answered **404**, so the player showed the retry UI. Nothing left for the
  app to fall back to (this channel lists a single mirror) — provider-side dead feed,
  not an app fault. A catalogue channel with several mirrors now always has them queued
  behind the cached URL (FLX-051).
- Note: this emulator session's screen capture returns black frames (host GPU capture
  failure), so screens above were verified from the accessibility hierarchy
  (uiautomator dumps), not screenshots.
