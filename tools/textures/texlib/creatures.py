"""v3 creature textures: Diamond Bird, Chess Spider, Cannon shot (layouts read from the generated Java models).

diamond_bird (128x64): faceted diamond body (same facet shader as the miners but colder and deeper: ice-blue
  planes, violet internal reflections), wing plates with layered feather rows and crystal primaries with lit
  edges, a black-diamond hooked beak and legs with pale talon tips; eyes on the skull sides (emissive magenta)
  + sparkle frames 0..2.
chess_spider (128x64): black lacquered rook body (turned-wood shading around its lying axis, brass band at the
  foot), ivory bishop legs (base band, stem, brass collar, mitre with the diagonal slit, knob), two glossy
  bead eyes with a white glint (+ a faint red emissive glint for the dark).
cannon_shot (32x32 each): white-hot core with soft rays; a soft round gold halo.
"""
import math

from PIL import Image

from . import rig
from .miners import LIGHT, _bevel, _dot, _facet, _norm
from .pixel import clamp, hash3, hexc, mix, pick, ramp

ICE = ramp("#050d1c", "#0a1c33", "#10304f", "#18496e", "#25688f", "#3a8db0", "#5fb6d0", "#94dcec", "#d2f6ff",
           "#ffffff")
BLACK_DIAMOND = ramp("#05040a", "#0d0b18", "#18152a", "#262240", "#3a3560", "#5a5490", "#9690c8")
EBONY = ramp("#040306", "#08070b", "#0e0c12", "#15121a", "#1d1924", "#27212f", "#332b3d", "#43394f", "#584c66",
             "#73668a")
IVORY = ramp("#4f483c", "#7d7461", "#a99f88", "#cdc3aa", "#e6dec8", "#f8f3e6")
BRASS = ramp("#2e200c", "#56401a", "#86652a", "#b48b3e", "#d8b25e", "#f2d68e")


# =============================================================================== diamond bird

def _ice(t, wp, wn, extra=0.0, cell=4.5, seed=601):
    fid, gap = _facet(wp, seed, cell=cell)
    tilt = (hash3(fid, 1, 0, seed + 1) - 0.5, hash3(fid, 2, 0, seed + 2) - 0.5, hash3(fid, 3, 0, seed + 3) - 0.5)
    n = _norm((wn[0] + tilt[0] * 1.5, wn[1] + tilt[1] * 1.5, wn[2] + tilt[2] * 1.5))
    d = max(0.0, _dot(n, LIGHT))
    v = 0.3 + 0.68 * d ** 1.2 + _bevel(t) + extra
    col = pick(ICE, v, t.tx, t.ty, 0.0)
    if hash3(fid, 5, 0, seed + 5) < 0.22:
        col = mix(col, hexc("#9a5cff"), 0.25)          # violet fire inside
    if gap < 0.15:
        col = mix(col, ICE[8], 0.5 if d > 0.25 else 0.25)
    return col, d


