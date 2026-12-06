"""v3 item sprites: chess_cannon (32x32 handheld), and the five v3 spawn eggs (16x16, same per-mob style
as texlib/items.py: a shaded egg body + hand-placed features that may break the silhouette).

The cannon is shaded per pixel in barrel space: an ebony barrel lying on the item diagonal (breech lower
left, muzzle upper right) wrapped in an ivory/ebony chessboard inlay, brass reinforcing rings, a brass
cascabel knob, a pistol grip with a trigger guard, and a pale-gold glowing lens in the muzzle.
"""
import math

from PIL import Image

from .items import OUTLINE, _egg
from .pixel import clamp, hash3, hexc, mix, pick, ramp

EBONY = ramp("#050407", "#0c0a10", "#16121b", "#221c29", "#30283a", "#43394f", "#5d5070", "#82749a")
IVORY = ramp("#5e5545", "#8a7f69", "#b0a58b", "#cfc5aa", "#e6ddc6", "#faf5e8")
BRASS = ramp("#2e200c", "#56401a", "#86652a", "#b48b3e", "#d8b25e", "#f2d68e", "#fff1c4")
WOOD = ramp("#1e0e06", "#341a0c", "#4e2914", "#6b3a1e", "#8a4f2a", "#a8683a")

# barrel axis
B0 = (6.0, 25.0)     # breech centre
B1 = (26.0, 5.5)     # muzzle centre
LIGHT = (-0.75, -0.65)


def _profile(u):
    """Barrel radius at u (0 = breech, 1 = muzzle) and the material band there."""
    if u < 0.0:
        return None
    if u < 0.08:
        return 3.4, "brass"                  # breech ring
    if u < 0.64:
        r = 4.1 - (u - 0.08) * 1.6
        band = "brass" if 0.37 < u < 0.42 else "inlay"
        return r, band
    if u < 0.71:
        return 3.6, "brass"                  # chase ring
    if u < 0.9:
        return 3.1 - (u - 0.71) * 0.8, "ebony"
    if u <= 1.03:
        return 3.7, "brass"                  # muzzle swell
    return None


