"""v4 Chess Oak wood set (ARCHITECTURE §29): textures + blockstates/models/item definitions.

Look: ebony-black bark broken into a checkerboard of plates (black plates and weathered ivory plates) with deep
furrows; the end grain is a *polar* chessboard (growth rings x sectors) inside a bark rim; stripped wood is
polished ebony with ivory grain bands; planks are alternating black/ivory boards laid out like a chessboard
(8 x 4 px boards, so the pattern continues across blocks); leaves are dark violet-green with ivory flecks
(untinted: no tintindex); the door has a rook-shaped window and a checker inlay panel; the trapdoor is a lattice
whose dark squares are cut out.

Blockstates are the vanilla oak ones (tools/textures/templates/oak_blockstates, copied from 1.21.11) with the
model ids renamed, so every vanilla property combination is covered exactly.
"""
import json
import math
import os

from PIL import Image

from .blocks import pfbm
from .pixel import clamp, from_map, hash3, hexc, mix, pick, ramp, shade

NS = "thechesspeadoor"
TEMPLATES = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "templates", "oak_blockstates")

EBONY = ramp("#040305", "#09070b", "#100d13", "#18141c", "#211b27", "#2b2433", "#372e41", "#463b52")
BONE = ramp("#3a342b", "#4f473b", "#665d4d", "#7f7560", "#988d75", "#b0a58a", "#c8bea2", "#ddd4ba")
IVORY = ramp("#6a6050", "#8a806a", "#a89e85", "#c4ba9f", "#dcd3b9", "#eee7d2", "#faf6ea")
WOOD_D = ramp("#0a070a", "#120d12", "#1b141a", "#251b24", "#30232f", "#3d2c3b", "#4c3749")
LEAF = ramp("#07080a", "#0d1110", "#141a17", "#1b241f", "#232d2b", "#2d3536", "#3a3f46", "#4a4a5a")
LEAF_V = ramp("#140c1e", "#1f1230", "#2c1a44", "#3b2558", "#4d326e")
VIOLET = hexc("#8f46d4")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


# =============================================================================== bark

