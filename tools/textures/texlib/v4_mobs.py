"""v4 mob textures: Golden Rook (the pawn miner shares texlib/miners.py) and the two v4 spawn eggs.

golden_rook.png        polished gold (the miners' turned-gold material: specular band, mirrored dark side,
                       engraved base ring), a friendly face painted on the tower (rosy cheeks, smile, arrow-slit
                       windows on the other sides), white eye cubes with big pupils, a violet crown gem, a bright
                       gold ingot.
golden_rook_eyes.png   emissive: pupil catch-lights, the crown gem, a faint warm rim on the ingot.
golden_rook_sparkle_N  emissive glints hopping across the gold (3 frames, like the v3 diamond/gold miners).
"""
import math

from PIL import Image

from . import rig
from .items import _egg
from .miners import GOLD, LIGHT, _bevel, _dot
from .pixel import fbm, hash3, hexc, mix, pick, ramp

INGOT = ramp("#5a3a06", "#8a5e0c", "#c08a14", "#e8b424", "#fcd84a", "#fff0a0", "#fffbe0")
GEM = ramp("#2a0a4a", "#4a1a7e", "#7a3ac0", "#b07aff", "#e8d4ff")
CHEEK = hexc("#ff8a6a")
MOUTH = hexc("#3a1a04")

def _gold(t, wp, wn):
    """Polished gold for a big body: like the miners' turned gold but with a narrow specular streak (large flat
    faces would wash out otherwise), mirrored dark bands and a soft warm gradient down the tower."""
    x, y, z = wp
    d = max(0.0, _dot(wn, LIGHT))
    v = 0.4 + 0.36 * d + _bevel(t)
    spec = 0.0
    if t.is_side:
        theta = math.atan2(x, -z)
        c = math.cos(theta + 0.55)
        spec = c
        v += 0.12 * c
        if c > 0.992:
            v = 0.9
        elif c < -0.55:
            v -= 0.14
        v += 0.06 * math.sin(y * 0.55)                    # horizon ripples in the mirror finish
        v -= 0.006 * (y + 15.0)                           # slightly darker toward the base
    v += (fbm(x * 0.4, y * 0.4, z * 0.4, seed=941) - 0.5) * 0.08
    return pick(GOLD, v, t.tx, t.ty, 0.15), False, spec


EYE_FRONT = ["WWW", "WKW", "WKw", "www"]       # W white, w lower-lid shade, K pupil


