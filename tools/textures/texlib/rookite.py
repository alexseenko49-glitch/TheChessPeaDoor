"""v4 Rookite gear (ARCHITECTURE §30/§32): item sprites (16x16), equipment layers (64x32) and their JSON.

Material: deep slate-grey metal with a violet sheen, ivory/ebony checker inlay and rook-crenellation details.
Tool sprites are built from pixel rules in "diagonal space" (s = x - y runs along the handle toward the upper
right, w = x + y - 15 across it, negative w = the lit upper-left side), then auto-outlined; small parts
(ingot, nugget, raw chunk, armour icons, shield) are hand-placed pixel maps whose letters carry the shading.
"""
import math

from PIL import Image

from .boxuv import Cube
from .pixel import clamp, hash3, hexc, mix, pick, ramp

NS = "thechesspeadoor"

OUT = hexc("#0a0910")
METAL = ramp("#16141f", "#211e2d", "#2e2a3e", "#3d3851", "#4e4766", "#625a7d", "#7c7398", "#9c93b8", "#c3bbdb",
             "#ebe6f8")
SHEEN = ramp("#5b2a96", "#7d44c4", "#a16ee6", "#c8a4ff")
IVORY = ramp("#6e6553", "#958b74", "#bcb197", "#d9d0b6", "#efe9d6")
EBONY = ramp("#07060a", "#110e15", "#1c1722", "#2a2232", "#3a3044")

PAL = {
    "o": OUT,
    "1": METAL[1], "2": METAL[3], "3": METAL[5], "4": METAL[6], "5": METAL[7], "6": METAL[8], "7": METAL[9],
    "v": SHEEN[1], "V": SHEEN[2], "W": SHEEN[3],
    "i": IVORY[1], "I": IVORY[3], "J": IVORY[4],
    "k": EBONY[1], "e": EBONY[3], "E": EBONY[4],
}


def _new():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def _outline(img, col=OUT):
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and img.getpixel((x + dx, y + dy))[3] > 0
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), col)
    return out


def _sprite(rows, outline=False):
    img = _new()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), PAL[ch])
    return _outline(img) if outline else img


def _metal(v, x, y, sheen=0.0):
    col = pick(METAL, v, x, y, 0.0)
    if sheen > 0:
        col = mix(col, SHEEN[2] if v > 0.6 else SHEEN[1], sheen)
    return col


# =============================================================================== tools

def _handle(img, s0, s1, w=0):
    """Ebony handle on the diagonal x + y = 15 + w with an ivory checker wrap; pommel cap at the end."""
    for x in range(16):
        y = 15 + w - x
        if not 0 <= y < 16:
            continue
        s = x - y
        if s0 <= s <= s1:
            k = (s - s0) // 2
            col = IVORY[3] if k % 2 == 0 else EBONY[3]
            if (s - s0) % 2 == 1:
                col = IVORY[2] if k % 2 == 0 else EBONY[2]
            img.putpixel((x, y), col)


def _pommel(img, x, y):
    img.putpixel((x, y), METAL[7])
    img.putpixel((x + 1, y), METAL[4])
    img.putpixel((x, y - 1), METAL[5])


def sword():
    img = _new()
    _handle(img, -13, -7)
    _pommel(img, 1, 14)
    # blade: s from -3 to 13, three pixels wide (w -1 lit edge, 0 core, +1 shade), tapering to a point
    for x in range(16):
        for y in range(16):
            s, w = x - y, x + y - 15
            if -3 <= s <= 13 and abs(w) <= 1:
                if s >= 12 and w != 0:
                    continue
                v = {-1: 0.88, 0: 0.6, 1: 0.32}[w]
                sh = 0.55 if w == 0 and 1 <= s <= 7 else 0.0               # violet fuller
                col = _metal(v, x, y, sh)
                if w == 0 and s in (3, 5):
                    col = IVORY[4]                                        # ivory inlay studs in the fuller
                img.putpixel((x, y), col)
    # crenellated crossguard: across the blade at s = -5..-4, w -4..4 with merlons at the ends
    for x in range(16):
        for y in range(16):
            s, w = x - y, x + y - 15
            if s in (-5, -4) and abs(w) <= 4:
                if s == -4 and abs(w) in (1, 3):
                    continue                                              # crenel gaps
                v = 0.7 if w < 0 else 0.45
                if s == -5:
                    v -= 0.15
                img.putpixel((x, y), _metal(v, x, y))
    return _outline(img)


