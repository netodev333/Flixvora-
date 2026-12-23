# Flixvora — agent notes

## Toolchain (local sandbox)

- JDK 21: `/workspace/jdk21` (`export JAVA_HOME=/workspace/jdk21`)
- Android SDK: `/workspace/android-sdk` (cmdline-tools latest, platform-tools, platforms;android-36 + android-36.1, build-tools;36.0.0)
- Build: `export ANDROID_HOME=/workspace/android-sdk && ./gradlew :app:assembleRelease --console=plain`
- Release build takes ~4 min cold, ~3 min warm; run it in the background and poll the log.
- Signing: `key.properties` + `release-key.jks` at repo root (both gitignored). Regenerating the keystore changes the APK signature, so existing installs would need an uninstall first.

## Architecture

- `MainActivity` → `FlixvoraApp` (tab shell + `NavigationBar`) → per-tab screens in `ui/screens`.
- Catalogue state lives in `ui/state/FlixvoraViewModel` (`FlixvoraUiState.safeCatalog`, `searchResults`, `progressByTitle`, `isLoading`, `loadError`). Screens are stateless.
- `MediaTitle` is in `data/Models.kt`.
- Design system: `ui/design/FlixDesign.kt` (tokens) + `ui/design/FlixComponents.kt` (poster/landscape cards, media row, chips, hero carousel, state message, skeletons). New UI should use these instead of ad-hoc colours and sizes.
- Home is `ui/screens/FlixHomeScreen.kt`; the older `HomeScreen` composables are still present and unused by the tab shell.

## Conventions

- Version bumps go in `version.properties` (`versionName` / `versionCode`).
- `ui/screens/MovieScreens.kt` is very large (~6k lines); prefer adding new files over editing it.

## v12.3 structure (real-data port)
- Screens: FlixHomeScreen, FlixSearchScreen, FlixDetailScreen, FlixDownloadsScreen, FlixHistoryScreen, FlixRewardsScreen, FlixMeScreen, FlixWatchlistScreen, LiveTvScreen, TvLeanbackScreen.
- Player: ui/components/FlixPlayerOverlay.kt (ExoPlayer + sheets: episodes/subtitles/quality/speed, next-episode autoplay, resume).
- Legacy: MovieScreens/HomeScreen/DetailScreen/MeProfileScreen/WatchlistDownloadsScreens/OttHub/Discover/Settings/ManageCategories/MovieBoxUI/ExtraSections/CommonComponents/DetailExtras and MovieViewModel were deleted in v12.3; do not reintroduce.
- Data: all screens read the live catalogue, Room history (historyRows) and DownloadService snapshots; no mock data.

## v12.4 (settings, parental lock, player tracks, cast, download fixes)
- Settings: `ui/screens/FlixSettingsScreen.kt` (playback quality, subtitle language/size, data saver, autoplay, background audio, TV mode, download quality, real cache size + clear, accent theme, profiles + PIN, about). Opened from Me → Settings; overlay entry `AppOverlay.SETTINGS`.
- Parental PIN: stored as SHA-256 in `PreferencesManager.parentalPinHash`; `setParentalPin` / `removeParentalPin` / `verifyPinAndUnlock`; gates the Adult profile and leaving the Kids profile. `unlockedProfiles` remembers unlocked profiles.
- Player: audio/subtitle track pickers read the live `Player.currentTracks`; resume prompt >= 60 s; double-tap seeks +/-10 s; long-press 2x for 5 s; subtitle size from prefs applied via `CaptionStyleCompat` + `setFixedTextSize`.
- Cast: `ui/components/CastButton.kt` (`MediaRouteButton`) on Home and in the player; requires `CastContext` init in MainActivity (already present).
- Downloads: UI `DownloadStatus.FAILED` with retry, `failureReason`; `DownloadService.resolveLocalFile` powers offline playback via `playDownloaded`; Wi-Fi-only enforced in `runPump` with `NET_CAPABILITY_NOT_METERED`; storage policy persisted (`storageWifiOnly`, `storageAutoDeleteWatched`).
- Real connectivity: `ConnectivityManager.registerDefaultNetworkCallback` replaces the old simulated offline toggle (do not reintroduce a fake network switch).
- Removed in v12.4: `SampleCatalog.kt`, `DetailViewModel`, `HomeViewModel`, `PlayerViewModel`, `SettingsViewModel`, `ChunkedDownloadSection.kt`, `SmartStorageSheet.kt`.
- Home loads nine server tabs (2,5,8,18,13,28,23,3,4); search keeps recent queries in prefs.

## v12.5 (shorts, sports, browse, notifications, widgets, i18n)
- Shorts: `ui/screens/FlixShortsScreen.kt` — vertical pager over `post/list-trending/sport`; one shared ExoPlayer (play/pause on page change); like via `post/like`; optional linked title opens detail. State: `shorts`, `shortsLoading`, `shortsError`, `loadShorts()`.
- Sports: `ui/screens/FlixSportsScreen.kt` — `sport/match-list`, `sport/match-range-list`, `sport/news-list`. A match carries `playPath`, not a media URL; `MovieRepository.resolveSportStream()` signs it through the local proxy (`127.0.0.1:3000/api-proxy/...`) and the first `.m3u8/.mp4/.flv` in the answer is played. `playSportMatch()` builds the live session.
- Browse: `ui/screens/FlixBrowseScreen.kt` — infinite-scroll grid for tab ids 4 (Music), 3 (Education), 13 (Short dramas), 23 (Kids); `openBrowse(tab, label)`.
- Inbox: `ui/screens/FlixNotificationsScreen.kt` (`message/list`, read/unread), unread badge and bell on Home, `refreshUnreadCount()`.
- Notifications: `notify/FlixNotifier.kt` + `notify/NotificationSyncWorker.kt` (6-hour WorkManager poll, dedupes on `PreferencesManager.lastNotifiedMessageId`). The API has no push registration endpoint, so this is local polling of the inbox — do not describe it as server push. `FlixvoraApplication` creates the channel and schedules the worker; toggle in Settings.
- Widgets: `widget/ContinueWatchingWidgetProvider` (+ `RemoteViewsService` reading Room history, posters fetched as bitmaps) and `QuickLaunchWidgetProvider` (`flixvora://browse?tab=1|8|5`, `flixvora://downloads`). Deep-link routes handled in `MainActivity.extractRoute` → `FlixvoraApp(deepLinkRoute=…)`.
- Paging (v14.2): a content chip on Home and the Anime / Web Series tabs show the whole catalogue, not one page. `setCategory()` pages with `categoryHasMore` / `categoryLoadingMore` / `categoryPage`; `loadMoreCategory()` merges through `core/CategoryPaging.merge`, which counts *new ids* — the proxy repeats subjects across pages, so a page that adds nothing is what stops the scroll.
- Download audio (v14.2): `AudioTrackMetadata.dubResourceId` comes from `MovieSubject.resourceDetectors`; a dub is a separate play-info subject, so `resolveDownloadStream()` and `loadDownloadQualities()` must both route through the dub's resource id instead of filtering the original's ladder.
- Tapping a title (v14.2): `openDetail()` clears `browseTabId` (the browse list is drawn above the tabs and used to hide the detail it opened), and `openDetailById()` resolves ids from every list — search hits that were not on the home feed used to open nothing.
- Content scope (v14.3): only `Movies` (catalogue tab 1), `Anime` (tab 8) and `Web Series` (tab 5, formerly "TV Shows"). Live TV, Sports, Leagues, Shorts, music queue and TV mode were deleted — do not reintroduce those tabs, screens or overlays. Bottom bar = Movies | Downloads | Me (Anime and Web Series are home chips only, not nav tabs); centre sheet = Search, Downloads, My list, History, Settings.
- Home chips (v14.3): `Trending`, `Movies`, `Anime`, `Web Series` each render the same `HeroDeck` plus a paged `LazyVerticalGrid` of the whole catalogue, so every chip looks like a full tab. `CategoryGrid` keys its `LazyGridState` by chip name; without that a new chip inherits the previous scroll and fires `onLoadMore` instantly.
- Motion (v14.3): `FlixMotion.bouncySpring` / `bouncySnap` are the only springs to use. `Modifier.bounceClickable` (design/Bounce.kt) is the press feedback for tappable surfaces, `BouncyEnter` wraps the screen slot in FlixvoraApp so overlays, detail, browse and tabs all replay one entrance, and `bouncySelectedScale` drives active chips and nav icons.
- Category chips (v14.5): every Home chip is strict — Movies shows only `MediaCategory.MOVIE`, Anime only `ANIME`, Web Series only `SERIES`, and only Trending shows everything. The rule lives in `core/CategoryFilter`; apply it in the ViewModel *and* in the grid, and pass the chip as the `hint` to `DataBridge.movieSubjectToMediaTitle` so tab 8 payloads classify as anime. Because a tab mixes kinds, `loadMoreCategory` walks up to `MAX_PAGES_PER_SCROLL` pages per scroll so a fully-filtered page does not end the feed.
- Frosted bars (v14.9): `ui/design/FlixBlur.kt` wraps haze. `LocalFlixHaze` is non-null only while a main tab is on screen (no overlay, detail, browse or player), and then the Home tab pill (`PillTabs(frosted = true)`) and `ShufflerNavBar` blur the feed behind them through `Modifier.flixFrosted`, while the tab screens mark their scroll container with `Modifier.flixBlurSource`. The shell drops the bottom inset and publishes `LocalBottomBarSpace` so lists pad their last item past the floating bar. Every other bar stays solid: Settings and its sub-screens, search, history, detail and the player never provide the state. Below Android 12 haze falls back to a near-opaque tint, so a bar is never see-through. The Home top bar is an overlay: the feed reserves `HomeTopBarSpace` (64dp) as content padding so titles start below it and scroll under it.
- Glass surfaces (v14.8): every bar, chip, sheet, dialog and card uses `ui/design/FlixGlass.kt` — `Modifier.glassPanel` for raised surfaces (bars, sheets, dialogs, snackbar), `glassControl` for small ones (icon buttons, chips, fields), `glassAccent` for accent-tinted chips. The base fill is `FlixColor.bg` at full alpha: glass here means tint + sheen + hairline on an opaque surface, never a see-through or blurred bar, and `glassAccent` blends with `lerp` instead of drawing the accent at low alpha. There is deliberately no `scrim`/alpha knob — v14.6 and v14.7 both shipped translucent bars and both read as a see-through panel over the feed. Put `elevation` only on the handful of bars and sheets; list rows must stay shadow-free.
- First launch (v14.5): `FlixIntroScreen` shows while `uiState.introSeen` is false; `completeIntro()` writes `PreferencesManager.introSeen`. The intro is drawn after the Scaffold (so it covers the nav bar), swallows taps, and reads pager offsets inside `graphicsLayer` so dragging never recomposes the art.
- Performance (v14.4): never compute list projections inside a composable body — `FlixvoraUiState.safeCatalog` / `safeCategoryItems` / `safeDownloads` etc. are memoised per state instance through `cached()`, so a `_uiState.update` invalidates them and recomposition does not. Rebuilding the catalogue list per frame was the main cause of grid scroll jank. UI models in `data/Models.kt` are `@Immutable` so cards skip recomposition; keep that annotation on anything passed into a lazy item. `Modifier.bounceClickable` only attaches a `graphicsLayer` while the press animation is running, and the hero deck reads `dragX` inside `graphicsLayer` blocks — do not move those reads back into composition. `androidx.profileinstaller` is a dependency so the shipped baseline profile is actually installed outside Play.
- Update UI (v14.3): `ui/components/UpdateUi.kt` (`FlixUpdateCard`) is the single update surface, used by both Me and Settings > About. It reads `AppUpdateState` directly — do not re-add ad-hoc rows that only print a version string.
- Live TV: the catalogue returns channel metadata and stream URLs only; there is no programme-guide endpoint. `DataBridge.tvChannelToLiveChannel` therefore leaves now/next blank and the screen shows an explicit "guide not published" state. Country chips come from `live/tv-country-list` (`selectTvCountry`). Do not synthesise programme titles.
- i18n: `AppCompatDelegate.setApplicationLocales` + `autoStoreLocales` metadata, `values-hi` for nav/widget strings, language picker in Settings (`setAppLanguage`). Only nav, settings and widget strings are localised so far — the rest of the UI is still English literals.

