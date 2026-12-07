"""Spawn egg textures (16x16) in the 1.21.5+ per-mob style: a shaded egg body with a dark outline
and hand-placed pixel features (crowns, ears, merlons, faces) that may break the egg silhouette."""
from PIL import Image

from .pixel import hexc, pick, ramp

EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a", "#7a6d92")
ASH = ramp("#121115", "#1f1d23", "#2e2b33", "#413d46", "#57525c", "#716b74", "#8d878f")
OUTLINE = hexc("#030204")

COMMON = {
    "o": OUTLINE,
    "I": hexc("#e8dfc8"), "i": hexc("#a89e86"),          # ivory light / shade
    "B": hexc("#e0b85e"), "b": hexc("#8a6526"),          # brass light / shade
    "R": hexc("#ff3a2a"), "r": hexc("#8c1010"),          # red eye / glow
    "V": hexc("#d49bff"), "v": hexc("#6a2aa8"),          # violet
    "A": hexc("#ffb040"),                                 # amber
    "K": hexc("#050406"), "W": hexc("#fff6e4"),
    "P": hexc("#ddd5c6"), "p": hexc("#9d9486"),          # porcelain
    "g": hexc("#5c5762"), "G": hexc("#9b95a0"),          # claw grey
    "e": hexc("#28212f"), "E": hexc("#54486a"),          # ebony fill / highlight
    "D": hexc("#3a2b33"), "d": hexc("#1c1419"),          # churned earth (v5 giant boss)
    "S": hexc("#b9a3c9"),                                 # dust
}

# Each egg: body ramp and a 16x16 feature overlay drawn on top of the shaded egg ('.' = keep).
EGGS = {
    # v5: the giant rising from the earth: battlement crown, huge red eyes, teeth, claws gripping the ground
    "giant_chess_monster": (ASH, [
        "...o.o.o.o.o....",
        "...oIoIoIoIo....",
        "...obbbbbbbo....",
        "...oPPPPPPPo....",
        "...oPRRPRRPo....",
        "...oPrKPKrPo....",
        "...opPPPPPpo....",
        "...oKWKWKWKo....",
        "...oKKWKWKKo....",
        "g..oppppppp...g.",
        "Gg..........gG..",
        "GgG........GgG..",
        "DDDDSDDDDDSDDDDD",
        "dDdDdDdDdDdDdDdD",
        "................",
        "................",
    ]),
    "chess_monster": (ASH, [
        "....o..o..o.....",
        "....oIoIoIo.....",
        "....obbbbbo.....",
        "....oPPPPPPo....",
        "...oPKpPpKPo....",
        "...oPRKPKRPo....",
        "...opPPPPPpo....",
        "...oKPKPKPKo....",
        "...opKKKKKpo....",
        "..g.oppppo..g...",
        "..G..........G..",
        ".gG..........Gg.",
        ".G.G........G.G.",
        "G..............G",
        "................",
        "................",
    ]),
    "pawn": (EBONY, [
        "................",
        "......oooo......",
        ".....oEeeeo.....",
        ".....oeeeeo.....",
        "................",
        ".....R....R.....",
        "......r..r......",
        "................",
        "....IIiIIiII....",
        "................",
        "................",
        "................",
        "................",
        "...bBBbBBbBBb...",
        "................",
        "................",
    ]),
    "knight": (EBONY, [
        "....oo....oo....",
        "....oIo..oIo....",
        "....oeo..oeo....",
        "............o...",
        "......II....oo..",
        ".....R.II...eo..",
        "......r.II..eo..",
        ".........I..o...",
        "....bBBbBBb.....",
        "................",
        "................",
        "................",
        "................",
        "...IiIiIiIiI....",
        "................",
        "................",
    ]),
    "bishop": (EBONY, [
        ".......oo.......",
        ".......IIo......",
        "......o..o......",
        "......o.vo......",
        ".....o..v.o.....",
        ".....o.v..o.....",
        "....RR...RR.....",
        ".....W...W......",
        "................",
        "....bBBBBBBb....",
        "................",
        "......BBB.......",
        ".......B........",
        "................",
        "...IiIiIiIiI....",
        "................",
    ]),
    "rook": (EBONY, [
        "..ooo.oooo.ooo..",
        "..oEo.oEeo.oeo..",
        "..oeoooeeoooeo..",
        "..oBBbBBbBBbBo..",
        "................",
        "................",
        ".....K....K.....",
        ".....A....A.....",
        ".....A....A.....",
        "................",
        "................",
        "......bBBb......",
        "......bKKb......",
        "......bKKb......",
        "................",
        "................",
    ]),
    "queen": (EBONY, [
        "...I..I.I..I....",
        "...o..oIo..o....",
        "...Bo.oBo.oB....",
        "...oBoBvBoBo....",
        "...oBBBBBBBo....",
        "................",
        ".....V....V.....",
        ".....v....v.....",
        "......o..o......",
        "................",
        "......bBb.......",
        ".....b...b......",
        "................",
        "...bBBbBBbBBb...",
        "................",
        "................",
    ]),
    "king": (EBONY, [
        ".......oBo......",
        "......oBBBo.....",
        ".......oBo......",
        ".....oobBboo....",
        "....oBBBBBBBo...",
        "....oBvBRBvBo...",
        "................",
        ".....V....V.....",
        ".....v....v.....",
        "................",
        "....IKIIKIIKI...",
        "................",
        "................",
        "...bBBbBBbBBb...",
        "................",
        "................",
    ]),
}

# egg silhouette (row -> (first col, last col)), classic 10-wide egg
EGG_ROWS = {2: (6, 9), 3: (5, 10), 4: (4, 11), 5: (4, 11), 6: (3, 12), 7: (3, 12), 8: (3, 12),
            9: (3, 12), 10: (3, 12), 11: (3, 12), 12: (3, 12), 13: (4, 11), 14: (5, 10), 15: (6, 9)}


def _egg(pal):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, (x0, x1) in EGG_ROWS.items():
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or y in (2, 15) or (y - 1 in EGG_ROWS and not (EGG_ROWS[y - 1][0] <= x <= EGG_ROWS[y - 1][1])) \
                    or (y + 1 in EGG_ROWS and not (EGG_ROWS[y + 1][0] <= x <= EGG_ROWS[y + 1][1])):
                img.putpixel((x, y), OUTLINE)
                continue
            # light from the upper left, specular dot, darker bottom right
            cx, cy = 6.0, 6.5
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            v = 0.85 - d * 0.085 - (0.12 if x >= x1 - 1 else 0.0)
            if (x, y) in ((5, 5), (5, 6), (6, 5)):
                v = 1.0
            img.putpixel((x, y), pick(pal, v, x, y, dither=0.3))
    return img


def generate():
    out = {}
    for name, (pal, overlay) in EGGS.items():
        img = _egg(pal)
        for y, row in enumerate(overlay):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), COMMON[ch])
        out[f"textures/item/{name}_spawn_egg.png"] = img
    return out