def _arc_head(img, cx, cy, r0, r1, a0, a1, crenel=True):
    """Pickaxe head: an arc band around (cx, cy), merlons along its outer rim."""
    for x in range(16):
        for y in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            a = math.degrees(math.atan2(-dy, dx))                         # 0 = right, 90 = up
            if not a0 <= a <= a1:
                continue
            if r0 <= r <= r1:
                t = (r - r0) / (r1 - r0)
                v = 0.35 + 0.55 * t                                       # outer rim catches the light
                sheen = 0.5 if abs(a - 45) < 9 else 0.0
                img.putpixel((x, y), _metal(v, x, y, sheen))
            elif crenel and r1 < r <= r1 + 1.25 and int((a - a0) / 9.0) % 2 == 0 and a0 + 4 < a < a1 - 4:
                img.putpixel((x, y), _metal(0.85, x, y))


def pickaxe():
    img = _new()
    _handle(img, -13, 4)
    _pommel(img, 1, 14)
    _arc_head(img, 1.5, 14.5, 10.6, 12.6, 2, 88)
    # socket where the handle meets the head
    for (x, y) in ((9, 5), (10, 5), (9, 6), (10, 4)):
        img.putpixel((x, y), METAL[2] if (x + y) % 2 else METAL[4])
    img.putpixel((9, 5), IVORY[4])
    return _outline(img)


def axe():
    img = _new()
    _handle(img, -13, 6)
    _pommel(img, 1, 14)
    for x in range(16):
        for y in range(16):
            s, w = x - y, x + y - 15
            # blade on the upper-left side of the handle, a curved cutting edge
            edge = -5.2 + ((s - 8.5) ** 2) / 7.0
            if 4 <= s <= 13 and edge <= w <= 0:
                t = clamp((w - edge) / max(0.5, -edge))
                v = 0.85 - 0.5 * t
                if w <= edge + 1.0:
                    v = 0.95                                              # honed edge
                sheen = 0.45 if abs(s - 8) <= 1 and w < -1 else 0.0
                img.putpixel((x, y), _metal(v, x, y, sheen))
            # crenellated poll on the other side
            if 7 <= s <= 10 and 1 <= w <= 2:
                if w == 2 and s in (8, 10):
                    continue
                img.putpixel((x, y), _metal(0.4 if w == 2 else 0.55, x, y))
    img.putpixel((10, 6), IVORY[4])
    return _outline(img)


def shovel():
    img = _new()
    _handle(img, -13, 3)
    _pommel(img, 1, 14)
    for x in range(16):
        for y in range(16):
            s, w = x - y, x + y - 15
            if 4 <= s <= 14 and abs(w) <= min(2.6, (14.5 - s) * 0.85):
                v = 0.62 - w * 0.17
                if s <= 5:
                    v -= 0.15
                    if s == 4 and w in (-2, 0, 2):
                        v += 0.35                                         # crenellated collar
                sheen = 0.5 if w == -1 and 7 <= s <= 11 else 0.0
                img.putpixel((x, y), _metal(v, x, y, sheen))
    img.putpixel((10, 5), IVORY[4])
    return _outline(img)


def hoe():
    img = _new()
    _handle(img, -13, 7)
    _pommel(img, 1, 14)
    for x in range(16):
        for y in range(16):
            s, w = x - y, x + y - 15
            # head: a bar across the top of the handle toward the upper left, its tip hooking down
            if 8 <= s <= 11 and -6 <= w <= 1:
                v = 0.85 if s == 11 else 0.6 if s == 10 else 0.45 if s == 9 else 0.28
                if s == 11 and w in (-1, -3, -5):
                    v = 0.25                                              # crenel notches on the top
                img.putpixel((x, y), _metal(v, x, y, 0.45 if s == 9 and -4 <= w <= -2 else 0.0))
            if 5 <= s <= 7 and -6 <= w <= -5:
                img.putpixel((x, y), _metal(0.9 if w == -6 else 0.6, x, y))
    img.putpixel((11, 3), IVORY[4])
    return _outline(img)


# =============================================================================== materials

INGOT = [
    "................",
    "................",
    "................",
    "...77.66.66.65..",
    "...6666666666654",
    "..o677777777765o",
    ".o66666666665552o",
    "o5VWV5555554442o",
    "o444VWV44443332o",
    "o3333VWV3332222o",
    "o22222222221111o",
    ".oooooooooooooo.",
    "................",
    "................",
    "................",
    "................",
]


