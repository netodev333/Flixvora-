# Pass 6 — on-device run, Android 13 (Flixvora 13.3, code 82)

First pass where the app is exercised on a real Android runtime instead of the JVM test suite.
Nothing is fixed here: this file is the finding list, per the workflow rule.

Legend — **P0** dead feature, **P1** trap / unreliable, **P2** wrong behaviour, **P3** cosmetic.

## Environment

| Item | Value |
|---|---|
| Emulator | `emulator-5554`, AVD `flixvora33` |
| Image | `system-images;android-33;aosp_atd;x86_64` (AOSP ATD, no GMS) |
| Android | 13 (API 33) |
| Acceleration | none — no `/dev/kvm`, QEMU TCG, `-gpu swiftshader_indirect`, 4 cores, 2048 MB |
| Display | 720x1280 @ 320 dpi, later reduced to 480x800 @ 240 dpi |
| APK | `app/build/outputs/apk/debug/app-debug.apk` (29,424,527 bytes) |
| Package | `com.flixvora.app` / `com.flixvora.MainActivity` |

The previous API 34 Google-APIs image was abandoned: `system_server` ANR'd during boot and the app
never drew a frame. The ATD image boots in ~5.5 min and renders every screen.

Because there is no KVM, every frame costs hundreds of milliseconds. Two consequences for reading
this document:

* The app itself ANR'd repeatedly. This is environmental, not an app defect — see
  "ANR analysis" below. Evidence: at dump time the main thread was parked in
  `MessageQueue.nativePollOnce` (idle looper), and `system_server`'s own concurrent GC was taking
  1.6 s per cycle.
* `screencap` returns black on this GPU path, so every screen was read through
  `uiautomator dump` (text + `content-desc` + bounds). That also means "not in the tree" is a real
  signal for accessibility, which turned out to be useful.

### ANR analysis

Two traces were pulled.

1. `anr_2026-11-30-13-07-28-795` — subject
   `executing service com.flixvora.app/androidx.work.impl.background.systemjob.SystemJobService`.
   The same file shows `system_server` GC phases of 14.4 s cumulative over 9 cycles.
2. `anr_2026-11-30-14-25-43-920` — subject
   `Input dispatching timed out (... MainActivity is not responding. Waited 5007ms for MotionEvent ... action=DOWN ... (468.0, 715.0))`.
   The app main thread here was **Runnable**, not blocked:

   ```
   "main" prio=5 tid=1 Runnable
     at androidx.compose.runtime.ComposerImpl.endRestartGroup(Composer.kt:3209)
     at androidx.compose.material3.IconButtonKt.IconButton(IconButton.kt:113)
     at com.flixvora.ui.screens.FlixDetailScreenKt.FlixEpisodeRow(FlixDetailScreen.kt:626)
     at com.flixvora.ui.screens.FlixDetailScreenKt.FlixDetailScreen$lambda$89$... (FlixDetailScreen.kt:339)
     at androidx.compose.foundation.lazy.LazyListItemProviderImpl.Item(...)
   ```

   Same trace: `Total GC count: 21`, `Total time spent in GC: 12.185s`,
   `young concurrent copying mean 473 ms`, `Total bytes allocated 192MB`, `Max memory 192MB`.

A separate `SIGQUIT` dump taken between ANRs showed the main thread idle in
`MessageQueue.nativePollOnce`, so there is no steady-state main-thread block.

Verdict: no main-thread I/O or lock defect was found. The app is doing ordinary Compose frame work
(composing an episode row and its `IconButton`) while GC-thrashing, and TCG turns a few hundred
milliseconds of frame work into a 5 s input-dispatch timeout. `com.android.phone` and
`com.android.providers.media` ANR'd on the same run.

Worth a look in a later pass, not a bug: 192 MB allocated and 21 collections while a nine-episode
detail screen settles. That is allocation churn in the episode list, and it will show up as jank on
cheap hardware even with KVM.

## Test matrix

