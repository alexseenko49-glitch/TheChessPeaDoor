"""v9 item / block / GUI art (ARCHITECTURE.md §59-§63).

room_divider (item, §59)
    A white ivory measuring-rod lying diagonally with engraved ebony tick marks and gold end caps.
    textures/item/room_divider.png; the bound variant (data component `thechesspeadoor:room_target` set: a piece was
    picked in the King menu) textures/item/room_divider_bound.png adds a little ivory name tag with a gold pawn hanging
    from the middle of the rod by a gold cord and a twinkle on the upper cap. Selected in items/room_divider.json via
    `minecraft:condition` / `minecraft:has_component`.

country_flag (block, §62; property `owner` = white | black | grey; cutout; 2 blocks tall like a banner on a pole)
    A small chessboard plinth, a tall ebony pole with iron bands and a gold finial, a crossbar in front of the pole and
    a hanging swallow-tailed cloth (rippling, 4-frame animation) in the owner's colours:
        white  ivory cloth, gold trim, gold crown with a ruby   (the player's country)
        black  ebony cloth, crimson trim, crimson rook          (black castles / outposts)
        grey   grey wool, dark trim, emerald lozenge            (villages and other countries)
    Model (no facing; the cloth faces north / south):
        plinth [4,0,4]-[12,2,12]  pole [7,2,7]-[9,30,9] (two 14 px elements)  finial [6.5,30,6.5]-[9.5,32,9.5]
        crossbar [2,28,6]-[14,29,7]  cloth plane z = 6.5, x 3..13, y 12..28 (both faces)
    Suggested shape for the Code side: Block.box(6, 0, 6, 10, 16, 10) / plinth Block.box(4, 0, 4, 12, 2, 12).
    textures/block/country_flag_pole.png, textures/block/country_flag_<owner>.png (16x64, 4 frames),
    textures/item/country_flag_<owner>.png; items/country_flag.json picks the sprite with `minecraft:select` on the
    item's `minecraft:block_state` component, property owner (fallback white).
"""
import math

from PIL import Image

from .pixel import from_map, hash3, hexc, mix, pick, ramp

NS = "thechesspeadoor"

EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a")
IVORY = ramp("#7d7464", "#988f7c", "#b2a993", "#c9c1aa", "#ddd6c0", "#ebe5d2", "#f7f3e7")
GOLD = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4")
OUT = hexc("#16110c")


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


# ------------------------------------------------------------------------------------------ room divider (§59)

def room_divider(bound=False):
    img = _new()
    # the rod: a 2 px wide diagonal ribbon from the lower-left to the upper-right (x + y = 15 / 16)
    for y in range(16):
        for x in range(16):
            s = x + y
            if not (1 <= x <= 14 and 1 <= y <= 14):
                continue
            cap = x <= 3 or x >= 12
            if s in (14, 15, 16):
                upper = s == 14                               # the lit upper edge of the rod
                if cap:
                    v = 0.8 if upper else 0.6 if s == 15 else 0.4
                    if x in (3, 12) and s == 16:
                        v = 0.3                               # ferrule ring
                    c = pick(GOLD, v + (0.15 if x in (2, 13) and upper else 0.0), x, y, 0.0)
                else:
                    v = 0.9 if upper else 0.7 if s == 15 else 0.45
                    v += (hash3(x, y, 1, 9101) - 0.5) * 0.06
                    c = pick(IVORY, v, x, y, 0.15)
                    # engraved ticks: a long mark every 4 px (lower + middle row), short ones between
                    if s == 16 and x % 2 == 0:
                        c = EBONY[3] if x % 4 == 0 else mix(IVORY[1], EBONY[3], 0.5)
                    if s == 15 and x % 4 == 0:
                        c = EBONY[4]
                img.putpixel((x, y), c)
    # outline round the ribbon (diagonal neighbours)
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 16 and 0 <= ny < 16 and img.getpixel((nx, ny))[3] and img.getpixel((nx, ny)) != OUT:
                    img.putpixel((x, y), OUT)
                    break
    # rounded gold knobs at the very ends
    for (x, y) in ((1, 14), (14, 1)):
        img.putpixel((x, y), GOLD[4] if y == 1 else GOLD[2])
    if bound:
        # gold cord from the rod's middle (8,8) down to a tag
        for (x, y) in ((9, 9), (10, 10)):
            img.putpixel((x, y), GOLD[4])
        tag = [
            ".oooo.",
            "oIKKIo",
            "oIKKIo",
            "oIKKIo",
            "oKKKKo",
            "ogggIo",
            ".oooo.",
        ]
        pal = {"o": OUT, "I": IVORY[5], "g": GOLD[4], "K": EBONY[3]}
        for j, row in enumerate(tag):
            for i, ch in enumerate(row):
                if ch != ".":
                    c = pal[ch]
                    if ch == "I" and (i == 4 or j == 5) or ch == "g" and i == 4:
                        c = IVORY[3]                          # shaded side of the tag
                    img.putpixel((10 + i, 9 + j), c)
        # twinkle at the upper cap: the rod "knows" its piece
        for (x, y, c) in ((13, 0, GOLD[6]), (15, 2, GOLD[6]), (14, 0, GOLD[5]), (15, 1, GOLD[5])):
            img.putpixel((x, y), c)
    return img


