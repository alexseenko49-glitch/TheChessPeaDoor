"""v3 miner textures (64 px tall sheets, layouts read from the generated Java models via texlib/rig.py).

For every miner: <name>.png (body), <name>_eyes.png (emissive: eyes, headlamp lens, the back symbol's glow and,
for the copper bishop, the soft light cone), <name>_glow.png (emissive telegraph inlay: facet edges / engraving /
patina veins, faded in on wind-ups) and <name>_sparkle_0..2.png (emissive glints that hop between facets).

Materials (baked light from the upper front left, crisp 1 px bevels on every cube):
  diamond  faceted: every texel belongs to a 3D Voronoi facet with its own tilted normal -> flat, gem-like
           planes in teal..cyan..white, bright facet ridges, a few icy reflections.
  gold     polished: cylindrical shading around the piece axis, a hard white-gold specular band, dark mirrored
           horizon bands and fine engraved lines.
  copper   oxidising: warm copper with verdigris crusting in the crevices, near the ground and in drip streaks.
"""
import math

from PIL import Image

from . import rig
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

DIAMOND = ramp("#061a22", "#0b2e3a", "#114a59", "#1a6b7c", "#2a92a2", "#45b9c4", "#74dde0", "#a9f2f0", "#dcfffd",
               "#ffffff")
GOLD = ramp("#2a1a04", "#4a2f07", "#6e4a0c", "#946812", "#ba8a1c", "#d9a92a", "#efc847", "#fbe17a", "#fff3b8",
            "#ffffff")
COPPER = ramp("#2a1209", "#43200f", "#5e2f17", "#7c4020", "#9b542a", "#b86b37", "#d28649", "#e7a466", "#f6c48e")
VERDIGRIS = ramp("#123c33", "#1d5a4b", "#2b7a63", "#3f9a7b", "#5fbb96", "#8fd8b6")
HAT = {"yellow": ramp("#4a3404", "#7a5a0a", "#a98010", "#d4a514", "#f0c42a", "#ffdd55", "#fff0a0"),
       "red": ramp("#3a0806", "#651009", "#8f1a10", "#b8281a", "#d83e28", "#f06a4c", "#ffa088")}
STEEL = ramp("#0f1014", "#1c1e24", "#2c2f37", "#41454f", "#5d636f", "#8a909c")
WOOD = ramp("#24120a", "#3a1f10", "#553017", "#70421f", "#8c5629", "#a86c36")
LIGHT = (-0.42, -0.78, -0.46)
_n = math.sqrt(sum(c * c for c in LIGHT))
LIGHT = tuple(c / _n for c in LIGHT)

BANG = ["##", "##", "##", "##", "##", "..", "##", "##"]
QUESTION = [".##.", "#..#", "...#", "..#.", ".#..", ".#..", "....", ".#.."]

SPECS = {
    "diamond_rook_miner": dict(cls="DiamondRookMinerModel", mat="diamond", hat="yellow", eye=(255, 60, 40),
                               symbol=("!!", "tower", 2, 3, "#4FD8FF")),
    "golden_knight_miner": dict(cls="GoldenKnightMinerModel", mat="gold", hat="red", eye=(255, 70, 30),
                                symbol=("!?", "neck", 0, 2, "#C9C9C9")),
    "copper_bishop_miner": dict(cls="CopperBishopMinerModel", mat="copper", hat="yellow", eye=(120, 255, 210),
                                symbol=("!", "stem_upper", 1, 0, "#1F4FB5")),
}


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _norm(v):
    l = math.sqrt(_dot(v, v)) or 1.0
    return (v[0] / l, v[1] / l, v[2] / l)


def _bevel(t):
    """+ for the lit top rim of side faces, - for the lower/outer rims (crisp edges)."""
    i0, i1, j0, j1 = t.edge()
    if t.is_side:
        if j0 == 0:
            return 0.1
        if j1 == 0 and t.fh > 1:
            return -0.12
        if (i0 == 0 or i1 == 0) and t.fw > 2:
            return -0.06
    elif t.face == "top" and (i0 == 0 or i1 == 0 or j0 == 0 or j1 == 0) and t.fw > 2:
        return 0.05
    return 0.0


