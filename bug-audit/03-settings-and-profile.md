# Settings, profiles and controls that do nothing

Every switch in Settings was traced to its consumer. A control with no consumer is a bug,
because the UI promises behaviour the app never performs.

## Dead controls (stored, never read)

| Control | Preference | Written by | Read by | ID |
|---|---|---|---|---|
| Subtitle language | `subtitleLanguage` | `setSubtitleLanguage` | nothing (player uses the first track) | FLX-003 |
| Stream quality | `defaultStreamQuality` | `setStreamQuality` | nothing (`getPlayInfo` hardcodes 1080p) | FLX-004 |
| Download quality | `defaultDownloadQuality` | `setDownloadQuality` | nothing (DownloadService has no quality logic) | FLX-033 |
| Data saver | `dataSaver` | `setDataSaver` | nothing | FLX-034 |
| Auto-delete watched | `storageAutoDeleteWatched` | `setAutoDeleteWatched` | nothing | FLX-035 |
| Active categories | `activeCategories` | legacy | nothing at all | FLX-036 |

## Controls that work

| Control | Notes |
|---|---|
| WiFi-only downloads | enforced in `DownloadService.isMetered()` |
| Subtitle size | passed to the player's caption style |
| Accent theme | drives `LocalAccentTheme` |
| App language | `AppCompatDelegate.setApplicationLocales` |
| Autoplay next | honoured by the player, but only for titles present in `liveCatalog` (FLX-010) |
| Notifications | schedules/cancels `NotificationSyncWorker` |
| Adult content | gate for `safeCatalog` only, see below |

## Parental PIN and profiles

- Profiles: `MAIN`, `KIDS`, `ADULT`.
- PIN is requested when switching **into** ADULT from a locked state, and when leaving KIDS.
- Not requested for: playing an adult-flagged title, opening a rank/browse list that contains
  one, or turning adult content on through any path other than the profile switch (**FLX-037**).
- Kids filter runs in `safeCatalog` only (**FLX-027**), so Search, Browse, Rank, Shorts and
  detail rails bypass it.
- `KIDS` filter checks `isRestricted` (mapped from `isAdult`) and `ageRating in {R, TV-MA, 18+}`.
  Titles with a blank rating pass by design — worth tightening, but that is a product decision.

## Destructive actions

- History: "Clear all" deletes every row on one tap, no dialog (**FLX-039**).
- Downloads: cancel deletes the `.part` file immediately, no undo.

## Storage / data

- Storage directory is app-external (`storageDir()`), downloads survive reinstall only if the
  directory is kept by the OS; no export/import.
- Downloaded files are played through `DownloadStore.resolveLocalFile(title)` which sanitises the
  title into a filename; two titles that sanitise to the same name collide (**possible**, not
  reproduced at runtime).
