#!/usr/bin/env python3
"""Synthesise the bundled UI sound effects into app/src/main/res/raw.

Every clip is generated from scratch here (sine/noise synthesis, no samples taken from
anywhere), so the app ships only audio it owns. Re-run after changing a recipe:

    python3 tools/gen_sfx.py

Clips are mono 16-bit PCM at 22.05 kHz: short, small, and decoded by SoundPool in
well under a frame.
"""
from __future__ import annotations

import math
import os
import random
import struct
import wave

SR = 22050
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")

# A UI blip sits well below music: these peaks leave room for the volume control to do its job.
DEFAULT_PEAK = 0.55


def _frames(seconds: float) -> int:
    return max(1, int(SR * seconds))


def _env(i: int, n: int, attack: float, release: float) -> float:
    """Attack/release envelope in samples, with a guaranteed click-free tail."""
    a = max(1, int(SR * attack))
    r = max(1, int(SR * release))
    if i < a:
        return i / a
    if i > n - r:
        return max(0.0, (n - i) / r)
    return 1.0


def tone(
    f0: float,
    f1: float | None = None,
    dur: float = 0.08,
    amp: float = 0.5,
    attack: float = 0.004,
    release: float = 0.03,
    decay: float = 0.0,
    harmonics: tuple[tuple[float, float], ...] = ((1.0, 1.0),),
) -> list[float]:
    """Sine (or a harmonic stack) gliding f0 -> f1 with an exponential decay."""
    f1 = f0 if f1 is None else f1
    n = _frames(dur)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / n
        f = f0 + (f1 - f0) * t
        phase += 2.0 * math.pi * f / SR
        s = 0.0
        for mult, gain in harmonics:
            s += gain * math.sin(phase * mult)
        env = _env(i, n, attack, release)
        if decay > 0:
            env *= math.exp(-decay * t)
        out[i] = amp * s * env
    return out


def noise_sweep(
    fc0: float,
    fc1: float,
    dur: float = 0.15,
    amp: float = 0.35,
    q: float = 0.35,
    attack: float = 0.01,
    release: float = 0.08,
    seed: int = 7,
) -> list[float]:
    """Band-passed white noise whose centre frequency glides: the 'whoosh' of a swipe."""
    rng = random.Random(seed)
    n = _frames(dur)
    out = [0.0] * n
    low = 0.0
    band = 0.0
    for i in range(n):
        t = i / n
        fc = fc0 + (fc1 - fc0) * t
        f = 2.0 * math.sin(math.pi * fc / SR)
        x = rng.uniform(-1.0, 1.0)
        low += f * band
        high = x - low - q * band
        band += f * high
        out[i] = amp * band * _env(i, n, attack, release)
    return out


def mix(*bufs: list[float], offsets: tuple[float, ...] | None = None) -> list[float]:
    """Sum buffers, each optionally delayed by [offsets] seconds."""
    offs = offsets or tuple(0.0 for _ in bufs)
    starts = [int(SR * o) for o in offs]
    total = max(len(b) + s for b, s in zip(bufs, starts))
    out = [0.0] * total
    for buf, start in zip(bufs, starts):
        for i, v in enumerate(buf):
            out[start + i] += v
    return out


