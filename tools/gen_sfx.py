#!/usr/bin/env python3
"""Synthesise the bundled UI sound effects into app/src/main/res/raw.

Every clip is generated from scratch here (sine/noise synthesis, no samples taken from
anywhere), so the app ships only audio it owns. Re-run after changing a recipe:

    python3 tools/gen_sfx.py

Design rules, all of them audible:

* 44.1 kHz mono 16-bit. At 22.05 kHz every harmonic above 11 kHz folded back into the
  audible band, which is what made the first set sound metallic.
* Additive tones only, with harmonics dropped above 0.42 * SR, so nothing aliases.
* A short filtered-noise click plus a pitched body that drops in pitch as it decays. A
  pure sine reads as a test tone; the drop is what makes it read as a tap.
* Everything goes through high-pass 90 Hz -> low-pass 7.5 kHz -> soft saturation. The
  low-pass is what removes the hiss; the saturation rounds the peaks that a phone
  speaker would otherwise clip.
* Peak ceilings per group, not one global level: a scroll tick must never compete with
  an alert, and two clips at once must still fit under 0 dBFS.
"""
from __future__ import annotations

import math
import os
import random
import struct
import wave

SR = 44_100
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")

# Loudness targets in LUFS, measured over the 400 ms window a listener actually integrates. A
# click and a chime normalised to the same peak are not the same loudness: the short one always
# loses, which is why the first set had taps nobody heard next to the download arpeggio.
TAP_LUFS = -25.0
SCROLL_LUFS = -28.0
ACTION_LUFS = -22.0
NOTIFY_LUFS = -21.0

# -6 dBFS is the hard ceiling: SfxResourceTest enforces it, because two clips at once on a
# phone speaker clip below that. The ceiling wins over the loudness target.
PEAK_CEILING = 0.46

NYQUIST_GUARD = 0.42 * SR


def _frames(seconds: float) -> int:
    return max(1, int(SR * seconds))


# ---------------------------------------------------------------- filters


def _biquad(buf: list[float], b0: float, b1: float, b2: float, a1: float, a2: float) -> list[float]:
    out = [0.0] * len(buf)
    x1 = x2 = y1 = y2 = 0.0
    for i, x in enumerate(buf):
        y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        out[i] = y
        x2, x1 = x1, x
        y2, y1 = y1, y
    return out


def _k_weight(buf: list[float]) -> list[float]:
    """ITU-R BS.1770 K-weighting: the +4 dB shelf and the 38 Hz high-pass a meter uses."""
    f0, gain_db, q = 1681.97, 3.999843853973347, 0.7071752369554196
    a_amp = 10.0 ** (gain_db / 40.0)
    w = 2.0 * math.pi * f0 / SR
    alpha = math.sin(w) / (2.0 * q)
    cosw = math.cos(w)
    sa = math.sqrt(a_amp)
    b = [
        a_amp * ((a_amp + 1.0) + (a_amp - 1.0) * cosw + 2.0 * sa * alpha),
        -2.0 * a_amp * ((a_amp - 1.0) + (a_amp + 1.0) * cosw),
        a_amp * ((a_amp + 1.0) + (a_amp - 1.0) * cosw - 2.0 * sa * alpha),
    ]
    a = [
        (a_amp + 1.0) - (a_amp - 1.0) * cosw + 2.0 * sa * alpha,
        2.0 * ((a_amp - 1.0) - (a_amp + 1.0) * cosw),
        (a_amp + 1.0) - (a_amp - 1.0) * cosw - 2.0 * sa * alpha,
    ]
    shelf = _biquad(buf, b[0] / a[0], b[1] / a[0], b[2] / a[0], a[1] / a[0], a[2] / a[0])

    f0, q = 38.13, 0.5003270373253953
    w = 2.0 * math.pi * f0 / SR
    alpha = math.sin(w) / (2.0 * q)
    cosw = math.cos(w)
    b = [(1.0 + cosw) / 2.0, -(1.0 + cosw), (1.0 + cosw) / 2.0]
    a = [1.0 + alpha, -2.0 * cosw, 1.0 - alpha]
    return _biquad(shelf, b[0] / a[0], b[1] / a[0], b[2] / a[0], a[1] / a[0], a[2] / a[0])


