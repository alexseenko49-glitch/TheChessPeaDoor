"""v2 item sprites (16x16) and the knight armour equipment layers (64x32).

Chess gear from the lab chests, in the living pieces' materials: black ebony with brass and ivory
inlay. Sprites are hand-placed pixel maps (shading baked into the characters), except the queen's
tri-bow which is rasterised from a Bezier stave so its four frames (standby, pulling 0/1/2) stay
consistent. The armour layers are painted on the vanilla humanoid box-UV layout.
"""
import math

from PIL import Image

from .boxuv import Cube
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

PAL = {
    "o": hexc("#07060a"),
    "k": hexc("#120e17"), "e": hexc("#211a29"), "E": hexc("#35293f"), "h": hexc("#5a4a6b"), "H": hexc("#8a7aa0"),
    "b": hexc("#6a4c1d"), "B": hexc("#b48b3e"), "Y": hexc("#f2d68e"),
    "i": hexc("#8f8670"), "I": hexc("#e6dec8"), "J": hexc("#fffaee"),
    "s": hexc("#2a2933"), "S": hexc("#5c5a68"), "T": hexc("#9b98a8"), "W": hexc("#e8e6f2"),
    "r": hexc("#6e0a1a"), "R": hexc("#d6283c"),
    "v": hexc("#4a1680"), "V": hexc("#b884ff"),
    "w": hexc("#2a1a0e"), "d": hexc("#5a3a1e"),
}

KNIGHT_HELMET = [
    "................",
    "......o.o.o.....",
    ".....oYoBoBo....",
    "....oobBbBboo...",
    "...oEhhEEEEEko..",
    "..oEhHEEEEEEEko.",
    "..oEhEEEEEEEEko.",
    "..obBBBBBBBBBbo.",
    "..oEEkoooooEEko.",
    "..oEEEEoRoEEEko.",
    "..oEhEEoEoEEEko.",
    "..oEhEEoEoEEEko.",
    "..oEEEEEEEEEEko.",
    "...okEEEEEEEko..",
    "....oooooooooo..",
    "................",
]

KNIGHT_CHESTPLATE = [
    "................",
    "...ooo....ooo...",
    "..oEhEo..oEEko..",
    ".oEhEEboobEEEko.",
    ".oEEEbBBBBbEEko.",
    ".ooEEEEEIiEEEoo.",
    "..oEhEEIIIIEko..",
    "..oEhEIIkIIEko..",
    "..oEhIIIIIIEko..",
    "..oEhiiEIIIEko..",
    "..oEhEEEIIIEko..",
    "..obBBBBBBBBbo..",
    "..oEhEEEEEEEko..",
    "..oEEEEEEEEkko..",
    "...oooooooooo...",
    "................",
]

KNIGHT_LEGGINGS = [
    "................",
    "...oooooooooo...",
    "...obBBYBBBbo...",
    "...oEhEEEEEko...",
    "...oEhEookEko...",
    "...oEhEo.oEko...",
    "...oEEEo.oEko...",
    "...oBYBo.oBBo...",
    "...oEbEo.obko...",
    "...oEhEo.oEko...",
    "...oEhEo.oEko...",
    "...oEEko.oEko...",
    "...oEEko.oEko...",
    "...oBBbo.oBbo...",
    "...ooooo.oooo...",
    "................",
]

KNIGHT_BOOTS = [
    "................",
    "................",
    "................",
    "................",
    "..ooooo..ooooo..",
    "..oEhEo..oEhko..",
    "..oEhEo..oEEko..",
    "..oBYBo..oBBbo..",
    "..oEhEo..oEEko..",
    "..oEhEo..oEEko..",
    ".oEhEEo.oEhEko..",
    "oEhEEEo.oEEEEko.",
    "oEEEEko.oEEEEko.",
    "obBBBbo.obBBBbo.",
    "ooooooo.ooooooo.",
    "................",
]

ROOK_SHIELD = [
    "..ooo.oooo.ooo..",
    "..oho.ohEo.oEo..",
    "..oEoooEEoooEo..",
    "..oYBBBBBBBBbo..",
    "..oBEEEEEEEEbo..",
    "..oBhEoIoIoEbo..",
    "..oBhEoIIIoEbo..",
    "..oBhEEIIIEEbo..",
    "..oBhEEIIIEEbo..",
    "..oBhEIIIIIEbo..",
    "..oBEEiiiiiEbo..",
    "...oBEEEEEEbo...",
    "...oBEEEEEEbo...",
    "....oBEEEEbo....",
    ".....oBYBbo.....",
    "......oooo......",
]

