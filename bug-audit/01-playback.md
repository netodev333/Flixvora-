# Playback paths — what happens when you press Play

Traced end to end: UI tap → ViewModel → repository → on-device proxy (`127.0.0.1:3000`)
→ ExoPlayer. Bugs are numbered as in `00-BUG-LIST.md`.

## 1. Movie (MovieBox)

1. `FlixDetailScreen` Play → `playTitle(item)` → `play(item, 0, 0)`
2. `resolveStreams()` → `repository.getPlayInfo(id, 0, 0)` (quality hardcoded `1080p` — FLX-004)
3. `MovieBoxSignatureInterceptor` rewrites `subject-api/play-info` → proxy `GET /stream/{id}?season=0&episode=0`
4. Proxy tries `/play-info/v2`, then legacy `/play-info`, then rebuilds a signed DASH manifest from `signCookie` (`StreamUrlPolicy.authorizedManifestUrl`), adding mirror resources the body omits
5. Streams are filtered: blank URL and `isDecoyUrl` are dropped, sorted by quality number
6. Sources built by `toStreamSources()`, headers by `buildHeaders()`
7. ExoPlayer plays `best.url`; on error `playNextStreamSource()`

Breaks here:

- **FLX-001** (fixed 13.2) failed URL re-offered forever → black screen
- **FLX-002** only the first subtitle is attached
- **FLX-004** quality preference ignored
- **FLX-009** resume above 60 s depends on the prompt
- **FLX-046** media host hardcoded

## 2. Web series / season + episode

Same as movie, but `playEpisode(item, season, ep.number)` and the resolver tries
`(season, episode)` first, then `(1,1)`, `(0,1)`, `(1,0)`.

- **FLX-030** detail Play for a series calls `playTitle`, which resolves to `(0,0)` → fallback `(1,1)` → Play opens **S1E1**, not the last watched episode
- **FLX-010** next-episode autoplay only works when the title sits in `uiState.liveCatalog`; from search/rail/rank it silently stops
- **FLX-012** progress is written every 15 s

## 3. Anime (AniFam catalogue)

1. Catalogues prefixed `anifam_`; `getPlayInfo` routes to `aniFamApi.playEpisode(epId, track=sub|dub)`
2. Server resolution: requested `server_id` → first `hls` source → first source with `server_id` → any source
3. `media_headers` become the cookie/header string; qualities become separate sources

- **FLX-005** every quality label reuses the same URL → duplicate/fake sources
- Dub fallback only happens when the sub track produced zero streams
- Subtitle labels are cleaned ("Subtitled by …" → English), but still only one track reaches the player (FLX-002)

## 4. Sports / cricket

1. `FlixSportsScreen` lists matches; each carries a `playPath`
2. `playSportMatch` → `repository.resolveSportStream(path)`
3. Proxy `GET /api-proxy/{path}` returns an HTML/JSON page; a regex extracts the first `http…(m3u8|mp4|flv)`
4. That single URL plays with no extra headers

- **FLX-006** extension-less HLS, relative playlists, multi-candidate pages and Referer-protected CDNs all fail
- **FLX-007** no error detail is recorded
- No quality/source selection for matches

## 5. Live TV

1. `refreshLiveTv()` loads up to 6 pages (FLX-018) with 4 levels of fallback (preferred country → US → iptv-org preferred → iptv-org "in")
2. `channel.playUrl` seeds `channelStreamUrls`; otherwise `getTvChannelStream(id)` asks the catalogue
3. `playChannel()` opens the player in live mode (`isLive = true`, progress not saved)

- **FLX-008** first stream only, no fallback
- **FLX-011** URL cache is memory-only
- EPG: `getChannelGuide` digs the schedule out of the untyped payload; today that yields nothing (**FLX-014**), and cached guides never refresh (**FLX-015**)

## 6. Music (tab 4)

There is no music pipeline. Tab 4 titles go through the normal video path.
`minimizeToBackgroundAudio()` moves the video player's audio to a background player when
the user enables it. No audio-only UI, queue, lock-screen next/previous (**FLX-013**).

## 7. Shorts

`loadShorts()` fills `shorts` with `ShortClip`s and the shorts screen plays them with the
same ExoPlayer overlay. Nothing in the shorts path applies the profile filter (**FLX-027**),
so restricted clips are reachable from a Kids profile.

## 8. Downloads as a playback source

`DownloadStore.resolveLocalFile()` plays the finished file from app storage.
Downloads ignore the quality preference (**FLX-033**) and restart HLS jobs from zero (**FLX-045**).
