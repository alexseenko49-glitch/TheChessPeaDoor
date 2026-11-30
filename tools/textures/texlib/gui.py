"""Chess GUI textures (contract in ARCHITECTURE.md section 5).

board.png  256x256: board + frame in (0,0)-(208,208); 8 px frame; 8x8 squares of 24x24 px; square
           (c, r) top-left at (8+24c, 8+24r); (0,0) is a LIGHT square; no coordinate letters.
pieces.png 192x64: 6 columns x 2 rows of 32x32 sprites; row 0 white, row 1 black;
           columns King, Queen, Rook, Bishop, Knight, Pawn; transparent background.
"""
import math

from PIL import Image, ImageDraw

from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

LIGHT_SQ = ramp("#6f6553", "#8f8470", "#aa9f88", "#bfb49b", "#cdc3aa", "#d9cfb7", "#e4dcc6")
DARK_SQ = ramp("#120a0b", "#1c1012", "#26161a", "#311d21", "#3d2529", "#4a2e31")
FRAME = ramp("#050406", "#0c0a0e", "#151218", "#201b24", "#2c2532", "#3b3244")
BRASS = ramp("#3b2a10", "#6a4c1d", "#987030", "#c49a48", "#e6c46e")


def _board():
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    for y in range(208):
        for x in range(208):
            if 8 <= x < 200 and 8 <= y < 200:
                c, r = (x - 8) // 24, (y - 8) // 24
                lx, ly = (x - 8) % 24, (y - 8) % 24
                light = (c + r) % 2 == 0
                if light:
                    # worn bone marble with dark veins
                    v = 0.68 + (fbm(x * 0.09, y * 0.09, 3, seed=5) - 0.5) * 0.35
                    vein = abs(fbm(x * 0.05 + 11, y * 0.07, 1, seed=8) - 0.5)
                    if vein < 0.02:
                        v -= 0.3
                    elif vein < 0.035:
                        v -= 0.12
                    v += (hash3(x, y, 1, 2) - 0.5) * 0.1
                    pal = LIGHT_SQ
                else:
                    # oxblood ebony with a horizontal grain
                    v = 0.55 + (fbm(x * 0.04, y * 0.45, 7, seed=19) - 0.5) * 0.55
                    v += (hash3(x, y, 2, 3) - 0.5) * 0.08
                    pal = DARK_SQ
                # grime collecting at the square edges, stronger toward the board corners
                edge = min(lx, ly, 23 - lx, 23 - ly)
                if edge == 0:
                    v -= 0.12
                corner = math.hypot(x - 104, y - 104) / 140.0
                v -= max(0.0, corner - 0.45) * 0.5
                # a few scratches
                if abs((x * 0.7 + y * 1.3) % 97 - 40) < 0.5 and hash3(x // 6, y // 6, 4, 1) < 0.25:
                    v += 0.18 if not light else -0.2
                img.putpixel((x, y), pick(pal, v, x, y, dither=0.25))
            else:
                # frame: carved ebony, bevel light from the top-left, brass inner fillet
                d_out = min(x, y, 207 - x, 207 - y)
                if d_out == 7:
                    col = pick(BRASS, 0.75 if (x < 104 and y < 104) else 0.5, x, y, dither=0)
                elif d_out == 0:
                    col = FRAME[0]
                else:
                    v = 0.45 + (0.25 if (x == d_out or y == d_out) and d_out == 1 else 0.0)
                    v += (fbm(x * 0.3, y * 0.3, 9, seed=31) - 0.5) * 0.3
                    along = y if (x < 8 or x >= 200) else x
                    if d_out in (3, 4) and along % 6 in (0, 1):
                        v -= 0.3   # carved notches
                    if d_out in (3, 4) and along % 6 == 3 and hash3(along, d_out, 0, 7) < 0.6:
                        col = pick(BRASS, 0.4, x, y, dither=0)
                        img.putpixel((x, y), col)
                        continue
                    col = pick(FRAME, v, x, y, dither=0.25)
                # brass corner bosses
                cx = x if x < 8 else 207 - x
                cy = y if y < 8 else 207 - y
                if cx < 8 and cy < 8 and 1 <= cx <= 6 and 1 <= cy <= 6:
                    if (cx - 3.5) ** 2 + (cy - 3.5) ** 2 <= 7:
                        col = pick(BRASS, 0.9 - (cx + cy) * 0.06, x, y, dither=0)
                img.putpixel((x, y), col)
    return img


# --------------------------------------------------------------------------- piece sprites

def _base(d):
    d.rectangle([8, 25, 23, 27], fill=1)
    d.rectangle([6, 27, 25, 29], fill=1)


def _trap(d, y0, y1, half0, half1, cx=15.5):
    d.polygon([(cx - half1, y1), (cx + half1, y1), (cx + half0, y0), (cx - half0, y0)], fill=1)


def _shape(kind):
    m = Image.new("L", (32, 32), 0)
    d = ImageDraw.Draw(m)
    _base(d)
    if kind == "pawn":
        _trap(d, 17, 25, 2.5, 5.5)
        d.rectangle([10, 15, 21, 16], fill=1)
        d.ellipse([10, 5, 21, 16], fill=1)
    elif kind == "rook":
        _trap(d, 12, 25, 5, 6)
        d.rectangle([8, 6, 23, 12], fill=1)
        for x0 in (11, 18):
            d.rectangle([x0, 6, x0 + 2, 8], fill=0)
    elif kind == "bishop":
        _trap(d, 18, 25, 2.5, 5.5)
        d.rectangle([10, 16, 21, 17], fill=1)
        d.ellipse([10, 4, 21, 17], fill=1)
        d.ellipse([14, 1, 17, 4], fill=1)
    elif kind == "queen":
        _trap(d, 14, 25, 2.5, 6)
        d.rectangle([9, 12, 22, 13], fill=1)
        d.polygon([(9, 12), (22, 12), (24, 4), (20, 8), (18, 2), (15.5, 7), (13, 2), (11, 8), (7, 4)], fill=1)
        for (px, py) in ((7, 3), (13, 1), (18, 1), (24, 3)):
            d.ellipse([px - 1, py - 1, px + 1, py + 1], fill=1)
    elif kind == "king":
        _trap(d, 13, 25, 3, 6)
        d.rectangle([9, 11, 22, 12], fill=1)
        d.polygon([(10, 11), (21, 11), (23, 6), (8, 6)], fill=1)
        d.rectangle([14, 0, 17, 6], fill=1)
        d.rectangle([12, 2, 19, 3], fill=1)
    elif kind == "knight":
        d.polygon([(9, 25), (23, 25), (22, 19), (23, 13), (21, 7), (17, 3), (16, 1), (14, 3), (11, 6),
                   (6, 11), (5, 15), (7, 17), (10, 16), (13, 14), (14, 16), (10, 21)], fill=1)
    return m


def _features(kind):
    """Pixels to darken (grooves) or brighten (bands) on top of the shading."""
    dark, band = set(), set()
    if kind == "bishop":
        for i in range(5):
            dark.add((14 + i, 11 - i))           # the diagonal slit
    if kind == "knight":
        dark |= {(12, 8), (13, 8)}               # eye
        dark |= {(6, 14), (8, 13)}               # nostril / mouth
        for y in range(6, 23, 2):
            dark.add((22 - (y < 12), y))         # mane locks
    if kind == "rook":
        dark |= {(x, 13) for x in range(10, 22)}
        dark |= {(x, 19) for x in range(10, 22, 3)}
    for y in (25,):
        band |= {(x, y) for x in range(8, 24)}
    collar = {"pawn": 15, "bishop": 16, "queen": 12, "king": 11}.get(kind)
    if collar:
        band |= {(x, collar) for x in range(8, 24)}
    if kind == "king":
        band |= {(x, 6) for x in range(8, 24)}
    return dark, band


WHITE_PAL = ramp("#6d6455", "#968b76", "#b9ae96", "#d4cab1", "#e8e0ca", "#f7f2e6")
BLACK_PAL = ramp("#060508", "#0e0b12", "#18141d", "#241e2b", "#33293d", "#4a3e58", "#685a7c")


def _sprite(kind, white):
    mask = _shape(kind)
    pal = WHITE_PAL if white else BLACK_PAL
    dark, band = _features(kind)
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    inside = lambda x, y: 0 <= x < 32 and 0 <= y < 32 and mask.getpixel((x, y)) > 0  # noqa: E731
    xs = [x for x in range(32) for y in range(32) if inside(x, y)]
    cx = (min(xs) + max(xs)) / 2.0
    for y in range(32):
        for x in range(32):
            if inside(x, y):
                # rounded: light from the left, highlight stripe, dark right edge
                rel = (x - cx) / 8.0
                v = 0.62 - rel * 0.28 - (y / 32.0) * 0.12
                if -0.55 < rel < -0.3:
                    v += 0.22
                if not inside(x + 1, y):
                    v -= 0.2
                if not inside(x - 1, y) or not inside(x, y - 1):
                    v += 0.18 if not white else 0.1   # rim light keeps black readable on dark squares
                if (x, y) in dark:
                    v -= 0.45
                col = pick(pal, v, x, y, dither=0.2)
                if (x, y) in band:
                    col = pick(BRASS, 0.75 - rel * 0.2, x, y, dither=0)
                img.putpixel((x, y), col)
            elif any(inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), hexc("#0a0709") if white else hexc("#000000"))
    if not white:
        # faint pale halo so black pieces separate from the dark squares
        halo = img.copy()
        for y in range(32):
            for x in range(32):
                if halo.getpixel((x, y))[3] == 0 and any(
                        0 <= x + dx < 32 and 0 <= y + dy < 32 and halo.getpixel((x + dx, y + dy))[3] == 255
                        and halo.getpixel((x + dx, y + dy))[:3] == (0, 0, 0)
                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    img.putpixel((x, y), (170, 150, 190, 70))
    return img


ORDER = ["king", "queen", "rook", "bishop", "knight", "pawn"]


def _pieces():
    sheet = Image.new("RGBA", (192, 64), (0, 0, 0, 0))
    for row, white in enumerate((True, False)):
        for col, kind in enumerate(ORDER):
            sheet.alpha_composite(_sprite(kind, white), (col * 32, row * 32))
    return sheet


def generate():
    return {"textures/gui/chess/board.png": _board(), "textures/gui/chess/pieces.png": _pieces()}