BISHOP_SWORD = [
    ".............ooo",
    "............oWTo",
    "...........oWTso",
    "..........oWTso.",
    ".........oWTso..",
    "........oWTso...",
    ".......oWTso....",
    "..oo..oWTso.....",
    "..oBooWTso......",
    "...oBYVso.......",
    "....oBvo........",
    "...oeoBBo.......",
    "..oeo.oBo.......",
    ".oho...oo.......",
    "oYo.............",
    "oo..............",
]

KING_PICKAXE = [
    "................",
    "....oooooo......",
    "...oYYBBBBoo....",
    "....oobbbBBBo...",
    "......ooooBBBo..",
    "......oYoohbBBo.",
    ".....oYRYoeooBo.",
    "......oYohe.oBo.",
    ".......ohe..oBo.",
    "......ohe...oBo.",
    ".....ohe....oYo.",
    "....ohe......o..",
    "...ohe..........",
    "..ohe...........",
    ".obe............",
    ".oo.............",
]


def _sprite(rows):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), PAL[ch])
    return img


# ------------------------------------------------------------------------------- tri-bow

def _bezier(p0, p1, p2, steps=200):
    for i in range(steps + 1):
        t = i / steps
        a, b, c = (1 - t) ** 2, 2 * (1 - t) * t, t * t
        yield t, (a * p0[0] + b * p1[0] + c * p2[0], a * p0[1] + b * p1[1] + c * p2[1])


def _line(p0, p1, steps=80):
    for i in range(steps + 1):
        t = i / steps
        yield t, (p0[0] + (p1[0] - p0[0]) * t, p0[1] + (p1[1] - p0[1]) * t)


SHAFT = hexc("#9a7448")


def _put(img, x, y, col):
    if 0 <= x < 16 and 0 <= y < 16:
        img.putpixel((x, y), col)


def _tribow(pull):
    """pull: -1 standby, 0..2 pulling frames (the stave flexes, the string and three arrows draw back)."""
    stave = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    flex = 0.0 if pull < 0 else (pull + 1) * 0.5
    top, bottom = (1.5 + flex, 0.5 + flex * 0.3), (14.5 - flex * 0.3, 13.5 - flex)
    ctrl = (14.2 + flex * 0.8, 0.8 - flex * 0.8)
    # the stave: 2 px ebony with a lit inner edge, brass tips, a violet gem at the grip
    for t, (x, y) in _bezier(top, ctrl, bottom):
        xi, yi = int(x), int(y)
        if t < 0.08 or t > 0.92:
            outer, inner = PAL["b"], PAL["Y"] if (t < 0.03 or t > 0.97) else PAL["B"]
        elif 0.45 < t < 0.55:
            outer, inner = PAL["v"], PAL["V"]
        else:
            outer, inner = PAL["e"], PAL["H"] if int(t * 20) % 3 == 0 else PAL["h"]
        _put(stave, xi + 1, yi - 1, outer)
        _put(stave, xi, yi, inner)
    # crown spikes on the back of the grip
    _, (gx, gy) = next((t, p) for t, p in _bezier(top, ctrl, bottom, 20) if t >= 0.5)
    for dx, dy, ch in ((2, -2, "B"), (3, -3, "Y"), (0, -3, "B"), (0, -4, "Y"), (3, 0, "B"), (4, 0, "Y")):
        _put(stave, int(gx) + dx, int(gy) + dy, PAL[ch])
    # outline the stave
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if stave.getpixel((x, y))[3]:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and stave.getpixel((x + dx, y + dy))[3]
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), PAL["o"])
    # string
    if pull < 0:
        nock = None
        segments = [(top, bottom)]
    else:
        mid = ((top[0] + bottom[0]) / 2, (top[1] + bottom[1]) / 2)
        draw = 1.5 + pull * 1.4
        nock = (mid[0] - draw * 0.707, mid[1] + draw * 0.707)
        segments = [(top, nock), (nock, bottom)]
    for seg in segments:
        for _, (x, y) in _line(*seg):
            _put(img, int(x), int(y), PAL["T"])
    img.alpha_composite(stave)
    # three arrows fanned from the nock toward the upper right, drawn over the stave
    if nock is not None:
        length = 7.5 + pull * 1.2
        # the side arrows only show their front halves (they lie behind the middle one near the nock)
        for k, ang in enumerate((-0.42, 0.42, 0.0)):
            base = -math.pi / 4 + ang
            dx, dy = math.cos(base), math.sin(base)
            tip = (nock[0] + dx * length, nock[1] + dy * length)
            for t, (x, y) in _line(nock, tip, 60):
                xi, yi = int(round(x)), int(round(y))
                if ang != 0.0 and t < 0.55:
                    continue
                if t > 0.8:
                    col = PAL["W"] if t > 0.92 else PAL["S"]
                elif t < 0.1:
                    col = PAL["I"]
                else:
                    col = SHAFT
                _put(img, xi, yi, col)
    return img