def loudness_lufs(buf: list[float], window_s: float = 0.4) -> float:
    """Integrated loudness over a window no shorter than [window_s], silence-padded."""
    frames = max(len(buf), _frames(window_s))
    padded = buf + [0.0] * (frames - len(buf))
    weighted = _k_weight(padded)
    mean_square = sum(v * v for v in weighted) / len(weighted)
    return -0.691 + 10.0 * math.log10(mean_square + 1e-12)


def low_pass(buf: list[float], fc: float, q: float = 0.707) -> list[float]:
    w = 2.0 * math.pi * fc / SR
    alpha = math.sin(w) / (2.0 * q)
    cosw = math.cos(w)
    b0 = (1.0 - cosw) / 2.0
    b1 = 1.0 - cosw
    a0 = 1.0 + alpha
    return _biquad(buf, b0 / a0, b1 / a0, b0 / a0, (-2.0 * cosw) / a0, (1.0 - alpha) / a0)


def high_pass(buf: list[float], fc: float, q: float = 0.707) -> list[float]:
    w = 2.0 * math.pi * fc / SR
    alpha = math.sin(w) / (2.0 * q)
    cosw = math.cos(w)
    b0 = (1.0 + cosw) / 2.0
    b1 = -(1.0 + cosw)
    a0 = 1.0 + alpha
    return _biquad(buf, b0 / a0, b1 / a0, b0 / a0, (-2.0 * cosw) / a0, (1.0 - alpha) / a0)


def band_pass(buf: list[float], fc: float, q: float = 1.0) -> list[float]:
    w = 2.0 * math.pi * fc / SR
    alpha = math.sin(w) / (2.0 * q)
    cosw = math.cos(w)
    a0 = 1.0 + alpha
    return _biquad(buf, alpha / a0, 0.0, -alpha / a0, (-2.0 * cosw) / a0, (1.0 - alpha) / a0)


# ---------------------------------------------------------------- envelopes


def _exp_env(i: int, n: int, attack: float, tau: float) -> float:
    """Raised-cosine attack into an exponential decay. No linear ramps: they read as a click."""
    a = max(1, int(SR * attack))
    if i < a:
        return 0.5 - 0.5 * math.cos(math.pi * i / a)
    t = (i - a) / SR
    return math.exp(-t / tau)


# ---------------------------------------------------------------- sources


def tone(
    f0: float,
    f1: float | None = None,
    dur: float = 0.08,
    attack: float = 0.003,
    tau: float = 0.05,
    harmonics: tuple[tuple[float, float], ...] = ((1.0, 1.0), (2.0, 0.22), (3.0, 0.07)),
    glide_curve: float = 2.0,
) -> list[float]:
    """A pitched body whose frequency falls from [f0] to [f1] as it decays."""
    f1 = f0 if f1 is None else f1
    n = _frames(dur)
    out = [0.0] * n
    phases = [0.0] * len(harmonics)
    for i in range(n):
        t = i / n
        f = f1 + (f0 - f1) * (1.0 - t) ** glide_curve
        env = _exp_env(i, n, attack, tau)
        s = 0.0
        for k, (mult, gain) in enumerate(harmonics):
            partial = f * mult
            if partial >= NYQUIST_GUARD:
                continue
            phases[k] += 2.0 * math.pi * partial / SR
            s += gain * math.sin(phases[k])
        out[i] = s * env
    return out


def click(fc: float, dur: float = 0.006, tau: float = 0.0022, seed: int = 5) -> list[float]:
    """The transient: band-limited noise, gone in a few milliseconds."""
    rng = random.Random(seed)
    n = _frames(dur)
    raw = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    shaped = band_pass(raw, fc, q=0.9)
    return [v * math.exp(-(i / SR) / tau) for i, v in enumerate(shaped)]