# ------------------------------------------------------------------------------- materials

def _facet(wp, seed, cell=3.2):
    """Nearest of a jittered 3D lattice of facet centres: (id, distance gap to the 2nd nearest)."""
    x, y, z = wp[0] / cell, wp[1] / cell, wp[2] / cell
    xi, yi, zi = math.floor(x), math.floor(y), math.floor(z)
    best, second, bid = 9.0, 9.0, 0
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cx, cy, cz = xi + dx, yi + dy, zi + dz
                px = cx + hash3(cx, cy, cz, seed)
                py = cy + hash3(cx, cy, cz, seed + 1)
                pz = cz + hash3(cx, cy, cz, seed + 2)
                d = (x - px) ** 2 + (y - py) ** 2 + (z - pz) ** 2
                if d < best:
                    best, second, bid = d, best, (cx * 73856093) ^ (cy * 19349663) ^ (cz * 83492791)
                elif d < second:
                    second = d
    return bid, math.sqrt(second) - math.sqrt(best)


def _diamond(t, wp, wn, extra=0.0):
    fid, gap = _facet(wp, 501, cell=5.5)
    tilt = (hash3(fid, 1, 0, 502) - 0.5, hash3(fid, 2, 0, 503) - 0.5, hash3(fid, 3, 0, 504) - 0.5)
    n = _norm((wn[0] + tilt[0] * 1.6, wn[1] + tilt[1] * 1.6, wn[2] + tilt[2] * 1.6))
    d = max(0.0, _dot(n, LIGHT))
    v = 0.3 + 0.7 * d ** 1.1 + _bevel(t) + extra
    v += (hash3(fid, 4, 0, 505) - 0.5) * 0.08
    col = pick(DIAMOND, v, t.tx, t.ty, 0.0)
    # internal reflections: some facets lean blue, some green
    tint = hash3(fid, 5, 0, 506)
    if tint < 0.25:
        col = mix(col, hexc("#5a7cff"), 0.18)
    elif tint > 0.85:
        col = mix(col, hexc("#6affc4"), 0.15)
    ridge = gap < 0.16
    if ridge:
        col = mix(col, DIAMOND[8], 0.55 if d > 0.3 else 0.3)
    spec = d > 0.93 and hash3(fid, 6, 0, 507) > 0.4
    if spec:
        col = DIAMOND[9]
    return col, ridge, d


def _gold(t, wp, wn, extra=0.0):
    x, y, z = wp
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.38 + 0.42 * d + _bevel(t) + extra
    spec = 0.0
    if t.is_side:
        # polished metal read as a turned surface: angle around the piece axis decides the reflection
        theta = math.atan2(x, -z)
        c = math.cos(theta + 0.55)
        v += 0.18 * c
        spec = c
        if c > 0.965:
            v = 0.9                                     # hard specular band
        elif c < -0.6:
            v -= 0.12                                   # dark mirrored side
        v += 0.05 * math.sin(y * 0.7)                   # faint horizon ripple
    v += (fbm(x * 0.4, y * 0.4, z * 0.4, seed=511) - 0.5) * 0.08
    col = pick(GOLD, v, t.tx, t.ty, 0.15)
    engr = t.is_side and t.cube.name in ("base_ring", "plinth", "collar") and t.j == t.fh - 1
    if engr:
        col = mix(col, GOLD[2], 0.45)
    return col, engr, spec


