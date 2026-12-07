"""v5 realm biome grounds (ARCHITECTURE §34/§39). All 16x16, seamless (16-periodic noise), untinted.

Light / dark cells of the giant chessboard per biome must contrast strongly from far away:

  rook_stone         Ладьвосье light cell: pale cool-grey highland rock in horizontal strata, broken by short
                     vertical joints, so it reads like weathered tower masonry made by nature; ivory lichen.
  rook_gravel        Ладьвосье dark cell: dark slate pebbles (some ivory, some ebony), each lit top-left, in
                     black gaps. Falls like gravel.
  ivory_sand         Послэнд light cell: bright ivory sand, wind ripples, rare black grains and pale shell chips.
  ivory_grass_block  Послэнд dark cell: dry sage-olive meadow (clearly darker than the sand) with little white
                     flowers; side: pale sandy soil under a ragged grass overhang; bottom: ivory sand.
  ebony_mud          Пресенский light cell: wet violet-brown mud with glossy highlights and a shallow puddle.
  ebony_moss         Пресенский dark cell: near-black green moss cushions with violet spore heads.
"""
import math

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, hash3, hexc, mix, pick, ramp, shade

NS = "thechesspeadoor"

ROOK = ramp("#2c2b33", "#3d3c46", "#504f5a", "#64636e", "#787782", "#8d8c96", "#a3a2ab", "#bab9c0", "#d2d1d6")
LICHEN = ramp("#8f8a74", "#b6af93", "#d8d1b4")
GRAVEL = ramp("#09080c", "#121117", "#1c1b23", "#272630", "#33323d", "#41404c", "#51505c", "#63626e")
PEB_IV = ramp("#5f5949", "#857d68", "#aaa189", "#ccc4a8", "#e7e0c6")
PEB_EB = ramp("#060508", "#100e14", "#1b1820", "#28232f", "#3a3344")
SAND = ramp("#9c927a", "#b3a98f", "#c7bea3", "#d7cfb5", "#e4ddc5", "#efe9d5", "#f8f4e6")
MEADOW = ramp("#2c2e22", "#3b3e2d", "#4b4f39", "#5d6146", "#6f7354", "#838664", "#989a76")
SOIL_I = ramp("#5b5244", "#6d6353", "#807563", "#938875", "#a69b86", "#b8ae98")
MUD = ramp("#140f13", "#1d161b", "#271e24", "#32272e", "#3e3139", "#4b3b45", "#5a4752", "#6b5562")
WET = hexc("#b9a3c9")
MOSS = ramp("#030504", "#060a07", "#0b110c", "#111a12", "#182419", "#203020", "#2a3d29", "#364b33")
SPORE = ramp("#3a1f52", "#5d3482", "#8a59b8", "#b991e0")


def _new():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def _paint(fn):
    img = _new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), fn(x, y))
    return img


def _wrap_d(ax, ay, bx, by):
    dx = abs(ax - bx)
    dy = abs(ay - by)
    dx = min(dx, 16 - dx)
    dy = min(dy, 16 - dy)
    return dx, dy


# =============================================================================== rook stone

def rook_stone_px(x, y):
    # strata: horizontal bands 4-6 px tall whose seams waver by a pixel
    wobble = 1 if pfbm(x, 0, 3201, base=4, octaves=1) > 0.6 else 0
    yy = (y + wobble) % 16
    band = 0 if yy < 5 else 1 if yy < 11 else 2
    seam = yy in (0, 5, 11)
    n = pfbm(x, y, 3202, base=4, octaves=3)
    v = 0.55 + (n - 0.5) * 0.6 + (0.06, -0.04, 0.02)[band]
    # every band: lit upper edge, shaded lower edge
    if yy in (1, 6, 12):
        v += 0.14
    if yy in (4, 10, 15):
        v -= 0.12
    # short vertical joints (one per band, at hashed positions) -> masonry-like blocks
    jx = int(hash3(band, 0, 1, 3203) * 16)
    jx2 = (jx + 7 + int(hash3(band, 0, 2, 3203) * 3)) % 16
    joint = x in (jx, jx2) and not seam
    col = pick(ROOK, v, x, y, 0.35)
    if seam:
        col = mix(pick(ROOK, 0.12, x, y, 0), ROOK[0], 0.4)
    elif joint:
        col = ROOK[1]
    elif x in ((jx + 1) % 16, (jx2 + 1) % 16):
        col = shade(col, 1.06)
    # ivory lichen crusts and fine pores
    li = pfbm(x, y, 3204, base=4, octaves=2)
    if li > 0.72 and not seam and hash3(x, y, 3, 3205) > 0.55:
        col = mix(col, pick(LICHEN, (li - 0.72) * 4, x, y, 0.3), 0.6)
    elif hash3(x, y, 4, 3206) > 0.95:
        col = shade(col, 0.75)
    return col


