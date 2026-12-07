"""v6 Trian sky emblem (ARCHITECTURE.md §41): the green "sun" of the Chess Realm's third time of day.

    textures/environment/trian.png       big green triangle with three smaller triangles at its corners (256x256)
    textures/environment/trian_halo.png  soft triangular glow drawn behind it (256x256)

Both are drawn by the sky renderer with vanilla's CELESTIAL pipeline, which blends ADDITIVELY
(src_alpha, one): what counts is rgb * alpha, black/transparent adds nothing. So the emblem is a
bright mint rim + emerald body with engraved inner lines, and everything is anti-aliased from signed
distance fields at 4x supersampling (no pixel-art: it is seen large and up close in the sky; the
.mcmeta turns on linear filtering and clamping).
"""
import math

import numpy as np
from PIL import Image

SIZE = 256
SS = 4  # supersampling for the emblem

# geometry in normalized units (image spans -1..1, y down); point-up equilateral triangles
BIG_R = 0.60     # circumradius of the big triangle
SMALL_R = 0.27   # circumradius of each corner triangle
OFFSET_Y = 0.22  # shift down so the whole emblem (big top corner triangle .. bottom ones) is centred


def _grid(n):
    c = (np.arange(n) + 0.5) / n * 2.0 - 1.0
    x, y = np.meshgrid(c, c)
    return x, y


def tri_sdf(x, y, cx, cy, r):
    """Signed distance to a point-up equilateral triangle (centroid cx,cy, circumradius r); <0 inside."""
    # three edge normals (outward): bottom edge (0,1), upper-right (cos30,-sin30), upper-left (-cos30,-sin30)
    inr = r * 0.5  # inradius
    px, py = x - cx, y - cy
    d1 = py - inr
    d2 = px * math.cos(math.radians(30)) - py * 0.5 - inr
    d3 = -px * math.cos(math.radians(30)) - py * 0.5 - inr
    return np.maximum(np.maximum(d1, d2), d3)


def vertices(cx, cy, r):
    """Top, bottom-right, bottom-left corners of a point-up triangle (y down)."""
    return [(cx, cy - r),
            (cx + r * math.cos(math.radians(30)), cy + r * 0.5),
            (cx - r * math.cos(math.radians(30)), cy + r * 0.5)]