def _copper(t, wp, wn, extra=0.0):
    x, y, z = wp
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.3 + 0.5 * d + _bevel(t) + extra
    v += (fbm(x * 0.5, y * 0.5, z * 0.5, seed=521) - 0.5) * 0.15
    col = pick(COPPER, v, t.tx, t.ty, 0.25)
    # verdigris: crevices (edges), the lower body, drips running down
    i0, i1, j0, j1 = t.edge()
    crevice = 0.25 if (j1 == 0 or i0 == 0 or i1 == 0) and t.is_side else 0.0
    low = clamp((y + 10.0) / 10.0) * 0.35
    drip = clamp((fbm(x * 0.9 + z * 0.9, y * 0.06, 0, seed=522) - 0.55) * 4.0) * clamp((y + 30) / 30.0) * 0.6
    crust = fbm(x * 0.35, y * 0.35, z * 0.35, seed=523) + crevice + low + drip - 0.75
    vein = False
    if crust > 0.0:
        k = clamp(crust * 3.0)
        g = pick(VERDIGRIS, 0.35 + 0.5 * d + (hash3(t.tx, t.ty, 1, 524) - 0.5) * 0.3, t.tx, t.ty, 0.3)
        col = mix(col, g, 0.35 + 0.65 * k)
        vein = 0.05 < crust < 0.12
    return col, vein, d


MATERIAL = {"diamond": _diamond, "gold": _gold, "copper": _copper}


# ------------------------------------------------------------------------------- parts

def _hat(t, wn, pal):
    n = t.cube.name
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.3 + 0.6 * d + _bevel(t)
    if n == "helmet_brim" and t.face == "bottom":
        v = 0.12
    if n == "helmet_ridge":
        v += 0.1
    v += (hash3(t.tx, t.ty, 3, 531) - 0.5) * 0.08
    col = pick(pal, v, t.tx, t.ty, 0.2)
    if hash3(t.tx, t.ty, 4, 532) > 0.95:
        col = mix(col, hexc("#5a5040"), 0.5)     # scuffs
    return col


