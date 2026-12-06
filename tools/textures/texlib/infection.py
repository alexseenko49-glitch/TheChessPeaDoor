"""v3 Chess Infection visuals (ARCHITECTURE §24/§25): blocks, block models/blockstates, particles, HUD overlay.

Blocks (all 16x16, seamlessly tiling):
  infected_ground   top: a cracked black/ivory chessboard crust over violet-black soil; side: the crust's edge
                    over infected soil; bottom: soil. A separate full-bright vein overlay (animated pulse) is a
                    second model element with light_emission 15 -> block must be in the CUTOUT layer.
  infected_stone    dark stone with a broken checker inlay and cracks + the same emissive vein overlay.
  chess_crystal     translucent violet/ivory crystal: a faceted shell around a brighter inner shard (TRANSLUCENT).
  chess_crystal_core
                    a crystal cage around a pulsing ivory/violet core (animated, fully emissive). One "" variant
                    (matches every state, so any active/hits property the gameplay side adds is fine).
  chess_glue        honey-like: translucent amber-white shell around a milky core with trapped bubbles.
Particles: infection_spore_0..3 (violet / ivory flecks), cannon_light_0..3 (white-gold glow star, shrinking).
HUD: gui/overlay/infection.png (256x256): violet/black creeping vignette with vein tendrils.
"""
import math

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp, smoothstep

NS = "thechesspeadoor"

IVORY = ramp("#5a5246", "#7d7462", "#a1977f", "#bfb59c", "#d6ccb3", "#e8e0ca")
EBONY = ramp("#07060a", "#0e0c12", "#16131b", "#1f1b26", "#2a2433", "#383042")
SOIL = ramp("#0a0610", "#130b1b", "#1c1126", "#271833", "#331f42", "#432a54")
STONE = ramp("#141218", "#1f1c24", "#2b2831", "#3a3640", "#4b4652", "#5e5866", "#76707e", "#928c99")
VEIN_DARK = hexc("#3a0f5c")
VEIN_GLOW = [hexc("#5a1a9a"), hexc("#8a2bd6"), hexc("#b86bff"), hexc("#e6c8ff")]
CRYSTAL = ramp("#1c0833", "#2e0f52", "#47197a", "#6a2aa8", "#9150d4", "#b98af0", "#ddc6ff", "#f6eeff")
GLUE = ramp("#7a4a10", "#a86c1e", "#d0953a", "#e8bb64", "#f4d796", "#fbecc8", "#fffaee")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


# =============================================================================== veins (tileable)

def _vein(x, y, seed, width=0.035, sx=1.0, sy=1.0):
    """0..1 vein strength: thin ridges of a tileable noise field."""
    n = pfbm(x, y, seed, base=2, octaves=2, sx=sx, sy=sy)
    r = abs(n - 0.5)
    return clamp(1.0 - r / width)


def _vein_field(seed, vertical=1, horizontal=1, branches=3, mask=None):
    """Organic 1-px veins that tile seamlessly: each main vein is a meander whose offset is a 16-periodic
    function of the position along it (so it re-enters on the opposite edge exactly where it left);
    short branches sprout from it and taper off. Returns {(x, y): strength 0..1}."""
    import random
    r = random.Random(seed)
    field = {}

    def plot(x, y, v):
        k = (int(math.floor(x)) % 16, int(math.floor(y)) % 16)
        field[k] = max(field.get(k, 0.0), v)

    trunk = []
    for axis, count in ((0, vertical), (1, horizontal)):
        for _ in range(count):
            c0 = r.uniform(0, 16)
            a1, a2, a3 = r.uniform(1.5, 3.2), r.uniform(0.6, 1.6), r.uniform(0.3, 0.9)
            p1, p2 = r.uniform(0, 6.3), r.uniform(0, 6.3)
            t = 0.0
            while t < 16.0:
                off = (c0 + a1 * math.sin(2 * math.pi * t / 16 + p1) + a2 * math.sin(4 * math.pi * t / 16 + p2)
                       + a3 * math.sin(6 * math.pi * t / 16 + p1 * 1.7))
                x, y = (off, t) if axis == 0 else (t, off)
                thick = 0.75 + 0.25 * math.sin(2 * math.pi * t / 16 * 2 + p2)
                plot(x, y, thick)
                trunk.append((x, y, axis))
                t += 0.08
    for _ in range(branches):
        x, y, axis = trunk[r.randrange(len(trunk))]
        ang = (0.0 if axis == 0 else math.pi / 2) + r.choice((-1, 1)) * r.uniform(0.6, 1.2) + (math.pi if r.random() < 0.5 else 0)
        length = r.uniform(3.0, 6.0)
        bend = r.uniform(-0.25, 0.25)
        d = 0.0
        while d < length:
            x += math.cos(ang) * 0.1
            y += math.sin(ang) * 0.1
            ang += bend * 0.1
            plot(x, y, 0.85 * (1.0 - d / length) + 0.15)
            d += 0.1
    if mask is not None:
        field = {k: v * mask(*k) for k, v in field.items()}
    return {(x, y): field.get((x, y), 0.0) for y in range(16) for x in range(16)}


