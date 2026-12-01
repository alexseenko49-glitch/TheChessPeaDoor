"""v2 lab / generator block textures, blockstates, block models and block item definitions (ARCHITECTURE §15).

All block textures tile seamlessly (noise is sampled on a 16-periodic lattice). Animated textures are
vertical frame strips with a .png.mcmeta. Emissive parts use the block-model element "light_emission"
(full-bright quads): the lamp panel when lit, the console's CRT, the active generator core, the
switch's status lamp.
"""
import json
import math

from PIL import Image

from .pixel import clamp, hash3, hexc, mix, pick, ramp

NS = "thechesspeadoor"


# ------------------------------------------------------------------------------- tileable noise

def pfbm(x, y, seed, base=4, octaves=3, sx=1.0, sy=1.0):
    """Tileable fbm over a 16x16 texture: `base` lattice cells per 16 px (scaled per axis)."""
    total, amp, norm = 0.0, 1.0, 0.0
    cells = base
    for o in range(octaves):
        px, py = max(1, int(cells * sx)), max(1, int(cells * sy))
        total += _pvalue2(x / 16.0 * px, y / 16.0 * py, px, py, seed + o * 17) * amp
        norm += amp
        amp *= 0.5
        cells *= 2
    return total / norm


def _pvalue2(x, y, px, py, seed):
    xi, yi = math.floor(x), math.floor(y)
    xf, yf = x - xi, y - yi
    u, v = xf * xf * (3 - 2 * xf), yf * yf * (3 - 2 * yf)

    def h(a, b):
        return hash3((xi + a) % px, (yi + b) % py, 1, seed)

    top = h(0, 0) + (h(1, 0) - h(0, 0)) * u
    bot = h(0, 1) + (h(1, 1) - h(0, 1)) * u
    return top + (bot - top) * v


def _new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


# ------------------------------------------------------------------------------- palettes

TILE = ramp("#6d6b64", "#8a8780", "#a4a198", "#b9b6ac", "#cac7bd", "#d8d6cc", "#e4e2d9")
GROUT = ramp("#3b3833", "#4f4b44", "#625d55")
STAIN = hexc("#7a5e3a")
FLOOR_LIGHT = ramp("#837f73", "#a19d90", "#bab6a8", "#ccc8ba", "#dbd7c9")
FLOOR_DARK = ramp("#0c0c0f", "#141418", "#1c1c22", "#26262d", "#30303a")
STEEL = ramp("#121418", "#1b1e23", "#24282e", "#2e333a", "#3a4048", "#48505a", "#5c6570", "#7a8490")
RUST = hexc("#5e3a22")
BEIGE = ramp("#3e3a30", "#5a5445", "#77705c", "#918971", "#a9a086", "#bdb498")
CRT_BG = ramp("#010603", "#031107", "#06200d")
CRT_TEXT = ramp("#1a8a3c", "#2fd060", "#7dffa6", "#d4ffe0")
HAZARD_Y = hexc("#c9a020")
HAZARD_K = hexc("#15140f")


def _rivet(img, x, y, light=True):
    img.putpixel((x, y), STEEL[7] if light else STEEL[5])
    if x + 1 < img.width and y + 1 < img.height:
        img.putpixel((x + 1, y + 1), STEEL[0])


# ------------------------------------------------------------------------------- textures