| # | Area | Method | Result |
|---|---|---|---|
| 1 | Cold start | `am force-stop` + `am start -W` | Renders Home. `Status: timeout`, `WaitTime: 10957` (TCG) |
| 2 | Home hero | dump | Title + `- · ONA` / `- · TV` meta, Play, My list → **N-36** |
| 3 | Home carousel | repeated dumps | Auto-advances every few seconds (Wan Jie → Bleach → Dragon Ball) → **N-41** |
| 4 | Home category chips | dump | Shorts / Sports / Music / Education / Short dramas / Kids present |
| 5 | Live TV tab | tap + dump | 860 channels, `4TV News (576p)`, `CH 01 · HLS · News`, guide fallback text, Audio only toggle |
| 6 | Watchlist tab | tap + dump | `0 titles saved` (singular correct), empty state + Browse CTA |
| 7 | Downloads tab | tap + dump | `Downloading (0)`, `Completed (0)`, `0 MB of 8 GB`, empty state |
| 8 | Me tab | tap + dump | `M`, Main Member, `FLIX-MAIN-2481`, `0.0 h`, 0 Watchlist, 0 Downloads, VIP offers, `0 points`, daily task, profile chips |
| 9 | Detail screen | tap hero | `Black Clover Season 2`, `9 Episodes · ★ 7.8 · HD · U/A 13+`, Play/My list/Download/Party, synopsis, genre chips, seasons, episode rows → **N-38**, **N-39** |
| 10 | Playback | tap Play + logcat | Real stream resolved, `ExoPlayer:Loader:ProgressiveMediaPeriod` loading, no crash, no ANR in app code |
| 11 | Player UI | dump while playing | 15 nodes, all unlabeled containers → **N-40** |
| 12 | Picture-in-picture | HOME while playing | Not entered; `pm list features` has no `picture_in_picture` on ATD. App guards with `hasSystemFeature` — correct |
| 13 | Deep link `flixvora://` | `am start -a VIEW` | Delivered, no crash |
| 14 | Deep link `moviebox://` | `am start -a VIEW -c BROWSABLE` | Delivered, no crash |
| 15 | Deep link `oneroom://live` | `am start -a VIEW -c BROWSABLE` | Delivered, Live TV tab selected |
| 16 | Deep link `flixvora://browse?tab=4&label=Music` | `am start` + dumps | Opens browse; **back does not leave it**, nav taps land underneath → **N-32** |
| 17 | Deep link `flixvora://shorts` | logcat | Overlay opens, no crash. The redundant title lookup in **N-35** was not visible in the proxy log (see the note there) |
| 18 | App link `https://flixvora.app/detail/title/900003` | `am start -c BROWSABLE` | Resolved to `StubBrowserActivity`, app never sees it → **N-34** |
| 19 | Rotation | `user_rotation 1` then `0` | No crash, activity survives, app stays focused |
| 20 | Widget receivers | 3 custom actions + `APPWIDGET_UPDATE` broadcast | All `Broadcast completed: result=0`, no crash |
| 21 | WorkManager | `dumpsys jobscheduler` | Job `SystemJobService#0` registered for `u0a94` |
| 22 | Local proxy | `dumpsys`/`/proc/net/tcp` + logcat | Listening on **port 3000**, serving `/api-proxy/...`, `/category/N`, `/detail/ID` |
| 23 | Upstream failure path | logcat | `visitor-login` 403 "Service not available in current region" → `Empty list for tabId 4, falling back to tabId=1`, `Category fallback triggered`, empty state + Retry. No crash |
| 24 | Memory | `dumpsys meminfo` | PSS ~40 MB after catalogue load, no growth over the run |
| 25 | Process death | `am force-stop` + relaunch | Cold start to Home, no state corruption |

## New findings

### N-32 — P1 — Browse screen is a dead end: back exits the app, the nav bar is covered

**Device evidence.** `flixvora://browse?tab=4&label=Music` → `FlixBrowseScreen` (`Music`, `Nothing
here yet`, `This section has no titles right now.`, `Retry`).

