"""v4 Chess Realm blocks (ARCHITECTURE §28/§30/§32): portal, ground, stone, tiles, Rookite ore/block.

All 16x16 textures tile seamlessly (16-periodic noise from blocks.pfbm). Ground blocks are not tinted (no
tintindex anywhere: the realm's colours are baked in).

  chess_portal       animated (32 frames) translucent plate: a violet/ivory checkerboard spun into vortices.
                     The vortex centres sit on the block corners, so the 2x2 portal of §28 shows one big
                     whirlpool in its middle (and quarter-whirls bleeding into the frame logs). A second, deeper
                     plate (chess_portal_depths, slower, larger checker) shimmers through it for parallax.
  chess_grass_block  top: a half-block chessboard of grass (8 px squares: bone-ivory grass / ebony-green
                     grass), blades breaking the square edges; side: the matching overhang (the model mirrors it
                     on east/west so every edge continues the top's checker), snowy variant.
                     Blockstate rotates only by 0/180 degrees: 90 degrees would invert the checker.
  chess_dirt         violet-brown soil with ivory grit and tiny black/ivory pebbles (worn chess fragments).
  chess_stone        cold slate with faint ebony/ivory marbling, fissures and bone flecks.
  chess_tiles        polished marble chessboard tiles (ebony/ivory, 8 px) with bevels, veins, violet corner pins.
  rookite_ore        chess stone with three crenellated, rook-shaped slate-violet crystals.
  rookite_block      a polished slate-metal block: checker inlay, violet sheen band, crenellated rim, ivory rivets.
"""
import math

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, hash3, hexc, mix, pick, ramp, shade

NS = "thechesspeadoor"

IVORY = ramp("#4e4739", "#6d6553", "#8f866f", "#b0a68b", "#cbc2a6", "#e0d8bf", "#f2ecd9")
EBONY = ramp("#060508", "#0d0b10", "#15121a", "#1e1a25", "#29232f", "#352d3d", "#43394d")
GRASS_L = ramp("#4f5245", "#6b6e5c", "#8a8c76", "#a9aa91", "#c4c3a8", "#dbd8bd", "#eeead2")
GRASS_D = ramp("#050706", "#0a0e0c", "#101613", "#171f1b", "#1f2a24", "#29362e", "#34443a")
SOIL = ramp("#0f0a0e", "#181016", "#22171f", "#2d1f29", "#392834", "#463241", "#553e4f")
SLATE = ramp("#121118", "#1a1922", "#23222d", "#2d2c39", "#383745", "#454453", "#545363", "#666475", "#7c7a8a")
ROOKITE = ramp("#0c0b12", "#16141f", "#211e2d", "#2d293d", "#3a354e", "#4a4361", "#5d5477", "#776c93",
               "#9a8eb5", "#c4b9da", "#ece6f6")
VIOLET = ramp("#1d0833", "#2f0f54", "#4a1a7e", "#6b2cab", "#8f46d4", "#b47aef", "#d8b6ff", "#f3e8ff")
SNOW = ramp("#a9b0c2", "#c5cbd8", "#dde1ea", "#eef0f5", "#fbfcff")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def _ridge(x, y, seed, width=0.04, base=2, octaves=2, sx=1.0, sy=1.0):
    n = pfbm(x, y, seed, base=base, octaves=octaves, sx=sx, sy=sy)
    return clamp(1.0 - abs(n - 0.5) / width)


# =============================================================================== ground

def chess_soil(x, y, seed=1201, v0=0.5):
    n = pfbm(x, y, seed, base=4, octaves=3)
    g = hash3(x, y, 3, seed)
    col = pick(SOIL, v0 + (n - 0.5) * 1.0, x, y, 0.45)
    # pebbles: tiny 2-px chips, ivory or black, with a lit top-left pixel
    pb = hash3(x // 2, y // 2, 5, seed + 1)
    if pb > 0.9 and (x % 2, y % 2) in ((0, 0), (1, 0)):
        ivory = hash3(x // 2, y // 2, 6, seed + 2) > 0.45
        if (x % 2) == 0:
            col = IVORY[3] if ivory else EBONY[4]
        else:
            col = IVORY[1] if ivory else EBONY[0]
    elif g > 0.95:
        col = IVORY[1]                                     # bone grit
    elif g < 0.06:
        col = SOIL[0]
    return col


def chess_dirt():
    img = _new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), chess_soil(x, y))
    return img


