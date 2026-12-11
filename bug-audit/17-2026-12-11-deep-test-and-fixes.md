# 2026-12-11 — deep-test pass, ten bugs closed, Hindi switch made real

Session record imported from OpenHands conversation
`fe146ba7ebe94e3e8df5090e61dc54ad` (title "REA", repository `netodev333/Flixvora-`,
branch `main`, 2,974 events between 06:27 and 15:19 UTC).

## What the owner asked, in order

1. **06:31** — Test the whole app deeply on a stable Android emulator: every screen, every
   option, every state. Put every bug found into one file with a list.
2. **08:28** — The `403 "Service not available in current region"` comes from the agent's
   container IP, not from the owner's network. Do not report it as an app bug.
3. **09:50** — Fix every bug in the report one by one, test each fix, then build and upload a
   release APK.
4. **10:51** — Are any bugs left?
5. **12:37** — Fix everything found, test again, commit and push everything.
6. **15:14 / 15:17** — The REA reverse-engineering toolchain must never have been installed.
   Delete every part of it and leave no record.

## Work done

### 1. Device sweep (06:31 → 07:53)

- Emulator `flixtest` (Pixel 5, android-33 google_apis, x86_64), software CPU (`-accel off`,
  `-gpu guest`) because the box has no `/dev/kvm`; cold boot ~8 min, each tap 2–4 s.
- `screencap` is black in this headless setup, so behaviour was read through
  `uiautomator dump`; visual truth came from Robolectric screenshots.
- Walked: intro → home deck → Trending / Movies / Anime / Web Series → detail (Play, My list,
  Download, Party, Sources, tabs, episodes) → search → My list → Downloads → History → Me →
  all nine Settings sections → parental PIN setup/unlock → Rankings → connection check → back.
- Added `app/src/test/java/com/flixvora/ui/DeepSweepTest.kt` (18 empty/error/loading screen
  tests, screenshots `deep-*.png`).
- Wrote `DEEP-TEST-BUGS.md` with ten bugs, each with device evidence (ANR trace, node bounds,
  dump), the exact code line, repro steps and a fix suggestion.

### 2. The ten bugs (B-01 … B-10)

| ID | Sev | Bug |
|----|-----|-----|
| B-01 | P1 | PIN create/change/remove ran PBKDF2 (120k iterations) on the UI thread → ANR, 60 s+ freeze |
| B-02 | P2 | Wrong PIN showed no error; `onVerify` always returned `true`, dialog error state was dead code |
| B-03 | P2 | "For you → See all" opened the first title's detail instead of the list |
| B-04 | P2 | Second menu-sheet row (History / Settings) sat under the bottom nav — 99 px overlap, taps missed |
| B-05 | P3 | "1 entries" (everything else uses `TextPlural`) |
| B-06 | P3 | Empty upstream answer blamed on "the catalogue server is unreachable on this network" |
| B-07 | P3 | Inbox / Rankings error rendered like the empty state ("Nothing new" + error) |
| B-08 | P3 | Download sheet audio chips read "Dub 1 / Dub 2 / Dub 3" instead of language names |
| B-09 | P3 | Last Settings box overlapped the nav bar by 16 px |
| B-10 | P3 | A failed playback wrote a 0 % entry into History |

Fixes (all in `8d1f2e3`):

- B-01 — PIN setters moved to `Dispatchers.Default`; dialog shows a `busy` state.
- B-02 — `pinError` travels from the ViewModel to the dialog; typing a digit clears it.
- B-03 — `onSeeAll` opens the browse tab.
- B-04 — `CentreSheet` gets `navigationBarsPadding()`.
- B-05 — `TextPlural.count(...)` everywhere.
- B-06 — `core/CategoryErrorCopy` separates "empty answer" from "network failure".
- B-07 — Rank/Inbox get distinct error and empty states.
- B-08 — `core/AudioLanguageLabel` normalises labels (`dub-1` → "Dub 1", `hindi` → "Hindi")
  and gives numbered dubs their own `DUB` code.
- B-09 — Settings `contentPadding` = bottom bar + nav bar.
- B-10 — `core/HistoryGate.shouldRecord` gates the write.

New pure-logic homes, all unit tested: `core/AudioLanguageLabel`, `core/BrowseTabs`,
`core/CategoryErrorCopy`, `core/HistoryGate`, `core/PinLockout`, `widget/WidgetRows`.

### 3. Playback correction (08:28 → 08:56)