# ------------------------------------------------------------------------------- lab document

PAPER = ramp("#6e5f3e", "#8f7f58", "#ad9c72", "#c6b68b", "#d9cba2", "#e6dab6")


def _document():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    x0, x1, y0, y1 = 2, 13, 1, 14
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if (x, y) in ((x1, y0), (x1 - 1, y0), (x1, y0 + 1)):
                continue        # dog-eared corner
            edge = x in (x0, x1) or y in (y0, y1)
            v = 0.72 + (fbm(x * 0.4, y * 0.4, 1, seed=501) - 0.5) * 0.35 - (0.25 if edge else 0.0)
            # a coffee ring in the lower right
            d = math.hypot(x - 10.5, y - 11.0)
            if 2.2 < d < 3.2:
                v -= 0.25
            img.putpixel((x, y), pick(PAPER, v, x, y, dither=0.3))
    img.putpixel((x1 - 1, y0 + 1), PAPER[1])     # fold shadow
    # typed lines
    lines = [(3, 4, 9), (5, 4, 12), (7, 4, 11), (9, 4, 12), (11, 4, 7)]
    for y, a, b in lines:
        for x in range(a, b + 1):
            if hash3(x, y, 0, 502) > 0.35:
                img.putpixel((x, y), (74, 62, 50, 255) if y != 3 else (40, 34, 30, 255))
    # red "secret" stamp (a smudged rectangle)
    for x in range(8, 13):
        for y in (12, 13):
            if hash3(x, y, 1, 503) > 0.2:
                img.putpixel((x, y), (150, 26, 30, 255))
    # paperclip
    for x, y in ((3, 0), (4, 0), (3, 1), (3, 2), (4, 2), (5, 2), (5, 1)):
        img.putpixel((x, y), PAL["T"] if (x + y) % 2 else PAL["S"])
    # outline
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and img.getpixel((x + dx, y + dy))[3]
                   and img.getpixel((x + dx, y + dy))[:3] not in (PAL["T"][:3], PAL["S"][:3])
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), (36, 28, 18, 255))
    return out


# ------------------------------------------------------------------------------- statue item sprite is a block model

# ------------------------------------------------------------------------------- armour layers (64x32)

EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a", "#7a6d92")
BRASS = ramp("#3b2a10", "#6a4c1d", "#987030", "#c49a48", "#e6c46e")
IVORY = ramp("#7d7461", "#a99f88", "#cdc3aa", "#e6dec8")

# vanilla humanoid armour layout (64x32): head 8x8x8 @ (0,0), hat @ (32,0), body 8x12x4 @ (16,16),
# arm 4x12x4 @ (40,16), leg 4x12x4 @ (0,16)
HEAD = Cube("head", -4, -8, -4, 8, 8, 8, 0, 0)
BODY = Cube("body", -4, 0, -2, 8, 12, 4, 16, 16)
ARM = Cube("arm", -3, -2, -2, 4, 12, 4, 40, 16)
LEG = Cube("leg", -2, 0, -2, 4, 12, 4, 0, 16)

# horse head in profile facing the front (col 0 = front edge), 8x8 side of the helmet
HORSE_SIDE = [
    "....BB..",
    "...BIIB.",
    "..BIIIIB",
    ".BIIkIIB",
    "BIIIIIIB",
    "BIIBIIB.",
    ".BB.BIB.",
    "....BB..",
]


def _ebony(t, extra=0.0):
    x, y, z = t.pos
    v = 0.5 + extra
    if t.face == "top":
        v += 0.15
    elif t.face == "bottom":
        v -= 0.25
    elif t.face in ("right", "back"):
        v -= 0.08
    if t.is_side:
        l, r, top, bottom = t.edge()
        if top == 0:
            v += 0.12
    v += (fbm(x * 0.5 + 3, y * 0.12, z * 0.5, seed=520) - 0.5) * 0.25
    return pick(EBONY, v, t.tx, t.ty, dither=0.25)