def _bird_paint(t, wp, wn):
    n = t.cube.name
    hi = 0.0
    eye = None
    if n in ("beak", "beak_hook", "r_talon_in", "r_talon_out", "l_talon_in", "l_talon_out", "r_talon_back",
             "l_talon_back"):
        d = max(0.0, _dot(wn, LIGHT))
        col = pick(BLACK_DIAMOND, 0.3 + 0.6 * d + _bevel(t), t.tx, t.ty, 0)
        if "talon" in n:
            col = mix(col, hexc("#e8f4ff"), 0.55)
        if n == "beak" and t.face in ("left", "right") and t.j == 1:
            col = BLACK_DIAMOND[0]                       # the beak's cutting edge
        return col, eye, hi
    if n.endswith(("thigh", "shank", "toe_in", "toe_out", "toe_back")):
        d = max(0.0, _dot(wn, LIGHT))
        col = pick(BLACK_DIAMOND, 0.35 + 0.55 * d + _bevel(t) + (0.1 if t.j % 2 == 0 and "shank" in n else 0), t.tx, t.ty, 0)
        return col, eye, hi
    if "wing" in n or "covert" in n or "primary" in n or "bone" in n or n.startswith("tail"):
        col, hi = _ice(t, wp, wn, 0.05, cell=3.5, seed=611)
        # feather rows: darker grooves across the wing every 2 px (top and bottom faces)
        if t.face in ("top", "bottom") and ("wing_" in n or "covert" in n or "tail" in n):
            groove = (t.j if "tail" not in n else t.i) % 3 == 0
            if groove:
                col = mix(col, ICE[2], 0.45)
            if t.face == "bottom":
                col = mix(col, ICE[1], 0.35)
        if "primary" in n or "bone" in n:
            col = mix(col, ICE[8], 0.25)
            if t.face == "top" and (t.i == 0 or t.i == t.fw - 1):
                col = ICE[9]
        return col, eye, hi
    if n.startswith("crest"):
        col, hi = _ice(t, wp, wn, 0.2)
        return mix(col, hexc("#e0d0ff"), 0.3), eye, hi
    col, hi = _ice(t, wp, wn)
    if n == "skull" and t.face in ("left", "right"):
        front = t.fw - 1 if t.face == "right" else 0
        step = -1 if t.face == "right" else 1
        if t.i in (front + step, front + 2 * step) and t.j == 1:
            col = hexc("#12010a")
            eye = (255, 60, 170, 255) if t.i == front + step else (200, 30, 140, 220)
        elif t.i in (front + step, front + 2 * step) and t.j == 0:
            col = BLACK_DIAMOND[1]                       # a hard brow over the eye
    if n == "brow":
        col = mix(col, BLACK_DIAMOND[2], 0.5)
    if n == "keel" and t.face == "bottom":
        col = mix(col, ICE[1], 0.4)
    return col, eye, hi


def diamond_bird():
    r = rig.parse("DiamondBirdModel")
    W, H = r.tex_w, r.tex_h
    body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sparkles = [Image.new("RGBA", (W, H), (0, 0, 0, 0)) for _ in range(3)]
    for t, wp, wn in r.texels():
        col, eye, hi = _bird_paint(t, wp, wn)
        n = t.cube.name
        if ("wing_inner" in n or "wing_outer" in n) and t.face in ("top", "bottom"):
            col = col[:3] + (205,)
        elif "primary" in n or n.startswith("tail_") and n != "tail_base":
            col = col[:3] + (185,)
        body.putpixel((t.tx, t.ty), col)
        if eye:
            eyes.putpixel((t.tx, t.ty), eye)
        for f in range(3):
            h = hash3(t.tx, t.ty, f, 651)
            if (hi > 0.8 and h > 0.75) or h > 0.993:
                sparkles[f].putpixel((t.tx, t.ty), (255, 255, 255, 235))
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = t.tx + dx, t.ty + dy
                    if 0 <= xx < W and 0 <= yy < H and sparkles[f].getpixel((xx, yy))[3] == 0:
                        sparkles[f].putpixel((xx, yy), (170, 220, 255, 90))
    base = "textures/entity/diamond_bird/diamond_bird"
    out = {base + ".png": body, base + "_eyes.png": eyes}
    for f in range(3):
        out[f"{base}_sparkle_{f}.png"] = sparkles[f]
    return out


# =============================================================================== chess spider

def _lacquer(t, wp, wn, extra=0.0):
    # turned shading around the rook's lying axis (z): angle of the surface normal around z
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.3 + 0.45 * d + _bevel(t) + extra
    if abs(wn[2]) < 0.5:
        ang = math.atan2(wp[1] + 5.0, wp[0])
        spec = math.cos(ang + 2.2)
        if spec > 0.93:
            v += 0.35                                    # the lacquer's hard highlight line
    v += (hash3(t.tx, t.ty, 2, 661) - 0.5) * 0.06
    col = pick(EBONY, v, t.tx, t.ty, 0.2)
    if hash3(int(wp[0] * 2), int(wp[1] * 2), int(wp[2] * 2), 662) > 0.97:
        col = mix(col, hexc("#5c4a3a"), 0.6)             # chipped lacquer
    return col


def _ivory(t, wn, extra=0.0):
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.35 + 0.55 * d + _bevel(t) + extra
    return pick(IVORY, v, t.tx, t.ty, 0.0)