def _sq(x, y, size=8):
    """0 = ivory square, 1 = ebony square (top-left square ivory)."""
    return ((x // size) + (y // size)) % 2


def _blade(x, y, seed):
    """Grass texture value for a pixel: clumps (low-freq), blade streaks (vertical-ish) and tips."""
    clump = pfbm(x, y, seed, base=4, octaves=2)
    streak = pfbm(x, y, seed + 9, base=8, octaves=1, sx=1.0, sy=0.5)
    h = hash3(x, y, 1, seed)
    v = 0.5 + (clump - 0.5) * 0.7 + (streak - 0.5) * 0.45
    if h > 0.86:
        v += 0.22               # blade tip catching the light
    elif h < 0.12:
        v -= 0.25               # gap between blades
    return v


def grass_top():
    img = _new()
    for y in range(16):
        for x in range(16):
            sq = _sq(x, y)
            # blades lean over the square borders: sample the square of a slightly displaced pixel
            jx = x + (1 if hash3(x, y, 7, 1301) > 0.8 else -1 if hash3(x, y, 8, 1301) > 0.82 else 0)
            jy = y + (1 if hash3(x, y, 9, 1301) > 0.84 else 0)
            sq = _sq(jx % 16, jy % 16)
            v = _blade(x, y, 1302)
            if sq == 0:
                col = pick(GRASS_L, v + 0.05, x, y, 0.35)
                if hash3(x, y, 2, 1303) > 0.965:
                    col = hexc("#b9a6d6")                    # tiny lilac flower
            else:
                col = pick(GRASS_D, v + 0.1, x, y, 0.35)
                if hash3(x, y, 2, 1304) > 0.955:
                    col = hexc("#4f3f6b")                    # violet sheen on dark blades
            img.putpixel((x, y), col)
    return img


def _overhang_depth(x, seed=1311):
    d = 4 + (1 if hash3(x, 0, 0, seed) > 0.4 else 0) + (1 if hash3(x, 0, 1, seed) > 0.7 else 0)
    if hash3(x, 0, 2, seed) > 0.85:
        d += 2                                              # a long blade hanging down
    return d


def grass_side(snowy=False):
    """Side face as seen on north/south (left half ebony, right half ivory overhang; the model mirrors it
    for east/west). The checker continues along the block's top edge."""
    img = _new()
    for y in range(16):
        for x in range(16):
            d = _overhang_depth(x) - (1 if snowy else 0)
            col = chess_soil(x, y, 1312, 0.48 - y * 0.012)
            if snowy:
                sd = 3 + (1 if hash3(x, 0, 4, 1314) > 0.5 else 0)
                if y < sd:
                    v = 0.85 - y * 0.12 + (hash3(x, y, 5, 1315) - 0.5) * 0.15
                    col = pick(SNOW, v, x, y, 0.3)
                elif y == sd:
                    col = mix(SNOW[0], SOIL[2], 0.6)
                img.putpixel((x, y), col)
                continue
            if y < d:
                light = x >= 8
                if (x == 8 and y > 0 and hash3(x, y, 3, 1313) > 0.5) or (x == 7 and hash3(x, y, 3, 1316) > 0.6):
                    light = not light                       # blades crossing the colour seam
                pal = GRASS_L if light else GRASS_D
                v = _blade(x, y, 1302) + 0.12 - y * 0.08
                col = pick(pal, v, x, y, 0.3)
            elif y == d:
                col = mix(col, SOIL[0], 0.7)                # shadow under the overhang
            img.putpixel((x, y), col)
    return img


def chess_stone_px(x, y, seed=1401):
    n = pfbm(x, y, seed, base=4, octaves=3)
    m = pfbm(x, y, seed + 1, base=2, octaves=2, sx=1.0, sy=1.0)
    v = 0.48 + (n - 0.5) * 0.75
    marble = _ridge(x, y, seed + 2, 0.05, base=2, octaves=2)
    col = pick(SLATE, v, x, y, 0.35)
    # faint ebony / ivory marbling in large soft patches
    if m > 0.6:
        col = mix(col, EBONY[1], (m - 0.6) * 1.5)
    if marble > 0.55:
        col = mix(col, IVORY[2], 0.25 * marble)
    crack = _ridge(x, y, seed + 3, 0.02, base=2, octaves=2, sx=1.0, sy=0.5)
    if crack > 0.75:
        col = mix(col, SLATE[0], 0.7)
    elif hash3(x, y, 4, seed) > 0.975:
        col = IVORY[3]                                      # bone flecks
    return col


def chess_stone():
    img = _new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), chess_stone_px(x, y))
    return img