def _brass(t, extra=0.0):
    v = 0.6 + extra + (hash3(t.tx, t.ty, 0, 521) - 0.5) * 0.25
    return pick(BRASS, v, t.tx, t.ty, dither=0)


def _paint_head(t):
    i, j = t.i, t.j
    if t.face == "front":
        if j == 2:
            return _brass(t, 0.1)                       # brow band
        if j == 3 and 1 <= i <= 6:
            return EBONY[0]                             # visor slit
        if 4 <= j <= 6 and i in (3, 4):
            return EBONY[0] if j % 2 == 0 else _ebony(t, -0.2)   # breathing holes
        return _ebony(t)
    if t.face in ("left", "right"):
        row = HORSE_SIDE[j]
        col = i if t.face == "left" else 7 - i          # horse muzzle toward the front
        ch = row[col]
        if ch == "B":
            return _brass(t)
        if ch == "I":
            return pick(IVORY, 0.7 + (hash3(t.tx, t.ty, 2, 522) - 0.5) * 0.3, t.tx, t.ty)
        if ch == "k":
            return EBONY[0]
        return _ebony(t)
    if t.face == "top":
        # brass mane crest running front to back
        if i in (3, 4):
            return _brass(t, 0.15 if t.j % 2 == 0 else -0.1)
        return _ebony(t)
    if t.face == "back":
        if j == 2:
            return _brass(t)
        return _ebony(t, -0.05)
    return _ebony(t, -0.2)


def _paint_body(t):
    i, j = t.i, t.j
    if t.face == "front":
        if j == 0:
            return _brass(t, 0.1)                        # gorget rim
        if j == 9:
            return _brass(t)                             # belt
        if j == 10 and i in (3, 4):
            return _brass(t, 0.2)                        # buckle
        # ivory knight emblem on the chest
        emblem = {(3, 2), (4, 2), (2, 3), (3, 3), (4, 3), (5, 3), (3, 4), (5, 4), (3, 5), (4, 5), (2, 6), (3, 6),
                  (4, 6), (5, 6)}
        if (i, j) in emblem:
            return pick(IVORY, 0.75, t.tx, t.ty)
        if abs(i - 3.5) > 3:
            return _ebony(t, -0.1)
        return _ebony(t, 0.05)
    if t.face == "back":
        if j == 9:
            return _brass(t, -0.1)
        return _ebony(t, -0.05 if i % 4 else -0.15)
    if t.is_side and j == 9:
        return _brass(t, -0.05)
    return _ebony(t)


def _paint_arm(t):
    j = t.j
    if t.face == "top":
        return _brass(t, 0.05)                           # pauldron
    if t.is_side and j <= 2:
        return _brass(t, 0.1 if j == 0 else -0.05) if j != 1 else _ebony(t, 0.1)
    if t.is_side and j in (9, 10):
        return _brass(t, -0.1) if j == 9 else _ebony(t)
    return _ebony(t)


def _paint_leg(t, leggings):
    j = t.j
    if leggings:
        if t.is_side and j == 0:
            return _brass(t)
        if t.face == "front" and j in (5, 6):
            return _brass(t, 0.1 if j == 5 else -0.1)     # knee cop
        return _ebony(t)
    # boots: lower part of the leg box (and the sole)
    if t.face == "bottom":
        return _ebony(t, -0.3)
    if j < 7 or t.face == "top":
        return None
    if t.is_side and j == 7:
        return _brass(t, 0.1)
    if t.face == "front" and j >= 10:
        return _ebony(t, 0.12)
    return _ebony(t)


def _armor(leggings):
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    if leggings:
        for t in BODY.texels():
            # only the waist part of the body box is covered by leggings
            if (t.is_side and t.j < 8) or t.face == "top":
                continue
            c = _brass(t) if (t.is_side and t.j == 8) else _ebony(t, -0.05)
            img.putpixel((t.tx, t.ty), c)
        for t in LEG.texels():
            img.putpixel((t.tx, t.ty), _paint_leg(t, True))
        return img
    for t in HEAD.texels():
        img.putpixel((t.tx, t.ty), _paint_head(t))
    for t in BODY.texels():
        img.putpixel((t.tx, t.ty), _paint_body(t))
    for t in ARM.texels():
        img.putpixel((t.tx, t.ty), _paint_arm(t))
    for t in LEG.texels():
        c = _paint_leg(t, False)
        if c is not None:
            img.putpixel((t.tx, t.ty), c)
    return img