# =============================================================================== rook gravel

def _pebbles(seed, count=15):
    pts = []
    for i in range(count):
        px = hash3(i, 0, 1, seed) * 16
        py = hash3(i, 0, 2, seed) * 16
        r = 1.6 + hash3(i, 0, 3, seed) * 1.6
        kind = hash3(i, 0, 4, seed)
        pts.append((px, py, r, kind, i))
    return pts


PEBBLES = _pebbles(3301)


def rook_gravel_px(x, y):
    best, second = None, 99.0
    bd = 99.0
    for p in PEBBLES:
        dx, dy = _wrap_d(x + 0.5, y + 0.5, p[0], p[1])
        d = math.hypot(dx, dy) / p[2]
        if d < bd:
            second, bd, best = bd, d, p
        elif d < second:
            second = d
    px, py, r, kind, i = best
    if bd > 1.15 or second - bd < 0.12:
        # gap between pebbles: grit
        return pick(GRAVEL, 0.12 + hash3(x, y, 1, 3302) * 0.25, x, y, 0.3)
    # position inside the pebble -> lit top-left, shaded bottom-right
    ox = ((x + 0.5 - px + 8) % 16) - 8
    oy = ((y + 0.5 - py + 8) % 16) - 8
    light = clamp(0.6 - (ox + oy) / (r * 2.4) - bd * 0.25)
    if kind > 0.82:
        pal = PEB_IV
        v = light * 0.9 + 0.05
    elif kind < 0.25:
        pal = PEB_EB
        v = light * 0.9 + 0.1
    else:
        pal = GRAVEL
        v = 0.3 + light * 0.65 + (hash3(i, 0, 5, 3303) - 0.5) * 0.2
    return pick(pal, v, x, y, 0.25)


# =============================================================================== ivory sand

def ivory_sand_px(x, y):
    n = pfbm(x, y, 3401, base=4, octaves=3)
    # wind ripples: diagonal, period 16/4 = 4 px along x+y*0.5 (y shift 8 per 16 rows keeps it seamless)
    ripple = math.sin((x + y * 0.5) / 16.0 * 2 * math.pi * 4 + pfbm(x, y, 3402, base=2, octaves=1) * 3.0)
    v = 0.58 + (n - 0.5) * 0.35 + ripple * 0.09
    col = pick(SAND, v, x, y, 0.5)
    h = hash3(x, y, 1, 3403)
    if h > 0.975:
        col = hexc("#1c1820")                                # black grains (crushed ebony)
    elif h > 0.955:
        col = SAND[6]                                        # glittering quartz
    elif h < 0.03:
        col = SAND[1]
    # a tiny pale shell chip
    if (x, y) in ((11, 4), (12, 4)):
        col = hexc("#fbf6ee") if x == 11 else hexc("#cfc3ad")
    return col


# =============================================================================== ivory grass

def _meadow_v(x, y, seed=3501):
    clump = pfbm(x, y, seed, base=4, octaves=2)
    streak = pfbm(x, y, seed + 9, base=8, octaves=1, sx=1.0, sy=0.5)
    h = hash3(x, y, 1, seed)
    v = 0.5 + (clump - 0.5) * 0.7 + (streak - 0.5) * 0.4
    if h > 0.86:
        v += 0.25
    elif h < 0.12:
        v -= 0.25
    return v


def ivory_grass_top_px(x, y):
    col = pick(MEADOW, _meadow_v(x, y), x, y, 0.35)
    h = hash3(x, y, 2, 3502)
    # small white flowers with a dark eye (2 px), and dry ivory straw blades
    if h > 0.975:
        col = hexc("#f3efe2")
    elif h > 0.94:
        col = mix(col, SAND[3], 0.55)
    return col


