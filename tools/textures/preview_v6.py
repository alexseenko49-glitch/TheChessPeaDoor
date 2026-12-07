#!/usr/bin/env python3
"""Review renders of the v6 Trian assets (ARCHITECTURE.md §41) to build/texture-previews/:

    v6_trian_emblem.png  trian.png and trian_halo.png on the Trian sky colour, 2x, alone and combined
    v6_trian_sky.png     sky mock-ups at Trian start / middle / end (blend, arc, colours as in TrianSky.java)

    python3 tools/textures/preview_v6.py
Reads the PNGs written by generate_all.py. Both are composited ADDITIVELY, as the CELESTIAL pipeline does.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

from texlib.javamodel import REPO  # noqa: E402

ENV = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures", "environment")
OUT = os.path.join(REPO, "build", "texture-previews")

# keep in sync with client/render/sky/TrianSky.java
TRIAN_SKY = (0x15, 0x57, 0x3A)    # deep emerald (zenith / sky disc)
TRIAN_FOG = (0x86, 0xD3, 0xA6)    # pale mint (horizon / fog)
NIGHT_SKY, NIGHT_FOG = (0x0B, 0x08, 0x14), (0x0A, 0x08, 0x10)
DAY_SKY, DAY_FOG = (0x4A, 0x35, 0x70), (0x3B, 0x2D, 0x52)  # the realm's dimension_type colours


def load(name):
    return np.asarray(Image.open(os.path.join(ENV, name)).convert("RGBA"), dtype=np.float32) / 255.0


def add(canvas, tex, cx, cy, size, alpha=1.0):
    """Additive blend (src_alpha, one) of tex scaled to size x size centred at cx, cy."""
    img = Image.fromarray((tex * 255).astype(np.uint8), "RGBA").resize((size, size), Image.BILINEAR)
    t = np.asarray(img, dtype=np.float32) / 255.0
    x0, y0 = int(cx - size / 2), int(cy - size / 2)
    h, w = canvas.shape[:2]
    sx0, sy0 = max(0, -x0), max(0, -y0)
    ex, ey = min(size, w - x0), min(size, h - y0)
    if ex <= sx0 or ey <= sy0:
        return
    sub = t[sy0:ey, sx0:ex]
    canvas[y0 + sy0:y0 + ey, x0 + sx0:x0 + ex, :3] += sub[..., :3] * sub[..., 3:4] * alpha


def lerp(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def sky(w, h, horizon, zen, fog):
    c = np.zeros((h, w, 3), np.float32)
    for y in range(h):
        t = min(1.0, max(0.0, y / horizon)) ** 2.2  # fog takes over close to the horizon
        c[y] = np.array(lerp(zen, fog, t)) / 255.0
    return c


def ground(c, horizon):
    h, w = c.shape[:2]
    for y in range(horizon, h):
        for x in range(w):
            sq = ((x // 22) + (y // 10)) % 2
            v = 0.06 + 0.05 * sq
            c[y, x] = c[y, x] * 0.25 + np.array([v * 0.8, v * 1.1, v * 0.9])
    return c


def panel(label, progress, blend, other_sky, other_fog, emblem, halo, w=420, h=300):
    horizon = int(h * 0.78)
    zen = lerp(other_sky, TRIAN_SKY, blend)
    fog = lerp(other_fog, TRIAN_FOG, blend)
    c = sky(w, h, horizon, zen, fog)
    # green horizon haze (the sunrise fan, tinted)
    for y in range(horizon):
        k = math.exp(-(horizon - y) / 40.0) * 0.30 * blend
        c[y] += np.array([0.25, 0.9, 0.5]) * k
    # shimmering green stars
    rnd = random.Random(7)
    for _ in range(160):
        x, y = rnd.randrange(w), rnd.randrange(horizon - 10)
        s = (0.25 + 0.35 * rnd.random()) * blend * (1 - y / horizon) ** 0.5
        c[y, x] += np.array([0.45, 1.0, 0.6]) * s
    # triangle along its arc (east -> zenith -> west), slightly tilted so it never crosses the exact zenith
    ang = math.radians(-95 + 190 * progress)
    x = w * 0.5 + math.sin(ang) * w * 0.42
    y = horizon - math.cos(ang) * horizon * 0.8 + 10
    a = blend
    add(c, halo, x, y, 230, a)
    add(c, emblem, x, y, 96, a)
    c = ground(c, horizon)
    img = Image.fromarray((np.clip(c, 0, 1) * 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img)
    d.text((8, 6), f"{label}: progress {progress:.2f}, blend {blend:.2f}", fill=(230, 255, 235))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    emblem, halo = load("trian.png"), load("trian_halo.png")
    # emblem sheet
    bg = np.array(TRIAN_SKY, np.float32) / 255.0
    tiles = []
    for parts in ((emblem,), (halo,), (halo, emblem)):
        c = np.zeros((512, 512, 3), np.float32) + bg
        for i, p in enumerate(parts):
            add(c, p, 256, 256, 512 if (p is halo) else (512 if len(parts) == 1 else 220))
        tiles.append(Image.fromarray((np.clip(c, 0, 1) * 255).astype(np.uint8), "RGB"))
    sheet = Image.new("RGB", (512 * 3 + 16, 512), (20, 20, 20))
    for i, t in enumerate(tiles):
        sheet.paste(t, (i * (512 + 8), 0))
    sheet.save(os.path.join(OUT, "v6_trian_emblem.png"))
    # sky mock-ups
    rows = [
        panel("Trian start (end of night)", 0.06, 0.55, NIGHT_SKY, NIGHT_FOG, emblem, halo),
        panel("Trian start", 0.15, 1.0, NIGHT_SKY, NIGHT_FOG, emblem, halo),
        panel("Trian middle", 0.5, 1.0, NIGHT_SKY, NIGHT_FOG, emblem, halo),
        panel("Trian end", 0.85, 1.0, DAY_SKY, DAY_FOG, emblem, halo),
        panel("Trian end (into day)", 0.95, 0.45, DAY_SKY, DAY_FOG, emblem, halo),
        panel("Day (no Trian)", 0.5, 0.0, DAY_SKY, DAY_FOG, emblem, halo),
    ]
    W, H = rows[0].size
    out = Image.new("RGB", (W * 3 + 16, H * 2 + 8), (15, 15, 15))
    for i, r in enumerate(rows):
        out.paste(r, ((i % 3) * (W + 8), (i // 3) * (H + 8)))
    out.save(os.path.join(OUT, "v6_trian_sky.png"))
    print("wrote", os.path.relpath(OUT, REPO), "v6_trian_emblem.png v6_trian_sky.png")


if __name__ == "__main__":
    main()
