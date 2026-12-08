"""v7 blocks (ARCHITECTURE.md §45/§48): Chess City masonry, the Trian altar / lantern and the chess berry bush.

  black_bricks / cracked_black_bricks   jet ebony bricks (8x4 running bond), cool violet sheen on the bevels, a
                                        rare tiny 2x2 checker chip carved into a brick; cracked = split bricks
  ivory_bricks                          warm ivory bricks, grey-brown mortar, faint marble veins
  *_stairs / *_slab / *_wall            vanilla stone-brick blockstates (templates/v7_blockstates, ids renamed),
                                        vanilla parents (stairs, slab, template_wall_*), same faces as the bricks
  trian_altar                           polished black stone, a carved triangle on top; `lit=true` adds an overlay
                                        element with light_emission 15 (the emerald triangle glows in the dark).
                                        Sides: a band of small green triangle runes. Full cube.
  trian_lantern                         vanilla lantern layout (template_lantern / template_hanging_lantern,
                                        `hanging`), dark iron cage + emerald flame, 4-frame flicker (.mcmeta)
  chess_berry_bush                      `age` 0..3 cross models (like sweet_berry_bush); ripe berries are ebony
                                        and ivory, alternating like a board
"""
import json
import math
import os

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, hash3, hexc, mix, pick, ramp

NS = "thechesspeadoor"
TEMPLATES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "templates", "v7_blockstates")

EBON = ramp("#0b0a0f", "#14121a", "#1d1a25", "#272331", "#332e40", "#423b52", "#564c69", "#6e6386")
EBON_MORTAR = ramp("#020203", "#050507", "#09080c")
IVORY = ramp("#7d7464", "#988f7c", "#b2a993", "#c9c1aa", "#ddd6c0", "#ebe5d2", "#f7f3e7")
IVORY_MORTAR = ramp("#4a4339", "#5b5347", "#6c6456")
STONE = ramp("#050507", "#0b0a0e", "#121117", "#1a1820", "#23202b", "#2e2a37")
EMERALD = ramp("#03140b", "#062614", "#0b3d1f", "#12592d", "#1c7a3e", "#2fa055", "#55c873", "#93ec9f", "#d4ffd8")
IRON = ramp("#0d0d10", "#18181d", "#24242b", "#33333c", "#46464f", "#5c5c66")
LEAF = ramp("#061009", "#0a1a0f", "#102616", "#16331d", "#1e4126", "#285030", "#33603b", "#417148")
STEM = ramp("#120d0a", "#1e1611", "#2b2018", "#3a2b20")
BERRY_B = ramp("#050407", "#110d16", "#221a2b", "#3b2f4a", "#6a5a80")
BERRY_W = ramp("#8a8170", "#b5ab95", "#d8d0ba", "#f1ebda", "#fffdf6")
UNRIPE = ramp("#2c3a27", "#3e5034", "#556a45", "#71875a")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def _paint(fn, w=16, h=16):
    img = _new(w, h)
    for y in range(h):
        for x in range(w):
            c = fn(x, y)
            if c is not None:
                img.putpixel((x, y), tuple(c[:3]) + ((c[3],) if len(c) > 3 else (255,)))
    return img


# ===================================================================================== bricks

def _brick(x, y):
    """(brick id, local x, local y, is mortar) for an 8x4 running bond (rows offset by 4)."""
    row = y // 4
    ox = 4 if row % 2 else 0
    bx = (x + ox) % 16 // 8
    lx, ly = (x + ox) % 8, y % 4
    mortar = ly == 3 or lx == 7
    return (bx, row), lx, ly, mortar