def generate():
    out = {
        "textures/item/knight_helmet.png": _sprite(KNIGHT_HELMET),
        "textures/item/knight_chestplate.png": _sprite(KNIGHT_CHESTPLATE),
        "textures/item/knight_leggings.png": _sprite(KNIGHT_LEGGINGS),
        "textures/item/knight_boots.png": _sprite(KNIGHT_BOOTS),
        "textures/item/rook_shield.png": _sprite(ROOK_SHIELD),
        "textures/item/bishop_sword.png": _sprite(BISHOP_SWORD),
        "textures/item/king_pickaxe.png": _sprite(KING_PICKAXE),
        "textures/item/queen_tribow.png": _tribow(-1),
        "textures/item/lab_document.png": _document(),
        "textures/entity/equipment/humanoid/knight.png": _armor(False),
        "textures/entity/equipment/humanoid_leggings/knight.png": _armor(True),
    }
    for k in range(3):
        out[f"textures/item/queen_tribow_pulling_{k}.png"] = _tribow(k)
    return out


def _model(parent, layer, display=None):
    m = {"parent": parent, "textures": {"layer0": layer}}
    if display:
        m["display"] = display
    return m


def json_files():
    ns = "thechesspeadoor"
    files = {}
    simple = {"knight_helmet": "item/generated", "knight_chestplate": "item/generated",
              "knight_leggings": "item/generated", "knight_boots": "item/generated",
              "bishop_sword": "item/handheld", "king_pickaxe": "item/handheld",
              "lab_document": "item/generated"}
    for name, parent in simple.items():
        files[f"models/item/{name}.json"] = _model("minecraft:" + parent, f"{ns}:item/{name}")
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model", "model": f"{ns}:item/{name}"}}
    # rook shield: a flat held shield, raised in front of the body while blocking
    # held: a bigger version of the generated-item transforms; blocking: raised face-on toward the middle
    shield_display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.75, 0.75, 0.75]},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.75, 0.75, 0.75]},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.8, 0.8, 0.8]},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.8, 0.8, 0.8]},
    }
    blocking_display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [-1, 4, 2], "scale": [0.8, 0.8, 0.8]},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [1, 4, 2], "scale": [0.8, 0.8, 0.8]},
        "firstperson_righthand": {"rotation": [0, -10, 0], "translation": [-3, 4, -1], "scale": [1.0, 1.0, 1.0]},
        "firstperson_lefthand": {"rotation": [0, 10, 0], "translation": [3, 4, -1], "scale": [1.0, 1.0, 1.0]},
    }
    files["models/item/rook_shield.json"] = _model("minecraft:item/generated", f"{ns}:item/rook_shield", shield_display)
    files["models/item/rook_shield_blocking.json"] = _model("minecraft:item/generated", f"{ns}:item/rook_shield",
                                                            blocking_display)
    files["items/rook_shield.json"] = {"model": {
        "type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": {"type": "minecraft:model", "model": f"{ns}:item/rook_shield"},
        "on_true": {"type": "minecraft:model", "model": f"{ns}:item/rook_shield_blocking"},
    }}
    # queen tri-bow: vanilla bow display transforms + pulling frames (same thresholds as bow.json)
    files["models/item/queen_tribow.json"] = _model("minecraft:item/bow", f"{ns}:item/queen_tribow")
    for k in range(3):
        files[f"models/item/queen_tribow_pulling_{k}.json"] = _model("minecraft:item/bow",
                                                                    f"{ns}:item/queen_tribow_pulling_{k}")
    files["items/queen_tribow.json"] = {"model": {
        "type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": {"type": "minecraft:model", "model": f"{ns}:item/queen_tribow"},
        "on_true": {
            "type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
            "fallback": {"type": "minecraft:model", "model": f"{ns}:item/queen_tribow_pulling_0"},
            "entries": [
                {"threshold": 0.65, "model": {"type": "minecraft:model", "model": f"{ns}:item/queen_tribow_pulling_1"}},
                {"threshold": 0.9, "model": {"type": "minecraft:model", "model": f"{ns}:item/queen_tribow_pulling_2"}},
            ],
        },
    }}
    files["equipment/knight.json"] = {"layers": {
        "humanoid": [{"texture": f"{ns}:knight"}],
        "humanoid_leggings": [{"texture": f"{ns}:knight"}],
    }}
    return files
