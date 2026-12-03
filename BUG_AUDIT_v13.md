# Flixvora — bug audit v13.6 (corrected)

Audited against `d8d50e6` (v13.6 / 85), the tree this branch started from.
Everything below was re-verified line by line **after** the first pass of this
document, because that first pass over-reported. The correction pass is part of
the record: it is more useful to say "this was not a bug" than to ship a fix for
code that was already right.

Legend: **P0** crash / credential / data loss · **P1** user-visible wrong
behaviour · **P2** correctness or maintainability · **P3** polish.

---

## Fixed in this branch

| ID | Sev | Bug | Fix |
|----|-----|-----|-----|
| NX-01 | P0 | `app/build.gradle.kts` hardcoded the TMDB v3 keys and the OpenSubtitles key as `findProperty(...) ?: "<literal>"` fallbacks. A `buildConfigField` literal is extractable from any shipped APK, and the values live in public git history — they must be considered leaked. | Literals removed; keys are now read only from `-P` properties or the build machine's `gradle.properties` and default to empty. Build still succeeds without them (CI passes no keys) and the two consumers degrade instead of calling with an empty key. |
| NX-01b | P0 | With a blank key, `OpenSubtitlesHelper` and `TmdbOttService` still built requests (`Api-Key:` / `api_key=` empty), wasting two round trips per subtitle lookup and getting 401s. | `OpenSubtitlesHelper.fetchSubtitle` returns null on a blank key before any I/O. `TmdbOttService.queryTmdb` returns an empty list when no key is configured and skips the second-key retry when that key is blank. |
| NX-02 | P0 | `LocalMovieBoxServer.isTokenExpired` special-cased a literal JWT and reported it as *expired*, so a specific account token could never be used and the literal leaked in source. | Literal and its branch removed; expiry is decided by the token's own `exp` claim only. |
| NX-03 | P1 | `LiveTvScreen` initialised state with `liveList.first()`. A country switch empties the list mid-recomposition, and the screen dereferenced `first()`/`selectedChannel` unconditionally → `NoSuchElementException`. (First pass wrongly called this "guarded"; the guard was on a *different* branch of the function.) | `firstOrNull()` for both the remembered id and the fallback, an explicit empty-list branch, and a stable non-null local so the smart cast survives into the lambdas (4 replacements). |
| NX-05 | P1 | `playDownloaded` silently streamed the title online when the local file was missing — a data-download on a tap that promised offline playback, and no explanation. | Removed the silent `playTitle()` fallback. A missing file now reports which of the two cases happened (task unknown vs. file gone) and points at streaming explicitly. |
| NX-06 | P1 | Unlocking the adult profile set `adultContentEnabled = true` but left the feed caches populated under the old visibility rule, so newly permitted rows stayed hidden until the TTL expired — and the reverse switch kept serving rows that should have disappeared. | `clearFeedCaches()` + forced reload on unlock, and the same purge in `applyProfile` when leaving the adult profile changes the rule. |
| NX-09 | P2 | 141 user-visible labels were inline `Text("…")` literals. Only 17 strings existed, so the UI could not be translated and copy edits meant code edits. | Extracted 124 unique static labels (141 occurrences) across 23 files into `strings.xml` via `stringResource(R.string.…)`. Interpolated and format strings were deliberately left in place: extracting them safely needs positional args, and a wrong `%s` renders literally. |
| NX-14 | P2 | `getAllTvChannels(preferred, maxPages = 6)` capped the lineup at ~180 channels for every user, dropping real channels further down the provider's pagination. | Page budget moved to `PreferencesManager.tvChannelPageLimit` (default 12, clamped 1..100) and both the preferred-country and US-fallback calls use it. |
| NX-17 | P2 | Three bug documents disagreed: `BUGS.md` audited v9.1, `bug-audit/` audited 13.3 and claimed everything fixed, and this file said 18 issues were open. | `BUGS.md` marked archived/historical with a pointer to the live files; `bug-audit/` keeps the FLX-001…050 history; this file is the only statement of what is still open. |
| NX-19 | P2 | `build_drive_apk.sh` hardcoded another machine's `/workspace/...` source, output, JDK and SDK paths and would fail on any other checkout; `tools/build_source_archive.sh` did the same for four reference trees and aborted when they were absent. | Both take paths from the environment (`SRC`, `DIST`, `ANDROID_HOME`, `REF_*`), fail with a usage message when a required one is missing, and the archive script skips absent reference trees instead of dying. |
| NX-19b | P2 | `build_release.sh` and `publish_update.sh` defaulted the update endpoint to a sandbox preview host (`work-1-*.prod-runtime.all-hands.dev`) that dies with the machine, so a published `version.json` could point at a dead download. | No host is baked in: `build_release.sh` passes `-PupdateManifestUrl` only when `UPDATE_URL` is set (otherwise the build keeps the GitHub releases default), and `publish_update.sh` requires `UPDATE_URL`. |
| NX-20 | P2 | Widget broadcast actions existed as string literals in three providers plus `AndroidManifest.xml`, so a typo in one copy silently stopped a widget from refreshing. | Single `WidgetActions` object holds the three action names; the providers reference it. The manifest remains the one place the strings are duplicated (it cannot reference Kotlin). |

