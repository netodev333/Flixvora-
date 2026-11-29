# Runtime environment — what could and could not be tested here

## Emulator attempt (done, documented)

| Step | Result |
|---|---|
| Host virtualisation | `/dev/kvm` **missing**, no `vmx`/`svm` in `/proc/cpuinfo` → no hardware acceleration |
| Emulator + image | `emulator` 37.3.10 and `system-images;android-34;google_apis;x86_64` installed successfully |
| AVD | `flix` created (Pixel 5 profile, 1080×2340) |
| Boot attempt 1 | `emulator -accel off` → `ERROR: Software CPU emulation (-accel off) is not supported` |
| Boot attempt 2 | `ANDROID_I_WANT_MY_TCG=yes` → boots, but takes ~25 minutes and `system_server` raises "**Process system isn't responding**" |
| APK install | `adb install -r Flixvora.apk` → Success (installed in ~2 min under TCG) |
| Launch | `com.flixvora.app/com.flixvora.MainActivity` starts, notification permission dialog appears behind the system ANR dialog |
| Network | `eth0` present but DOWN, `wlan0` NO-CARRIER, `Active default network: none`. Manual `ip addr add 10.0.2.15/24` works, but Android policy routing never picks the interface up, so the app sees "no internet" |

Consequences:

- **No playback test is possible on this host.** No KVM → the guest is emulated instruction by
  instruction; ExoPlayer would never decode video in real time even if networking worked.
- The emulator also has **no working network**, so catalogue, proxy and stream tests are impossible
  there (the app's own proxy runs inside the guest, but it cannot reach the upstream).
- What the emulator did prove: the APK installs, the launcher activity resolves, the app starts,
  the POST_NOTIFICATIONS request fires. No crash on cold start.

## Container-side network

| Target | Result |
|---|---|
| `https://api6.aoneroom.com/` | HTTP 404 at root (reachable, no route on `/`) |
| `https://iptv-org.github.io/api/channels.json` | HTTP 200 |
| MovieBox content routes | not callable without app signing, so no direct stream probing from here |

## What was verified instead

1. **Full source trace** of every feature (see the other files here).
2. **Your device screenshot** (13.1, Connection check): proxy, catalogue, Movies tab, search,
   Live TV, VIP all green → the app's network/signing layer works on your phone.
3. `:app:compileDebugKotlin` and the signed release build both succeed (13.2 / 81).

## Honest conclusion

Video playback for movies, series, anime, sports, live TV, music and shorts **cannot be proven
working from this environment**. Every claim about what plays must be confirmed on your phone, and
the app's new playback probes (movie / series / live) exist exactly for that.
