"""v5 chess-stone ores (ARCHITECTURE §35/§39): ORIGINAL ore art on the v4 chess stone.

Every ore is the exact chess_stone texture (realm.chess_stone) with hand-placed mineral bodies whose shapes
say what they are before the colour does:

  coal      angular glossy black lumps, each sitting in a pale ash halo (black on dark slate needs the halo)
  iron      rounded pink-beige nodules with a rusty rim
  copper    orange nuggets streaked with verdigris green
  gold      fat bright nuggets with a white-hot glint
  redstone  scattered red grains in small clumps (+ a hotter "lit" texture and an emissive glow overlay)
  lapis     flat blue flakes with tiny pyrite-gold specks
  diamond   cut gems: a 5x5 brilliant and smaller facets, cyan with white stars
  emerald   hexagonal green columns

The bodies sit on a chessboard logic: the big clusters occupy opposite "squares" of an implicit 2x2 board
(top-left / bottom-right), small ones fill the other diagonal, so all eight read as a family.
Shading characters in the shape maps: h highlight, m mid, s shadow, d deep/outline, * sparkle, a accent.
"""
from PIL import Image

from .pixel import hash3, hexc, mix, ramp
from .realm import EBONY, IVORY, chess_stone

NS = "thechesspeadoor"

# 5-tone ramps: deep, shadow, mid, light, highlight (+ accent)
ORES = {
    "coal": dict(r=ramp("#050507", "#0e0e12", "#1b1b22", "#2f2f39", "#6c6b7c"), accent=hexc("#9a98ad"),
                 halo=True),
    "iron": dict(r=ramp("#4a2c22", "#7c5241", "#ae8068", "#d4ab90", "#f1d8c4"), accent=hexc("#8a3f22")),
    "copper": dict(r=ramp("#4a1e0f", "#8a3d1f", "#c4652f", "#e7955a", "#fbd0a0"), accent=hexc("#3f9c7f")),
    "gold": dict(r=ramp("#5e3f05", "#a4730b", "#dcae1c", "#f6d84a", "#fff7c2"), accent=hexc("#ffffff")),
    "redstone": dict(r=ramp("#3d0505", "#7d0b0b", "#c11717", "#f2382a", "#ff9c86"), accent=hexc("#ffd2c4")),
    "lapis": dict(r=ramp("#0a164f", "#152c86", "#2449b8", "#4472dc", "#a2c2ff"), accent=hexc("#e0c75e")),
    "diamond": dict(r=ramp("#0a3f46", "#148087", "#36c6c6", "#82ece4", "#eafffc"), accent=hexc("#ffffff")),
    "emerald": dict(r=ramp("#03361a", "#08702f", "#14a948", "#4bdc7b", "#ccffdc"), accent=hexc("#ffffff")),
}
LIT = dict(r=ramp("#6e0a06", "#b8170f", "#ff3a24", "#ff7a52", "#ffe0cf"), accent=hexc("#fff3e8"))

# ----------------------------------------------------------------- shapes
COAL = [
    (2, 2, [".hhm.",
            "hmmms",
            "hmsss",
            ".mss."]),
    (10, 9, ["hhm.",
             "hmms",
             "mmss",
             ".ss."]),
    (11, 2, ["hm",
             "ms"]),
    (3, 11, ["hm.",
             "mss"]),
    (7, 6, ["h.",
            "ms"]),
]
NUGGETS = [
    (2, 2, [".hm.",
            "hhms",
            "hmms",
            ".ss."]),
    (10, 10, [".hm.",
              "hmms",
              ".mss"]),
    (11, 3, ["hm",
             "ms"]),
    (3, 11, ["hhm",
             ".ms"]),
    (7, 7, ["h",
            "s"]),
    (13, 7, ["hm"]),
]
COPPER = [
    (2, 2, [".hma",
            "hhms",
            "ammss",
            ".ss."]),
    (10, 10, [".hm.",
              "hmas",
              ".mss"]),
    (11, 3, ["ha",
             "ms"]),
    (3, 11, ["hhm",
             ".as"]),
    (7, 7, ["h",
            "s"]),
    (13, 7, ["am"]),
]
GOLD = [
    (2, 2, [".*h.",
            "hhhm",
            "hmms",
            ".mss"]),
    (10, 10, [".hh.",
              "h*ms",
              ".mss"]),
    (11, 3, ["hm",
             "ms"]),
    (3, 11, ["hhm",
             ".ms"]),
    (7, 7, ["h",
            "s"]),
    (13, 7, ["hm"]),
]
SPECKS = [   # redstone: scattered grains, clumped in four groups
    (2, 2, ["h.m.",
            ".ms.",
            "m..h"]),
    (9, 2, [".h",
            "ms",
            "..",
            "h."]),
    (11, 9, ["hm.",
             ".sh",
             "m.s"]),
    (2, 10, [".h.",
             "hms",
             "..m"]),
    (6, 6, ["h.",
            ".s"]),
    (13, 13, ["h"]),
    (7, 13, ["m"]),
]
LAPIS = [
    (2, 2, [".hhm",
            "hmma",
            ".mss"]),
    (10, 9, ["hhm.",
             "mams",
             ".ss."]),
    (11, 3, ["hm",
             ".s"]),
    (3, 11, ["hmm",
             ".sa"]),
    (7, 7, ["hs"]),
    (13, 14, ["m"]),
]
DIAMOND = [
    (1, 1, ["..h..",
            ".h*m.",
            "hhmms",
            ".mss.",
            "..s.."]),
    (10, 9, ["..h..",
             ".hhm.",
             "hmmms",
             ".mss.",
             "..s.."]),
    (11, 2, [".h.",
             "hms",
             ".s."]),
    (2, 11, [".h.",
             "h*s",
             ".s."]),
    (7, 7, ["h",
            "s"]),
]
EMERALD = [
    (2, 1, [".h.",
            "hhm",
            "h*m",
            "hms",
            "hms",
            ".s."]),
    (11, 9, [".h.",
             "hhm",
             "hms",
             "mms",
             ".s."]),
    (11, 2, [".h",
             "hm",
             "ms"]),
    (4, 11, [".h",
             "hm",
             "ms"]),
    (7, 7, ["h",
            "s"]),
]
SHAPES = {"coal": COAL, "iron": NUGGETS, "copper": COPPER, "gold": GOLD, "redstone": SPECKS, "lapis": LAPIS,
          "diamond": DIAMOND, "emerald": EMERALD}