def _bricks(pal, mortar_pal, seed, cracked=False, veins=False):
    def fn(x, y):
        bid, lx, ly, mortar = _brick(x, y)
        if mortar:
            return pick(mortar_pal, 0.3 + 0.5 * hash3(x, y, 1, seed), x, y, 0.3)
        tone = 0.42 + 0.22 * (hash3(bid[0], bid[1], 2, seed) - 0.5)
        n = pfbm(x, y, seed + 5, base=4, octaves=2)
        v = tone + (n - 0.5) * 0.18
        if ly == 0 or lx == 0:
            v += 0.16                          # lit bevel (top / left)
        if ly == 2 or lx == 6:
            v -= 0.12                          # shaded bevel (bottom / right)
        if hash3(x, y, 3, seed) > 0.93:
            v -= 0.18                          # pits
        col = pick(pal, v, x, y, 0.3)
        # a carved 2x2 checker chip on a few bricks
        if hash3(bid[0], bid[1], 4, seed) > 0.88 and lx in (2, 3) and ly in (1, 2):
            dark = (lx + ly) % 2 == 0
            col = pick(pal, 0.12 if dark else 0.8, x, y, 0)
        if veins:
            vn = abs(pfbm(x, y, seed + 9, base=2, octaves=3, sx=1.0, sy=0.6) - 0.5)
            if vn < 0.025:
                col = mix(col, hexc("#8f8a99"), 0.35)
        return col

    img = _paint(fn)
    if cracked:
        crack = [(3, 0), (3, 1), (4, 2), (4, 3), (5, 4), (5, 5), (4, 6), (4, 7), (12, 8), (11, 9), (11, 10),
                 (12, 11), (13, 11), (13, 12), (14, 13), (9, 4), (10, 5), (10, 6), (1, 12), (2, 13), (2, 14),
                 (7, 9), (7, 10), (8, 10)]
        for (x, y) in crack:
            img.putpixel((x, y), EBON_MORTAR[0])
            if x + 1 < 16 and not _brick(x + 1, y)[3]:
                img.putpixel((x + 1, y), pick(pal, 0.62, x + 1, y, 0))   # lit lip of the crack
        # a chipped corner
        for (x, y) in [(14, 0), (15, 0), (15, 1)]:
            img.putpixel((x, y), EBON_MORTAR[1])
    return img


# ===================================================================================== Trian altar

def _tri_inside(x, y, cx=8.0, cy=9.4, r=7.6):
    """Point inside an upward equilateral triangle (centroid cx,cy, circumradius r); returns signed depth px."""
    px, py = x + 0.5 - cx, y + 0.5 - cy
    d = -1e9
    for k in range(3):
        a = math.radians(90 + 120 * k)
        nx, ny = math.cos(a), -math.sin(a)       # outward normal of the edge opposite each vertex (y down)
        d = max(d, -(px * nx + py * ny) - r / 2)
    return -d                                     # > 0 inside


def _altar_stone(x, y, seed):
    n = pfbm(x, y, seed, base=4, octaves=3)
    v = 0.45 + (n - 0.5) * 0.45
    if hash3(x, y, 1, seed) > 0.95:
        v += 0.25
    return pick(STONE, v, x, y, 0.3)


def altar_top():
    def fn(x, y):
        if x in (0, 15) or y in (0, 15):
            return pick(EBON, 0.7 if (x + y) % 2 else 0.5, x, y, 0)    # bevelled rim
        if x in (1, 14) or y in (1, 14):
            return pick(STONE, 0.05, x, y, 0)
        d = _tri_inside(x, y)
        if 0 <= d < 1.1:
            return pick(EMERALD, 0.2, x, y, 0)                         # carved groove (dim, unlit)
        if d >= 1.1 and _tri_inside(x, y, r=2.8) >= 0:
            return pick(EMERALD, 0.12, x, y, 0)
        if d >= 1.1:
            return pick(EBON, 0.55 + 0.25 * (pfbm(x, y, 7104, base=4, octaves=2) - 0.5), x, y, 0.3)  # polished inlay
        return _altar_stone(x, y, 7101)
    return _paint(fn)


def altar_top_lit():
    """Emissive overlay: only the triangle groove, the core and a soft halo are opaque."""
    def fn(x, y):
        if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
            return None
        d = _tri_inside(x, y)
        if 0 <= d < 1.1:
            return pick(EMERALD, 0.82 + 0.1 * math.sin(x * 0.9 + y * 0.4), x, y, 0)
        if d >= 1.1 and _tri_inside(x, y, r=2.8) >= 0:
            return EMERALD[8]
        return None
    return _paint(fn)


def altar_side():
    def fn(x, y):
        if y in (0, 15):
            return pick(EBON, 0.62 if y == 0 else 0.3, x, y, 0)
        if y in (1, 14):
            return pick(STONE, 0.04, x, y, 0)
        # rune band: small up / down triangles alternating, rows 5..10
        if 5 <= y <= 10:
            cell, lx = x // 4, x % 4
            ly = y - 5
            up = cell % 2 == 0
            row = ly if up else 5 - ly
            half = row * 0.5
            if ly in (0, 5):
                return pick(EBON, 0.5, x, y, 0)
            if abs(lx - 1.5) <= half - 0.3 and 1 <= ly <= 4:
                return pick(EMERALD, 0.35 + 0.05 * row, x, y, 0)
            return pick(STONE, 0.18, x, y, 0.2)
        return _altar_stone(x, y, 7102)
    return _paint(fn)


