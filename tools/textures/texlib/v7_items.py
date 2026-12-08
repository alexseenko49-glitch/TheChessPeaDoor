"""v7 items (ARCHITECTURE.md §45/§48): food, Trian items, the Black Crown trophy and 14 spawn eggs (16x16).

trian_compass is angle based like the vanilla compass: 32 needle frames trian_compass_00..31 (frame 16 = needle up,
24 = right, 0 = down, 8 = left, as vanilla) and an item definition
    condition has_component minecraft:lodestone_tracker
      true  -> range_dispatch minecraft:compass target "lodestone" (points at the tracked position)
      false -> range_dispatch minecraft:compass target "none"      (needle spins: the compass is 'searching')
so the Code side points it at a structure by giving the stack a LodestoneTracker(Optional.of(GlobalPos), false).
"""
import math

from PIL import Image

from . import items as old_items
from .pixel import clamp, from_map, hexc, pick, ramp

NS = "thechesspeadoor"
OUT = hexc("#0b0910")

BASE = {
    "o": OUT, "K": hexc("#050407"), "W": hexc("#fbf6ea"),
    # ebony / ivory
    "e": hexc("#1c1722"), "E": hexc("#3c3348"), "f": hexc("#6a5d80"),
    "i": hexc("#a99f88"), "I": hexc("#e6dfca"),
    # greens
    "l": hexc("#1d4127"), "L": hexc("#3d7a48"),
    "g": hexc("#0b3d1f"), "G": hexc("#2fa055"), "H": hexc("#93ec9f"), "h": hexc("#d4ffd8"),
    # meat
    "p": hexc("#c0606a"), "P": hexc("#ec9aa0"), "q": hexc("#8a3842"),
    "c": hexc("#6b3a1e"), "C": hexc("#a3622f"), "d": hexc("#3f1f10"),
    "m": hexc("#3a2b38"), "M": hexc("#5e4a5c"), "n": hexc("#7d6679"),
    "b": hexc("#cfc5b0"), "B": hexc("#f3ecdb"),
    # gold / metals / glass
    "y": hexc("#7a540e"), "Y": hexc("#d2a12c"), "Z": hexc("#fbe07c"),
    "r": hexc("#8c1010"), "R": hexc("#ff3a2a"),
    "s": hexc("#4b4f5c"), "S": hexc("#8a90a0"), "a": hexc("#c9d7e8"),
    # pie / omelette
    "t": hexc("#8a5a28"), "T": hexc("#c58a45"), "u": hexc("#e8b86a"),
    "v": hexc("#4a3a12"), "V": hexc("#8a7a3a"), "w": hexc("#c4b25e"),
    "x": hexc("#5a3a22"), "X": hexc("#7c5232"),
}

