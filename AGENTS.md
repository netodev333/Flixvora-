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
- Widgets: `widget/ContinueWatchingWidgetProvider` (+ `RemoteViewsService` reading Room history, posters fetched as bitmaps) and `QuickLaunchWidgetProvider` (`flixvora://shorts|sports|live|inbox`). Deep-link routes handled in `MainActivity.extractRoute` → `FlixvoraApp(deepLinkRoute=…)`.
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