def chess_cannon():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    ax, ay = B1[0] - B0[0], B1[1] - B0[1]
    L = math.hypot(ax, ay)
    dx, dy = ax / L, ay / L
    nx, ny = -dy, dx                         # barrel "up" normal (towards the upper left)
    solid = {}
    for y in range(32):
        for x in range(32):
            px, py = x + 0.5 - B0[0], y + 0.5 - B0[1]
            along = px * dx + py * dy
            across = px * nx + py * ny
            u = along / L
            col = None
            prof = _profile(u)
            if prof is not None and abs(across) <= prof[0]:
                r, band = prof
                c = across / r                                  # -1..1 around the barrel
                lit = 0.55 + 0.45 * (-c) * 0.9 - 0.15 * c * c
                spec = max(0.0, 1.0 - abs(c + 0.45) * 4.0)
                if band == "brass":
                    col = pick(BRASS, lit * 0.85 + spec * 0.4, x, y, 0.15)
                elif band == "ebony":
                    col = pick(EBONY, lit * 0.75 + spec * 0.5, x, y, 0.15)
                else:
                    # chessboard inlay wrapped round the barrel: squares in (along, angle)
                    sq = (int(math.floor(along / 3.2)) + (1 if c > 0.0 else 0)) % 2
                    if sq:
                        col = pick(IVORY, lit * 0.8 + spec * 0.35, x, y, 0.0)
                    else:
                        col = pick(EBONY, lit * 0.7 + spec * 0.5, x, y, 0.0)
                if abs(abs(across) - r) < 0.55:
                    col = mix(col, EBONY[0], 0.35)
            # cascabel knob behind the breech
            kx, ky = B0[0] - dx * 2.4, B0[1] - dy * 2.4
            dk = math.hypot(x + 0.5 - kx, y + 0.5 - ky)
            if col is None and dk < 1.9:
                col = pick(BRASS, 0.75 - (x + 0.5 - kx) * 0.15 - (y + 0.5 - ky) * 0.15, x, y, 0)
            # pistol grip: hangs down-right from the barrel's lower side near the breech
            gu = 0.22
            gx0, gy0 = B0[0] + ax * gu, B0[1] + ay * gu
            gdx, gdy = 0.42, 0.91                                # grip direction
            qx, qy = x + 0.5 - gx0, y + 0.5 - gy0
            g_along = qx * gdx + qy * gdy
            g_across = qx * -gdy + qy * gdx
            if col is None and 1.0 < g_along < 10.0 and abs(g_across) < 2.2 + g_along * 0.06:
                w = 2.2 + g_along * 0.06
                v = 0.55 - g_across / w * 0.35 + (hash3(int(g_along * 2), 0, 0, 5) - 0.5) * 0.15
                col = pick(WOOD, v, x, y, 0.2)
                if int(g_along) % 3 == 0 and abs(g_across) < w - 0.6:
                    col = mix(col, WOOD[1], 0.4)                 # grip checkering
                if g_along > 9.0:
                    col = pick(BRASS, 0.6, x, y, 0)               # butt cap
            # trigger guard loop in front of the grip
            tgx, tgy = gx0 + dx * 3.0 + gdx * 2.6, gy0 + dy * 3.0 + gdy * 2.6
            dt = math.hypot(x + 0.5 - tgx, y + 0.5 - tgy)
            if col is None and 1.3 < dt < 2.3 and (x + 0.5 - tgx) * gdx + (y + 0.5 - tgy) * gdy > -1.0:
                col = pick(BRASS, 0.55, x, y, 0)
            if col is not None:
                solid[(x, y)] = True
                img.putpixel((x, y), col[:3] + (255,))
    # the muzzle face (seen slightly from the front): brass lip, dark bore, glowing lens
    for y in range(32):
        for x in range(32):
            px, py = x + 0.5 - B1[0], y + 0.5 - B1[1]
            a = px * dx + py * dy
            b = px * nx + py * ny
            e = (a / 2.0) ** 2 + (b / 3.7) ** 2
            if e <= 1.0:
                if e > 0.55:
                    col = pick(BRASS, 0.9 - b * 0.08, x, y, 0)
                elif e > 0.2:
                    col = hexc("#1a1208")
                else:
                    col = hexc("#fff8d8")
                if 0.2 < e <= 0.55 and b < 0:
                    col = hexc("#ffd970")
                img.putpixel((x, y), col)
                solid[(x, y)] = True
    # dark outline
    out = img.copy()
    for y in range(32):
        for x in range(32):
            if (x, y) in solid:
                continue
            if any((x + ox, y + oy) in solid for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), OUTLINE)
    return out


# ------------------------------------------------------------------------------- spawn eggs

DIAMOND = ramp("#0a2a33", "#12505e", "#1f7f8e", "#3fb6c2", "#7fe3e8", "#c8fbff", "#ffffff")
GOLD = ramp("#3a2606", "#6a460c", "#a06e14", "#d09a22", "#f0c43c", "#ffe27a", "#fff6c8")
COPPER = ramp("#2e130a", "#4f2412", "#7a3a1c", "#a8552a", "#c8703a", "#e09058", "#f4b88a")
SPIDER = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a", "#7a6d92")
BIRD = ramp("#0c2c3a", "#16506a", "#2a7fa0", "#4fb4d4", "#8fdcf0", "#d4f6ff", "#ffffff")

PAL = {
    "o": OUTLINE,
    "Y": hexc("#ffe066"), "y": hexc("#c9a020"),          # helmet yellow
    "L": hexc("#fff8d0"),                                 # lamp
    "R": hexc("#ff3a2a"), "r": hexc("#8c1010"),          # red eyes
    "V": hexc("#d49bff"), "v": hexc("#6a2aa8"),
    "C": hexc("#c8fbff"), "c": hexc("#3fb6c2"),          # diamond
    "G": hexc("#ffe27a"), "g": hexc("#a06e14"),          # gold
    "K": hexc("#050406"), "W": hexc("#ffffff"),
    "I": hexc("#e8dfc8"), "i": hexc("#a89e86"),          # ivory
    "N": hexc("#5fc8a0"), "n": hexc("#2f7a62"),          # verdigris
    "P": hexc("#8c8494"), "p": hexc("#4a4452"),          # pickaxe steel/handle
    "B": hexc("#e0b85e"), "b": hexc("#6b4a26"),          # wood/brass handle
    "E": hexc("#7fe0ff"),                                 # emissive-looking cyan eyes
}

