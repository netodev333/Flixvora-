# Home, navigation, search, browse, detail

## Home feed

`loadHome()` builds a single `HomePayload` and only then updates state.

```
trending(30)  ─┐
anime rails   ─┤ all awaited, 12–15 s timeouts each
10 tab feeds  ─┘ → rails → liveCatalog
```

Problems:

- **FLX-022** nothing paints until the slowest request finishes. On 4G this is a visible blank screen.
- **FLX-023** 10 signed tab calls at once; upstream throttling degrades several rails simultaneously.
- **FLX-024** `addRail()` dedupes by `id.ifBlank { title.lowercase() }`, so two sections with the same title (e.g. "Trending" from two tab feeds) collapse into one.
- **FLX-029** no skeletons, just a spinner.
- Rails are not filtered by profile, only `liveCatalog` is (**FLX-027**).

Home chips (Movies / TV Shows / Anime / Asian …):

- Fixed in 13.1: each chip now owns `categoryItems` with loading/empty/retry and the generic rails hide while a chip is active.
- Still open: switching chips quickly can interleave two responses; the last writer wins and the chip label may not match the rows shown (**needs device confirmation**).
- Chip content is not cached: every switch refetches 50 titles.

## Browse (category / "see all")

- Page size 50, but "load more" requires `items.size >= 20` (**FLX-025**) → a 10-item page that is not the last one ends the list.
- Failures are swallowed into an empty list (**FLX-026**), so an error looks like "the end".
- No profile filter (**FLX-027**).

## Search

- 350 ms debounce before the query runs; results merge MovieBox + AniFam and dedupe by id.
- Exhaustion requires both backends to return nothing (**FLX-028**); one dead backend keeps "load more" alive forever.
- Recent searches and suggestions exist and are stored in prefs.
- Search results are not filtered by kids profile (**FLX-027**).

## Ranking

- `getRankingList` respects the adult preference but not the profile (**FLX-027**).
- Rank category switch clears items and refetches (fine), but a failed fetch leaves an empty list with no error row.

## Detail screen

- Play button: series always lands on S1E1 (**FLX-030**).
- Episode sheet: `onPlayEpisode(seasonNumber, ep)` → `playEpisode`, correct.
- Comments and staff are fetched per title and cached in maps with no eviction (**FLX-032**).
- `selectedDetail` is a single slot; opening another title while one is loading can briefly show the previous title's comments/staff (**FLX-031**).
- VIP-locked titles show a lock but the Play button still attempts resolution; the failure toast is generic.

## Navigation shell

- Bottom tabs: Home, Live TV, Watchlist, Downloads, Me. Overlays: Search, Settings, Rank, Offers,
  Rewards, History, Diagnostics, Inbox.
- Back handling: overlay stack closes one level at a time; player closes on back with progress saved.
- TV mode (`toggleTvMode`) swaps into a leanback-style layout; not exercised at runtime here.

## Widgets

Four widget providers are declared (ContinueWatching, Trending, etc.). They read the same
repository but refresh only on their update period; with the region-gated upstream they will
render empty on a fresh install. Not testable here.