def shape(buf: list[float], peak: float = DEFAULT_PEAK, fade_ms: float = 2.0) -> list[float]:
    """Normalise to [peak] and force the first/last samples to zero so playback never clicks."""
    top = max((abs(v) for v in buf), default=0.0)
    gain = (peak / top) if top > 0 else 0.0
    out = [v * gain for v in buf]
    fade = max(1, int(SR * fade_ms / 1000.0))
    for i in range(min(fade, len(out))):
        out[i] *= i / fade
        out[-1 - i] *= i / fade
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

    # Tap: a dry, very short click. Bright enough to read as "pressed", quiet enough to repeat.
    write("sfx_tap", shape(mix(
        tone(1900, 1500, 0.045, 0.55, attack=0.001, release=0.02, decay=2.5),
        noise_sweep(4000, 2500, 0.012, 0.25, q=0.6, attack=0.0005, release=0.008, seed=3),
    ), peak=0.45))

    # Tab tick: higher and shorter than a tap, so switching tabs does not sound like opening a card.
    write("sfx_tab_tick", shape(tone(2600, 2300, 0.030, 0.5, attack=0.001, release=0.012, decay=3.0), peak=0.38))

    # Toggle: the smallest sound in the set, for switches and chips.
    write("sfx_toggle", shape(tone(1500, 1350, 0.026, 0.4, attack=0.001, release=0.010, decay=3.0), peak=0.30))

    # Swipes: three intensities of the same whoosh so a rail, a card deck and a pager differ.
    write("sfx_rail_swipe", shape(noise_sweep(700, 1900, 0.11, 0.30, q=0.30, release=0.06, seed=11), peak=0.26))
    write("sfx_card_swipe", shape(noise_sweep(420, 1500, 0.15, 0.34, q=0.32, release=0.08, seed=12), peak=0.34))
    write("sfx_nav_swipe", shape(noise_sweep(600, 2100, 0.17, 0.34, q=0.28, release=0.09, seed=13), peak=0.34))
    # Grid scroll: the quietest clip in the set. 18 ms was a click, not a tick, so it gets a short
    # body: enough to be heard over a scroll, still under a tap.
    write("sfx_grid_scroll", shape(mix(
        tone(2600, 2200, 0.034, 0.26, attack=0.001, release=0.018, decay=2.6),
        noise_sweep(2600, 1700, 0.034, 0.09, q=0.55, attack=0.001, release=0.020, seed=41),
    ), peak=0.19))

    # Search: an airy two-tone ping when the field takes focus.
    write("sfx_search_open", shape(mix(
        tone(880, 880, 0.16, 0.32, attack=0.004, release=0.10, decay=1.6),
        tone(1320, 1320, 0.20, 0.22, attack=0.004, release=0.12, decay=1.8),
        noise_sweep(2600, 4200, 0.18, 0.10, q=0.5, attack=0.01, release=0.12, seed=31),
    ), peak=0.42))

    # Wishlist: a two-note bell (C6 -> G6), the "kept it" sound.
    write("sfx_wishlist_add", shape(mix(
        tone(1046, 1046, 0.14, 0.34, attack=0.003, release=0.09, decay=1.4, harmonics=((1.0, 1.0), (2.0, 0.35))),
        tone(1568, 1568, 0.24, 0.30, attack=0.003, release=0.16, decay=1.6, harmonics=((1.0, 1.0), (2.0, 0.30))),
        offsets=(0.0, 0.09)), peak=0.44))

    # Removed: the same bell falling, so add/remove are recognisable as a pair.
    write("sfx_remove", shape(mix(
        tone(1174, 1174, 0.10, 0.30, attack=0.002, release=0.06, decay=1.8),
        tone(784, 700, 0.18, 0.30, attack=0.002, release=0.12, decay=2.0),
        offsets=(0.0, 0.07)), peak=0.36))

    # Download start: a short descending blip, clearly "work has begun".
    write("sfx_download_start", shape(mix(
        tone(1240, 720, 0.13, 0.34, attack=0.002, release=0.08, decay=1.2),
        tone(620, 520, 0.16, 0.20, attack=0.004, release=0.10, decay=1.6),
        offsets=(0.0, 0.04)), peak=0.40))

    # Download done: G5-C6-E6, the classic "it landed" arpeggio.
    write("sfx_download_done", shape(mix(
        tone(784, 784, 0.16, 0.30, attack=0.003, release=0.10, decay=1.2, harmonics=((1.0, 1.0), (2.0, 0.25))),
        tone(1046, 1046, 0.16, 0.30, attack=0.003, release=0.10, decay=1.2, harmonics=((1.0, 1.0), (2.0, 0.25))),
        tone(1318, 1318, 0.30, 0.32, attack=0.003, release=0.20, decay=1.0, harmonics=((1.0, 1.0), (2.0, 0.30))),
        offsets=(0.0, 0.085, 0.17)), peak=0.46))

    # Download failed: two low, flat notes. No melody, nothing to like about it.
    write("sfx_download_failed", shape(mix(
        tone(300, 290, 0.14, 0.34, attack=0.004, release=0.08, decay=1.0,
             harmonics=((1.0, 1.0), (2.0, 0.45), (3.0, 0.20))),
        tone(224, 210, 0.22, 0.34, attack=0.004, release=0.14, decay=1.0,
             harmonics=((1.0, 1.0), (2.0, 0.45), (3.0, 0.20))),
        offsets=(0.0, 0.13)), peak=0.42))

    # Update available: a four-note alert that survives being heard once.
    write("sfx_update", shape(mix(
        tone(659, 659, 0.10, 0.26, attack=0.003, release=0.06, decay=1.5),
        tone(880, 880, 0.10, 0.26, attack=0.003, release=0.06, decay=1.5),
        tone(659, 659, 0.10, 0.24, attack=0.003, release=0.06, decay=1.5),
        tone(1174, 1174, 0.26, 0.28, attack=0.003, release=0.18, decay=1.2),
        offsets=(0.0, 0.10, 0.20, 0.30)), peak=0.42))

    # Play / pause: a soft thump pair, never a click. Play rises, pause falls.
    write("sfx_play", shape(mix(
        tone(150, 120, 0.10, 0.34, attack=0.006, release=0.06, decay=1.2),
        tone(900, 1400, 0.08, 0.16, attack=0.004, release=0.05, decay=2.0),
        offsets=(0.0, 0.02)), peak=0.36))
    write("sfx_pause", shape(tone(130, 95, 0.10, 0.30, attack=0.006, release=0.06, decay=1.4), peak=0.30))

    # PIN accepted / rejected. The success pair climbs; the failure is the same shape falling.
    write("sfx_pin_ok", shape(mix(
        tone(880, 880, 0.12, 0.30, attack=0.003, release=0.08, decay=1.4),
        tone(1320, 1320, 0.22, 0.30, attack=0.003, release=0.14, decay=1.2),
        offsets=(0.0, 0.08)), peak=0.42))
    write("sfx_pin_error", shape(mix(
        tone(240, 232, 0.12, 0.34, attack=0.004, release=0.07, decay=1.2,
             harmonics=((1.0, 1.0), (3.0, 0.30))),
        tone(196, 188, 0.20, 0.34, attack=0.004, release=0.12, decay=1.2,
             harmonics=((1.0, 1.0), (3.0, 0.30))),
        offsets=(0.0, 0.11)), peak=0.40))

    # Profile switch: a rising airy sweep, distinct from a rail swipe by its tone.
    write("sfx_profile_switch", shape(mix(
        tone(420, 900, 0.20, 0.26, attack=0.01, release=0.09),
        noise_sweep(900, 2400, 0.20, 0.12, q=0.4, attack=0.02, release=0.10, seed=41),
    ), peak=0.36))


if __name__ == "__main__":
    main()