* `KEYCODE_BACK` → screen unchanged (still `Music`). A second back does not leave it either.
* Tap `Home` (43,764) → nothing visible. Tap `Me` (436,764) → nothing visible.
* Tap the browse back arrow (48,60) → `closeBrowse()` runs and the **Me** screen appears — proving the
  nav taps did register and only changed the tab *underneath* the browse screen.

**Cause.**
`app/src/main/java/com/flixvora/FlixvoraApp.kt:60` — `BackHandler` delegates to `handleBack()`.
`app/src/main/java/com/flixvora/ui/state/FlixvoraViewModel.kt:1271` — `handleBack()` has no branch for
`browseTabId != null`, so it falls through to the double-back-exit toast.
`app/src/main/java/com/flixvora/ui/state/FlixvoraViewModel.kt:783` — `selectTab()` never clears
`browseTabId`.
`app/src/main/java/com/flixvora/FlixvoraApp.kt:334` — `uiState.browseTabId != null -> FlixBrowseScreen(...)`
keeps rendering on top of the tab content.

**Reachable from.** Widget quick actions (`flixvora://browse?...`, `FlixvoraApp.kt:102`) and the Home
category chips (`FlixvoraApp.kt:445` → `openBrowse`).

**Behaviour wanted.** Back on the browse screen calls `closeBrowse()`. Selecting any bottom-nav tab
clears `browseTabId` so the tab is visible immediately. The screen must never be exit-only-via-arrow.

### N-33 — P2 — Browse screen's Back / Filters buttons are absent from the accessibility tree

Same session, `uiautomator dump` of `FlixBrowseScreen` returned only: `Music`, `Nothing here yet`,
`This section has no titles right now.`, `Retry`, plus the five nav labels. The `ArrowBack` and
`Tune` `IconButton`s (`FlixBrowseScreen.kt:105`, `:113`) were not exposed even though both set
`contentDescription`. A TalkBack user cannot leave the screen (see N-32: back exits the app).

Needs one more look on hardware before fixing — the nodes may be merged into a parent that drops the
description. Recorded so it is not lost.

### N-34 — P2 — `https://flixvora.app/...` links never open the app

`AndroidManifest.xml:66-79` declares https filters for `moviebox.*` and `flixvora.app` with
`android:autoVerify="false"` and no `assetlinks.json`. On Android 12+ an unverified https link goes to
the browser: `START ... dat=https://flixvora.app/... cmp=com.android.fakesystemapp/.browser.StubBrowserActivity`.
Verified with and without `-c android.intent.category.BROWSABLE`.

**Behaviour wanted.** Either make them real app links (`autoVerify="true"` + hosted
`.well-known/assetlinks.json`) or drop the https filters so the manifest stops promising something the
system will not honour.

### N-35 — P3 — Quick-action deep links also fire a redundant title lookup

`app/src/main/java/com/flixvora/MainActivity.kt:87` — `extractTitleId()` falls back to
`uri.lastPathSegment` for every scheme, so `flixvora://shorts` yields `titleId = "shorts"` and
`FlixvoraApp.kt:76` calls `viewModel.openDeepLinkedTitle("shorts")` on top of the route effect.
`openDeepLinkedTitle` (`FlixvoraViewModel.kt:1306`) finds no catalogue match and goes to
`repository.getDetail("shorts")`.

**Not yet observed on the wire.** After `flixvora://shorts` the proxy log showed only
`/api-proxy/wefeed-mobile-bff/post/list-trending/sport?page=1`, no `subject-api/get?subjectId=shorts`.
Either the repository rejects the id before the call or the request lost the race with the log window.
Confirm before changing anything — the fix is cheap either way.

**Behaviour wanted.** Only take `lastPathSegment` when the host is `detail` (or the path starts with
`title/`); every other host returns `null`.

### N-36 — P3 — Hero meta prints a literal dash for a missing rating

Device: `- · ONA` and `- · TV` under the hero title, on every rotation.