def ingot():
    rows = [r[:16] for r in INGOT]
    img = _new()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "." and x < 16:
                img.putpixel((x, y), PAL[ch])
    # checker inlay band on the front face
    for x in range(3, 12):
        if x % 2 == 0:
            img.putpixel((x, 9), IVORY[3])
    return _outline(img)


def nugget():
    """A tiny rook-shaped nugget plus a crumb."""
    rows = [
        "................",
        "................",
        "................",
        "................",
        "......7.6.5.....",
        "......76665.....",
        ".......653......",
        ".......5V3......",
        ".......4W2......",
        ".......4V2......",
        "......54432.....",
        "......443221....",
        "................",
        "................",
        "................",
        "................",
    ]
    img = _new()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), PAL[ch])
    for (x, y, c) in ((3, 10, "6"), (4, 10, "4"), (3, 11, "4"), (4, 11, "2")):
        img.putpixel((x, y), PAL[c])
    return _outline(img)


def raw_rookite():
    img = _new()
    cx, cy = 7.5, 8.5
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            # lumpy blob
            ang = math.atan2(dy, dx)
            rad = 5.6 + 0.9 * math.sin(ang * 3 + 1.0) + 0.6 * math.sin(ang * 5 + 2.0)
            r = math.hypot(dx, dy * 1.15)
            if r > rad:
                continue
            v = 0.55 - (dx + dy) * 0.05 + (hash3(x, y, 1, 1901) - 0.5) * 0.25
            col = pick(ramp("#141219", "#1f1c26", "#2c2833", "#3b3644", "#4c4656", "#615a6c"), v, x, y, 0.3)
            if hash3(x, y, 2, 1902) > 0.88:
                col = IVORY[1]                                            # bone grit of the chess stone
            img.putpixel((x, y), col)
    # crystal growths: little crenellated rook tips poking out
    for (ox, oy) in ((5, 5), (9, 8), (6, 10)):
        for (dx, dy, c) in ((0, 0, 7), (2, 0, 7), (0, 1, 6), (1, 1, 5), (2, 1, 4), (0, 2, 5), (1, 2, 3), (2, 2, 2)):
            col = METAL[c]
            if (dx, dy) == (1, 1):
                col = SHEEN[2]
            img.putpixel((ox + dx, oy + dy), col)
    return _outline(img)


# =============================================================================== armour icons

HELMET = [
    "................",
    "................",
    "..77.66.66.65...",
    "..766666666654..",
    "..6VWV55555543..",
    "..5V4444444432..",
    "..4IkIkIkIkIk2..",
    "..443......332..",
    "..43........21..",
    "..32........21..",
    "...2........1...",
    "................",
    "................",
    "................",
    "................",
    "................",
]

CHESTPLATE = [
    "................",
    "..ooo......ooo..",
    ".o676oo..oo654o.",
    ".o66556oo55443o.",
    ".o55444444443332o",
    ".oo54IkIkIkI43oo",
    "..o54kIkIkIk32o.",
    "..o4VIkIkIkI32o.",
    "..o4VWkIkIkI32o.",
    "..o44VWV4433322o",
    "..o6.6.6.6.6.6o.",
    "..o544444433322o",
    "..o44433333222o.",
    "...oooooooooooo.",
    "................",
    "................",
]

LEGGINGS = [
    "................",
    "...oooooooooo...",
    "...o6.6.6.6.o...",
    "...o56655443o...",
    "...o5IkIkIk3o...",
    "...o54oooo43o...",
    "...o54o..o32o...",
    "...o5Vo..o32o...",
    "...o4Wo..o32o...",
    "...o4Vo..o22o...",
    "...o44o..o21o...",
    "...oIko..okIo...",
    "...o43o..o21o...",
    "...oooo..oooo...",
    "................",
    "................",
]

BOOTS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "..o6.6o..o6.6o..",
    "..o665o..o654o..",
    "..oIkIo..okIko..",
    "..o5V4o..o432o..",
    "..o4W3o..o321o..",
    ".o54V3o.o4322o..",
    "o5544o..o44322o.",
    "o4433o..o433221o",
    "oooooo..ooooooo.",
    "................",
    "................",
]

SHIELD = [
    "..ooo.oooo.ooo..",
    "..o7o.o76o.o6o..",
    "..o6ooo66ooo5o..",
    "..o76666666654o.",
    "..o6IkIkIkIk4o..",
    "..o5kVWVkIkI3o..",
    "..o5IkVWkIkI3o..",
    "..o5kIkVWVkI3o..",
    "..o4IkIkVWkI3o..",
    "..o4kIkIkVkI2o..",
    "...o4IkIkIk2o...",
    "...o44kIkI22o...",
    "....o4IkI32o....",
    ".....o4V32o.....",
    "......o21o......",
    ".......oo.......",
]


