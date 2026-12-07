"""v5 realm wood sets (ARCHITECTURE §34/§39): Ivory Birch, Ebony Pine, Ebony Willow.

Each set has the same block ids and JSON layout as the v4 Chess Oak set (vanilla oak blockstates from
tools/textures/templates/oak_blockstates with the model ids renamed, so every vanilla property combination is
covered), its own textures and item sprites. Leaves are untinted (no tintindex).

  ivory_birch   bark: ivory/bone with peeling horizontal lines and BLACK CHECKER MARKS (square lenticels on the
                dark squares of a 4 px board); end grain pale cream; planks pale ivory boards with ebony pegs;
                leaves pale silver-mint; door with a 2x2 checker window; trapdoor of slats with checker knots.
  ebony_pine    bark: jet black scales split by deep furrows, blue-grey sheen on the scale edges, a rare amber
                resin bead; planks long black boards with blue-grey grain; leaves dark blue-green needle
                sprays; door with a cross-shaped arrow-loop window (rook tower) and iron straps.
  ebony_willow  bark: dark violet, twisted (diagonal furrows that spiral up the trunk); end grain a twisted
                polar pattern; planks plum boards with wavy grain; leaves drooping vertical strands, plus a
                fringe of hanging strands rendered BELOW the leaf block (model element y -8..0); arched door
                window; woven diagonal lattice trapdoor.
"""
import json
import math
import os

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, from_map, hash3, hexc, mix, pick, ramp, shade

NS = "thechesspeadoor"
TEMPLATES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "templates", "oak_blockstates")
WOODS = ["ivory_birch", "ebony_pine", "ebony_willow"]

BLACK = ramp("#050407", "#0c0a0f", "#141118", "#1d1922", "#28232e")
IVORY = ramp("#6a6252", "#8c836e", "#aba28a", "#c6bea4", "#dcd5bc", "#ece7d4", "#f8f5ea")
CREAM = ramp("#8b7c63", "#a39477", "#b9ab8c", "#cdc0a1", "#ddd2b5", "#ebe2c9")
BIRCH_LEAF = ramp("#2d3a33", "#3f5046", "#55695c", "#6d8373", "#889c8a", "#a5b6a1", "#c3d0bb", "#dfe7d6")
PINE = ramp("#030405", "#07090b", "#0c0f12", "#12171b", "#1a2026", "#232b33", "#2f3944", "#3e4a58")
PINE_WOOD = ramp("#0c0b0d", "#141216", "#1c1a1f", "#25232a", "#2f2d35", "#3a3842", "#474552")
NEEDLE = ramp("#030807", "#06100f", "#0a1917", "#0f2421", "#15302c", "#1c3d39", "#264c49", "#335d5b")
RESIN = hexc("#b0702a")
WILLOW = ramp("#09060c", "#120c17", "#1b1222", "#25192f", "#31213d", "#3e2a4d", "#4d3560", "#5f4374")
PLUM = ramp("#1a0f1c", "#251527", "#311c33", "#3e2440", "#4c2d4e", "#5b375d", "#6b426d")
WLEAF = ramp("#06070a", "#0b0e0f", "#111714", "#18201b", "#1f2a22", "#283428", "#323f2f", "#3f4b37")
WLEAF_V = ramp("#1a1025", "#271838", "#36224d", "#462e62")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def _paint(fn):
    img = _new()
    for y in range(16):
        for x in range(16):
            c = fn(x, y)
            if c is not None:
                img.putpixel((x, y), c)
    return img


def _polar(x, y, ring_w=2.0, sectors=8, twist=0.0):
    dx, dy = x + 0.5 - 8.0, y + 0.5 - 8.0
    d = 0.55 * max(abs(dx), abs(dy)) + 0.45 * math.hypot(dx, dy)
    a = math.atan2(dy, dx) + twist * d
    return d, a


# =============================================================================== ivory birch