`app/src/main/java/com/flixvora/data/DataBridge.kt:91` — `val rating = movie.rating?.takeIf { it.isNotBlank() } ?: "-"`
fabricates a dash, and `app/src/main/java/com/flixvora/ui/design/FlixComponents.kt:349` only filters
`null`, so the dash survives `joinToString(" · ")`. The second segment is the title *type*
(`ONA`, `TV`) arriving through `genres.firstOrNull()`, which reads as a genre.

**Behaviour wanted.** Keep the rating empty when unknown and drop empty segments from the meta line;
the meta should never start with a separator or a dash.

### N-37 — P3 — Poster meta prints `0 · -` for titles with no year and no rating

`app/src/main/java/com/flixvora/ui/design/FlixComponents.kt:156` —
`listOf(item.year.toString(), item.rating).filter { it.isNotBlank() }`. `year` is a non-null `Int`, so
`0` is printed as a year and the fabricated `"-"` rating passes the blank check. The hero at line 349
already does this correctly (`year.takeIf { it > 0 }`).

**Behaviour wanted.** Same rule as the hero: skip year `0` and skip `"-"`.

### N-38 — P3 — Episode rows and queued downloads show `0 MB`

Device: episode row reads `24 min · 0 MB`.

* `app/src/main/java/com/flixvora/ui/screens/FlixDetailScreen.kt:617` —
  `listOf(episode.duration, ByteSize.fromMb(episode.sizeMb))`
* `app/src/main/java/com/flixvora/ui/screens/FlixDownloadsScreen.kt:444` — same pattern for tasks
* `app/src/main/java/com/flixvora/ui/state/FlixvoraViewModel.kt:1388` — `enqueueDownload(..., sizeMb: Int = 0)`

`ByteSize.fromMb(0)` returns `"0 MB"` (`core/ByteSize.kt:16`), which is not blank, so the filter keeps
it.

**Behaviour wanted.** Treat `0` as "unknown" and omit the size segment; only show a size once one is
known.

### N-39 — P3 — Season header repeats the episode count

Device: `Season 1 · 9 Episodes` on the left and `9 episodes` on the right of the same header.

`app/src/main/java/com/flixvora/data/DataBridge.kt:66` builds the label with the count, and
`app/src/main/java/com/flixvora/ui/screens/FlixDetailScreen.kt:333` adds
`"${season?.episodes?.size ?: 0} episodes"` as the action label when the season summary is blank.

**Behaviour wanted.** Drop the trailing count when the label already carries it (or build the label
without the count and let the header own it).

### N-40 — P2 — Player screen exposes no accessibility nodes

While a stream was playing, the player window dumped as 15 unlabeled containers: no text, no
`content-desc`, nothing focusable. `app/src/main/java/com/flixvora/ui/components/FlixPlayerOverlay.kt`
has 7 `contentDescription = null` icons (play/pause, seek, subtitles, speed, back), and the same
pattern repeats in `VideoPlayerOverlay.kt` (5).

A TalkBack user cannot tell what is playing, pause it, seek, or leave the player.

**Behaviour wanted.** Label every transport and menu control; expose the title and the position as
text so the screen is not an empty rectangle.

### N-41 — P3 — Hero carousel auto-advances forever and ignores reduced motion

`app/src/main/java/com/flixvora/ui/design/FlixComponents.kt:300-310` —

```kotlin
LaunchedEffect(items.size) {
    if (items.size > 1) while (true) {
        delay(FlixMotion.heroAdvanceMs)
        pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
    }
}
```

Side effects observed: `uiautomator dump` on Home timed out repeatedly while the carousel was running
(the tool waits for an idle window and the pager never idles), and the carousel keeps moving for users
who turned animations off or who are using TalkBack.

**Behaviour wanted.** Skip the loop when the animator scale is 0 or accessibility is on, and stop
after the last page (or pause on touch/focus).

### N-42 — P1 — The player ignores every touch, so the controls can never come back

Reproduced on the same image with the current debug build. After the three-second auto-hide, none of
the player's touch gestures do anything:

* `input tap 240 400` (video area) then `screencap` in the same shell command (≈1 s later): frame
  shows no chrome at all, and the accessibility node `Playing <title>. Double tap to show controls`
  is still the only thing on the surface.
