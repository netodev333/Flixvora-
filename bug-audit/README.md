# Flixvora audit — bug folder

Static + runtime audit of the Flixvora Android app (`com.flixvora.app`), version **13.2 / code 81**.
Nothing in this folder fixes anything. It only records what is broken, where, and how it shows up.

## Files

| File | Contents |
|---|---|
| `00-BUG-LIST.md` | Master list, every finding with ID, severity, evidence, fix hint |
| `01-playback.md` | Movies, series, anime, sports, live TV, music, shorts — play paths |
| `02-home-and-navigation.md` | Home feed, chips, browse, search, rank, detail screen |
| `03-settings-and-profile.md` | Settings controls that do nothing, PIN, profiles, kids mode |
| `04-downloads-and-updater.md` | Download service, update check, install flow |
| `05-network-and-proxy.md` | On-device proxy, signing, caching, hardcoded hosts |
| `06-runtime-environment.md` | What was and was not testable here (emulator + region limits) |
| `07-device-test-plan.md` | Exact taps to run on your phone so each item can be confirmed |
| `09-pass2-findings.md` | Second pass (13.3): 16 findings, each with the fix and the test that covers it |
| `12-pass5-p3.md` | Fifth pass (13.3): P3 copy/format — "1 titles", "4096 MB", "600 min watched", and Continue Watching ordered by percent instead of recency |
| `11-pass4-p2.md` | Fourth pass (13.3): the P2 band — widget poster memory, a search paging deadlock, an unbounded catalog pool, downloads stuck on "Waiting for Wi-Fi", repeated deep links ignored |
| `10-pass3-findings.md` | Third pass (13.3): the P1 items pass 2 called fixed but only half-fixed — casting, cold-start proxy race, read-time profile filtering — plus what is still unverified at runtime |

## Scope

Everything the app can show or play was traced through the code:

- Home: hero, rails, category chips, coming soon, continue watching
- Movies, series (seasons/episodes), anime (AniFam), shorts, music tab, sports/cricket, live TV + EPG
- Detail screen, player (sources, subtitles, tracks, resume, next episode, audio only)
- Search, browse/pagination, ranking, watchlist, history
- Downloads, widgets, notifications, inbox, rewards, offers, VIP
- Settings: quality, data saver, subtitles, PIN, profiles/kids, language, storage
- Update flow, on-device proxy (routes, signing, cache), signing/release config

## Severity scale

- **P0** — feature is dead or content cannot play at all
- **P1** — feature works only sometimes, or a control silently does nothing
- **P2** — wrong behaviour / data leak / UX break, workaround exists
- **P3** — cosmetic or nice-to-have

## Headline numbers

| Severity | Count |
|---|---|
| P0 | 2 |
| P1 | 12 |
| P2 | 21 |
| P3 | 16 |

Total: **51 entries** = 50 open findings (FLX-001…FLX-050) + 3 already fixed in 13.1/13.2, which are kept for the record.
