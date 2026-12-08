"""v9 item / block / GUI art (ARCHITECTURE.md §59-§63).

room_divider (item, §59)
    A white ivory measuring-rod lying diagonally with engraved ebony tick marks and gold end caps.
    textures/item/room_divider.png; the bound variant (data component `thechesspeadoor:room_target` set: a piece was
    picked in the King menu) textures/item/room_divider_bound.png adds a little ivory name tag with a gold pawn hanging
    from the middle of the rod by a gold cord and a twinkle on the upper cap. Selected in items/room_divider.json via
    `minecraft:condition` / `minecraft:has_component`.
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


def generate_textures():
    tex = {
        "textures/item/room_divider.png": room_divider(False),
        "textures/item/room_divider_bound.png": room_divider(True),
    }
    return tex, {}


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
    return files