def air(fc0: float, fc1: float, dur: float, seed: int = 7, q: float = 0.7) -> list[float]:
    """A whoosh: noise through a band-pass that opens up, with a soft in and out."""
    rng = random.Random(seed)
    n = _frames(dur)
    raw = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    out = [0.0] * n
    y1 = y2 = 0.0
    for i in range(n):
        t = i / n
        fc = fc0 + (fc1 - fc0) * t
        w = 2.0 * math.pi * fc / SR
        alpha = math.sin(w) / (2.0 * q)
        cosw = math.cos(w)
        a0 = 1.0 + alpha
        b0, b2 = alpha / a0, -alpha / a0
        a1, a2 = (-2.0 * cosw) / a0, (1.0 - alpha) / a0
        y = b0 * raw[i] + b2 * y2 - a1 * y1 - a2 * y2
        out[i] = y
        y2, y1 = y1, y
    env = [_exp_env(i, n, 0.35 * dur, 0.45 * dur) for i in range(n)]
    return [v * e for v, e in zip(out, env)]


# ---------------------------------------------------------------- mixing


def mix(*parts: tuple[list[float], float, float]) -> list[float]:
    """Sum (buffer, delay_s, gain) triples into one buffer."""
    total = max(int(SR * d) + len(b) for b, d, _ in parts)
    out = [0.0] * total
    for buf, delay, gain in parts:
        start = int(SR * delay)
        for i, v in enumerate(buf):
            out[start + i] += v * gain
    return out


def master(buf: list[float], target_lufs: float) -> list[float]:
    """Tone shaping, then normalise to a loudness target, then clamp to the peak ceiling."""
    out = high_pass(buf, 90.0)
    out = low_pass(out, 7_500.0)
    out = [math.tanh(1.5 * v) / math.tanh(1.5) for v in out]
    top = max((abs(v) for v in out), default=0.0)
    if top == 0:
        return out
    out = [v / top for v in out]
    gain = 10.0 ** ((target_lufs - loudness_lufs(out)) / 20.0)
    out = [v * gain for v in out]
    peak = max((abs(v) for v in out), default=0.0)
    if peak > PEAK_CEILING:
        out = [v * (PEAK_CEILING / peak) for v in out]
    # 4 ms at each end, but never more than 12% of a clip: a 30 ms tick lost a quarter of its
    # body to a fixed fade, which is why the shortest clips came out dull and quiet.
    n = len(out)
    fade = max(1, min(int(SR * 0.004), int(n * 0.12)))
    for i in range(fade):
        g = 0.5 - 0.5 * math.cos(math.pi * i / fade)
        out[i] *= g
        out[n - 1 - i] *= g
    return out


