# Pass 16 — full app audit on a working emulator (every feature, every screen)

Reported: *"emulator install karo, saare feature test karo, poori analysis karo aur naye bugs
file me daalo"*.

This pass is a **device audit**, not a code review. Everything marked *device* was driven on
`emulator-5554` with `adb input` + `uiautomator dump`; everything marked *code* was proven from
the source and the exact lines are quoted.

Legend — **P0** dead feature, **P1** unreachable/broken path, **P2** wrong behaviour,
**P3** cosmetic / polish.

## Emulator that finally works

The earlier attempts died on an ANR at first frame. Two things fixed it:

| Item | Value |
|---|---|
| AVD | `flix33`, x86_64 AOSP ATD, Android 13, no KVM (TCG software CPU) |
| Display | `720x1280 @ 320dpi` (was 1080x2340 @ 440) |
| RAM / cores | 4096 MB / 4 |
| GPU | `swiftshader_indirect` |
| Animations | all three scales set to `0` |
| **The actual fix** | `adb shell cmd package compile -m speed -f com.flixvora.app` — debug APK is only `verify`-compiled on install, and dex verification of 16 dex files under TCG blew the 5 s input deadline. AOT compiling the app removes the ANR completely: cold start to a painted home rail is now ~20 s, taps respond. |
| Boot | `wait-for-device` → `booted after 70s` |

## Coverage matrix (device)

| Surface | Result |
|---|---|
| Home / rails / hero / category chips | renders; 10 rails; hero card with resume % |
| Search | title query → 11 results; year `2019` → 7 results; no-result state; genre query fails (A-06) |
| Detail | hero, actions, synopsis + More, genres, season header, episode rows, download sheet |
| Detail → Download sheet | one row only, no size, no confirm step (A-03/A-04) |
| Detail → Cast & crew | unreachable (A-01) |
| Player | landscape `[0,0][1144,720]`, immersive, plays with `Stream quality = Auto` |
| Downloads | queue, progress %, pause → `Paused · 13%`, resume, retry after failure, offline playback |
| Downloads → completed | plays offline with Wi-Fi + data off |
| Downloads → failure | "Failed: Segment 43 of 288 failed · tap to retry", but stays under *Downloading* (A-09) |
| Live TV | 823 channels, CH 01 HLS News plays, audio-only mode, EPG panel, "guide not published" |
| Shorts | empty state on every attempt, no error surfaced (A-11) |
| Sports | Matches/News/Leagues tabs, "No matches scheduled right now" |
| Me | profile, stats, VIP, daily task, profile switch, accent themes, menu (A-08) |
| Settings | playback, downloads, storage, cache; values persist across a force-stop |
| Offline (Wi-Fi + data off) | home still renders from cache, no offline banner (A-12) |
| Delete all | confirmation dialog present ✓ |

## Fixed in this pass

| ID | Change | Files |
|---|---|---|
| A-01 | Cast sheet hoisted out of the download-sheet branch | `ui/screens/FlixDetailScreen.kt` |
| A-02 | `Low` → 480p, `Medium` → 720p, `High` → 1080p (was: everything → 1080p) + unit test | `core/DownloadQualityPolicy.kt`, `test/.../DownloadQualityPolicyTest.kt` |
| A-03 | Download sheet probes 1080p/720p/480p and lists what resolves | `ui/state/FlixvoraViewModel.kt` |
| A-04 | Dead check icon removed from the sheet rows | `ui/screens/FlixDetailScreen.kt` |
| A-05 | Anime status/type no longer masquerade as genres, killing the `airing`/`completed` rails | `data/model/AniFamModels.kt` |

