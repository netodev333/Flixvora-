# Downloads and updater

## Download service

Design (good): foreground service, single queue, persisted task list, `Range` resume for
direct files, HLS playlist + segment download, pause/resume/cancel by id, notification.

Open findings:

- **FLX-033** the download-quality setting is ignored; the service stores whatever URL play-info
  returned, so "480p" users still download 1080p files.
- **FLX-044** strictly serial with `Thread.sleep(800)` between tasks.
- **FLX-045** HLS jobs restart from the first segment after resume (only MP4 resumes with `Range`).
- **FLX-039** cancel deletes the partial file at once; no undo.
- Progress is republished on every write batch; with a slow CDN this can be chatty (low impact).

## Update check

`checkForUpdates()` → `fetchLatestRelease()` tries `BuildConfig.UPDATE_MANIFEST_URL` then
`UPDATE_MANIFEST_URL_2` and parses either a GitHub releases JSON array/object or our manifest.

What the parser reads:

```
tag_name      or versionName     → version
assets[].browser_download_url    → apkUrl
html_url                         → releaseUrl
body                             → notes
```

What our published manifest (`dist/flixvora/version.json`) actually contains:

```
versionName, versionCode, changelog, forceUpdate, downloadUrl, sha256, sizeBytes
```

Result:

- **FLX-040** `downloadUrl` is never read → `apkUrl` stays null → pressing the update row says
  "No update download available" even though a newer version was detected.
- **FLX-041** `downloadUpdate()` opens the URL in a browser (`Intent.ACTION_VIEW`). There is no
  download-to-FileProvider + `ACTION_VIEW` on `application/vnd.android.package-archive` step,
  although `REQUEST_INSTALL_PACKAGES` and the FileProvider are declared for exactly that.
- **FLX-042** `sha256` and `sizeBytes` are ignored: the APK is never verified.
- **FLX-043** version ordering is string based.

Also: `forceUpdate` is ignored, and `versionCode` (the only reliable monotonic field) is ignored.

## Release build

- `build_release.sh` signs with `release-key.jks` + `key.properties` (FLX-050).
- `version.properties` drives `versionName`/`versionCode`; currently 13.2 / 81.
- APK is rebuilt and published to `dist/flixvora/` for the local update server.
