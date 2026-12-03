# Device test plan — confirm each finding with taps

Install 13.2 first: `https://work-1-bxivtdybxcfvevdx.prod-runtime.all-hands.dev/flixvora/Flixvora.apk`
Screenshots go to `https://work-1-bxivtdybxcfvevdx.prod-runtime.all-hands.dev/upload`

Tick each row and attach a screenshot when it fails. The ID links to `00-BUG-LIST.md`.

## A. Playback

| # | Steps | Pass looks like | ID |
|---|---|---|---|
| A1 | Me → Connection check → Run | Playback · movie shows `N stream(s) for …` | FLX-002/004 |
| A2 | Same screen | Playback · series shows streams for S1E1 | FLX-030 |
| A3 | Same screen | Playback · live shows a URL | FLX-008 |
| A4 | Open a movie → Play | video starts within ~5 s; if not, note the toast text | — |
| A5 | Player → subtitles sheet | more than "External" (i.e. language choices) | FLX-002 |
| A6 | Settings → Stream quality → 480p → play a new title → Connection check → Playback · movie | stream quality reflects 480p (currently will not) | FLX-004 |
| A7 | Play a series you have already watched | Play resumes at the last episode, not S1E1 | FLX-030 |
| A8 | Finish an episode with autoplay on, opened from Search | next episode starts | FLX-010 |
| A9 | Anime title → Play | one real source per quality seen in the sources sheet | FLX-005 |
| A10 | Sports → tap a live match | stream plays; note any 403 | FLX-006 |
| A11 | Shorts tab → swipe 10 clips | all play, none adult-locked in Kids profile | FLX-027 |
| A12 | Music (tab 4) title → Play | plays; note whether it is audio-first | FLX-013 |

## B. Live TV / EPG

| # | Steps | Pass looks like | ID |
|---|---|---|---|
| B1 | Live TV tab | channels load on open, no blank state | — |
| B2 | Watch a channel | stream plays | FLX-008 |
| B3 | Look at guide header time | "Now HH:mm" equals the clock after 2 minutes | FLX-016 |
| B4 | Switch country, wait for reload | selected channel stays selected | FLX-017 |
| B5 | Scroll channel list to the end | "load more" exists or all channels reachable (currently capped at ~60) | FLX-018 |
| B6 | Watch a channel across a programme boundary | ON AIR badge moves to the next slot | FLX-014/015 |

## C. Home / browse / search

| # | Steps | Pass looks like | ID |
|---|---|---|---|
| C1 | Cold start on mobile data | rails appear progressively, not a blank 10 s | FLX-022 |
| C2 | Tap Anime chip | only anime titles | fixed 13.1 |
| C3 | Tap Movies chip | only movies | fixed 13.1 |
| C4 | Switch chips quickly 5 times | last chip label matches its rows | — |
| C5 | Browse a category, scroll to bottom | keeps loading while titles remain | FLX-025 |
| C6 | Turn on airplane mode, open Browse | an error with Retry, not "end of list" | FLX-026 |
| C7 | Search "a" then scroll | pagination stops only at real end | FLX-028 |
| C8 | Kids profile → Search "18+" | no restricted results | FLX-027 |

## D. Settings / profile

| # | Steps | Pass looks like | ID |
|---|---|---|---|
| D1 | Set Download quality 480p, download a movie | file is ~480p size | FLX-033 |
| D2 | Toggle Data saver, play a title | lower quality / less data | FLX-034 |
| D3 | Toggle Auto-delete watched, finish an episode | download disappears | FLX-035 |
| D4 | Set PIN, stay in Main profile, play an adult-flagged title | PIN prompt appears (currently does not) | FLX-037 |
| D5 | History → Clear all | confirmation dialog (currently deletes instantly) | FLX-039 |

## E. Updater

| # | Steps | Pass looks like | ID |
|---|---|---|---|
| E1 | Me → Check for updates | "Update available: v13.2" or "latest" | — |
| E2 | Tap the update row | an APK downloads and installs in-app (currently opens a browser) | FLX-040/041 |
| E3 | After download | hash checked before install | FLX-042 |

## Reporting

For every failed row send: screenshot + the exact toast/message + the screen name.
I will convert it into a fixed finding, patch it, and ship the next build.
