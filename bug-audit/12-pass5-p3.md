# Pass 5 — P3 polish (Flixvora 13.3, code 82)

P1 and P2 are closed (`10-pass3-findings.md`, `11-pass4-p2.md`). This pass takes the P3 band:
copy and formatting that is wrong but not broken. Nothing here changes behaviour; every item is
a string the user reads.

Legend — **P0** dead feature, **P1** unreliable/silently ignored, **P2** wrong behaviour,
**P3** cosmetic.

## Re-check of the pass-1 P3 list

| ID | Claim | Verified |
|---|---|---|
| FLX-012 | resume writes throttled | Yes — 10 s delta guard in `saveProgress` |
| FLX-013 | audio-first music surface | Yes — `FlixPlayerOverlay` audio layout + queue |
| FLX-019 | channel thumbnails | Yes — payload thumb, monogram fallback |
| FLX-020 | audio-only action visible | Yes |
| FLX-021 | guide spinner per channel | Yes — set of ids |
| FLX-029 | home skeletons | Yes |
| FLX-032 | comment/staff caches capped | Yes — 24 entries |
| FLX-038 | subtitle size live update | Yes — `update` block re-applies |
| FLX-039 | destructive actions confirm | Yes |
| FLX-043 | version compare | Yes — `versionCode` first |
| FLX-045 | HLS resume | Yes — `segmentIndex` persisted |
| FLX-049 | manifest download path | Yes — relative + resolver |
| FLX-050 | signing key hygiene | Yes — validation + example file |
| B19 | manual update check always reports | Yes — `release == null` sets a message and a toast |
| B20 | genre chips show raw tokens | Yes — model trims every split part |
| B22 | progress saved on back press | Yes — `onDispose` reports position |

## New P3 findings

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| N-28 | P3 | Every count is written as `"$n titles"`, so one item reads "1 titles". Same for episodes and tasks ("1 episodes · 120 MB"). | `FlixHistoryScreen`, `FlixWatchlistScreen`, `FlixSearchScreen`, `FlixHomeScreen`, `FlixDownloadsScreen` | `core/TextPlural.count()` — "1 title", "2 titles" — used at every count site |
| N-29 | P3 | Sizes are printed as whole megabytes, so a 4 GB download reads "4096 MB" and the storage meter "8192 MB". | `FlixDownloadsScreen`, `FlixMeScreen`, `FlixSettingsScreen`, `FlixDetailScreen` | `core/ByteSize.fromMb()` — "512 MB", "1.4 GB", "4 GB" |
| N-30 | P3 | "Continue watching" is ordered by percent watched, so a 90%-done title from last week sits above the one you stopped watching an hour ago. | `FlixHomeScreen.continueWatching` (`sortedByDescending { continueProgress }`) | `core/ContinueWatchingOrder.byRecency()` — history order first, percent only as a tie-break for titles history does not know |
| N-31 | P3 | Watch time is printed in raw minutes: the rewards screen says "600 min watched so far" instead of "10h". | `FlixRewardsScreen` (two sites) | `core/DurationText.fromMinutes()` — "45 min", "1h 05m", "10h" |

## Test coverage added

| Test | Covers |
|---|---|
| `core/TextPluralTest` | N-28: zero, one, many, explicit irregular plural |
| `core/ByteSizeTest` | N-29: MB below 1 GB, exact GB, one decimal, large values, zero |
| `core/ContinueWatchingOrderTest` | N-30: recency wins over percent, unknown ids after known, stable for equal input |
| `core/DurationTextTest` | N-31: minutes under an hour, exact hour, hour + minutes, zero |

## Not in this pass

42 toasts in `FlixvoraViewModel` are hardcoded English, so they stay English in the Hindi UI.
Moving them to `strings.xml` with `values-hi` entries is a mechanical change across one file and
two resource files; it is recorded here so it is not mistaken for "done".