def _spider_paint(t, wp, wn):
    n = t.cube.name
    eye = None
    if n in ("eye_r", "eye_l"):
        if t.face == "front":
            col = hexc("#0b0610")
            if (t.i, t.j) == (0, 0):
                col = hexc("#ffffff")                    # the cute glint
                eye = (255, 255, 255, 200)
            elif (t.i, t.j) == (1, 1):
                col = hexc("#3a1838")
                eye = (255, 60, 70, 150)
            else:
                eye = (180, 30, 50, 90)
        else:
            col = hexc("#1a1020")
        return col, eye
    if n.startswith("merlon") or n in ("tower", "flare"):
        col = _lacquer(t, wp, wn, 0.05 if n.startswith("merlon") else 0.0)
        if n == "flare" and t.face == "front":
            col = _lacquer(t, wp, wn, -0.12)             # the face is set back a little in shadow
        if n == "tower" and t.is_side and t.face in ("left", "right", "top", "bottom"):
            pass
        return col, eye
    if n == "base_ring":
        return pick(BRASS, 0.45 + 0.4 * max(0.0, _dot(wn, LIGHT)) + _bevel(t), t.tx, t.ty, 0), eye
    if n == "base":
        if t.face == "back":
            # the rook's felt foot, now its abdomen tip: green baize with a brass rim
            i0, i1, j0, j1 = t.edge()
            if min(i0, i1, j0, j1) == 0:
                return pick(BRASS, 0.5, t.tx, t.ty, 0), eye
            return pick(ramp("#0b1f12", "#123020", "#1a4029", "#235232"), 0.5 + (hash3(t.i, t.j, 1, 663) - 0.5) * 0.5,
                        t.tx, t.ty, 0.3), eye
        return _lacquer(t, wp, wn, 0.03), eye
    # legs: ivory bishops
    part = n.split("_")[-1]
    if part == "collar":
        return pick(BRASS, 0.45 + 0.4 * max(0.0, _dot(wn, LIGHT)) + _bevel(t), t.tx, t.ty, 0), eye
    if part == "base":
        col = _ivory(t, wn, -0.05)
        if t.is_side and t.i == 0 and "_f_" in n:
            col = _ivory(t, wn, -0.3)                    # the base's groove at the hip
        return col, eye
    if part == "mitre":
        col = _ivory(t, wn, 0.05)
        if t.face in ("top", "front") and t.i == t.j:
            col = pick(IVORY, 0.1, t.tx, t.ty, 0)        # the bishop's diagonal slit
        return col, eye
    if part == "knob":
        return _ivory(t, wn, 0.15), eye
    return _ivory(t, wn, -0.08), eye                     # stem


def chess_spider():
    r = rig.parse("ChessSpiderModel")
    W, H = r.tex_w, r.tex_h
    body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for t, wp, wn in r.texels():
        col, eye = _spider_paint(t, wp, wn)
        body.putpixel((t.tx, t.ty), col)
        if eye:
            eyes.putpixel((t.tx, t.ty), eye)
    base = "textures/entity/chess_spider/chess_spider"
    return {base + ".png": body, base + "_eyes.png": eyes}


# =============================================================================== cannon shot

def cannon_shot():
    core = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    halo = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for y in range(32):
        for x in range(32):
            dx, dy = x + 0.5 - 16.0, y + 0.5 - 16.0
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            # core: white-hot disc, gold rim, 4 long + 4 short rays
            disc = clamp(1.0 - (r - 5.0) / 3.0)
            rays = (abs(math.cos(2 * ang)) ** 18) * clamp(1.0 - r / 15.5) + \
                   (abs(math.sin(2 * ang)) ** 30) * clamp(1.0 - r / 10.0) * 0.7
            v = clamp(max(disc, rays * 0.95))
            if v > 0.02:
                col = mix(hexc("#ffc94a"), hexc("#ffffff"), clamp(disc * 1.2 + rays * 0.3))
                core.putpixel((x, y), col[:3] + (int(255 * clamp(v * 1.2)),))
            # halo: soft gaussian glow
            g = math.exp(-(r / 8.5) ** 2)
            if g > 0.01:
                col = mix(hexc("#ffb020"), hexc("#fff6d8"), clamp(g * 1.3))
                halo.putpixel((x, y), col[:3] + (int(255 * clamp(g * 0.95)),))
    return {"textures/entity/cannon_shot/cannon_shot.png": core,
            "textures/entity/cannon_shot/cannon_shot_halo.png": halo}


def generate():
    out = {}
    out.update(diamond_bird())
    out.update(chess_spider())
    out.update(cannon_shot())
    return out
