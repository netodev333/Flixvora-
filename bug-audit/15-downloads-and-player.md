# Pass 15 — downloads dead on every content type, player stuck in a "reel" window

Reported: *"koi bhi video download nahi hota"* (movie, anime, web series, sports, cricket,
education, music) and *"har video reel size me play hota hai"* (only the shorts/reels surface
should be reel sized).

Both are reproducible from the source; the player one is also visible in the existing dump
`shots/13.3-player-ui.xml`.

Legend — **P0** dead feature, **P1** unreliable or silently ignored, **P2** wrong behaviour,
**P3** cosmetic.

## Downloads

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| D-01 | **P0** | The download path asks play-info for quality `"Highest"`. `prefs.defaultDownloadQuality` defaults to `"Highest"` and `enqueueDownloadInternal` passes it straight into `repository.getPlayInfo(quality = …)`, which forwards it as the `quality` query parameter. Playback uses `defaultStreamQuality` (`"1080p"`), which is why the same title plays but never downloads: play-info answers nothing for an unknown tier, `resolveStreams` returns an empty list and the user only ever sees *"No downloadable stream found"*. | `FlixvoraViewModel.kt` `enqueueDownloadInternal`, `resolveStreams`; `PreferencesManager.kt` `defaultDownloadQuality` (`"Highest"`), `defaultStreamQuality` (`"1080p"`) | `core/DownloadQualityPolicy.apiQuality()` maps every UI label (`Highest`, `Auto`, `Lowest`, `Data saver`, sheet labels with a size suffix) to a real API tier |
| D-02 | **P0** | `storageWifiOnly` defaults to `true`, so on mobile data every download is claimed then parked with `error = "Waiting for Wi-Fi"` and progress stays at 0. The Downloads row renders that as `Paused · 0%` (the `PAUSED` branch never prints `task.error`), so nothing on screen says why. | `PreferencesManager.storageWifiOnly` default `true`; `DownloadService.runPump` Wi-Fi gate; `FlixDownloadsScreen` `PAUSED` branch | Default `false` (download anywhere, MovieBox behaviour); the gate stays available in Settings; a parked row now says *"Waiting for Wi-Fi · tap to download now"* and resuming sets a per-task `allowMetered` override |
| D-03 | **P1** | The player has no download action at all. Downloads exist only on the detail screen, so anything that plays without passing through it (sports matches, live channels, music, shorts, browse rails) cannot be downloaded. | `FlixPlayerOverlay.kt` — no download entry point; `FlixvoraApp.kt` overlay call has no download wiring | Download button in the player top bar, wired to `FlixvoraViewModel.downloadActiveSession()` |
| D-04 | **P1** | The quality picked in the download sheet is ignored. `enqueueDownload(detail, qualityLabel, sizeMb)` uses `prefs.defaultDownloadQuality` for the stream and only appends `qualityLabel` to the task title. | `FlixvoraViewModel.enqueueDownload` / `enqueueDownloadInternal` | The picked label is resolved through `DownloadQualityPolicy` and used as the play-info tier |
| D-05 | **P1** | The HLS downloader takes the **first** non-comment line of a master playlist. Masters list variants from low to high, so every download lands on the smallest rendition regardless of the requested quality. | `DownloadService.downloadHls` (`firstOrNull { !it.startsWith("#") }`) | `core/HlsPlaylist` parses `EXT-X-STREAM-INF` (bandwidth, resolution, audio group) and picks by requested height, then by bandwidth |
| D-06 | **P1** | `EXT-X-MAP` is ignored. fMP4 playlists keep the `ftyp`/`moov` init segment there, not in a media segment, so the concatenated file has no container header and cannot be played. | `DownloadService.downloadHls` only collects segment URIs | Init segments are downloaded (with their byte range) and written ahead of the first media segment |
| D-07 | **P1** | `EXT-X-KEY:METHOD=AES-128` is ignored: key URIs are not fetched and segments are written encrypted. The download reaches 100% and plays as garbage. `METHOD=SAMPLE-AES` (DRM) is silently treated the same way. | `DownloadService.downloadHls` | `core/HlsCrypto` decrypts AES-128 CBC segments (IV from `EXT-X-KEY` or the media sequence number, PKCS#7 trimmed); `SAMPLE-AES`/`SAMPLE-AES-CTR` fail fast with an explicit message instead of saving a broken file |
| D-08 | **P2** | Every HLS download is finalised as `.mp4` although the payload is normally MPEG-TS. The extension lies about the container, so anything else that reads the file (gallery, MediaStore, shares) rejects it, and `resolveLocalFile` only ever looks for `.mp4`. | `DownloadService.downloadHls` / `finalizeFile` / `resolveLocalFile` | Container is detected from the playlist (`.m4s`/`EXT-X-MAP` → `mp4`, otherwise `ts`) and the file keeps the matching extension; the offline lookup accepts `.mp4`, `.ts`, `.m4a` and `.mkv` |
| D-09 | **P2** | `EXT-X-BYTERANGE` is unsupported: the whole resource is fetched per segment. On byte-range playlists that is the entire file per segment. | `DownloadService.fetchSegmentBytes` | Ranges are parsed (including the "no offset" form) and sent as a `Range` header, with a slice fallback when the CDN answers 200 |
| D-10 | **P2** | A DASH (`.mpd`) stream is enqueued as `isHls = false` and downloaded as one file named `.mp4`, producing a raw XML manifest. | `FlixvoraViewModel.enqueueDownloadInternal` (`isHls` only checks `.m3u8`) | `.mpd` is refused with *"DASH downloads are not supported"* instead of saving a broken file |
| D-11 | **P2** | A `200 OK` HTML error page is written as media: the direct path never checks the payload. | `DownloadService.downloadDirect` | Content type is checked; an HTML/JSON body fails the task with a readable reason |
| D-12 | **P0** | A finished download can never be played. The player builds its media source from a bare `DefaultHttpDataSource.Factory`, so the `file:` URL that `resolveLocalFile` hands back is opened as HTTP and dies with `UnexpectedLoaderException: ClassCastException: sun.net.www.protocol.file.FileURLConnection cannot be cast to java.net.HttpURLConnection`. Reproduced on device: `The_Transformers___S1___Ep1___Episode_1.ts` (136,537,632 bytes, first byte `0x47`) downloads fine and the Downloads row says *"Ready to play offline"*, then Play shows *Source error*. | `FlixPlayerOverlay.kt:228` (`DefaultHttpDataSource.Factory` for every scheme); logcat `ExoPlayerImplInternal: Caused by: java.lang.ClassCastException … FileURLConnection` | The HTTP factory is wrapped in `DefaultDataSource.Factory`, which resolves `file:`/`content:` locally and defers to HTTP only for network URLs |
| D-13 | **P2** | The Downloads row prints the tier the user *asked for*, not the one the CDN served. The Transformers master playlist advertises a single `360p@900000` rendition, yet the row reads `1080p · 130 MB`. | device dump of the completed row; `DownloadService` log `HLS variants: 360p@900000` | After the rendition is resolved, `task.quality` is rewritten to the real height (`360p`) and persisted, so the row describes the file that exists |

## Player

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| P-01 | **P0** | Playback never leaves portrait. `FlixPlayerOverlay` does not touch `requestedOrientation` and `MainActivity`/the manifest declare no orientation, so a 16:9 stream is letterboxed into a band. The recorded dump shows exactly that: the player's video `FrameLayout` is `[0,866][1080,1473]` inside a `1080x2204` window — a 607 px strip in the middle of the screen, which is what the user describes as "reel size". | `shots/13.3-player-ui.xml`; no `requestedOrientation` in the player, `MainActivity` or the manifest | `core/PlayerOrientationPolicy` + the overlay requests `sensorLandscape` for landscape video, keeps portrait for vertical video, hides the system bars while playing and restores both on close |
| P-02 | **P1** | The player never sets `FLAG_KEEP_SCREEN_ON`, so the screen sleeps mid-playback. MovieBox's player spec is explicit: *16:9 landscape; keep screen on*. | no `KEEP_SCREEN_ON` in the tree | Flag set on enter, cleared on exit |
| P-03 | **P2** | No aspect control. MovieBox's player can switch fit/fill; ours is hard-wired to `RESIZE_MODE_FIT` and a "zoom" for cropped content is impossible. | `FlixPlayerOverlay.kt:621` | Fit/Fill toggle in the player bar, per session |
| P-04 | **P2** | The player controls follow the phone orientation only, so in portrait the top/bottom bars squeeze the video further; there is no way to lock the player to landscape either. | same as P-01 | Bars are drawn against the actual window insets after the orientation switch; a lock-to-portrait path remains for vertical video |
| P-05 | **P2** | Reel sizing had no rule behind it: `FlixShortsScreen` is reel-portrait because it happens to be a vertical pager, and the main player had no notion of "this stream is vertical", so the two surfaces could drift. | `FlixShortsScreen.kt:174`, no policy anywhere | `PlayerOrientationPolicy.orientation(..., reelSurface = …)` states the rule in one place: reels and vertical streams are portrait, everything else landscape; the shorts surface keeps its own full-bleed pager |

## Verification

On `emulator-5554` (AOSP ATD, Android 13, no KVM — see `AGENTS.md` for the slow-emulator caveats).

**Downloads, end to end.** Opening *The Transformers* (detail → *Download episode*) produced a
real HLS download:

- `DownloadService: HLS variants: 360p@900000` → `HLS rendition 640x360 (900000 bps) for 1080p`,
  i.e. the master playlist is parsed and the only advertised rendition is the one taken.
- `The_Transformers___S1___Ep1___Episode_1.ts` finished at 136,537,632 bytes with first byte
  `0x47` — a genuine MPEG-TS stream, saved with the container's own extension (D-05, D-08).
- The Downloads row read *"Ready to play offline"*; after D-12 the same row plays.
- Pressing the new player download button on a live stream queued
  *"The Transformers · 360p"* with `quality = 360p` in `download_queue.json`, downloaded all
  344/344 segments to a second 136,537,632-byte file and finished (D-03, D-13).
- Queue state after completion: `status 3`, `segmentIndex 344 / totalSegments 344` for both tasks.

**Offline playback.** Before D-12, *Play* on the completed row showed *Source error* and logcat
carried `ClassCastException: FileURLConnection cannot be cast to HttpURLConnection`. After the
`DefaultDataSource` fix the same row plays: window `2204x1080`, `Offline · 1080p` (that row predates D-13, so it still
shows the requested tier), duration 22:54, seek to 2:13 — the file that was downloaded is the file
that plays.

**Player.** The overlay now runs in a `2204x1080` window (portrait `1080x2204` before), the
system bars are gone, close restores portrait, and the control bar exposes
*Download this video*, *Quality*, *Subtitles*, *Playback speed*, *Aspect ratio: Fit* (tapping it
cycles to *Stretch*), *Picture in picture* and *Lock controls* (P-01 … P-05).

**Unit tests.** `./gradlew :app:testDebugUnitTest` → 197 tests, 0 failures, including
`DownloadQualityPolicyTest`, `HlsPlaylistTest`, `HlsCryptoTest`, `PlayerOrientationPolicyTest`.
`./gradlew :app:assembleDebug` → BUILD SUCCESSFUL.

**Not exercised here.** The metered-network gate (the emulator network is never metered), the
Wi-Fi-only resume path, AES-128 and byte-range playlists (the CDN offers plain TS for this title),
DASH refusal, and PiP (`pm list features` on ATD has no `picture_in_picture`). Those paths are
covered by the unit tests and by reading, not by a device run.

## Status

D-01 … D-13 and P-01 … P-05 are fixed on `feat/design-system-v12`. The two "nothing downloads"
causes (D-01 quality label, D-02 Wi-Fi gate) are the ones that reproduced for every content type;
D-12 was the reason a finished download still looked broken, and the rest hardened the path so a
download that starts also plays.
