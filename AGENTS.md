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