## Findings

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| A-01 | **P1** | The **Cast & crew** sheet can never open. `FlixDetailScreen` builds it *inside* `if (showQualitySheet)`, so tapping *"Cast: … · View all"* (`showCastSheet = true`) renders nothing unless the download sheet happens to be open — and when both are set, dismissing one takes the other with it. | *code*: `FlixDetailScreen.kt:446 if (showQualitySheet) {` … `:482 }` (closes the sheet), `:484 if (showCastSheet) {` … `:533 }` (closes the *quality* `if`). Brace-depth trace confirms the cast sheet sits one level inside the quality-sheet branch. | Hoisted to the same level; verified with the pass-16 build. The sheet still cannot be *seen* in this catalogue — see A-13 |
| A-02 | **P2** | Settings → *Download quality* has three options but only one behaviour: `DownloadQualityPolicy.tierOf` knows "highest/lowest/best/auto/saver" and raw tiers, but **not "low" or "medium"**, so both fall through to `DEFAULT_TIER` (1080p). "Medium" and "Low" download the 1080p rendition. | *device*: settings lists `Low / Medium / Highest`; queue JSON shows the task created from the sheet as `1080p`; both completed Transformers files are 130 MB while one row is labelled `360p`. *code*: `core/DownloadQualityPolicy.kt` `when { raw.contains("highest")… ; else -> DEFAULT_TIER }`. | `low → 480p`, `medium → 720p`, `high/highest → 1080p` (explicit, before the fallback) |
| A-03 | **P2** | The download sheet is not a chooser: `loadDownloadQualities` calls `resolveStreams(item, 0, 0)` with **no tier override**, so play-info is asked for the single configured tier and the sheet can only ever echo it back. No size is shown because nothing is measured. | *device*: sheet titled "Download Martial God Asura 2" with exactly one row, text `1080p`, no size, no confirm. *code*: `FlixvoraViewModel.loadDownloadQualities` → `resolveStreams(item, 0, 0).first.map { it.quality }.distinct()`. | Probes `1080p / 720p / 480p` concurrently (data saver forces 480p) and lists every tier that resolves, best first, falling back to the settings tier when nothing answers. Built and reviewed; the emulator's dropped input stopped a clean screenshot of the new list — re-check on hardware |
| A-04 | **P2** | Every row of the download sheet is painted with the same check mark, so the icon carries no meaning. | *code*: `FlixDetailScreen.kt` sheet row ends with an unconditional `Icon(Icons.Filled.Check, tint = accent.primary)`. | Drop the check; the row click is the action |
| A-05 | **P2** | Home grows two bogus rails titled `airing` and `completed`. They are not section names at all: the home screen builds its last rails from the **most common genres** in the catalogue (`genreRows`, top 4), and `AniFamAnimeItem.toMovieSubject()` stuffs the anime *status* and *type* into `genres` (`listOfNotNull(type, status)`), so every anime title voted for the "genres" `airing` / `completed` / `TV`. | *device*: scrolled home dump, headers `T:'airing'`, `T:'completed'` right after "New releases". *code*: `FlixHomeScreen.kt:101 genreRows = catalog.flatMap { it.genres }…take(4)`; `AniFamModels.kt` `genres = listOfNotNull(type, status)`. | `genres = emptyList()` for anime list items (type stays in `year`, status is not a genre); verified on device — the two rails are gone and the feed now ends on "New releases" → "83 titles in catalogue". Side effect: home has no genre rails at all until the catalogue carries real genre data (Browse/Rank keep genre browsing) |
| A-06 | **P2** | Search promises genre search — the empty hint literally reads *"Try a shorter title, a genre like Action, or a year"* — but `action` returns 2 results out of a 101-title catalogue, i.e. only titles containing the word. `MovieRepository.search` forwards the string to both upstreams and never consults the local `genres` field. | *device*: `action` → `2 results`; `2019` → `7 results`; `transformers` → `11 results`. *code*: `MovieRepository.search()` → `api.search(...)` + `aniFamApi.search(...)` only. | Match the query against `MediaTitle.genres` locally and merge those hits (same as Browse's genre rails) |
| A-07 | **P3** | The no-result state has no heading and does not echo the query: it shows a lone sentence centred in the page. | *device*: `zzzzqqq` → only `Try a shorter title, a genre like Action, or a year.` | Add "No results for “zzzzqqq”" above the hint |
| A-08 | **P3** | Me → *Accent theme* overflows the viewport: the fifth chip ("Royal Violet") is clipped to 3 px and cannot be tapped. | *device*: bounds `[685,350][688,398]` on a 720 px wide screen for `Royal Violet`; the other four fit. | Wrap the chips (FlowRow) or make the row horizontally scrollable |
| A-09 | **P3** | A failed download stays in the *Downloading* bucket: the tab badge keeps counting it, there is no Failed filter, and nothing retries when the network comes back (manual "tap to retry" does work). | *device*: with Wi-Fi + data off the task failed (`DownloadService: Download failed: Martial God Asura 2 · 1080p`); after restoring the network the row still reads `Failed: Segment 43 of 288 failed · tap to retry` under `Downloading (1)`. | Bucket by state: FAILED rows belong in their own section/badge |
| A-10 | **P3** | A single-item download renders its title twice — once as the group header, once as its only child. | *device*: completed list shows `The Transformers · 360p` `[32,346]` then `The Transformers · 360p` `[168,426]`. | Skip the group chrome when the group holds one episode-less item |
| A-11 | **P3** | "Empty" and "failed" are the same thing on Shorts and Sports. `MovieRepository.getShortsFeed` / `getSportMatches` swallow every exception into `emptyList()`, so a broken request renders the friendly *"No clips published right now"* / *"No matches scheduled right now"* and nothing is logged. Shorts stayed empty across two manual retries with an empty logcat. | *device*: Shorts empty twice + `adb logcat \| grep -i shorts` → no output at all. *code*: `safeExt { … } ?: emptyList()`. | Log the failure and surface it as an error state with a working Retry |
| A-13 | **P2** | Even with A-01 fixed, **Cast & crew has no data to show**: `MediaTitle.cast` is only filled from the server payload, and every sampled title (The Transformers, Martial God Asura 2, Bleach) comes back with an empty cast list, so the row *"Cast: …"* is never rendered. The repository already has `getStaffInfo()` (`subject-api/staff-info`), which nothing on the detail path calls. | *device*: detail dumps show no `Cast:` text for three different titles. *code*: `MovieModels.kt:500 cast = castList` fed from the server payload; `MovieRepository.getStaffInfo()` exists but `openDetail` never calls it. | Not fixed in this pass (needs a play-info-style side request + state field); recorded so the fix is not forgotten |
| A-12 | **P3** | There is no offline banner. With Wi-Fi and mobile data both off, Home renders the cached rails exactly as if online; the user only finds out when a play or a download fails. | *device*: airplane-equivalent (`svc wifi/data disable`) then Home dump → full hero + rails, no indicator. | A one-line "You are offline — showing saved titles" strip above the rails |

## Verified working on device (no action)

* Candidate bug killed: `Stream quality = Auto` **does** play — play-info answers for the tier the
  account actually has, so the `Auto` label is safe; the failure only ever existed in the
  download path (D-01).
* Landscape immersive player, keep-screen-on, correct restore to portrait.
* Download pause → `Paused · 13%` → resume; failed task → tap to retry → progress continues.
* Offline playback of a finished download with the radio off.
* Live TV channel playback + "Audio only" mode.
* Home ⇄ Detail ⇄ Player back stack, per-screen scroll positions.
* Settings values (`Stream quality`, `Download quality`, `Subtitle size`, toggles) persist across
  `am force-stop`.
* Session data (queue, completed files, watch history, points) survives the restart.
* After the A-05 change the home feed ends cleanly on "New releases" → "83 titles in catalogue".
* A download queued from the sheet keeps running (44 % and climbing) while the rest of the app is
  used, so the D-01…D-13 download work still holds.
* The detail page scrolls (genres → season header → episode rows); the earlier "does not scroll"
  impression was a dropped swipe.

## Test-instrumentation caveat

`uiautomator dump` reports `[0,0][0,0]` for the five bottom-nav items on Live TV and right after
closing the landscape player (`root [0,0][720,1144]` instead of `720x1280`). The tabs are *not*
dead — a tap at the same coordinates navigates correctly — so this is an accessibility/uiautomator
reporting artifact of the Compose nav bar after a window-size change, not an app bug. Do not
"fix" the nav on the strength of a zero-bound dump alone; verify with a tap first.

The emulator also **drops input** while a feed is inflating (software-emulated CPU): a swipe or tap
can vanish, and a queued tap can be applied seconds later on whatever is on screen by then. That is
what produced two `Waited 5012ms for MotionEvent` ANRs during this pass and it is the reason a few
checks below are marked "re-check on hardware" instead of "device verified". Retry the gesture with
a longer settle time before treating a missing reaction as an app bug.