def chess_tiles():
    img = _new()
    for y in range(16):
        for x in range(16):
            tx, ty = x % 8, y % 8
            light = _sq(x, y) == 0
            pal = IVORY if light else EBONY
            n = pfbm(x, y, 1501, base=4, octaves=2)
            v = (0.66 if light else 0.5) + (n - 0.5) * 0.25
            # marble veins: thin diagonal ridges, grey in ivory, faint violet in ebony
            vein = _ridge(x + y * 0.6, y, 1502, 0.045, base=2, octaves=2)
            # polished bevel: lit top/left, shaded bottom/right, dark grout
            if tx == 0 or ty == 0:
                v += 0.2
            elif tx == 7 or ty == 7:
                v -= 0.28
            elif tx == 1 or ty == 1:
                v += 0.05
            col = pick(pal, v, x, y, 0.2)
            if vein > 0.5 and 0 < tx < 7 and 0 < ty < 7:
                col = mix(col, hexc("#7c7466") if light else hexc("#4b2f6e"), 0.55 * vein)
            # gloss streak across each tile
            if 0 < tx < 7 and 0 < ty < 7 and tx + ty == 4:
                col = mix(col, hexc("#ffffff") if light else hexc("#5e5470"), 0.28)
            if (tx, ty) in ((7, 7),):
                col = VIOLET[3]                             # violet corner pin
            if (tx, ty) in ((6, 7), (7, 6)):
                col = mix(col, VIOLET[1], 0.6)
            img.putpixel((x, y), col)
    return img


# =============================================================================== rookite

# rook crystal silhouettes: '#' body, 'h' highlight, 's' shadow, 'c' core glow
ROOK_CRYSTALS = [
    (2, 2, ["h.h.h",
            "hhhhs",
            ".hcs.",
            ".hcs.",
            ".#cs.",
            "##ss#"]),
    (9, 7, ["h.hs",
            "hhss",
            ".cs.",
            "#cs#"]),
    (3, 11, ["h.h",
             "hhs",
             "#cs"]),
    (12, 1, ["hs",
             "cs"]),
]


def rookite_ore():
    img = chess_stone()
    body = {}
    for ox, oy, rows in ROOK_CRYSTALS:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    body[((ox + i) % 16, (oy + j) % 16)] = ch
    # dark seating around each crystal so it pops from the stone
    for (x, y) in list(body):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1)):
            k = ((x + dx) % 16, (y + dy) % 16)
            if k not in body:
                img.putpixel(k, mix(img.getpixel(k), EBONY[0], 0.65))
    for (x, y), ch in body.items():
        v = {"h": 0.82, "#": 0.55, "s": 0.32, "c": 0.68}[ch] + (hash3(x, y, 1, 1601) - 0.5) * 0.08
        col = pick(ROOKITE, v, x, y, 0.0)
        if ch == "c":
            col = mix(col, VIOLET[5], 0.55)
        if ch == "h" and hash3(x, y, 2, 1602) > 0.6:
            col = ROOKITE[10]
        if ch == "s":
            col = mix(col, VIOLET[2], 0.35)
        img.putpixel((x, y), col)
    return img


