"""v8 block + item art (ARCHITECTURE.md §50/§51/§57).

mine_flag (block, `facing` north/south/east/west; cutout, not a full cube)
    A slim ebony post with iron bands and a gold finial, planted at the back of a small chessboard plinth (2x2 ivory /
    ebony squares); a white pennant flies FORWARD, i.e. towards `facing` = the direction the miners dig. The pennant
    shows a crossed-pickaxe emblem on a dark chess square and has a swallow tail; it ripples (4-frame animation).
    Base model (facing north = pennant pointing to -z):
        plinth   [5,0,10] - [11,1,16]       chessboard top
        post     [7,1,12] - [9,15,14]
        finial   [6.5,14.5,11.5] - [9.5,16,14.5]
        pennant  plane x = 8, z 0..12, y 6..15 (both sides drawn; the hoist sits against the post)
    blockstate: facing=north y0, east y90, south y180, west y270.
    Suggested outline/collision shape for the Code side: Block.box(5, 0, 0, 11, 16, 16) rotated, or simply
    Block.box(4, 0, 4, 12, 16, 12) (no collision needed).
    textures/block/mine_flag_pole.png (post, plinth, finial), textures/block/mine_flag_pennant.png (16x64, 4 frames)
    textures/item/mine_flag.png (inventory sprite).

black_crown (item) with the `thechesspeadoor:crown_castle` component (§51): a "claimed" variant sprite with a
    shimmering light sweep over the gold and glowing rubies (8-frame animated item texture), chosen by the item
    definition condition `minecraft:has_component`.
"""
import math

from PIL import Image

from .pixel import from_map, hash3, hexc, mix, pick, ramp
from . import v7_items

NS = "thechesspeadoor"

EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a")
IVORY = ramp("#7d7464", "#988f7c", "#b2a993", "#c9c1aa", "#ddd6c0", "#ebe5d2", "#f7f3e7")
GOLD = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4")
IRON = ramp("#33333c", "#4c4c57", "#6b6b78", "#8f8f9c", "#b5b5c0")
CLOTH = ramp("#7c776c", "#9e998e", "#bdb8ad", "#d6d2c8", "#e9e6de", "#f6f4ef", "#ffffff")
HANDLE = ramp("#6a4423", "#9a6a3a", "#c89a5e")
PICK = ramp("#8a90a0", "#c3c8d4", "#f2f4f8")

# pennant 12x9 (u 0..11, v 0..8): h = hem with ties, w = cloth, K = dark chess square, p = pick head, s = handle,
# '.' = cut away (swallow tail / taper)
PENNANT = [
    "hwwwwwwwwww.",
    "hwKKpppKKwww",
    "hwKpKKKpKwww",
    "hwpKsKsKpww.",
    "hwpKKsKKpw..",
    "hwKKsKsKKww.",
    "hwKsKKKsKwww",
    "hwsKKKKKswww",
    "hwwwwwwwwww.",
]


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def pennant_frame(f):
    img = _new()
    for j, row in enumerate(PENNANT):
        for i, ch in enumerate(row):
            if ch == ".":
                continue
            # travelling ripple: brighter crests / darker troughs moving towards the tip, stronger at the free end
            phase = i * 0.75 - f * (math.pi / 2) + j * 0.12
            ripple = math.sin(phase) * (0.05 + 0.012 * i)
            if ch == "w":
                v = 0.78 + ripple - (0.07 if j in (0, 8) else 0.0)
                v += (hash3(i, j, 1, 8101) - 0.5) * 0.04
                c = pick(CLOTH, v, i, j, 0.2)
            elif ch == "h":
                c = pick(CLOTH, 0.45 + ripple, i, j, 0.0) if j % 3 else pick(GOLD, 0.45, 0, 0, 0)  # gold ties
            elif ch == "K":
                c = pick(EBONY, 0.4 + ripple * 0.8, i, j, 0.0)
            elif ch == "p":
                c = pick(PICK, 0.6 + ripple * 1.5 + (0.3 if j <= 2 else 0.0), i, j, 0.0)
            else:  # handle
                c = pick(HANDLE, 0.6 + ripple, i, j, 0.0)
            img.putpixel((i, j), c)
    return img