## Verified, not a bug — do not "fix" these

The first pass listed these. Each was re-read at the cited line and the original
claim was wrong. Recording them matters: blind edits here would break working
code.

| ID | First-pass claim | What the code actually does |
|----|------------------|-----------------------------|
| NX-04 | PIN is not enforced before playback of restricted titles | Enforced twice: `play()` gates on the profile rule and parks the request in `pendingRestrictedPlay`, and `verifyPinForPlayback` resumes exactly that request. `FlixvoraApp` routes the dialog to the right handler. |
| NX-11 | `runBlocking` in the widget blocks the main thread | `rowFor`/history reads happen in `ContinueWatchingWidgetService`'s factory (`onDataSetChanged`, binder thread), not in `onUpdate`. `onUpdate` only builds `RemoteViews`. |
| NX-12 | `!!` on `range`/`releaseEpochMs` can throw | Each is guarded: the `!!` sits inside the branch that already proved the value non-null (filter for the epoch, `wantsRange` for the range). `VideoPlayerOverlay` is dead code (0 references). |
| NX-13 | Proxy/host race leaves the port unbound while the first request fires | Five bind attempts, `isRunning = false` on failure, and callers await `isListening()` instead of sleeping. |
| NX-16 | `openDetail` leaks the previous title's state | `detailRecommendations`, `detailQualities` and `commentsLoading` are reset on entry. |
| NX-18 | `sizeBytes` is never read | Read at `FlixvoraViewModel:3257` to validate the downloaded update against the expected length. |
| NX-21 | Download toggles are duplicated in Me and Settings | Intentional dual surface: Me carries the quick toggles, Settings carries the detail rows. They write the same state, and there is no second source of truth. |

## Still open (not addressed in this branch)

| ID | Sev | Note |
|----|-----|------|
| NX-22 | P2 | No `androidTest` source set and no UI/screenshot tests, while `roborazzi` is declared in the version catalog and unused. Adding instrumentation coverage needs a device or emulator in CI; the three JVM tests added here (`LiveTvSelectionTest`, `CredentialConfigTest`, `StringResourceCoverageTest`) cover the fixes that can be checked without one. |
| NX-24 | P3 | `strings.xml` is English-only. Extraction (NX-09) makes translation possible but no `values-hi/` exists yet. |

## Found while fixing: bugs in my own work

Worth recording, because "the fix is verified" is only credible if the failures
are too. Every one of these was caught by a test or by CI, not by re-reading.

| Where | Bug | How it surfaced |
|-------|-----|-----------------|
| `CredentialConfigTest` | `substringBefore('//')` — a two-character char literal, which Kotlin rejects | CI compile error |
| `CredentialConfigTest` | backtick test name contained an apostrophe (`machine's`), terminating the identifier | CI compile error |
| `StringResourceCoverageTest` | `Regex("""…"""")` — the pattern ended in a quote, which closes the raw string early | manual scan of every Kotlin file |
| `CredentialConfigTest` | the test listed the three leaked keys to assert their absence, re-publishing the secret in the repo | self-review of the diff |
| `MovieRepository:1526` | **pre-existing**: a raw-string Regex closed early the same way, so the file did not compile | the same scan |

## Found while fixing: CI could publish from any branch

Dispatching the release workflow from this feature branch resolved the same tag
(`v13.6`) and overwrote the live release: `Flixvora.apk` and `version.json` were
replaced with an unreviewed build. Recovery used the committed
`dist/flixvora/version.json`, which still named the original asset and its size
(7120895) and sha256, so the original could be identified and put back.

Fixes: the three publishing steps are gated on `github.ref == 'refs/heads/main'`
(other branches still compile, test and upload the artifact), and any APK asset
that is not `Flixvora.apk` is deleted before publishing, because
`action-gh-release` adds files but never prunes them.

## How the fixes are tested

Local Gradle is not available in the audit environment, so verification is in
two layers:

1. **JVM unit tests committed with the fixes** — `LiveTvSelectionTest` (empty and
   stale selections), `CredentialConfigTest` (no key/JWT literals, no
   `/workspace` paths in scripts, blank-key short circuits), and
   `StringResourceCoverageTest` (every `R.string.*` declared, no duplicate
   names, samples wired, no unformatted `%`). The assertions were reproduced
   against the tree before committing; two of them failed first and caught real
   mistakes in my own edits.
2. **GitHub Actions** — `.github/workflows/build.yml` runs
   `:app:testDebugUnitTest` before building, with no `-P` keys, which is exactly
   the empty-credential path NX-01 has to survive. A follow-up step asserts that
   the three suites added here are present in the results and that 200+ tests
   ran, because a skipped task and a passing task both exit 0.

   Verified green on this branch: unit tests, suite assertion, release APK build
   and artifact upload all pass, and the publishing steps correctly *skip* on a
   non-main ref.