## v12.6 (rankings, leagues, top clips, audio mode, extra widgets)
- Rankings: `ui/screens/FlixRankScreen.kt` + `AppOverlay.RANK` (Me → Rankings). Data from `tab/ranking-list` via `getRankingCategories()` / `getRankingList(type, page)`; state `rankCategories`, `rankItems`, `rankLoading`, `rankError`, `rankCategoryType`, `loadRank()`, `selectRankCategory()`.
- Leagues: `ui/screens/FlixLeaguesScreen.kt` + `AppOverlay.LEAGUES` (Sports → Leagues). Groups the live match feed by league and filters client-side. There is no standings endpoint (`sport/standings`, `sport/season-detail` both 404 on the public API) and the match payload carries no score/goal fields, so no league table is computed — do not invent scores.
- Shorts: "For you" / "Top clips" toggle sorts the loaded feed by `likeCount` (client-side UGC ranking; there is no `ugc/ranking` endpoint).
- Player: audio-only tracks (`Tracks` has no video group) swap the `PlayerView` for poster artwork + music badge, so music subjects play in the normal detail/player flow.
- Widgets: `SportScheduleWidgetProvider` (fixtures) + `TrendingWidgetProvider` (shorts feed) read the text snapshots that `widget/WidgetSnapshots.kt` writes whenever `loadSports()` / `loadShorts()` succeed. Widgets never hit the network themselves.
- Verified missing on the public API (probed with the app's own signing, `X-Sign-Version: 2.0`): `room/*`, `hashtag/*`, `edu/course*`, `ugc/ranking`, `feedback/*`, `sport/standings`, `sport/season-detail` → 404 (only `sport/match-list`, `sport/match-range-list`, `sport/match-detail`, `tab/ranking-list`, `tab-operating`, `comment/list`, `live/tv-*-list` answer). MovieBox's `classes.dex` is shell-packed (no endpoint strings recoverable), so live rooms, Wi-Fi transfer, mini-games, hashtag pages, feedback forms and course lists stay unimplemented rather than faked.

## v12.7 (closing the partial screens)
- Browse filters: `FlixBrowseScreen` has a Tune action opening a sheet with sort (Recommended / Top rated / Newest), genre and year chips. Options are derived from the loaded rows and filtering is client-side because `subject-api/filter-items` returns only option metadata and there is no filtered-list endpoint on the public API. Empty result shows a "Clear filters" state.
- Shorts: search field filters loaded clips by title/author; comment button opens a sheet over `commentsByTitle`, loading through `loadCommentsFor(titleId)` and posting with the existing `addComment`. Posts without a `subjectId` cannot take comments (the API is title-scoped) and say so.
- Sports: tapping a match opens a detail sheet (league, teams, kick-off, status, start time) with a Watch action; scores still do not exist in the feed.
- Detail: cast line opens a "Cast and crew" sheet listing every `CastMember` with role.
- Downloads: the Completed tab is sorted by title and renders a series header ("N episodes · X MB") per `titleId`.
- Inbox: tapping a message opens an in-app detail sheet (title, body, time) with an explicit "Open link" action.
- Settings: "Privacy and data" section shows watch-history and download counts with Clear actions wired to `clearHistory`, `clearDownloads`, `clearRecentSearches`.
- Still open by choice: floating audio mini-player (`audio/float`) needs service-backed playback, and the login country picker (`loginapi/select_country`) would change the catalogue region — both deferred, not faked.

## v12.8 (last two partials)
- Floating audio player is now real. `playback/BackgroundAudio.kt` binds a Media3 `MediaController` to the existing `service/PlaybackMediaSessionService` (foreground type mediaPlayback, manifest already declared it), so audio keeps playing with the system media notification after the overlay closes. `FlixPlayerOverlay` shows "Keep playing in the background" in audio mode; `minimizeToBackgroundAudio()` starts the service player, drops `activePlayerSession` and clears `selectedDetail` so the nav bar and `PersistentMiniPlayerBar` become visible. `toggleMiniPlayerPlay` / `expandMiniPlayer` / `closeMiniPlayer` now drive the controller instead of flipping a boolean.
- CDN headers: `MediaItem` cannot carry HTTP headers, so `playback/StreamHeaderRegistry` maps stream URL -> headers and the service resolves them per request with `ResolvingDataSource.Factory` over `DefaultHttpDataSource`. Without this, protected streams 403 inside the service player.
- Country picker: `data/Countries.kt` holds ISO + dial code options; Settings "Country and dial code" opens a sheet. `setCountry()` saves `prefs.tvCountryIso` and `prefs.countryCode`, then reloads the Live TV catalogue for that ISO. `loadChannels()` no longer hardcodes "IN".
- Still impossible with this backend: `sport/standings` and `sport/season_detail` (both 404, and the match feed carries no scores), so no table or season page is drawn rather than inventing numbers.

## Endpoint inventory (probed against live api.inmoviebox.com, 2026-11)
Probe rule: signed request; **403 = route exists** (region-gated), **404 = route absent**. The base APK is packed
(`assets/IFVjuYd`, stub dex has only 4 classes), so "decompile the app" cannot yield routes — probing the live API can.

**Exist (403) and are now wired:**
- `subject-api/staff-info` -> `ExtendedApi.getStaffInfo` -> `MovieRepository.getStaffInfo` -> `loadStaffFor()` -> detail cast sheet (falls back to local cast when empty)
- `sport/match-detail` -> `getMatchDetail` -> `getMatchDetail` -> `loadMatchDetail()` -> sports sheet extra rows
- `subject-api/season-info`, `season-info/v2`, `search-rank/v2`, `top-rec`, `get-ext-captions`, `ugc/video/first-by-subject`, `ugc/collection/download-list`, `ugc/video/download`, `sniff/config`, `user-api/profile/v2`, `user-api/login|register|logout|get-sms-code|modify`, `subject-api/search/v2`, `trending/v2` (POST)

**Absent (404) even after variant probing** — nothing to wire, no decompile source exists for them:
`sport/standings`, `sport/table`, `sport/league-table`, `sport/season-list`, `sport/season`, `sport/team-list`,
`sport/league-detail`, `subject-api/staff`, `subject-api/credits`, `subject-api/cast`, `post/search*`, `ugc/search*`,
`message/detail`, `user-api/watch-option`, `live/tv-channel-detail`, `upload/sts-token/v2`.
Scores/standings therefore stay client-derived; the sports sheet says so instead of inventing numbers.

**Parsing:** `data/parse/JsonDigger` walks whatever nesting the untyped routes return (objects + arrays, depth 6),
so an unknown schema degrades to "no rows", never to a crash.

## MovieBox base APK: why there is no full source
Attempted 2026-11. Findings so the question is not re-opened:
- Stub `classes.dex` = 4 classes / 212 strings; real code is the encrypted asset `assets/IFVjuYd`.
- Payload header: `indl01` + hdrLen(24) + CRC32 `0x3c5c1` + encLen 8,351,168 + plainLen 17,509,862; entropy 7.99 -> real crypto, not just compression.
- Entry point: `uvj.ucxx.mb.FNGpGGx.al(ClassLoader, ApplicationInfo, String, String)` is **native**; native names are Base64+16-byte-key XOR strings (decoder is control-flow flattened and also calls native `b2b`).
- Native libs `libpglarmor.so`, `libtobEmbedPagEncrypt.so`, `libbuffer_pgl.so`, `libhxpatch.so` -> commercial packer (Tencent-family), decryption key lives in arm64 code, not in Java.
- No `/dev/kvm`, no `emulator` or system image in this container -> cannot boot an Android target for frida, so runtime dex dumping is out of reach here.
- What the visible (mod) layer does expose: `hx.source.Endpoints` with 10 routes, all probed 403 (live): `subject-api/bottom-tab`, `tab-operating-page`, `subject-api/play-info/v2`, `subject-api/resource`, `subject-api/resource/v2`, `subject-api/resource-position`, `subject-api/resource-position/v2`, `user-api/profile`, `vip/member/detail`, `activity/marketing/sku-promotion`.
- The last four routes from that list are now wired (v13.0); see the section below.

## v13.0 (closing the endpoint registry)
Every route the mod layer exposed is now wired. All four answer 403 in this region, so each one
degrades to an explicit empty state instead of a fake row:

- **VIP** — `vip/member/detail` -> `ExtendedApi.getVipMemberDetail` -> `MovieRepository.getVipStatus()`
  (JsonDigger picks the richest object that mentions a level/benefit list) -> `uiState.vipStatus` +
  `loadVipStatus()` -> expandable VIP card at the top of Me. A member sees level and expiry; a
  gated 403 renders "not available" and points at Offers. No price is computed and no purchase
  is offered.
- **Offers** — `activity/marketing/sku-promotion` -> `getSkuPromotions` -> `getPromotions()`
  -> `uiState.promotions` + `loadPromotions()` -> `ui/screens/FlixOffersScreen.kt` (`AppOverlay.OFFERS`,
  entry: Me -> "Offers & promotions"). Prices stay the catalogue's own display strings
  (`priceText` handles a bare number, a string, or an `{amount, currency}` object); tapping a plan
  expands its published detail and states that checkout is not part of this build.
- **Home tabs** — `subject-api/bottom-tab` -> `getBottomTabs` -> `getAppTabs()` -> `uiState.appTabs`
  + `loadAppTabs()` (once, at startup) -> an "Explore" chip row on Home whose chips open
  `openBrowse(tabId, name)`. Chips whose names match the built-in category filters are skipped so
  the strip cannot duplicate itself; an empty answer keeps the built-in strip.
- **Tab pages** — `tab-operating-page` -> `getTabOperatingPage` is the paged variant of the same
  feed. `getTabOperatingModules(tabId, page)` still prefers the typed `tab-operating` route and only
  digs rows out of the untyped page variant when the typed route produced no modules.

Parsing rule kept from v12.9: untyped payloads go through `JsonDigger`, so an unknown schema
degrades to "no rows", never a crash. Nothing above invents a price, a score or a title.

## v13.3 pass 2 — build/test commands and where the findings live

- Build: `./gradlew --offline assembleDebug` (JDK 21, offline works, ~1 min cold).
- Tests: `./gradlew --offline testDebugUnitTest`; results in
  `app/build/test-results/testDebugUnitTest/*.xml`. 27 classes, 142 tests, all green.
- JDK: this machine has no `java` on PATH; export `JAVA_HOME` from the REA toolchain
  (`/workspace/project/rea/tools/jdk/jdk-25*`) and `ANDROID_HOME=/workspace/android-sdk`
  before running Gradle. There is no `/dev/kvm`; see "pass 6" below for the software-emulator
  recipe that does work.
- Pass 3 (casting, server readiness, read-time profile filtering): `bug-audit/10-pass3-findings.md`.
- Pass 4 (P2 sweep — widget posters, search paging, catalog pool, Wi-Fi-parked downloads,
  repeated deep links): `bug-audit/11-pass4-p2.md`.
- Pass 5 (P3 polish — plurals, byte sizes, watch time, continue-watching order):
  `bug-audit/12-pass5-p3.md`. Known gap: 42 toasts in the ViewModel are still hardcoded English.
- Findings from the second audit pass: `bug-audit/09-pass2-findings.md` (N-01…N-16, each with
  the evidence, the fix and the covering test). Pass 1 stays in `bug-audit/00-BUG-LIST.md`.
- New pure-logic homes (all unit tested, no Android deps): `core/ProfileVisibility` (one rule
  for every surface), `core/LruResponseCache` + `core/DiskResponseCache`, `core/PinPolicy`,
  `core/DownloadMath`, `core/UpstreamErrorPolicy`, `core/ServerLifecycle`, `core/CastMediaPolicy`.
- Rule of thumb for this repo: if a filter or a derived value is needed in more than one place,
  put it in `core/` and test it there. The profile rule drifted in three copies and leaked
  restricted titles into a Kids profile.

## v13.3 pass 6 — running the app without KVM

There is no `/dev/kvm`, so a Google-APIs image never finishes booting (`system_server` ANRs, black
window). What works:

```bash
export ANDROID_HOME=/workspace/android-sdk
export JAVA_HOME=/workspace/project/rea/tools/jdk/jdk-25.0.5.1+2
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "system-images;android-33;aosp_atd;x86_64"
echo no | $ANDROID_HOME/cmdline-tools/latest/bin/avdmanager create avd -n flixvora33 \
  -k "system-images;android-33;aosp_atd;x86_64" -d pixel_2
# then append to ~/.android/avd/flixvora33.avd/config.ini:
#   hw.lcd.width=720  hw.lcd.height=1280  hw.lcd.density=320
#   hw.ramSize=2048   hw.cpu.ncore=4      hw.keyboard=yes
$ANDROID_HOME/emulator/emulator -avd flixvora33 -no-window -no-audio -no-boot-anim \
  -no-snapshot -accel off -gpu swiftshader_indirect -memory 2048 -cores 4
```

- AOSP ATD (`aosp_atd`) boots in ~5.5 min; the Google-APIs image does not boot at all here.
- `screencap` returns black on this GPU path. Read screens with
  `adb shell uiautomator dump /sdcard/u.xml && adb shell cat /sdcard/u.xml` — the text and
  `content-desc` nodes are the reliable view, and a node missing from that tree is an a11y bug.
- Kill the animations first: `settings put global {window,transition,animator}_duration_scale 0`,
  `wm size 480x800`, `wm density 240`.
- The app ANRs constantly on TCG. Check `/data/anr/anr_*` before believing it: if the main thread is
  `Runnable` inside Compose frame work, it is the emulator. If it is parked in I/O or a lock, it is
  the app.
- `pm list features` on ATD has no `picture_in_picture` and the image has no launcher, so PiP and
  widget rendering cannot be tested here. Everything else can.
- Pass 6 findings (N-32…N-41): `bug-audit/13-device-pass-android13.md`.

## v13.3 pass 15 — downloads + player (device notes)

- The catalogue does reach this sandbox: the app proxies through `127.0.0.1:3000`, so a real HLS
  download can be exercised on the emulator. `adb shell "od -An -tx1 -N4 <file>"` is the cheap way
  to check a downloaded file is real media (`47` = MPEG-TS sync byte).
- `screencap` is black here, so verify UI through `uiautomator dump /sdcard/x.xml`. Player controls
  auto-hide after 3 s and the dump takes longer than that: pause first (tap → tap centre) so the
  bars stay up, then dump.
- Under TCG the app ANRs whenever the main thread is `Runnable` inside Compose
  (`GraphicsLayer.setOutline` and friends). Confirm with `/data/anr/anr_*` (`adb root` first) before
  blaming app code; press *Wait*, not *Close app*, and space the `input tap` calls ~10 s apart.
- Downloads land in `/sdcard/Android/data/com.flixvora.app/files/Movies/Flixvora` (the public
  `Movies/Flixvora` attempt fails without a storage permission) and the queue is
  `files/download_queue.json` via `run-as`.
- Pass 15 findings (D-01…D-13, P-01…P-05): `bug-audit/15-downloads-and-player.md`.

## v13.3 pass 16 — download completion fix (device-verified)

- Launch is `com.flixvora.MainActivity` (`com.flixvora.app/com.flixvora.MainActivity`); the old
  `com.flixvora.app.MainActivity` in notes is wrong and gives "Activity class does not exist".
- The "downloaded 100%, then Failed" report reproduced as `SocketTimeoutException` inside
  `fetchText` (media playlist). One timeout used to fail the whole task; playlist reads now retry,
  segments retry 4×, 4xx short-circuits to a playlist refresh, and `IOException` re-queues the task
  twice (`MAX_AUTO_RETRIES`) resuming from disk.
- Container is decided by bytes, not by the playlist guess: `core/MediaSignature.kt`
  (`MPEG_TS` sync every 188 B, ISO-BMFF box at offset 4, EBML magic). `.part` files carry no
  extension now, so a wrong guess cannot orphan a finished file.
- Resume writes a checkpoint (`safeOffset`, every 3 s) and truncates to it, otherwise a kill
  between a write and its counter duplicated segments into the container.
- Device test recipe: 1080p MovieBox episode (628 MB) + AniFam 720p (124 MB) complete; kill at
  135 MB (`am force-stop`) then relaunch finishes at 625 MB. Watch `logcat -s DownloadService`
  for `Saved … as ts (…)` / `Playlist refreshed` / `Network drop`.

## v13.3 pass 17 — on-device audit (emulator, android-33 aosp_atd, no KVM)

- Emulator: `-accel off -gpu swiftshader_indirect -no-window`; `adb shell input tap` still drives it,
  UI dump via `uiautomator dump` + `/workspace/tools_ui.sh`.
- HLS ladder is respected as an upper bound now: `HlsPlaylist.selectVariant` never picks above the
  requested tier, so 480p on a 360/720/1080 ladder takes 360p (`HLS rendition 640x360 (900000 bps)
  for 480p`). The 85-minute 360p file lands at 482 MB, so "huge 360p download" is the asset length,
  not duplicated segments (`segmentIndex == totalSegments == 1276`, `safeOffset == downloadedBytes`).
- Offline playback is real: completed row → `Play` opens
  `file:/storage/emulated/0/Android/data/com.flixvora.app/files/Movies/Flixvora/<title>.ts`, and
  `CastController` correctly refuses to cast a local file.
- Progress persistence is fine — the tables are `favorites` and `watch_history`
  (`name`, `seeTime`, `totalTime`); there is no `watch_progress` table and no `title` column, so
  queries for those fail with "no such table/column" and say nothing about the app. Verified rows
  for The Transformers, Celestial Above All S1E4 and the BLEACH download, and the Home rail renders
  "Continue watching · 1% watched".
- Meta lines: `MetaLine.join` is the only way to print year/duration/quality/rating; raw
  `joinToString(" · ")` leaked "-" (`- · HD · U/A 13+`) in the detail and browse screens.
- Shorts screen shows its empty state because the upstream post feed returns no clips (no error
  logged); "Retry" has nothing to fetch.

## v13.4 pass 18 — Home category chips

- The chips were never broken: tapping one swaps `selectedCategory` and the Home list appends
  a `<Category>` header + "See all" + grid under the chip row. A truncated `uiautomator` dump
  (only the first ~25 nodes) made it look like nothing happened — dump the whole tree before
  calling a screen unresponsive.
- Movies/TV Shows render their honest error state because the catalogue tab route is
  geo-blocked here: `/api-proxy/wefeed-mobile-bff/tab-operating` → `403 "Service not available
  in current region"`, and `visitor-login` 403s the same way, so `home/v2/get-list` has no guest
  token to spend. Anime keeps working because it comes from the AniFam rails, not MovieBox tabs.
- `CategoryFallback.pick` now answers a chip from the in-memory catalogue when the tab route
  returns nothing, so a blocked region still gets whatever is already loaded instead of a blank
  section. Chips with no matching titles keep the error.
- Release build recipe: `printf 'versionName=13.4\nversionCode=83\n' > version.properties` then
  `./gradlew assembleRelease` (~4.5 min, R8) → copy to `dist/flixvora/Flixvora.apk` and
  `Flixvora-v13.4.apk`, refresh `sha256`/`sizeBytes`/changelog in `dist/flixvora/version.json`,
  serve with `/workspace/serve_updates.sh` (port 12000). The release APK is signed with
  `release-key.jks`, so it upgrades over a release install but not over a debug install
  (`INSTALL_FAILED_UPDATE_INCOMPATIBLE` → uninstall first, which wipes downloads/history).

## v13.5 pass 19 — honest quality lists, search topics, chip fallbacks

- Quality rows come from the master playlist, not from the tier the request asked for:
  `core/RenditionOptions.selectable` keeps muxed-audio variants, collapses duplicate heights to
  the higher bitrate, and returns nothing when a master has a single rendition (AniFam ships one,
  e.g. Naruto's master advertises 800p only). `FlixvoraViewModel.expandRenditions` and
  `loadDownloadQualities` both go through it, so the player sheet and the download sheet show what
  the CDN really serves — device-verified: player listed `800p · AniFam`, download sheet listed
  `800p` alone.
- Dub audio is a real choice: AniFam's `playEpisode(track=dub)` answer is added as a second
  `StreamItem(track = "Dub")`; the quality sheet renders it as `480p · Dub · AniFam` and switching
  to it re-prepares playback with no `PlaybackException` (device-verified).
- Search: `core/SearchRelevance` ranks title/genre/synopsis hits and `core/SearchIntent` maps topic
  words that name no title onto a genre or type (`cricket`/`football` → `sports`, `songs` → `music`,
  `movies` → `Movie`, `web series` → `TV`). `mergeGenreHits` falls back to that intent only when
  ranking returns nothing, so `cricket` gives 24 related titles instead of an empty screen.
- Movies/TV Shows chips: after the tab route and `CategoryFallback` both come back empty, the chip
  asks AniFam for `type=Movie` / `type=TV` (`repository.getAniFamByType`), which fills the grid with
  real anime films/series. Device-verified: `Movies · 24`.
- `uiautomator dump` truncates after ~25 nodes on this emulator; dump the whole tree (or read
  `/tmp/d.xml`) before concluding a sheet is empty.
- Debug builds ANR on this emulator under `-accel off` (dex verification of Moshi adapters takes
  100–200 ms each); the ANR is environmental, the same flow completes when given 10–20 s per step.

## REA (reverse-engineer-anything) install — what is actually on this box

`rea` CLI 7.0.0 (`/workspace/npm-global/bin/rea`; wrapper `/workspace/tools/bin/rea` pins
`JAVA_HOME=/workspace/jdk25`, set `REA_KEEP_JAVA_HOME=1` to keep the ambient JDK). Skill v63
(274 MCP tools) installed three times, byte-identical: `~/.agents/skills/reverse-engineer-anything`
(managed by `rea setup --skill-client shared`), plus the project copies at
`/workspace/project/.agents/skills/` and `.agents/skills/`. `rea doctor` reports
`healthy: true`, `environment_healthy: true`, skill `aligned`.

Engine/tool matrix, every row executed successfully on this machine (2026-11-27):

| Need | Tool | Path |
| --- | --- | --- |
| Native decompile | Ghidra 12.2 (JDK 25) | `/workspace/tools/ghidra_12.2_PUBLIC` |
| APK Java decompile | jadx 1.5.7 + jadx-headless-mcp 0.8.0 (sha256 verified) | `/workspace/tools/jadx/bin/jadx`, `/workspace/tools/jadx-headless-mcp-0.8.0-all.jar` |
| APK resources | apktool 3.0.3 (upstream jar; Debian 2.7.0 at `/usr/bin/apktool` as fallback) | `/workspace/tools/bin/apktool` |
| Binary triage / rizin ops | rizin 0.9.1, binwalk 3.1.0, unblob 26.11.26 | `/workspace/tools/bin/` |
| Debugging | gdb 16.3 + pwndbg (`REA_PWNDBG_GDBINIT=/workspace/tools/pwndbg.gdbinit`) | `/usr/bin/gdb` |
| Runtime hooking | frida 17.31.0 (uv tool) | `/home/openhands/.local/bin/frida*` via wrappers in `/workspace/tools/bin` |
| .NET | dotnet 10.0.404 + ilspycmd 11.2 (needs `DOTNET_ROOT=/workspace/dotnet` and `libicu-dev`) | `/workspace/dotnet`, `/workspace/tools/bin/ilspycmd` |
| JS deobfuscation | wakaru 1.17.0, wabt 1.0.42 (`wasm2wat` etc.) | `/workspace/tools/bin/` |
| Web capture | mitmproxy 12.3.1 + system Chromium 156 (`REA_BROWSER_EXECUTABLE=/usr/bin/chromium`; no Playwright cache here) | `/workspace/tools/bin/mitmdump` |
| Scanners | yara 4.5.2, tshark/capinfos 4.4.19, sigrok-cli 0.7.2, zstd 1.5.7 | `/usr/bin/` |
| AgentEnv bundles | agent-env 0.9.1681 (`REA_AGENT_ENV_COMMAND`; desktop-build needs Docker + a model key in `.agentenv/config.toml`, not configured here) | `/home/openhands/.local/bin/agent-env` |
| Android runtime | adb 1.0.41 | `/workspace/android-sdk/platform-tools/adb` |

Settings live in `~/.config/rea/rea.json` — only the seven keys REA persists are accepted:
`GHIDRA_INSTALL_DIR`, `JAVA_HOME`, `REA_JADX_MCP_JAR`, `REA_ILSPY_CMD_PATH` (IDA/NativeAOT/Hopper
keys unused). Everything else is resolved from `PATH`, exported in `~/.bashrc` **and** `~/.profile`
(the latter matters because `~/.bashrc` returns early for non-interactive shells).

Two container quirks cost real time; keep the workarounds:

- `LD_LIBRARY_PATH` is exported globally with `aarch64` paths first, which makes CPython's
  `import ctypes` segfault. `frida*`, `mitmdump`/`mitmproxy`/`mitmweb` and `unblob` are therefore
  shell wrappers that `exec env -u LD_LIBRARY_PATH …`. A bare `pip install`-style console script
  will crash until it gets the same treatment.
- `dotnet` needs `DOTNET_ROOT` and ICU; without `libicu-dev` the muxer dies in
  `AutomaticEncodingRestorer`.

Deliberately absent (nothing installable here): Hopper (macOS-only), IDA (`REA_IDA_MCP_CONFIG`
needs a licensed install), Kuna (`REA_KUNA_COMMAND` is caller-supplied, REA never ships it).

Smoke tests that passed: `rea inspect-artifact app-release-unsigned.apk` (APK, sha256 recorded),
`rea analyze /bin/true` (Ghidra 12.2 `binary_overview`), `rea inspect-android-class …apk
com.flixvora.MainActivity` (jadx bridge, 8 methods), `rea decode-android-resources …apk` (apktool,
324 strings), `rea inspect-managed-artifact …Microsoft.DotNet.Cli.Utils.dll` (ILSpy PE view).
MCP stdio server: `rea --mcp` answers `initialize` and lists 274 tools. A ready registration
snippet (absolute paths + every tool env var) sits at `/workspace/tools/rea-mcp.json`; OpenHands
needs it pasted into the conversation's MCP settings — there is no file-based registration here.

Android builds keep `JAVA_HOME=/workspace/jdk21`, which is why the `rea` wrapper pins 25 only for
REA. `ghidra.zip` (544 MB) was deleted after extraction to reclaim disk; re-download from the
Ghidra 12.2 GitHub release if the tree ever needs a rebuild.

## Content scope guard (v15.2 → v15.3)

`core/ContentPolicy.kt` is the single source of truth for what may reach a rail. Upstream tab payloads mix four row kinds: real titles (`SUBJECTS_MOVIE`, `RANKING_LIST_*`), portrait rows of actors (`CUSTOM` + `/movie/staff` deep links), community clips (`/post/detailVideo`, e.g. cricket highlights), and promo/live rows (`SPORT_LIVE`, `SINGLE_IMAGE`, `FILTER`, `BANNER`). Only the first is allowed.

Four gates, all of them needed — a fix that only blocks row titles leaks:
1. `isBlockedRowTitle` — people rails ("Indian Stars", "Cast & Crew") and sports/cricket rail names.
2. `isBlockedRowType` — promo, live and single-image rows.
3. `isBlockedLink` — per-item deep links to `/movie/staff` and `/post/…`.
4. `isPersonLike` / `dropPeople` — a person record is name + portrait and **no** genre, year, rating, duration, synopsis or seasons. Applied to `CUSTOM` row items, to `getTrending` and once more in `FlixvoraViewModel.addRail`, which is the last gate before the grid. `LocalMovieBoxServer.formatTabSections` applies the same three checks on the proxy path.

Never filter on the `Sport` genre: real titles such as sports dramas and anime carry it. Only titles whose *name* matches the sports word list are dropped.

`app/src/test/java/com/flixvora/core/FeedPolicyFixtureTest.kt` replays `fixtures/tab_operating_home.json` through the policy; extend it whenever a new row kind appears.

## Launcher icon (v15.3)

`tools/make_icon.py` generates every icon asset from code — dark emerald tile, white film frame with sprocket notches, emerald→mint play mark, aurora arc. Run `python3 tools/make_icon.py` after any design tweak; it rewrites `mipmap-*/ic_launcher*.png`, `mipmap-*/ic_launcher_fg.png`, `drawable-nodpi/ic_launcher_fg.png` and `demo/chk-icon.png`. The adaptive background is the radial-gradient vector `drawable/ic_launcher_background.xml`.

## Upstream probing note

`api6.aoneroom.com` answers `403 {"reason":"FORBIDDEN","message":"Service not available in current region"}` from non-IN egress, so a sandbox cannot fetch live payloads even with a valid `x-tr-signature`. Shape questions must be answered from `app/src/test/resources/fixtures/` instead.

### Scope narrowed to films, anime and series (v15.4)

Out of scope, blocked in `ContentPolicy` and never rendered: celebrity/people rails, cricket and
sports clips, promo/live rows, micro-dramas ("Hot Short TV", any rail whose name contains *short*),
kids songs and nursery rhymes, and western cartoons.

- `subjectType == 5` is the catalogue's kids song/cartoon type and is dropped outright.
- `isKidsGenres` drops the genres only kids clips carry (nursery rhymes, song, cartoon, preschool,
  education, learning). `isCartoon` drops the `Animation` genre, but only for the MovieBox catalogue:
  anime is tagged `Anime`, so `AniFam` keeps its animated titles.
- `isBlockedRowTitle` also rejects any rail with the word *short* or a kids word in its name.
- Home tab ids are `2, 5, 8, 18, 28` only; 13 (short dramas), 23 (kids), 3 (education) and 4 (music)
  are never fetched.
- `filterAdultSections` drops rails that fall below two cards, so a row emptied by these rules
  disappears instead of showing a single orphan card.
- Search runs through `filterAdultMovies`, so nothing blocked above can be found by searching.

### Launcher icon must be full-bleed and opaque (v15.5)

- Legacy `ic_launcher.png` / `ic_launcher_round.png` are drawn without an alpha mask. Transparent
  corners made the launcher's white backdrop show as a white ring around the mark.
- The adaptive foreground uses `pad_ratio = 0.085`, so the film frame sits well inside the 72dp
  crop; at 0.03 the crop line cut through the frame and the launcher showed a white border.
- The adaptive background is a bitmap (`mipmap-*/ic_launcher_background.png`), not the vector
  gradient: vector gradients are dropped by some OEM resource loaders, leaving white behind the mark.
- The frame stroke is mint (`#7EF4C6`), not near-white, so nothing reads as a white border.

### Player audio language (v15.5)

Each dub is its own catalogue subject, so switching audio re-resolves the stream through play-info
with that dub's `resourceId` (`AudioTrackMetadata.dubResourceId`). The player's AUDIO sheet lists
`session.audioTracks` first (catalogue languages) and only then extra in-manifest tracks;
`FlixvoraViewModel.switchAudioLanguage` carries `livePositionMs` into `PlayerSession.startPositionMs`
so the reload resumes at the same second.

### One signing key, enforced (v15.6)

Android refuses an update whose certificate differs from the installed app, so the release
certificate is pinned in two places and nothing can ship without it:

- `app/build.gradle.kts` holds `pinnedSignerSha256` (`b7cfa373…1f7833`, the key every release since
  v14.0 uses) and throws a `GradleException` when the configured keystore disagrees.
- `.github/workflows/build.yml` runs `apksigner verify --print-certs` before publishing and fails
  the job on a mismatch.
- Signing material stays out of the repo (`*.jks`, `key.properties` are gitignored). Local builds
  are unsigned on purpose; CI signs with the secret keystore.
- `AppUpdateState.signatureConflict` plus the update card's "Uninstall and reinstall" action
  handles phones that still carry a pre-v14.0 build.

### No VIP, premium, points or rewards (v15.6)

`VipStatus`, `Promotion`, `vip/member/detail`, `activity/marketing/sku-promotion`,
`FlixRewardsScreen`, `FlixOffersScreen`, the Me-tab membership/rewards cards and every related
string are gone. Do not reintroduce monetisation surfaces.

### Player: one ExoPlayer, in-place media swap (v15.7)

`FlixPlayerOverlay` used to build a new `ExoPlayer` for every `session.streamUrl` change, and the
`AndroidView` update block never re-bound `PlayerView.player`, so after an audio-language switch the
view kept rendering the released player: the last frame stayed on screen and the new stream played
to nobody ("only the picture shows, nothing plays").

Rules that keep playback alive:

- The player is created once per overlay (`remember { }`) and every stream change goes through
  `player.setMediaSource(mediaSourceFor(session), session.startPositionMs)`. Never key the player on
  `streamUrl`.
- `PlayerView` is re-bound in the `update` block when `player` identity differs.
- Audio languages the current manifest already carries are re-selected in place with a
  `TrackSelectionOverride` (`AudioTrackPicker.indexOf`); only a real dub (a separate stream) reloads,
  and it resumes at the live position instead of restarting.
- `audioOnly` falls back only when the player reaches `STATE_READY` with no video group and no video
  size — never from the first track snapshot.

### Player: no stuck spinner, real immersive mode (v15.8)

- `buffering` is never keyed on `streamUrl`. Keying it re-created the flag as `true` on a language
  swap after the player had already reported READY, so the spinner stayed over playing video.
  The player is polled every 500 ms (`playbackState == STATE_BUFFERING`) and the spinner only
  appears after `PlaybackSpinner.DELAY_MS` (600 ms), so a quick swap never flashes it.
- Immersive mode is re-applied on window focus gain and ~350 ms after an orientation change:
  the forced landscape rotation and every dialog/sheet hand the system bars back. Behaviour stays
  `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, so a swipe reveals them on demand.
- `videoWidth`/`videoHeight`/`resizeMode`/`subtitlesOn`/`audioOnly` are keyed on `subjectId`, not
  `streamUrl`: a swap used to reset the measured size to 0 and rotate the player to portrait.
- `playWhenReady` is only decided on the first load, so switching language while paused stays paused.

### Audit pass: API 24 crashes, dead tap targets, UI polish (v15.9)

- **No `java.time` at minSdk 24.** The build has no core-library desugaring, so `LocalDate.now()`
  was a `NoClassDefFoundError` on Android 7. Use `com.flixvora.core.CurrentYear` instead.
- **Guard every API 28+ call.** `PackageInfo.signingInfo` / `GET_SIGNING_CERTIFICATES` threw on
  API 24-27 and the in-app update silently never installed; `signerHashes()` now falls back to
  `GET_SIGNATURES` below 28.
- **A switch row is the tap target, not the switch.** `SettingsSwitchRow` and `FlixMeScreen`'s
  `ToggleRow` were only togglable on the 30dp thumb; both rows are `toggleable(role = Switch)` and
  the `Switch` takes `onCheckedChange = null` so the gesture fires once.
- **Every saved title needs a way out.** My List grid view had no remove control at all;
  `PosterCard(onRemove = …)` draws the chip inside the poster at bottom-end, clear of the rating
  and progress chips.
- **Copy must match the action.** The detail pill said "Add to your tastes" but toggled My List.
- **`drawStopIndicator = {}` on every `LinearProgressIndicator`.** Material 3's stop dot read as a
  stray green dot on the dark 3-4dp tracks.
- **Interaction tests live in `app/src/test/java/com/flixvora/ui/AppInteractionTest.kt`**
  (Robolectric + Compose). They compose real screens and drive real gestures. A `SwipeToDismissBox`
  row swallows injected taps in Robolectric, so those cases use `performSemanticsAction(OnClick)`.
- **No emulator on this box.** `/dev/kvm` is absent (`emulator -accel-check` reports the KVM
  requirement), so device verification is the Robolectric/Roborazzi suite plus the gallery
  screenshots in `app/build/screens/`.

### Two profiles, one lock: Safe mode and Adult (18+) (v15.10)

- **The profile *is* the permission.** `adultUnlocked` travelled beside `activeProfile` and the two
  drifted; it is gone. `ProfileType` has exactly two entries — `SAFE` and `ADULT` — and
  `ProfileVisibility` takes only the profile, the feed flag, the age rating and the remembered ids.
  `main`/`kids` are legacy ids that `ProfileType.fromId` maps to `SAFE`.
- **Safe mode is never locked.** Entering Safe mode never asks for a PIN, and Safe mode shows no
  PIN controls at all (`ProfileSwitchPolicy.next` → `SWITCH`). The PIN exists only to open Adult.
- **Adult mode always has a PIN.** With no PIN stored, tapping Adult opens `PinSetupDialog`
  (`CREATE_PIN`); the entered PIN becomes the lock. Removing the PIN drops the app back to Safe
  mode, so the 18+ catalogue is never reachable without a lock.
- **Adult mode is unlocked per launch.** `activeProfile` always starts as `SAFE`; `lastProfileId`
  is still written for the widget but no longer restores a profile. An unlock that survives a
  restart is not a lock.
- **One PIN length, one place.** `core/PinRules` owns 4-6 digits (`normalize`, `isValid`). The
  unlock dialog capped input at 4 while setup accepted 6, so a 6-digit PIN could be created and
  never entered. Both dialogs and the view model call `PinRules`.
- **Search, deck, rails and history all read `safe*` getters** (`safeCatalog`, `safeSearchResults`,
  `safeRails`, `safeRankItems`, `safeBrowseItems`, `safeCategoryItems`, `safeDetailRecommendations`,
  `safeWatchlistItems`, `safeDownloads`). Anything new must read one of those, not the raw list.
- **The launcher widget renders the Safe rule unconditionally**: it cannot ask for a PIN.
- **Switching profiles purges the feed cache** (`clearFeedCaches` + `loadHome(force = true)`),
  otherwise rows dropped under the old rule stay hidden until the TTL.
- Screenshots: `13-profile-safe.png`, `14-profile-adult.png` in `app/build/screens/`.

### Sound and haptics: one engine, five groups (v15.11)

- **One choke point.** `Modifier.bounceClickable` plays `Sfx.TAP` + `FlixHaptic.LIGHT` by default,
  so cards, chips, rows and icon buttons are covered without touching each call site. A surface
  that owns its feedback passes `sound = null, haptic = null` and fires its own: tab ticks, the
  hero deck arrows, the poster remove chip, `PillTabs`. One touch must never make two sounds.
- **`core/sfx` is the whole subsystem.** `Sfx` (19 events, each with a `minGapMs` floor and an
  `SfxGroup`), `SfxGroup` (taps, scroll, actions, downloads, alerts), `FlixHaptic` (7 strengths),
  `SfxPolicy` (debounce + tap suppression + haptic gap, with `nowMs` passed in so it is testable),
  `DownloadFeedback` (transition detection), `FlixFeedback` (the engine), `RecordingFeedback`
  (test double), `LocalFeedback` (CompositionLocal, defaults to the real engine).
- **Clips** are 19 generated `.wav` files in `res/raw` (`tools/gen_sfx.py` regenerates them). They
  are referenced from a `when` in `FlixFeedback.rawOf`, never by name, and `res/raw/keep.xml` pins
  them: a release build kept all 19 after R8 (verified in the unsigned APK).
- **SoundPool**: 4 streams, tap clips decoded at once and the rest after a 1.5 s pause, gain is
  `volume^1.4` so the slider sounds linear, and a new tap-like clip stops the previous stream
  instead of stacking into a buzz.
- **Haptics use explicit amplitudes**, not predefined system effects: several OEM skins and a
  disabled "touch feedback" setting silence the predefined ones, and the user then reports the app
  as having no haptics. Waveforms live in `FlixFeedback.WAVEFORMS`; `vibrate(timings.sum())` is the
  API 24-25 path.
- **Respect silent mode** reads both `AudioManager.ringerMode` and the DND
  `currentInterruptionFilter`, because either one alone misses a silenced phone.
- **Downloads announce transitions, not states.** `DownloadFeedback.events(previous, next)` compares
  two snapshots, so a list that already holds a completed task at launch does not chime again. The
  update chime only fires for a background check; a manual check already ends in a toast.
- **Settings**: master sound, haptics, respect silent, a volume slider (preview on release, not on
  drag), five group switches and three preview pills, under a new "Sound and haptics" section.
  Persisted field by field (`sfx_sound_enabled`, `sfx_volume`, `sfx_respect_silent`,
  `sfx_haptics_enabled`, `sfx_muted_groups`) so a new key never invalidates an existing choice.
  Every write goes through `FlixvoraViewModel.applySfx`, which sanitizes, stores and pushes to the
  engine at once: the next tap obeys the new value.
- **Robolectric has no SoundPool worth driving**, so `FlixFeedback.isRobolectric` short-circuits
  both `play` and `haptic`; `FeedbackWiringTest` swaps in `RecordingFeedback` and asserts what a
  gesture produced.
- Tests: 26 new (`SfxPolicyTest` 11, `SfxResourceTest` 4, `DownloadFeedbackTest` 6,
  `FeedbackWiringTest` 5); the whole suite is 361 tests, all green.

### Sound design pass: loudness-matched, 44.1 kHz, no hiss (v15.12)

The first set was synthesised at 22.05 kHz with naive additive sines, so harmonics above 11 kHz
folded back into the audible band and every clip sounded metallic. Taps were also peak-normalised
next to a 400 ms chime, which is why they vanished on a phone speaker. `tools/gen_sfx.py` now:

- **Renders at 44.1 kHz** and drops any partial above `0.42 * SR`, so nothing aliases.
- **Builds a tap from two layers**: a 3-6 ms band-passed noise click plus a pitched body that falls
  in pitch as it decays. A pure sine reads as a test tone; the drop is what reads as a tap.
- **Shapes tone, not just level**: high-pass 90 Hz -> low-pass 7.5 kHz -> soft saturation. The
  low-pass is what removed the hiss (clips went from 15-34% of their energy above 6 kHz to 0-7%).
- **Normalises to loudness, not peak.** `master()` measures K-weighted loudness over a 400 ms
  window (BS.1770 shelf + high-pass, implemented in `loudness_lufs`) and hits a per-group target:
  taps -25 LUFS, scroll -28, actions -22, notifications -21. The peak ceiling (0.46, i.e. -6.7
  dBFS) still wins, so the shortest ticks land a couple of dB under target rather than clipping.
- **Fades proportionally**: 4 ms at each edge, capped at 12% of the clip. A fixed 4 ms fade ate a
  quarter of a 30 ms tick and left it dull.
- Clips are mono 16-bit, 30-550 ms, every one starting and ending at exact silence.

App side: default volume is 0.7 and the gain curve is `volume^1.2` (was 0.6 and `^1.4`), because
the clips are already loudness-matched and the old curve did nothing until the top third.

`SfxResourceTest` now also asserts 44.1 kHz, silent edges and an audible peak, so a broken
regeneration fails in CI instead of shipping. Suite: 363 tests.

### The sounds are Orion Store's, not ours (v15.13)

The v15.12 set was synthesised and it was wrong for a simple reason: the product is meant to
sound like Orion Store. The 19 clips in `res/raw` are now Orion's own assets, copied byte for
byte from `RookieEnough/Orion-Store` release `3.5.6` (`app-release.apk`, `res/raw`), and
renamed to Flixvora's event names. `SOUNDS.md` holds the mapping table, and the licence note:
Orion is GPL-3.0, so shipping these clips means the combined work has to comply with it.

- `tools/gen_sfx.py` is gone. Nothing generates these files; they are imported, and a
  replacement set only has to be mono 16-bit PCM that decodes in SoundPool.
- **Do not "improve" them.** Every measurable property is now a contract with the product
  owner, and `SfxResourceTest` pins the ones that break playback: 44.1/48 kHz, 16-bit mono,
  20-1200 ms, peak <= 0.85, exact silence at both edges, DC under 400.
- The engine matches Orion's as well: `USAGE_MEDIA` + `CONTENT_TYPE_MUSIC` (so screen
  recorders capture the sounds and the media volume drives them), gain `volume^1.4`, default
  volume 0.7, and the same per-event gaps (tap 95 ms, tab 45, toggle 65, card row 115,
  grid 130, rail 140).
- Verified against the published asset, not by ear: the shipped APK's 19 clips are identical
  to Orion's (md5 match on each), and every one decodes as mono 16-bit PCM.

### Navigation: one owner, one order, saved state (v15.14)

Three reports, one root cause each, all in navigation:

1. **"Tap a show, come back, everything starts over."** `openDetail` used to clear `browseTabId`
   and `browseItems`, because browse was drawn *above* detail and the title would have been
   hidden. So back dropped the user on the tab root with the feed at the top. Detail is now
   drawn above browse (`ScreenStack`), browse keeps its pages, and every screen keeps its own
   scroll/chip state through `rememberSaveableStateHolder()` keyed by screen
   (`tab:HOME`, `browse:12`, `detail:<id>`, `SETTINGS`, ...). `selectTab` also stopped forcing
   `setCategory("Trending")`: returning to Movies no longer throws away the chip and the scroll.
2. **"Tabs do nothing in Settings; the switch shows up after I back out."** The bar is drawn
   over overlays, so a tap changed `activeTab` behind a full-screen Settings. `selectTab` now
   clears the overlay in the same update, so the tap lands where it looks like it lands.
3. **"A title opened from My list does nothing."** The overlay was drawn above detail, so the
   detail screen existed but was never visible. Detail now resolves above every overlay, and
   the overlay stays underneath, so back returns to the list the user came from.

The rules live in two pure objects, both unit-tested:

- `core/ScreenStack.kt` — `resolve(overlay, detailOpen, browseOpen)`: detail > overlay > browse >
  tabs. This is what the UI draws.
- `core/BackStack.kt` — `topLayer(...)`: pin dialog > watch party > resolver > player > detail >
  overlay > browse > tab > home filters > root. This is what back pops, in the same order.

`AppOverlay` moved out of `FlixvoraApp` into `core/ScreenStack.kt`, and the overlay state moved
into `FlixvoraUiState`. The composable no longer holds navigation state, so rotation, back and
the draw order all read the same field. When adding a screen: add it to `AppScreen` and
`ScreenStack`, add a `BackLayer` if back must pop it, and give it a stable `screenKey`.

### Haptics: shaped pulses, three strengths (v15.14)

The old seven presets were single square blocks (a 50 ms buzz for a tap). `HapticPatterns` now
builds each level as a short attack plus a decaying tail (12 ms + 6 ms at 55/255 for a tap), and
the result patterns are countable multi-pulse shapes (success rises, error falls). Rules that
must hold, and are tested in `HapticPatternsTest`:

- timings and amplitudes are the same length, first amplitude 0, total under 400 ms;
- `HapticStrength` (Light 0.55, Medium 1.0, Strong 1.35) scales amplitudes, clamped to 255, so
  Heavy already sits at the ceiling on Medium and Strong only matches it there;
- zero amplitude inside a waveform is a gap, not an error.

On API 33+ the effect is sent with `VibrationAttributes.USAGE_TOUCH`, so a Do Not Disturb rule
that keeps touch feedback keeps these too. The strength is stored in `sfx_haptic_strength` and
chosen in Settings with three pills that buzz as they are picked; the row is hidden while
haptics are off.

Suite after this pass: 380 tests, 0 failures.

## v15.15 — poster light, one-box settings, full-screen update gate

Artwork colour is now derived once and reused everywhere:

- `core/ArtworkPalette.kt` turns a poster's pixels (or, when no bitmap has loaded, a deterministic
  colour from the title id) into `ArtworkColors` — primary, secondary, a readable `onPrimary` and a
  darkened background. Pure Kotlin, no Compose types, covered by `ArtworkPaletteTest`.
- `ui/design/LiquidGlass.kt` is the liquid glass, ported from the bisnor app's `GlassView`. One
  `GlassFrame` per window draws the window into a bitmap an eighth of its size on every pre-draw,
  box-blurs it three times, boosts saturation, and hands each element a crop of it. Elements draw
  that crop plus a tint, a top sheen, a rim and a specular spot, all inside their own bounds.
- Colours come from the reference app's *night* palette (`LiquidGlassDefaults`: smoked `#73141416`
  tint, faint sheen, `#80FFFFFF`→`#14FFFFFF` rim, `#4DFFFFFF` glow) because Flixvora is dark. The
  tint alpha adapts to the luminance of the crop, so labels keep contrast over bright posters.
- `rememberLiquidGlass()` returns one element's state and keeps the shared capture alive while
  enabled; `Modifier.liquidGlass(state, shape, radius)` draws it, `glassLightTracking` moves the spot
  under the finger on the Initial pointer pass (so taps still reach the tabs),
  `glassLightFraction(selected, count)` parks it over the active tab.
- Two invariants keep it cheap and stable. The capture is double-buffered and skips drawing the bars
  while sampling (`frame.capturing`), otherwise each frame would sample the previous frame's glass and
  feed itself. And it only bumps `version` when a pixel checksum changed, so an idle screen idles;
  without that Compose tests never settle. The capture also throttles itself to half a frame.
- Where the glass goes: the home top bar's avatar circle, the category `PillTabs` and the search
  circle each get their own element (the reference app's header), and the nav pill gets one too. All
  gated by the `bar_gradient` preference, relabelled in Settings → Appearance as "Liquid glass bars".
- Pure helpers (`boxBlur`, `averageLuminance`, `glassLightFraction`) are covered by `LiquidGlassTest`;
  the crop/luminance maths by `LiquidGlassFrameTest`.
- Player: `FlixPlayerOverlay` draws `AmbientSideGlow` on both edges above the video and below the
  controls, so the light never covers a control. Off by default only when the toggle is off.

Settings is a grid of boxes, one page per box:

- `SettingsSectionId` (PLAYBACK, SOUND, DOWNLOADS, STORAGE, PROFILES, APPEARANCE, LANGUAGE, PRIVACY,
  ABOUT) carries label/summary/icon; the home page renders only the boxes plus the profile header,
  and `openSection` swaps the list for that one section. `BackHandler` returns to the grid before it
  leaves Settings, and the bar title/subtitle follow the open section.
- Boxes in a row share a height (`Row(Modifier.height(IntrinsicSize.Min))` + `fillMaxHeight`), labels
  wrap to two lines, and an open section gets a soft accent wash at the top.
- Tests that touch settings must open the box first (`openSettingsBox` in `AppInteractionTest`,
  `openBox` in `ScreenGalleryTest.captureScrolled`); opening a box plays `Sfx.TAP`, so
  `FeedbackWiringTest` clears the recorder after the tap.

Update gate (`ui/components/FlixUpdateGate.kt`, wired in `FlixvoraApp` after the Scaffold):

- Full-screen, no dialog chrome: version chip, size/build, release notes, one primary pill
  (Update now → Install now → Downloading n%), a bordered "Later", and "Uninstall and update" when
  the published APK is signed with another key.
- `core/UpdatePromptPolicy.shouldShow` holds the rules (available + version present, not the skipped
  version unless forced, never over an open player unless forced) so they are testable without a UI.
- Keep the gate free of infinite animations: a running transition never lets the Robolectric frame
  settle, so the aurora is a static gradient and only `bouncyEnter` animates.

Suite after this pass: 401 tests, 0 failures (`ArtworkPaletteTest`, `UpdatePromptPolicyTest`,
`FlixUpdateGateTest`, settings drill-down and the 15-update-gate screenshot included).

## REA reinstall (this container, 2026-11-27)

The box was rebuilt between passes: `/workspace/tools/**` survived but `~/.agents/skills`, the
`~/.config/rea` settings and the pip-installed CLIs did not, so `rea doctor` reported
`skill: missing` and `ghidra: not_configured`. Restored:

- `~/.config/rea/rea.json` — `GHIDRA_INSTALL_DIR`, `JAVA_HOME` (jdk25), `REA_JADX_MCP_JAR`,
  `REA_ILSPY_CMD_PATH`.
- `~/.config/rea/env.sh`, sourced from `~/.bashrc` and `~/.profile` — every tool path plus
  `/workspace/android-sdk/platform-tools` on `PATH`. A non-interactive shell gets nothing without it.
- `rea setup --yes --skill-client shared` → skill v63 (274 tools) in `~/.agents/skills`, byte-identical
  to the two project copies.
- apt: `gdb yara tshark sigrok-cli zstd libicu-dev binutils libc6-dbg` (ICU is what makes
  `dotnet` die with "Process terminated").
- uv: `frida-tools` 17.31.1, `unblob` 26.11.26, `mitmproxy` 12.3.1, `agentenv-framework` (the
  `agent-env` CLI, 0.9.1681 — the plain `agentenv` package ships no entry point).

`rea doctor` now reports `healthy: true`, `environment_healthy: true`, skill `aligned`; the smoke
matrix (inspect-artifact on the release APK, jadx class summary, apktool resources, Ghidra
`analyze /bin/true`, ILSpy PE view, `rea --mcp` → 274 tools) all pass. MCP registration still has to
be pasted from `/workspace/tools/rea-mcp.json`.

## v15.19 — monochrome OLED theme system

- `ui/theme/FlixPalette.kt` holds the neutral surfaces (`bg`, `card`, `raised`, `border`, the three
  text tones, `selectedFill`/`onSelected`, `oled`) and `FlixvoraAccentTheme.palette(forceOled)`.
  `FlixvoraTheme` provides it through `LocalFlixPalette`, and `FlixColor`'s neutral members are now
  `@Composable get()` reads of that local - so every screen follows the theme without touching it.
  The price: modifier factories that read them (`glassPanel`, `glassControl`, `glassAccent`,
  `flixFrosted`) are `@Composable` too.
- Themes: `MONO_VOID` (pure white on #000000) and `MONO_GRAPHITE` (soft grey) plus the eight colour
  accents, grouped in the Appearance picker (`ThemePicker`/`ThemeCard`, previews each canvas).
  `MONO_VOID` is the default for new installs (`prefs.accentThemeId` default `mono-void`).
- "Pure black (OLED)" (`prefs.oledBlack`) forces #000000 surfaces on any theme, keeping the accent.
- Selection is always the inverted fill: `PillTabs` and `NavIcon` paint `FlixColor.selected` (white)
  with `FlixColor.onSelected` (near-black) ink, in every theme. The nav's centre action is a circle
  so it never reads as a selected tab. `PillTabs` lost its `accentSelected` flag - nothing used it.
- `FlixPaletteTest` pins the contract: mono canvases are #000000, surfaces lift in order, every theme
  inverts its selection. `ScreenGalleryTest` shoots the default mono theme, plus `18-themes` (the
  picker) and `19-chrome` (both bars).

## v15.20 - liquid glass, upgraded and everywhere

- Optics (`ui/design/LiquidGlass.kt`): the window is sampled at 1/7 (was 1/8) and box-blurred three
  times at radius 4, then drawn with cubic (`FilterQuality.High`) sampling - bilinear left the blur
  visibly blocky on a wide bar. The backdrop gets a vibrancy matrix (saturation 1.85 + 6% contrast),
  and each pane adds a bottom inner shade, a light streak that follows the specular spot, and a rim
  whose brightness falls as the content behind it brightens.
- Legibility: the night tint is now *smoked* - `tintAlpha = tint.alpha * (0.9 + luminance * 1.15)`,
  clamped 0.34..0.86 - so light labels keep their contrast over a bright poster instead of washing
  out. The specular glow scales down on small controls (`glowScale`), so a 42dp circle no longer
  reads as a headlight.
- Reach: `LocalLiquidGlassEnabled` (provided by `FlixvoraTheme(glassBars = ...)` from
  `uiState.barGradient`) means any surface can wear glass without prop drilling. `FlixScreenBar`
  (every inner screen), the mini player and the snackbar now blur their backdrop too, alongside the
  home top bar and the nav bar. The Appearance switch is renamed "Liquid glass".
- Bug: a glass element ignored its own `enabled` flag when the shared frame was still live for
  another element, so switching glass off still blurred. `drawGlass` now paints a solid pane unless
  `enabled`, the element has bounds and the frame has an image.
- `LiquidGlassRenderTest` renders the pane and asserts the backdrop comes through when on and never
  when off; `LiquidGlassFrameTest` reads `GlassFrame.DOWNSCALE` instead of a hard-coded 8.

## v1.0.1 - back walks the trail

- `FlixvoraViewModel` keeps two small trails: `detailHistory` (titles opened from another title)
  and `tabHistory` (tabs visited). `closeDetail()` pops to the title the current one was opened
  from - shown from the cache immediately, extras refreshed in the background - and
  `BackLayer.TAB` pops the tab trail before falling back to Home. A tab switch clears the detail
  trail, so back never crosses tabs.
- `core/BackGate` (250ms) means one gesture pops one layer. Predictive back can deliver the same
  press twice; the second delivery used to read as "press back again", so a single back from a
  title could close the app. `FlixvoraApp` also keeps the two-second exit window behind it.
- Tests: `NavigationHistoryTest` walks detail -> recommendation -> back, a three-deep trail, tab
  history, overlay-before-tab ordering and the root hand-off; `BackGateTest` pins the gesture gap;
  `AppBackNavigationTest` / `MainActivityBackTest` press the real dispatcher and assert the app
  stays open.
- The version rename to 1.0.1 exposed a real update-check bug: the GitHub releases API publishes no
  versionCode, so the check fell back to comparing tag names, where 15.20 beats 1.0.1 and the app
  offered a downgrade as an update (and the full-screen gate swallowed back). `fetchLatestRelease`
  now asks `dist/flixvora/version.json` first - the only endpoint with a versionCode - and prefers
  any answer that carries one, keeping the tag-name comparison as the last resort.

## v1.0.2 - ambient light and two player surfaces

- The player no longer paints two flat colour washes on the edges. `ui/player/ambient/
  AmbientFramePipeline` samples the picture that is actually playing (`PixelCopy` on the
  `PlayerView`'s surface, or `TextureView.getBitmap`), decimates it 96x54 -> 32x18 in *linear*
  light, blurs it three times and walks a 600 ms exponential filter toward each new frame at ~16 Hz.
  `VideoAmbientBackground` crops that 32x18 frame over the stage and fades the letterbox bands with
  a scrim, so the glow follows the film instead of the poster. The poster glow
  (`AmbientSideGlow`) stays as the base and drops to 0.3 once the first frame lands, so the stage
  never flashes black while the sampler warms up.
- Draw order matters: the glow is composed *before* the `PlayerView`, because a SurfaceView punches
  its own hole through the window - anything drawn after it in the video area is hidden, which is
  what keeps the picture clean and the glow in the bands.
- Two surfaces, one player. `ui/player/PlayerMode` (`STAGE` / `FULLSCREEN`) is remembered in
  `prefs.playerStageMode` and exposed as `uiState.playerMode`. `STAGE` is the portrait frame under
  the status bar with the page it was opened from still readable (and touchable) below it;
  `FULLSCREEN` is the immersive landscape surface. The mode only changes modifiers and the
  orientation request - the ExoPlayer instance is untouched, and the activity has `configChanges`
  for orientation, so switching never reloads the stream.
- Player settings are a data-driven index (`playerSettingsSections(state)`) rendered as sections of
  grouped rows: Video (quality, aspect, ambient), Playback (speed, autoplay, episodes), Audio,
  Captions (subtitles, language & size) and Display (player surface, PiP, download). Every existing
  option is still there; the rows just carry their current value now, and each opens a sub-page.
  Because the index is data, `PlayerSettingsSheetTest` asserts coverage without a Compose harness.
- `AmbientPipelineTest` pins the numeric passes: linear-light decimation, energy-preserving blur,
  the filter converging and then parking, change detection, and a lossless sRGB round trip.

## v1.0.3 - only the picture glows, and the stage is a real mini player

- The tint the user saw as "red that is not in the show" was the poster glow (`AmbientSideGlow`)
  still drawn under the live frame at 0.3. The player now draws *only* the sampled frame; the
  poster glow survives for audio-only playback, where there is nothing to sample.
- Ambient look: chroma is pushed 1.22x away from luma before the 0.27 gain (a plain average reads
  grey), the band mask has four stops so the light falls away from the picture edge instead of
  ending in a line, and the glow fades in over 420 ms when the first frame lands.
- Stage chrome rebuilt for a 231dp frame: top row is back + title + settings + fullscreen only;
  the seek row uses a 4dp custom track (`SliderDefaults.Track`) because the stock 16dp pill ate
  the frame; the action strip is one evenly spaced row of 36dp buttons (transport, episodes, audio,
  subtitles, quality, lock) instead of a right-aligned row that overflowed the width.
- Bugs found by looking at the rendered surface (`PlayerSurfaceGalleryTest`):
  - a VOD showed a **LIVE** chip whenever the duration was not known yet - the chip is now gated on
    `session.isLive`, and an unloaded VOD shows 0:00 with a disabled track;
  - the resume notice was pinned to the window, so in the stage it floated over the page below the
    player; it now matches the player frame;
  - the next-episode card only exists in fullscreen, where there is room for it.

## v1.0.4 - one settings icon, every episode, light under the mini player

- Both surfaces now carry four top controls only: back, title, settings, fullscreen. Every option
  (quality, aspect, ambient, speed, autoplay, next episode, episodes, audio, subtitles + size,
  lock, mode, PiP, download) lives in `PlayerSettingsSheet`. The old strip of ten icons is gone;
  the stage keeps a centre play/pause and a thin seek row, fullscreen keeps -10/play/+10.
- `playerEpisodeRows(state)` is the single source for the episode picker and it returns *every*
  episode of *every* season. The picker used to build a five-episode window around the current
  one, so a twelve-episode season was mostly unreachable. The sheet also opens fully expanded
  (`skipPartiallyExpanded = true`); at half height the list looked cut off.
- Stage ambient moved out of the frame: `VideoAmbientBackground(bands = false)` in the stage, and
  `AmbientSpill` hangs `STAGE_SPILL_HEIGHT` (240dp) off the bottom edge of the mini player, faded
  down and at the sides, over the page it was opened from. Fullscreen keeps the in-frame bands.
- Window: theme sets `windowLayoutInDisplayCutoutMode=shortEdges`, draws system bar backgrounds
  and turns off the status/navigation bar contrast scrims; `applySystemBars` pins
  `systemBarsBehavior = BEHAVIOR_DEFAULT` so a swipe can never leave the status bar hidden. Bars
  stay visible over the player; content is padded by the Scaffold's window insets.

## v1.0.5 - the window runs edge to edge, and the bars are the only thing on top

- Window inset policy: the root `Scaffold` consumes **horizontal** system bars only
  (`contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)`), and the
  content box applies no top or bottom padding. Every screen therefore starts at y=0 and ends at
  the bottom edge, so posters and lists scroll behind the status bar and behind the navigation
  bar, with both bars still visible over them.
- Because of that, **the screens own the top inset** and nobody else may add it. `FlixScreenBar`,
  `FlixTopBar`, the Detail header, the Browse/Notifications/Watchlist headers and the first item of
  the Downloads and Me tabs each call `statusBarsPadding()`; `FlixIntroScreen` uses
  `windowInsetsPadding(WindowInsets.systemBars)`. Adding the inset at the root again re-creates the
  double gap v1.0.4 shipped with (root padding + screen padding).
- Home computes `topSpace = HomeTopBarSpace + status bar` for its list padding, so the feed clears
  the floating bar and the clock at rest and slides under both while scrolling.
- Bottom: the app's own bar (`ShufflerNavBar`) carries `navigationBarsPadding`; screen lists keep
  `96.dp` bottom padding, which clears a three-button navigation bar.
- Glow: `AMBIENT_GAIN` 0.27 → 0.34, `AMBIENT_EDGE_ALPHA` 0.72 → 0.64, knee 0.34 → 0.28, tail
  0.74 → 0.70, knee/tail ratios 0.62/0.18 → 0.45/0.10, spill alpha 0.55 → 0.62. Stronger colour,
  longer and softer ramp into the picture.

## v1.0.6 - the stage light stops cutting the page in half

- `AmbientSpill` used a mask that was fully opaque at its first stop, so the glow began at full
  strength on a hard line. In the stage that line landed on the detail page's Play row and painted
  the button's lower half olive while the top stayed white. The mask now ramps in over its first
  fifth (Transparent -> Black -> Black 0.45 -> Transparent), alpha is 0.40 and the spill is 150.dp
  tall, so the light has no edge of its own.

## v1.0.7 - the stage is the picture, and the light lives under it

- Stage mode: `VideoAmbientBackground` is drawn only in fullscreen (`ambientActive && fullscreen`),
  the `PlayerView` no longer carries `padding(vertical = 10.dp)` and the stage box reaches the top
  of the window, so the video fills the frame edge to edge, including the strip behind the status
  bar. No glow above, below or beside the picture.
- Because the stage is no longer padded, the player chrome row (back, title, settings, fullscreen)
  and the resume notice carry `statusBarsPadding()` themselves, in both modes.
- The only ambient left in the stage is `AmbientSpill`, which starts at the frame's bottom edge and
  fades down over 150.dp - the light sits under the picture, nowhere else.

## v1.0.8 - minimal stage: black behind the clock, page starts under the frame

- The stage frame pads itself by the status bar inset (`statusBarTop`), so its own black
  background paints the strip behind the clock and the picture starts below it. The chrome row
  only adds `statusBarsPadding()` in fullscreen, because the stage already sits below the bar.
- `FlixPlayerOverlay(onStageHeightChange)` reports the measured frame height (content + inset).
  `FlixvoraApp` keeps it in `stageHeight` and passes it to `FlixDetailScreen(topSpace = ...)`.
- `FlixDetailScreen(minimalPlayer = true)` while the stage is up: a `topSpace` spacer starts the
  list exactly at the frame's bottom edge, and the page drops what the frame duplicates - the
  header item (backdrop, poster, title, info chips - the part that used to show up cut in half),
  the Play pill, the Add to My list / Sources row and the SOURCE chips. My list / Download / Party,
  the tabs and the episodes stay.
- Tests: `DetailMinimalPlayerTest` pins the split both ways; `ScreenGalleryTest.detailMinimalPlayer`
  shoots `build/screens/02b-detail-minimal-player.png`.

## v1.0.9 - player gestures, episode skip in the stage, a real glow under the frame

- Gestures, both modes (`FlixPlayerOverlay`): double tap on the left third seeks -10s, right third
  +10s, middle third pauses/plays; vertical swipe on the right half is the volume, left half the
  brightness, with a centre pill that names the level and hides itself after 850 ms.
  The rules live in `doubleTapAction`/`swipeValue` (internal, unit-tested in
  `PlayerGestureRulesTest`). Volume is a system `STREAM_MUSIC` change with the max cached; a
  refused change in DND is swallowed rather than crashing the swipe.
- The stage now shows episode skip buttons (`previousEpisodeOf`/`nextEpisodeOf`) either side of
  play, hidden at the ends of the season. Fullscreen keeps its -10s/+10s as well.
- The light under the stage is the same sample fullscreen uses, at the same strength
  (`AMBIENT_EDGE_ALPHA`) and upscaled with `FilterQuality.Medium`, over 120 dp (~2 cm) instead of
  150 dp. A 32x18 sample drawn with Low filtering read as a grid of blocks, not as light.
- Drag state lives in its own `MutableState` read only by the hint pill, so a swipe never
  recomposes the controls, the slider or the ambient image.

## v1.0.10 - episode skip actually reaches the player, tap toggles the chrome, PiP is bare

- Why the stage had no episode buttons: the overlay was handed `playerTitle`, and a feed row
  carries no episode list, so `hasEpisodes` was false. Two fixes: `FlixvoraApp` now prefers
  `selectedDetail` (the page with the loaded episodes) when its id matches the session, and
  `FlixvoraViewModel.play` fetches the detail once and swaps it into `playerTitle` when the item
  it started from had no seasons.
- The skip pair is always on screen for a series now (`hasEpisodes`), dimmed and unclickable at the
  ends of a season instead of vanishing, so the control reads as one unit.
- `PlayerControls.visible` no longer forces the chrome on while paused: pausing sets
  `controlsVisible = true` (a `LaunchedEffect(isPlaying)`), and a tap can always take it away.
  One tap shows, the next hides - in the stage and in fullscreen.
- PiP: `MainActivity` tracks `onPictureInPictureModeChanged` and passes `isInPictureInPicture`
  down; `FlixPlayerOverlay(inPip = true)` draws the picture only - no chrome, no gestures, no
  resume notice, no up-next card, and ambient sampling stops.
- Tests: `PlayerChromeTest` (skip pair for a series, none for a movie, PiP draws no controls),
  `PlayerControlsTest` updated for the tap rule. The picture's own tap cannot be driven in
  Robolectric - the touch goes into the PlayerView interop layer.

## v1.0.32 repair and cleanup (2026-12-11)

- **v1.0.32 on main was unbuildable.** The PR merge left `core/PinLockout.kt` with `\$lockedForMs`
  (syntax error), truncated `FlixSettingsScreen.kt` at `TextButton(` with `ThemePicker`/`PinField`
  missing, and escaped `$` interpolation in `CategoryErrorCopy` / `AudioLanguageLabel`. All fixed;
  `pin_locked_retry` also needed `formatted="true"`. Full evidence: `bug-audit/21-2026-12-11-v1.0.32-audit.md`.
- Cleanup removed the design prototypes (`design-system-v2`, `dist/flixvora/ui-demo`, `shots`),
  `gradlew2`, legacy CI/scripts, dead TMDB/TV/sports/download code and their tests, unused player
  layouts/drawables and 50 unused strings. Do not reintroduce them.
- The Leanback launcher and TV-only manifest features are gone because no TV screens exist. Add a
  real 320x180 banner before advertising TV again.
- API-specific window attributes are applied in `MainActivity.applySystemBars()` with SDK guards,
  not `values/themes.xml` (minSdk 24).
- **The liquid-glass toggle is live again** in v1.0.31/v1.0.32: `barGradient`, `setBarGradient`,
  `FlixvoraTheme(glassBars=…)` and `LocalLiquidGlassEnabled` are used by the Home top bar, nav bar,
  mini player, snackbar and screen bars. Do not delete them or make glass unconditional.
- The latest glass uses `LocalFlixHaze` + `liquidGlass`; `sampleOffsetY` is gone. Verify contrast
  and self-sampling on a device before changing the capture.
- `lint.xml` downgrades `MissingTranslation` to a warning: only nav, settings and widget strings are
  localized by policy. The remaining gap (92 strings) is tracked in the audit.
- Verification: 482 unit tests pass, lint 0 errors, `assembleRelease` passes.

## v1.0.33 — playback resolution, YouTube block

- A feed row carries no resource id. `play()` now fetches the detail once, uses its
  `resourceDetectors` ids for `play-info`, and passes the same item to the player. `play-info`
  also receives `se=0&ep=0` for movies; the previous blank/absent pair was one cause of the
  "No stream found" report.
- Detail payloads carry signed `downloadUrl` / `resolutionList[].resourceLink` URLs. They are
  parsed into `ResourceDetector`/`ResourceResolution`, bridged into `MediaTitle.fallbackStreams`,
  and used only when every `play-info` attempt comes back empty or decoy. The proxy `/detail`
  route preserves those fields instead of rebuilding detectors with ids only.
- `StreamUrlPolicy` recovers `index_web.mpd` from a direct manifest policy and from a base64
  `urlprefix` cookie; policies scoped to another subject/episode are still rejected. `isPlayableUrl`
  rejects decoys and YouTube (`youtube.com`, `youtu.be`, `googlevideo.com`, `ytimg.com`).
  `ContentPolicy` also drops YouTube titles, rails and deep links, so clips cannot enter a feed.
- Download quality probing follows the same resource-id and detail-fallback path.
- Tests: `StreamUrlPolicyTest`, `DataBridgeTest`, `ApiParsingTest` (real `subject_detail.json`
  fallback URLs), `ContentPolicyTest`; suite 489 tests, 0 failures.

## v1.0.34 — 2026-12-11 security and data-quality sweep

Source: `bug-audit/22-2026-12-11-v1.0.33-bug-bounty.md` (F-001…F-099).

Fixed in this pass:
- Cleartext is off by default (`usesCleartextTraffic="false"` + `res/xml/network_security_config.xml`);
  only `127.0.0.1`/`localhost` may use HTTP for the on-device proxy.
- `PlaybackMediaSessionService` is not exported. Backup/transfer rules exclude both
  `flixvora_prefs.xml` and `flixvora_api_cache.xml`.
- Local proxy: 1 MB body cap, header-line/byte caps, socket timeout, generic proxy errors,
  path-only request logging, DNS-failure = blocked, IPv4-mapped/CGNAT/ULA/metadata rejection.
  It binds loopback unless `enableLan(true)` is called by `CastController`; LAN closes on
  cast end. Cast cookies are kept in a server-side map, not in the receiver URL.
- `UpstreamConfig`/`ManifestUrl` validate HTTPS hosts and reject userinfo/ports/query; an HTTP
  override is normalised to an HTTPS base. External links go through `ExternalLinkPolicy`
  (http/https only).
- Device metadata uses a per-install `PreferencesManager.deviceId`; the hard-coded GAID is gone.
- Parsing: `subjectType` is authoritative for `isTvShow`; `seasonCount`/`description`/`genres`
  read nested `map`; blank ids/names are dropped; `parseYear` takes a real 19xx/20xx token;
  AniFam `year` is not its type; no invented ratings/years in the proxy or in stream ladders.
- Cache: detail TTL, resource detectors serialise every field, 24 MB disk budget, `clearCaches`
  deletes detail files, staff/season/comments cache only non-empty answers.
- Downloads: atomic queue persistence, FAILED survives restart, autoRetries persisted, HLS
  resume restarts when the segment count changes, free-space guard, subtitle extras are passed
  through the intent, normal `Cookie:` headers are no longer split, exact task id playback,
  completed rows ignore pause, and `resolveDownloadStream` fails rather than silently changing
  audio language.
- Player/navigation: `nextEpisodeOf` treats 0/0 as episode 1, stage height resets on close,
  detail null is guarded, deep links clear stale title/route, resume falls back only for movies,
  subtitle matching uses `LanguageCodes.same`, browse `nearEnd` is keyed, remove-PIN needs only
  the current PIN, and unsupported source chips were removed.
- Download/UI: an episode row now sends the sheet's audio/subtitle/quality choices; a refused
  `DownloadService.enqueue` surfaces a toast instead of a false "started"; restricted playback
  keeps its season/episode through the PIN dialog; skipped updates compare `versionCode`; the
  country picker persists `localIso`/`localCountry`/`tvCountryIso`; cache clear deletes files;
  turning notifications off cancels the worker and the worker dedupes by message time.
- Data/UI polish: clear actions ask first, settings PIN dialogs no longer hide errors, Me uses
  `safeWatchlistItems` and a locale-aware count, selection drops deleted downloads, the widget
  shares one OkHttp client, zero ratings/bytes are hidden, share is guarded, a tapped inbox row
  marks read, browse keeps its grid/filter state per title, and HLS relative URLs keep the base
  query token.
- Tests: `ExternalLinkPolicyTest`, cast proxy content-type coverage; suite 497 tests, 0 failures.

### v1.0.34 — closing the remaining known gaps

- **Ranking / Inbox paging**: both keep `page` + `hasMore` + `loadingMore`; `PagePaging.merge`
  dedupes by id and a page that adds nothing ends the feed. The screens render a footer that
  calls `loadMore*` only while `hasMore` is true.
- **Widget history**: `WidgetSnapshots.saveHistory` publishes the last 24 Room rows as JSON;
  the `RemoteViewsFactory` reads that snapshot, so no `runBlocking`/DB call sits on the
  launcher thread. A first-run `HistorySnapshotWorker` fills it when no snapshot exists.
- **PIN lockout survives restart**: failure count and `lockedUntil` are persisted in
  `pin_failure_count` / `pin_locked_until_ms`; `PinAttemptLimiter` accepts both as initial
  state. A correct PIN resets and clears them.
- **Spoiler comments**: the raw comment adapter reads `isSpoiler`/`hasSpoiler`/`spoiler`
  plus `[spoiler]` and `Spoiler:` markers, so the existing reveal UI actually receives the flag.
- **Signing key**: no key literal remains in source. `movieBoxSigningKey` comes from
  `-PmovieBoxSigningKey`, `local.properties`, or the `MOVIEBOX_SIGNING_KEY` CI secret;
  `SigningKey.bytes()` returns null when absent and requests fail closed.
- **Session cookie**: `SecureStore` encrypts it with an Android Keystore AES/GCM key; the old
  plaintext key is migrated and removed on first read.
- **LAN cast token**: the token moved from `?token=` to a `/cast-proxy/<token>` path segment,
  and `redactedPath()` keeps it out of logcat. Cookie data stays in the server-side map.
- Tests added: `PagePagingTest`, `CommentSpoilerTest`, persisted-lockout case in
  `PinPolicyTest`, updated cast URL assertions.

## AnyFilm / Castle OTT integration (v1.0.3x)

The AnyFilm backend is Castle (`com.external.castle`); its core lives in
`data/castle/` and is wired into the existing Flixvora UI. No AnyFilm screens were added.

- **Handshake**: `film-api/v1.9.9/getSecurityKey` returns a base64 AES key; every
  response is AES-128-CBC with that key used as both key and IV. `CastleNetworkClient`
  keeps the active key and retries the next `BASE_URLS` host on failure.
- **Catalogue**: `film-api/v1.9.9/homePage` sections become Home rails; `movie` is
  detail; `search` fills search; `category` pages the Movies/Anime/Web Series chips.
  `MovieSubject` is bridged through `CastleBridge` + `DataBridge`, so all existing
  cards, filters, profiles and the player keep working.
- **Playback**: `film-api/v2.0.1/movie/getVideo2` is signed with `episodeId`. A movie
  that is still upcoming has an empty `episodes` array and the API answers
  `{"code":500,"msg":"Episodes don't exist"}`; there is no stream to fetch, so the
  player shows "No video published yet" instead of a silent failure. Released titles
  play normally (device-verified on 12th Fail and Panchayat).
- **Preview manifests**: a guest gets `index_preview_*.m3u8`. `expandPreviewPlaylistInMemory`
  turns the preview into the full segment list and registers it under the same URL;
  `CastlePlaylistDataSourceFactory` and `DownloadService.fetchText/fetchBytes` read that
  map, so the player and the downloader see the full playlist.
- **Seasons**: every Castle season is its own `movieId`. `getDetail` fetches each
  season's detail and fills its real episode list (Panchayat: 5 seasons x 8 episodes),
  and `getPlayInfo` resolves the season number to that season's `movieId` before asking
  for the episode. Do not leave the old one-placeholder-episode rows.
- **Downloads**: Castle streams go through the normal `DownloadService`; HLS segment
  download is device-verified (Panchayat 720p, 495 segments, real `.part` bytes).
