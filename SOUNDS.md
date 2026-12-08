# Bundled UI sounds

The 19 clips in `app/src/main/res/raw` are the sound set of **Orion Store**
(`RookieEnough/Orion-Store`, release `3.5.6`, `app-release.apk`), copied byte for byte and
renamed to Flixvora's event names. The point of copying rather than synthesising is that these
are the sounds the product is meant to have; they are not ours to redesign.

| Flixvora clip | Orion resource | Length | Notes |
|---|---|---|---|
| `sfx_tap` | `ui_click` | 36 ms | every card, chip and row |
| `sfx_tab_tick` | `dial_tick` | 28 ms | bottom-bar tab change |
| `sfx_toggle` | `volume_adjust` | 95 ms | switches and settings rows |
| `sfx_rail_swipe` | `recommended_carousel_swipe` | 245 ms | poster rail, deliberately quiet |
| `sfx_card_swipe` | `app_card_row_swipe` | 135 ms | hero deck step |
| `sfx_nav_swipe` | `dock_nav_swipe_left` | 223 ms | pager settle |
| `sfx_grid_scroll` | `screenshot_scroll` | 145 ms | grid / feed row |
| `sfx_search_open` | `search_activate` | 110 ms | search field focus |
| `sfx_wishlist_add` | `wishlist_add` | 310 ms | saved to My List |
| `sfx_remove` | `apk_delete` | 260 ms | removed, deleted, cleared |
| `sfx_profile_switch` | `stacked_pill_nav_up` | 238 ms | Safe / Adult switch |
| `sfx_download_start` | `download_start` | 280 ms | download queued |
| `sfx_download_done` | `app_installed` | 580 ms | download finished |
| `sfx_download_failed` | `install_blocked` | 240 ms | download failed |
| `sfx_update` | `update_available` | 360 ms | newer build found |
| `sfx_play` | `orbit_add` | 460 ms | playback starts |
| `sfx_pause` | `app_uninstall` | 420 ms | playback pauses |
| `sfx_pin_ok` | `leaderboard_submit` | 480 ms | PIN accepted |
| `sfx_pin_error` | `install_blocked` | 240 ms | PIN rejected |

All are mono 16-bit PCM at 48 kHz, start and end at exact silence, and peak between 0.04
(`sfx_card_swipe`) and 0.79 (`sfx_download_start`). `SfxResourceTest` enforces those properties.

## Licence

Orion Store is distributed under the **GNU GPL v3**. These audio files travel with it, so
redistributing them inside Flixvora means the combined work has to comply with the GPL: the
source stays public and the GPL notice is kept. If that is not acceptable, replace the clips —
the engine only cares that each `Sfx` resolves to a decodable mono WAV, so any replacement set
works without a code change.
