"""Isometric diorama of the four v5 realm biomes (used by preview_v5.py -> v5_diorama.png).

A 16 x 16 chunk of the broken giant chessboard: four 8 x 8 plateaus at different heights (Зашахматье, Ладьвосье,
Послэнд, Пресенский), each checkered with its light/dark ground in 4 x 4 cells, with its tree, chess-stone
cliffs showing the new ores, and a fresh-water pool in Пресенский. Day and night side by side.
"""
import numpy as np
from PIL import Image, ImageDraw

import preview_v4 as pv4
from texlib import rig

# kind -> (top, side, end-mirror) texture names ("block/<name>.png")
KINDS = {
    "chess_grass": ("chess_grass_block_top", "chess_grass_block_side", True),
    "ivory_grass": ("ivory_grass_block_top", "ivory_grass_block_side", False),
}
LOGS = {"chess_oak_log": "chess_oak", "ivory_birch_log": "ivory_birch", "ebony_pine_log": "ebony_pine",
        "ebony_willow_log": "ebony_willow"}
SEE_THROUGH = ("leaves", "sapling", "water", "fringe")

BIOMES = [  # (x0, z0, height, light ground, dark ground, tree)
    (0, 0, 2, "chess_grass", "chess_dirt", "chess_oak"),
    (8, 0, 4, "rook_stone", "rook_gravel", "ebony_pine"),
    (0, 8, 1, "ivory_sand", "ivory_grass", "ivory_birch"),
    (8, 8, 0, "ebony_mud", "ebony_moss", "ebony_willow"),
]
ORES = ["chess_coal_ore", "chess_iron_ore", "chess_copper_ore", "chess_gold_ore", "chess_redstone_ore",
        "chess_lapis_ore", "chess_diamond_ore", "chess_emerald_ore"]


def _tree(b, kind, x, y, z):
    h = {"chess_oak": 5, "ebony_pine": 7, "ivory_birch": 6, "ebony_willow": 4}[kind]
    for i in range(h):
        b[(x, y + i, z)] = f"{kind}_log"
    leaves = f"{kind}_leaves"
    top = y + h
    if kind == "ebony_pine":
        for i, r in enumerate((2, 2, 1, 1, 0)):
            yy = top - 3 + i
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if abs(dx) + abs(dz) <= r + (1 if r == 2 else 0) and (x + dx, yy, z + dz) not in b:
                        b[(x + dx, yy, z + dz)] = leaves
        return
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for yy in range(top - 2, top + 2):
                d = abs(dx) + abs(dz) + max(0, yy - top) * 2
                if d <= 3 and not (abs(dx) == 2 and abs(dz) == 2) and (x + dx, yy, z + dz) not in b:
                    b[(x + dx, yy, z + dz)] = leaves
    if kind == "ebony_willow":
        # drooping curtains below the canopy rim (fringe planes hang under the lowest leaves)
        for dx, dz in ((-2, 0), (2, 0), (0, -2), (0, 2), (-1, -2), (2, 1)):
            for yy in range(top - 4, top - 2):
                if (x + dx, yy, z + dz) not in b:
                    b[(x + dx, yy, z + dz)] = leaves


def diorama():
    b = {}
    for (x0, z0, h, light, dark, tree) in BIOMES:
        for x in range(x0, x0 + 8):
            for z in range(z0, z0 + 8):
                for y in range(-3, h):
                    b[(x, y, z)] = "chess_stone"
                lit = ((x // 4) + (z // 4)) % 2 == 0
                b[(x, h, z)] = light if lit else dark
                if light == "chess_grass" and not lit:
                    b[(x, h, z)] = "chess_grass"         # Зашахматье: checkered grass + dirt cells read as grass
                    b[(x, h, z)] = "chess_dirt" if (x + z) % 2 == 0 else "chess_grass"
        _tree(b, tree, x0 + 3, h + 1, z0 + 3)
    # Пресенский pool
    for x in range(12, 15):
        for z in range(12, 15):
            b[(x, 0, z)] = "water"
    # ores in the cliff faces (visible south/east sides)
    for i, ore in enumerate(ORES):
        b[(8 + i % 8, -1 - (i // 8), 15)] = ore
        b[(15, -1 - (i % 2), 8 + i)] = ore
    b[(15, 1, 2)] = "chess_redstone_ore_lit"
    b[(15, 2, 5)] = "chess_diamond_ore"
    return b


def render(blocks, night=1.0):
    S_old = pv4.S
    pv4.S = 22
    size, origin = (900, 760), (450, 200)
    canvas = np.zeros((size[1], size[0], 4), dtype=np.float32)
    canvas[...] = (18, 16, 26, 255) if night < 1 else (150, 160, 190, 255)
    ox, oy = origin
    cache = {}

    def T(n):
        if n not in cache:
            cache[n] = pv4.load(f"block/{n}.png")
        return cache[n]

    def faces(kind):
        if kind in KINDS:
            t, s, m = KINDS[kind]
            return T(t), T(s), T(s), m
        if kind in LOGS:
            return T(f"{kind}_top"), T(kind), T(kind), False
        if kind == "water":
            w = Image.new("RGBA", (16, 16), (40, 70, 110, 170))
            return w, w, w, False
        t = T(kind)
        return t, t, t, False

    def see(k):
        return k is None or any(s in k for s in SEE_THROUGH)

    order = sorted(blocks.items(), key=lambda kv: (kv[0][0] + kv[0][2] + kv[0][1], kv[0][1]))
    for (x, y, z), kind in order:
        top, south, east, mir = faces(kind)
        if kind.endswith("leaves") and kind.startswith("ebony_willow") and blocks.get((x, y - 1, z)) is None:
            fr = T("ebony_willow_leaves_fringe").crop((0, 0, 16, 8))
            pv4._face(canvas, fr, (x, y, z + 0.5), (1, 0, 0), (0, -0.5, 0), 0.85 * night, ox, oy)
        if see(blocks.get((x, y + 1, z))):
            pv4._face(canvas, top, (x, y + 1, z), (1, 0, 0), (0, 0, 1), 1.0 * night, ox, oy)
        if see(blocks.get((x, y, z + 1))):
            pv4._face(canvas, south, (x, y + 1, z + 1), (1, 0, 0), (0, -1, 0), 0.8 * night, ox, oy)
        if see(blocks.get((x + 1, y, z))):
            pv4._face(canvas, east, (x + 1, y + 1, z + 1), (0, 0, -1), (0, -1, 0), 0.62 * night, ox, oy, mirror=mir)
    pv4.S = S_old
    return Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8), "RGBA")


def diorama_sheet():
    b = diorama()
    day = render(b, 1.0)
    night = render(b, 0.4)
    for img, label in ((day, "v5 realm biomes - day"), (night, "night")):
        ImageDraw.Draw(img).text((8, 6), label, fill=(255, 255, 255, 255))
    return rig.sheet([day, night], cols=2)