TONE = {"d": 0, "s": 1, "m": 2, "h": 3}


def _body(shapes):
    body = {}
    for ox, oy, rows in shapes:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    body[((ox + i) % 16, (oy + j) % 16)] = ch
    return body


def ore(kind, lit=False):
    spec = LIT if lit else ORES[kind]
    r, accent = spec["r"], spec["accent"]
    img = chess_stone()
    body = _body(SHAPES[kind])
    # seating: a dark socket below/right, a lit lip above/left (the mineral sits IN the stone)
    for (x, y) in list(body):
        for dx, dy, f in ((1, 0, 0.6), (0, 1, 0.65), (1, 1, 0.5), (-1, 0, 0.25), (0, -1, 0.25)):
            k = ((x + dx) % 16, (y + dy) % 16)
            if k in body:
                continue
            if ORES[kind].get("halo"):
                img.putpixel(k, mix(img.getpixel(k), IVORY[1], 0.4 if dy > 0 or dx > 0 else 0.22))   # ash halo
            elif dx < 0 or dy < 0:
                img.putpixel(k, mix(img.getpixel(k), IVORY[1], 0.18))
            else:
                img.putpixel(k, mix(img.getpixel(k), EBONY[0], f))
    for (x, y), ch in body.items():
        jitter = hash3(x, y, 1, 3101)
        if ch == "*":
            col = accent if kind not in ("gold",) else r[4]
        elif ch == "a":
            col = accent if jitter > 0.25 else mix(accent, r[1], 0.5)
        else:
            t = TONE[ch]
            if ch == "h" and jitter > 0.7:
                t = 4                                  # brightest glints on some highlight pixels
            elif ch == "m" and jitter > 0.85:
                t = 3
            col = r[t]
        img.putpixel((x, y), col)
    if lit:
        # lit redstone: the grains bleed light into the stone around them
        for (x, y) in list(body):
            for dx, dy in ((2, 0), (-2, 0), (0, 2), (0, -2), (1, 1), (-1, -1), (1, -1), (-1, 1)):
                k = ((x + dx) % 16, (y + dy) % 16)
                if k not in body:
                    img.putpixel(k, mix(img.getpixel(k), r[1], 0.22))
    return img


def redstone_glow():
    """Emissive overlay for the lit redstone ore: only the grains (and their cores) glow."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y), ch in _body(SPECKS).items():
        a = 230 if ch == "h" else 170 if ch == "m" else 110
        img.putpixel((x, y), LIT["r"][3][:3] + (a,))
    return img


KINDS = ["coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"]


def _b(n):
    return f"{NS}:block/{n}"


def generate_textures():
    out = {}
    for k in KINDS:
        out[f"textures/block/chess_{k}_ore.png"] = ore(k)
    out["textures/block/chess_redstone_ore_lit.png"] = ore("redstone", lit=True)
    out["textures/block/chess_redstone_ore_glow.png"] = redstone_glow()
    return out


def _lit_model():
    faces = ("down", "up", "north", "south", "west", "east")
    return {"parent": "minecraft:block/block",
            "textures": {"particle": _b("chess_redstone_ore_lit"), "all": _b("chess_redstone_ore_lit"),
                         "glow": _b("chess_redstone_ore_glow")},
            "elements": [
                {"from": [0, 0, 0], "to": [16, 16, 16],
                 "faces": {d: {"texture": "#all", "cullface": d} for d in faces}},
                {"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 12, "shade": False,
                 "faces": {d: {"texture": "#glow", "cullface": d} for d in faces}},
            ]}


def generate_json():
    files = {}
    for k in KINDS:
        n = f"chess_{k}_ore"
        files[f"models/block/{n}.json"] = {"parent": "minecraft:block/cube_all", "textures": {"all": _b(n)}}
        files[f"items/{n}.json"] = {"model": {"type": "minecraft:model", "model": _b(n)}}
        if k != "redstone":
            files[f"blockstates/{n}.json"] = {"variants": {"": {"model": _b(n)}}}
    files["models/block/chess_redstone_ore_on.json"] = _lit_model()
    files["blockstates/chess_redstone_ore.json"] = {"variants": {
        "lit=false": {"model": _b("chess_redstone_ore")},
        "lit=true": {"model": _b("chess_redstone_ore_on")},
    }}
    return files