def rookite_ore_glint():
    """Emissive overlay for the ore: only the crystal cores and the brightest highlights (light_emission)."""
    img = _new()
    for ox, oy, rows in ROOK_CRYSTALS:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == "c":
                    img.putpixel(((ox + i) % 16, (oy + j) % 16), VIOLET[5][:3] + (150,))
    return img


def rookite_block():
    img = _new()
    for y in range(16):
        for x in range(16):
            # polished slate metal: diagonal sheen band, brushed horizontal grain
            sheen = math.exp(-((x - y + 3) / 3.2) ** 2) + 0.5 * math.exp(-((x - y - 9) / 1.6) ** 2)
            grain = (pfbm(x, y, 1701, base=8, octaves=1, sx=0.25, sy=1.0) - 0.5) * 0.12
            sq = ((x - 2) // 6 + (y - 2) // 6) % 2 if 2 <= x <= 13 and 2 <= y <= 13 else -1
            v = 0.42 + grain + 0.3 * sheen
            if sq == 1:
                v -= 0.16                                   # ebony inlay squares
            col = pick(ROOKITE, v, x, y, 0.2)
            if sq == 0:
                col = mix(col, IVORY[4], 0.22)              # ivory inlay squares
            if sheen > 0.6:
                col = mix(col, VIOLET[5], 0.25 * sheen)
            # frame: bevelled rim with crenellations on the top edge
            rim = x in (0, 15) or y in (0, 15)
            inner = x in (1, 14) or y in (1, 14)
            if rim:
                col = pick(ROOKITE, 0.62 if (x == 0 or y == 0) else 0.2, x, y, 0)
                if y == 0 and (x // 2) % 2 == 1:
                    col = ROOKITE[2]                        # crenel notches
            elif inner:
                col = pick(ROOKITE, 0.3 if (x == 14 or y == 14) else 0.74, x, y, 0)
            if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
                col = IVORY[6]                              # rivets
            if (x, y) in ((3, 3), (14, 3), (3, 14), (14, 14)):
                col = mix(col, EBONY[0], 0.5)
            img.putpixel((x, y), col)
    return img


# =============================================================================== portal

PORTAL_FRAMES = 32


def _portal_sample(x, y, t, deep=False):
    """Portal colour (rgb, alpha) at continuous texture coords (x, y), loop phase t in 0..1.

    Each block corner is the eye of a vortex (so the 2x2 portal's middle is one big whirlpool): a polar
    chessboard whose rings flow inward and whose sectors spin (both by whole periods per loop -> seamless).
    Beyond r = 7.5 px (the seams of the block are at r >= 8) the vortex dissolves into a tileable haze, so
    neighbouring blocks always match. The deep plate spins the other way, slower, with a scrolling 8 px
    checker floor behind its vortex."""
    tau = 2 * math.pi
    dx = ((x + 8.0) % 16.0) - 8.0
    dy = ((y + 8.0) % 16.0) - 8.0
    r = math.hypot(dx, dy)
    ang = math.atan2(dy, dx)
    sectors = 6 if not deep else 4
    ring_w = 3.0 if not deep else 4.0
    direction = 1.0 if not deep else -1.0
    twist = (2.2 if not deep else 1.4) * (1.0 - r / 8.0) ** 2
    a = ang * direction + twist + tau * t / sectors * (2 if not deep else 1)
    sec = math.floor(a / tau * sectors)
    ring = math.floor(r / ring_w + t * (2 if not deep else 1))
    vort = (ring + sec) % 2
    w = clamp(1.0 - (r - 5.5) / 2.0)                    # 1 inside r 5.5, 0 from r 7.5
    eye = clamp(1.0 - r / 2.0)
    if not deep:
        light = mix(hexc("#c79bff"), hexc("#fbf3ff"), clamp(0.3 + 0.7 * (1 - r / 8.0)))
        dark = VIOLET[2]
        col = light if vort == 0 else dark
        alpha = (175 if vort == 0 else 55) * w
        # haze outside the vortex: soft violet mist with twinkling ivory motes
        mist = pfbm(x + 16 * t, y, 1801, base=2, octaves=2) * 0.5 + pfbm(x, y - 16 * t, 1802, base=2, octaves=2) * 0.5
        hz = mix(VIOLET[2], VIOLET[4], mist)
        mote = hash3(int(x), int(y), int(t * 8) % 8, 1803)
        if mote > 0.982:
            hz = hexc("#fff6e8")
        col = mix(hz, col, w)
        alpha += (1 - w) * (70 + 80 * mist + (120 if mote > 0.982 else 0))
        col = mix(col, hexc("#ffffff"), eye)
        alpha = max(alpha, 230 * eye)
        return col, int(min(255, alpha))
    # deep plate: an 8 px checker floor scrolling diagonally (8 px per loop -> seamless) behind its vortex
    bg = (math.floor((x + 8 * t) / 8.0) + math.floor((y + 8 * t) / 8.0)) % 2
    glow = 0.5 + 0.5 * math.sin(tau * t + r * 0.5)
    floor_col = mix(VIOLET[1], VIOLET[3], glow * 0.6) if bg == 0 else mix(EBONY[0], VIOLET[0], 0.7)
    vcol = mix(VIOLET[3], VIOLET[5], glow) if vort == 0 else mix(EBONY[0], VIOLET[1], 0.5)
    col = mix(floor_col, vcol, w)
    col = mix(col, VIOLET[6], eye)
    return col, 255


def portal_strip(deep=False):
    frames = PORTAL_FRAMES
    ss = 2
    strip = Image.new("RGBA", (16, 16 * frames))
    for f in range(frames):
        t = f / frames
        for y in range(16):
            for x in range(16):
                acc = [0.0, 0.0, 0.0, 0.0]
                for sy in range(ss):
                    for sx in range(ss):
                        c, a = _portal_sample(x + (sx + 0.5) / ss, y + (sy + 0.5) / ss, t, deep)
                        acc[0] += c[0]
                        acc[1] += c[1]
                        acc[2] += c[2]
                        acc[3] += a
                n = ss * ss
                strip.putpixel((x, y + 16 * f), tuple(int(round(v / n)) for v in acc))
    return strip


# =============================================================================== json

def _b(n):
    return f"{NS}:block/{n}"


def _face(tex, cull=None, uv=None, extra=None):
    f = {"texture": tex}
    if uv:
        f["uv"] = uv
    if cull:
        f["cullface"] = cull
    if extra:
        f.update(extra)
    return f


def _grass_model(side, snowy=False):
    """Like vanilla grass_block (minus the tint overlay): north/south show the side texture as drawn,
    east/west mirrored, so the overhang continues the top's checker on all four edges."""
    top = "#top"
    return {"parent": "minecraft:block/block",
            "textures": {"particle": _b("chess_dirt"), "bottom": _b("chess_dirt"), "top": _b("chess_grass_block_top"),
                         "side": _b(side)},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                "down": _face("#bottom", "down", [0, 0, 16, 16]),
                "up": _face(top, "up", [0, 0, 16, 16]),
                "north": _face("#side", "north", [0, 0, 16, 16]),
                "south": _face("#side", "south", [0, 0, 16, 16]),
                "west": _face("#side", "west", [16, 0, 0, 16]),
                "east": _face("#side", "east", [16, 0, 0, 16]),
            }}]}