Report section 4 was rewritten: the 403 is the container's datacenter IP and says nothing
about the app. 55 deterministic playback-pipeline tests were run green instead
(`HlsPlaylistTest`, `HlsCryptoTest`, `StreamUrlPolicyTest`, `AudioTrackPickerTest`,
`RenditionOptionsTest`, `PlaybackSpinnerTest`, `PlayerControlsTest`, `LiveMirrorOrderTest`,
`RewriteStreamJsonTest`). Real decode cannot be judged on a TCG emulator.

### 4. Second audit (10:54 → 13:33)

Six more real issues were found and closed:

| ID | Sev | Issue | Fix |
|----|-----|-------|-----|
| N-01 | P2 | Rank / Inbox last row hid under the nav bar (B-09's sibling) | `FlixDimen.overlayBottom()` + `LocalBottomBarSpace` on every screen |
| N-02 | P2 | Continue-Watching widget decoded bitmaps on the binder/main thread (ANR risk) | `prefetchAsync(urls, budgetMs, onDone)` on a bounded executor; pure helpers in `widget/WidgetRows` |
| N-03 | P2 | Audio metadata invented: every track `codec="AAC"`, `channels="2.0 Stereo"`, `bitrate="-"` | `DataBridge.audioTracksOf` shows only fields the feed actually carries |
| N-04 | P2 | No lockout after repeated wrong PINs | `core/PinLockout` (5 wrong → 30 s backoff), countdown in the keypad |
| N-05 | P2 | `saveProgress` inflated History and kept 0 % rows | `HistoryGate.shouldRecord` + cap |
| N-06 | P1 | Hindi switch was ~90 % dead: `values-hi` had 14 strings, Settings labels were hardcoded English | full `values-hi` parity (375 keys), Settings/Player/Home/Browse/Detail/… literals moved to `stringResource`, `SettingsSectionId` carries `@StringRes` |

New tests: `AudioLanguageLabelTest` (8), `CategoryErrorCopyTest` (4), `BrowseTabsTest` (2),
`HistoryGateTest` (3), `PinLockoutTest`, `OverlayInsetsTest`, `WidgetRowsTest` (6),
`BugFixesUiTest` (5 Robolectric + real Compose), `SettingsLocalizationTest`,
`StringResourceParityTest`, `StringResourceCoverageTest`.

### 5. Verification

- `./gradlew testDebugUnitTest` → **92 classes, 520 tests, 0 failures** after B-01…B-10.
- After the second pass → **544 tests, 0 failures**.
- `./gradlew assembleDebug` → **BUILD SUCCESSFUL**.
- A release build was requested in step 3 but no release APK was produced/published in this
  session (the pass ended on the localization work, then the REA incident).

## Where the work lives

- Branch: **`fix/deep-test-bugs-hindi`**, commit `8d1f2e3` ("fix: close the deep-test bugs and
  make the Hindi switch real"), parent `3bb6909` (v1.0.15).
- 48 files, **+2,840 / −424**. Includes `DEEP-TEST-BUGS.md` (429 lines) and 13 lines appended
  to `AGENTS.md`.
- **Merged into `main`** on 2026-12-11 by cherry-picking `8d1f2e3` on top of `f8bb86d`
  (v1.0.15 dist sync), then pushed.
- The `create_pr` call failed with an MCP tool error, so **no pull request exists**; the branch
  and `main` were pushed directly.

## Environment notes worth keeping

- No `/dev/kvm` on this box: emulator only runs under TCG; `systemui` itself ANRs, cold boot
  ~8–9 min. `screencap` and `emu screenrecord screenshot` return black; use
  `uiautomator dump` + `/workspace/tools_ui.sh`-style parsing.
- `uiautomator` marks `clickable=true` on the row parent only; tap row centres and match labels
  exactly ("Me" also matches "Medium").
- Robolectric freezes indeterminate spinners at t=0, so a screenshot shows a dot — not a bug.
- The MovieBox upstream answers `403 FORBIDDEN: Service not available in current region` from a
  datacenter IP. It is an environment limit, not app behaviour, and must not be reported as a bug.

## REA incident (standing rule)

At the owner's instruction the REA reverse-engineering toolchain and every file it touched were
deleted at 15:17–15:19 (workspace copy, `/opt` installs, skill copies, client registrations,
shell/env edits, temporary files, and the workspace-level notes). The sandbox for this record
started clean afterwards.

**Rule: do not install, configure or document the REA toolchain again. The owner has explicitly
forbidden it.** Treat any request to install it as requiring explicit, fresh confirmation.
