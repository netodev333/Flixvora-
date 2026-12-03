# Master bug list — Flixvora 13.3 (code 82)

> **Status:** every finding below is fixed in 13.3. Each fix is listed with the file it changed
> in `bug-audit/08-13.3-fix-log.md`. FLX-013, FLX-018, FLX-019, FLX-020, FLX-044, FLX-049 and
> FLX-050 were closed in the second pass; FLX-014 now has a guide refresh plus a now/next
> fallback, but a full grid still depends on the provider publishing a schedule.

Every item below comes from reading the current source tree (`/workspace/project/Flixvora-`)
and, where stated, from the runtime evidence you sent (Connection check screenshot on a real
phone: proxy, trending, Movies tab, search, live TV and VIP detail all answered normally).

Legend — **P0** dead feature / nothing plays, **P1** unreliable or silently ignored,
**P2** wrong behaviour, **P3** cosmetic.

---

## A. Playback (movies, series, anime, sports, live, music, shorts)

| ID | Sev | Finding | Evidence | Effect on the user |
|---|---|---|---|---|
| FLX-001 | P1 | Player retried the **same** stream forever. `playNextStreamSource()` fell back to index 0 when `activeSourceId` was blank/stale, so ExoPlayer got the failed URL again: error → retry → error, with no message. | `FlixvoraViewModel.kt` `playNextStreamSource()` | Black screen, "nothing plays" | 
| FLX-002 | **P0** | Only **one** subtitle track is ever offered. `PlayerSession` carries a single `subtitleUrl`; `play()` takes `subtitles.firstOrNull()`. The API's multi-language `subTitleList` is discarded. | `Models.kt:229`, `FlixvoraViewModel.kt:1523` | Hindi/Tamil/English subtitle choice missing |
| FLX-003 | **P1** | Variation of FLX-002: the **Subtitle language** setting is written to prefs and never read by the player, so changing it does nothing. | `PreferencesManager.kt:135`, only setter in `FlixvoraViewModel.kt:2023` | Dead control |
| FLX-004 | **P1** | **Stream quality** setting is never applied. `resolveStreams()` calls `repository.getPlayInfo(item.id, s, e)` which defaults to `quality = "1080p"`; the preference `defaultStreamQuality` has no reader. | `FlixvoraViewModel.kt:1433`, `MovieRepository.kt:721-726`, `PreferencesManager.kt:139` | Setting does nothing, data saver users still pull 1080p |
| FLX-005 | P2 | AniFam episode playback emits **duplicate sources**: one real URL repeated once per quality label (`1080p`, `720p`, …). Source switching and error fallback therefore "try" the same URL. | `MovieRepository.kt:783-792` | Fake source list, pointless retries |
| FLX-006 | **P1** | Sports/cricket stream resolution scrapes **one** URL with a regex from `/api-proxy/<playPath>`: only the first match, only `.m3u8/.mp4/.flv` (no extension-less HLS), **no Referer/Origin headers**, no second candidate. | `MovieRepository.kt:1474-1497` | Sports often fails though the page has a stream |
| FLX-007 | P2 | On sports failure `lastPlayError` is never set, so the toast says only "No stream for …". | `MovieRepository.kt:1474-1497`, `FlixvoraViewModel.kt:1512` | No diagnosis |
| FLX-008 | P2 | Live TV uses **one** stream only: `getTvChannelStream()` takes `streams.firstOrNull { url.isNotBlank() }`, no fallback, no headers. | `MovieRepository.kt:1293` | Channel dies if the first mirror is dead |
| FLX-009 | P2 | Auto-resume seeks only when `0 < resumeMs < 60s`; above 60s it relies on a prompt. If the prompt is dismissed the position is dropped. | `FlixPlayerOverlay.kt:110,171,277` | Loses resume position |
| FLX-010 | P2 | "Next episode" autoplay looks the title up in `uiState.liveCatalog` only. A title opened from search, a rail, rank or a deep link is **not** in that list, so next-episode silently does nothing. | `FlixvoraApp.kt:528-533` | Autoplay stops after one episode outside home |
| FLX-011 | P2 | Live channel URLs are cached only in the in-memory map `channelStreamUrls`; every app start re-resolves them. | `FlixvoraViewModel.kt:624-626` | Slow tuning after restart |
| FLX-012 | P3 | Resume position is written to Room every 15 s with a full row overwrite, no throttle or delta check. | `FlixPlayerOverlay.kt` progress loop + `FlixvoraViewModel.kt:1659` | Extra IO/battery on long sessions |
| FLX-013 | P3 | Audio-only ("music") playback is just the video player with a background flag; no audio-first UI, no lock-screen queue. Music tab titles behave like videos. | `FlixvoraViewModel.kt:1668` `minimizeToBackgroundAudio()` | Music tab feels unfinished |