def _plate(x, y):
    """Which bark plate (column, row) a pixel belongs to and whether it sits on a furrow."""
    # columns 4 px wide whose borders wander by a pixel along y; rows 4 px tall with ragged borders
    c = (x // 4) % 4
    r = (y // 8) % 2
    # furrows: the column seam, wandering one pixel sideways now and then; ragged row seams
    seam = x % 4 == 0
    if hash3(c, y, 1, 2101) > 0.8:
        seam = x % 4 == 1
    furrow_v = seam
    furrow_h = (y % 8 == 0) and hash3(x, y // 8, 2, 2103) > 0.3
    return c, r, furrow_v, furrow_h


def bark():
    img = _new()
    for y in range(16):
        for x in range(16):
            c, r, fv, fh = _plate(x, y)
            ivory = (c + r) % 2 == 0
            # vertical grain inside the plate
            grain = pfbm(x, y, 2104, base=8, octaves=2, sx=1.0, sy=0.25)
            v = 0.5 + (grain - 0.5) * 0.7
            lx = x % 4
            if lx == 1:
                v += 0.14                                  # lit left edge of the plate
            elif lx == 3:
                v -= 0.12
            if hash3(x, y // 3, 6, 2108) > 0.85:
                v -= 0.35                                  # fine vertical fissures in the plate
            if ivory:
                col = pick(BONE, v - 0.05, x, y, 0.3)
                if hash3(x, y, 3, 2105) > 0.93:
                    col = pick(IVORY, 0.4, x, y, 0)        # flaking pale spots
            else:
                col = pick(EBONY, v + 0.15, x, y, 0.3)
                if hash3(x, y, 4, 2106) > 0.93:
                    col = mix(col, VIOLET, 0.25)           # violet sheen on the black plates
            if fv or fh:
                col = EBONY[0] if hash3(x, y, 5, 2107) > 0.3 else EBONY[1]
            img.putpixel((x, y), col)
    return img


def _polar(x, y, rings=2.0, sectors=8, twist=0.0):
    dx, dy = x + 0.5 - 8.0, y + 0.5 - 8.0
    d = 0.55 * max(abs(dx), abs(dy)) + 0.45 * math.hypot(dx, dy)    # squarish rings, like vanilla logs
    a = math.atan2(dy, dx) + twist * d
    ring = int(d // rings)
    sec = int(math.floor((a / (2 * math.pi) + 0.5) * sectors + 0.5))
    return d, ring, sec


def log_top(stripped=False):
    img = _new()
    for y in range(16):
        for x in range(16):
            d, ring, sec = _polar(x, y, 2.0, 8, 0.05)
            fine = 0.5 + 0.5 * math.cos(d * math.pi * 1.0)          # fine growth rings
            if d < 1.3:
                col = IVORY[5]                                       # the pith: an ivory dot
            else:
                ivory = (ring + sec) % 2 == 0
                v = 0.45 + 0.18 * fine + (hash3(x, y, 1, 2201) - 0.5) * 0.12
                col = pick(IVORY if ivory else WOOD_D, v + (0.0 if ivory else 0.15), x, y, 0.0)
            edge = d > 6.6
            if not stripped:
                if edge:
                    c, r, fv, fh = _plate((x * 3) % 16, (y * 3) % 16)
                    col = pick(EBONY, 0.35 + (hash3(x, y, 2, 2202) - 0.5) * 0.4, x, y, 0.3)
                    if (x + y) % 5 == 0:
                        col = BONE[2]
                elif d > 6.0:
                    col = EBONY[0]                                   # cambium line
            else:
                if d > 7.2:
                    col = pick(WOOD_D, 0.75, x, y, 0)                # lighter sapwood rim
                elif d > 6.6:
                    col = WOOD_D[1]
            img.putpixel((x, y), col)
    return img


def stripped_side():
    img = _new()
    for y in range(16):
        for x in range(16):
            band = ((x // 4) + (y // 8)) % 2                         # 4 x 8 checker of grain bands
            grain = pfbm(x, y, 2301, base=8, octaves=2, sx=1.0, sy=0.2)
            v = 0.5 + (grain - 0.5) * 0.9
            lx = x % 4
            v += 0.12 if lx == 0 else -0.08 if lx == 3 else 0.0
            if band == 0:
                col = pick(IVORY, v - 0.08, x, y, 0.25)
            else:
                col = pick(WOOD_D, v + 0.2, x, y, 0.25)
            if hash3(x, y // 3, 1, 2302) > 0.94:
                col = shade(col, 0.7)                                # knots / pores
            img.putpixel((x, y), col)
    return img


# =============================================================================== planks

def planks():
    img = _new()
    for y in range(16):
        for x in range(16):
            row, seg = y // 4, x // 8
            ivory = (row + seg) % 2 == 0
            ly, lx = y % 4, x % 8
            grain = pfbm(x, y, 2401 + row * 7, base=8, octaves=2, sx=0.25, sy=1.0)
            v = 0.55 + (grain - 0.5) * 0.55
            if ly == 0:
                v += 0.12                                            # lit upper edge of the board
            elif ly == 3:
                v -= 0.3                                             # gap shadow
            if lx == 7:
                v -= 0.22                                            # board end joint
            elif lx == 0:
                v += 0.05
            col = pick(IVORY if ivory else WOOD_D, v + (0.0 if ivory else 0.15), x, y, 0.25)
            if ly == 3:
                col = mix(col, EBONY[0], 0.55)
            # nails at the board ends
            if ly == 1 and lx == 1 and hash3(row, seg, lx, 2402) > 0.4:
                col = mix(col, hexc("#3a3346") if ivory else hexc("#6a6080"), 0.6)
            img.putpixel((x, y), col)
    return img


# =============================================================================== leaves & sapling

def leaves():
    img = _new()
    for y in range(16):
        for x in range(16):
            n = pfbm(x, y, 2501, base=4, octaves=2)
            h = hash3(x, y, 1, 2502)
            # transparent holes between leaf clusters (like vanilla, ~20 %)
            hole = n < 0.34 and h > 0.35 or h > 0.965
            v = 0.3 + (n - 0.3) * 1.3 + (hash3(x, y, 2, 2503) - 0.5) * 0.35
            col = pick(LEAF, v, x, y, 0.4)
            vio = pfbm(x, y, 2504, base=2, octaves=2)
            if vio > 0.55:
                col = mix(col, pick(LEAF_V, v + 0.2, x, y, 0.3), clamp((vio - 0.55) * 4.0))
            # leaf highlights: a lit top-left pixel above a darker one
            if hash3(x, y, 3, 2505) > 0.9 and v > 0.5:
                col = shade(col, 1.15)
            if hash3(x, y, 4, 2506) > 0.975 and not hole:
                col = IVORY[4] if hash3(x, y, 5, 2507) > 0.4 else IVORY[2]      # ivory flecks
            if hole:
                # fast graphics renders leaves opaque: keep a dark leaf colour in the RGB of the holes
                img.putpixel((x, y), LEAF[0][:3] + (0,))
            else:
                img.putpixel((x, y), col)
    return img


SAPLING = [
    "................",
    "......I.........",
    ".....ivI.L......",
    "....LlvlLlL.....",
    "...LlVlLlVlL....",
    "...lLlLIlLl..I..",
    "....l.LlLl..LvL.",
    ".......kL..LlVlL",
    "..LvL..kI.LlLlL.",
    ".LlVlL.Ik.Ll.l..",
    "..LlLlLkI.k.....",
    "...l.l.kIk......",
    ".......Ik.......",
    ".......kI.......",
    ".......Ik.......",
    "......kIkk......",
]
SAPLING_PAL = {"I": IVORY[4], "i": IVORY[1], "k": EBONY[2], "L": LEAF[5], "l": LEAF[3], "V": hexc("#5a3d80"),
               "v": LEAF_V[3]}


def sapling():
    return from_map(SAPLING, SAPLING_PAL)


# =============================================================================== door / trapdoor

FRAME = EBONY


def _frame_px(x, y, x0, y0, x1, y1):
    """Bevelled ebony frame pixel colour."""
    v = 0.55
    if x == x0 or y == y0:
        v = 0.75
    elif x == x1 or y == y1:
        v = 0.25
    return pick(EBONY, v + (hash3(x, y, 1, 2601) - 0.5) * 0.15, x, y, 0)


ROOK_WINDOW = [      # 10 x 9: '#' glass opening, 'm' mullion (ivory)
    "##..##..##",
    "##..##..##",
    "####m#####",
    "mmmmmmmmmm",
    "####m#####",
    "####m#####",
    "####m#####",
    "##########",
]


def door_top():
    img = _new()
    for y in range(16):
        for x in range(16):
            col = _door_wood(x, y)
            img.putpixel((x, y), col)
    # rook-shaped window (cut out), with an ivory mullion cross and a bevelled ivory rim
    ox, oy = 3, 3
    open_px = set()
    for j, row in enumerate(ROOK_WINDOW):
        for i, ch in enumerate(row):
            if ch == "#":
                open_px.add((ox + i, oy + j))
            elif ch == "m":
                img.putpixel((ox + i, oy + j), IVORY[4] if (i + j) % 2 else IVORY[3])
    for (x, y) in open_px:
        img.putpixel((x, y), (0, 0, 0, 0))
    for (x, y) in open_px:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            k = (x + dx, y + dy)
            if k not in open_px and 0 <= k[0] < 16 and 0 <= k[1] < 16 and img.getpixel(k)[3] and \
                    not (ox <= k[0] < ox + 10 and oy <= k[1] < oy + len(ROOK_WINDOW) and ROOK_WINDOW[k[1] - oy][k[0] - ox] == "m"):
                img.putpixel(k, IVORY[5] if dy > 0 or dx > 0 else IVORY[2])
    # small checker band under the window
    for x in range(3, 13):
        img.putpixel((x, 14), IVORY[4] if x % 2 else EBONY[1])
    return img


def _door_wood(x, y):
    """Door leaf: ebony boards with a bevelled outer frame (2 px)."""
    if x <= 1 or x >= 14 or y <= 1:
        v = 0.62 if (x == 0 or y == 0) else 0.3 if x == 15 else 0.48
        return pick(EBONY, v + (hash3(x, y, 1, 2602) - 0.5) * 0.12 + 0.15, x, y, 0)
    grain = pfbm(x, y, 2603, base=8, octaves=2, sx=1.0, sy=0.25)
    v = 0.5 + (grain - 0.5) * 0.6 + (0.1 if x % 4 == 2 else -0.08 if x % 4 == 1 else 0.0)
    return pick(WOOD_D, v + 0.1, x, y, 0.25)


def door_bottom():
    img = _new()
    for y in range(16):
        for x in range(16):
            col = _door_wood(x, y)
            if y >= 14:
                col = pick(EBONY, 0.6 if y == 14 else 0.3, x, y, 0)
            # checker inlay panel 12 x 12 (3 px squares) at (2..13, 2..13), bevelled
            if 2 <= x <= 13 and 2 <= y <= 13:
                i, j = (x - 2) // 3, (y - 2) // 3
                lx, ly = (x - 2) % 3, (y - 2) % 3
                ivory = (i + j) % 2 == 0
                v = 0.6 + (0.18 if lx == 0 or ly == 0 else -0.18 if lx == 2 or ly == 2 else 0.0)
                col = pick(IVORY if ivory else EBONY, v + (0 if ivory else 0.1), x, y, 0)
            if x in (1, 14) and 1 <= y <= 14 or y in (1, 14) and 1 <= x <= 14:
                col = pick(EBONY, 0.15, x, y, 0)                       # panel groove
            img.putpixel((x, y), col)
    # brass-ivory knob (the model mirrors the door for the other hinge)
    img.putpixel((13, 0), IVORY[5])
    img.putpixel((13, 1), IVORY[2])
    img.putpixel((12, 0), EBONY[0])
    return img


def trapdoor():
    img = _new()
    for y in range(16):
        for x in range(16):
            if x <= 1 or x >= 14 or y <= 1 or y >= 14:
                v = 0.7 if (x == 0 or y == 0) else 0.22 if (x == 15 or y == 15) else 0.5
                col = pick(EBONY, v + (hash3(x, y, 1, 2701) - 0.5) * 0.12 + 0.1, x, y, 0)
                if (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
                    col = IVORY[5]                                     # ivory pegs
                img.putpixel((x, y), col)
                continue
            i, j = (x - 2) // 3, (y - 2) // 3
            lx, ly = (x - 2) % 3, (y - 2) % 3
            if (i + j) % 2 == 1:
                # dark squares are cut out, except the lattice ribs through the middle
                if x in (7, 8) or y in (7, 8):
                    img.putpixel((x, y), pick(EBONY, 0.45, x, y, 0))
                else:
                    img.putpixel((x, y), (0, 0, 0, 0))
                continue
            v = 0.62 + (0.18 if lx == 0 or ly == 0 else -0.2 if lx == 2 or ly == 2 else 0.0)
            img.putpixel((x, y), pick(IVORY, v + (hash3(x, y, 2, 2702) - 0.5) * 0.08, x, y, 0))
    return img


DOOR_ITEM = [
    "....oooooooo....",
    "....oEeeeeeEo...",
    "....oeI#I#Ie....",
    "....oe#####e....",
    "....oeIII##e....",
    "....oe#I###e....",
    "....oeIIIIIe....",
    "....oeeeeeee....",
    "....oeIkIkIe....",
    "....oekIkIke....",
    "....oeIkIkIc....",
    "....oekIkIke....",
    "....oeIkIkIe....",
    "....oekIkIke....",
    "....oeeeeeee....",
    "....oooooooo....",
]


def door_item():
    pal = {"o": EBONY[0], "E": EBONY[6], "e": EBONY[4], "I": IVORY[4], "k": EBONY[1], "#": hexc("#3b2a55"),
           "c": IVORY[6]}
    img = from_map(DOOR_ITEM, pal)
    # glass panes of the window: cut out like the block (a peek through the rook window)
    for y in range(16):
        for x in range(16):
            if DOOR_ITEM[y][x] == "#":
                img.putpixel((x, y), hexc("#5e4a7e")[:3] + (150,))
    return img


# =============================================================================== json

def _b(n):
    return f"{NS}:block/{n}"


def _parented(parent, **tex):
    return {"parent": f"minecraft:block/{parent}", "textures": {k: _b(v) for k, v in tex.items()}}


def _models():
    P = "chess_oak_planks"
    m = {
        "chess_oak_log": _parented("cube_column", end="chess_oak_log_top", side="chess_oak_log"),
        "chess_oak_log_horizontal": _parented("cube_column_horizontal", end="chess_oak_log_top", side="chess_oak_log"),
        "chess_oak_wood": _parented("cube_column", end="chess_oak_log", side="chess_oak_log"),
        "stripped_chess_oak_log": _parented("cube_column", end="stripped_chess_oak_log_top",
                                            side="stripped_chess_oak_log"),
        "stripped_chess_oak_log_horizontal": _parented("cube_column_horizontal", end="stripped_chess_oak_log_top",
                                                       side="stripped_chess_oak_log"),
        "stripped_chess_oak_wood": _parented("cube_column", end="stripped_chess_oak_log", side="stripped_chess_oak_log"),
        "chess_oak_planks": _parented("cube_all", all=P),
        "chess_oak_sapling": _parented("cross", cross="chess_oak_sapling"),
        "chess_oak_slab": _parented("slab", bottom=P, side=P, top=P),
        "chess_oak_slab_top": _parented("slab_top", bottom=P, side=P, top=P),
        "chess_oak_stairs": _parented("stairs", bottom=P, side=P, top=P),
        "chess_oak_stairs_inner": _parented("inner_stairs", bottom=P, side=P, top=P),
        "chess_oak_stairs_outer": _parented("outer_stairs", bottom=P, side=P, top=P),
        "chess_oak_fence_post": _parented("fence_post", texture=P),
        "chess_oak_fence_side": _parented("fence_side", texture=P),
        "chess_oak_fence_inventory": _parented("fence_inventory", texture=P),
        "chess_oak_fence_gate": _parented("template_fence_gate", texture=P),
        "chess_oak_fence_gate_open": _parented("template_fence_gate_open", texture=P),
        "chess_oak_fence_gate_wall": _parented("template_fence_gate_wall", texture=P),
        "chess_oak_fence_gate_wall_open": _parented("template_fence_gate_wall_open", texture=P),
        "chess_oak_button": _parented("button", texture=P),
        "chess_oak_button_pressed": _parented("button_pressed", texture=P),
        "chess_oak_button_inventory": _parented("button_inventory", texture=P),
        "chess_oak_pressure_plate": _parented("pressure_plate_up", texture=P),
        "chess_oak_pressure_plate_down": _parented("pressure_plate_down", texture=P),
        "chess_oak_trapdoor_bottom": _parented("template_trapdoor_bottom", texture="chess_oak_trapdoor"),
        "chess_oak_trapdoor_top": _parented("template_trapdoor_top", texture="chess_oak_trapdoor"),
        "chess_oak_trapdoor_open": _parented("template_trapdoor_open", texture="chess_oak_trapdoor"),
    }
    for half in ("bottom", "top"):
        for hinge in ("left", "right"):
            for op in ("", "_open"):
                m[f"chess_oak_door_{half}_{hinge}{op}"] = _parented(f"door_{half}_{hinge}{op}",
                                                                   bottom="chess_oak_door_bottom",
                                                                   top="chess_oak_door_top")
    # leaves: vanilla block/leaves geometry without tintindex (the colours are baked into the texture)
    m["chess_oak_leaves"] = {"parent": "minecraft:block/block",
                             "textures": {"particle": _b("chess_oak_leaves"), "all": _b("chess_oak_leaves")},
                             "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                                 d: {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": d}
                                 for d in ("down", "up", "north", "south", "west", "east")}}]}
    return m


def _blockstates():
    out = {}
    for fname in sorted(os.listdir(TEMPLATES)):
        src = open(os.path.join(TEMPLATES, fname), encoding="utf-8").read()
        src = src.replace("minecraft:block/stripped_oak_", f"{NS}:block/stripped_chess_oak_")
        src = src.replace("minecraft:block/oak_", f"{NS}:block/chess_oak_")
        if "minecraft:block/" in src:
            raise ValueError(f"unconverted model id in {fname}")
        name = fname.replace("oak_", "chess_oak_", 1) if not fname.startswith("stripped_") else \
            fname.replace("stripped_oak_", "stripped_chess_oak_")
        out[name[:-5]] = json.loads(src)
    out["chess_oak_leaves"] = {"variants": {"": {"model": _b("chess_oak_leaves")}}}
    out["chess_oak_sapling"] = {"variants": {"": {"model": _b("chess_oak_sapling")}}}
    return out


ITEMS = {
    "chess_oak_log": "block/chess_oak_log", "chess_oak_wood": "block/chess_oak_wood",
    "stripped_chess_oak_log": "block/stripped_chess_oak_log", "stripped_chess_oak_wood": "block/stripped_chess_oak_wood",
    "chess_oak_planks": "block/chess_oak_planks", "chess_oak_leaves": "block/chess_oak_leaves",
    "chess_oak_sapling": "item/chess_oak_sapling", "chess_oak_stairs": "block/chess_oak_stairs",
    "chess_oak_slab": "block/chess_oak_slab", "chess_oak_fence": "block/chess_oak_fence_inventory",
    "chess_oak_fence_gate": "block/chess_oak_fence_gate", "chess_oak_door": "item/chess_oak_door",
    "chess_oak_trapdoor": "block/chess_oak_trapdoor_bottom", "chess_oak_button": "block/chess_oak_button_inventory",
    "chess_oak_pressure_plate": "block/chess_oak_pressure_plate",
}


def generate_textures():
    return {
        "textures/block/chess_oak_log.png": bark(),
        "textures/block/chess_oak_log_top.png": log_top(),
        "textures/block/stripped_chess_oak_log.png": stripped_side(),
        "textures/block/stripped_chess_oak_log_top.png": log_top(stripped=True),
        "textures/block/chess_oak_planks.png": planks(),
        "textures/block/chess_oak_leaves.png": leaves(),
        "textures/block/chess_oak_sapling.png": sapling(),
        "textures/block/chess_oak_door_top.png": door_top(),
        "textures/block/chess_oak_door_bottom.png": door_bottom(),
        "textures/block/chess_oak_trapdoor.png": trapdoor(),
        "textures/item/chess_oak_door.png": door_item(),
    }


def generate_json():
    files = {}
    for name, m in _models().items():
        files[f"models/block/{name}.json"] = m
    for name, s in _blockstates().items():
        files[f"blockstates/{name}.json"] = s
    files["models/item/chess_oak_sapling.json"] = {"parent": "minecraft:item/generated",
                                                   "textures": {"layer0": _b("chess_oak_sapling")}}
    files["models/item/chess_oak_door.json"] = {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": f"{NS}:item/chess_oak_door"}}
    for item, model in ITEMS.items():
        files[f"items/{item}.json"] = {"model": {"type": "minecraft:model", "model": f"{NS}:{model}"}}
    return files