def _vein_overlay(field, frames=8):
    """Animated emissive vein overlay strip: each frame the pulse travels along the veins."""
    strip = Image.new("RGBA", (16, 16 * frames), (0, 0, 0, 0))
    for f in range(frames):
        for (x, y), v in field.items():
            if v < 0.1:
                continue
            phase = (f / frames + pfbm(x, y, 913, base=2, octaves=1)) * 2 * math.pi
            pulse = 0.55 + 0.45 * (0.5 + 0.5 * math.sin(phase))
            k = (0.45 + 0.55 * v) * pulse
            idx = 0 if k < 0.45 else 1 if k < 0.65 else 2 if k < 0.85 else 3
            col = VEIN_GLOW[idx]
            a = int(255 * clamp(0.55 + 0.6 * k))
            strip.putpixel((x, y + 16 * f), col[:3] + (a,))
    return strip


def _anim(frametime=3, interpolate=True):
    return {"animation": {"frametime": frametime, "interpolate": interpolate}}


# =============================================================================== infected ground

def _crust(x, y, seed):
    """Colour of the cracked chessboard crust at (x, y) or None where it has broken away."""
    sq = ((x // 4) + (y // 4)) % 2
    crack = _vein(x, y, seed, 0.04)
    chip = pfbm(x, y, seed + 7, base=4, octaves=2)
    if chip > 0.78:
        return None                                    # crust broken away -> soil shows
    n = pfbm(x, y, seed + 3, base=8, octaves=2)
    lx, ly = x % 4, y % 4
    bevel = 0.12 if (lx == 0 or ly == 0) else -0.1 if (lx == 3 or ly == 3) else 0.0
    if sq == 0:
        col = pick(IVORY, 0.62 + bevel + (n - 0.5) * 0.5 - (chip - 0.5) * 0.3, x, y, 0.3)
        col = mix(col, hexc("#5c4a6c"), clamp((chip - 0.55) * 3.0) * 0.6)    # rotting violet stain
    else:
        col = pick(EBONY, 0.5 + bevel + (n - 0.5) * 0.6, x, y, 0.3)
    if crack > 0.5:
        col = mix(col, hexc("#050308"), 0.85)
    elif crack > 0.2:
        col = mix(col, hexc("#050308"), 0.35)
    return col


def _soil(x, y, seed, v0=0.45):
    n = pfbm(x, y, seed, base=4, octaves=3)
    g = hash3(x, y, 3, seed)
    col = pick(SOIL, v0 + (n - 0.5) * 0.9, x, y, 0.4)
    if g > 0.93:
        col = pick(IVORY, 0.25, x, y, 0)               # ivory grit (chess dust)
    elif g < 0.05:
        col = SOIL[0]
    return col


def infected_ground_top():
    img = _new()
    veins = _vein_field(41, 1, 0, 3)
    for y in range(16):
        for x in range(16):
            col = _crust(x, y, 11) or _soil(x, y, 12, 0.35)
            if veins[(x, y)] > 0.1:
                col = mix(col, VEIN_DARK, 0.9)
            img.putpixel((x, y), col)
    return img, veins


def infected_ground_side():
    img = _new()

    def depth(x):     # how far the crust reaches down on this column (ragged)
        return 4 + (1 if hash3(x, 0, 0, 77) > 0.7 else 0) + (1 if pfbm(x, 0, 78, base=4, octaves=1) > 0.62 else 0)

    veins = _vein_field(43, 1, 0, 1)
    for y in range(16):
        for x in range(16):
            d = depth(x)
            if y < d - 1:
                # the edge of the top crust: alternating ivory/black 4px blocks
                sq = (x // 4) % 2
                pal = IVORY if sq == 0 else ramp("#120f17", "#1d1924", "#2a2433", "#3a3245", "#4c425a", "#62567a")
                lx = x % 4
                v = 0.62 + (0.2 if y == 0 else 0) - y * 0.05 + (0.08 if lx == 0 else -0.1 if lx == 3 else 0)
                col = pick(pal, v + (hash3(x, y, 5, 3) - 0.5) * 0.15, x, y, 0.2)
            elif y == d - 1:
                col = SOIL[0]
            else:
                col = _soil(x, y, 14, 0.5 - y * 0.012)
            if veins[(x, y)] > 0.1 and y >= d - 1:
                col = mix(col, VEIN_DARK, 0.9)
            img.putpixel((x, y), col)
    # veins only below the crust on the sides
    veins = {(x, y): (v if y >= depth(x) - 1 else 0.0) for (x, y), v in veins.items()}
    return img, veins


def infected_ground_bottom():
    img = _new()
    veins = _vein_field(45, 0, 1, 2)
    for y in range(16):
        for x in range(16):
            col = _soil(x, y, 16, 0.42)
            if veins[(x, y)] > 0.1:
                col = mix(col, VEIN_DARK, 0.9)
            img.putpixel((x, y), col)
    return img, veins


# =============================================================================== infected stone

def infected_stone():
    img = _new()
    veins = _vein_field(51, 0, 1, 2)
    for y in range(16):
        for x in range(16):
            n = pfbm(x, y, 52, base=4, octaves=3)
            sq = ((x // 8) + (y // 8)) % 2
            v = 0.5 + (n - 0.5) * 0.6 + (0.16 if sq == 0 else -0.14)
            lx, ly = x % 8, y % 8
            if lx == 0 or ly == 0:
                v -= 0.22                                  # inlay seams
            elif lx == 1 or ly == 1:
                v += 0.08
            crack = _vein(x, y, 53, 0.03)
            col = pick(STONE, v, x, y, 0.35)
            if sq == 0 and hash3(x, y, 1, 54) > 0.9:
                col = mix(col, IVORY[2], 0.35)             # ivory flecks in the light squares
            if crack > 0.5:
                col = STONE[0]
            if veins[(x, y)] > 0.1:
                col = mix(col, VEIN_DARK, 0.9)
            img.putpixel((x, y), col)
    return img, veins


# =============================================================================== crystal

def _facets(x, y, seed):
    """Faceted crystal: piecewise-linear shading from a few tileable cell centres."""
    best, second, cell = 9e9, 9e9, 0
    for i in range(7):
        cx = hash3(i, 1, 0, seed) * 16
        cy = hash3(i, 2, 0, seed) * 16
        for ox in (-16, 0, 16):
            for oy in (-16, 0, 16):
                d = math.hypot(x + 0.5 - cx - ox, y + 0.5 - cy - oy)
                if d < best:
                    best, second, cell = d, best, i
                elif d < second:
                    second = d
    return cell, second - best


def chess_crystal():
    img = _new()
    for y in range(16):
        for x in range(16):
            cell, edge = _facets(x, y, 61)
            base = 0.35 + hash3(cell, 3, 0, 62) * 0.35
            grad = ((x + y) / 30.0 - 0.5) * (0.4 if cell % 2 else -0.4)
            v = base + grad
            ivory = cell % 3 == 0
            col = pick(CRYSTAL, v, x, y, 0.2)
            if ivory:
                col = mix(col, hexc("#efe6d4"), 0.55)
            a = 150 + int(60 * v)
            if edge < 0.9:
                col = mix(CRYSTAL[6], col, 0.35)                       # lit facet ridges
                a = 225
            if x in (0, 15) or y in (0, 15):
                col = mix(col, CRYSTAL[1], 0.4)
                a = max(a, 210)
            img.putpixel((x, y), col[:3] + (min(255, a),))
    return img


def chess_crystal_inner():
    """The brighter shard inside the shell (seen through it)."""
    img = _new()
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d > 8.5:
                continue
            sq = ((x // 4) + (y // 4)) % 2
            v = 0.85 - d * 0.06 + (hash3(x, y, 2, 63) - 0.5) * 0.15
            col = pick(CRYSTAL, v, x, y, 0.2)
            if sq:
                col = mix(col, hexc("#fff8ea"), 0.45)
            img.putpixel((x, y), col[:3] + (200,))
    return img


def crystal_core(frames=16):
    strip = Image.new("RGBA", (16, 16 * frames), (0, 0, 0, 255))
    for f in range(frames):
        ph = f / frames * 2 * math.pi
        beat = 0.5 + 0.5 * math.sin(ph)
        beat2 = max(0.0, math.sin(ph * 2 - 0.6)) ** 3                   # double-thump
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                r = math.hypot(dx, dy)
                cell, edge = _facets(x, y, 71)
                # outer cage of dark crystal with lit ridges
                v = 0.18 + hash3(cell, 1, 0, 72) * 0.2
                col = pick(CRYSTAL, v, x, y, 0.2)
                if edge < 0.8:
                    col = mix(CRYSTAL[3], CRYSTAL[6], 0.3 + 0.5 * beat)
                # the core: a checkered heart that swells and glows
                rad = 4.2 + 1.3 * beat + 0.8 * beat2
                if r < rad:
                    k = 1.0 - r / rad
                    sq = ((x // 2) + (y // 2)) % 2
                    heart = mix(hexc("#a04cff"), hexc("#fff6e6"), clamp(k * 1.3 + 0.2 * beat2))
                    if sq and k < 0.75:
                        heart = mix(heart, hexc("#2a0a4a"), 0.55 * (1 - beat))
                    col = mix(col, heart, clamp(0.4 + k * 1.2))
                elif r < rad + 2.0:
                    col = mix(col, hexc("#c58cff"), (1 - (r - rad) / 2.0) * (0.35 + 0.4 * beat))
                # radiating light spokes along the diagonals (bishop lines)
                if abs(abs(dx) - abs(dy)) < 0.8 and r > rad:
                    col = mix(col, hexc("#d9b8ff"), 0.25 + 0.35 * beat * clamp(1 - (r - rad) / 6.0))
                if x in (0, 15) or y in (0, 15):
                    col = mix(col, hexc("#12051f"), 0.5)
                strip.putpixel((x, y + 16 * f), col[:3] + (255,))
    return strip


# =============================================================================== glue

def chess_glue_outer():
    img = _new()
    for y in range(16):
        for x in range(16):
            n = pfbm(x, y, 81, base=4, octaves=2)
            drip = pfbm(x, y, 82, base=4, octaves=2, sx=1.0, sy=0.25)
            v = 0.66 + (n - 0.5) * 0.35 + (drip - 0.5) * 0.45 - y * 0.01
            col = pick(GLUE, v, x, y, 0.25)
            col = mix(col, hexc("#fff8ec"), clamp((pfbm(x, y, 83, base=2, octaves=2) - 0.55) * 2.5) * 0.6)  # milky swirls
            a = 165 + int(40 * n)
            if x in (0, 15) or y in (0, 15):
                col = pick(GLUE, 0.35 + (0.3 if y == 0 or x == 0 else 0), x, y, 0)
                a = 235
            if (x, y) in ((2, 2), (3, 2), (2, 3), (12, 4), (5, 11)):
                col, a = hexc("#fffdf4"), 245                 # glossy glints
            img.putpixel((x, y), col[:3] + (a,))
    return img


def chess_glue_inner():
    img = _new()
    bubbles = [(4, 4, 1.6), (10, 3, 1.0), (11, 9, 2.1), (5, 11, 1.2), (8, 7, 0.8), (13, 13, 1.0), (2, 8, 0.7)]
    for y in range(16):
        for x in range(16):
            n = pfbm(x, y, 85, base=4, octaves=2)
            col = pick(GLUE, 0.68 + (n - 0.5) * 0.4, x, y, 0.25)
            col = mix(col, hexc("#fffaf0"), 0.35)
            a = 215
            for bx, by, br in bubbles:
                d = math.hypot(x + 0.5 - bx - 0.5, y + 0.5 - by - 0.5)
                if d < br + 0.5:
                    if d > br - 0.5:
                        col, a = GLUE[2], 230                 # bubble rim
                    else:
                        col, a = mix(GLUE[5], hexc("#ffffff"), 0.3), 120
                    if x + 0.5 < bx + 0.5 - br * 0.3 and y + 0.5 < by + 0.5 - br * 0.3:
                        col, a = hexc("#ffffff"), 250
            img.putpixel((x, y), col[:3] + (a,))
    return img


# =============================================================================== json

def _b(n):
    return f"{NS}:block/{n}"


ALL = ("down", "up", "north", "south", "west", "east")


def _faces(tex_for, cull=True, uv=None):
    out = {}
    for d in ALL:
        f = {"texture": tex_for(d)}
        if cull:
            f["cullface"] = d
        if uv:
            f["uv"] = uv
        out[d] = f
    return out


def _ground_model(top, side, bottom, veins_top, veins_side, veins_bottom):
    tex = {"particle": _b(top), "top": _b(top), "side": _b(side), "bottom": _b(bottom),
           "vtop": _b(veins_top), "vside": _b(veins_side), "vbottom": _b(veins_bottom)}

    def base(d):
        return "#top" if d == "up" else "#bottom" if d == "down" else "#side"

    def vein(d):
        return "#vtop" if d == "up" else "#vbottom" if d == "down" else "#vside"

    return {"parent": "minecraft:block/block", "textures": tex, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16], "faces": _faces(base)},
        {"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 15, "shade": False, "faces": _faces(vein)},
    ]}


def generate_textures():
    out, meta = {}, {}
    top, vt = infected_ground_top()
    side, vs = infected_ground_side()
    bottom, vb = infected_ground_bottom()
    stone, vst = infected_stone()
    out["textures/block/infected_ground_top.png"] = top
    out["textures/block/infected_ground_side.png"] = side
    out["textures/block/infected_ground_bottom.png"] = bottom
    out["textures/block/infected_stone.png"] = stone
    for name, field in (("infected_ground_top_veins", vt), ("infected_ground_side_veins", vs),
                        ("infected_ground_bottom_veins", vb), ("infected_stone_veins", vst)):
        out[f"textures/block/{name}.png"] = _vein_overlay(field)
        meta[f"textures/block/{name}.png.mcmeta"] = _anim(3)
    out["textures/block/chess_crystal.png"] = chess_crystal()
    out["textures/block/chess_crystal_inner.png"] = chess_crystal_inner()
    out["textures/block/chess_crystal_core.png"] = crystal_core()
    meta["textures/block/chess_crystal_core.png.mcmeta"] = _anim(2)
    out["textures/block/chess_glue.png"] = chess_glue_outer()
    out["textures/block/chess_glue_inner.png"] = chess_glue_inner()
    return out, meta


def generate_json():
    files = {}
    models = {
        "infected_ground": _ground_model("infected_ground_top", "infected_ground_side", "infected_ground_bottom",
                                         "infected_ground_top_veins", "infected_ground_side_veins",
                                         "infected_ground_bottom_veins"),
        "infected_stone": _ground_model("infected_stone", "infected_stone", "infected_stone",
                                        "infected_stone_veins", "infected_stone_veins", "infected_stone_veins"),
        "chess_crystal": {"parent": "minecraft:block/block",
                          "textures": {"particle": _b("chess_crystal"), "shell": _b("chess_crystal"),
                                       "inner": _b("chess_crystal_inner")},
                          "elements": [
                              {"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 7,
                               "faces": _faces(lambda d: "#shell")},
                              {"from": [3, 3, 3], "to": [13, 13, 13], "light_emission": 12, "shade": False,
                               "faces": _faces(lambda d: "#inner", cull=False, uv=[3, 3, 13, 13])},
                          ]},
        "chess_crystal_core": {"parent": "minecraft:block/block",
                               "textures": {"particle": _b("chess_crystal_core"), "all": _b("chess_crystal_core")},
                               "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 15,
                                             "shade": False, "faces": _faces(lambda d: "#all")}]},
        "chess_glue": {"parent": "minecraft:block/block",
                       "textures": {"particle": _b("chess_glue"), "outer": _b("chess_glue"),
                                    "inner": _b("chess_glue_inner")},
                       "elements": [
                           {"from": [0, 0, 0], "to": [16, 16, 16], "faces": _faces(lambda d: "#outer")},
                           {"from": [1, 1, 1], "to": [15, 15, 15],
                            "faces": _faces(lambda d: "#inner", cull=False, uv=[1, 1, 15, 15])},
                       ]},
    }
    for name, m in models.items():
        files[f"models/block/{name}.json"] = m
        # single "" variant: matches every state, whatever properties the gameplay side adds
        files[f"blockstates/{name}.json"] = {"variants": {"": {"model": _b(name)}}}
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model", "model": _b(name)}}
    return files


# =============================================================================== particles

SPORE_PAL = {"1": (60, 14, 96, 150), "2": (122, 40, 200, 220), "3": (190, 120, 255, 255), "4": (240, 222, 255, 255),
             "5": (214, 204, 182, 230), "6": (250, 246, 232, 255), "7": (120, 110, 96, 180)}
SPORES = [
    ["........", "...1....", "..1321..", ".13432..", "..2331..", "...21...", "........", "........"],
    ["........", "........", "...12...", "..1341..", "..1431..", "...21...", "........", "........"],
    ["........", "....7...", "...756..", "..7665..", "...57...", "........", "........", "........"],
    ["........", "........", "........", "...23...", "...32...", "........", "........", "........"],
]


def _glow_star(size, core, ray, alpha):
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y in range(8):
        for x in range(8):
            dx, dy = x - 3.5, y - 3.5
            r = math.hypot(dx, dy)
            g = clamp(1.0 - r / size) ** 1.5
            cross = clamp(1.0 - min(abs(dx), abs(dy)) / 0.9) * clamp(1.0 - r / (size * 1.7)) * ray
            v = clamp(g + cross)
            if v <= 0.02:
                continue
            col = mix(hexc("#ffcf5a"), hexc("#ffffff"), clamp(v * 1.3 - 0.2 + core))
            img.putpixel((x, y), col[:3] + (int(255 * clamp(v * 1.4) * alpha),))
    return img


def particle_textures():
    from .pixel import from_map
    out = {}
    for i, rows in enumerate(SPORES):
        out[f"textures/particle/infection_spore_{i}.png"] = from_map(rows, SPORE_PAL)
    for i, (size, ray, a) in enumerate(((4.2, 1.0, 1.0), (3.6, 0.8, 0.95), (2.8, 0.55, 0.85), (2.0, 0.3, 0.7))):
        out[f"textures/particle/cannon_light_{i}.png"] = _glow_star(size, 0.2 if i < 2 else 0.0, ray, a)
    return out


def particle_json():
    return {
        "particles/infection_spore.json": {"textures": [f"{NS}:infection_spore_{i}" for i in range(4)]},
        "particles/cannon_light.json": {"textures": [f"{NS}:cannon_light_{i}" for i in range(4)]},
    }


# =============================================================================== HUD overlay

def infection_overlay():
    """256x256 RGBA: black/violet rot creeping in from the edges with glowing vein tendrils reaching inward.

    Alpha encodes how early a pixel appears; the HUD scales the whole layer by the infection level and
    additionally draws it twice (a faint full layer + a stronger one) so the creep reads as spreading."""
    img = Image.new("RGBA", (256, 256))
    px = img.load()
    for y in range(256):
        for x in range(256):
            nx, ny = (x + 0.5) / 128.0 - 1.0, (y + 0.5) / 128.0 - 1.0
            d = (abs(nx) ** 3 + abs(ny) ** 3) ** (1 / 3)
            ang = math.atan2(ny, nx)
            rag = fbm(math.cos(ang) * 3.0 + 7, math.sin(ang) * 3.0 + 7, d * 2.0, seed=91)
            edge = smoothstep(0.55, 1.05, d + (rag - 0.5) * 0.35)
            # vein tendrils: ridged noise, stronger toward the edge, reaching further in along cracks
            n = fbm(x * 0.022, y * 0.022, 0.0, seed=92, octaves=4)
            ridge = clamp(1.0 - abs(n - 0.5) / 0.028)
            n2 = fbm(x * 0.05 + 3, y * 0.05, 1.0, seed=93, octaves=3)
            ridge2 = clamp(1.0 - abs(n2 - 0.5) / 0.04)
            reach = smoothstep(0.35, 0.95, d + (rag - 0.5) * 0.3)
            vein = max(ridge * reach, ridge2 * smoothstep(0.6, 1.0, d) * 0.8)
            dark = (10, 2, 18)
            col = mix(dark + (255,), (70, 18, 110, 255), clamp((1.0 - edge) * 1.5) * 0.6)
            a = edge * 0.92
            if vein > 0.2:
                vc = mix((120, 40, 200, 255), (225, 180, 255, 255), clamp((vein - 0.5) * 2))
                col = mix(col, vc, clamp(vein))
                a = max(a, clamp(vein) * (0.35 + 0.65 * reach))
            px[x, y] = (col[0], col[1], col[2], int(255 * clamp(a)))
    return img


def generate_overlay():
    return {"textures/gui/overlay/infection.png": infection_overlay()}
