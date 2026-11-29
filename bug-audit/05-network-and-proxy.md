# Network, proxy and signing

## Topology

```
app (Retrofit, MovieBoxSignatureInterceptor)
  └─ mockHost rewrite ──► http://127.0.0.1:3000  (LocalMovieBoxServer)
                              ├─ signs with the real app credentials
                              ├─ caches GET responses
                              └─ falls back to https://api6.aoneroom.com (hardcoded)
```

Route mapping performed by the interceptor (all confirmed present):

| Retrofit call | Proxy route |
|---|---|
| `subject-api/play-info` | `GET /stream/{id}?season&episode&quality&resource_id` |
| `subject-api/get` | `GET /detail/{id}` |
| `subject-api/trending` | `GET /trending` |
| `subject-api/search` | `GET /search?q&page` |
| `home/v2/get-list`, `detail-rec`, `tab-operating-page`, `bottom-tab`, `subject-api/*` | passthrough `/api-proxy/...` |

## Findings

- **FLX-046** both the API host and the authorised media host are literals
  (`api6.aoneroom.com`, `sbcdn5.hakunaymatata.com`). A vendor move breaks playback with no
  fallback and no config option.
- **FLX-047** cache TTLs are fixed; only bodies with `code != 0/200` are excluded from the cache,
  which is correct, but a successful-shape "0 streams" body is cached for its full window.
- **FLX-048** 25 s connect / 30 s read timeouts, and the home payload fans out 12 calls, so a
  single slow route delays everything.
- Decoy detection (`StreamUrlPolicy.isDecoyUrl`) matches known placeholder clips and the
  `macdn.aoneroom.com` host. Correct for today's responses; hardcoded hashes will rot.
- Signed manifest reconstruction (`authorizedManifestUrl`) requires the CloudFront policy to name
  `/dash/{subjectId}_{season}_{episode}_*` on the authorised host; a policy shaped differently is
  rejected, which silently degrades to decoy-only results (the current "no stream" case).
- `dist/flixvora/version.json` advertises the sandbox preview host as `downloadUrl`
  (**FLX-049**), so the updater link dies when the sandbox stops.

## What the device proved

From your Connection check screenshot (real phone, 13.1):

```
Proxy server ............ listening
Catalogue (trending) .... 4 titles   (probe asks for 3)
Category tab (Movies) ... 337 titles
Search .................. 82 hits
Live TV (IN) ............ 10 channels
VIP detail .............. level=0
Last playback attempt ... no play attempt yet in this session
```

Conclusion: signing, proxy, catalogue, search, live TV and VIP route are all healthy from India.
The failure the user reports must be in the play step (per-title stream resolution or the player),
not in reachability — which is why 13.2 adds movie/series/live playback probes.