def _map(rows):
    img = _new()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row[:16]):
            if ch != ".":
                img.putpixel((x, y), PAL[ch])
    return img


# =============================================================================== equipment layers (64x32)

HEAD = Cube("head", -4, -8, -4, 8, 8, 8, 0, 0)
HAT = Cube("hat", -4, -8, -4, 8, 8, 8, 32, 0)
BODY = Cube("body", -4, 0, -2, 8, 12, 4, 16, 16)
ARM = Cube("arm", -3, -2, -2, 4, 12, 4, 40, 16)
LEG = Cube("leg", -2, 0, -2, 4, 12, 4, 0, 16)


def _plate(t, extra=0.0, sheen=True):
    """Rookite plate texel: slate metal lit from the upper left, a diagonal violet sheen band, bevels."""
    x, y, z = t.pos
    v = 0.5 + extra
    if t.face == "top":
        v += 0.15
    elif t.face == "bottom":
        v -= 0.25
    elif t.face in ("right", "back"):
        v -= 0.1
    if t.is_side:
        l, r, top, bottom = t.edge()
        if top == 0:
            v += 0.18
        elif bottom == 0:
            v -= 0.15
        if l == 0:
            v += 0.06
    v += (hash3(t.tx, t.ty, 1, 1951) - 0.5) * 0.08
    col = pick(METAL[1:9], v, t.tx, t.ty, 0.2)
    if sheen and t.is_side:
        band = (t.i + t.j) % 9
        if band == 0:
            col = mix(col, SHEEN[2], 0.5)
        elif band == 1:
            col = mix(col, SHEEN[1], 0.3)
    return col


def _inlay(t):
    return IVORY[3] if (t.i + t.j) % 2 == 0 else EBONY[1]


def _paint_head(t):
    i, j = t.i, t.j
    if t.face == "front":
        if j == 3 and 1 <= i <= 6:
            return EBONY[0]                                    # visor slit
        if j == 4 and i in (2, 5):
            return SHEEN[3]                                    # a violet glint behind the visor
        if j == 6 and 2 <= i <= 5:
            return _inlay(t)
        if i in (3, 4) and j >= 4:
            return _plate(t, 0.12, sheen=False)                # nasal ridge
        return _plate(t)
    if t.face == "top":
        return _inlay(t) if 2 <= i <= 5 and 2 <= j <= 5 and (i + j) % 2 == 0 else _plate(t, 0.05)
    if t.is_side and j == 1:
        return _inlay(t)                                       # checker band around the brow
    return _plate(t)