def _smooth(e0, e1, v):
    t = np.clip((v - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def _layer(rgb, a):
    """Premultiplied (r,g,b,a) arrays for one layer."""
    a = np.clip(a, 0.0, 1.0)
    return [np.full_like(a, c / 255.0) * a for c in rgb] + [a]


def _over(dst, src):
    """Premultiplied 'over'."""
    inv = 1.0 - src[3]
    return [s + d * inv for s, d in zip(src, dst)]


def emblem(n=SIZE, ss=SS):
    m = n * ss
    x, y = _grid(m)
    px = 2.0 / m  # one supersample in normalized units
    cx, cy = 0.0, OFFSET_Y
    big = tri_sdf(x, y, cx, cy, BIG_R)
    corners = [tri_sdf(x, y, vx, vy, SMALL_R) for vx, vy in vertices(cx, cy, BIG_R)]
    small = np.minimum(np.minimum(corners[0], corners[1]), corners[2])
    union = np.minimum(big, small)
    aa = 1.5 * px * ss / 2  # ~0.75 output pixel of edge softness

    def inside(d, grow=0.0):
        return _smooth(aa, -aa, d - grow)

    out = [np.zeros_like(x) for _ in range(4)]
    # 1) outer glow hugging the shape (the big soft halo is a separate texture)
    glow = np.exp(-np.maximum(union, 0.0) / 0.035) * (union > -aa)
    out = _over(out, _layer((40, 255, 120), glow * 0.55))
    # 2) big triangle body: deep emerald at the centre rising to brighter green towards the rim
    inr = BIG_R * 0.5
    depth = np.clip(-big / inr, 0.0, 1.0)  # 0 at edge, 1 at centroid
    body_a = inside(big) * (0.62 + 0.18 * depth)
    body_r = 18 + 30 * (1 - depth)
    body_g = 150 + 70 * (1 - depth) + 35 * depth ** 6  # faint bright heart
    body_b = 70 + 40 * (1 - depth)
    out = _over(out, [body_r / 255 * body_a, body_g / 255 * body_a, body_b / 255 * body_a, body_a])
    # 3) engraved concentric triangles inside the big one (thin mint lines at 1/3 and 2/3 depth)
    for k, frac in enumerate((0.36, 0.70)):
        line = _smooth(0.010, 0.0, np.abs(big + inr * frac)) * inside(big)
        out = _over(out, _layer((150, 255, 190), line * (0.55 - 0.15 * k)))
    # 4) a tiny bright triangle at the heart
    heart = tri_sdf(x, y, cx, cy, BIG_R * 0.12)
    out = _over(out, _layer((210, 255, 225), inside(heart) * 0.9))
    # 5a) big triangle rim (under the corner triangles)
    rim_w = 0.016
    out = _over(out, _layer((205, 255, 215), _smooth(rim_w, rim_w * 0.35, np.abs(big)) * 0.95))
    # 5) the three corner triangles: brighter, almost solid mint-green, with their own inner line
    s_inr = SMALL_R * 0.5
    s_depth = np.clip(-small / s_inr, 0.0, 1.0)
    s_a = inside(small) * (0.82 + 0.1 * s_depth)
    out = _over(out, [(60 + 40 * (1 - s_depth)) / 255 * s_a, (215 + 40 * s_depth) / 255 * s_a,
                      (110 + 30 * (1 - s_depth)) / 255 * s_a, s_a])
    line = _smooth(0.009, 0.0, np.abs(small + s_inr * 0.45)) * inside(small)
    out = _over(out, _layer((235, 255, 240), line * 0.7))
    # 6) corner triangle rims
    out = _over(out, _layer((215, 255, 225), _smooth(rim_w, rim_w * 0.35, np.abs(small))))
    rgba = np.stack(out, axis=-1)
    # un-premultiply, downsample
    rgba = rgba.reshape(n, ss, n, ss, 4).mean(axis=(1, 3))
    a = rgba[..., 3:4]
    rgb = np.where(a > 1e-4, rgba[..., :3] / np.maximum(a, 1e-4), 0.0)
    arr = np.concatenate([rgb, a], axis=-1)
    return Image.fromarray(np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8), "RGBA")


def halo(n=SIZE):
    """Soft glow: a round gaussian blended with a rounded-triangle falloff of the emblem's outline, so the
    halo reads as 'triangle-shaped light' without hard edges; fades to exactly 0 at the border."""
    x, y = _grid(n)
    r = np.sqrt(x * x + y * y)
    # the halo is drawn ~2.4x the emblem size; in halo space the emblem occupies |r| < ~0.4
    cy = OFFSET_Y * 0.42
    big = tri_sdf(x, y, 0.0, cy, BIG_R * 0.42)
    corners = [tri_sdf(x, y, vx, vy, SMALL_R * 0.42) for vx, vy in vertices(0.0, cy, BIG_R * 0.42)]
    shape = np.minimum.reduce([big] + corners)
    tri_glow = np.exp(-np.maximum(shape, 0.0) / 0.11) * 0.8 + 0.2 * np.exp(-np.maximum(shape, 0.0) / 0.3)
    round_glow = np.exp(-(r / 0.45) ** 2)
    v = 0.5 * tri_glow + 0.5 * round_glow
    # faint corona rays (3 long ones through the corners, 3 short between), absent near the centre
    ang = np.arctan2(y, x)
    rays = (0.5 + 0.5 * np.cos(ang * 3 + math.pi / 2)) ** 6 * 0.7 + (0.5 + 0.5 * np.cos(ang * 6 + math.pi / 2)) ** 8 * 0.3
    v *= 1.0 + 0.35 * rays * _smooth(0.15, 0.4, r) * _smooth(0.95, 0.5, r)
    v *= _smooth(1.0, 0.8, r)  # reach 0 before the square's edge
    a = np.clip(v, 0, 1) * 0.6
    rgb = np.stack([60 + 90 * v ** 2, 230 + 25 * v, 120 + 60 * v ** 2], axis=-1) / 255.0
    arr = np.concatenate([np.clip(rgb, 0, 1), a[..., None]], axis=-1)
    return Image.fromarray(np.clip(arr * 255 + 0.5, 0, 255).astype(np.uint8), "RGBA")


def generate_textures():
    return {
        "textures/environment/trian.png": emblem(),
        "textures/environment/trian_halo.png": halo(),
    }


def generate_json():
    meta = {"texture": {"blur": True, "clamp": True}}
    return {
        "textures/environment/trian.png.mcmeta": meta,
        "textures/environment/trian_halo.png.mcmeta": meta,
    }