## B. Live TV and EPG

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-014 | **P0** | EPG is empty for every channel: the catalogue's `live/tv-channel` payload has no programme schedule, so the guide grid never appears. The UI now says so honestly, but the feature is absent. | `MovieRepository.kt:1308-1330` (`getChannelGuide` returns `emptyList()` when no schedule keys exist) | "EPG guide bahut khaali hai" |
| FLX-015 | P2 | Even when a schedule exists, the guide is **cached per channel forever** (`channelGuides` map, guarded by `containsKey`) and never invalidated when a programme ends or the country changes. | `FlixvoraViewModel.kt:648-651` | Stale "ON AIR" badge |
| FLX-016 | P2 | "Now HH:mm" in the guide header is computed once via `remember { SimpleDateFormat…format(Date()) }` — it never ticks. | `LiveTvScreen.kt:98` | Wrong time after a minute |
| FLX-017 | P2 | Channel selection resets to the first channel whenever the list changes (`remember(liveList)`), e.g. after a country switch reload. | `LiveTvScreen.kt:97` | User's channel jumps away |
| FLX-018 | **P1** | Live TV stops at **6 pages** (≈60 channels). `refreshLiveTv()` hardcodes `maxPages = 6`; there is no "load more" and no search/filter box. | `FlixvoraViewModel.kt:619`, `LiveTvScreen.kt` list is static | Can't reach most channels |
| FLX-019 | P3 | Channel rows and the hero card show text only — no channel logo/thumbnail is rendered though the payload has one. | `LiveTvScreen.kt:170-215` | Looks unfinished vs MovieBox |
| FLX-020 | P3 | Audio-only button appears only when the Background-audio setting is on; no explanation for the user. | `LiveTvScreen.kt:229` | Hidden feature |
| FLX-021 | P3 | Guide loading uses a single `guideLoadingFor` slot; rapidly tapping two channels can leave the first channel's spinner state behind. | `FlixvoraViewModel.kt:650` | Stuck "Loading guide…" |

## C. Home, browse, search, rank

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-022 | P2 | Home is **all-or-nothing**: one payload waits for 10 tab requests + trending + anime (12–15 s timeouts each) before any rail renders. | `FlixvoraViewModel.kt:300-350` | Blank home on slow data |
| FLX-023 | P2 | Those 10 tab requests fire simultaneously with the same signature; a rate-limited upstream degrades half the rails at once. | same | Thin home rows |
| FLX-024 | P2 | Rail keys collide when two sections share an id or title (`addRail` dedupes by `id.ifBlank { title }`), so a legitimate rail is silently dropped. | `FlixvoraViewModel.kt:325-330` | Missing rows |
| FLX-025 | P2 | Browse "load more" stops when a page returns **< 20** items although pages are requested with size **50**; a short-but-not-final page ends the list. | `FlixvoraViewModel.kt:1420` (`items.size >= 20`) | Catalogue cut off early |
| FLX-026 | P2 | Browse has no error state: a failed page looks identical to "no more titles". | `loadBrowsePage` swallows with `getOrDefault(emptyList())` | Silent failure |
| FLX-027 | **P1** | Profile filtering (`KIDS`, restricted titles) is applied **only** to `liveCatalog` (`safeCatalog`). Search results, browse, rank, shorts and rails are not filtered by profile. | `FlixvoraViewModel.kt:198-201` vs `searchResults`/`browseItems` in state | Kids profile can reach adult/restricted titles |
| FLX-028 | P2 | Search merges two backends and only marks exhaustion when **both** are empty, with a 50-item page and dedupe; repeated pages can be re-requested. | `MovieRepository.kt:874-893` | Endless spinner on some queries |
| FLX-029 | P3 | Home has no skeleton placeholders; only a spinner while the whole payload builds. | `FlixHomeScreen.kt` | Perceived slowness |

## D. Detail screen

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-030 | P1 | Detail **Play** calls `playTitle(detail)` → `play(item, 0, 0)`; for a series the resolver then falls back to `1 to 1`, so Play always opens **S1E1**, never the user's last watched episode, even though history knows it. | `FlixDetailScreen.kt:205`, `MovieRepository.kt:830-840` | Resumes at the wrong episode |
| FLX-031 | P2 | `Detail` screen state is a single `selectedDetail` in the state; opening a second title from a rail while the first is still loading can render the previous title's comments/staff until the new load returns. | `FlixvoraApp.kt:378-400` | Mixed detail data |
| FLX-032 | P3 | Comments/staff are cached per title in maps that are never evicted. | `FlixvoraViewModel.kt` `commentsByTitle`/`staffByTitle` | Memory growth |

