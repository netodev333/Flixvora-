# Pass 3 findings — Flixvora 13.3 (code 82)

Third pass, run against the tree after pass 2. Pass 2 marked three P1 items fixed; reading the
code again showed the *claims* were right but the *implementations* were partial. This pass
finishes them and adds the coverage that would have caught the gap.

Legend — **P0** dead feature / nothing plays, **P1** unreliable or silently ignored,
**P2** wrong behaviour, **P3** cosmetic.

## Findings and status

| ID | Sev | Finding | Evidence | Fix | Status |
|---|---|---|---|---|---|
| N-17 | **P1** | Cold start raced the proxy: `loadHome` slept a fixed 600 ms and then fired the first request, so on a slow bind the catalogue was fetched from the region-gated upstream fallback. Worse, `ServerLifecycle.acquire()` returned the cached instance even when its bind had failed, so a single busy port left the app with no server for the rest of the process. | `FlixvoraViewModel.loadHome` (`delay(600)`), `core/ServerLifecycle.acquire`, `FlixvoraApplication` | `core/ServerReadiness.await()` polls a real TCP connect with a budget; `ServerLifecycle` takes `isRunning` and drops/restarts a dead or failed instance; `FlixvoraApplication.awaitServerReady()` wires the two | Fixed + tested |
| N-18 | **P1** | Casting loaded nothing. `CastController` only remembered a URL and pushed it when a session *started* — nothing set it before the user picked a device, so the receiver stayed idle. The phone also kept playing under the TV (double audio), the receiver always restarted at 0:00, and CDN-protected streams 403'd because the receiver cannot send the app's Cookie/User-Agent. Offline downloads silently did nothing. | `cast/CastController.kt`, `ui/components/FlixPlayerOverlay.kt` | `load()` on session start/resume with the pending request; LAN proxy URL (`core/CastMediaPolicy.proxyUrl`) carries the Cookie and the LAN token; resume position clamped and fed from the phone every 2 s; phone pauses while a receiver is connected and resumes when it ends; transport mirrored (play/pause/stop); a `file://` source says so instead of failing silently; a "Playing on TV" panel replaces the local transport row | Fixed + tested |
| N-19 | **P1** | `safeRails` short-circuited to the raw list whenever no restricted id had been remembered yet, so the feed's own `isRestricted` flag was ignored and a Kids profile could render a rail of restricted titles. `openDetail` also ignored the remembered ids, so a history/download row (which carries no flags) opened normally. | `FlixvoraViewModel.safeRails`, `openDetail` | Short-circuit removed (every read filters); `openDetail` now needs both gates — feed flags and remembered ids | Fixed + tested |
| N-20 | P2 | The language picker still implied more than the app delivers, and a stored non-Hindi locale (e.g. `pt`) re-applied a locale with no `values-*` folder, rendering plain English while the picker said otherwise. | `FlixSettingsScreen.kt` `SettingsChoiceRow`, `FlixvoraViewModel` init | Row gains a subtitle stating what Hindi actually translates; the stored locale is re-applied on start and blank/"system" clears it | Fixed |

## What pass 2 got wrong

- N-03 was marked fixed with "pushes the current stream on session start". True, but nothing
  populated the request before the chooser opened, so the push was always a no-op. A cast
  test that only checked `contentTypeFor`/`shouldLoad` could not see that.
- N-04 was marked fixed, but the rails fast path and `openDetail` both bypassed the rule. The
  new `FlixvoraUiStateProfileTest` asserts the read-time views, which is where the gap lived.

## Test coverage added in this pass

| Test | Covers |
|---|---|
| `core/ServerReadinessTest` | N-17: already-ready, retry until ready, budget exhausted, probe throwing |
| `core/ServerLifecycleTest` (rewritten) | N-17: single start, failed bind not cached, dead instance restarted, double release |
| `core/CastMediaPolicyTest` (+5) | N-18: castable check, resume clamp, live at 0, cookie case-insensitivity, proxy URL encoding, LAN fallback |
| `core/ProfileVisibilityTest` (+2) | N-19: remembered id beats a clean feed flag, list filter keeps order |
| `ui/state/FlixvoraUiStateProfileTest` | N-19: every `safe*` view for Kids/Adult, remembered ids, unlock restores rows without refetch |

Full suite: **112 tests, 20 classes, 0 failures** (`./gradlew :app:testDebugUnitTest`).
APK: `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.

## Not verified at runtime

- No Cast receiver on this machine, so N-18 is verified by unit tests plus a compile-clean
  build only. The end-to-end check needs a Chromecast on the same Wi-Fi: pick a title, cast,
  confirm the TV plays and the phone stays silent.
- No emulator (no `/dev/kvm`), so the profile filtering is verified at the state level, not
  by tapping through the UI.