def _paint_hat(t):
    """The bigger hat layer: only a crown of merlons standing up around the top of the helmet."""
    if t.is_side and t.j <= 1:
        merlon = (t.i // 2) % 2 == 0
        if not merlon and t.j == 0:
            return None
        return _plate(t, 0.2 if t.j == 0 else 0.0, sheen=False)
    return None


def _paint_body(t):
    i, j = t.i, t.j
    if t.face == "front":
        if j == 0:
            return _plate(t, 0.2, sheen=False)                  # gorget rim
        if 2 <= j <= 6 and 2 <= i <= 5:
            return _inlay(t)                                    # checker breastplate inlay
        if j == 8 and i % 2 == 0:
            return SHEEN[2]                                     # crenellated belt glints
        if j in (8, 9):
            return _plate(t, -0.12, sheen=False)
        return _plate(t)
    if t.face == "back":
        if j in (8, 9):
            return _plate(t, -0.15, sheen=False)
        return _plate(t, -0.05 if i % 4 else -0.15)
    if t.is_side and j in (8, 9):
        return _plate(t, -0.12, sheen=False)
    return _plate(t)


def _paint_arm(t):
    j = t.j
    if t.face == "top":
        return _plate(t, 0.12)                                  # pauldron
    if t.is_side and j == 0:
        return _plate(t, 0.25, sheen=False) if t.i % 2 == 0 else _plate(t, -0.1, sheen=False)   # merlons
    if t.is_side and j == 3:
        return _inlay(t)
    if t.is_side and j in (9, 10):
        return _plate(t, -0.1, sheen=False) if j == 9 else _inlay(t)
    return _plate(t)


def _paint_leg(t, leggings):
    j = t.j
    if leggings:
        if t.is_side and j == 0:
            return _plate(t, 0.15, sheen=False)
        if t.face == "front" and j in (5, 6):
            return _inlay(t) if j == 5 else _plate(t, 0.15, sheen=False)   # knee cop
        return _plate(t)
    if t.face == "bottom":
        return _plate(t, -0.3)
    if j < 7 or t.face == "top":
        return None
    if t.is_side and j == 7:
        return _plate(t, 0.2, sheen=False) if t.i % 2 == 0 else _plate(t, -0.05, sheen=False)  # crenellated cuff
    if t.is_side and j == 8:
        return _inlay(t)
    if t.face == "front" and j >= 10:
        return _plate(t, 0.12)
    return _plate(t)


def _armor(leggings):
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    if leggings:
        for t in BODY.texels():
            if (t.is_side and t.j < 8) or t.face == "top":
                continue
            c = _inlay(t) if (t.is_side and t.j == 8) else _plate(t, -0.05)
            img.putpixel((t.tx, t.ty), c)
        for t in LEG.texels():
            img.putpixel((t.tx, t.ty), _paint_leg(t, True))
        return img
    for t in HEAD.texels():
        img.putpixel((t.tx, t.ty), _paint_head(t))
    for t in HAT.texels():
        c = _paint_hat(t)
        if c is not None:
            img.putpixel((t.tx, t.ty), c)
    for t in BODY.texels():
        img.putpixel((t.tx, t.ty), _paint_body(t))
    for t in ARM.texels():
        img.putpixel((t.tx, t.ty), _paint_arm(t))
    for t in LEG.texels():
        c = _paint_leg(t, False)
        if c is not None:
            img.putpixel((t.tx, t.ty), c)
    return img


# =============================================================================== output

TOOLS = {"rookite_sword": sword, "rookite_pickaxe": pickaxe, "rookite_axe": axe, "rookite_shovel": shovel,
         "rookite_hoe": hoe}


def generate():
    out = {f"textures/item/{n}.png": fn() for n, fn in TOOLS.items()}
    out["textures/item/rookite_ingot.png"] = ingot()
    out["textures/item/rookite_nugget.png"] = nugget()
    out["textures/item/raw_rookite.png"] = raw_rookite()
    out["textures/item/rookite_helmet.png"] = _outline(_map(HELMET))
    out["textures/item/rookite_chestplate.png"] = _map(CHESTPLATE)
    out["textures/item/rookite_leggings.png"] = _map(LEGGINGS)
    out["textures/item/rookite_boots.png"] = _map(BOOTS)
    out["textures/item/rookite_shield.png"] = _map(SHIELD)
    out["textures/entity/equipment/humanoid/rookite.png"] = _armor(False)
    out["textures/entity/equipment/humanoid_leggings/rookite.png"] = _armor(True)
    return out


def _model(parent, layer, display=None):
    m = {"parent": parent, "textures": {"layer0": layer}}
    if display:
        m["display"] = display
    return m


def json_files():
    files = {}
    simple = {n: "item/handheld" for n in TOOLS}
    simple.update({n: "item/generated" for n in ("rookite_ingot", "rookite_nugget", "raw_rookite", "rookite_helmet",
                                                 "rookite_chestplate", "rookite_leggings", "rookite_boots")})
    for name, parent in simple.items():
        files[f"models/item/{name}.json"] = _model("minecraft:" + parent, f"{NS}:item/{name}")
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}}
    # shield: same held / blocking transforms as the v2 rook shield (texlib/gear.py)
    from .gear import json_files as gear_json
    g = gear_json()
    files["models/item/rookite_shield.json"] = _model("minecraft:item/generated", f"{NS}:item/rookite_shield",
                                                      g["models/item/rook_shield.json"]["display"])
    files["models/item/rookite_shield_blocking.json"] = _model(
        "minecraft:item/generated", f"{NS}:item/rookite_shield", g["models/item/rook_shield_blocking.json"]["display"])
    files["items/rookite_shield.json"] = {"model": {
        "type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": {"type": "minecraft:model", "model": f"{NS}:item/rookite_shield"},
        "on_true": {"type": "minecraft:model", "model": f"{NS}:item/rookite_shield_blocking"},
    }}
    files["equipment/rookite.json"] = {"layers": {
        "humanoid": [{"texture": f"{NS}:rookite"}],
        "humanoid_leggings": [{"texture": f"{NS}:rookite"}],
    }}
    return files