def _wood(t, extra=0.0):
    v = 0.5 + (0.15 if t.face in ("top", "left") else -0.1 if t.face in ("right", "bottom") else 0.0) + extra
    v += (0.1 if (t.ty + t.tx // 3) % 4 == 0 else 0.0) - (0.12 if hash3(t.tx // 2, t.ty, 1, 541) > 0.8 else 0.0)
    return pick(WOOD, v, t.tx, t.ty, 0.0)


def _glyph_pixels(text):
    rows = []
    glyphs = [BANG if ch == "!" else QUESTION for ch in text]
    h = max(len(g) for g in glyphs)
    for j in range(h):
        row = ""
        for gi, g in enumerate(glyphs):
            row += (g[j] if j < len(g) else "." * len(g[0])) + ("." if gi < len(glyphs) - 1 else "")
        rows.append(row)
    pts = set()
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == "#":
                pts.add((i, j))
    return pts


def generate_one(name):
    spec = SPECS[name]
    r = rig.parse(spec["cls"])
    W, H = r.tex_w, r.tex_h
    body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sparkles = [Image.new("RGBA", (W, H), (0, 0, 0, 0)) for _ in range(3)]
    mat = MATERIAL[spec["mat"]]
    hat = HAT[spec["hat"]]
    sym_text, sym_cube, sym_x, sym_y, sym_col = spec["symbol"]
    glyph = _glyph_pixels(sym_text)
    outline = {(x + 1, y + 1) for x, y in glyph} - glyph      # 1 px drop shadow
    er, eg, eb = spec["eye"]
    glow_col = {"diamond": (150, 245, 255), "gold": (255, 226, 130), "copper": (110, 255, 200)}[spec["mat"]]
    for t, wp, wn in r.texels():
        n = t.cube.name
        col = None
        e = None
        flag = False
        hi = 0.0
        if n.startswith("helmet"):
            col = _hat(t, wn, hat)
        elif n == "lamp_housing":
            col = pick(STEEL, 0.4 + 0.4 * max(0.0, _dot(wn, LIGHT)) + _bevel(t), t.tx, t.ty, 0)
        elif n == "lamp_lens":
            col = hexc("#fff4c8") if t.face == "front" else hexc("#b8a060")
            e = (255, 250, 220, 255) if t.face == "front" else (255, 230, 160, 160)
        elif n.startswith("beam"):
            col = (0, 0, 0, 0)
            idx = int(n[-1])
            i0, i1, j0, j1 = t.edge()
            edge = min(i0, i1, j0, j1) / max(1.0, min(t.fw, t.fh) / 2.0)
            a = (0.55, 0.32, 0.17)[idx] * (0.55 + 0.45 * clamp(edge))
            if t.face in ("front", "back"):
                a *= 0.6
            e = (255, 238, 190, int(255 * a))
        elif n == "pick_handle":
            col = _wood(t)
        elif n.startswith("pick_"):
            col, flag, hi = mat(t, (wp[0] + 40.0, wp[1] - 40.0, wp[2]), wn, 0.12)
        else:
            col, flag, hi = mat(t, wp, wn)
            if n.endswith("_fist"):
                col = mix(col, hexc("#000000"), 0.2)
        # ---- faces: eyes and back symbols
        if n == "tower" and t.face == "front" and t.i in (2, 7) and 3 <= t.j <= 6:
            col = hexc("#0a0204")
            e = (er, eg, eb, 255) if t.j in (4, 5) else (er, eg // 2, eb // 2, 200)
        if n == "skull" and t.face in ("left", "right"):
            front_col = t.fw - 2 if t.face == "right" else 1
            if t.i in (front_col, front_col + (1 if t.face == "right" else -1) * 0) and t.j in (2, 3):
                col = hexc("#0a0204")
                e = (er, eg, eb, 255) if t.j == 2 else (er, eg // 2, eb // 3, 220)
        if n == "mitre_mid" and t.face == "front" and t.j in (2, 3) and t.i in (1, 5):
            col = hexc("#03100c")
            e = (er, eg, eb, 255) if t.j == 2 else (er // 2, eg, eb, 200)
        if n == "mitre_low" and t.face == "front" and (t.i, t.j) in ((4, 0), (3, 1), (2, 2)):
            col = hexc("#03100c")           # the bishop's diagonal slit
            e = (er // 2, eg // 2, eb // 2, 150)
        if n == "muzzle" and t.face == "front" and t.j == 2 and t.i in (0, 3):
            col = GOLD[1]                   # nostrils
        if n == sym_cube and t.face == "back":
            p = (t.i - sym_x, t.j - sym_y)
            if p in glyph:
                col = hexc("#fbfbff")
                sc = hexc(sym_col)
                e = (min(255, sc[0] + 90), min(255, sc[1] + 90), min(255, sc[2] + 90), 170)
            elif p in outline:
                col = mix(col, hexc("#000000"), 0.55)
        body.putpixel((t.tx, t.ty), col)
        if e:
            eyes.putpixel((t.tx, t.ty), e)
        if flag and not n.startswith("beam"):
            glow.putpixel((t.tx, t.ty), glow_col + (220,))
        if spec["mat"] != "copper" and not n.startswith(("helmet", "lamp", "beam")) and n != "pick_handle":
            for f in range(3):
                h = hash3(t.tx, t.ty, f, 551)
                if (hi > 0.85 and h > 0.72) or h > 0.992:
                    sparkles[f].putpixel((t.tx, t.ty), (255, 255, 255, 230))
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        xx, yy = t.tx + dx, t.ty + dy
                        if 0 <= xx < W and 0 <= yy < H and sparkles[f].getpixel((xx, yy))[3] == 0:
                            sparkles[f].putpixel((xx, yy), glow_col + (90,))
    base = f"textures/entity/miner/{name}"
    out = {base + ".png": body, base + "_eyes.png": eyes, base + "_glow.png": glow}
    if spec["mat"] != "copper":
        for f in range(3):
            out[f"{base}_sparkle_{f}.png"] = sparkles[f]
    return out, r


def generate():
    out = {}
    for name in SPECS:
        out.update(generate_one(name)[0])
    return out