def lab_wall():
    img = _new()
    for y in range(16):
        for x in range(16):
            tx, ty = x % 8, y % 8
            if tx == 7 or ty == 7:
                v = 0.4 + (pfbm(x, y, 601) - 0.5) * 0.6
                img.putpixel((x, y), pick(GROUT, v, x, y))
                continue
            tile = (x // 8) + 2 * (y // 8)
            v = 0.72 + (hash3(tile, 0, 0, 602) - 0.5) * 0.12      # each tile slightly different
            if tx == 0 or ty == 0:
                v += 0.08                                       # glazed bevel
            if tx == 6 or ty == 6:
                v -= 0.08
            v += (pfbm(x, y, 603, base=4) - 0.5) * 0.18
            col = pick(TILE, v, x, y, dither=0.25)
            # rusty water stains dripping down from the top
            streak = pfbm(x, y, 604, base=4, sx=2.0, sy=0.25)
            if streak > 0.6:
                col = mix(col, STAIN, clamp((streak - 0.6) * 3.0) * 0.55)
            # grime blotches
            g = pfbm(x, y, 605, base=2)
            if g > 0.66:
                col = mix(col, hexc("#57534a"), (g - 0.66) * 1.8)
            img.putpixel((x, y), col)
    # a cracked tile corner
    for x, y in ((9, 2), (10, 3), (10, 4), (11, 5), (12, 5)):
        img.putpixel((x, y), GROUT[0])
    return img


def lab_floor():
    img = _new()
    for y in range(16):
        for x in range(16):
            tx, ty = x % 8, y % 8
            light = ((x // 8) + (y // 8)) % 2 == 0
            pal = FLOOR_LIGHT if light else FLOOR_DARK
            v = 0.6 + (pfbm(x, y, 611, base=4) - 0.5) * 0.3
            if tx == 0 or ty == 0:
                v += 0.12
            if tx == 7 or ty == 7:
                v -= 0.25
            col = pick(pal, v, x, y, dither=0.25)
            # worn scuffs: light on the dark tiles, dark on the light ones
            sc = pfbm(x, y, 612, base=4, sx=1.0, sy=2.0)
            if sc > 0.64:
                col = mix(col, hexc("#6a675e") if light else hexc("#4a4a52"), (sc - 0.64) * 2.2)
            if hash3(x, y, 3, 613) > 0.97:
                col = mix(col, hexc("#2a2a2a") if light else hexc("#6a6a70"), 0.5)   # chips
            img.putpixel((x, y), col)
    return img


def _lamp_frame(img, panel):
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                img.putpixel((x, y), STEEL[1])
            elif edge == 1:
                img.putpixel((x, y), STEEL[5] if (x < 8 and y < 8) else STEEL[3])
            else:
                img.putpixel((x, y), panel(x, y))
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        _rivet(img, x, y)


LAMP_ON = ramp("#9fb0a0", "#c4d4c2", "#e0ecdc", "#f4fbf0", "#ffffff")
LAMP_OFF = ramp("#2a302e", "#38403d", "#47504c", "#58625d")


def lab_lamp(lit_level):
    """lit_level None = off; 0..1 brightness of a lit frame."""
    img = _new()

    def panel(x, y):
        louver = (y - 2) % 3 == 2
        if lit_level is None:
            v = 0.55 - (0.3 if louver else 0.0) + (pfbm(x, y, 621) - 0.5) * 0.3
            return pick(LAMP_OFF, v, x, y)
        center = 1.0 - (abs(x - 7.5) + abs(y - 7.5)) / 16.0
        v = lit_level * (0.55 + 0.45 * center) - (0.25 if louver else 0.0)
        return pick(LAMP_ON, v, x, y, dither=0.2)

    _lamp_frame(img, panel)
    return img


def lab_lamp_on():
    frames = [lab_lamp(1.0), lab_lamp(0.7), lab_lamp(0.35)]
    strip = _new(16, 48)
    for i, f in enumerate(frames):
        strip.paste(f, (0, 16 * i))
    # mostly steady, with irregular stutters
    seq = [0] * 14 + [1, 0, 0, 2, 0, 1] + [0] * 22 + [1, 2, 1, 0] + [0] * 10 + [2, 0]
    return strip, {"animation": {"frametime": 2, "frames": seq}}


def _beige(x, y, v):
    return pick(BEIGE, v + (pfbm(x, y, 631, base=4) - 0.5) * 0.15, x, y, dither=0.2)


def console_side():
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.6
            if 4 <= y <= 11 and 3 <= x <= 12 and y % 2 == 0:
                v = 0.25                                      # vent slots
            if min(x, y, 15 - x, 15 - y) == 0:
                v -= 0.2
            img.putpixel((x, y), _beige(x, y, v))
    return img


def console_top():
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.68 - (0.2 if min(x, y, 15 - x, 15 - y) == 0 else 0.0)
            if 2 <= x <= 13 and y in (4, 6, 8):
                v = 0.3
            img.putpixel((x, y), _beige(x, y, v))
    return img


def console_front():
    """Bezel around the screen window (3..13 x 3..11), keyboard below, a red power LED."""
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.62
            if min(x, y, 15 - x, 15 - y) == 0:
                v -= 0.22
            if 2 <= x <= 13 and 2 <= y <= 11:
                v = 0.3 if (x in (2, 13) or y in (2, 11)) else 0.1   # recessed bezel / screen (covered)
            if 12 <= y <= 14 and 2 <= x <= 13:
                key = (x % 2 == 0) and y != 13 or (y == 13 and x % 2 == 1)
                v = 0.85 if key else 0.35
            img.putpixel((x, y), _beige(x, y, v))
    img.putpixel((14, 12), (200, 30, 30, 255))
    for x in range(3, 13):
        for y in range(3, 11):
            img.putpixel((x, y), CRT_BG[0])
    return img


def console_screen():
    """8 frames of scrolling green phosphor text in the window (3..13, 3..11)."""
    frames = 8
    strip = _new(16, 16 * frames)
    lines = []
    for i in range(16):
        length = 3 + int(hash3(i, 0, 0, 641) * 7)
        lines.append([hash3(i, k, 1, 642) > 0.3 for k in range(length)])
    for f in range(frames):
        for y in range(16):
            for x in range(16):
                strip.putpixel((x, 16 * f + y), CRT_BG[1])
        for y in range(3, 11):
            row = y - 3
            line = lines[(row + f) % len(lines)]
            for x in range(3, 13):
                k = x - 4
                glow = 2 if row % 2 == 0 else 1
                col = pick(CRT_BG, 0.5 + 0.5 * (1 - abs(x - 8) / 6.0), x, y)
                if row % 2 == 0 and 0 <= k < len(line) and line[k]:
                    col = CRT_TEXT[glow]
                strip.putpixel((x, 16 * f + y), col)
        # blinking cursor on the newest line
        if f % 2 == 0:
            strip.putpixel((4 + len(lines[(6 + f) % len(lines)]) % 8, 16 * f + 9), CRT_TEXT[3])
        # scanline vignette
        for y in range(3, 11):
            for x in (3, 12):
                c = strip.getpixel((x, 16 * f + y))
                strip.putpixel((x, 16 * f + y), mix(c, CRT_BG[0], 0.5))
    return strip, {"animation": {"frametime": 4}}


GLASS_TINT = (168, 220, 228)


def _glass_frame(img):
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                img.putpixel((x, y), STEEL[2])
            elif edge == 1:
                img.putpixel((x, y), STEEL[5] if (x < 8 and y < 8) else STEEL[4])
    for x, y in ((0, 0), (7, 0), (0, 7), (7, 7)):
        pass
    for x, y in ((1, 1), (7, 1), (13, 1), (1, 7), (13, 7), (1, 13), (7, 13), (13, 13)):
        _rivet(img, x, y)


def _glass_pane(x, y):
    a = 62 + int((pfbm(x, y, 651, base=2) - 0.5) * 30)
    col = GLASS_TINT + (a,)
    # embedded wire mesh (diagonal), the "reinforced" containment glass
    if (x + y) % 4 == 0 or (x - y) % 4 == 0:
        col = (150, 162, 168, 150)
    # a soft reflection streak
    if 2 <= (x - y + 16) % 16 <= 3 and x < 12:
        col = (235, 250, 255, 120)
    return col


def lab_glass():
    img = _new()
    for y in range(2, 14):
        for x in range(2, 14):
            img.putpixel((x, y), _glass_pane(x, y))
    _glass_frame(img)
    return img


def cracked_lab_glass():
    img = lab_glass()
    cx, cy = 9.5, 6.5
    crack = set()
    for k in range(5):
        ang = k * 2 * math.pi / 5 + hash3(k, 0, 0, 661) * 0.9
        x, y = cx, cy
        length = 5 + hash3(k, 1, 0, 663) * 5
        r = 0.0
        while r < length:
            ang += (hash3(k, int(r), 1, 662) - 0.5) * 0.5
            x += math.cos(ang)
            y += math.sin(ang)
            r += 1.0
            crack.add((int(round(x)), int(round(y))))
    ring = {(int(round(cx + math.cos(a / 6) * 2.6)), int(round(cy + math.sin(a / 6) * 2.6)))
            for a in range(0, 38) if hash3(a // 4, 0, 0, 664) > 0.35}
    for (x, y) in crack | ring:
        if 2 <= x <= 13 and 2 <= y <= 13:
            img.putpixel((x, y), (226, 240, 246, 175))
    # the punched-through hole at the impact point
    for x, y in ((9, 6), (10, 6), (9, 7), (10, 7), (11, 7), (10, 5)):
        img.putpixel((x, y), (0, 0, 0, 0))
    for x, y in ((8, 6), (11, 6), (9, 8), (10, 8), (9, 5), (11, 5)):
        img.putpixel((x, y), (250, 255, 255, 240))
    return img


KEY = ramp("#2c2e33", "#5a5e66", "#9aa0aa", "#d8dde4")


def lab_keypad():
    """Face of the wall plate (element x 3..13, y 2..14) + metal around it (used for the plate's edges)."""
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.45 + (pfbm(x, y, 671) - 0.5) * 0.2
            img.putpixel((x, y), pick(STEEL, v, x, y))
    for y in range(2, 14):
        for x in range(3, 13):
            edge = min(x - 3, y - 2, 12 - x, 13 - y)
            v = 0.5 if edge == 0 else 0.35
            if edge == 0 and (x == 3 or y == 2):
                v = 0.7
            img.putpixel((x, y), pick(STEEL, v, x, y, dither=0))
    # display
    for x in range(5, 11):
        for y in (4, 5):
            img.putpixel((x, y), CRT_BG[2] if y == 4 else CRT_BG[1])
    img.putpixel((5, 4), CRT_TEXT[1])
    # 3 x 4 keys (C 0 OK on the last row)
    for r in range(4):
        for c in range(3):
            x, y = 5 + 2 * c, 7 + r * 1 + r
            if y > 12:
                continue
            col = KEY[3] if r < 3 else (hexc("#c0392b") if c == 0 else KEY[3] if c == 1 else hexc("#2fa84f"))
            img.putpixel((x, y), col)
            img.putpixel((x + 1, y), KEY[1] if r < 3 else mix(col, (0, 0, 0, 255), 0.4))
    # status LED
    img.putpixel((11, 4), hexc("#ff3b30"))
    return img


def generator_casing():
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.42 + (pfbm(x, y, 681, base=4) - 0.5) * 0.25
            if x in (0, 15) or y in (0, 15):
                v -= 0.2                                         # plate seams
            if x in (1,) or y in (1,):
                v += 0.12
            # a heavy cable running across the lower third
            if y in (10, 11, 12):
                v = 0.12 + (0.12 if y == 10 else 0.0) + (0.06 if (x + y) % 3 == 0 else 0.0)
            col = pick(STEEL, v, x, y, dither=0.25)
            r = pfbm(x, y, 682, base=4)
            if r > 0.66 and y not in (10, 11, 12):
                col = mix(col, RUST, (r - 0.66) * 2.2)
            img.putpixel((x, y), col)
    # cable clamps
    for x in (4, 11):
        for y in (9, 10, 11, 12, 13):
            img.putpixel((x, y), STEEL[6] if y in (9, 13) else STEEL[5])
    for x, y in ((2, 2), (7, 2), (12, 2), (2, 6), (12, 6)):
        _rivet(img, x, y)
    # hazard stripe along the top edge
    for x in range(2, 14):
        img.putpixel((x, 4), HAZARD_Y if (x // 2) % 2 == 0 else HAZARD_K)
    return img


CORE = ramp("#0a1a2a", "#123a6a", "#2a6ae0", "#5aa8ff", "#9ae6ff", "#e6ffff")


def _core_frame(img):
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge <= 1:
                img.putpixel((x, y), STEEL[1] if edge == 0 else STEEL[4])
            elif edge == 2:
                img.putpixel((x, y), STEEL[2])
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        _rivet(img, x, y)


def generator_core(frame=None, frames=8):
    img = _new()
    for y in range(3, 13):
        for x in range(3, 13):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy) / 5.0
            if frame is None:
                # dead core: dark glass, burnt filament coils
                v = 0.04 + 0.1 * (1 - r)
                col = pick(CORE, v, x, y)
                if abs(r - 0.5) < 0.08 and (x + y) % 2 == 0:
                    col = hexc("#3a2a18")
            else:
                ang = math.atan2(dy, dx) + frame * 2 * math.pi / frames
                swirl = math.sin(ang * 3 + r * 6.0) * 0.5 + 0.5
                v = 1.0 - r * 0.75 + swirl * 0.25 - 0.1
                col = pick(CORE, v, x, y, dither=0.2)
                if r < 0.25:
                    col = CORE[5]
                if swirl > 0.85 and r > 0.4:
                    col = mix(col, hexc("#b07aff"), 0.6)
            img.putpixel((x, y), col)
    _core_frame(img)
    return img


def generator_core_active():
    frames = 8
    strip = _new(16, 16 * frames)
    for f in range(frames):
        strip.paste(generator_core(f, frames), (0, 16 * f))
    return strip, {"animation": {"frametime": 2, "interpolate": True}}


def generator_hatch():
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.48 + (pfbm(x, y, 691) - 0.5) * 0.2
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                v = 0.2
            elif edge == 1:
                v += 0.15
            if abs(x - y) <= 0 or abs(x + y - 15) <= 0:
                v += 0.12                                         # X bracing
            col = pick(STEEL, v, x, y, dither=0.2)
            img.putpixel((x, y), col)
    # vent slits (cut out) in the middle, away from the rows the trapdoor edges use
    for y in (4, 6, 8):
        for x in range(4, 12):
            if not (abs(x - y) == 0 or abs(x + y - 15) == 0):
                img.putpixel((x, y), (0, 0, 0, 0))
    # handle bar
    for x in range(6, 10):
        img.putpixel((x, 11), STEEL[7])
        img.putpixel((x, 12), STEEL[1])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        _rivet(img, x, y)
    return img


def switch_base():
    img = _new()
    for y in range(16):
        for x in range(16):
            stripe = ((x + y) // 3) % 2 == 0
            v_col = HAZARD_Y if stripe else HAZARD_K
            v_col = mix(v_col, (0, 0, 0, 255), 0.15 + (pfbm(x, y, 701) - 0.5) * 0.3)
            if y < 9:
                v_col = pick(STEEL, 0.45 + (pfbm(x, y, 702) - 0.5) * 0.2, x, y)
            if y in (9, 15):
                v_col = STEEL[1]
            img.putpixel((x, y), v_col)
    return img


def switch_top():
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.5 + (pfbm(x, y, 703) - 0.5) * 0.2
            if 6 <= x <= 9 and 4 <= y <= 11:
                v = 0.05 if 7 <= x <= 8 else 0.25                # the lever slot
            img.putpixel((x, y), pick(STEEL, v, x, y))
    for x, y in ((3, 3), (11, 3), (3, 11), (11, 11)):
        _rivet(img, x, y)
    return img


def switch_handle():
    img = _new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), pick(STEEL, 0.65 + (0.2 if x % 4 == 0 else 0.0) - y * 0.01, x, y, dither=0))
    return img


def switch_grip(color):
    img = _new()
    base = hexc(color)
    for y in range(16):
        for x in range(16):
            f = 0.8 + (0.35 if x % 4 == 1 else 0.0) - (0.2 if y % 4 == 3 else 0.0)
            img.putpixel((x, y), tuple(int(clamp(c * f / 255.0) * 255) for c in base[:3]) + (255,))
    return img


STONE = ramp("#2d2c2e", "#3b3a3b", "#4a4847", "#5a5856", "#6b6966", "#7d7b77", "#908d88", "#a4a19b")


def statue_stone():
    """Particle / mini statue texture: carved grey stone; (0..3, 0..3) holds the little face."""
    img = _new()
    for y in range(16):
        for x in range(16):
            v = 0.55 + (pfbm(x, y, 711, base=4) - 0.5) * 0.35 + (hash3(x, y, 0, 712) - 0.5) * 0.12
            img.putpixel((x, y), pick(STONE, v, x, y, dither=0.3))
    face = ["LKL", "LLL", "KKK"]
    for y, row in enumerate(face):
        for x, ch in enumerate(row):
            img.putpixel((x, y), STONE[6] if ch == "L" else STONE[0])
    return img


# ------------------------------------------------------------------------------- JSON

def _b(name):
    return f"{NS}:block/{name}"


def _cube_all(tex):
    return {"parent": "minecraft:block/cube_all", "textures": {"all": _b(tex)}}


def _full_emissive(tex, level=15):
    faces = {d: {"texture": "#all", "cullface": d} for d in ("down", "up", "north", "south", "west", "east")}
    return {"parent": "minecraft:block/block", "textures": {"all": _b(tex), "particle": _b(tex)},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": level, "shade": False,
                          "faces": faces}]}


def _console():
    body_faces = {
        "down": {"texture": "#side", "cullface": "down"},
        "up": {"texture": "#top", "cullface": "up"},
        "north": {"texture": "#front", "cullface": "north"},
        "south": {"texture": "#side", "cullface": "south"},
        "west": {"texture": "#side", "cullface": "west"},
        "east": {"texture": "#side", "cullface": "east"},
    }
    return {"parent": "minecraft:block/block",
            "textures": {"front": _b("lab_console_front"), "side": _b("lab_console_side"),
                         "top": _b("lab_console_top"), "screen": _b("lab_console_screen"),
                         "particle": _b("lab_console_side")},
            "elements": [
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": body_faces},
                # the glowing CRT, a hair in front of the bezel
                {"from": [3, 5, -0.25], "to": [13, 13, -0.25], "light_emission": 15, "shade": False,
                 "faces": {"north": {"texture": "#screen", "cullface": "north"}}},
            ]}


def _keypad():
    return {"parent": "minecraft:block/block",
            "textures": {"face": _b("lab_keypad"), "particle": _b("lab_keypad")},
            "elements": [
                {"from": [3, 2, 15], "to": [13, 14, 16], "faces": {
                    "north": {"texture": "#face"},
                    "south": {"texture": "#face", "uv": [0, 0, 10, 12], "cullface": "south"},
                    "east": {"texture": "#face", "uv": [0, 2, 1, 14]},
                    "west": {"texture": "#face", "uv": [15, 2, 16, 14]},
                    "up": {"texture": "#face", "uv": [3, 0, 13, 1]},
                    "down": {"texture": "#face", "uv": [3, 15, 13, 16]},
                }},
            ]}


def _switch(powered):
    angle = 35 if powered else -35
    lamp = {"from": [7, 3, 2.5], "to": [9, 5, 3], "faces": {
        "north": {"texture": "#lamp"}, "east": {"texture": "#lamp"}, "west": {"texture": "#lamp"},
        "up": {"texture": "#lamp"}, "down": {"texture": "#lamp"}}}
    if powered:
        lamp["light_emission"] = 12
    rot = {"origin": [8, 7, 8], "axis": "x", "angle": angle}
    return {"parent": "minecraft:block/block",
            "textures": {"housing": _b("generator_switch_base"), "top": _b("generator_switch_top"),
                         "handle": _b("generator_switch_handle"),
                         "grip": _b("generator_switch_grip"),
                         "lamp": _b("generator_switch_lamp_on" if powered else "generator_switch_lamp_off"),
                         "particle": _b("generator_switch_base")},
            "elements": [
                {"from": [3, 0, 3], "to": [13, 7, 13], "faces": {
                    "down": {"texture": "#top", "cullface": "down"},
                    "up": {"texture": "#top", "uv": [3, 3, 13, 13]},
                    "north": {"texture": "#housing", "uv": [3, 9, 13, 16]},
                    "south": {"texture": "#housing", "uv": [3, 9, 13, 16]},
                    "west": {"texture": "#housing", "uv": [3, 9, 13, 16]},
                    "east": {"texture": "#housing", "uv": [3, 9, 13, 16]},
                }},
                lamp,
                {"from": [7, 5, 7], "to": [9, 16, 9], "rotation": rot, "faces": {
                    d: {"texture": "#handle", "uv": [7, 0, 9, 11]} for d in ("north", "south", "east", "west")
                } | {"up": {"texture": "#handle", "uv": [7, 0, 9, 2]}}},
                {"from": [5.5, 14, 6], "to": [10.5, 17, 10], "rotation": rot, "faces": {
                    d: {"texture": "#grip"} for d in ("north", "south", "east", "west", "up", "down")}},
            ]}


def _statue_block():
    return {"textures": {"particle": _b("chess_monster_statue")}}


def _statue_item():
    """A small stone figure of the lunging monster on a plinth (the block item)."""
    t = "#stone"

    def box(frm, to, rot=None, north_uv=None):
        faces = {d: {"texture": t} for d in ("down", "up", "north", "south", "west", "east")}
        if north_uv:
            faces["north"] = {"texture": t, "uv": north_uv}
        e = {"from": frm, "to": to, "faces": faces}
        if rot:
            e["rotation"] = rot
        return e

    return {"parent": "minecraft:block/block",
            "textures": {"stone": _b("chess_monster_statue"), "particle": _b("chess_monster_statue")},
            "elements": [
                box([3, 0, 3], [13, 2, 13]),                                    # plinth
                box([6, 2, 7], [7, 8, 8]), box([9, 2, 7], [10, 8, 8]),           # legs
                box([5.5, 8, 6.5], [10.5, 12, 8.5]),                            # torso
                box([6.5, 12.5, 6], [9.5, 15.5, 9], north_uv=[0, 0, 3, 3]),     # head
                box([7.5, 15.5, 7], [8.5, 16.5, 8]),                            # crown spike
                box([4.5, 5, 7], [5.5, 12, 8], {"origin": [5, 12, 7.5], "axis": "x", "angle": 45}),   # lunging arm
                box([10.5, 4, 7], [11.5, 12, 8], {"origin": [11, 12, 7.5], "axis": "z", "angle": -22.5}),
            ]}


def generate_textures():
    out, meta = {}, {}
    simple = {
        "lab_wall": lab_wall(), "lab_floor": lab_floor(), "lab_lamp": lab_lamp(None),
        "lab_console_front": console_front(), "lab_console_side": console_side(), "lab_console_top": console_top(),
        "lab_glass": lab_glass(), "cracked_lab_glass": cracked_lab_glass(), "lab_keypad": lab_keypad(),
        "generator_casing": generator_casing(), "generator_core": generator_core(),
        "generator_hatch": generator_hatch(), "generator_switch_base": switch_base(),
        "generator_switch_top": switch_top(), "generator_switch_handle": switch_handle(),
        "generator_switch_grip": switch_grip("#b8262a"),
        "generator_switch_lamp_on": switch_grip("#5aff7a"), "generator_switch_lamp_off": switch_grip("#5a1414"),
        "chess_monster_statue": statue_stone(),
    }
    for name, img in simple.items():
        out[f"textures/block/{name}.png"] = img
    for name, fn in (("lab_lamp_on", lab_lamp_on), ("lab_console_screen", console_screen),
                     ("generator_core_active", generator_core_active)):
        img, m = fn()
        out[f"textures/block/{name}.png"] = img
        meta[f"textures/block/{name}.png.mcmeta"] = m
    return out, meta


def _facing_variants(model, extra=""):
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    v = {}
    for f, y in rot.items():
        entry = {"model": model}
        if y:
            entry["y"] = y
        v[f"facing={f}{extra}"] = entry
    return v


def generate_json():
    files = {}
    models = {
        "lab_wall": _cube_all("lab_wall"),
        "lab_floor": _cube_all("lab_floor"),
        "lab_lamp": _cube_all("lab_lamp"),
        "lab_lamp_on": _full_emissive("lab_lamp_on"),
        "lab_console": _console(),
        "lab_glass": _cube_all("lab_glass"),
        "cracked_lab_glass": _cube_all("cracked_lab_glass"),
        "lab_keypad": _keypad(),
        "generator_casing": _cube_all("generator_casing"),
        "generator_core": _cube_all("generator_core"),
        "generator_core_active": _full_emissive("generator_core_active"),
        "generator_hatch_bottom": {"parent": "minecraft:block/template_trapdoor_bottom", "textures": {"texture": _b("generator_hatch")}},
        "generator_hatch_top": {"parent": "minecraft:block/template_trapdoor_top", "textures": {"texture": _b("generator_hatch")}},
        "generator_hatch_open": {"parent": "minecraft:block/template_trapdoor_open", "textures": {"texture": _b("generator_hatch")}},
        "generator_switch": _switch(False),
        "generator_switch_on": _switch(True),
        "chess_monster_statue": _statue_block(),
        "chess_monster_statue_item": _statue_item(),
    }
    for name, m in models.items():
        files[f"models/block/{name}.json"] = m

    m = lambda n: _b(n)  # noqa: E731
    states = {
        "lab_wall": {"variants": {"": {"model": m("lab_wall")}}},
        "lab_floor": {"variants": {"": {"model": m("lab_floor")}}},
        "lab_lamp": {"variants": {"lit=false": {"model": m("lab_lamp")}, "lit=true": {"model": m("lab_lamp_on")}}},
        "lab_console": {"variants": _facing_variants(m("lab_console"))},
        "lab_glass": {"variants": {"": {"model": m("lab_glass")}}},
        "cracked_lab_glass": {"variants": {"": {"model": m("cracked_lab_glass")}}},
        "lab_keypad": {"variants": _facing_variants(m("lab_keypad"))},
        "generator_casing": {"variants": {"": {"model": m("generator_casing")}}},
        "generator_core": {"variants": {"active=false": {"model": m("generator_core")},
                                        "active=true": {"model": m("generator_core_active")}}},
        "generator_switch": {"variants": {**_facing_variants(m("generator_switch"), ",powered=false"),
                                          **_facing_variants(m("generator_switch_on"), ",powered=true")}},
        # drawn entirely by the block entity renderer: the model only supplies break particles
        "chess_monster_statue": {"variants": {"": {"model": m("chess_monster_statue")}}},
    }
    hatch = {}
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    for f, y in rot.items():
        for half in ("bottom", "top"):
            hatch[f"facing={f},half={half},open=false"] = {"model": m(f"generator_hatch_{half}")}
            entry = {"model": m("generator_hatch_open")}
            if y:
                entry["y"] = y
            hatch[f"facing={f},half={half},open=true"] = entry
    states["generator_hatch"] = {"variants": hatch}
    for name, s in states.items():
        files[f"blockstates/{name}.json"] = s

    item_models = {
        "lab_wall": "lab_wall", "lab_floor": "lab_floor", "lab_lamp": "lab_lamp_on", "lab_console": "lab_console",
        "lab_glass": "lab_glass", "cracked_lab_glass": "cracked_lab_glass", "lab_keypad": "lab_keypad",
        "generator_casing": "generator_casing", "generator_core": "generator_core_active",
        "generator_hatch": "generator_hatch_bottom", "generator_switch": "generator_switch",
        "chess_monster_statue": "chess_monster_statue_item",
    }
    for item, model in item_models.items():
        files[f"items/{item}.json"] = {"model": {"type": "minecraft:model", "model": m(model)}}
    return files


def dumps(obj):
    return json.dumps(obj, indent=2, ensure_ascii=False) + "\n"