def pole_texture():
    img = _new()
    # post sides: u 0..1, v 1..14 (14 tall): ebony with a lit left column, two iron bands
    for y in range(0, 15):
        for x in range(0, 2):
            band = y in (3, 4, 10)
            if band:
                c = pick(IRON, 0.75 - 0.25 * x - (0.2 if y == 4 else 0.0), x, y, 0.0)
            else:
                v = 0.55 - 0.2 * x + (hash3(x, y, 2, 8102) - 0.5) * 0.15
                c = pick(EBONY, v + 0.15, x, y, 0.2)
            img.putpixel((x, y), c)
    # finial sides u 4..6 v 0..1, top u 4..6 v 2..4
    for y in range(0, 2):
        for x in range(4, 7):
            img.putpixel((x, y), pick(GOLD, 0.8 - 0.2 * y - 0.12 * (x - 4), x, y, 0.0))
    for y in range(2, 5):
        for x in range(4, 7):
            img.putpixel((x, y), GOLD[6] if (x, y) == (5, 3) else pick(GOLD, 0.7, x, y, 0.0))
    # plinth top u 8..13 v 0..5: 2x2 board of 3 px squares with a thin gold rim
    for y in range(0, 6):
        for x in range(8, 14):
            lx, ly = x - 8, y
            light = ((lx // 3) + (ly // 3)) % 2 == 0
            v = 0.62 + (hash3(x, y, 3, 8103) - 0.5) * 0.1
            c = pick(IVORY, v, x, y, 0.2) if light else pick(EBONY, 0.5, x, y, 0.2)
            if lx in (0, 5) or ly in (0, 5):
                c = mix(c, GOLD[3], 0.45)
            img.putpixel((x, y), c)
    # plinth sides u 8..13 v 7: alternating squares again, gold bottom line
    for x in range(8, 14):
        light = ((x - 8) // 3) % 2 == 0
        img.putpixel((x, 7), pick(IVORY, 0.45, x, 7, 0.0) if light else pick(EBONY, 0.35, x, 7, 0.0))
    return img


ITEM_MAP = [
    "....Z...........",
    "...ZYZ..........",
    "....y...........",
    "....eWWWWWWWWWW.",
    "....eWppKKKppWWW",
    "....EWKpsKspKWW.",
    "....eWKKKsKKKW..",
    "....eWKKsKsKKWW.",
    "....eWKsKKKsKWWW",
    "....eWWWWWWWWWW.",
    "....s...........",
    "....E...........",
    "....e...........",
    ".IIkkIIkk.......",
    ".kkIIkkII.......",
    ".oooooooo.......",
]


def item_sprite():
    pal = {
        "Z": GOLD[6], "Y": GOLD[4], "y": GOLD[2],
        "e": EBONY[3], "E": IRON[3], "s": IRON[2],
        "W": CLOTH[5], "K": EBONY[2], "p": PICK[2],
        "I": IVORY[5], "k": EBONY[3], "o": hexc("#0b0910"),
    }
    img = from_map(ITEM_MAP, pal)
    # outline the pennant and give it a soft shade on the lower half
    for y in range(3, 10):
        for x in range(5, 16):
            c = img.getpixel((x, y))
            if c[3] and c[:3] == pal["W"][:3] and y >= 7:
                img.putpixel((x, y), CLOTH[3])
    return img


# ------------------------------------------------------------------------------------------ claimed crown

def crown_castle_frames(n=8):
    """The black crown sprite with a light sweep crossing the gold and pulsing rubies (n frames)."""
    base = from_map([r.replace(" ", ".") for r in v7_items.MAPS["black_crown"]], dict(v7_items.BASE))
    frames = []
    for f in range(n):
        img = base.copy()
        sweep = -6 + f * 3.2                                 # diagonal band position
        pulse = 0.5 + 0.5 * math.sin(f / n * 2 * math.pi)
        for y in range(16):
            for x in range(16):
                c = img.getpixel((x, y))
                if c[3] == 0:
                    continue
                rgb = c[:3]
                d = abs((x + y * 0.6) - sweep - 6)
                if d < 1.6 and rgb != v7_items.OUT[:3]:
                    k = 0.65 if d < 0.8 else 0.35
                    img.putpixel((x, y), mix(c, (255, 250, 225, 255), k))
                if rgb in (v7_items.BASE["r"][:3], v7_items.BASE["R"][:3]):
                    img.putpixel((x, y), mix(c, (255, 170, 160, 255), 0.25 + 0.5 * pulse))
        # a twinkle star above the centre spike on the bright frames
        if f in (2, 3):
            for (sx, sy, a) in ((7, 1, 1.0), (6, 1, 0.5), (8, 1, 0.5), (7, 0, 0.5), (7, 2, 0.5)):
                img.putpixel((sx, sy), mix((255, 244, 196, 255), (255, 255, 255, 255), 0.5) if a == 1.0
                             else (251, 224, 124, 200))
        frames.append(img)
    strip = Image.new("RGBA", (16, 16 * n), (0, 0, 0, 0))
    for k, fr in enumerate(frames):
        strip.alpha_composite(fr, (0, 16 * k))
    return strip


def generate_textures():
    tex = {
        "textures/block/mine_flag_pole.png": pole_texture(),
        "textures/item/mine_flag.png": item_sprite(),
        "textures/item/black_crown_castle.png": crown_castle_frames(),
    }
    strip = _new(16, 64)
    for f in range(4):
        strip.alpha_composite(pennant_frame(f), (0, 16 * f))
    tex["textures/block/mine_flag_pennant.png"] = strip
    meta = {
        "textures/block/mine_flag_pennant.png.mcmeta": {"animation": {"frametime": 5, "interpolate": True}},
        "textures/item/black_crown_castle.png.mcmeta": {"animation": {"frametime": 3, "frames": [
            {"index": 0, "time": 30}, 1, 2, 3, 4, 5, 6, 7]}},
    }
    return tex, meta


def _faces(uv_side, tex, uv_top=None, uv_bottom=None, cull_down=False):
    f = {d: {"uv": uv_side, "texture": tex} for d in ("north", "south", "east", "west")}
    f["up"] = {"uv": uv_top or uv_side, "texture": tex}
    f["down"] = {"uv": uv_bottom or uv_top or uv_side, "texture": tex}
    if cull_down:
        f["down"]["cullface"] = "down"
    return f


def mine_flag_model():
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"particle": f"{NS}:block/mine_flag_pole", "pole": f"{NS}:block/mine_flag_pole",
                     "pennant": f"{NS}:block/mine_flag_pennant"},
        "elements": [
            {"from": [5, 0, 10], "to": [11, 1, 16],
             "faces": _faces([8, 7, 14, 8], "#pole", uv_top=[8, 0, 14, 6], cull_down=True)},
            {"from": [7, 1, 12], "to": [9, 15, 14],
             "faces": _faces([0, 1, 2, 15], "#pole", uv_top=[0, 0, 2, 1])},
            {"from": [6.5, 14.5, 11.5], "to": [9.5, 16, 14.5],
             "faces": _faces([4, 0, 7, 1.5], "#pole", uv_top=[4, 2, 7, 5])},
            {"from": [8, 6, 0], "to": [8, 15, 12], "shade": False,
             "faces": {"east": {"uv": [0, 0, 12, 9], "texture": "#pennant"},
                       "west": {"uv": [12, 0, 0, 9], "texture": "#pennant"}}},
        ],
    }


def generate_json():
    files = {
        "models/block/mine_flag.json": mine_flag_model(),
        "blockstates/mine_flag.json": {"variants": {
            "facing=north": {"model": f"{NS}:block/mine_flag"},
            "facing=east": {"model": f"{NS}:block/mine_flag", "y": 90},
            "facing=south": {"model": f"{NS}:block/mine_flag", "y": 180},
            "facing=west": {"model": f"{NS}:block/mine_flag", "y": 270},
        }},
        "models/item/mine_flag.json": {"parent": "minecraft:item/generated",
                                       "textures": {"layer0": f"{NS}:item/mine_flag"}},
        "items/mine_flag.json": {"model": {"type": "minecraft:model", "model": f"{NS}:item/mine_flag"}},
        "models/item/black_crown_castle.json": {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": f"{NS}:item/black_crown_castle"}},
        # §51: the claimed crown (data component crown_castle) shimmers; a plain trophy stays as in v7
        "items/black_crown.json": {"model": {
            "type": "minecraft:condition", "property": "minecraft:has_component",
            "component": f"{NS}:crown_castle",
            "on_true": {"type": "minecraft:model", "model": f"{NS}:item/black_crown_castle"},
            "on_false": {"type": "minecraft:model", "model": f"{NS}:item/black_crown"}}},
    }
    return files


BLOCK_IDS = ["mine_flag"]