def altar_bottom():
    return _paint(lambda x, y: _altar_stone(x, y, 7103))


# ===================================================================================== Trian lantern

def lantern(frame=0):
    img = _new()
    flick = [0.0, 0.08, -0.05, 0.04][frame]

    def flame(fx, fy, w, h):
        u = (fx + 0.5) / w - 0.5
        v = (fy + 0.5) / h
        core = 1.0 - abs(u) * 2.2 - (1 - v) * 0.6
        return pick(EMERALD, clamp(0.45 + core * 0.55 + flick), fx, fy + frame, 0.25)

    # body sides: uv (0,2)-(6,9): iron frame with an emerald glass window
    for y in range(2, 9):
        for x in range(0, 6):
            ly = y - 2
            if ly in (0, 6) or x in (0, 5):
                c = pick(IRON, 0.75 if ly == 0 else (0.25 if ly == 6 else 0.5), x, y, 0)
            elif ly == 1:
                c = pick(IRON, 0.35, x, y, 0)
            else:
                c = flame(x - 1, ly - 2, 4, 4)
            img.putpixel((x, y), c)
    # top / bottom: uv (0,9)-(6,15)
    for y in range(9, 15):
        for x in range(0, 6):
            ly = y - 9
            if ly in (0, 5) or x in (0, 5):
                c = pick(IRON, 0.55, x, y, 0)
            else:
                c = pick(IRON, 0.25, x, y, 0) if (x + ly) % 2 else pick(EMERALD, 0.3, x, y, 0)
            img.putpixel((x, y), c)
    # cap sides: uv (1,0)-(5,2): little triangular crown
    for y in range(0, 2):
        for x in range(1, 5):
            img.putpixel((x, y), pick(IRON, 0.7 if y == 0 else 0.45, x, y, 0))
    img.putpixel((2, 0), EMERALD[6])
    img.putpixel((3, 0), EMERALD[6])
    # chain: uv (11,1)-(14,12): alternating links
    for y in range(1, 12):
        for x in range(11, 14):
            link = (y - 1) // 3
            ly = (y - 1) % 3
            if link % 2 == 0:
                if x != 12 or ly != 1:
                    img.putpixel((x, y), pick(IRON, 0.55 if ly == 0 else 0.4, x, y, 0))
            elif x == 12:
                img.putpixel((x, y), pick(IRON, 0.6, x, y, 0))
    return img


def lantern_item():
    img = _new()
    for y in range(16):
        for x in range(16):
            pass
    # hook
    for (x, y) in [(7, 0), (8, 0), (6, 1), (9, 1), (7, 2), (8, 2)]:
        img.putpixel((x, y), IRON[3])
    for y in range(3, 15):
        for x in range(4, 12):
            ly = y - 3
            if ly == 0 and x in (6, 7, 8, 9):
                img.putpixel((x, y), IRON[4])
            elif ly == 1 and 5 <= x <= 10:
                img.putpixel((x, y), IRON[3])
            elif 2 <= ly <= 10:
                if x in (4, 11) or ly in (2, 10):
                    img.putpixel((x, y), IRON[4] if ly == 2 else IRON[2])
                elif x in (5, 10) or ly == 3:
                    img.putpixel((x, y), IRON[1])
                else:
                    u = abs(x - 7.5) / 2.5
                    v = (ly - 4) / 5.0
                    img.putpixel((x, y), pick(EMERALD, clamp(0.95 - u * 0.4 - (1 - v) * 0.35), x, y, 0.2))
            elif ly == 11 and 5 <= x <= 10:
                img.putpixel((x, y), IRON[2])
    return img


# ===================================================================================== chess berry bush