def birch_bark(x, y):
    n = pfbm(x, y, 4101, base=4, octaves=2, sx=1.0, sy=0.5)
    v = 0.62 + (n - 0.5) * 0.35
    # papery peel lines (horizontal, broken)
    if hash3(x // 3, y, 1, 4102) > 0.82:
        v -= 0.2
    elif hash3(x // 3, y, 2, 4103) > 0.86:
        v += 0.12
    col = pick(IVORY, v, x, y, 0.35)
    # black checker marks: square lenticels on the dark squares of a 4 px board, wider than tall
    cx, cy = x // 4, y // 4
    lx, ly = x % 4, y % 4
    if (cx + cy) % 2 == 1 and hash3(cx, cy, 3, 4104) > 0.45:
        w = 3 if hash3(cx, cy, 4, 4105) > 0.4 else 2
        h = 2 if hash3(cx, cy, 5, 4106) > 0.35 else 1
        if lx < w and 1 <= ly < 1 + h:
            col = BLACK[1] if (lx + ly) % 3 else BLACK[3]
        elif lx < w and ly == 1 + h:
            col = mix(col, BLACK[2], 0.35)                    # the mark's soft lower edge
    if hash3(x, y, 6, 4107) > 0.975:
        col = BLACK[2]                                        # tiny dark specks
    return col


def birch_top(x, y, stripped=False):
    d, a = _polar(x, y)
    ring = 0.5 + 0.5 * math.cos(d * math.pi)
    v = 0.5 + 0.2 * ring + (hash3(x, y, 1, 4111) - 0.5) * 0.1
    col = pick(CREAM, v, x, y, 0.2)
    if d < 1.3:
        col = CREAM[1]
    if not stripped:
        if d > 6.6:
            col = birch_bark((x * 5) % 16, (y * 3) % 16)
            if (x + y) % 4 == 0 and hash3(x, y, 2, 4112) > 0.5:
                col = BLACK[1]
        elif d > 6.1:
            col = CREAM[0]
    elif d > 7.0:
        col = CREAM[4]
    return col


def birch_stripped(x, y):
    g = pfbm(x, y, 4121, base=8, octaves=2, sx=1.0, sy=0.2)
    v = 0.55 + (g - 0.5) * 0.6
    col = pick(CREAM, v, x, y, 0.3)
    if hash3(x, y // 4, 1, 4122) > 0.95:
        col = mix(col, hexc("#c9a893"), 0.5)                  # faint rosy streak
    if hash3(x // 2, y // 2, 2, 4123) > 0.985:
        col = BLACK[3]                                        # a dark knot
    return col


def birch_planks(x, y):
    row = y // 4
    off = 0 if row % 2 == 0 else 8
    lx = (x + off) % 16
    seg = (x + off) // 8 % 2
    ly = y % 4
    g = pfbm(x, y, 4131 + row * 5, base=8, octaves=2, sx=0.25, sy=1.0)
    v = 0.55 + (g - 0.5) * 0.4 + (hash3(row, seg, 1, 4132) - 0.5) * 0.15
    if ly == 0:
        v += 0.12
    elif ly == 3:
        v -= 0.35
    col = pick(IVORY, v, x, y, 0.25)
    if lx % 8 == 7:
        col = mix(col, IVORY[1], 0.6)                         # board end joint
    if ly == 3:
        col = mix(col, BLACK[3], 0.35)
    if ly == 1 and lx % 8 == 1 and (row + seg) % 2 == 0:
        col = BLACK[1]                                        # ebony peg (a black square at each board end)
    return col


def birch_leaves(x, y):
    n = pfbm(x, y, 4141, base=4, octaves=2)
    h = hash3(x, y, 1, 4142)
    if n < 0.34 and h > 0.35 or h > 0.965:
        return BIRCH_LEAF[0][:3] + (0,)
    v = 0.45 + (n - 0.4) * 1.1 + (hash3(x, y, 2, 4143) - 0.5) * 0.3
    col = pick(BIRCH_LEAF, v, x, y, 0.4)
    if hash3(x, y, 3, 4144) > 0.9 and v > 0.5:
        col = shade(col, 1.15)
    if hash3(x, y, 4, 4145) > 0.975:
        col = IVORY[6]                                        # silver glints
    return col


BIRCH_SAPLING = [
    "................",
    ".....lL.........",
    "....lLLl..lL....",
    "...lLWLLl.LLl...",
    "....lLlLlLWLl...",
    ".....l.KlLlLl...",
    "...lL..I..ll....",
    "..lLWl.K........",
    "..lLLlLI........",
    "...ll..K.lL.....",
    ".......I.LLl....",
    ".......IKll.....",
    ".......K........",
    ".......I........",
    ".......K........",
    "......IKI.......",
]


def birch_sapling():
    return from_map(BIRCH_SAPLING, {"l": BIRCH_LEAF[3], "L": BIRCH_LEAF[5], "W": IVORY[6], "K": BLACK[1],
                                    "I": IVORY[4]})


# =============================================================================== ebony pine

def pine_bark(x, y):
    # scales: 4 px wide columns, 3-6 px tall plates staggered per column, deep furrows between
    col_i = x // 4
    lx = x % 4
    shift = int(hash3(col_i, 0, 1, 4201) * 6)
    yy = (y + shift) % 16
    plate_len = 5 + (col_i % 2)
    py = yy % plate_len if yy < 15 else 0
    furrow = lx == 0 or (py == 0 and hash3(col_i, yy // plate_len, 2, 4202) > 0.2)
    g = pfbm(x, y, 4203, base=8, octaves=2, sx=1.0, sy=0.3)
    v = 0.45 + (g - 0.5) * 0.5
    if lx == 1:
        v += 0.25                                             # blue-grey sheen on the plate's left edge
    elif lx == 3:
        v -= 0.15
    if py == 1:
        v += 0.12
    col = pick(PINE, v, x, y, 0.35)
    if furrow:
        col = PINE[0]
    if not furrow and hash3(x, y, 3, 4204) > 0.993:
        col = RESIN                                           # resin bead
    return col


def pine_top(x, y, stripped=False):
    d, a = _polar(x, y, twist=0.0)
    ring = 0.5 + 0.5 * math.cos(d * math.pi * 1.2)
    v = 0.35 + 0.35 * ring + (hash3(x, y, 1, 4211) - 0.5) * 0.15
    col = pick(PINE_WOOD, v, x, y, 0.2)
    if 3.2 < d < 3.9:
        col = mix(col, hexc("#3b2a1c"), 0.5)                  # dark heartwood ring (resin)
    if d < 1.3:
        col = IVORY[3]                                        # pith: an ivory dot (the chess family mark)
    if not stripped:
        if d > 6.6:
            col = pine_bark((x * 3) % 16, (y * 5) % 16)
        elif d > 6.1:
            col = PINE[0]
    elif d > 7.0:
        col = PINE_WOOD[5]
    return col


def pine_stripped(x, y):
    g = pfbm(x, y, 4221, base=8, octaves=2, sx=1.0, sy=0.15)
    v = 0.5 + (g - 0.5) * 0.8
    if x % 4 == 0:
        v -= 0.1
    col = pick(PINE_WOOD, v, x, y, 0.3)
    if hash3(x, y // 2, 1, 4222) > 0.94:
        col = mix(col, hexc("#3e5366"), 0.5)                  # blue-grey grain line
    return col


def pine_planks(x, y):
    row = y // 4
    ly = y % 4
    joint = int(hash3(row, 0, 1, 4231) * 16)
    g = pfbm(x, y, 4232 + row * 3, base=8, octaves=2, sx=0.25, sy=1.0)
    v = 0.5 + (g - 0.5) * 0.55 + (row % 2) * 0.06
    if ly == 0:
        v += 0.18
    elif ly == 3:
        v -= 0.4
    col = pick(PINE_WOOD, v, x, y, 0.3)
    if hash3(x, y, 2, 4233) > 0.9 and ly in (1, 2):
        col = mix(col, hexc("#46607a"), 0.35)                 # blue sheen in the grain
    if x == joint:
        col = PINE[0]
    elif x == (joint + 1) % 16:
        col = shade(col, 1.2)
    if ly == 3:
        col = mix(col, PINE[0], 0.6)
    return col


def _needle_strokes():
    """Bright needle strokes: short diagonals fanning from hashed twig points (pixel -> brightness)."""
    px = {}
    for i in range(26):
        cx, cy = int(hash3(i, 0, 1, 4240) * 16), int(hash3(i, 0, 2, 4240) * 16)
        for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            if hash3(i, dx, dy, 4239) > 0.45:
                for k in range(1, 3):
                    px[((cx + dx * k) % 16, (cy + dy * k) % 16)] = 0.75 - k * 0.12
        px[(cx, cy)] = 0.3                                    # the twig in the middle of the spray
    return px


NEEDLES = _needle_strokes()


def pine_leaves(x, y):
    n = pfbm(x, y, 4241, base=4, octaves=2)
    h = hash3(x, y, 1, 4242)
    k = (x, y)
    if k not in NEEDLES and (n < 0.36 and h > 0.3 or h > 0.96):
        return NEEDLE[0][:3] + (0,)
    v = 0.3 + (n - 0.4) * 0.9 + (h - 0.5) * 0.25
    if k in NEEDLES:
        v = NEEDLES[k] + (h - 0.5) * 0.15
    col = pick(NEEDLE, v, x, y, 0.3)
    if k in NEEDLES and h > 0.85:
        col = NEEDLE[7]
    return col


PINE_SAPLING = [
    "................",
    "........N.......",
    ".......NnN......",
    "......NnHnN.....",
    ".......nNn......",
    "......NnHnN.....",
    ".....NnNnNnN....",
    "......nNKNn.....",
    ".....NnHnHnN....",
    "....NnNnNnNnN...",
    ".....n..K..n....",
    "........K.......",
    "........K.......",
    "........k.......",
    "........K.......",
    ".......kKk......",
]


def pine_sapling():
    return from_map(PINE_SAPLING, {"N": NEEDLE[6], "n": NEEDLE[3], "H": NEEDLE[7], "K": PINE[5], "k": PINE[2]})


# =============================================================================== ebony willow

def willow_bark(x, y):
    # twisted: furrows follow u = x + y/2 (spiral), every 4 px; y-period 16 shifts u by 8 -> seamless
    u = (x + y // 2) % 4
    ridge = (x + y // 2) // 4
    g = pfbm(x, y, 4301, base=4, octaves=2)
    v = 0.45 + (g - 0.5) * 0.5
    if u == 1:
        v += 0.28                                             # lavender light on the twisted ridges
    elif u == 3:
        v -= 0.18
    col = pick(WILLOW, v, x, y, 0.35)
    if u == 0:
        col = WILLOW[0] if hash3(ridge, y, 1, 4302) > 0.25 else WILLOW[2]
    if hash3(x, y, 2, 4303) > 0.985:
        col = mix(col, hexc("#9b7fc0"), 0.5)
    return col


def willow_top(x, y, stripped=False):
    d, a = _polar(x, y, twist=0.25)
    sec = math.floor((a / (2 * math.pi) + 0.5) * 6)
    ring = int(d // 2.0)
    swirl = (ring + sec) % 2
    v = 0.45 + 0.2 * swirl + (hash3(x, y, 1, 4311) - 0.5) * 0.1
    col = pick(PLUM, v, x, y, 0.2)
    if d < 1.3:
        col = IVORY[3]
    if not stripped:
        if d > 6.6:
            col = willow_bark((x * 3) % 16, (y * 5) % 16)
        elif d > 6.1:
            col = WILLOW[0]
    elif d > 7.0:
        col = PLUM[6]
    return col


def willow_stripped(x, y):
    wave = math.sin(y / 16.0 * 2 * math.pi * 2 + x * 0.0) * 1.5
    g = pfbm(x + wave, y, 4321, base=8, octaves=2, sx=1.0, sy=0.2)
    v = 0.5 + (g - 0.5) * 0.7
    band = int((x + wave + 16) // 3) % 2
    v += 0.08 if band else -0.04
    return pick(PLUM, v, x, y, 0.3)


def willow_planks(x, y):
    row = y // 4
    ly = y % 4
    off = 0 if row % 2 == 0 else 5
    lx = (x + off) % 16
    wave = math.sin((x / 16.0) * 2 * math.pi * 2 + row) * 0.9
    g = pfbm(x, y + wave, 4331 + row * 7, base=8, octaves=2, sx=0.25, sy=1.0)
    v = 0.5 + (g - 0.5) * 0.55
    if ly == 0:
        v += 0.15
    elif ly == 3:
        v -= 0.38
    col = pick(PLUM, v, x, y, 0.3)
    if lx in (0, 11) and row % 2 == 0 or lx in (6,) and row % 2 == 1:
        col = WILLOW[0]
    if ly == 3:
        col = mix(col, WILLOW[0], 0.55)
    if ly in (1, 2) and abs(((x + wave * 2) % 8) - 4) < 0.5:
        col = shade(col, 1.12)                                # wavy grain highlight
    return col


def _strand_cols():
    """Which columns carry a hanging strand and how long the strand's gap is (for the leaves + fringe)."""
    cols = {}
    for x in range(16):
        if hash3(x, 0, 1, 4341) > 0.32:
            cols[x] = 1 + int(hash3(x, 0, 2, 4341) * 5)
    return cols


STRANDS = _strand_cols()


def willow_leaves(x, y):
    hole = WLEAF[0][:3] + (0,)
    n = pfbm(x, y, 4342, base=4, octaves=2, sx=1.0, sy=0.5)
    in_strand = x in STRANDS
    # holes between strands (vertical slits) and a few random gaps
    if not in_strand and hash3(x, y // 3, 3, 4343) > 0.55:
        return hole
    if hash3(x, y, 4, 4344) > 0.95:
        return hole
    v = 0.4 + (n - 0.5) * 0.9 + (0.12 if y % 3 == 0 else -0.05)        # little leaf "beads" along a strand
    col = pick(WLEAF, v, x, y, 0.35)
    vio = pfbm(x, y, 4345, base=2, octaves=2)
    if vio > 0.55:
        col = mix(col, pick(WLEAF_V, v + 0.2, x, y, 0.3), clamp((vio - 0.55) * 4.0))
    if hash3(x, y, 5, 4346) > 0.975:
        col = IVORY[2]
    return col


def willow_fringe():
    """Hanging strand tips below the leaf block (used in rows 0..7, rendered at y -8..0)."""
    img = _new()
    for x, gap in STRANDS.items():
        length = 8 - (gap % 4)
        for y in range(length):
            v = 0.55 - y * 0.05 + (0.12 if y % 3 == 0 else 0.0)
            col = pick(WLEAF, v, x, y, 0.3)
            if hash3(x, y, 1, 4351) > 0.75:
                col = mix(col, WLEAF_V[2], 0.5)
            if y == length - 1:
                col = WLEAF_V[3] if hash3(x, 0, 2, 4352) > 0.5 else WLEAF[6]
            img.putpixel((x, y), col)
    return img


WILLOW_SAPLING = [
    "................",
    "......lLLl......",
    "....lLlVlLLl....",
    "...lL.lKl.lLl...",
    "..lL..lKl..lL...",
    "..l...lKl...l...",
    "..L...VK....L...",
    "..l....K....V...",
    "..V....Kk...l...",
    "......kK........",
    ".......Kk.......",
    "......kK........",
    ".......K........",
    ".......Kk.......",
    ".......K........",
    "......kKk.......",
]


def willow_sapling():
    return from_map(WILLOW_SAPLING, {"l": WLEAF[4], "L": WLEAF[7], "V": WLEAF_V[3], "K": WILLOW[5],
                                     "k": WILLOW[2]})


# =============================================================================== doors / trapdoors

def _frame(x, y, pal, base=0.5):
    v = base + (0.2 if x == 0 or y == 0 else -0.2 if x == 15 or y == 15 else 0.0)
    return pick(pal, v + (hash3(x, y, 1, 4401) - 0.5) * 0.1, x, y, 0)


def _door_leaf(x, y, plank_fn, frame_pal, frame_v):
    if x <= 1 or x >= 14:
        return _frame(x, y, frame_pal, frame_v)
    return plank_fn(x, y)


def _vboards(pal, seed, v0=0.5):
    def fn(x, y):
        g = pfbm(x, y, seed, base=8, octaves=2, sx=1.0, sy=0.25)
        v = v0 + (g - 0.5) * 0.5 + (0.1 if x % 4 == 2 else -0.1 if x % 4 == 1 else 0.0)
        return pick(pal, v, x, y, 0.25)
    return fn


def birch_door(top):
    boards = _vboards(IVORY, 4411, 0.55)

    def fn(x, y):
        col = _door_leaf(x, y, boards, IVORY, 0.38)
        if top:
            # 2x2 checker window: glass squares cut out, ivory squares solid, black mullions
            if 3 <= x <= 12 and 3 <= y <= 12:
                if x in (3, 12) or y in (3, 12) or x in (7, 8) or y in (7, 8):
                    return BLACK[2] if not (x in (7, 8) and y in (7, 8)) else IVORY[6]
                i, j = (0 if x < 7 else 1), (0 if y < 7 else 1)
                if (i + j) % 2 == 0:
                    return None                                           # glass squares: cut out
                edge = x in (6, 11) or y in (6, 11)
                return pick(IVORY, 0.62 if edge else 0.85, x, y, 0)       # ivory panes
            if y == 1 or y == 14:
                return BLACK[2] if x % 2 else IVORY[5]                    # checker band
        else:
            if 3 <= x <= 12 and (3 <= y <= 6 or 9 <= y <= 13):
                # two raised panels: lit top/left rim, shaded bottom/right rim
                if x == 3 or y in (3, 9):
                    col = IVORY[5]
                elif x == 12 or y in (6, 13):
                    col = IVORY[1]
                else:
                    col = pick(IVORY, 0.62 + (hash3(x, y, 3, 4412) - 0.5) * 0.1, x, y, 0)
            if y in (7, 8) and 2 <= x <= 13:
                col = BLACK[1] if (x + y) % 2 else IVORY[5]               # checker rail
            if y == 15:
                col = IVORY[1]
            if (x, y) == (12, 0):
                col = BLACK[0]                                            # black knob
        return col
    img = _paint(fn)
    return img


def birch_trapdoor():
    def fn(x, y):
        if x <= 1 or x >= 14 or y <= 1 or y >= 14:
            col = _frame(x, y, IVORY, 0.45)
            if (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
                col = BLACK[1]
            return col
        # slats 3 px tall with a 1 px gap cut out between them
        if (y - 2) % 4 == 3:
            return None if not (x in (7, 8)) else IVORY[2]
        v = 0.6 + (0.15 if (y - 2) % 4 == 0 else -0.12 if (y - 2) % 4 == 2 else 0)
        col = pick(IVORY, v + (hash3(x, y, 2, 4421) - 0.5) * 0.1, x, y, 0)
        if x in (7, 8) and (y - 2) % 4 == 1:
            col = BLACK[1]                                                # black checker knots on the middle rib
        return col
    return _paint(fn)


ARROW_LOOP = [  # cross-shaped arrow loop of a rook tower ('#' cut out, 'r' iron rim)
    "..rrr..",
    "..r#r..",
    "..r#r..",
    "rrr#rrr",
    "r#####r",
    "rrr#rrr",
    "..r#r..",
    "..r#r..",
    "..r#r..",
    "..rrr..",
]


def pine_door(top):
    boards = _vboards(PINE_WOOD, 4431, 0.5)
    strap = ramp("#1b2028", "#2a323d", "#3d4857", "#5a6879")

    def fn(x, y):
        col = _door_leaf(x, y, boards, PINE, 0.55)
        if top:
            ox, oy = 4, 2
            if ox <= x < ox + 7 and oy <= y < oy + 10:
                ch = ARROW_LOOP[y - oy][x - ox]
                if ch == "#":
                    return None
                if ch == "r":
                    return strap[3] if (x + y) % 3 == 0 else strap[2]
            if y == 14:
                col = strap[1]
        else:
            if y in (3, 4, 11, 12):
                col = strap[2] if y in (3, 11) else strap[0]              # iron straps
                if x in (3, 6, 9, 12) and y in (3, 11):
                    col = strap[3]                                        # rivets
            if (x, y) in ((12, 7), (12, 8)):
                col = strap[3]
        return col
    return _paint(fn)


def pine_trapdoor():
    strap = ramp("#1b2028", "#2a323d", "#3d4857", "#5a6879")

    def fn(x, y):
        if x <= 1 or x >= 14 or y <= 1 or y >= 14:
            return _frame(x, y, PINE, 0.55)
        if y in (5, 10) and 3 <= x <= 12:
            return None                                                   # two horizontal slots
        col = pine_planks(x, y)
        if x in (4, 11):
            col = strap[2] if y % 4 else strap[3]                         # iron straps with rivets
        return col
    return _paint(fn)


ARCH = [  # pointed arch window with a drooping-branch tracery ('#' cut out, 'v' violet rim, 't' tracery)
    "....vv....",
    "...v##v...",
    "..v####v..",
    ".v##tt##v.",
    ".v#t##t#v.",
    "v#t####t#v",
    "v########v",
    "v########v",
    "vvvvvvvvvv",
]


def willow_door(top):
    boards = _vboards(PLUM, 4441, 0.48)

    def fn(x, y):
        col = _door_leaf(x, y, boards, WILLOW, 0.5)
        if top:
            ox, oy = 3, 3
            if ox <= x < ox + 10 and oy <= y < oy + len(ARCH):
                ch = ARCH[y - oy][x - ox]
                if ch == "#":
                    return None
                if ch == "v":
                    return WILLOW[6] if x - ox < 5 else WILLOW[4]
                if ch == "t":
                    return WILLOW[3]
        else:
            # carved twisting vine: a diagonal sine groove
            for k in range(1):
                cx = 8 + 3.5 * math.sin((y + k * 5) / 16.0 * 2 * math.pi)
                if abs(x - cx) < 0.6 and 2 <= x <= 13:
                    col = WILLOW[0]
                elif abs(x - cx - 1) < 0.6 and 2 <= x <= 13:
                    col = WILLOW[6]
            if (x, y) == (12, 1):
                col = IVORY[4]
        return col
    return _paint(fn)


def willow_trapdoor():
    def fn(x, y):
        if x <= 1 or x >= 14 or y <= 1 or y >= 14:
            return _frame(x, y, WILLOW, 0.5)
        a = (x + y) % 5
        b = (x - y) % 5
        if a == 0 or b == 0:
            # woven lattice: the strip on top alternates at each crossing
            over = ((x + y) // 5 + (x - y) // 5) % 2
            if a == 0 and b == 0:
                return PLUM[6] if over else PLUM[2]
            return pick(PLUM, 0.65 if a == 0 else 0.4, x, y, 0)
        return None
    return _paint(fn)


def door_item(top, bottom):
    """Item sprite: the door squeezed to 10 px wide (top half from the upper texture, bottom from the lower)."""
    img = _new()
    for y in range(16):
        src = top if y < 8 else bottom
        sy = (y % 8) * 2
        for x in range(10):
            sx = min(15, int((x + 0.5) * 16 / 10))
            c = src.getpixel((sx, sy))
            if c[3] == 0:
                c = src.getpixel((sx, min(15, sy + 1)))
            if c[3]:
                img.putpixel((3 + x, y), c)
            else:
                img.putpixel((3 + x, y), (40, 36, 50, 150))
    # outline
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3] == 0:
                for dx, dy in ((1, 0), (-1, 0)):
                    if 0 <= x + dx < 16 and img.getpixel((x + dx, y))[3] > 200:
                        out.putpixel((x, y), (8, 6, 10, 255))
    return out


# =============================================================================== registry of the three sets

SETS = {
    "ivory_birch": dict(bark=birch_bark, top=birch_top, stripped=birch_stripped, planks=birch_planks,
                        leaves=birch_leaves, sapling=birch_sapling, door=birch_door, trapdoor=birch_trapdoor),
    "ebony_pine": dict(bark=pine_bark, top=pine_top, stripped=pine_stripped, planks=pine_planks,
                       leaves=pine_leaves, sapling=pine_sapling, door=pine_door, trapdoor=pine_trapdoor),
    "ebony_willow": dict(bark=willow_bark, top=willow_top, stripped=willow_stripped, planks=willow_planks,
                         leaves=willow_leaves, sapling=willow_sapling, door=willow_door, trapdoor=willow_trapdoor),
}


def generate_textures():
    out = {}
    for w, s in SETS.items():
        b = f"textures/block/{w}"
        out[f"{b}_log.png"] = _paint(s["bark"])
        out[f"{b}_log_top.png"] = _paint(lambda x, y, f=s["top"]: f(x, y))
        out[f"textures/block/stripped_{w}_log.png"] = _paint(s["stripped"])
        out[f"textures/block/stripped_{w}_log_top.png"] = _paint(lambda x, y, f=s["top"]: f(x, y, True))
        out[f"{b}_planks.png"] = _paint(s["planks"])
        out[f"{b}_leaves.png"] = _paint(s["leaves"])
        out[f"{b}_sapling.png"] = s["sapling"]()
        top, bottom = s["door"](True), s["door"](False)
        out[f"{b}_door_top.png"] = top
        out[f"{b}_door_bottom.png"] = bottom
        out[f"{b}_trapdoor.png"] = s["trapdoor"]()
        out[f"textures/item/{w}_door.png"] = door_item(top, bottom)
    out["textures/block/ebony_willow_leaves_fringe.png"] = willow_fringe()
    return out


# =============================================================================== json

def _b(n):
    return f"{NS}:block/{n}"


def _parented(parent, **tex):
    return {"parent": f"minecraft:block/{parent}", "textures": {k: _b(v) for k, v in tex.items()}}


ALL_FACES = ("down", "up", "north", "south", "west", "east")


def _leaves_model(w):
    m = {"parent": "minecraft:block/block",
         "textures": {"particle": _b(f"{w}_leaves"), "all": _b(f"{w}_leaves")},
         "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
             d: {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": d} for d in ALL_FACES}}]}
    if w == "ebony_willow":
        # drooping fringe: two crossed planes hanging 8 px below the block (hidden inside whatever is below)
        m["textures"]["fringe"] = _b("ebony_willow_leaves_fringe")
        rot = {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True}
        m["elements"] += [
            {"from": [0.8, -8, 8], "to": [15.2, 0, 8], "rotation": rot, "shade": False,
             "faces": {"north": {"uv": [0, 0, 16, 8], "texture": "#fringe"},
                       "south": {"uv": [0, 0, 16, 8], "texture": "#fringe"}}},
            {"from": [8, -8, 0.8], "to": [8, 0, 15.2], "rotation": rot, "shade": False,
             "faces": {"west": {"uv": [0, 0, 16, 8], "texture": "#fringe"},
                       "east": {"uv": [0, 0, 16, 8], "texture": "#fringe"}}},
        ]
    return m


def _models(w):
    P = f"{w}_planks"
    s = f"stripped_{w}"
    m = {
        f"{w}_log": _parented("cube_column", end=f"{w}_log_top", side=f"{w}_log"),
        f"{w}_log_horizontal": _parented("cube_column_horizontal", end=f"{w}_log_top", side=f"{w}_log"),
        f"{w}_wood": _parented("cube_column", end=f"{w}_log", side=f"{w}_log"),
        f"{s}_log": _parented("cube_column", end=f"{s}_log_top", side=f"{s}_log"),
        f"{s}_log_horizontal": _parented("cube_column_horizontal", end=f"{s}_log_top", side=f"{s}_log"),
        f"{s}_wood": _parented("cube_column", end=f"{s}_log", side=f"{s}_log"),
        P: _parented("cube_all", all=P),
        f"{w}_sapling": _parented("cross", cross=f"{w}_sapling"),
        f"{w}_slab": _parented("slab", bottom=P, side=P, top=P),
        f"{w}_slab_top": _parented("slab_top", bottom=P, side=P, top=P),
        f"{w}_stairs": _parented("stairs", bottom=P, side=P, top=P),
        f"{w}_stairs_inner": _parented("inner_stairs", bottom=P, side=P, top=P),
        f"{w}_stairs_outer": _parented("outer_stairs", bottom=P, side=P, top=P),
        f"{w}_fence_post": _parented("fence_post", texture=P),
        f"{w}_fence_side": _parented("fence_side", texture=P),
        f"{w}_fence_inventory": _parented("fence_inventory", texture=P),
        f"{w}_fence_gate": _parented("template_fence_gate", texture=P),
        f"{w}_fence_gate_open": _parented("template_fence_gate_open", texture=P),
        f"{w}_fence_gate_wall": _parented("template_fence_gate_wall", texture=P),
        f"{w}_fence_gate_wall_open": _parented("template_fence_gate_wall_open", texture=P),
        f"{w}_button": _parented("button", texture=P),
        f"{w}_button_pressed": _parented("button_pressed", texture=P),
        f"{w}_button_inventory": _parented("button_inventory", texture=P),
        f"{w}_pressure_plate": _parented("pressure_plate_up", texture=P),
        f"{w}_pressure_plate_down": _parented("pressure_plate_down", texture=P),
        f"{w}_trapdoor_bottom": _parented("template_trapdoor_bottom", texture=f"{w}_trapdoor"),
        f"{w}_trapdoor_top": _parented("template_trapdoor_top", texture=f"{w}_trapdoor"),
        f"{w}_trapdoor_open": _parented("template_trapdoor_open", texture=f"{w}_trapdoor"),
        f"{w}_leaves": _leaves_model(w),
    }
    for half in ("bottom", "top"):
        for hinge in ("left", "right"):
            for op in ("", "_open"):
                m[f"{w}_door_{half}_{hinge}{op}"] = _parented(f"door_{half}_{hinge}{op}", bottom=f"{w}_door_bottom",
                                                             top=f"{w}_door_top")
    return m


def _blockstates(w):
    out = {}
    for fname in sorted(os.listdir(TEMPLATES)):
        src = open(os.path.join(TEMPLATES, fname), encoding="utf-8").read()
        src = src.replace("minecraft:block/stripped_oak_", f"{NS}:block/stripped_{w}_")
        src = src.replace("minecraft:block/oak_", f"{NS}:block/{w}_")
        if "minecraft:block/" in src:
            raise ValueError(f"unconverted model id in {fname}")
        if fname.startswith("stripped_oak_"):
            name = fname.replace("stripped_oak_", f"stripped_{w}_")
        else:
            name = fname.replace("oak_", f"{w}_", 1)
        out[name[:-5]] = json.loads(src)
    out[f"{w}_leaves"] = {"variants": {"": {"model": _b(f"{w}_leaves")}}}
    out[f"{w}_sapling"] = {"variants": {"": {"model": _b(f"{w}_sapling")}}}
    return out


def _items(w):
    s = f"stripped_{w}"
    return {
        f"{w}_log": f"block/{w}_log", f"{w}_wood": f"block/{w}_wood", f"{s}_log": f"block/{s}_log",
        f"{s}_wood": f"block/{s}_wood", f"{w}_planks": f"block/{w}_planks", f"{w}_leaves": f"block/{w}_leaves",
        f"{w}_sapling": f"item/{w}_sapling", f"{w}_stairs": f"block/{w}_stairs", f"{w}_slab": f"block/{w}_slab",
        f"{w}_fence": f"block/{w}_fence_inventory", f"{w}_fence_gate": f"block/{w}_fence_gate",
        f"{w}_door": f"item/{w}_door", f"{w}_trapdoor": f"block/{w}_trapdoor_bottom",
        f"{w}_button": f"block/{w}_button_inventory", f"{w}_pressure_plate": f"block/{w}_pressure_plate",
    }


def generate_json():
    files = {}
    for w in WOODS:
        for name, m in _models(w).items():
            files[f"models/block/{name}.json"] = m
        for name, s in _blockstates(w).items():
            files[f"blockstates/{name}.json"] = s
        files[f"models/item/{w}_sapling.json"] = {"parent": "minecraft:item/generated",
                                                  "textures": {"layer0": _b(f"{w}_sapling")}}
        files[f"models/item/{w}_door.json"] = {"parent": "minecraft:item/generated",
                                               "textures": {"layer0": f"{NS}:item/{w}_door"}}
        for item, model in _items(w).items():
            files[f"items/{item}.json"] = {"model": {"type": "minecraft:model", "model": f"{NS}:{model}"}}
    return files
