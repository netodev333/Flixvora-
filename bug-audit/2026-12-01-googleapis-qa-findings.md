# Google-API QA findings — 2026-12-01

Runtime QA pass on the v13.3 (versionCode 82) build. Two findings, both in the
runtime/manifest area rather than the catalogue:

| ID | Sev | Area | Status |
|---|---|---|---|
| F-16 | P1 | Cast attach does blocking GMS binder work on the main thread | Fixed, was emulator-verified |
| F-17 | P1 | AniFam detail renders no Episodes section for some titles | Fixed, emulator-verified |

> This document replaces the earlier copy of the same file, which was lost together with
> `shots/` when the sandbox was rebuilt. Findings and code state below match the current
> working tree; the screenshots referenced in the history are no longer on disk.

---

## F-16 — Cast ANR on cold start (P1)

**File:** `app/src/main/java/com/flixvora/cast/CastController.kt`,
callers `FlixvoraApplication.kt:63`, `MainActivity.kt:45`

**Behaviour change:** every cold start ran `CastContext.getSharedInstance()` twice on the
main thread. Without Play Services the GMS binder round-trip blocked for seconds, which
produced an ANR dialog before the first frame.

**Fix:** fields are `@Volatile`, `attach()` is guarded so the GMS probe runs once, and the
probe moved off the main thread. Failure path logs
`Cast disabled: Google Play Services is missing or out of date` and leaves Cast off.

**Verification:** `BUILD SUCCESSFUL`; on the Android 13 emulator the cold start showed no
ANR and the Cast button stayed disabled cleanly (screenshots `109-f16-cold.png`,
`110-f16-home.png`, `111-detail.png`, since lost).

**Still open:** nothing for the code. Re-verify on a device with Play Services present so
the success path is exercised too.

---

## F-17 — AniFam detail silently shows no episodes (P1)

**File:** `app/src/main/java/com/flixvora/data/repository/MovieRepository.kt`
(`getDetail`, `fetchAllAniFamEpisodes`)

**Behaviour change:** `Wan Jie Xian Zong 5th Season` (`anifam_2636`, 288 episodes) rendered
poster, `7m`, `ONA`, airing badge and "No synopsis available.", then Comments — no Episodes
section at all, and no error surfaced.

**Root cause candidates found:**

1. `getDetail()` swallowed every failure as `null`, so a thrown parse/timeout looked like
   "title with no episodes".
2. The live API ignores `page`: `api/v1/app/anime/2636/episodes?page=1|2|3` returns the
   same 288 items, so naive paging could loop or stop early.

**Fix:** the `getDetail()` catch block logs the failure instead of returning silently; the
episode fetch is a single `fetchAllAniFamEpisodes()` pass with dedupe and last-page detection
so repeated pages cannot truncate the list.

**Verification:** fixed on the Android 13 emulator against the 13.3 (82) debug build.

- `adb shell am start -a android.intent.action.VIEW -d "flixvora://detail?title=anifam_2636"`
- UI tree (`shots/13.3-anifam-detail-ui.xml`) shows `Wan Jie Xian Zong 5th Season`,
  `7m · ★ 6.9 · HD · U/A 13+`, genre chips, then `Season 1 · 288 Episodes` with
  `Episode 1 … Episode 5` and durations. The Episodes section renders.
- Tapping `Play` starts ExoPlayer: `ExoPlayer:Playback` thread runs, the audio track is
  registered (`OpPlayAudio: track:55 usage:1 not muted`) and `SampleQueue.commitSample`
  advances. No `PlaybackException` and no source error in the log.

Earlier detail screens (`117-wanjie-detail.png`) predate the dedupe/last-page fix and the
`getDetail()` logging; that run is what made this look inconclusive.