def write(name: str, buf: list[float]) -> None:
    path = os.path.join(OUT_DIR, f"{name}.wav")
    data = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, v)) * 32767)) for v in buf)
    with wave.open(path, "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(SR)
        f.writeframes(data)
    print(f"{name}.wav  {len(buf) / SR * 1000:6.0f} ms  {len(data) / 1024:5.1f} KiB")


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)

    # Tap: a wooden tick, not a beep. The body sits near 880 Hz and falls as it decays, and the
    # noise click gives the press an edge without any hiss.
    write("sfx_tap", master(mix(
        (tone(920, 760, 0.055, attack=0.0015, tau=0.016), 0.0, 1.0),
        (click(2600, 0.006, 0.0018, seed=3), 0.0, 0.30),
    ), TAP_LUFS))

    # Tab tick: same family, a fourth up and shorter, so a tab is not a card.
    write("sfx_tab_tick", master(mix(
        (tone(1245, 1120, 0.032, attack=0.001, tau=0.009,
              harmonics=((1.0, 1.0), (2.0, 0.16))), 0.0, 1.0),
        (click(3400, 0.004, 0.0014, seed=9), 0.0, 0.22),
    ), TAP_LUFS))

    # Toggle: the smallest sound in the set. A switch should be felt more than heard.
    write("sfx_toggle", master(mix(
        (tone(680, 620, 0.030, attack=0.0012, tau=0.010,
              harmonics=((1.0, 1.0), (2.0, 0.18))), 0.0, 1.0),
        (click(1800, 0.004, 0.0016, seed=17), 0.0, 0.20),
    ), TAP_LUFS))

    # Swipes: a whoosh with a pitched shadow under it, three depths. The noise is band-limited to
    # 2.5 kHz so it reads as movement, not static.
    write("sfx_rail_swipe", master(mix(
        (air(600, 1500, 0.10, seed=11), 0.0, 1.0),
        (tone(340, 520, 0.10, attack=0.012, tau=0.05, harmonics=((1.0, 1.0), (2.0, 0.10))), 0.0, 0.35),
    ), SCROLL_LUFS))

    write("sfx_card_swipe", master(mix(
        (air(420, 1200, 0.14, seed=12), 0.0, 1.0),
        (tone(240, 400, 0.14, attack=0.015, tau=0.07, harmonics=((1.0, 1.0), (2.0, 0.12))), 0.0, 0.40),
    ), SCROLL_LUFS))

    write("sfx_nav_swipe", master(mix(
        (air(520, 1700, 0.15, seed=13), 0.0, 1.0),
        (tone(300, 500, 0.15, attack=0.014, tau=0.075, harmonics=((1.0, 1.0), (2.0, 0.10))), 0.0, 0.35),
    ), SCROLL_LUFS))

    # Grid scroll: a tick, not a whoosh. One row should be countable while dragging.
    write("sfx_grid_scroll", master(mix(
        (tone(1480, 1360, 0.030, attack=0.001, tau=0.008,
              harmonics=((1.0, 1.0), (2.0, 0.12))), 0.0, 1.0),
        (click(3000, 0.003, 0.0012, seed=41), 0.0, 0.14),
    ), SCROLL_LUFS))

    # Search: two soft pings a fifth apart with an airy tail, so focus is announced, not shouted.
    write("sfx_search_open", master(mix(
        (tone(587, 587, 0.20, attack=0.004, tau=0.055), 0.0, 0.55),
        (tone(880, 880, 0.26, attack=0.005, tau=0.075), 0.045, 0.60),
        (air(900, 2400, 0.22, seed=31, q=0.6), 0.0, 0.16),
    ), ACTION_LUFS))

    # Wishlist: C6 then G6, a warm bell. The 2nd harmonic is what makes it a bell and not a beep.
    write("sfx_wishlist_add", master(mix(
        (tone(1046, 1046, 0.20, attack=0.003, tau=0.06,
              harmonics=((1.0, 1.0), (2.0, 0.30), (3.0, 0.08))), 0.0, 0.60),
        (tone(1568, 1568, 0.34, attack=0.003, tau=0.11,
              harmonics=((1.0, 1.0), (2.0, 0.26), (3.0, 0.06))), 0.085, 0.70),
    ), ACTION_LUFS))

    # Removed: the same bell falling, so add and remove are recognisable as a pair.
    write("sfx_remove", master(mix(
        (tone(880, 880, 0.12, attack=0.003, tau=0.04,
              harmonics=((1.0, 1.0), (2.0, 0.22))), 0.0, 0.55),
        (tone(659, 620, 0.22, attack=0.004, tau=0.075,
              harmonics=((1.0, 1.0), (2.0, 0.20))), 0.07, 0.65),
    ), ACTION_LUFS))

    # Download start: a short descending glide. "Work has begun", with no melody to remember.
    write("sfx_download_start", master(mix(
        (tone(740, 523, 0.13, attack=0.003, tau=0.05,
              harmonics=((1.0, 1.0), (2.0, 0.20))), 0.0, 0.8),
        (tone(370, 262, 0.15, attack=0.006, tau=0.06,
              harmonics=((1.0, 1.0), (2.0, 0.14))), 0.03, 0.35),
    ), NOTIFY_LUFS))

    # Download done: G5-B5-D6, a major arpeggio with a real tail. The one sound worth remembering.
    write("sfx_download_done", master(mix(
        (tone(784, 784, 0.20, attack=0.003, tau=0.07,
              harmonics=((1.0, 1.0), (2.0, 0.24))), 0.0, 0.55),
        (tone(988, 988, 0.22, attack=0.003, tau=0.08,
              harmonics=((1.0, 1.0), (2.0, 0.24))), 0.075, 0.55),
        (tone(1175, 1175, 0.40, attack=0.003, tau=0.14,
              harmonics=((1.0, 1.0), (2.0, 0.26), (3.0, 0.06))), 0.15, 0.65),
    ), NOTIFY_LUFS))

    # Download failed: two low, dull notes. Soft on purpose: the toast already says what happened.
    write("sfx_download_failed", master(mix(
        (tone(196, 190, 0.16, attack=0.006, tau=0.06,
              harmonics=((1.0, 1.0), (2.0, 0.30))), 0.0, 0.75),
        (tone(165, 156, 0.26, attack=0.008, tau=0.10,
              harmonics=((1.0, 1.0), (2.0, 0.26))), 0.13, 0.75),
    ), NOTIFY_LUFS))

    # Update available: A5-C#6-E6, an alert that stays pleasant the tenth time it plays.
    write("sfx_update", master(mix(
        (tone(880, 880, 0.13, attack=0.003, tau=0.045,
              harmonics=((1.0, 1.0), (2.0, 0.22))), 0.0, 0.60),
        (tone(1109, 1109, 0.13, attack=0.003, tau=0.045,
              harmonics=((1.0, 1.0), (2.0, 0.22))), 0.10, 0.60),
        (tone(1319, 1319, 0.34, attack=0.003, tau=0.12,
              harmonics=((1.0, 1.0), (2.0, 0.24), (3.0, 0.05))), 0.20, 0.70),
    ), NOTIFY_LUFS))

    # Play / pause: a soft thump plus a whisper of air. Play rises, pause settles.
    write("sfx_play", master(mix(
        (tone(150, 110, 0.10, attack=0.004, tau=0.035,
              harmonics=((1.0, 1.0), (2.0, 0.30))), 0.0, 0.85),
        (air(700, 1800, 0.09, seed=51), 0.0, 0.18),
    ), NOTIFY_LUFS))

    write("sfx_pause", master(mix(
        (tone(130, 92, 0.09, attack=0.004, tau=0.030,
              harmonics=((1.0, 1.0), (2.0, 0.26))), 0.0, 0.9),
    ), NOTIFY_LUFS))

    # PIN accepted / rejected. Same shape, opposite direction: one climbs, one falls and is duller.
    write("sfx_pin_ok", master(mix(
        (tone(784, 784, 0.14, attack=0.003, tau=0.05,
              harmonics=((1.0, 1.0), (2.0, 0.24))), 0.0, 0.60),
        (tone(1175, 1175, 0.28, attack=0.003, tau=0.10,
              harmonics=((1.0, 1.0), (2.0, 0.24))), 0.08, 0.70),
    ), NOTIFY_LUFS))

    write("sfx_pin_error", master(mix(
        (tone(233, 226, 0.14, attack=0.005, tau=0.05,
              harmonics=((1.0, 1.0), (2.0, 0.34))), 0.0, 0.75),
        (tone(175, 168, 0.24, attack=0.006, tau=0.09,
              harmonics=((1.0, 1.0), (2.0, 0.30))), 0.11, 0.75),
    ), NOTIFY_LUFS))

    # Profile switch: a rising glide with air under it. Movement, not an alert.
    write("sfx_profile_switch", master(mix(
        (tone(392, 784, 0.22, attack=0.012, tau=0.09,
              harmonics=((1.0, 1.0), (2.0, 0.14))), 0.0, 0.55),
        (air(800, 2200, 0.22, seed=41, q=0.65), 0.0, 0.30),
    ), ACTION_LUFS))


if __name__ == "__main__":
    main()