# ------------------------------------------------------------------------------------------ country flag (§62)

OWNERS = ("white", "black", "grey")
IRON = ramp("#33333c", "#4c4c57", "#6b6b78", "#8f8f9c", "#b5b5c0")
CRIMSON = ramp("#2a0508", "#4d0a10", "#7a1119", "#a51b24", "#cc3038", "#e85a5e")
GREY = ramp("#3c3b3f", "#504f54", "#66656b", "#7d7c82", "#94939a", "#acabb1")
DARK = ramp("#1c1b1f", "#29282d", "#37363c", "#46454c")
EMERALD = ramp("#0b4a25", "#127a3a", "#1fa64e", "#41cc6c", "#8af0a6")
RUBY = hexc("#c0182a")

# 10 x 16 cloth: h = hem round the crossbar, c = cloth, t / T = trim (lit / shaded), '.' = cut (swallow tails)
CLOTH_MAP = [
    "hhhhhhhhhh",
    "tttttttttt",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tccccccccT",
    "tTTTTTTTTT",
    "tccc..cccT",
    "tc......cT",
]
EMBLEMS = {
    # 6 wide, drawn at cols 2..7 centred on rows 3..12
    "white": ["G.GG.G", "G.GG.G", "GGGGGG", "gGrrGg", "gggggg"],                 # gold crown with a ruby
    "black": ["r.rr.r", "rrrrrr", ".rRRr.", ".rRRr.", ".r..r.", "rrrrrr"],       # crimson rook
    "grey": ["..ee..", ".eEee.", "eEeeee", "eeeeee", ".eeee.", "..ee.."],        # emerald lozenge
}


def _owner_palettes(owner):
    if owner == "white":
        return IVORY, GOLD, {"g": GOLD[2], "G": GOLD[4], "r": RUBY}
    if owner == "black":
        return EBONY, CRIMSON, {"r": CRIMSON[3], "R": CRIMSON[5]}
    return GREY, DARK, {"e": EMERALD[2], "E": EMERALD[4]}


def flag_cloth_frame(owner, f):
    cloth, trim, emb = _owner_palettes(owner)
    base = {"white": 0.72, "black": 0.5, "grey": 0.6}[owner]
    img = _new()
    emblem = EMBLEMS[owner]
    ey0 = 3 + (10 - len(emblem)) // 2
    for j, row in enumerate(CLOTH_MAP):
        for i, ch in enumerate(row):
            if ch == ".":
                continue
            # vertical folds swaying sideways: crest / trough bands travel across, stronger towards the bottom
            phase = i * 0.95 - f * (math.pi / 2) + j * 0.18
            ripple = math.sin(phase) * (0.06 + 0.006 * j)
            if ch == "h":
                c = pick(trim, 0.35 + ripple, i, j, 0.0) if i % 3 else GOLD[3]     # gold rings on the crossbar
            elif ch in "tT":
                c = pick(trim, 0.62 + ripple - (0.15 if ch == "T" else 0.0), i, j, 0.1)
            else:
                v = base + ripple - 0.1 * (j / 15.0) + (hash3(i, j, 1, 9201) - 0.5) * 0.04
                c = pick(cloth, v, i, j, 0.2)
                ej, ei = j - ey0, i - 2
                if 0 <= ej < len(emblem) and 0 <= ei < 6 and emblem[ej][ei] != ".":
                    ec = emb[emblem[ej][ei]]
                    c = mix(ec, (255, 255, 255, 255), ripple * 1.5) if ripple > 0 else mix(ec, (0, 0, 0, 255), -ripple * 1.5)
            img.putpixel((i, j), c)
    return img