def generate_golden_rook():
    r = rig.parse("GoldenRookModel")
    W, H = r.tex_w, r.tex_h
    body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sparkles = [Image.new("RGBA", (W, H), (0, 0, 0, 0)) for _ in range(3)]
    for t, wp, wn in r.texels():
        n = t.cube.name
        e = None
        hi = 0.0
        d = max(0.0, _dot(wn, LIGHT))
        if n.startswith("eye_"):
            if t.face == "front":
                ch = EYE_FRONT[t.j][t.i]
                col = {"W": hexc("#fbf8f0"), "w": hexc("#d8cfc0"), "K": hexc("#120a04")}[ch]
                if (t.i, t.j) == (1, 1):
                    col = hexc("#2a1a0c")
                    e = (255, 255, 255, 200)                     # catch-light
            else:
                col = pick(GOLD, 0.45 + 0.35 * d, t.tx, t.ty, 0)  # gold eyelid rim
        elif n == "gem":
            col = pick(GEM, 0.4 + 0.5 * d + (0.15 if t.face == "front" and t.i == 0 and t.j == 0 else 0), t.tx, t.ty, 0)
            e = GEM[3][:3] + (190,)
        elif n == "ingot_bar":
            v = 0.45 + 0.45 * d + _bevel(t) + (0.12 if t.face == "top" else 0)
            col = pick(INGOT, v, t.tx, t.ty, 0.1)
            if t.face == "top" and t.j == 1 and t.i % 2 == 0:
                col = INGOT[6]
            hi = 1.0 if t.face == "top" else 0.0
            e = (255, 220, 120, 60)
        else:
            col, _, hi = _gold(t, wp, wn)
            if n.endswith("_hand"):
                col = mix(col, hexc("#3a2400"), 0.12)
            if n.startswith("merlon") and t.face == "top":
                col = pick(GOLD, 0.82, t.tx, t.ty, 0.1)
            if n == "tower" and t.face == "front":
                i, j = t.i, t.j
                if (i, j) in ((1, 7), (2, 7), (7, 7), (8, 7)):
                    col = mix(col, CHEEK, 0.6)                    # rosy cheeks
                if (i, j) in ((3, 9), (6, 9), (4, 10), (5, 10)):
                    col = MOUTH                                   # smile
                if (i, j) in ((4, 9), (5, 9)):
                    col = mix(col, MOUTH, 0.35)
            if n == "tower" and t.face in ("left", "right", "back"):
                if t.i in (4, 5) and 3 <= t.j <= 6:
                    col = mix(GOLD[0], hexc("#000000"), 0.3)     # arrow-slit window
                    if t.face == "back" and t.j == 3:
                        e = (255, 200, 90, 90)                    # a warm glow inside
            if n == "base" and t.is_side and t.j == 1 and (t.i // 2) % 2 == 0:
                col = mix(col, GOLD[2], 0.5)                      # engraved crenel band
        body.putpixel((t.tx, t.ty), col)
        if e:
            eyes.putpixel((t.tx, t.ty), e)
        if not n.startswith("eye_") and n != "gem":
            for f in range(3):
                h = hash3(t.tx, t.ty, f, 951)
                if (hi > 0.97 and h > 0.75) or h > 0.992:
                    sparkles[f].putpixel((t.tx, t.ty), (255, 255, 240, 235))
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        xx, yy = t.tx + dx, t.ty + dy
                        if 0 <= xx < W and 0 <= yy < H and sparkles[f].getpixel((xx, yy))[3] == 0:
                            sparkles[f].putpixel((xx, yy), (255, 226, 130, 100))
    base = "textures/entity/golden_rook/golden_rook"
    out = {base + ".png": body, base + "_eyes.png": eyes}
    for f in range(3):
        out[f"{base}_sparkle_{f}.png"] = sparkles[f]
    return out


# =============================================================================== spawn eggs

EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a", "#7a6d92")
GOLD_EGG = ramp("#4a2f07", "#6e4a0c", "#946812", "#ba8a1c", "#d9a92a", "#efc847", "#fbe17a")
PAL = {
    "o": hexc("#030204"), "y": hexc("#a98010"), "Y": hexc("#f0c42a"), "L": hexc("#fff4c8"),
    "R": hexc("#ff3a2a"), "r": hexc("#8c1010"), "Q": hexc("#ff4a3a"), "q": hexc("#7a1010"),
    "P": hexc("#8a909c"), "p": hexc("#41454f"), "b": hexc("#6b4a26"),
    "W": hexc("#fbf8f0"), "K": hexc("#120a04"), "C": hexc("#ff8a6a"), "G": hexc("#fff3b8"),
    "g": hexc("#6e4a0c"), "V": hexc("#b07aff"), "I": hexc("#ece6f6"),
}
EGGS = {
    "pawn_miner": (EBONY, [
        "................",
        "......oooo......",
        ".....oyYYYo.....",
        "....oyYYLYYo....",
        "....oooooooo....",
        "................",
        ".....R...R......",
        ".....r...r......",
        "..............Pp",
        "....QQ..QQ...bP.",
        "......Q...Q.b...",
        ".....Q...Q.b....",
        "................",
        ".....Q...Q......",
        "................",
        "................",
    ]),
    "golden_rook": (GOLD_EGG, [
        "...gg.gg.gg.....",
        "...gGgGgGgg.....",
        "...ggggVgggg....",
        "................",
        "................",
        ".....WW..WW.....",
        ".....WK..KW.....",
        ".....WK..KW.....",
        "....C......C....",
        "......K..K......",
        ".......KK.......",
        "................",
        "..G.........G...",
        "................",
        "....gGgGgGgG....",
        "................",
    ]),
}


def spawn_eggs():
    out = {}
    for name, (pal, overlay) in EGGS.items():
        img = _egg(pal)
        for y, row in enumerate(overlay):
            for x, ch in enumerate(row[:16]):
                if ch != ".":
                    img.putpixel((x, y), PAL[ch])
        out[f"textures/item/{name}_spawn_egg.png"] = img
    return out


def generate():
    out = generate_golden_rook()
    out.update(spawn_eggs())
    return out


def json_files():
    ns = "thechesspeadoor"
    files = {}
    for egg in EGGS:
        files[f"models/item/{egg}_spawn_egg.json"] = {"parent": "minecraft:item/generated",
                                                      "textures": {"layer0": f"{ns}:item/{egg}_spawn_egg"}}
        files[f"items/{egg}_spawn_egg.json"] = {"model": {"type": "minecraft:model",
                                                          "model": f"{ns}:item/{egg}_spawn_egg"}}
    return files