def _cube_all(tex):
    return {"parent": "minecraft:block/cube_all", "textures": {"all": _b(tex)}}


def _portal_model():
    """A thin horizontal plate (top + bottom faces at y 12) plus a deeper plate at y 6 seen through it.
    Full-bright (light_emission 15, no shade). No cullfaces: neighbouring portal blocks are never solid."""
    return {"textures": {"particle": _b("chess_portal"), "portal": _b("chess_portal"),
                         "depths": _b("chess_portal_depths")},
            "ambientocclusion": False,
            "elements": [
                {"from": [0, 6, 0], "to": [16, 6, 16], "shade": False, "light_emission": 15, "faces": {
                    "up": _face("#depths", uv=[0, 0, 16, 16]), "down": _face("#depths", uv=[0, 0, 16, 16])}},
                {"from": [0, 12, 0], "to": [16, 12, 16], "shade": False, "light_emission": 15, "faces": {
                    "up": _face("#portal", uv=[0, 0, 16, 16]), "down": _face("#portal", uv=[0, 0, 16, 16])}},
            ]}


def _ore_model():
    return {"parent": "minecraft:block/block",
            "textures": {"particle": _b("rookite_ore"), "all": _b("rookite_ore"), "glint": _b("rookite_ore_glint")},
            "elements": [
                {"from": [0, 0, 0], "to": [16, 16, 16],
                 "faces": {d: _face("#all", d) for d in ("down", "up", "north", "south", "west", "east")}},
                {"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 9, "shade": False,
                 "faces": {d: _face("#glint", d) for d in ("down", "up", "north", "south", "west", "east")}},
            ]}