MAPS = {
    "chess_berries": [
        "................",
        ".........ll.....",
        "........lLLl....",
        ".......lLl......",
        "......oo.oo.....",
        ".....oeEoIBo....",
        "....oeEfoIBBo...",
        "....oeeEoiIIo...",
        "...ooeeooIiio...",
        "..oIBoooeEoo....",
        "..oIBBoeEfeo....",
        "..oiIIoeeEeo....",
        "..oiiIooeeo.....",
        "...oiio.oo......",
        "....oo..........",
        "................",
    ],
    "raw_checker_pork": [
        "................",
        "................",
        "......oooo......",
        "....ooPPPPoo....",
        "...oPPPPpPPPo...",
        "..oPPpPPPPpPPo..",
        "..oPPPPbBPPPPo..",
        ".oPpPPPBbPPpPPo.",
        ".oPPPPPPPPPPPo..",
        ".oqPPpPPPPpPqo..",
        ".oKWqPPPPPqo....",
        "..oWKWqqqqo.....",
        "...oWKWKWo......",
        "....oKWKo.......",
        ".....ooo........",
        "................",
    ],
    "cooked_checker_pork": [
        "................",
        "................",
        "......oooo......",
        "....ooCCCCoo....",
        "...oCCCCcCCCo...",
        "..oCCcCCCCcCCo..",
        "..oCCCCbBCCCCo..",
        ".oCcCCCBbCCcCCo.",
        ".oCCCCCCCCCCCo..",
        ".odCCcCCCCcCdo..",
        ".oKidCCCCCdo....",
        "..oiKidddddo....",
        "...oiKiKio......",
        "....oKiKo.......",
        ".....ooo........",
        "................",
    ],
    "raw_ebony_chicken": [
        "................",
        "................",
        ".......oooo.....",
        "......onMMMo....",
        ".....onMMMMMo...",
        ".....oMMMmMMo...",
        ".....oMmMMMMo...",
        "......oMMMMmo...",
        "......omMMMo....",
        ".....obommo.....",
        "....obBoo.......",
        "...obBo.........",
        "..oBBbo.........",
        "..obbo..........",
        "...oo...........",
        "................",
    ],
    "cooked_ebony_chicken": [
        "................",
        "................",
        ".......oooo.....",
        "......oXccCo....",
        ".....oXcxccco...",
        ".....oxccxcco...",
        ".....ocxcccxo...",
        "......occxcdo...",
        "......odccdo....",
        ".....obodd......",
        "....obBoo.......",
        "...obBo.........",
        "..oBBbo.........",
        "..obbo..........",
        "...oo...........",
        "................",
    ],
    "ebony_egg": [
        "................",
        "................",
        "......oooo......",
        ".....oeEEeo.....",
        "....oeEffEeo....",
        "....oefEEeeo....",
        "...oeEfEeeeeo...",
        "...oeEEeeeeKo...",
        "...oeEeeeeeKo...",
        "...oeeeeeeKKo...",
        "...oeeeeeKKKo...",
        "....oeeeKKKo....",
        "....oeKKKKKo....",
        ".....oKKKKo.....",
        "......oooo......",
        "................",
    ],
    "ebony_omelette": [
        "................",
        "................",
        "................",
        "................",
        "....oooooooo....",
        "..oowVwwKwwVwoo.",
        ".owwVwKwwwwwVwwo",
        ".oVwwwwwVwKwwwVo",
        ".oxwwVwwwwwwVwxo",
        "..oxXXXXXXXXXxo.",
        "..oxXXXXXXXXxxo.",
        "...oxxXXXXxxxo..",
        "....ooxxxxxoo...",
        "......oooo......",
        "................",
        "................",
    ],
    "chess_berry_pie": [
        "................",
        "................",
        "................",
        "................",
        "....oooooooo....",
        "..ooTuTuTuTuToo.",
        ".oTKTuTKTuTKTuTo",
        ".ouTWTuTWTuTWTuo",
        ".oTKTuTKTuTKTuTo",
        ".ouTWTuTWTuTWTuo",
        ".otTTTTTTTTTTTto",
        "..ottttttttttto.",
        "...otttttttttto.",
        "....oooooooooo..",
        "................",
        "................",
    ],
    "checker_hide": [
        "................",
        "..oo........oo..",
        ".oKWoooooooooWo.",
        ".oWKWKWKWKWKWKo.",
        "..oWKWKWKWKWKWo.",
        "..oKWKWKWKWKWKo.",
        "..oWKWKWKWKWKWo.",
        "..oKWKWKWKWKWKo.",
        "..oWKWKWKWKWKWo.",
        "..oKWKWKWKWKWKo.",
        "..oWKWKWKWKWKWo.",
        ".oKWKWKWKWKWKWKo",
        ".oWoooooooooooKo",
        "..o..........oo.",
        "................",
        "................",
    ],
    "trian_shard": [
        "................",
        "........o.......",
        ".......ohg......",
        ".......ohGo.....",
        "......ohHGgo....",
        "......ohHGgo....",
        ".....ohHGGgo....",
        ".....ohGGGgo....",
        "....ohHGGGggo...",
        "....ohGGGGggo...",
        "...ohHGGGGgggo..",
        "...ohGGGGgggg o.",
        "..ooooooooooooo.",
        "................",
        "................",
        "................",
    ],
    "trian_tonic": [
        "................",
        "......oooo......",
        "......oyyo......",
        ".......oo.......",
        "......oaao......",
        "......oaao......",
        ".....oaaaao.....",
        "....oaGGGGao....",
        "...oaGGhGGGGo...",
        "...oaGhhhGGGo...",
        "...oGhhhhhGgo...",
        "...oGGGGGGggo...",
        "...ogGGGGgggo...",
        "....oggggggo....",
        ".....oooooo.....",
        "................",
    ],
    "black_crown": [
        "................",
        "................",
        "................",
        "..o....o....o...",
        ".oZo..oZo..oZo..",
        ".oYo..oro..oYo..",
        ".oeEo.oEo.oEeo..",
        ".oeEEoeEeoEEeo..",
        ".oeEeeeEeeeEeo..",
        ".oeEeReeeReEeo..",
        ".oeeerreerreeo..",
        ".oYZYYZYYZYYYo..",
        ".oyyyyyyyyyyyo..",
        "..ooooooooooo...",
        "................",
        "................",
    ],
}