def ivory_grass_side(x, y):
    d = 3 + (1 if hash3(x, 0, 0, 3511) > 0.45 else 0) + (2 if hash3(x, 0, 1, 3511) > 0.85 else 0)
    n = pfbm(x, y, 3512, base=4, octaves=3)
    col = pick(SOIL_I, 0.55 + (n - 0.5) * 0.8 - y * 0.012, x, y, 0.45)
    g = hash3(x, y, 3, 3513)
    if g > 0.94:
        col = SAND[4]                                        # pale grit
    elif g < 0.05:
        col = hexc("#2a2530")                                # black grit
    if y < d:
        col = pick(MEADOW, _meadow_v(x, y) + 0.1 - y * 0.07, x, y, 0.3)
    elif y == d:
        col = mix(col, SOIL_I[0], 0.6)
    return col


# =============================================================================== ebony mud & moss

def ebony_mud_px(x, y):
    n = pfbm(x, y, 3601, base=4, octaves=3)
    # sludge flow: wavy horizontal streaks (period 16 in both axes)
    flow = math.sin((y + 6.0 * (pfbm(x, y, 3607, base=2, octaves=2) - 0.5)) / 16.0 * 2 * math.pi * 3
                    + math.sin(x / 16.0 * 2 * math.pi) * 0.8)
    v = 0.52 + (n - 0.5) * 0.7 + flow * 0.1
    col = pick(MUD, v, x, y, 0.4)
    h = hash3(x, y, 2, 3605)
    # glossy wet highlights sit on the crests of the streaks, a darker wet film in the troughs
    if flow > 0.75 and h > 0.55:
        col = mix(col, WET, 0.3)
    elif flow < -0.8 and h > 0.4:
        col = mix(col, hexc("#1a1424"), 0.5)
    elif hash3(x, y, 3, 3606) > 0.975:
        col = hexc("#9d8f74")                                # bone grit
    return col


def ebony_moss_px(x, y):
    # moss cushions: rounded clumps lit on top, dark crevices between
    c = pfbm(x, y, 3701, base=4, octaves=2)
    fine = pfbm(x, y, 3702, base=8, octaves=1)
    h = hash3(x, y, 1, 3703)
    v = 0.15 + (c - 0.35) * 1.3 + (fine - 0.5) * 0.35
    if h > 0.85:
        v += 0.2
    col = pick(MOSS, v, x, y, 0.45)
    if c < 0.38:
        col = MOSS[0] if h > 0.3 else MOSS[1]
    # violet spore heads on the brighter cushions
    if c > 0.55 and hash3(x, y, 2, 3704) > 0.93:
        col = SPORE[2] if hash3(x, y, 3, 3705) > 0.5 else SPORE[1]
    return col


# =============================================================================== json

def _b(n):
    return f"{NS}:block/{n}"


def _rot4(model):
    return [{"model": model}, {"model": model, "y": 90}, {"model": model, "y": 180}, {"model": model, "y": 270}]


def generate_textures():
    return {
        "textures/block/rook_stone.png": _paint(rook_stone_px),
        "textures/block/rook_gravel.png": _paint(rook_gravel_px),
        "textures/block/ivory_sand.png": _paint(ivory_sand_px),
        "textures/block/ivory_grass_block_top.png": _paint(ivory_grass_top_px),
        "textures/block/ivory_grass_block_side.png": _paint(ivory_grass_side),
        "textures/block/ebony_mud.png": _paint(ebony_mud_px),
        "textures/block/ebony_moss.png": _paint(ebony_moss_px),
    }


SIMPLE = ("rook_stone", "rook_gravel", "ivory_sand", "ebony_mud", "ebony_moss")


def generate_json():
    files = {}
    for n in SIMPLE:
        files[f"models/block/{n}.json"] = {"parent": "minecraft:block/cube_all", "textures": {"all": _b(n)}}
    files["models/block/ivory_grass_block.json"] = {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"particle": _b("ivory_sand"), "bottom": _b("ivory_sand"), "top": _b("ivory_grass_block_top"),
                     "side": _b("ivory_grass_block_side")}}
    # plain Blocks (no properties): single "" variant; strata stay horizontal, rook stone only turns by 180
    files["blockstates/rook_stone.json"] = {"variants": {"": [{"model": _b("rook_stone")},
                                                             {"model": _b("rook_stone"), "y": 180}]}}
    for n in ("rook_gravel", "ivory_sand", "ebony_mud", "ebony_moss", "ivory_grass_block"):
        files[f"blockstates/{n}.json"] = {"variants": {"": _rot4(_b(n))}}
    for n in SIMPLE + ("ivory_grass_block",):
        files[f"items/{n}.json"] = {"model": {"type": "minecraft:model", "model": _b(n)}}
    return files