def generate_textures():
    out, meta = {}, {}
    out["textures/block/chess_dirt.png"] = chess_dirt()
    out["textures/block/chess_grass_block_top.png"] = grass_top()
    out["textures/block/chess_grass_block_side.png"] = grass_side()
    out["textures/block/chess_grass_block_snow.png"] = grass_side(snowy=True)
    out["textures/block/chess_stone.png"] = chess_stone()
    out["textures/block/chess_tiles.png"] = chess_tiles()
    out["textures/block/rookite_ore.png"] = rookite_ore()
    out["textures/block/rookite_ore_glint.png"] = rookite_ore_glint()
    out["textures/block/rookite_block.png"] = rookite_block()
    out["textures/block/chess_portal.png"] = portal_strip()
    out["textures/block/chess_portal_depths.png"] = portal_strip(deep=True)
    meta["textures/block/chess_portal.png.mcmeta"] = {"animation": {"frametime": 2, "interpolate": True}}
    meta["textures/block/chess_portal_depths.png.mcmeta"] = {"animation": {"frametime": 3, "interpolate": True}}
    return out, meta


def generate_json():
    files = {}
    models = {
        "chess_dirt": _cube_all("chess_dirt"),
        "chess_stone": _cube_all("chess_stone"),
        "chess_tiles": _cube_all("chess_tiles"),
        "rookite_block": _cube_all("rookite_block"),
        "rookite_ore": _ore_model(),
        "chess_grass_block": _grass_model("chess_grass_block_side"),
        "chess_grass_block_snow": _grass_model("chess_grass_block_snow"),
        "chess_portal": _portal_model(),
    }
    for name, m in models.items():
        files[f"models/block/{name}.json"] = m
    for name in ("chess_dirt", "chess_stone", "chess_tiles", "rookite_block", "rookite_ore", "chess_portal"):
        # single "" variant: matches every state (the portal works with or without an axis property)
        files[f"blockstates/{name}.json"] = {"variants": {"": {"model": _b(name)}}}
    files["blockstates/chess_grass_block.json"] = {"variants": {
        # the block is registered without a "snowy" property (plain Block), so a single variant
        "": [{"model": _b("chess_grass_block")}, {"model": _b("chess_grass_block"), "y": 180}],
    }}
    for name in ("chess_dirt", "chess_stone", "chess_tiles", "rookite_block", "rookite_ore", "chess_grass_block"):
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model", "model": _b(name)}}
    return files