def _bush(stage):
    img = _new()
    seed = 7300 + stage
    height = [7, 10, 13, 14][stage]
    width = [3.0, 5.0, 6.5, 7.0][stage]
    # stems
    stems = [(7, 0.0), (8, 0.0)] if stage == 0 else [(4, -0.25), (8, 0.0), (11, 0.3)]
    for sx, lean in stems:
        for k in range(height - 2):
            y = 15 - k
            x = int(round(sx + lean * k))
            if 0 <= x < 16:
                img.putpixel((x, y), pick(STEM, 0.3 + 0.5 * hash3(x, y, 1, seed), x, y, 0))
    # leaf mass: blobby ellipse above the stems
    cy = 15 - height * 0.55
    for y in range(16):
        for x in range(16):
            dx = (x + 0.5 - 8) / width
            dy = (y + 0.5 - cy) / (height * 0.5)
            r = dx * dx + dy * dy + (hash3(x, y, 2, seed) - 0.5) * 0.55
            if r < 1.0 and y <= 14:
                if hash3(x, y, 3, seed) > (0.82 if stage < 2 else 0.9):
                    continue                                   # gaps so the cross model reads as leaves
                light = 0.75 - dy * 0.25 - dx * 0.15 - r * 0.3
                img.putpixel((x, y), pick(LEAF, light, x, y, 0.35))
    # berries
    if stage >= 2:
        spots = [(4, 6), (10, 5), (7, 9), (12, 10), (3, 11), (9, 12), (6, 4)] if stage == 3 else \
                [(5, 8), (10, 7), (8, 11), (3, 11)]
        for i, (bx, by) in enumerate(spots):
            if stage == 2:
                pal = UNRIPE
            else:
                pal = BERRY_B if i % 2 == 0 else BERRY_W
            for (ox, oy, v) in [(0, 0, 0.55), (1, 0, 0.4), (0, 1, 0.35), (1, 1, 0.2)]:
                img.putpixel((bx + ox, by + oy), pick(pal, v, 0, 0, 0))
            img.putpixel((bx, by), pal[-1] if stage == 3 else pal[-1])   # glint
    return img


# ===================================================================================== JSON

def _b(name):
    return f"{NS}:block/{name}"


def _template(name, rename):
    with open(os.path.join(TEMPLATES, name + ".json"), encoding="utf-8") as fh:
        text = fh.read()
    for a, b in rename:
        text = text.replace(a, b)
    return json.loads(text)


def _brick_set(prefix, full, tex):
    """Stairs / slab / wall for one brick family (prefix 'black_brick' / 'ivory_brick', full 'black_bricks')."""
    files = {}
    t = _b(tex)
    m = files.setdefault
    m(f"models/block/{prefix}_stairs.json", {"parent": "minecraft:block/stairs",
                                             "textures": {"bottom": t, "top": t, "side": t}})
    m(f"models/block/{prefix}_stairs_inner.json", {"parent": "minecraft:block/inner_stairs",
                                                   "textures": {"bottom": t, "top": t, "side": t}})
    m(f"models/block/{prefix}_stairs_outer.json", {"parent": "minecraft:block/outer_stairs",
                                                   "textures": {"bottom": t, "top": t, "side": t}})
    m(f"models/block/{prefix}_slab.json", {"parent": "minecraft:block/slab",
                                           "textures": {"bottom": t, "top": t, "side": t}})
    m(f"models/block/{prefix}_slab_top.json", {"parent": "minecraft:block/slab_top",
                                               "textures": {"bottom": t, "top": t, "side": t}})
    for part in ("post", "side", "side_tall"):
        m(f"models/block/{prefix}_wall_{part}.json", {"parent": f"minecraft:block/template_wall_{part}",
                                                      "textures": {"wall": t}})
    m(f"models/block/{prefix}_wall_inventory.json", {"parent": "minecraft:block/wall_inventory",
                                                     "textures": {"wall": t}})
    ren = [("minecraft:block/stone_brick_", f"{NS}:block/{prefix}_"),
           ("minecraft:block/stone_bricks", f"{NS}:block/{full}")]
    files[f"blockstates/{prefix}_stairs.json"] = _template("stone_brick_stairs", ren)
    files[f"blockstates/{prefix}_slab.json"] = _template("stone_brick_slab", ren)
    files[f"blockstates/{prefix}_wall.json"] = _template("stone_brick_wall", ren)
    for item, model in ((f"{prefix}_stairs", f"{prefix}_stairs"), (f"{prefix}_slab", f"{prefix}_slab"),
                        (f"{prefix}_wall", f"{prefix}_wall_inventory")):
        files[f"items/{item}.json"] = {"model": {"type": "minecraft:model", "model": _b(model)}}
    return files