def flag_pole_texture():
    img = _new()
    # pole sides u 0..1, v 0..13 (top v 14..15): ebony, lit left column, iron bands
    for y in range(0, 16):
        for x in range(0, 2):
            if y >= 14:
                c = pick(EBONY, 0.6, x, y, 0.0)
            elif y in (2, 3, 10):
                c = pick(IRON, 0.75 - 0.25 * x - (0.2 if y == 3 else 0.0), x, y, 0.0)
            else:
                v = 0.55 - 0.2 * x + (hash3(x, y, 2, 9202) - 0.5) * 0.15
                c = pick(EBONY, v + 0.15, x, y, 0.2)
            img.putpixel((x, y), c)
    # finial: sides u 4..6 v 0..1, top u 4..6 v 2..4
    for y in range(0, 2):
        for x in range(4, 7):
            img.putpixel((x, y), pick(GOLD, 0.85 - 0.25 * y - 0.12 * (x - 4), x, y, 0.0))
    for y in range(2, 5):
        for x in range(4, 7):
            img.putpixel((x, y), GOLD[6] if (x, y) == (5, 3) else pick(GOLD, 0.7, x, y, 0.0))
    # plinth top u 8..15 v 0..7: 4x4 board of 2 px squares, gold rim
    for y in range(0, 8):
        for x in range(8, 16):
            lx, ly = x - 8, y
            light = ((lx // 2) + (ly // 2)) % 2 == 0
            v = 0.62 + (hash3(x, y, 3, 9203) - 0.5) * 0.1
            c = pick(IVORY, v, x, y, 0.2) if light else pick(EBONY, 0.5, x, y, 0.2)
            if lx in (0, 7) or ly in (0, 7):
                c = mix(c, GOLD[3], 0.45)
            img.putpixel((x, y), c)
    # plinth sides u 8..15 v 8..9: squares + a gold foot line
    for x in range(8, 16):
        light = ((x - 8) // 2) % 2 == 0
        img.putpixel((x, 8), pick(IVORY, 0.5, x, 8, 0.0) if light else pick(EBONY, 0.4, x, 8, 0.0))
        img.putpixel((x, 9), GOLD[1])
    # crossbar u 2..13 v 14 (+ underside v 15): ebony with gold tips; end caps u 14 v 14
    for x in range(2, 14):
        img.putpixel((x, 14), GOLD[3] if x in (2, 13) else pick(EBONY, 0.6 + 0.1 * (x % 2), x, 14, 0.0))
        img.putpixel((x, 15), GOLD[2] if x in (2, 13) else pick(EBONY, 0.4, x, 15, 0.0))
    img.putpixel((14, 14), GOLD[4])
    return img


FLAG_ITEM = [
    "......Z.........",
    ".....ZYZ........",
    "..xxxxPxxxxxx...",
    "...tttttttt.....",
    "...tccccccT.....",
    "...tceeeecT.....",
    "...tceeeecT.....",
    "...tceeeecT.....",
    "...tccccccT.....",
    "...tTTTTTTT.....",
    "...tcc..ccT.....",
    "......P.........",
    "......P.........",
    "....IIPkk.......",
    "....kkIII.......",
    "....oooooo......",
]
FLAG_ITEM_EMBLEM = {
    "white": ["G.GG", "GGGG", "GrrG"],
    "black": ["r.rr", ".RR.", "rrrr"],
    "grey": [".eE.", "eEEe", ".ee."],
}


def flag_item(owner):
    cloth, trim, emb = _owner_palettes(owner)
    pal = {
        "Z": GOLD[6], "Y": GOLD[4], "x": EBONY[4], "P": EBONY[3],
        "t": trim[3], "T": trim[1],
        "c": pick(cloth, {"white": 0.8, "black": 0.55, "grey": 0.62}[owner], 0, 0, 0),
        "e": pick(cloth, {"white": 0.8, "black": 0.55, "grey": 0.62}[owner], 0, 0, 0),
        "I": IVORY[5], "k": EBONY[2], "o": hexc("#0b0910"),
    }
    img = from_map(FLAG_ITEM, pal)
    for j, row in enumerate(FLAG_ITEM_EMBLEM[owner]):
        for i, ch in enumerate(row):
            if ch != ".":
                img.putpixel((5 + i, 5 + j), emb[ch])
    return img


def _faces(uv_side, tex, uv_top=None, uv_bottom=None, cull_down=False):
    f = {d: {"uv": uv_side, "texture": tex} for d in ("north", "south", "east", "west")}
    f["up"] = {"uv": uv_top or uv_side, "texture": tex}
    f["down"] = {"uv": uv_bottom or uv_top or uv_side, "texture": tex}
    if cull_down:
        f["down"]["cullface"] = "down"
    return f


def country_flag_model(owner):
    pole = "#pole"
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {"particle": f"{NS}:block/country_flag_pole", "pole": f"{NS}:block/country_flag_pole",
                     "cloth": f"{NS}:block/country_flag_{owner}"},
        "elements": [
            {"from": [4, 0, 4], "to": [12, 2, 12],
             "faces": _faces([8, 8, 16, 10], pole, uv_top=[8, 0, 16, 8], cull_down=True)},
            {"from": [7, 2, 7], "to": [9, 16, 9], "faces": _faces([0, 0, 2, 14], pole, uv_top=[0, 14, 2, 16])},
            {"from": [7, 16, 7], "to": [9, 30, 9], "faces": _faces([0, 0, 2, 14], pole, uv_top=[0, 14, 2, 16])},
            {"from": [6.5, 30, 6.5], "to": [9.5, 32, 9.5], "faces": _faces([4, 0, 7, 2], pole, uv_top=[4, 2, 7, 5])},
            {"from": [2, 28, 6], "to": [14, 29, 7],
             "faces": {"north": {"uv": [2, 14, 14, 15], "texture": pole},
                       "south": {"uv": [2, 14, 14, 15], "texture": pole},
                       "up": {"uv": [2, 14, 14, 15], "texture": pole},
                       "down": {"uv": [2, 15, 14, 16], "texture": pole},
                       "east": {"uv": [14, 14, 15, 15], "texture": pole},
                       "west": {"uv": [14, 14, 15, 15], "texture": pole}}},
            {"from": [3, 12, 6.5], "to": [13, 28, 6.5], "shade": False,
             "faces": {"north": {"uv": [10, 0, 0, 16], "texture": "#cloth"},
                       "south": {"uv": [0, 0, 10, 16], "texture": "#cloth"}}},
        ],
    }


def generate_textures():
    tex = {
        "textures/item/room_divider.png": room_divider(False),
        "textures/item/room_divider_bound.png": room_divider(True),
        "textures/block/country_flag_pole.png": flag_pole_texture(),
    }
    meta = {}
    for owner in OWNERS:
        strip = _new(16, 64)
        for f in range(4):
            strip.alpha_composite(flag_cloth_frame(owner, f), (0, 16 * f))
        tex[f"textures/block/country_flag_{owner}.png"] = strip
        meta[f"textures/block/country_flag_{owner}.png.mcmeta"] = {"animation": {"frametime": 6, "interpolate": True}}
        tex[f"textures/item/country_flag_{owner}.png"] = flag_item(owner)
    return tex, meta


def generate_json():
    files = {}
    for name in ("room_divider", "room_divider_bound"):
        files[f"models/item/{name}.json"] = {"parent": "minecraft:item/handheld",
                                             "textures": {"layer0": f"{NS}:item/{name}"}}
    files["items/room_divider.json"] = {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component",
        "component": f"{NS}:room_target",
        "on_true": {"type": "minecraft:model", "model": f"{NS}:item/room_divider_bound"},
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/room_divider"}}}
    variants = {}
    for owner in OWNERS:
        files[f"models/block/country_flag_{owner}.json"] = country_flag_model(owner)
        variants[f"owner={owner}"] = {"model": f"{NS}:block/country_flag_{owner}"}
        files[f"models/item/country_flag_{owner}.json"] = {"parent": "minecraft:item/generated",
                                                           "textures": {"layer0": f"{NS}:item/country_flag_{owner}"}}
    files["blockstates/country_flag.json"] = {"variants": variants}
    # the item picks the owner colour from its block_state component (a plain item is the white flag)
    files["items/country_flag.json"] = {"model": {
        "type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "owner",
        "cases": [{"when": o, "model": {"type": "minecraft:model", "model": f"{NS}:item/country_flag_{o}"}}
                  for o in ("black", "grey")],
        "fallback": {"type": "minecraft:model", "model": f"{NS}:item/country_flag_white"}}}
    return files