* `input swipe 240 400 240 400 1200` (long press → boost): no boost badge, no controls.
* A tap in the letterbox (240, 650) and a tap on the centre: same.

Taps work everywhere else in the same session (bottom nav, hero `Play`, chips, detail rows), so the
input pipeline itself is fine. The overlay puts `pointerInput { detectTapGestures(...) }` on the
outer `Box` (`FlixPlayerOverlay.kt:420`) while the full-screen `AndroidView(PlayerView)`
(`:634`) is a child of that same `Box`; the interop view is hit first and consumes the event, so
`onTap` / `onDoubleTap` / `onLongPress` never run. The controls stay hidden until the user leaves the
player, which makes pause, seek, subtitles and the lock button unreachable by touch.

**Behaviour wanted.** Taps, double-taps and long-press reach the overlay gesture layer wherever the
video sits, and the control layers (declared above it) keep their own taps.

**Confirmed with a temporary probe.** `awaitPointerEventScope` logging on the parent `Box` shows
`parent Press consumed=true` and no `onTap`, i.e. the down reaches the parent already consumed by the
`PlayerView` child. With the handlers moved to a transparent `Box` declared above the video, the same
tap logs `onTap controlsVisible=false -> true` and the next dump contains `Close player`, `Play`,
`[Rewind 10 seconds]`, `[Forward 10 seconds]`, `[Subtitles]`, `[Quality]`, `[Playback speed]`,
`[Lock controls]`. Probe and logging removed afterwards.

**Emulator caveat.** On this ATD image the control chrome never shows up in a `screencap` even when
`showControls` is true and the nodes are in the accessibility tree, while the `SubtitleView` inside
`PlayerView` does draw. That points at surface compositing in the emulator, not at the app, so the
visual half of this fix needs a hardware check.

### N-43 — P3 — Player top bar prints `0 · 1080p` for an unknown year

`uiautomator dump` of the player while the controls were up: `0 · 1080p` under the title
(`FlixvoraViewModel.kt:2080`, `subtitle = "${'$'}{item.year} · ${'$'}{best.quality}"`). Same placeholder
class as N-36/N-37, one call site that the earlier sweep missed.

**Behaviour wanted.** The line reads `1080p` when the catalogue has no year, and still
`2023 · 1080p` when it does.

## Verified working (no action)

* Cold start to Home, five bottom-nav tabs, Live TV channel list with guide fallback, Watchlist and
  Downloads empty states, Me dashboard, detail screen with seasons and episodes, playback of a real
  stream through ExoPlayer, rotation, deep links on all three custom schemes, widget broadcast
  receivers, WorkManager job registration, local proxy on port 3000, graceful degradation when the
  upstream answers 403 (region block), memory ~40 MB PSS.
* Copy fixed in earlier passes still holds on device: `0 titles saved`, `0 MB of 8 GB`, `9 Episodes`,
  `24 min`, `860 CHANNELS`.

## Not tested on this image

Needs a device with KVM or real hardware, listed so they are not mistaken for passes:

* Downloads: enqueue, pause/resume, cancel, delete, storage guard, Wi-Fi-only gate, notification
  actions. (The Downloads tab and its empty state were reached; the enqueue path was not.)
* Kids Safe profile filtering end to end (feeds, search, browse, detail gate, deep links).
* Search: typing, debounce, no-result state, cancellation of a superseded query.
* Settings: cache clear, diagnostics, playback preferences.
* Watch party, Shorts player, subtitle/quality/speed menus, seek, background audio mode and its
  media notification (`PlaybackMediaSessionService` only runs in audio-only mode).
* Picture-in-picture (feature missing from the ATD image).
* App widget rendering (the ATD image has no launcher — only the receivers were exercised).
* Process death mid-download, low storage, airplane mode, Bluetooth audio route change.

## Suggested order for the fix pass

1. N-32 (trap), then N-34 and N-40 (P2), then N-33 once re-verified.
2. N-35 … N-41 as one copy/formatting sweep — they touch five files and no logic.