def generate_textures():
    tex = {
        "textures/block/black_bricks.png": _bricks(EBON, EBON_MORTAR, 7001),
        "textures/block/cracked_black_bricks.png": _bricks(EBON, EBON_MORTAR, 7001, cracked=True),
        "textures/block/ivory_bricks.png": _bricks(IVORY, IVORY_MORTAR, 7002, veins=True),
        "textures/block/trian_altar_top.png": altar_top(),
        "textures/block/trian_altar_top_lit.png": altar_top_lit(),
        "textures/block/trian_altar_side.png": altar_side(),
        "textures/block/trian_altar_bottom.png": altar_bottom(),
        "textures/item/trian_lantern.png": lantern_item(),
    }
    frames = [lantern(f) for f in range(4)]
    strip = _new(16, 64)
    for i, f in enumerate(frames):
        strip.alpha_composite(f, (0, 16 * i))
    tex["textures/block/trian_lantern.png"] = strip
    for age in range(4):
        tex[f"textures/block/chess_berry_bush_stage{age}.png"] = _bush(age)
    meta = {"textures/block/trian_lantern.png.mcmeta": {"animation": {"frametime": 8, "interpolate": True}}}
    return tex, meta


def generate_json():
    files = {}
    for full in ("black_bricks", "cracked_black_bricks", "ivory_bricks"):
        files[f"models/block/{full}.json"] = {"parent": "minecraft:block/cube_all", "textures": {"all": _b(full)}}
        files[f"blockstates/{full}.json"] = {"variants": {"": {"model": _b(full)}}}
        files[f"items/{full}.json"] = {"model": {"type": "minecraft:model", "model": _b(full)}}
    files.update(_brick_set("black_brick", "black_bricks", "black_bricks"))
    files.update(_brick_set("ivory_brick", "ivory_bricks", "ivory_bricks"))

    # Trian altar: cube_bottom_top; lit adds a coplanar emissive overlay on the top face (like grass overlays)
    altar_tex = {"top": _b("trian_altar_top"), "side": _b("trian_altar_side"), "bottom": _b("trian_altar_bottom")}
    files["models/block/trian_altar.json"] = {"parent": "minecraft:block/cube_bottom_top", "textures": altar_tex}
    lit_tex = dict(altar_tex, particle=_b("trian_altar_side"), glow=_b("trian_altar_top_lit"))
    faces = {"down": ("#bottom", "down"), "up": ("#top", "up"), "north": ("#side", "north"),
             "south": ("#side", "south"), "west": ("#side", "west"), "east": ("#side", "east")}
    files["models/block/trian_altar_lit.json"] = {
        "parent": "minecraft:block/block",
        "textures": lit_tex,
        "elements": [
            {"from": [0, 0, 0], "to": [16, 16, 16],
             "faces": {f: {"texture": t, "cullface": c} for f, (t, c) in faces.items()}},
            {"from": [0, 16, 0], "to": [16, 16, 16], "light_emission": 15, "shade": False,
             "faces": {"up": {"texture": "#glow", "cullface": "up"}}},
        ],
    }
    files["blockstates/trian_altar.json"] = {"variants": {"lit=false": {"model": _b("trian_altar")},
                                                         "lit=true": {"model": _b("trian_altar_lit")}}}
    files["items/trian_altar.json"] = {"model": {"type": "minecraft:model", "model": _b("trian_altar")}}

    # Trian lantern: vanilla templates
    files["models/block/trian_lantern.json"] = {"parent": "minecraft:block/template_lantern",
                                                "textures": {"lantern": _b("trian_lantern")}}
    files["models/block/trian_lantern_hanging.json"] = {"parent": "minecraft:block/template_hanging_lantern",
                                                        "textures": {"lantern": _b("trian_lantern")}}
    files["blockstates/trian_lantern.json"] = {"variants": {"hanging=false": {"model": _b("trian_lantern")},
                                                           "hanging=true": {"model": _b("trian_lantern_hanging")}}}
    files["models/item/trian_lantern.json"] = {"parent": "minecraft:item/generated",
                                               "textures": {"layer0": f"{NS}:item/trian_lantern"}}
    files["items/trian_lantern.json"] = {"model": {"type": "minecraft:model", "model": f"{NS}:item/trian_lantern"}}

    # chess berry bush: cross models per age (the bush is planted with chess_berries; no block item)
    for age in range(4):
        files[f"models/block/chess_berry_bush_stage{age}.json"] = {
            "parent": "minecraft:block/cross", "textures": {"cross": _b(f"chess_berry_bush_stage{age}")}}
    files["blockstates/chess_berry_bush.json"] = {"variants": {
        f"age={a}": {"model": _b(f"chess_berry_bush_stage{a}")} for a in range(4)}}
    return files


BLOCK_IDS = ["black_bricks", "black_brick_stairs", "black_brick_slab", "black_brick_wall", "cracked_black_bricks",
             "ivory_bricks", "ivory_brick_stairs", "ivory_brick_slab", "ivory_brick_wall", "trian_altar",
             "trian_lantern", "chess_berry_bush"]
