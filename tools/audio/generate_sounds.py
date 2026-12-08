#!/usr/bin/env python3
"""
TheChessPeaDoor - procedural sound generator.

Every sound of the mod is synthesized from scratch by this script (no samples, no third-party
recordings), so the mod ships only original audio. Output: OGG Vorbis files in
src/main/resources/assets/thechesspeadoor/sounds/ plus sounds.json.

Positional sounds are rendered MONO (Minecraft only attenuates mono sounds); the night-3 music
placeholder is stereo and streamed.

The night-3 music slot ("music.kocmoc") is meant for the track "KOCMOC" by Sleeping Hummingbird,
which is copyrighted and therefore NOT included. This script renders an original placeholder track
whose drop lands exactly at 0:46 (the same moment as the drop of the original track), so the
gameplay timing works out of the box. See README.md for how to use your own copy of the track.

Requirements: Python 3.10+, numpy, scipy, ffmpeg with libvorbis.
Usage:  python3 tools/audio/generate_sounds.py
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 44100
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "thechesspeadoor")
SOUNDS_DIR = os.path.join(ASSETS, "sounds")

RNG = np.random.default_rng(20261130)


# ----------------------------------------------------------------------------------- helpers

def tt(dur: float) -> np.ndarray:
    return np.arange(int(dur * SR)) / SR


def noise(n: int) -> np.ndarray:
    return RNG.standard_normal(n)


def sos_filter(x, kind, freq, order=4):
    nyq = SR / 2
    if isinstance(freq, (list, tuple)):
        wn = [min(max(f / nyq, 1e-4), 0.999) for f in freq]
    else:
        wn = min(max(freq / nyq, 1e-4), 0.999)
    sos = signal.butter(order, wn, btype=kind, output="sos")
    return signal.sosfilt(sos, x)


def lp(x, f, order=4):
    return sos_filter(x, "lowpass", f, order)


def hp(x, f, order=4):
    return sos_filter(x, "highpass", f, order)


def bp(x, lo, hi, order=2):
    return sos_filter(x, "bandpass", [lo, hi], order)


def exp_env(n, decay_s, attack_s=0.002):
    t = np.arange(n) / SR
    env = np.exp(-t / max(decay_s, 1e-4))
    a = int(attack_s * SR)
    if a > 0:
        env[:a] *= np.linspace(0, 1, a)
    return env


def adsr(n, a, d, s, r):
    env = np.full(n, s, dtype=float)
    ai, di, ri = int(a * SR), int(d * SR), int(r * SR)
    ai = min(ai, n)
    env[:ai] = np.linspace(0, 1, ai) if ai else env[:ai]
    di = min(di, n - ai)
    if di > 0:
        env[ai:ai + di] = np.linspace(1, s, di)
    ri = min(ri, n)
    if ri > 0:
        env[n - ri:] *= np.linspace(1, 0, ri)
    return env


def osc_phase(freq, n):
    """Phase (in cycles) for a possibly time-varying frequency."""
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    return np.cumsum(f) / SR


def saw(freq, n):
    ph = osc_phase(freq, n)
    return 2.0 * (ph - np.floor(ph + 0.5))


def sine(freq, n, phase0=0.0):
    return np.sin(2 * np.pi * (osc_phase(freq, n) + phase0))


def square(freq, n, duty=0.5):
    ph = osc_phase(freq, n) % 1.0
    return np.where(ph < duty, 1.0, -1.0)


def mtof(m):
    return 440.0 * 2 ** ((m - 69) / 12.0)


def place(buf, x, start_s, gain=1.0):
    i = int(start_s * SR)
    if i >= len(buf):
        return
    end = min(len(buf), i + len(x))
    buf[i:end] += gain * x[: end - i]


def fade(x, fin=0.005, fout=0.02):
    x = x.copy()
    a, b = int(fin * SR), int(fout * SR)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x


def normalize(x, peak=0.89):
    m = np.max(np.abs(x))
    return x if m < 1e-9 else x * (peak / m)


def varying_bandpass(x, centers, q, block=128):
    """Band-pass with a time-varying centre frequency (array per sample), RBJ biquad per block."""
    out = np.zeros_like(x)
    zi = np.zeros(2)
    for i in range(0, len(x), block):
        f0 = float(np.clip(centers[min(i, len(centers) - 1)], 30, SR / 2 - 500))
        w0 = 2 * np.pi * f0 / SR
        alpha = np.sin(w0) / (2 * q)
        b = np.array([alpha, 0.0, -alpha])
        a = np.array([1 + alpha, -2 * np.cos(w0), 1 - alpha])
        b /= a[0]
        a /= a[0]
        seg, zi = signal.lfilter(b, a, x[i:i + block], zi=zi)
        out[i:i + block] = seg
    return out


def reverb(x, room=0.6, wet=0.3, predelay=0.02):
    """Cheap Schroeder-style reverb (comb + allpass) for mono arrays."""
    combs = [0.0297, 0.0371, 0.0411, 0.0437]
    out = np.zeros(len(x) + int(2.5 * SR))
    src = np.concatenate([np.zeros(int(predelay * SR)), x, np.zeros(len(out) - len(x) - int(predelay * SR))])
    for c in combs:
        d = int(c * SR * (1 + room * 0.5))
        g = 0.72 + 0.2 * room
        b = np.zeros(d + 1)
        b[0] = 1.0
        a = np.zeros(d + 1)
        a[0] = 1.0
        a[d] = -g
        out += signal.lfilter(b, a, src)
    out /= len(combs)
    for c in (0.005, 0.0017):
        d = int(c * SR)
        g = 0.7
        b = np.zeros(d + 1)
        b[0] = -g
        b[d] = 1.0
        a = np.zeros(d + 1)
        a[0] = 1.0
        a[d] = -g
        out = signal.lfilter(b, a, out)
    out = lp(out, 6000, 2)
    dry = np.concatenate([x, np.zeros(len(out) - len(x))])
    return dry * (1 - wet) + out * wet


def trim_tail(x, thresh=1e-4):
    idx = np.where(np.abs(x) > thresh)[0]
    return x if len(idx) == 0 else x[: idx[-1] + 1]


# ----------------------------------------------------------------------------------- output

def write_ogg(rel_path: str, x: np.ndarray, quality: int = 5, peak: float = 0.89):
    """rel_path like 'monster/ambient1' (no extension). x: mono (n,) or stereo (n, 2)."""
    x = np.asarray(x, dtype=float)
    x = normalize(x, peak)
    # cut the silent reverb tail (below -60 dB) and fade the last 30 ms
    level = np.abs(x) if x.ndim == 1 else np.max(np.abs(x), axis=1)
    loud = np.where(level > 0.001)[0]
    if len(loud):
        x = x[: min(len(x), loud[-1] + int(0.03 * SR))]
        f = min(len(x), int(0.03 * SR))
        ramp = np.linspace(1, 0, f)
        x[-f:] *= ramp if x.ndim == 1 else ramp[:, None]
    channels = 1 if x.ndim == 1 else 2
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2")
    out = os.path.join(SOUNDS_DIR, rel_path + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav_path = tmp.name
    try:
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(channels)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-map_metadata", "-1",
                        "-c:a", "libvorbis", "-q:a", str(quality), out], check=True)
    finally:
        os.unlink(wav_path)
    dur = len(x) / SR
    print(f"  {rel_path}.ogg  {dur:6.2f}s  {'stereo' if channels == 2 else 'mono'}")


# ----------------------------------------------------------------------------------- monster

def breath(dur, inhale=True, pitch=1.0):
    n = int(dur * SR)
    x = noise(n)
    env = np.sin(np.linspace(0, np.pi, n)) ** (1.5 if inhale else 0.8)
    centers = np.linspace(700, 1400, n) * pitch if inhale else np.linspace(1200, 500, n) * pitch
    y = varying_bandpass(x, centers, 3.0) * env
    rasp = saw(np.full(n, 38 * pitch) + 6 * sine(3, n), n) * env * 0.25
    return y + lp(rasp, 400)


def monster_ambient(variant):
    parts = []
    if variant == 1:
        parts = [breath(1.3, True), np.zeros(int(0.15 * SR)), breath(1.8, False, 0.8)]
    elif variant == 2:
        parts = [breath(0.7, True, 1.3), breath(0.6, False, 1.2), breath(0.7, True, 1.3), breath(1.4, False, 0.7)]
    else:
        n = int(2.6 * SR)
        t = tt(2.6)
        # wet clicking + low creaking (joints)
        clicks = np.zeros(n)
        for k in range(14):
            pos = int(RNG.uniform(0.1, 2.4) * SR)
            c = hp(noise(int(0.01 * SR)), 2000) * exp_env(int(0.01 * SR), 0.003)
            clicks[pos:pos + len(c)] += c * RNG.uniform(0.3, 1.0)
        creak_rate = 25 + 15 * np.sin(2 * np.pi * 0.6 * t)
        creak = bp(square(creak_rate, n, 0.08), 300, 1800) * np.sin(np.linspace(0, np.pi, n)) ** 2
        parts = [clicks * 0.8 + creak * 0.6 + breath(2.6, False, 0.6) * 0.5]
    x = np.concatenate(parts)
    return reverb(fade(x), 0.5, 0.25)


def growl(dur, f_start, f_end, distortion=4.0, formant=(600, 1100)):
    n = int(dur * SR)
    f0 = np.geomspace(f_start, f_end, n) * (1 + 0.03 * noise(n).cumsum() / np.sqrt(np.arange(1, n + 1)))
    src = saw(f0, n) + 0.5 * saw(f0 * 0.5, n) + 0.4 * noise(n)
    y = varying_bandpass(src, np.linspace(formant[0], formant[1], n), 2.0)
    y += 0.5 * varying_bandpass(src, np.linspace(formant[1] * 2, formant[0] * 2.4, n), 4.0)
    y = np.tanh(distortion * y / (np.max(np.abs(y)) + 1e-9))
    return y


def monster_hurt(variant):
    if variant == 1:
        x = growl(0.55, 240, 120) * adsr(int(0.55 * SR), 0.01, 0.1, 0.7, 0.25)
    else:
        x = growl(0.45, 330, 160, 6.0, (800, 500)) * adsr(int(0.45 * SR), 0.005, 0.08, 0.6, 0.2)
    crack = hp(noise(int(0.05 * SR)), 1500) * exp_env(int(0.05 * SR), 0.012)
    x[: len(crack)] += crack * 0.8
    return reverb(fade(x), 0.4, 0.2)


def monster_death():
    n = int(3.2 * SR)
    g = growl(3.2, 260, 45, 5.0, (900, 250)) * adsr(n, 0.02, 0.5, 0.8, 1.6)
    # crumbling: many small crack impulses increasing in density
    crumble = np.zeros(n)
    for k in range(120):
        pos = int((RNG.uniform(0.3, 3.0) ** 1.0) * SR)
        ln = int(RNG.uniform(0.004, 0.02) * SR)
        c = bp(noise(ln), 800, 6000) * exp_env(ln, ln / SR / 3)
        crumble[pos:pos + ln] += c * RNG.uniform(0.2, 0.9)
    return reverb(fade(g + 0.6 * crumble), 0.7, 0.35)


# formant table (F1, F2, F3) for the synthetic voice
VOWELS = {
    "R": (450, 1150, 1500),
    "I": (290, 2250, 2950),
    "L": (360, 1000, 2600),
    "A": (760, 1220, 2550),
    "N": (280, 1500, 2500),
}


def voice(timeline, f0_fn, total, breathiness=0.25, rough=0.0):
    """timeline: list of (start_s, end_s, phoneme, amp). Returns mono voice."""
    n = int(total * SR)
    t = np.arange(n) / SR
    f0 = f0_fn(t)
    # jitter for an unhealthy voice
    f0 = f0 * (1 + 0.012 * lp(noise(n), 30, 2) * 8)
    src = saw(f0, n)
    src = lp(src, 3800, 2) + breathiness * hp(noise(n), 1000, 2)
    if rough > 0:
        # subharmonic roughness = vocal fry / growl
        src += rough * saw(f0 * 0.5, n) * (0.5 + 0.5 * sine(f0 * 0.25, n))
    f1 = np.zeros(n)
    f2 = np.zeros(n)
    f3 = np.zeros(n)
    amp = np.zeros(n)
    for (s, e, ph, a) in timeline:
        i0, i1 = int(s * SR), int(e * SR)
        F = VOWELS[ph]
        f1[i0:i1], f2[i0:i1], f3[i0:i1] = F
        amp[i0:i1] = a
    # smooth formant transitions and amplitude (co-articulation)
    k = int(0.035 * SR)
    win = np.hanning(k) / np.hanning(k).sum()
    f1, f2, f3 = (np.convolve(f, win, mode="same") for f in (f1, f2, f3))
    amp = np.convolve(amp, np.hanning(int(0.02 * SR)) / np.hanning(int(0.02 * SR)).sum(), mode="same")
    y = (varying_bandpass(src, np.maximum(f1, 80), 6.0)
         + 0.6 * varying_bandpass(src, np.maximum(f2, 200), 9.0)
         + 0.35 * varying_bandpass(src, np.maximum(f3, 300), 11.0))
    return y * amp


def monster_scream():
    """Synthetic monster voice screaming 'BRILIAAAAAAAANT' (formant synthesis, original)."""
    total = 3.9
    tl = [
        (0.10, 0.17, "R", 0.55),
        (0.17, 0.30, "I", 0.85),
        (0.30, 0.37, "L", 0.45),
        (0.37, 0.50, "I", 0.85),
        (0.50, 3.30, "A", 1.00),
        (3.30, 3.52, "N", 0.45),
    ]

    def f0(t):
        base = np.interp(t, [0, 0.5, 1.2, 2.6, 3.3, 3.6], [170, 230, 330, 390, 300, 150])
        vib = 1 + np.interp(t, [0, 1.0, 3.3], [0.0, 0.035, 0.06]) * np.sin(2 * np.pi * 6.5 * t)
        return base * vib

    main = voice(tl, f0, total, 0.35, rough=0.5)
    low = voice(tl, lambda t: f0(t) * 0.5, total, 0.2, rough=0.8)
    high = voice(tl, lambda t: f0(t) * 1.505, total, 0.5)  # dissonant upper layer
    x = main + 0.7 * low + 0.25 * high
    x = np.tanh(3.0 * x / (np.max(np.abs(x)) + 1e-9))  # screaming distortion
    # "B" plosive burst at the start and "T" release at the end
    b = lp(noise(int(0.025 * SR)), 900) * exp_env(int(0.025 * SR), 0.008)
    place(x, b * 1.5, 0.08)
    tburst = hp(noise(int(0.06 * SR)), 3000) * exp_env(int(0.06 * SR), 0.015)
    place(x, tburst * 1.2, 3.60)
    return reverb(fade(x, 0.002, 0.08), 0.8, 0.3)


def monster_count():
    n = int(1.1 * SR)
    knock = np.zeros(n)
    k = bp(noise(int(0.03 * SR)), 150, 1200) * exp_env(int(0.03 * SR), 0.01)
    body = sine(np.geomspace(140, 90, int(0.35 * SR)), int(0.35 * SR)) * exp_env(int(0.35 * SR), 0.09)
    knock[: len(body)] += body
    knock[: len(k)] += 1.2 * k
    # low eerie tone underneath (minor second cluster)
    tl = int(1.1 * SR)
    tone = (sine(110, tl) + 0.8 * sine(116.5, tl)) * exp_env(tl, 0.45, 0.01) * 0.35
    return reverb(fade(knock + tone), 0.7, 0.35)


def bell(f, dur, decay=3.0):
    n = int(dur * SR)
    ratios = [0.5, 1.0, 1.19, 1.56, 2.0, 2.51, 2.66, 3.01, 4.1]
    amps = [0.7, 1.0, 0.6, 0.45, 0.5, 0.3, 0.25, 0.2, 0.12]
    x = np.zeros(n)
    for r, a in zip(ratios, amps):
        x += a * sine(f * r * (1 + RNG.uniform(-0.002, 0.002)), n) * exp_env(n, decay / (0.6 + r * 0.5), 0.003)
    strike = bp(noise(int(0.02 * SR)), 1000, 6000) * exp_env(int(0.02 * SR), 0.005)
    x[: len(strike)] += 0.6 * strike
    return x


def monster_check():
    x = bell(98.0, 6.0, 5.0) + 0.5 * bell(146.8, 6.0, 4.0)
    # sub drop
    n = len(x)
    x += 0.6 * sine(np.geomspace(60, 35, n), n) * exp_env(n, 1.2, 0.01)
    return reverb(fade(x, 0.001, 0.5), 0.9, 0.35)


def monster_emerge():
    dur = 3.4
    n = int(dur * SR)
    t = tt(dur)
    rumble = lp(noise(n), 120, 4) * 3 * np.clip(t / 0.8, 0, 1) * np.clip((dur - t) / 0.6, 0, 1)
    rumble += 0.6 * sine(32 + 6 * t, n) * np.clip(t / 1.2, 0, 1) * np.clip((dur - t) / 0.6, 0, 1)
    cracks = np.zeros(n)
    for k in range(70):
        pos = int(RNG.uniform(0.2, 3.1) * SR)
        ln = int(RNG.uniform(0.01, 0.06) * SR)
        c = bp(noise(ln), RNG.uniform(400, 1500), RNG.uniform(3000, 8000)) * exp_env(ln, ln / SR / 4)
        cracks[pos:pos + ln] += c * RNG.uniform(0.3, 1.0)
    groan = growl(dur, 70, 110, 3.0, (300, 600)) * adsr(n, 1.0, 0.5, 0.7, 0.8) * 0.5
    return reverb(fade(rumble + cracks * 0.7 + groan), 0.8, 0.3)


def whoosh(dur, f_from, f_to, q=1.5):
    n = int(dur * SR)
    env = np.sin(np.linspace(0, np.pi, n)) ** 2
    return varying_bandpass(noise(n), np.geomspace(f_from, f_to, n), q) * env


def monster_flee():
    x = whoosh(1.1, 300, 2500, 1.2)
    steps = np.zeros(len(x))
    for k in range(6):
        ln = int(0.06 * SR)
        s = lp(noise(ln), 400) * exp_env(ln, 0.02)
        place(steps, s, 0.05 + k * 0.13, 0.8)
    return reverb(fade(x + steps), 0.4, 0.2)


def monster_sting():
    dur = 3.0
    n = int(dur * SR)
    t = tt(dur)
    # dissonant string-like cluster: detuned saws, swelling
    notes = [57, 58, 63, 64, 70]
    cluster = np.zeros(n)
    for m in notes:
        f = mtof(m)
        cluster += saw(f * (1 + 0.004 * np.sin(2 * np.pi * RNG.uniform(4, 6) * t)), n)
    cluster = lp(cluster, 2600, 2) * np.clip(t / 0.25, 0, 1) * np.exp(-np.maximum(t - 0.3, 0) / 0.9)
    hit = lp(noise(int(0.4 * SR)), 300) * exp_env(int(0.4 * SR), 0.1) * 2.5
    boom = sine(np.geomspace(90, 30, int(1.2 * SR)), int(1.2 * SR)) * exp_env(int(1.2 * SR), 0.35)
    x = cluster * 0.6
    place(x, hit, 0.0)
    place(x, boom, 0.0, 1.4)
    return reverb(fade(x, 0.001, 0.3), 0.8, 0.35)


# ----------------------------------------------------------------------------------- chess & pieces

def wood_knock(freq=900, dur=0.18, brightness=4000):
    n = int(dur * SR)
    click = bp(noise(int(0.006 * SR)), 1500, brightness) * exp_env(int(0.006 * SR), 0.0015)
    tone = (sine(freq, n) + 0.5 * sine(freq * 2.71, n) + 0.3 * sine(freq * 4.1, n)) * exp_env(n, 0.03)
    x = 0.5 * tone
    x[: len(click)] += click
    return fade(x, 0.0005, 0.02)


def chess_move(variant):
    x = wood_knock(820 if variant == 1 else 690, 0.2)
    slide = bp(noise(int(0.07 * SR)), 1500, 5000) * np.linspace(0, 1, int(0.07 * SR)) * 0.12
    return np.concatenate([slide, x])


def chess_capture():
    a = wood_knock(760, 0.2)
    b = wood_knock(600, 0.25)
    x = np.zeros(int(0.45 * SR))
    place(x, a, 0.0)
    place(x, b, 0.11, 1.1)
    roll = bp(noise(int(0.25 * SR)), 300, 2500) * exp_env(int(0.25 * SR), 0.08) * 0.15
    place(x, roll, 0.15)
    return x


def chess_check():
    x = bell(196.0, 1.8, 1.4) * 0.6
    n = len(x)
    x += 0.4 * (sine(123.47, n) + sine(130.81, n)) * exp_env(n, 0.6, 0.02)
    return reverb(fade(x), 0.6, 0.3)


def piece_step(variant):
    freqs = {1: 420, 2: 360, 3: 480}
    x = wood_knock(freqs[variant], 0.16, 2500)
    thump = lp(noise(int(0.06 * SR)), 250) * exp_env(int(0.06 * SR), 0.02)
    x[: len(thump)] += 0.8 * thump
    return x


def piece_hit(variant):
    x = wood_knock(520 if variant == 1 else 450, 0.3, 6000) * 1.2
    crack = hp(noise(int(0.04 * SR)), 2500) * exp_env(int(0.04 * SR), 0.01)
    x[: len(crack)] += crack
    return reverb(x, 0.3, 0.15)


def piece_break():
    dur = 1.4
    n = int(dur * SR)
    x = np.zeros(n)
    big = bp(noise(int(0.12 * SR)), 300, 7000) * exp_env(int(0.12 * SR), 0.03)
    x[: len(big)] += 1.5 * big
    for k in range(90):
        pos = int(abs(RNG.normal(0.0, 0.35)) * SR)
        if pos >= n - 2000:
            continue
        f = RNG.uniform(900, 3500)
        piece = wood_knock(f, RNG.uniform(0.03, 0.1), 7000)
        place(x, piece, pos / SR, RNG.uniform(0.1, 0.5))
    return reverb(fade(x), 0.5, 0.25)


def piece_windup():
    dur = 0.65
    n = int(dur * SR)
    t = tt(dur)
    rate = np.geomspace(18, 90, n)
    creak = bp(square(rate, n, 0.06), 400, 3000) * np.clip(t / 0.1, 0, 1)
    hiss = varying_bandpass(noise(n), np.geomspace(800, 4000, n), 4.0) * (t / dur) ** 2 * 0.5
    return fade(creak + hiss, 0.005, 0.03)


def piece_dash():
    x = whoosh(0.55, 500, 4000, 1.0)
    return fade(x, 0.002, 0.05)


def piece_leap():
    x = whoosh(0.7, 250, 1800, 1.3)
    n = len(x)
    x += 0.3 * sine(np.geomspace(200, 500, n), n) * np.sin(np.linspace(0, np.pi, n))
    return fade(x)


def piece_charge():
    dur = 1.3
    n = int(dur * SR)
    t = tt(dur)
    grind = bp(noise(n), 80, 900, 2) * (1 + 0.6 * np.sin(2 * np.pi * 17 * t))
    rumble = lp(noise(n), 90, 4) * 3
    env = np.clip(t / 0.15, 0, 1) * np.clip((dur - t) / 0.3, 0, 1)
    return fade((grind + rumble) * env)


def piece_promote():
    dur = 2.0
    x = np.zeros(int(dur * SR))
    for i, m in enumerate([69, 72, 76, 81, 84, 88]):
        n = int(1.4 * SR)
        f = mtof(m)
        note = (sine(f, n) + 0.3 * sine(f * 2.0, n) + 0.15 * sine(f * 3.01, n)) * exp_env(n, 0.5, 0.004)
        place(x, note, i * 0.07, 0.5)
    shimmer = hp(noise(len(x)), 6000) * exp_env(len(x), 0.4, 0.05) * 0.08
    return reverb(x + shimmer, 0.8, 0.35)


# ----------------------------------------------------------------------------------- music placeholder

BPM = 120.0
BEAT = 60.0 / BPM          # 0.5 s
BAR = 4 * BEAT             # 2.0 s
DROP_S = 46.0              # the drop lands exactly here (matches the original track's drop)
TRACK_S = 124.0


def kick(gain=1.0):
    n = int(0.45 * SR)
    f = 45 + 110 * np.exp(-np.arange(n) / SR / 0.03)
    x = sine(f, n) * exp_env(n, 0.16, 0.001)
    click = hp(noise(int(0.004 * SR)), 3000) * 0.3
    x[: len(click)] += click
    return np.tanh(1.5 * x) * gain


def snare(gain=1.0):
    n = int(0.25 * SR)
    x = bp(noise(n), 1200, 7000) * exp_env(n, 0.07) + 0.5 * sine(185, n) * exp_env(n, 0.04)
    return x * gain


def hat(gain=1.0, open_=False):
    n = int((0.25 if open_ else 0.06) * SR)
    return hp(noise(n), 7000) * exp_env(n, 0.09 if open_ else 0.018) * gain


def crash(gain=1.0):
    n = int(2.5 * SR)
    return hp(noise(n), 4000, 2) * exp_env(n, 0.7, 0.002) * gain


def pluck(m, dur=1.4, gain=1.0):
    """Music box / celesta-like pluck."""
    n = int(dur * SR)
    f = mtof(m)
    x = (sine(f, n) + 0.25 * sine(2 * f, n) + 0.12 * sine(4.2 * f, n)) * exp_env(n, dur / 3.5, 0.002)
    return x * gain


def bass_note(m, dur, gain=1.0, cutoff=600):
    n = int(dur * SR)
    f = mtof(m)
    x = saw(f, n) + 0.6 * square(f * 0.5, n)
    x = lp(x, cutoff, 2) * adsr(n, 0.004, 0.08, 0.75, 0.03)
    return np.tanh(1.2 * x) * gain


def lead_note(m, dur, gain=1.0):
    n = int(dur * SR)
    t = np.arange(n) / SR
    f = mtof(m) * (1 + 0.006 * np.sin(2 * np.pi * 5.5 * t) * np.clip(t / 0.25, 0, 1))
    x = saw(f, n) + saw(f * 1.006, n) + saw(f * 0.994, n) + 0.4 * square(f * 0.5, n)
    x = lp(x, 3200, 2)
    x = np.tanh(2.2 * x / 3.0) * adsr(n, 0.01, 0.1, 0.8, 0.06)
    return x * gain


def pad_chord(notes, dur, gain=1.0, cutoff=900):
    n = int(dur * SR)
    t = np.arange(n) / SR
    left = np.zeros(n)
    right = np.zeros(n)
    for m in notes:
        f = mtof(m)
        left += saw(f * (1 + 0.003 * np.sin(2 * np.pi * 0.3 * t)), n)
        right += saw(f * (1 - 0.003 * np.sin(2 * np.pi * 0.37 * t)), n)
    env = adsr(n, min(1.2, dur / 3), 0.2, 0.9, min(1.5, dur / 3))
    return np.stack([lp(left, cutoff, 2) * env, lp(right, cutoff, 2) * env], axis=1) * gain


def music_placeholder():
    n = int(TRACK_S * SR)
    L = np.zeros(n)
    R = np.zeros(n)

    def put(x, start, gain=1.0, pan=0.0):
        lg = gain * np.sqrt((1 - pan) / 2) * np.sqrt(2)
        rg = gain * np.sqrt((1 + pan) / 2) * np.sqrt(2)
        if x.ndim == 2:
            place(L, x[:, 0], start, gain)
            place(R, x[:, 1], start, gain)
        else:
            place(L, x, start, lg)
            place(R, x, start, rg)

    # Chords (A minor): Am - F - Dm - E
    prog = [[57, 60, 64], [53, 57, 60], [50, 53, 57], [52, 56, 59]]
    roots = [45, 41, 38, 40]

    # --- 0 .. 14 s: deep-space ambience
    t_all = np.arange(n) / SR
    drone_end = DROP_S - 0.6
    dn = int(drone_end * SR)
    td = t_all[:dn]
    drone = (sine(55 * (1 + 0.002 * np.sin(2 * np.pi * 0.05 * td)), dn) + 0.5 * sine(82.41, dn)
             + 0.25 * sine(110.3, dn))
    drone *= np.clip(td / 6.0, 0, 1) * 0.35
    put(drone, 0.0, 1.0)
    for i, (start, m) in enumerate([(2.0, 76), (4.5, 72), (6.0, 71), (8.5, 69), (10.5, 75), (12.0, 64)]):
        put(reverb(pluck(m, 2.5, 0.35), 0.9, 0.5), start, 1.0, -0.6 + 0.25 * i)
    stars = hp(noise(int(14 * SR)), 9000) * 0.02 * np.clip(np.linspace(0, 1, int(14 * SR)) * 2, 0, 1)
    put(stars, 0.0, 1.0, 0.3)

    # --- 14 .. 30 s: music-box arpeggio + soft pulse (8 bars)
    for bar in range(8):
        b0 = 14.0 + bar * BAR
        ch = prog[bar % 4]
        put(pad_chord([c - 12 for c in ch], BAR, 0.10, 700), b0)
        arp = [ch[0], ch[1], ch[2], ch[1] + 12, ch[2] + 12, ch[1] + 12, ch[2], ch[1]]
        for k, m in enumerate(arp):
            put(pluck(m + 12, 1.0, 0.22), b0 + k * BEAT / 2, 1.0, -0.4 + 0.1 * k)
        put(bass_note(roots[bar % 4], BAR * 0.95, 0.18, 250), b0)
        if bar >= 4:
            for k in range(8):
                put(hat(0.10), b0 + k * BEAT / 2 + BEAT / 4, 1.0, 0.5)

    # --- 30 .. 42 s: build-up (6 bars)
    build_start, build_end = 30.0, 42.0
    for bar in range(6):
        b0 = build_start + bar * BAR
        ch = prog[bar % 4]
        put(pad_chord(ch, BAR, 0.12 + 0.03 * bar, 900 + 300 * bar), b0)
        for k in range(4):
            put(kick(0.35 + 0.08 * bar), b0 + k * BEAT)
        # snare roll accelerating: 8ths -> 16ths -> 32nds
        div = 2 if bar < 2 else (4 if bar < 4 else 8)
        for k in range(4 * div):
            put(snare(0.10 + 0.05 * bar * (k / (4 * div))), b0 + k * BEAT / div, 1.0, 0.1)
        for k, m in enumerate([ch[0], ch[2], ch[1] + 12, ch[2] + 12] * 2):
            put(pluck(m + 12, 0.8, 0.18), b0 + k * BEAT / 2)
    # riser (noise sweep + pitch sweep) from 30 s up to the gap before the drop
    rz = DROP_S - 0.5 - build_start
    rn = int(rz * SR)
    rt = np.arange(rn) / SR
    riser = varying_bandpass(noise(rn), np.geomspace(300, 9000, rn), 2.5) * (rt / rz) ** 2 * 0.9
    riser += 0.25 * saw(np.geomspace(110, 880, rn), rn) * (rt / rz) ** 3
    put(riser, build_start, 1.0)

    # --- 42 .. 45.5 s: tension - only riser, heartbeat kicks, reversed crash swell
    for k, s in enumerate([42.0, 42.35, 43.0, 43.35, 44.0, 44.3, 44.8, 45.05]):
        put(kick(0.5), s)
    sn = int(3.5 * SR)
    swell_src = hp(noise(sn), 4000, 2) * exp_env(sn, 1.2, 0.002)
    swell = swell_src[::-1] * np.linspace(0, 1, sn) ** 2 * 0.6
    put(swell, DROP_S - 0.5 - 3.5, 1.0)
    # 45.5 .. 46.0: silence (gap) -> maximum impact at the drop

    # --- 46 s: THE DROP. Double-time drums, distorted lead, driving bass. 32 bars.
    impact = np.zeros(int(3.0 * SR))
    boom = sine(np.geomspace(120, 28, len(impact)), len(impact)) * exp_env(len(impact), 0.8, 0.001)
    impact += 1.6 * boom
    put(impact, DROP_S, 1.0)
    put(crash(0.9), DROP_S, 1.0, -0.2)
    lead_motif = [  # (beat offset within 2 bars, midi, length in beats)
        (0, 69, 1.5), (1.5, 72, 0.5), (2, 76, 1), (3, 74, 0.5), (3.5, 72, 0.5),
        (4, 71, 1.5), (5.5, 72, 0.5), (6, 74, 1), (7, 64, 1),
    ]
    lead_motif_b = [
        (0, 81, 1), (1, 79, 0.5), (1.5, 77, 0.5), (2, 76, 1.5), (3.5, 74, 0.5),
        (4, 76, 1), (5, 72, 1), (6, 71, 1.5), (7.5, 68, 0.5),
    ]
    drop_bars = int((TRACK_S - 8.0 - DROP_S) / BAR)
    for bar in range(drop_bars):
        b0 = DROP_S + bar * BAR
        ch = prog[bar % 4]
        last = bar >= drop_bars - 2
        # drums (double-time feel: kick/snare every 8th note grid)
        for k in range(8):
            s = b0 + k * BEAT / 2
            if k in (0, 3, 5) or (k == 7 and bar % 2 == 1):
                put(kick(1.0), s)
            if k in (2, 6):
                put(snare(0.8), s, 1.0, 0.05)
        for k in range(16):
            put(hat(0.22 if k % 2 else 0.12, open_=(k % 8 == 6)), b0 + k * BEAT / 4, 1.0, 0.45)
        if bar % 8 == 0 and bar > 0:
            put(crash(0.6), b0, 1.0, -0.3)
        # driving 16th bass with root/octave pattern
        for k in range(16):
            m = roots[bar % 4] + (12 if k % 4 == 2 else 0) + (7 if k % 8 == 7 else 0)
            put(bass_note(m, BEAT / 4 * 0.9, 0.45, 900 + 600 * (k % 2)), b0 + k * BEAT / 4)
        # pad
        put(pad_chord(ch, BAR, 0.16, 1600), b0)
        # lead (2-bar motif, alternating A/B every 8 bars)
        if bar % 2 == 0 and not last:
            motif = lead_motif if (bar // 8) % 2 == 0 else lead_motif_b
            for (beat, m, ln) in motif:
                put(lead_note(m, ln * BEAT * 0.95, 0.35), b0 + beat * BEAT, 1.0, 0.15)
                put(lead_note(m - 12, ln * BEAT * 0.95, 0.12), b0 + beat * BEAT, 1.0, -0.25)

    # --- outro: drone + last chord fading
    outro = DROP_S + drop_bars * BAR
    put(pad_chord([45, 57, 60, 64], TRACK_S - outro, 0.3, 1200), outro)
    put(crash(0.7), outro, 1.0)
    put(kick(1.0), outro)

    # simple sidechain pump on the music after the drop (duck pads/bass on each beat)
    pump = np.ones(n)
    for k in range(int((outro - DROP_S) / (BEAT / 2))):
        i = int((DROP_S + k * BEAT / 2) * SR)
        ln = int(BEAT / 2 * SR)
        pump[i:i + ln] = 1 - 0.25 * np.exp(-np.arange(min(ln, n - i)) / SR / 0.06)
    L *= pump
    R *= pump

    mix = np.stack([L, R], axis=1)
    mix = np.tanh(1.1 * mix / np.max(np.abs(mix)))  # gentle master saturation
    mix[-int(3 * SR):] *= np.linspace(1, 0, int(3 * SR))[:, None]
    return mix



# ----------------------------------------------------------------------------------- v2 sounds

def knight_whimper():
    """Weak, broken attempt at a whinny from an exhausted plastic knight."""
    dur = 1.1
    n = int(dur * SR)
    t = tt(dur)
    f0 = 420 + 120 * np.sin(2 * np.pi * 1.2 * t) - 160 * t
    f0 *= 1 + 0.03 * np.sin(2 * np.pi * 23 * t)
    src = saw(f0, n) * 0.6 + 0.5 * noise(n)
    y = varying_bandpass(src, 900 + 400 * np.sin(2 * np.pi * 2 * t), 5.0)
    env = adsr(n, 0.05, 0.2, 0.5, 0.4) * (0.6 + 0.4 * (np.sin(2 * np.pi * 7 * t) > 0))
    return reverb(fade(y * env), 0.4, 0.2)


def knight_happy():
    dur = 0.9
    x = np.zeros(int(dur * SR))
    for i, m in enumerate([72, 76, 79, 84]):
        n = int(0.35 * SR)
        f = mtof(m)
        note = (square(f, n, 0.3) * 0.4 + sine(f, n)) * exp_env(n, 0.12, 0.004)
        place(x, lp(note, 3000), i * 0.11, 0.5)
    for k in range(3):
        place(x, piece_step(1 + k % 3) * 0.5, 0.05 + k * 0.25)
    return reverb(x, 0.4, 0.2)


def knight_eat():
    x = np.zeros(int(1.2 * SR))
    for k in range(5):
        ln = int(0.07 * SR)
        c = bp(noise(ln), 600, 3500) * exp_env(ln, 0.025)
        place(x, c, 0.05 + k * 0.2 + RNG.uniform(-0.02, 0.02), RNG.uniform(0.6, 1.0))
    return x


def knight_bump():
    n = int(0.6 * SR)
    thud = lp(noise(n), 300) * exp_env(n, 0.06) * 2
    ring = (sine(1850, n) + 0.6 * sine(2730, n) + 0.4 * sine(4100, n)) * exp_env(n, 0.18, 0.001) * 0.25
    return reverb(thud + ring, 0.5, 0.25)


def knight_startle():
    x = knight_whimper()[: int(0.5 * SR)]
    jolt = piece_hit(1)[: int(0.4 * SR)]
    out = np.zeros(int(0.9 * SR))
    place(out, jolt, 0.0, 0.8)
    place(out, x * 1.2, 0.08)
    return out


def generator_hum():
    """Seamless 6 s loop: mains hum + harmonics + slow electrical crackle."""
    dur = 6.0
    n = int(dur * SR)
    t = tt(dur)
    hum = sine(50, n) + 0.6 * sine(100, n) + 0.35 * sine(150, n) + 0.2 * sine(250, n)
    hum *= 1 + 0.08 * np.sin(2 * np.pi * (1 / dur) * 3 * t)
    buzz = lp(square(100, n, 0.1), 1800, 2) * 0.12
    crackle = np.zeros(n)
    for k in range(40):
        pos = int(RNG.uniform(0, dur - 0.05) * SR)
        ln = int(RNG.uniform(0.002, 0.01) * SR)
        crackle[pos:pos + ln] += hp(noise(ln), 3000) * RNG.uniform(0.1, 0.4)
    return hum * 0.5 + buzz + crackle   # loop-safe: all tones have integer cycles in 6 s


def generator_shutdown():
    dur = 4.5
    n = int(dur * SR)
    t = tt(dur)
    f = 50 * np.exp(-t / 1.3)
    wind = (sine(f, n) + 0.6 * sine(2 * f, n) + 0.3 * sine(3 * f, n)) * np.exp(-t / 1.8)
    clunk = lp(noise(int(0.3 * SR)), 400) * exp_env(int(0.3 * SR), 0.08) * 3
    relay = wood_knock(1200, 0.1, 8000)
    x = wind * 0.8
    place(x, clunk, 0.0)
    place(x, relay, 0.02, 1.2)
    hiss = hp(noise(n), 2000, 2) * np.exp(-t / 0.8) * 0.3
    return reverb(x + hiss, 0.7, 0.3)


def keypad_beep():
    n = int(0.09 * SR)
    return square(1760, n, 0.5) * adsr(n, 0.002, 0.01, 0.8, 0.02) * 0.4


def keypad_error():
    x = np.zeros(int(0.7 * SR))
    for i in range(2):
        n = int(0.22 * SR)
        place(x, square(220, n, 0.5) * adsr(n, 0.004, 0.02, 0.8, 0.03) * 0.5, i * 0.28)
    return x


def keypad_success():
    x = np.zeros(int(1.4 * SR))
    for i, f in enumerate([1320, 1760, 2640]):
        n = int(0.12 * SR)
        place(x, square(f, n, 0.5) * adsr(n, 0.002, 0.02, 0.8, 0.03) * 0.35, i * 0.13)
    lock = wood_knock(300, 0.4, 2000) * 1.2
    place(x, lock, 0.5)
    place(x, lp(noise(int(0.5 * SR)), 600) * exp_env(int(0.5 * SR), 0.2) * 0.6, 0.55)
    return reverb(x, 0.5, 0.2)


def lab_alarm():
    dur = 3.0
    n = int(dur * SR)
    t = tt(dur)
    f = 700 + 300 * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 2.0 * t)))
    x = lp(saw(f, n), 3000, 2) * 0.6 + square(f, n, 0.5) * 0.2
    return reverb(fade(x, 0.01, 0.2), 0.7, 0.35)


def monster_petrify():
    dur = 4.0
    n = int(dur * SR)
    t = tt(dur)
    g = growl(dur, 300, 80, 4.0, (1000, 300)) * np.clip(1 - t / 3.2, 0, 1) * 0.7
    grind = bp(noise(n), 150, 2500, 2) * np.clip(t / 1.0, 0, 1) * (1 + 0.5 * np.sin(2 * np.pi * 11 * t))
    cracks = np.zeros(n)
    for k in range(80):
        pos = int(RNG.uniform(0.3, 3.8) * SR)
        ln = int(RNG.uniform(0.005, 0.03) * SR)
        cracks[pos:pos + ln] += bp(noise(ln), 1500, 8000) * exp_env(ln, ln / SR / 3) * RNG.uniform(0.2, 0.8)
    final = lp(noise(int(0.6 * SR)), 500) * exp_env(int(0.6 * SR), 0.15) * 2.5
    x = g + 0.6 * grind + 0.7 * cracks
    place(x, final, 3.4)
    return reverb(fade(x), 0.8, 0.35)


def monster_climb():
    x = np.zeros(int(1.6 * SR))
    for k in range(4):
        ln = int(0.12 * SR)
        scrape = bp(noise(ln), 1500, 6000) * np.linspace(1, 0, ln) * 0.7
        grip = lp(noise(int(0.05 * SR)), 500) * exp_env(int(0.05 * SR), 0.015)
        place(x, scrape, k * 0.38)
        place(x, grip, k * 0.38 + 0.1, 1.2)
    return reverb(x, 0.4, 0.2)


def monster_grab():
    n = int(0.8 * SR)
    sw = whoosh(0.35, 400, 3000, 1.2)
    snap = hp(noise(int(0.03 * SR)), 1500) * exp_env(int(0.03 * SR), 0.008) * 2
    x = np.zeros(n)
    place(x, sw, 0.0)
    place(x, snap, 0.3)
    place(x, growl(0.4, 200, 140, 4.0) * adsr(int(0.4 * SR), 0.01, 0.1, 0.6, 0.15) * 0.6, 0.32)
    return reverb(x, 0.4, 0.2)


def monster_fall():
    dur = 3.0
    x = growl(1.6, 380, 120, 5.0, (900, 400)) * adsr(int(1.6 * SR), 0.02, 0.2, 0.8, 0.4)
    out = np.zeros(int(dur * SR))
    place(out, whoosh(1.5, 2000, 300, 1.0) * 0.7, 0.0)
    place(out, x, 0.0, 0.8)
    impact = lp(noise(int(0.8 * SR)), 250) * exp_env(int(0.8 * SR), 0.2) * 3
    place(out, impact, 1.6)
    place(out, piece_break()[: int(1.0 * SR)] * 0.6, 1.62)
    return reverb(out, 0.6, 0.3)


def monster_traitor():
    """Angry low snarl with a hissed tail (the monster recognises the traitor knight)."""
    dur = 2.2
    g = growl(1.5, 140, 90, 6.0, (500, 800)) * adsr(int(1.5 * SR), 0.05, 0.2, 0.8, 0.4)
    out = np.zeros(int(dur * SR))
    place(out, g, 0.0)
    hiss = bp(noise(int(0.7 * SR)), 2500, 8000) * adsr(int(0.7 * SR), 0.05, 0.1, 0.6, 0.4) * 0.5
    place(out, hiss, 1.4)
    return reverb(out, 0.6, 0.3)


def queen_shadow_summon():
    dur = 3.0
    n = int(dur * SR)
    t = tt(dur)
    rev = whoosh(1.4, 200, 4000, 0.8)[::-1]
    choir = np.zeros(n)
    for m in [45, 52, 57, 60, 63]:
        choir += sine(mtof(m) * (1 + 0.003 * np.sin(2 * np.pi * RNG.uniform(3, 6) * t)), n)
    choir = lp(choir, 1500, 2) * np.clip(t / 1.4, 0, 1) * np.exp(-np.maximum(t - 1.6, 0) / 0.6) * 0.3
    boom = sine(np.geomspace(90, 30, int(1.2 * SR)), int(1.2 * SR)) * exp_env(int(1.2 * SR), 0.4)
    x = choir
    place(x, rev, 0.0, 0.8)
    place(x, boom, 1.4, 1.5)
    return reverb(x, 0.8, 0.35)


def chess_grade_good():
    x = np.zeros(int(0.9 * SR))
    for i, m in enumerate([76, 83]):
        place(x, pluck(m + 12, 0.8, 0.5), i * 0.08)
    return reverb(x, 0.5, 0.25)


def chess_grade_bad():
    x = np.zeros(int(0.9 * SR))
    for i, m in enumerate([60, 54]):
        n = int(0.5 * SR)
        place(x, lp(saw(mtof(m), n), 1200, 2) * adsr(n, 0.005, 0.1, 0.6, 0.2) * 0.4, i * 0.15)
    return x


def chess_grade_secret():
    x = np.zeros(int(2.6 * SR))
    for i, m in enumerate([72, 76, 79, 83, 86, 91]):
        place(x, pluck(m + 12, 1.5, 0.45), i * 0.06)
    shimmer = hp(noise(len(x)), 7000) * exp_env(len(x), 0.6, 0.1) * 0.1
    place(x, bell(392.0, 2.0, 1.5) * 0.25, 0.0)
    return reverb(x + shimmer, 0.9, 0.4)


# ----------------------------------------------------------------------------------- v3 sounds

VOWELS.update({"E": (530, 1840, 2480), "U": (320, 800, 2240), "@": (500, 1500, 2500), "Ii": (270, 2290, 3010)})


def fricative(dur, lo, hi, amp=1.0):
    n = int(dur * SR)
    return bp(noise(n), lo, hi, 2) * adsr(n, 0.01, 0.02, 0.8, 0.02) * amp


def rook_sacrifice_shout():
    """Placeholder for 'sacraficestherook': a synthetic excited voice shouting 'HE SACRIFICES THE ROOOOOOK'."""
    total = 3.6
    tl = [
        (0.05, 0.22, "Ii", 0.9),   # (h)E
        (0.32, 0.45, "A", 1.0),    # SA
        (0.52, 0.62, "Ii", 0.8),   # CRI
        (0.70, 0.80, "Ii", 0.8),   # FI
        (0.88, 1.00, "E", 0.8),    # CE(S)
        (1.12, 1.20, "@", 0.6),    # THE
        (1.30, 3.30, "U", 1.0),    # ROOOOOOO(K)
    ]

    def f0(t):
        base = np.interp(t, [0, 0.3, 1.0, 1.25, 1.6, 3.0, 3.3], [190, 230, 260, 240, 330, 300, 220])
        return base * (1 + np.interp(t, [0, 1.5, 3.3], [0, 0.02, 0.05]) * np.sin(2 * np.pi * 6 * t))

    x = voice(tl, f0, total, 0.25, rough=0.15)
    x += 0.35 * voice(tl, lambda t: f0(t) * 0.5, total, 0.1)
    # consonants
    place(x, fricative(0.05, 800, 3000, 0.5), 0.0)       # h
    place(x, fricative(0.09, 4000, 9000, 0.7), 0.22)     # s
    place(x, hp(noise(int(0.02 * SR)), 1500) * 0.6, 0.47)  # k
    place(x, fricative(0.06, 1500, 7000, 0.5), 0.63)     # f
    place(x, fricative(0.08, 4000, 9000, 0.6), 1.0)      # s
    place(x, fricative(0.05, 2000, 6000, 0.4), 1.06)     # th
    place(x, lp(noise(int(0.04 * SR)), 900) * 0.5, 1.26) # r
    place(x, hp(noise(int(0.03 * SR)), 1500) * exp_env(int(0.03 * SR), 0.01) * 1.2, 3.35)  # k
    x = np.tanh(2.0 * x / (np.max(np.abs(x)) + 1e-9))
    crowd = lp(noise(int(total * SR)), 2500, 2) * np.clip(np.linspace(0, 1, int(total * SR)) * 2, 0, 1) * 0.12
    return reverb(x + crowd, 0.7, 0.25)


def grade_checkwave():
    n = int(1.2 * SR)
    t = tt(1.2)
    sweep = sine(np.geomspace(300, 1200, n), n) * np.exp(-t / 0.4) * 0.4
    ripple = sine(880 * (1 + 0.05 * np.sin(2 * np.pi * 9 * t)), n) * exp_env(n, 0.35, 0.01) * 0.4
    return reverb(sweep + ripple + whoosh(1.2, 400, 3000, 2.0) * 0.4, 0.6, 0.3)


def grade_pop():
    n = int(0.25 * SR)
    pop = sine(np.geomspace(900, 1700, n), n) * exp_env(n, 0.05, 0.002)
    return pop * 0.6


def infection_ambient():
    """6 s loop: low choral drone, wet crackles, distant chewing."""
    dur = 6.0
    n = int(dur * SR)
    t = tt(dur)
    drone = (sine(55, n) + 0.7 * sine(58.27, n) + 0.4 * sine(82.5, n)) * (0.6 + 0.4 * np.sin(2 * np.pi * t / dur * 2))
    wet = np.zeros(n)
    for k in range(60):
        pos = int(RNG.uniform(0, dur - 0.05) * SR)
        ln = int(RNG.uniform(0.005, 0.03) * SR)
        wet[pos:pos + ln] += bp(noise(ln), 300, 2500) * exp_env(ln, ln / SR / 3) * RNG.uniform(0.1, 0.5)
    return drone * 0.35 + wet


def infection_spread():
    x = np.zeros(int(1.3 * SR))
    for k in range(25):
        pos = RNG.uniform(0, 1.1)
        ln = int(RNG.uniform(0.004, 0.02) * SR)
        place(x, bp(noise(ln), 1000, 6000) * exp_env(ln, ln / SR / 3), pos, RNG.uniform(0.2, 0.8))
    place(x, lp(noise(int(0.6 * SR)), 200) * exp_env(int(0.6 * SR), 0.2) * 0.8, 0.0)
    return reverb(x, 0.4, 0.2)


def infection_hurt():
    n = int(0.7 * SR)
    burn = bp(noise(n), 2000, 8000) * exp_env(n, 0.2, 0.005)
    tone = sine(np.geomspace(600, 150, n), n) * exp_env(n, 0.25) * 0.5
    return burn + tone


def crystal_hum():
    dur = 4.0
    n = int(dur * SR)
    t = tt(dur)
    x = np.zeros(n)
    for f, a in [(220, 1.0), (330, 0.6), (439.5, 0.5), (660.5, 0.3), (987.75, 0.2)]:
        x += a * sine(f, n) * (0.7 + 0.3 * np.sin(2 * np.pi * (1 / dur) * 2 * t + f))
    shimmer = hp(noise(n), 7000, 2) * 0.03
    return x * 0.3 + shimmer


def cannon_fire():
    n = int(1.6 * SR)
    boom = sine(np.geomspace(160, 40, n), n) * exp_env(n, 0.25, 0.001) * 1.5
    blast = lp(noise(n), 1500, 2) * exp_env(n, 0.12, 0.001)
    zap = sine(np.geomspace(3000, 600, int(0.4 * SR)), int(0.4 * SR)) * exp_env(int(0.4 * SR), 0.12) * 0.4
    x = boom + blast
    place(x, zap, 0.0)
    return reverb(x, 0.6, 0.3)


def cannon_impact():
    n = int(1.4 * SR)
    x = hp(noise(n), 2000, 2) * exp_env(n, 0.25, 0.002) * 0.6 + sine(np.geomspace(1200, 300, n), n) * exp_env(n, 0.3) * 0.5
    shimmer = np.zeros(n)
    for i, m in enumerate([84, 88, 91, 96]):
        place(shimmer, pluck(m, 1.0, 0.3), 0.05 + i * 0.05)
    return reverb(x + shimmer, 0.7, 0.3)


def glue_place():
    n = int(0.5 * SR)
    squish = bp(noise(n), 200, 1200) * adsr(n, 0.02, 0.1, 0.5, 0.2)
    pop = sine(np.geomspace(300, 120, int(0.15 * SR)), int(0.15 * SR)) * exp_env(int(0.15 * SR), 0.05) * 0.6
    place(squish, pop, 0.25)
    return squish


def miner_dig():
    x = np.zeros(int(0.5 * SR))
    place(x, wood_knock(1800, 0.15, 9000) * 0.8, 0.0)
    place(x, bp(noise(int(0.3 * SR)), 300, 3000) * exp_env(int(0.3 * SR), 0.08), 0.02, 0.8)
    return x


def knight_miner_bonk():
    """Funny trampoline 'boing'."""
    n = int(0.9 * SR)
    t = tt(0.9)
    f = 180 + 520 * np.exp(-t / 0.08) + 60 * np.sin(2 * np.pi * 14 * t) * np.exp(-t / 0.3)
    spring = (sine(f, n) + 0.4 * sine(2 * f, n)) * exp_env(n, 0.35, 0.002)
    thud = lp(noise(int(0.1 * SR)), 300) * exp_env(int(0.1 * SR), 0.03) * 1.2
    x = spring * 0.8
    place(x, thud, 0.0)
    return x


def bishop_miner_alert():
    n = int(0.9 * SR)
    t = tt(0.9)
    ping = sine(1400 + 200 * (t > 0.25), n) * exp_env(n, 0.2, 0.002) * 0.5
    scrape = bp(noise(n), 2000, 7000) * np.clip(t / 0.4, 0, 1) * np.exp(-np.maximum(t - 0.4, 0) / 0.15) * 0.5
    return reverb(ping + scrape, 0.5, 0.2)


def bishop_miner_crash():
    n = int(1.2 * SR)
    clang = sum(a * sine(f, n) for f, a in [(523, 1), (1385, 0.6), (2170, 0.4), (3350, 0.25)]) * exp_env(n, 0.3, 0.001)
    thud = lp(noise(int(0.3 * SR)), 400) * exp_env(int(0.3 * SR), 0.08) * 2
    x = clang * 0.4
    place(x, thud, 0.0)
    for k in range(6):
        place(x, wood_knock(RNG.uniform(1500, 3000), 0.06, 8000) * 0.3, 0.15 + k * 0.07)
    return reverb(x, 0.5, 0.25)


def rook_miner_ambient():
    n = int(1.8 * SR)
    t = tt(1.8)
    grind = bp(noise(n), 100, 700, 2) * (0.6 + 0.4 * np.sin(2 * np.pi * 3 * t)) * adsr(n, 0.2, 0.2, 0.8, 0.5)
    hum = sine(70, n) * adsr(n, 0.2, 0.2, 0.8, 0.5) * 0.4
    return grind + hum


def bird_screech():
    n = int(1.0 * SR)
    t = tt(1.0)
    f0 = 2200 + 900 * np.sin(2 * np.pi * 1.6 * t) - 900 * t
    x = saw(f0, n) * 0.4 + sine(f0 * 1.5, n) * 0.3
    x = varying_bandpass(x + 0.3 * noise(n), f0 * 1.2, 4.0) * adsr(n, 0.02, 0.2, 0.7, 0.3)
    glitter = hp(noise(n), 8000) * exp_env(n, 0.5) * 0.15
    return reverb(np.tanh(2 * x) + glitter, 0.6, 0.3)


def bird_flap():
    x = np.zeros(int(0.7 * SR))
    for k in range(2):
        ln = int(0.18 * SR)
        place(x, bp(noise(ln), 200, 1500) * np.sin(np.linspace(0, np.pi, ln)) ** 2 * 1.2, k * 0.3)
        place(x, hp(noise(int(0.08 * SR)), 6000) * exp_env(int(0.08 * SR), 0.03) * 0.2, k * 0.3 + 0.05)
    return x


def spider_skitter():
    x = np.zeros(int(0.8 * SR))
    for k in range(12):
        place(x, wood_knock(RNG.uniform(1800, 2600), 0.04, 9000) * RNG.uniform(0.3, 0.7), k * 0.06 + RNG.uniform(0, 0.02))
    return x


def spider_drop():
    x = np.zeros(int(0.9 * SR))
    place(x, whoosh(0.4, 3000, 600, 1.5) * 0.7, 0.0)
    place(x, piece_step(2) * 1.2, 0.4)
    place(x, spider_skitter()[: int(0.3 * SR)] * 0.6, 0.45)
    return x


def spider_hiss():
    n = int(0.8 * SR)
    return bp(noise(n), 2500, 9000) * adsr(n, 0.05, 0.1, 0.7, 0.3) * (1 + 0.4 * np.sin(2 * np.pi * 30 * tt(0.8)))


# ----------------------------------------------------------------------------------- v4 sounds

def pawn_miner_dig():
    x = np.zeros(int(0.32 * SR))
    for k in range(3):
        place(x, wood_knock(2200 + 300 * k, 0.08, 9000) * 0.7, k * 0.07)
        place(x, bp(noise(int(0.08 * SR)), 400, 3000) * exp_env(int(0.08 * SR), 0.03) * 0.5, k * 0.07)
    return x


def pawn_miner_ambient():
    n = int(0.9 * SR)
    t = tt(0.9)
    f = 520 + 120 * np.sin(2 * np.pi * 3 * t)
    chirp = (square(f, n, 0.25) * 0.3 + sine(f * 2, n) * 0.2) * adsr(n, 0.02, 0.1, 0.5, 0.2)
    return lp(chirp, 3000) + miner_dig()[: n] * 0.3 if len(miner_dig()) >= n else lp(chirp, 3000)


def portal_ambient():
    dur = 5.0
    n = int(dur * SR)
    t = tt(dur)
    swirl = varying_bandpass(noise(n), 600 + 400 * np.sin(2 * np.pi * 0.4 * t), 3.0) * 0.6
    tone = (sine(146.8, n) + 0.6 * sine(220.2, n) + 0.3 * sine(293.6, n)) * (0.6 + 0.4 * np.sin(2 * np.pi * 0.2 * t)) * 0.25
    return swirl + tone


def portal_open():
    x = np.zeros(int(3.0 * SR))
    place(x, whoosh(1.2, 200, 3000, 1.0) * 0.8, 0.0)
    for i, m in enumerate([57, 60, 64, 69, 72, 76]):
        place(x, pluck(m + 12, 1.6, 0.35), 0.4 + i * 0.09)
    place(x, bell(220.0, 2.0, 1.6) * 0.3, 0.9)
    return reverb(x, 0.8, 0.35)


def portal_travel():
    n = int(2.5 * SR)
    t = tt(2.5)
    rise = varying_bandpass(noise(n), np.geomspace(200, 6000, n), 2.0) * np.sin(np.linspace(0, np.pi, n)) * 0.8
    tone = sine(np.geomspace(110, 880, n), n) * np.sin(np.linspace(0, np.pi, n)) ** 2 * 0.3
    return reverb(rise + tone, 0.7, 0.3)


def golden_rook_ambient():
    n = int(0.8 * SR)
    clink = sum(a * sine(f, n) for f, a in [(1320, 1), (2650, 0.5), (3960, 0.3)]) * exp_env(n, 0.15, 0.002)
    hum = sine(196, n) * adsr(n, 0.05, 0.1, 0.5, 0.3) * 0.3
    return clink * 0.4 + hum


def golden_rook_accept():
    x = np.zeros(int(1.1 * SR))
    for i, m in enumerate([72, 76, 79]):
        place(x, pluck(m + 12, 0.8, 0.45), i * 0.08)
    place(x, golden_rook_ambient() * 0.6, 0.0)
    return reverb(x, 0.5, 0.25)


def golden_rook_barter():
    """Coins jingling while it examines the gold, then a satisfied 'ding'."""
    x = np.zeros(int(2.6 * SR))
    for k in range(18):
        ln = int(0.12 * SR)
        f = RNG.uniform(2500, 5200)
        coin = (sine(f, ln) + 0.5 * sine(f * 1.47, ln)) * exp_env(ln, 0.04, 0.001)
        place(x, coin, RNG.uniform(0.05, 1.9), RNG.uniform(0.15, 0.4))
    place(x, bell(523.25, 1.0, 0.8) * 0.4, 2.0)
    return reverb(x, 0.5, 0.2)


def golden_rook_refuse():
    x = np.zeros(int(0.7 * SR))
    for i, f in enumerate([330, 247]):
        n = int(0.25 * SR)
        place(x, (sine(f, n) + 0.3 * sine(f * 2.7, n)) * exp_env(n, 0.12, 0.002) * 0.6, i * 0.2)
    return x


def music_chess_realm():
    """Original ambient track for the Chess Realm (~64 s): music-box melody over a dark pad."""
    total = 64.0
    n = int(total * SR)
    L = np.zeros(n)
    R = np.zeros(n)
    prog = [[50, 53, 57], [46, 50, 53], [48, 52, 55], [45, 49, 52]]   # Dm Bb C A
    melody = [74, 72, 69, 70, 69, 65, 67, 69, 72, 70, 69, 67, 65, 64, 62, 61]
    bar = 4.0
    for b in range(16):
        ch = prog[b % 4]
        pad = pad_chord([c for c in ch], bar, 0.25, 700)
        place(L, pad[:, 0], b * bar)
        place(R, pad[:, 1], b * bar)
        m = melody[b % len(melody)]
        for k, off in enumerate([0, 1.0, 2.0, 3.0]):
            note = m if k == 0 else (ch[k % 3] + 24)
            p = reverb(pluck(note, 2.0, 0.3 if k == 0 else 0.15), 0.8, 0.4)
            pan = -0.5 + k * 0.33
            place(L, p * (1 - pan) / 2 * 2, b * bar + off)
            place(R, p * (1 + pan) / 2 * 2, b * bar + off)
    drone = sine(36.7, n) * 0.15
    L += drone
    R += drone
    mix = np.stack([L, R], axis=1)
    mix[: int(3 * SR)] *= np.linspace(0, 1, int(3 * SR))[:, None]
    mix[-int(4 * SR):] *= np.linspace(1, 0, int(4 * SR))[:, None]
    return mix


# ----------------------------------------------------------------------------------- v5 sounds

def boss_emerge():
    dur = 6.0
    n = int(dur * SR)
    t = tt(dur)
    quake = lp(noise(n), 90, 4) * 4 * np.clip(t / 1.5, 0, 1) * np.clip((dur - t) / 1.0, 0, 1)
    groan = growl(dur, 45, 70, 4.0, (200, 400)) * adsr(n, 1.5, 0.5, 0.8, 1.2) * 0.7
    cracks = np.zeros(n)
    for k in range(120):
        pos = int(RNG.uniform(0.3, 5.6) * SR)
        ln = int(RNG.uniform(0.01, 0.08) * SR)
        cracks[pos:pos + ln] += bp(noise(ln), RNG.uniform(200, 800), RNG.uniform(2000, 6000)) * exp_env(ln, ln / SR / 4) * RNG.uniform(0.3, 1.0)
    return reverb(quake + groan + cracks * 0.6, 0.9, 0.35)


def boss_roar():
    dur = 4.0
    n = int(dur * SR)
    g = growl(dur, 60, 40, 7.0, (300, 700)) * adsr(n, 0.15, 0.4, 0.9, 1.2)
    g2 = growl(dur, 120, 80, 5.0, (600, 1200)) * adsr(n, 0.2, 0.4, 0.8, 1.2) * 0.6
    sub = sine(np.geomspace(55, 30, n), n) * adsr(n, 0.1, 0.5, 0.8, 1.0) * 0.8
    return reverb(g + g2 + sub, 1.0, 0.4)


def boss_slam():
    n = int(3.0 * SR)
    boom = sine(np.geomspace(80, 25, n), n) * exp_env(n, 0.5, 0.001) * 2.0
    crash = lp(noise(n), 800, 2) * exp_env(n, 0.3, 0.001) * 1.5
    debris = np.zeros(n)
    for k in range(60):
        place(debris, wood_knock(RNG.uniform(300, 1500), 0.12, 4000) * RNG.uniform(0.1, 0.4), RNG.uniform(0.1, 2.2))
    return reverb(boom + crash + debris, 0.9, 0.3)


def boss_sweep():
    x = whoosh(1.6, 150, 1500, 0.8) * 1.2
    n = len(x)
    x += lp(noise(n), 300, 2) * np.sin(np.linspace(0, np.pi, n)) * 0.8
    return reverb(x, 0.7, 0.3)


def boss_hurt():
    n = int(1.5 * SR)
    return reverb(growl(1.5, 140, 70, 6.0, (500, 300)) * adsr(n, 0.01, 0.2, 0.6, 0.6), 0.8, 0.35)


def boss_death():
    dur = 8.0
    n = int(dur * SR)
    t = tt(dur)
    g = growl(dur, 90, 25, 5.0, (600, 150)) * adsr(n, 0.05, 1.0, 0.8, 3.0)
    rumble = lp(noise(n), 100, 4) * 3 * np.clip(t / 2, 0, 1) * np.clip((dur - t) / 2, 0, 1)
    x = g + rumble
    place(x, bell(98.0, 5.0, 4.0) * 0.6, 3.0)
    return reverb(fade(x, 0.01, 1.0), 1.0, 0.4)


def music_boss():
    """Original ~48 s loopable boss track: driving drums, low brass-like stabs, dissonant choir."""
    bpm = 140.0
    beat = 60.0 / bpm
    barl = 4 * beat
    bars = 28
    total = bars * barl
    n = int(total * SR)
    L = np.zeros(n)
    R = np.zeros(n)
    prog = [38, 38, 41, 37]
    for b in range(bars):
        b0 = b * barl
        root = prog[b % 4]
        for k in range(8):
            s = b0 + k * beat / 2
            if k in (0, 3, 4, 6):
                place(L, kick(1.0), s); place(R, kick(1.0), s)
            if k in (2, 6):
                sn = snare(0.8); place(L, sn, s); place(R, sn, s)
        for k in range(16):
            h = hat(0.15); place(L, h * 0.6, b0 + k * beat / 4); place(R, h, b0 + k * beat / 4)
        for k, off in enumerate([0, 0.75, 1.5, 3.0]):
            st = bass_note(root + (12 if k == 2 else 0), beat * 0.6, 0.6, 700)
            place(L, st, b0 + off * beat); place(R, st, b0 + off * beat)
        if b % 2 == 0:
            ch = pad_chord([root + 12, root + 13, root + 19], barl * 2, 0.25, 1400)
            place(L, ch[:, 0], b0); place(R, ch[:, 1], b0)
    mix = np.stack([L, R], axis=1)
    return np.tanh(1.2 * mix / np.max(np.abs(mix)))


def extreme_sting():
    dur = 4.0
    n = int(dur * SR)
    t = tt(dur)
    cluster = sum(saw(mtof(m) * (1 + 0.003 * np.sin(2 * np.pi * 5 * t)), n) for m in [33, 34, 39, 40, 45, 46])
    cluster = lp(cluster, 1800, 2) * np.clip(t / 0.1, 0, 1) * np.exp(-t / 1.6) * 0.5
    hit = sine(np.geomspace(100, 30, n), n) * exp_env(n, 0.6, 0.001) * 1.5
    return reverb(cluster + hit, 0.9, 0.35)


def knife_scrape():
    n = int(0.45 * SR)
    t = tt(0.45)
    scr = bp(noise(n), 2500, 8000) * (0.6 + 0.4 * np.sin(2 * np.pi * 40 * t)) * adsr(n, 0.01, 0.05, 0.7, 0.15)
    chip = np.zeros(n)
    for k in range(4):
        place(chip, wood_knock(RNG.uniform(900, 1600), 0.05, 6000) * 0.4, 0.05 + k * 0.09)
    return scr * 0.6 + chip


# ----------------------------------------------------------------------------------- v6 sounds

def trian_begin():
    """A glassy three-note chime (three triangles) with a green shimmer tail."""
    x = np.zeros(int(4.0 * SR))
    for i, m in enumerate([76, 83, 88]):
        n = int(3.0 * SR)
        f = mtof(m)
        note = (sine(f, n) + 0.4 * sine(f * 2.0, n) + 0.2 * sine(f * 3.0, n)) * exp_env(n, 1.0, 0.003)
        place(x, note * 0.45, i * 0.35)
    shimmer = hp(noise(len(x)), 6000, 2) * exp_env(len(x), 1.5, 0.3) * 0.06
    return reverb(x + shimmer, 0.9, 0.45)


def music_trian():
    """Original ~60 s ambient for Trian: slow lydian pads, soft triangle-wave arpeggios."""
    total = 60.0
    n = int(total * SR)
    L = np.zeros(n)
    R = np.zeros(n)
    prog = [[53, 57, 60, 64], [55, 59, 62, 66], [52, 57, 59, 64], [53, 57, 60, 67]]
    bar = 5.0
    for b in range(12):
        ch = prog[b % 4]
        pad = pad_chord(ch, bar, 0.22, 900)
        place(L, pad[:, 0], b * bar)
        place(R, pad[:, 1], b * bar)
        for k in range(8):
            m = ch[k % 4] + 24
            nn = int(1.2 * SR)
            f = mtof(m)
            ph = osc_phase(f, nn) % 1.0
            tri = (2 * np.abs(2 * ph - 1) - 1) * exp_env(nn, 0.5, 0.005) * 0.12
            pan = -0.6 + k * 0.17
            place(L, tri * (1 - pan), b * bar + k * 0.6)
            place(R, tri * (1 + pan), b * bar + k * 0.6)
    mix = np.stack([L, R], axis=1)
    mix[: int(3 * SR)] *= np.linspace(0, 1, int(3 * SR))[:, None]
    mix[-int(4 * SR):] *= np.linspace(1, 0, int(4 * SR))[:, None]
    return mix

# ----------------------------------------------------------------------------------- main

# ----------------------------------------------------------------------------------------------- v7

def metal_clank(f=420, dur=0.5, gain=1.0):
    n = int(dur * SR)
    partials = [(f, 1.0), (f * 2.76, 0.6), (f * 5.40, 0.35), (f * 8.93, 0.2)]
    x = sum(a * sine(pf, n) * exp_env(n, dur * (0.5 / (1 + i)), 0.001) for i, (pf, a) in enumerate(partials))
    x += bp(noise(n), 1500, 6000) * exp_env(n, 0.03) * 0.8
    return x * gain


def sentinel_ambient():
    n = int(1.6 * SR)
    x = growl(1.6, 70, 60, 3.0, (250, 400)) * adsr(n, 0.3, 0.3, 0.6, 0.5) * 0.7
    place(x, metal_clank(300, 0.6, 0.4), 0.2)
    place(x, metal_clank(260, 0.6, 0.3), 0.9)
    return reverb(x, 0.5, 0.25)


def sentinel_bash():
    x = np.zeros(int(0.9 * SR))
    place(x, whoosh(0.25, 300, 1500) * 0.6, 0.0)
    place(x, metal_clank(180, 0.7, 1.2), 0.22)
    place(x, lp(noise(int(0.3 * SR)), 300) * exp_env(int(0.3 * SR), 0.1) * 1.5, 0.22)
    return np.tanh(1.5 * x)


def sentinel_hurt():
    n = int(0.5 * SR)
    x = growl(0.5, 120, 80, 5.0, (350, 300)) * adsr(n, 0.005, 0.1, 0.5, 0.2) * 0.7
    place(x, metal_clank(520, 0.4, 0.7), 0.0)
    return x


def sentinel_death():
    x = np.zeros(int(2.4 * SR))
    place(x, growl(1.2, 110, 40, 5.0, (400, 200)) * adsr(int(1.2 * SR), 0.01, 0.2, 0.6, 0.6), 0.0)
    for i, f in enumerate([340, 280, 230, 190]):
        place(x, metal_clank(f, 0.7, 0.8 - i * 0.12), 0.5 + i * 0.28)
    return reverb(x, 0.6, 0.3)


def wraith_ambient():
    t = tt(2.2); n = len(t)
    f0 = 420 + 120 * np.sin(2 * np.pi * 0.7 * t) + 40 * np.sin(2 * np.pi * 5.3 * t)
    x = varying_bandpass(noise(n) * 0.6 + 0.4 * sine(f0, n), f0 * 2, 6.0) * adsr(n, 0.5, 0.3, 0.7, 0.8)
    return reverb(x, 0.9, 0.5)


def wraith_charge():
    t = tt(1.0); n = len(t)
    f0 = np.geomspace(300, 1400, n)
    x = varying_bandpass(noise(n) + 0.5 * saw(f0, n), f0, 5.0) * adsr(n, 0.05, 0.2, 0.8, 0.3)
    return reverb(np.tanh(2 * x), 0.8, 0.45)


def wraith_hurt():
    t = tt(0.5); n = len(t)
    f0 = np.geomspace(900, 500, n)
    x = varying_bandpass(noise(n) + 0.6 * sine(f0, n), f0 * 1.5, 5.0) * adsr(n, 0.005, 0.1, 0.6, 0.25)
    return reverb(x, 0.7, 0.4)


def wraith_death():
    t = tt(2.5); n = len(t)
    f0 = np.geomspace(800, 90, n)
    x = varying_bandpass(noise(n) + 0.7 * saw(f0, n), f0 * 2, 4.0) * adsr(n, 0.01, 0.3, 0.6, 1.2)
    return reverb(x, 0.95, 0.6)


def hunter_ambient():
    n = int(1.2 * SR)
    x = np.zeros(n)
    for k in range(5):
        ln = int(0.07 * SR)
        place(x, bp(noise(ln), 2000, 7000) * exp_env(ln, 0.02) * 0.6, 0.1 + k * 0.12 + 0.03 * (k % 2))
    t = tt(1.2)
    x += sine(mtof(83) * (1 + 0.01 * np.sin(2 * np.pi * 6 * t)), n) * adsr(n, 0.3, 0.2, 0.3, 0.4) * 0.15
    return reverb(x, 0.6, 0.35)


def hunter_pounce():
    x = np.zeros(int(0.8 * SR))
    place(x, growl(0.45, 400, 250, 6.0, (1200, 900)) * adsr(int(0.45 * SR), 0.005, 0.1, 0.7, 0.2), 0.0)
    place(x, whoosh(0.35, 500, 3000) * 0.5, 0.05)
    return x


def hunter_hurt():
    n = int(0.4 * SR)
    return growl(0.4, 600, 380, 5.0, (1400, 1000)) * adsr(n, 0.004, 0.08, 0.5, 0.2)


def hunter_death():
    x = np.zeros(int(2.0 * SR))
    place(x, growl(0.8, 500, 150, 5.0, (1300, 600)) * adsr(int(0.8 * SR), 0.005, 0.2, 0.6, 0.4), 0.0)
    place(x, trigon_dissolve() * 0.7, 0.4)
    return x


def trigon_ambient():
    x = np.zeros(int(1.6 * SR))
    for i, m in enumerate([88, 95, 91]):
        n = int(0.9 * SR)
        f = mtof(m)
        tri = (sine(f, n) - sine(3 * f, n) / 9 + sine(5 * f, n) / 25) * exp_env(n, 0.4, 0.01)
        place(x, tri * 0.35, i * 0.22)
    return reverb(x, 0.85, 0.45)


def trigon_dissolve():
    n = int(1.6 * SR)
    t = tt(1.6)
    x = hp(noise(n), 4000) * adsr(n, 0.02, 0.3, 0.5, 0.8) * 0.4
    x += sine(np.geomspace(mtof(96), mtof(72), n), n) * exp_env(n, 0.6) * 0.3
    return reverb(x, 0.9, 0.5)


def boar_grunt(pitch=1.0, dur=0.35):
    n = int(dur * SR)
    t = tt(dur)
    f0 = 95 * pitch * (1 + 0.15 * np.sin(2 * np.pi * 9 * t))
    src = saw(f0, n) + 0.7 * noise(n)
    y = varying_bandpass(src, np.linspace(500, 380, n) * pitch, 2.5)
    return np.tanh(3 * y / (np.max(np.abs(y)) + 1e-9)) * adsr(n, 0.01, 0.08, 0.6, 0.15)


def boar_ambient():
    x = np.zeros(int(1.0 * SR))
    place(x, boar_grunt(1.0, 0.3), 0.0)
    place(x, boar_grunt(1.1, 0.25) * 0.8, 0.38)
    return x * 0.8


def boar_hurt():
    return boar_grunt(1.8, 0.4)


def boar_death():
    x = np.zeros(int(1.2 * SR))
    place(x, boar_grunt(1.6, 0.4), 0.0)
    place(x, boar_grunt(0.9, 0.6) * 0.7, 0.35)
    return x


def hen_cluck(pitch=1.0):
    n = int(0.12 * SR)
    f0 = np.geomspace(900 * pitch, 600 * pitch, n)
    y = varying_bandpass(saw(f0, n) + 0.3 * noise(n), f0 * 2.2, 3.0)
    return np.tanh(2 * y / (np.max(np.abs(y)) + 1e-9)) * exp_env(n, 0.05, 0.003)


def hen_ambient():
    x = np.zeros(int(1.0 * SR))
    for i, (tm, pt) in enumerate([(0.0, 1.0), (0.16, 1.05), (0.3, 0.95), (0.55, 1.2)]):
        place(x, hen_cluck(pt) * (0.9 if i < 3 else 0.7), tm)
    return x * 0.8


def hen_hurt():
    n = int(0.3 * SR)
    f0 = np.geomspace(1800, 1100, n)
    return np.tanh(2 * varying_bandpass(saw(f0, n) + 0.4 * noise(n), f0 * 1.5, 3.0)) * adsr(n, 0.003, 0.05, 0.5, 0.15)


def hen_death():
    x = np.zeros(int(0.8 * SR))
    place(x, hen_hurt(), 0.0)
    place(x, bird_flap() * 0.4, 0.15)
    return x


def hen_lay():
    x = np.zeros(int(0.6 * SR))
    place(x, hen_cluck(1.3), 0.0)
    place(x, wood_knock(1400, 0.12, 5000) * 0.5, 0.2)
    return x


def citizen_voice(syllables, base=210):
    total = 0.17 * len(syllables) + 0.2
    n = int(total * SR)
    x = np.zeros(n)
    for i, (dp, formant) in enumerate(syllables):
        ln = int(0.15 * SR)
        f0 = base * 2 ** (dp / 12) * (1 + 0.02 * np.sin(np.linspace(0, 6, ln)))
        src = saw(f0, ln) + 0.15 * noise(ln)
        y = varying_bandpass(src, np.full(ln, formant), 3.0) + 0.6 * varying_bandpass(src, np.full(ln, formant * 2.4), 5.0)
        place(x, y * adsr(ln, 0.01, 0.04, 0.7, 0.05), i * 0.17)
    return x / (np.max(np.abs(x)) + 1e-9)


def citizen_ambient():
    return citizen_voice([(0, 700), (3, 1000), (-2, 600)])


def citizen_trade():
    return citizen_voice([(2, 900), (5, 1200)])


def citizen_no():
    return citizen_voice([(0, 500), (-4, 450)])


def citizen_hurt():
    return citizen_voice([(7, 800)], base=260)


def guard_ambient():
    x = np.zeros(int(1.2 * SR))
    place(x, metal_clank(240, 0.8, 0.6), 0.0)
    place(x, growl(0.6, 90, 85, 2.0, (300, 350)) * adsr(int(0.6 * SR), 0.1, 0.2, 0.5, 0.2) * 0.5, 0.3)
    return x


def guard_swing():
    x = np.zeros(int(0.7 * SR))
    place(x, whoosh(0.4, 200, 1800) * 0.9, 0.0)
    place(x, metal_clank(700, 0.3, 0.3), 0.32)
    return x


def city_bell():
    x = np.zeros(int(6.0 * SR))
    for i in range(3):
        place(x, bell(mtof(55), 4.0, 2.5) * 0.6, i * 1.2)
        place(x, bell(mtof(67), 3.0, 1.8) * 0.25, i * 1.2)
    return reverb(x, 0.8, 0.35)


def white_tame():
    x = np.zeros(int(1.6 * SR))
    for i, m in enumerate([72, 76, 79, 84]):
        place(x, pluck(m + 12, 1.0, 0.5), i * 0.1)
    place(x, hp(noise(int(1.2 * SR)), 7000) * exp_env(int(1.2 * SR), 0.5) * 0.08, 0.1)
    return reverb(x, 0.6, 0.3)


def white_tame_fail():
    x = np.zeros(int(0.8 * SR))
    place(x, wood_knock(700, 0.15, 3000), 0.0)
    place(x, lp(noise(int(0.5 * SR)), 1500) * exp_env(int(0.5 * SR), 0.2) * 0.3, 0.05)
    return x


def white_ambient():
    x = np.zeros(int(0.8 * SR))
    place(x, wood_knock(1100, 0.15, 5000) * 0.7, 0.0)
    place(x, bell(mtof(91), 0.6, 0.4) * 0.15, 0.05)
    return x


def army_command():
    x = np.zeros(int(1.0 * SR))
    for i, m in enumerate([67, 72]):
        n = int(0.4 * SR)
        f = mtof(m)
        place(x, (saw(f, n) * 0.4 + square(f, n) * 0.2) * adsr(n, 0.02, 0.05, 0.8, 0.1), i * 0.22)
    return reverb(lp(x, 3500), 0.5, 0.25)


def army_horn():
    total = 3.0
    n = int(total * SR)
    t = tt(total)
    f = mtof(50) * (1 + 0.004 * np.sin(2 * np.pi * 5 * t)) * np.where(t < 0.15, 0.94 + 0.4 * t, 1.0)
    x = (saw(f, n) + 0.5 * saw(f * 1.5, n)) * adsr(n, 0.15, 0.2, 0.8, 0.8)
    x = varying_bandpass(x, np.full(n, 700), 1.2)
    return reverb(np.tanh(1.5 * x), 0.8, 0.4)


def castle_chest():
    x = np.zeros(int(1.0 * SR))
    ln = int(0.5 * SR)
    t = np.linspace(0, 1, ln)
    creak = varying_bandpass(saw(180 + 90 * t, ln) + 0.3 * noise(ln), 600 + 500 * t, 8.0) * np.sin(np.pi * t)
    place(x, creak * 0.7, 0.0)
    place(x, wood_knock(300, 0.2, 2000), 0.45)
    place(x, golden_rook_ambient() * 0.3, 0.5)
    return x


# ----------------------------------------------------------------------------------------------- v8

def piece_eat():
    x = np.zeros(int(0.9 * SR))
    for k in range(4):
        ln = int(0.08 * SR)
        place(x, bp(noise(ln), 800, 4000) * exp_env(ln, 0.03) * (0.8 - 0.1 * k), 0.05 + k * 0.18)
        place(x, wood_knock(1500 + 120 * k, 0.06, 6000) * 0.25, 0.08 + k * 0.18)
    return x


def army_deliver():
    x = np.zeros(int(0.6 * SR))
    place(x, whoosh(0.25, 600, 2500) * 0.6, 0.0)
    place(x, pluck(84, 0.4, 0.3), 0.22)
    return x


def army_craft():
    x = np.zeros(int(1.4 * SR))
    for k in range(4):
        place(x, metal_clank(650 + 80 * (k % 2), 0.35, 0.5), k * 0.28)
    place(x, hp(noise(int(0.4 * SR)), 5000) * exp_env(int(0.4 * SR), 0.15) * 0.2, 1.0)
    return x


def army_build():
    x = np.zeros(int(0.8 * SR))
    place(x, wood_knock(500, 0.2, 2500), 0.0)
    place(x, lp(noise(int(0.25 * SR)), 900) * exp_env(int(0.25 * SR), 0.08) * 0.6, 0.02)
    place(x, wood_knock(560, 0.18, 2500) * 0.8, 0.35)
    return x


def territory_capture():
    x = np.zeros(int(4.0 * SR))
    place(x, army_horn()[: int(2.5 * SR)] * 0.6, 0.0)
    for i, m in enumerate([67, 71, 74, 79]):
        n = int(1.6 * SR)
        f = mtof(m)
        place(x, (saw(f, n) * 0.25 + sine(f * 2, n) * 0.2) * adsr(n, 0.03, 0.2, 0.6, 0.6), 1.2 + i * 0.25)
    return reverb(lp(x, 5000), 0.8, 0.35)


def flag_place():
    x = np.zeros(int(0.7 * SR))
    place(x, wood_knock(420, 0.2, 2200), 0.0)
    ln = int(0.4 * SR)
    place(x, bp(noise(ln), 300, 2500) * np.sin(np.linspace(0, np.pi, ln)) ** 2 * 0.5, 0.12)
    return x


def base_claim():
    x = np.zeros(int(3.0 * SR))
    for i, m in enumerate([60, 64, 67, 72]):
        place(x, bell(mtof(m + 12), 2.0, 1.2) * 0.3, i * 0.15)
    return reverb(x, 0.8, 0.35)


SOUND_EVENTS = {
    # event id: (list of (file, extra json props), subtitle?)
    "monster.ambient": ["monster/ambient1", "monster/ambient2", "monster/ambient3"],
    "monster.hurt": ["monster/hurt1", "monster/hurt2"],
    "monster.death": ["monster/death"],
    "monster.scream": [("monster/scream", {"attenuation_distance": 128})],
    "monster.count": [("monster/count", {"attenuation_distance": 48})],
    "monster.check": [("monster/check", {"attenuation_distance": 128})],
    "monster.emerge": [("monster/emerge", {"attenuation_distance": 48})],
    "monster.flee": ["monster/flee"],
    "monster.sting": [("monster/sting", {"attenuation_distance": 64})],
    "music.kocmoc": [("music/kocmoc", {"stream": True})],
    "chess.move": ["chess/move1", "chess/move2"],
    "chess.capture": ["chess/capture"],
    "chess.check": ["chess/check"],
    "piece.step": ["piece/step1", "piece/step2", "piece/step3"],
    "piece.hit": ["piece/hit1", "piece/hit2"],
    "piece.break": ["piece/break"],
    "piece.windup": [("piece/windup", {"attenuation_distance": 32})],
    "piece.dash": ["piece/dash"],
    "piece.leap": ["piece/leap"],
    "piece.charge": [("piece/charge", {"attenuation_distance": 32})],
    "piece.promote": ["piece/promote"],
    # v2
    "knight.whimper": ["knight/whimper"],
    "knight.happy": ["knight/happy"],
    "knight.eat": ["knight/eat"],
    "knight.bump": ["knight/bump"],
    "knight.startle": ["knight/startle"],
    "generator.hum": [("generator/hum", {"attenuation_distance": 24})],
    "generator.shutdown": [("generator/shutdown", {"attenuation_distance": 48})],
    "keypad.beep": ["keypad/beep"],
    "keypad.error": ["keypad/error"],
    "keypad.success": ["keypad/success"],
    "lab.alarm": [("lab/alarm", {"attenuation_distance": 48})],
    "monster.petrify": [("monster/petrify", {"attenuation_distance": 64})],
    "monster.climb": ["monster/climb"],
    "monster.grab": ["monster/grab"],
    "monster.fall": [("monster/fall", {"attenuation_distance": 64})],
    "monster.traitor": [("monster/traitor", {"attenuation_distance": 48})],
    "queen.shadow_summon": [("queen/shadow_summon", {"attenuation_distance": 48})],
    "chess.grade_good": ["chess/grade_good"],
    "chess.grade_bad": ["chess/grade_bad"],
    "chess.grade_secret": ["chess/grade_secret"],
    # v3
    "grade.rook_sacrifice": [("grade/sacraficestherook", {"attenuation_distance": 64})],
    "music.extreme_brilliant": [("music/musicforbril", {"stream": True})],
    "grade.checkwave": ["grade/checkwave"],
    "grade.pop": ["grade/pop"],
    "infection.ambient": [("infection/ambient", {"attenuation_distance": 24})],
    "infection.spread": ["infection/spread"],
    "infection.hurt": ["infection/hurt"],
    "crystal.hum": [("crystal/hum", {"attenuation_distance": 32})],
    "cannon.fire": [("cannon/fire", {"attenuation_distance": 48})],
    "cannon.impact": ["cannon/impact"],
    "glue.place": ["glue/place"],
    "miner.dig": ["miner/dig"],
    "knight_miner.bonk": ["knight_miner/bonk"],
    "bishop_miner.alert": [("bishop_miner/alert", {"attenuation_distance": 32})],
    "bishop_miner.crash": ["bishop_miner/crash"],
    "rook_miner.ambient": ["rook_miner/ambient"],
    "bird.screech": [("bird/screech", {"attenuation_distance": 64})],
    "bird.flap": ["bird/flap"],
    "spider.skitter": ["spider/skitter"],
    "spider.drop": ["spider/drop"],
    "spider.hiss": ["spider/hiss"],
    # v4
    "pawn_miner.dig": ["pawn_miner/dig"],
    "pawn_miner.ambient": ["pawn_miner/ambient"],
    "chess_portal.ambient": [("chess_portal/ambient", {"attenuation_distance": 16})],
    "chess_portal.open": [("chess_portal/open", {"attenuation_distance": 32})],
    "chess_portal.travel": ["chess_portal/travel"],
    "golden_rook.ambient": ["golden_rook/ambient"],
    "golden_rook.accept": ["golden_rook/accept"],
    "golden_rook.barter": ["golden_rook/barter"],
    "golden_rook.refuse": ["golden_rook/refuse"],
    "music.chess_realm": [("music/chess_realm", {"stream": True})],
    # v5
    "boss.emerge": [("boss/emerge", {"attenuation_distance": 128})],
    "boss.roar": [("boss/roar", {"attenuation_distance": 128})],
    "boss.slam": [("boss/slam", {"attenuation_distance": 96})],
    "boss.sweep": [("boss/sweep", {"attenuation_distance": 64})],
    "boss.hurt": [("boss/hurt", {"attenuation_distance": 64})],
    "boss.death": [("boss/death", {"attenuation_distance": 128})],
    "music.boss": [("music/boss", {"stream": True})],
    "extreme.sting": ["extreme/sting"],
    "knife.scrape": ["knife/scrape"],
    # v6
    "trian.begin": ["trian/begin"],
    "black_sentinel.ambient": ["black_sentinel/ambient"],
    "black_sentinel.bash": ["black_sentinel/bash"],
    "black_sentinel.hurt": ["black_sentinel/hurt"],
    "black_sentinel.death": ["black_sentinel/death"],
    "checker_wraith.ambient": ["checker_wraith/ambient"],
    "checker_wraith.charge": ["checker_wraith/charge"],
    "checker_wraith.hurt": ["checker_wraith/hurt"],
    "checker_wraith.death": ["checker_wraith/death"],
    "trian_hunter.ambient": ["trian_hunter/ambient"],
    "trian_hunter.pounce": ["trian_hunter/pounce"],
    "trian_hunter.hurt": ["trian_hunter/hurt"],
    "trian_hunter.death": ["trian_hunter/death"],
    "trigon.ambient": ["trigon/ambient"],
    "trigon.dissolve": ["trigon/dissolve"],
    "checker_boar.ambient": ["checker_boar/ambient"],
    "checker_boar.hurt": ["checker_boar/hurt"],
    "checker_boar.death": ["checker_boar/death"],
    "ebony_hen.ambient": ["ebony_hen/ambient"],
    "ebony_hen.hurt": ["ebony_hen/hurt"],
    "ebony_hen.death": ["ebony_hen/death"],
    "ebony_hen.lay": ["ebony_hen/lay"],
    "chess_citizen.ambient": ["chess_citizen/ambient"],
    "chess_citizen.trade": ["chess_citizen/trade"],
    "chess_citizen.no": ["chess_citizen/no"],
    "chess_citizen.hurt": ["chess_citizen/hurt"],
    "rook_guard.ambient": ["rook_guard/ambient"],
    "rook_guard.swing": ["rook_guard/swing"],
    "city.bell": ["city/bell"],
    "white_piece.tame": ["white_piece/tame"],
    "white_piece.tame_fail": ["white_piece/tame_fail"],
    "white_piece.ambient": ["white_piece/ambient"],
    "army.command": ["army/command"],
    "army.horn": ["army/horn"],
    "chest.castle_open": ["chest/castle_open"],
    "piece.eat": ["piece/eat"],
    "army.deliver": ["army/deliver"],
    "army.craft": ["army/craft"],
    "army.build": ["army/build"],
    "territory.capture": ["territory/capture"],
    "mine_flag.place": ["mine_flag/place"],
    "base.claim": ["base/claim"],
    "music.trian": [("music/trian", {"stream": True})],
}


def write_sounds_json():
    data = {}
    for event, files in SOUND_EVENTS.items():
        entries = []
        for f in files:
            if isinstance(f, tuple):
                name, props = f
                e = {"name": f"thechesspeadoor:{name}"}
                e.update(props)
                entries.append(e)
            else:
                entries.append(f"thechesspeadoor:{f}")
        data[event] = {"subtitle": f"subtitles.thechesspeadoor.{event}", "sounds": entries}
    path = os.path.join(ASSETS, "sounds.json")
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")
    print(f"  sounds.json ({len(data)} events)")


def main():
    only = set(sys.argv[1:])

    def want(key):
        return not only or key in only

    print("Generating TheChessPeaDoor sounds ...")
    if want("monster"):
        for v in (1, 2, 3):
            write_ogg(f"monster/ambient{v}", monster_ambient(v))
        for v in (1, 2):
            write_ogg(f"monster/hurt{v}", monster_hurt(v))
        write_ogg("monster/death", monster_death())
        write_ogg("monster/scream", monster_scream(), peak=0.95)
        write_ogg("monster/count", monster_count())
        write_ogg("monster/check", monster_check())
        write_ogg("monster/emerge", monster_emerge())
        write_ogg("monster/flee", monster_flee())
        write_ogg("monster/sting", monster_sting())
    if want("chess"):
        write_ogg("chess/move1", chess_move(1), peak=0.7)
        write_ogg("chess/move2", chess_move(2), peak=0.7)
        write_ogg("chess/capture", chess_capture(), peak=0.75)
        write_ogg("chess/check", chess_check(), peak=0.75)
    if want("piece"):
        for v in (1, 2, 3):
            write_ogg(f"piece/step{v}", piece_step(v), peak=0.6)
        for v in (1, 2):
            write_ogg(f"piece/hit{v}", piece_hit(v))
        write_ogg("piece/break", piece_break())
        write_ogg("piece/windup", piece_windup())
        write_ogg("piece/dash", piece_dash())
        write_ogg("piece/leap", piece_leap())
        write_ogg("piece/charge", piece_charge())
        write_ogg("piece/promote", piece_promote(), peak=0.7)
    if want("v2"):
        for name, fn, pk in [("knight/whimper", knight_whimper, 0.8), ("knight/happy", knight_happy, 0.8),
                             ("knight/eat", knight_eat, 0.7), ("knight/bump", knight_bump, 0.85),
                             ("knight/startle", knight_startle, 0.85), ("generator/hum", generator_hum, 0.6),
                             ("generator/shutdown", generator_shutdown, 0.9), ("keypad/beep", keypad_beep, 0.5),
                             ("keypad/error", keypad_error, 0.6), ("keypad/success", keypad_success, 0.7),
                             ("lab/alarm", lab_alarm, 0.8), ("monster/petrify", monster_petrify, 0.92),
                             ("monster/climb", monster_climb, 0.85), ("monster/grab", monster_grab, 0.9),
                             ("monster/fall", monster_fall, 0.92), ("monster/traitor", monster_traitor, 0.9),
                             ("queen/shadow_summon", queen_shadow_summon, 0.9), ("chess/grade_good", chess_grade_good, 0.7),
                             ("chess/grade_bad", chess_grade_bad, 0.7), ("chess/grade_secret", chess_grade_secret, 0.8)]:
            write_ogg(name, fn(), peak=pk)
    if want("v3"):
        for name, fn, pk in [("grade/sacraficestherook", rook_sacrifice_shout, 0.95), ("grade/checkwave", grade_checkwave, 0.7),
                             ("grade/pop", grade_pop, 0.6), ("infection/ambient", infection_ambient, 0.6),
                             ("infection/spread", infection_spread, 0.7), ("infection/hurt", infection_hurt, 0.85),
                             ("crystal/hum", crystal_hum, 0.6), ("cannon/fire", cannon_fire, 0.95),
                             ("cannon/impact", cannon_impact, 0.85), ("glue/place", glue_place, 0.7),
                             ("miner/dig", miner_dig, 0.7), ("knight_miner/bonk", knight_miner_bonk, 0.85),
                             ("bishop_miner/alert", bishop_miner_alert, 0.8), ("bishop_miner/crash", bishop_miner_crash, 0.9),
                             ("rook_miner/ambient", rook_miner_ambient, 0.7), ("bird/screech", bird_screech, 0.85),
                             ("bird/flap", bird_flap, 0.7), ("spider/skitter", spider_skitter, 0.6),
                             ("spider/drop", spider_drop, 0.8), ("spider/hiss", spider_hiss, 0.6)]:
            write_ogg(name, fn(), peak=pk)
    if want("v4"):
        for name, fn, pk in [("pawn_miner/dig", pawn_miner_dig, 0.7), ("pawn_miner/ambient", pawn_miner_ambient, 0.6),
                             ("chess_portal/ambient", portal_ambient, 0.5), ("chess_portal/open", portal_open, 0.85),
                             ("chess_portal/travel", portal_travel, 0.8), ("golden_rook/ambient", golden_rook_ambient, 0.6),
                             ("golden_rook/accept", golden_rook_accept, 0.7), ("golden_rook/barter", golden_rook_barter, 0.75),
                             ("golden_rook/refuse", golden_rook_refuse, 0.6)]:
            write_ogg(name, fn(), peak=pk)
        write_ogg("music/chess_realm", music_chess_realm(), quality=4, peak=0.8)
    if want("v5"):
        for name, fn, pk in [("boss/emerge", boss_emerge, 0.95), ("boss/roar", boss_roar, 0.95), ("boss/slam", boss_slam, 0.95),
                             ("boss/sweep", boss_sweep, 0.85), ("boss/hurt", boss_hurt, 0.85), ("boss/death", boss_death, 0.95),
                             ("extreme/sting", extreme_sting, 0.9), ("knife/scrape", knife_scrape, 0.7)]:
            write_ogg(name, fn(), peak=pk)
        write_ogg("music/boss", music_boss(), quality=4, peak=0.85)
    if want("v6"):
        write_ogg("trian/begin", trian_begin(), peak=0.8)
        write_ogg("music/trian", music_trian(), quality=4, peak=0.75)
    if want("v7"):
        for name, fn in [("black_sentinel/ambient", sentinel_ambient), ("black_sentinel/bash", sentinel_bash), ("black_sentinel/hurt", sentinel_hurt), ("black_sentinel/death", sentinel_death), ("checker_wraith/ambient", wraith_ambient), ("checker_wraith/charge", wraith_charge), ("checker_wraith/hurt", wraith_hurt), ("checker_wraith/death", wraith_death), ("trian_hunter/ambient", hunter_ambient), ("trian_hunter/pounce", hunter_pounce), ("trian_hunter/hurt", hunter_hurt), ("trian_hunter/death", hunter_death), ("trigon/ambient", trigon_ambient), ("trigon/dissolve", trigon_dissolve), ("checker_boar/ambient", boar_ambient), ("checker_boar/hurt", boar_hurt), ("checker_boar/death", boar_death), ("ebony_hen/ambient", hen_ambient), ("ebony_hen/hurt", hen_hurt), ("ebony_hen/death", hen_death), ("ebony_hen/lay", hen_lay), ("chess_citizen/ambient", citizen_ambient), ("chess_citizen/trade", citizen_trade), ("chess_citizen/no", citizen_no), ("chess_citizen/hurt", citizen_hurt), ("rook_guard/ambient", guard_ambient), ("rook_guard/swing", guard_swing), ("city/bell", city_bell), ("white_piece/tame", white_tame), ("white_piece/tame_fail", white_tame_fail), ("white_piece/ambient", white_ambient), ("army/command", army_command), ("army/horn", army_horn), ("chest/castle_open", castle_chest)]:
            write_ogg(name, fn(), peak=0.8)
    if want("v8"):
        for name, fn in [("piece/eat", piece_eat), ("army/deliver", army_deliver), ("army/craft", army_craft), ("army/build", army_build), ("territory/capture", territory_capture), ("mine_flag/place", flag_place), ("base/claim", base_claim)]:
            write_ogg(name, fn(), peak=0.8)
    if want("music"):
        write_ogg("music/kocmoc", music_placeholder(), quality=4, peak=0.9)
    write_sounds_json()
    print("Done.")


if __name__ == "__main__":
    main()