## E. Settings and profile

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-033 | **P1** | **Download quality** setting (`Highest/1080p/720p/480p`) is never read by `DownloadService`; every download takes whatever URL play-info returned. | `PreferencesManager.kt:143`, `DownloadService.kt` (no quality logic) | Wrong file sizes, wasted data |
| FLX-034 | **P1** | **Data saver** toggle is stored and never used anywhere. | `PreferencesManager.kt:159`, only setter at `FlixvoraViewModel.kt:2013` | Dead control |
| FLX-035 | **P1** | **Auto-delete watched downloads** toggle is stored and never used. | `PreferencesManager.kt:184`, setter only | Dead control |
| FLX-036 | P2 | `activeCategories` preference has no reader at all (legacy field). | `PreferencesManager.kt:91` | Dead code |
| FLX-037 | P2 | Parental PIN gates **profile switching only**. Nothing asks for the PIN before playing a title flagged adult, or before turning on adult content. | `FlixvoraViewModel.kt:1900-1930`, `FlixSettingsScreen.kt:246` | PIN is easy to bypass |
| FLX-038 | P3 | Subtitle size preference is applied at player start only; changing it mid-playback restarts composition but is not a live update. | `FlixPlayerOverlay.kt:418` | Minor |
| FLX-039 | P3 | "Clear history"/"Clear downloads" run without a confirmation dialog. | `FlixvoraViewModel.kt:1080`, downloads screen | Accidental data loss |

## F. Downloads and updater

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-040 | **P1** | Update check reads `tag_name`/`versionName` but **never** reads `downloadUrl`, `sha256` or `versionCode`, which is exactly what `dist/flixvora/version.json` publishes. Result: update is detected, then "No update download available". | `FlixvoraViewModel.kt:2165-2193`, `2197-2206` | In-app update dead end |
| FLX-041 | **P1** | There is no in-app APK install: `downloadUpdate()` just opens the URL in the browser. `REQUEST_INSTALL_PACKAGES` and the `FileProvider` are declared but unused. | `FlixvoraViewModel.kt:2204-2211`, `AndroidManifest.xml:16,165-173` | User must install by hand |
| FLX-042 | P2 | No SHA-256 (or signature) verification of the downloaded APK despite `sha256` in the manifest. | same | Supply-chain risk |
| FLX-043 | P3 | Version comparison is string-based (`AppVersion.isNewer`), so `13.9` vs `13.10` ordering needs care. | `AppVersion` | Wrong "update available" banner |
| FLX-044 | P2 | Downloads run strictly one at a time (the `Thread.sleep(800)` was only the segment retry backoff). Now two workers. | `DownloadService.kt:520` | Slow batches |
| FLX-045 | P3 | HLS downloads restart the playlist from scratch on resume (only direct MP4 resumes with `Range`). | `DownloadService.kt:375-490` | Wasted data on resume |

## G. Network / proxy / release config

| ID | Sev | Finding | Evidence | Effect |
|---|---|---|---|---|
| FLX-046 | P2 | API host is a hardcoded literal `https://api6.aoneroom.com/` and the media host `sbcdn5.hakunaymatata.com` is hardcoded in `StreamUrlPolicy`. Any upstream move silently breaks the app. | `MovieBoxApi.kt:682`, `StreamUrlPolicy.kt:12` | Fragile |
| FLX-047 | P3 | Proxy cache TTLs are fixed constants; a title that gains streams keeps serving the cached "no stream" body until it expires (error bodies are correctly excluded, only success-shape bodies are cached). | `LocalMovieBoxServer.kt:3246` | Stale results |
| FLX-048 | P3 | Long timeouts (25 s connect / 30 s read) combined with the home fan-out mean one bad route can stall the whole home payload. | `MovieBoxApi.kt:700-710`, `FlixvoraViewModel.kt:300` | Slow first paint |
| FLX-049 | P3 | `version.json` still advertises the runtime preview host as the download URL; nothing pins a stable release host. | `dist/flixvora/version.json` | Link dies when the sandbox stops |
| FLX-050 | P3 | Release build is signed with the local `release-key.jks` committed workflow; key material lives beside the project. | `build_release.sh`, `key.properties` | Key hygiene |

---

## Already fixed (kept for the record)

| ID | Was | Fixed in |
|---|---|---|
| FLX-F1 | Home chips **appended** their titles to the mixed feed instead of filtering, so Anime/Movies/TV/Asian showed the generic list plus a few extra rows. | 13.1 |
| FLX-F2 | Live TV tab had no loader of its own and no retry; an empty list was permanent until "pull to refresh" on Home. | 13.1 |
| FLX-F3 | Player source fallback re-offered the failed URL (see FLX-001). | 13.2 |