EGGS = {
    "diamond_rook_miner": (DIAMOND, [
        "...oo.oo.oo.....",
        "...oCoCcoCo.....",
        "...oyyYYYyyo....",
        "...oyYYLYYyo....",
        "...oooooooooo...",
        "................",
        "....R......R....",
        "....r......r....",
        "................",
        "...ccccccccc..Pp",
        "..............bP",
        ".............b..",
        "............b...",
        "................",
        "...cCcCcCcCc....",
        "................",
    ]),
    "golden_knight_miner": (GOLD, [
        "......o.........",
        ".....oGo........",
        "....oyYYYo......",
        "....oYYLYYo.....",
        "....oooooooo....",
        "................",
        ".....R..........",
        ".....r.....g....",
        "..........g.....",
        "..........g.....",
        "...gggggggg...Pp",
        "..............bP",
        ".............b..",
        "............b...",
        "...gGgGgGgGg....",
        "................",
    ]),
    "copper_bishop_miner": (COPPER, [
        "......oo........",
        ".....oNno.......",
        "....oyYYYo......",
        "...oyYLLYYo.....",
        "...ooooooooo....",
        "........n.......",
        "....R..n..R.....",
        "....r.n...r.....",
        "......N.........",
        "...NnN....N.....",
        "...........n..Pp",
        "......N.......bP",
        "..N..........b..",
        "............b...",
        "...nNnNnNnNn....",
        "................",
    ]),
    "diamond_bird": (BIRD, [
        "................",
        "................",
        "................",
        "...........oo...",
        "..........oCCo..",
        "W........oCWCo..",
        "Co......oCCCo...",
        "oCo....oCCCo....",
        ".oCo..oCCCo..E..",
        "..oCooCCCo.....o",
        "...oCCCCo....ooo",
        "....oCCo........",
        ".....oo.........",
        "................",
        "................",
        "................",
    ]),
    "chess_spider": (SPIDER, [
        "................",
        "...o.o.o.o.o....",
        "...oIoIoIoIo....",
        "................",
        "................",
        "i..............i",
        ".I...W....W...I.",
        "..I..K....K..I..",
        "i..I........I..i",
        ".I.....ww.....I.",
        "..I..........I..",
        ".I............I.",
        "I..............I",
        "................",
        "................",
        "................",
    ]),
}
PAL["w"] = hexc("#e8dfc8")


def spawn_eggs():
    out = {}
    for name, (pal, overlay) in EGGS.items():
        img = _egg(pal)
        for y, row in enumerate(overlay):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), PAL[ch])
        out[f"textures/item/{name}_spawn_egg.png"] = img
    return out


def generate():
    out = spawn_eggs()
    out["textures/item/chess_cannon.png"] = chess_cannon()
    return out


def json_files():
    ns = "thechesspeadoor"
    files = {}
    for egg in EGGS:
        files[f"models/item/{egg}_spawn_egg.json"] = {"parent": "minecraft:item/generated",
                                                      "textures": {"layer0": f"{ns}:item/{egg}_spawn_egg"}}
        files[f"items/{egg}_spawn_egg.json"] = {"model": {"type": "minecraft:model", "model": f"{ns}:item/{egg}_spawn_egg"}}
    files["models/item/chess_cannon.json"] = {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": f"{ns}:item/chess_cannon"},
        "display": {
            "thirdperson_righthand": {"rotation": [0, -90, 30], "translation": [0, 3, 1], "scale": [0.9, 0.9, 0.9]},
            "thirdperson_lefthand": {"rotation": [0, 90, -30], "translation": [0, 3, 1], "scale": [0.9, 0.9, 0.9]},
            "firstperson_righthand": {"rotation": [0, -90, 20], "translation": [1.13, 3.2, 1.13], "scale": [0.75, 0.75, 0.75]},
            "firstperson_lefthand": {"rotation": [0, 90, -20], "translation": [1.13, 3.2, 1.13], "scale": [0.75, 0.75, 0.75]},
        },
    }
    files["items/chess_cannon.json"] = {"model": {"type": "minecraft:model", "model": f"{ns}:item/chess_cannon"}}
    return files