def _compass(frame):
    """Ebony case, gold rim, ivory/onyx checker dial, emerald triangle needle (frame 16 = up, clockwise)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    gold = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c")
    emer = ramp("#062614", "#12592d", "#2fa055", "#93ec9f")
    cx, cy = 7.5, 8.0
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx * 1.0, dy * 1.05)
            if r > 7.0:
                continue
            if r > 6.2:
                img.putpixel((x, y), OUT)
            elif r > 5.0:
                v = 0.55 + 0.4 * (-dx - dy) / 8.0
                img.putpixel((x, y), pick(gold, clamp(v), x, y, 0.2))
            else:
                dark = ((x // 2) + (y // 2)) % 2 == 0
                img.putpixel((x, y), hexc("#1d1a24") if dark else hexc("#3a3448"))
    # cardinal triangle pip at north
    img.putpixel((7, 2), gold[5])
    img.putpixel((8, 2), gold[5])
    ang = (frame - 16) / 32.0 * 2 * math.pi                    # clockwise from up
    ux, uy = math.sin(ang), -math.cos(ang)
    for k in range(0, 9):
        t = -1.5 + k * 0.6                                       # from tail to tip
        px, py = cx + ux * t, cy + uy * t
        ix, iy = int(round(px)), int(round(py))
        if 0 <= ix < 16 and 0 <= iy < 16:
            img.putpixel((ix, iy), emer[3] if t > 2.4 else (emer[2] if t > 0 else hexc("#e6dfca")))
    # pivot
    img.putpixel((7, 8), gold[5])
    return img


# ------------------------------------------------------------------------------------------- spawn eggs

P = {**old_items.COMMON,
     "G": hexc("#2fa055"), "H": hexc("#93ec9f"), "g": hexc("#0b3d1f"),
     "Y": hexc("#fbe07c"), "y": hexc("#a8781a"), "Z": hexc("#5a8cff"),
     "C": hexc("#ec9aa0"), "c": hexc("#8a3842"), "M": hexc("#5e4a5c"),
     "T": hexc("#6a5d80"), "w": hexc("#c9d7e8")}

E_EBONY = old_items.EBONY
E_ASH = old_items.ASH
E_IVORY = ramp("#6a6252", "#8c836e", "#aba28a", "#c6bea4", "#dcd5bc", "#ece7d4", "#f8f5ea")
E_GREEN = ramp("#02100a", "#051d10", "#0a2c18", "#103d22", "#17502d", "#1f663a")
E_WRAITH = ramp("#0c0b12", "#1a1826", "#2a2738", "#3d3a50", "#58546e", "#787290", "#9e98b5")

EGGS = {
    "black_sentinel": (E_EBONY, [
        "................",
        "................",
        "......oooo......",
        ".....oIoIoo.....",
        "....oRKoKRo.....",
        "..ooo.....o.....",
        ".oIIo......o....",
        ".oIbIo.....o....",
        ".oIbbIo....o....",
        ".oIbIo.....o.go.",
        ".oIIo......oGgo.",
        "..oo.......ogGo.",
        "............oo..",
        "................",
        "................",
        "................",
    ]),
    "checker_wraith": (E_WRAITH, [
        "................",
        "................",
        "................",
        "................",
        "......R..R......",
        "......r..r......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "...KWKWKWKWK....",
        "...WKWKWKWKW....",
        "....K.W.K.W.....",
        "................",
        "................",
    ]),
    "trian_hunter": (E_GREEN, [
        "................",
        "................",
        "................",
        "....o......o....",
        "....oGGGGGGo....",
        ".....oGHHGo.....",
        ".....oHKKHo.....",
        "......oGGo......",
        ".......oo.......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]),
    "trigon": (E_GREEN, [
        "................",
        "...G........G...",
        "..GH........HG..",
        "................",
        ".......o........",
        "......oHo.......",
        ".....oHGGo......",
        ".....oGWKGo.....",
        "....oGGKKGGo....",
        "....oGGGGGGgo...",
        "...ooooooooooo..",
        "................",
        "................",
        ".......G........",
        "......GHG.......",
        "................",
    ]),
    "checker_boar": (E_IVORY, [
        "................",
        "................",
        "................",
        "......KWKW......",
        ".....KWKWKW.....",
        "....WKWKWKWK....",
        "...WKKoWWoKKW...",
        "...KWWKWKWWK....",
        "....oCCCCCo.....",
        "....oCKCKCo.....",
        "...W.oCCCo.W....",
        "...Wo.....oW....",
        "................",
        "................",
        "................",
        "................",
    ]),
    "ebony_hen": (E_EBONY, [
        "................",
        "......oRo.......",
        ".....oRRo.......",
        "................",
        "....YYo.........",
        "....yYo..W......",
        "......o.........",
        ".....oRo........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]),
    "chess_citizen": (E_IVORY, [
        "................",
        "................",
        "................",
        "................",
        "......KKKK......",
        ".....K.ee.K.....",
        "......eKKe......",
        "................",
        ".....ybbbby.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]),
    "rook_guard": (E_IVORY, [
        "................",
        "...o.o.o.o.o....",
        "...oIoIoIoIo....",
        "...oIIIIIIIo....",
        "...oiZZiZZio....",
        "...oiiiiiiio....",
        "...oYYYYYYYo..S.",
        "..............S.",
        ".............SSS",
        ".............S.S",
        "..............S.",
        "..............S.",
        "..............S.",
        "................",
        "................",
        "................",
    ]),
}
for _kind, _crest in (("pawn", [".....oIIo......", "....oZoZo......"]),
                      ("knight", ["....oIIIo......", "...oIZIIIo.....", "...oIIoIIo....."]),
                      ("bishop", [".......Y........", "......oIo.......", ".....oIZIo......"]),
                      ("rook", ["....oIoIoIo.....", "....oIIIIIo.....", "....oZIIIZo....."]),
                      ("queen", ["....Y.Y.Y.......", "....YYYYY.......", "....oZIZo......."]),
                      ("king", [".......Y........", "......YYY.......", ".......Y........", "....oYYYYYo....."])):
    rows = ["................"] * 16
    for k, line in enumerate(_crest):
        rows[1 + k] = (line + "................")[:16]
    rows[12] = "...yYYYYYYYYy..."
    EGGS["white_" + _kind] = (E_IVORY, rows)


def _egg_img(pal, overlay):
    img = old_items._egg(pal)
    for y, row in enumerate(overlay):
        for x, ch in enumerate(row):
            if ch not in ". ":
                img.putpixel((x, y), P[ch])
    return img


ITEM_NAMES = list(MAPS) + ["trian_compass"]


def generate():
    out = {}
    for name, rows in MAPS.items():
        pal = dict(BASE)
        out[f"textures/item/{name}.png"] = from_map([r.replace(" ", ".") for r in rows], pal)
    for f in range(32):
        out[f"textures/item/trian_compass_{f:02d}.png"] = _compass(f)
    for egg, (pal, overlay) in EGGS.items():
        out[f"textures/item/{egg}_spawn_egg.png"] = _egg_img(pal, overlay)
    return out


def _gen_item(name, texture=None):
    return {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{texture or name}"}}


def _dispatch(target):
    entries = []
    # same entries as vanilla: frame 16 at 0, then 17.. at 0.5, 1.5 ...; wraps back to 16 at 31.5
    entries.append({"threshold": 0.0, "model": {"type": "minecraft:model", "model": f"{NS}:item/trian_compass_16"}})
    for k in range(1, 32):
        frame = (16 + k) % 32
        entries.append({"threshold": k - 0.5,
                        "model": {"type": "minecraft:model", "model": f"{NS}:item/trian_compass_{frame:02d}"}})
    entries.append({"threshold": 31.5,
                    "model": {"type": "minecraft:model", "model": f"{NS}:item/trian_compass_16"}})
    return {"type": "minecraft:range_dispatch", "property": "minecraft:compass", "scale": 32.0, "target": target,
            "entries": entries}


def json_files():
    files = {}
    for name in MAPS:
        files[f"models/item/{name}.json"] = _gen_item(name)
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}}
    for f in range(32):
        files[f"models/item/trian_compass_{f:02d}.json"] = _gen_item(f"trian_compass_{f:02d}")
    files["models/item/trian_compass.json"] = _gen_item("trian_compass", "trian_compass_16")
    files["items/trian_compass.json"] = {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component",
        "component": "minecraft:lodestone_tracker",
        "on_true": _dispatch("lodestone"), "on_false": _dispatch("none")}}
    for egg in EGGS:
        files[f"models/item/{egg}_spawn_egg.json"] = _gen_item(f"{egg}_spawn_egg")
        files[f"items/{egg}_spawn_egg.json"] = {"model": {"type": "minecraft:model",
                                                          "model": f"{NS}:item/{egg}_spawn_egg"}}
    return files
