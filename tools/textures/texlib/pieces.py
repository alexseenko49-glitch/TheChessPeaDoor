"""Living chess piece textures: black lacquered ebony with brass/ivory inlay, cracks and glowing eyes.

For each piece three textures are produced from the cube layout of its Java model:
  <kind>.png       the lacquered body
  <kind>_eyes.png  emissive eyes only (everything else fully transparent)
  <kind>_glow.png  emissive inlay mask (brass/ivory/jewels), faded in by the renderer to telegraph
                   wind-ups, the king's command and the pawn's promotion
Shading is "cylindrical": every texel's angle around the piece's vertical axis decides its diffuse
light and a sharp lacquer highlight, so the stacked boxes read as turned, rounded wood.
"""
import math
import zlib

from PIL import Image

from . import javamodel
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp, rng

KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]
MODEL_CLASS = {k: k.capitalize() + "Model" for k in KINDS}

EBONY = ramp("#040306", "#08070b", "#0e0c12", "#15121a", "#1d1924", "#27212f", "#332b3d", "#43394f", "#584c66", "#73668a")
BRASS = ramp("#2e200c", "#56401a", "#86652a", "#b48b3e", "#d8b25e", "#f2d68e")
IVORY = ramp("#4f483c", "#7d7461", "#a99f88", "#cdc3aa", "#e6dec8", "#f8f3e6")
STEEL = ramp("#0d0d12", "#1e1e27", "#35343f", "#56545f", "#8a8794", "#c9c6d4")
CHIP = hexc("#5c4a3a")
SOCKET = hexc("#16050a")
MOUTH = hexc("#0a0205")

EYE_COLORS = {
    "pawn": (hexc("#ff5236"), (255, 40, 28)),
    "knight": (hexc("#ff5236"), (255, 40, 28)),
    "bishop": (hexc("#ff2a3a"), (255, 24, 40)),
    "rook": (hexc("#ffb040"), (255, 90, 20)),
    "queen": (hexc("#d49bff"), (182, 70, 255)),
    "king": (hexc("#c890ff"), (160, 60, 255)),
}
SLIT_GLOW = (150, 60, 255, 120)
EMBER = (255, 70, 20, 70)

JEWEL = {"ruby": ramp("#3a0410", "#7a0a1e", "#c21e34", "#ff6a74"),
         "amethyst": ramp("#1e0838", "#46147a", "#7c32c4", "#c99bff")}

# Which model part owns each cube (preview helper).
PART_OF = {
    "pawn": {"collar": "upper", "ball": "head", "ball_wide": "head", "ball_top": "head"},
    "knight": {"neck": "upper", "chest_front": "upper", "mane": "upper", "skull": "head", "muzzle": "head",
               "ear_r": "head", "ear_l": "head", "head_mane": "head", "jaw": "jaw"},
    "bishop": {"stem_upper": "upper", "collar": "upper", "collar_top": "upper", "mitre_low": "head",
               "mitre_mid": "head", "mitre_tip": "head", "mitre_top": "head", "knob": "head",
               "r_arm": "arm", "l_arm": "arm", "r_blade": "blade", "l_blade": "blade", "r_hook": "blade",
               "l_hook": "blade"},
    "rook": {"flare": "upper", "merlon_0": "head", "merlon_1": "head", "merlon_2": "head", "merlon_3": "head"},
    "queen": {"bodice": "upper", "collar": "upper", "neck": "upper", "head": "head", "crown_band": "head",
              "crown_core": "head", "orb": "head", "orb_top": "head",
              **{f"spike_{i}": "head" for i in range(8)}},
    "king": {"bodice": "upper", "collar": "upper", "neck": "upper", "crown": "head", "crown_rim": "head",
             "crown_top": "head", "cross_v": "cross", "cross_r": "cross", "cross_l": "cross"},
}


class Px:
    """Result of painting one texel: body colour, optional glow material and optional eye colour."""
    __slots__ = ("color", "glow", "eye")

    def __init__(self, color, glow=None, eye=None):
        self.color, self.glow, self.eye = color, glow, eye


# ------------------------------------------------------------------------------- materials

LIGHT_ANGLE = -0.65   # light from the piece's front-right (viewer's upper left)
SPEC_ANGLE = -0.42


def _angle(t):
    x, _, z = t.pos
    return math.atan2(x, -z)


def lacquer_value(t, base=0.36):
    x, y, z = t.pos
    if t.face == "top":
        l, r, tp, bt = t.edge()
        edge = min(l, r, tp, bt)
        v = base + 0.2 + (0.14 if edge == 0 else 0.0)
        # a soft specular spot toward the light
        v += 0.12 * max(0.0, math.cos(math.atan2(x, -z) - LIGHT_ANGLE)) * (1 if edge <= 1 else 0.4)
    elif t.face == "bottom":
        v = 0.06
    else:
        th = _angle(t)
        v = base + 0.17 * math.cos(th - LIGHT_ANGLE)
        v += 0.5 * max(0.0, math.cos(th - SPEC_ANGLE)) ** 26
        v += 0.1 * max(0.0, math.cos(th - 2.5)) ** 6          # cool rim light from behind
        v += 0.1 * (0.5 - t.height_frac)
        _, _, tp, bt = t.edge()
        if tp == 0:
            v += 0.12
        if bt == 0 and t.fh > 1:
            v -= 0.06
    v += (fbm(x * 0.9 + 7, y * 0.14, z * 0.9, seed=41) - 0.5) * 0.14    # wood grain
    v += (hash3(x * 3, y * 3, z * 3, 9) - 0.5) * 0.05
    return v


def lacquer(t, base=0.36, extra=0.0):
    return pick(EBONY, lacquer_value(t, base) + extra, t.tx, t.ty)


def metal(t, pal, base=0.6, extra=0.0):
    if t.face == "top":
        v = base + 0.15
    elif t.face == "bottom":
        v = base - 0.35
    else:
        th = _angle(t)
        v = base + 0.18 * math.cos(th - LIGHT_ANGLE) + 0.35 * max(0.0, math.cos(th - SPEC_ANGLE)) ** 14
    v += (hash3(*[c * 5 for c in t.pos], 17) - 0.5) * 0.12 + extra
    return pick(pal, v, t.tx, t.ty, dither=0.25)


def brass(t, extra=0.0):
    return Px(metal(t, BRASS, 0.55, extra), glow="brass")


def ivory(t, extra=0.0):
    return Px(metal(t, IVORY, 0.62, extra), glow="ivory")


def checker_band(t):
    """Alternating ivory/ebony squares running around the piece (one per texel column)."""
    x, _, z = t.pos
    cell = (math.floor(x) + math.floor(z)) & 1
    if t.face in ("front", "back"):
        cell = math.floor(x) & 1
    elif t.face in ("left", "right"):
        cell = math.floor(z) & 1
    return ivory(t) if cell else Px(lacquer(t, 0.2))


# ------------------------------------------------------------------------------- cracks

def _crack_sets(kind, cubes):
    """Per (cube, face): set of (i, j) crack pixels and set of chipped edge pixels."""
    out = {}
    r = rng(zlib.crc32(("cracks:" + kind).encode()))
    for cube in sorted(cubes.values(), key=lambda c: c.name):
        for face, (_, _, fw, fh) in cube.face_rects().items():
            if face in ("top", "bottom") or fw * fh < 24 or fw < 3:
                continue
            if r.random() > 0.45:
                continue
            i, j = r.randrange(1, fw - 1), 0 if r.random() < 0.6 else r.randrange(fh)
            cracks, chips = set(), set()
            for _ in range(r.randint(3, min(8, fh + 2))):
                cracks.add((i, j))
                j += 1
                i += r.choice((-1, 0, 0, 1))
                if not (0 <= i < fw and 0 <= j < fh):
                    break
            for (ci, cj) in cracks:
                if (ci + 1, cj) not in cracks and ci + 1 < fw:
                    chips.add((ci + 1, cj))
            out[(cube.name, face)] = (cracks, chips)
    return out


# ------------------------------------------------------------------------------- shared trims

def base_trim(t):
    """Base: brass trim, a checkerboard band, dark foot. Top: bevelled rim."""
    if t.is_side:
        if t.fh >= 3:
            if t.j == 0:
                return brass(t)
            if t.j == 1:
                return checker_band(t)
            return Px(lacquer(t, 0.22))
        return brass(t) if t.j == 0 else Px(lacquer(t))
    return None


def face_map_lookup(maps, t):
    m = maps.get((t.cube.name, t.face))
    if not m:
        return None
    if t.j >= len(m) or t.i >= len(m[t.j]):
        return None
    ch = m[t.j][t.i]
    return None if ch == "." else ch


def map_char(kind, t, ch):
    core, glow_rgb = EYE_COLORS[kind]
    if ch == "E":
        return Px(SOCKET, eye=core)
    if ch == "W":
        return Px(SOCKET, eye=hexc("#fff4ec"))
    if ch == "e":
        return Px(SOCKET, eye=glow_rgb + (190,))
    if ch == "h":
        return Px(lacquer(t, 0.2), eye=glow_rgb + (70,))
    if ch == "B":
        return brass(t)
    if ch == "I":
        return ivory(t)
    if ch == "K":
        return Px(EBONY[0])
    if ch == "S":
        return Px(EBONY[0], eye=SLIT_GLOW)
    if ch == "s":
        return Px(pick(EBONY, 0.62, t.tx, t.ty, dither=0))
    if ch == "m":
        return Px(MOUTH)
    if ch == "T":
        return Px(metal(t, IVORY, 0.7), glow="ivory")
    if ch == "D":
        return Px(MOUTH, eye=EMBER)
    if ch == "R":
        return Px(pick(JEWEL["ruby"], 0.7, t.tx, t.ty, dither=0), glow=JEWEL["ruby"][3])
    if ch == "A":
        return Px(pick(JEWEL["amethyst"], 0.7, t.tx, t.ty, dither=0), glow=JEWEL["amethyst"][3])
    if ch == "n":
        return Px(MOUTH, eye=glow_rgb + (110,))
    raise KeyError(ch)


# ------------------------------------------------------------------------------- pawn

PAWN_MAPS = {
    ("ball_wide", "front"): [
        ".......",
        ".E...E.",
        "..E.E..",
        "...m...",
    ],
}


def paint_pawn(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "base_ring" and t.is_side and t.j == 0:
        return brass(t, -0.1)
    if n == "collar":
        if t.is_side:
            return ivory(t)
        if t.face == "top":
            return brass(t)
    if n == "stem_top" and t.is_side and t.j == 0:
        return brass(t, -0.15)
    if n == "ball_top":
        return Px(lacquer(t, 0.46))
    return None


# ------------------------------------------------------------------------------- knight

KNIGHT_MAPS = {
    # side of the head: col 7 = front on the right face, col 0 = front on the left face
    ("skull", "right"): [
        "........",
        "........",
        ".....eE.",
        "........",
        "...BBBBB",
        "........",
    ],
    ("skull", "left"): [
        "........",
        "........",
        ".Ee.....",
        "........",
        "BBBBB...",
        "........",
    ],
    ("skull", "front"): [
        "..II..",
        "..II..",
        "......",
        "......",
        "......",
        "......",
    ],
    ("muzzle", "front"): [
        ".II.",
        "nIIn",
        "....",
        "mmmm",
    ],
    ("muzzle", "top"): [
        ".II.",
        ".II.",
        ".II.",
        ".II.",
        ".II.",
    ],
    ("muzzle", "right"): [
        ".B...",
        ".B...",
        ".B...",
        "mmmmm",
    ],
    ("muzzle", "left"): [
        "...B.",
        "...B.",
        "...B.",
        "mmmmm",
    ],
    ("jaw", "front"): ["TmTT"],
    ("jaw", "top"): ["mmmm", "mmmm", "mmmm", "TmmT"],
    ("ear_r", "front"): ["Ks", "Ks", "Ks"],
    ("ear_l", "front"): ["sK", "sK", "sK"],
    ("chest_front", "front"): [
        "BBBBBB",
        "BIKIKB",
        "BKIKIB",
        "BIKIKB",
        ".BKIB.",
        "..BB..",
    ],
}


def paint_knight(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "plinth" and t.is_side and t.j == 0:
        return brass(t)
    if n == "neck" and t.is_side and t.j == t.fh - 1:
        return brass(t, -0.1)
    if n in ("mane", "head_mane"):
        # carved locks of hair
        if t.is_side:
            return Px(lacquer(t, 0.42 if (t.j + (t.i & 1)) % 3 == 0 else 0.25))
        if t.face == "top":
            return Px(lacquer(t, 0.5))
    if n == "neck" and t.face == "front" and t.j < t.fh - 1:
        # muscle ridges down the throat
        return Px(lacquer(t, 0.36 + (0.06 if t.j % 3 == 0 else 0.0)))
    return None


# ------------------------------------------------------------------------------- bishop

BISHOP_MAPS = {
    ("mitre_mid", "front"): [
        "..S.....",
        ".EE..EE.",
        "..W..W..",
        "........",
    ],
    ("mitre_tip", "front"): [
        "...S..",
        "..S...",
    ],
    ("mitre_top", "front"): ["...S"],
    ("mitre_mid", "right"): [
        "........",
        "......h.",
        "........",
        "........",
    ],
    ("mitre_mid", "left"): [
        "........",
        ".h......",
        "........",
        "........",
    ],
    ("mitre_low", "front"): [
        ".......",
        ".TmTmT.",
        "..mmm..",
    ],
    ("stem_upper", "front"): [
        "......",
        "...B..",
        "..BBB.",
        "...B..",
        "...B..",
        "......",
        "......",
    ],
    ("knob", "top"): ["II", "II"],
}


def paint_bishop(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "base_ring" and t.is_side and t.j == 0:
        return brass(t, -0.1)
    if n == "collar" and t.is_side:
        return brass(t) if t.j == 0 else Px(lacquer(t, 0.3))
    if n == "collar_top" and t.is_side:
        return ivory(t)
    if n == "knob":
        return ivory(t)
    if n == "mitre_top" and t.face == "top":
        return brass(t, 0.05)
    if n in ("r_arm", "l_arm"):
        if t.j == 0:
            return brass(t, -0.1)
        return Px(pick(EBONY, 0.25 + (0.15 if t.face in ("front", "right") else 0.0) - 0.08 * (t.j % 3 == 2), t.tx, t.ty))
    if n in ("r_blade", "l_blade", "r_hook", "l_hook"):
        # blackened steel with a bright honed edge facing forward
        edge = (t.face == "front") or (t.face == "bottom" and "hook" in n)
        if edge:
            return Px(metal(t, STEEL, 0.9))
        if t.face in ("right", "left"):
            front_col = t.fw - 1 if t.face == "right" else 0
            if t.i == front_col:
                return Px(metal(t, STEEL, 0.75))
            return Px(metal(t, STEEL, 0.38 - 0.03 * t.j))
        return Px(metal(t, STEEL, 0.25))
    return None


# ------------------------------------------------------------------------------- rook

ROOK_MAPS = {
    ("tower", "front"): [
        "..........",
        "..........",
        "..K....K..",
        "..E....E..",
        "..E....E..",
        "..K....K..",
        "..........",
        "..........",
        "..........",
        "..........",
        "..........",
        "..........",
        "....BB....",
        "...BDDB...",
        "...BDDB...",
        "...BBBB...",
        "...BDDB...",
        "...BDDB...",
        "...BDDB...",
    ],
}


def _masonry(t, base=0.34):
    x, y, z = t.pos
    yy = int(math.floor(y + 64))
    course = yy // 4
    if yy % 4 == 3:
        return Px(lacquer(t, 0.12))      # mortar line
    if t.is_side:
        along = x if t.face in ("front", "back") else z
        joint = int(math.floor(along + 64 + (2 if course % 2 else 0)))
        if joint % 4 == 0:
            return Px(lacquer(t, 0.16))  # vertical joint
        brick = hash3(course, joint // 4, 1 if t.face in ("front", "back") else 2, 77)
        return Px(lacquer(t, base + (brick - 0.5) * 0.14))
    return None


def paint_rook(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "base_ring" and t.is_side and t.j == 0:
        return brass(t, -0.1)
    if n == "tower" and t.is_side:
        return _masonry(t)
    if n == "flare":
        if t.is_side:
            if t.j == t.fh - 1:
                return brass(t)
            return _masonry(t, 0.38)
        if t.face == "top":
            # roof boards between the merlons with a dark hatch
            if 4 <= t.i <= 7 and 4 <= t.j <= 7:
                return Px(EBONY[0]) if (t.i in (4, 7) or t.j in (4, 7)) else Px(EBONY[1])
            return Px(lacquer(t, 0.2 + (0.05 if t.i % 2 else 0.0)))
    if n.startswith("merlon"):
        if t.is_side:
            return _masonry(t, 0.4)
    return None


# ------------------------------------------------------------------------------- queen

QUEEN_MAPS = {
    ("head", "front"): [
        "........",
        "........",
        ".EE..EE.",
        "........",
        "..mmmm..",
    ],
    ("head", "right"): [
        "........",
        "........",
        ".......h",
        "........",
        "........",
    ],
    ("head", "left"): [
        "........",
        "........",
        "h.......",
        "........",
        "........",
    ],
    ("bodice", "front"): [
        "IB....BI",
        ".IB..BI.",
        "..IBBI..",
        "..BIIB..",
    ],
    ("crown_band", "front"): ["BBBBABBBBB"],
    ("crown_band", "back"): ["BBBBABBBBB"],
    ("crown_band", "left"): ["BBBBBABBBB"],
    ("crown_band", "right"): ["BBBBABBBBB"],
}


def paint_queen(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "base_ring" and t.is_side and t.j == 0:
        return brass(t, -0.1)
    if n == "skirt" and t.is_side:
        if t.j == t.fh - 1:
            return brass(t)
        th = _angle(t)
        pleat = int(math.floor((th + math.pi) / (2 * math.pi) * 20)) & 1
        return Px(lacquer(t, 0.4 if pleat else 0.24))
    if n == "waist" and t.is_side:
        if t.j in (0, t.fh - 1):
            return brass(t)
        if t.face == "front" and t.i in (2, 3) and t.j % 3 == 1:
            return ivory(t)
    if n == "collar" and t.is_side:
        if t.j == 0:
            return ivory(t, 0.05)
        return ivory(t, -0.2) if t.i % 2 == 0 else Px(lacquer(t, 0.25))
    if n == "crown_band" and t.face == "top":
        return brass(t, -0.1)
    if n == "crown_core":
        return Px(pick(JEWEL["amethyst"], 0.18 + (0.25 if t.face == "top" else 0.0) - 0.05 * t.j, t.tx, t.ty)
                  if t.face != "bottom" else EBONY[0])
    if n.startswith("spike_"):
        if t.face == "top" or (t.is_side and t.j == 0):
            return ivory(t, 0.1)
        return brass(t, -0.05 * t.j)
    if n == "orb":
        return ivory(t)
    if n == "orb_top":
        return brass(t, 0.1)
    return None


# ------------------------------------------------------------------------------- king

KING_MAPS = {
    ("crown", "front"): [
        "BBBBBBBBBB",
        "B..B..B..B",
        "..........",
        "..EE..EE..",
        "...e..e...",
        "BBBBRBBBBB",
    ],
    ("crown", "right"): [
        "BBBBBBBBBB", "B..B..B..B", "..........", ".........h", "..........", "BBBBABBBBB"],
    ("crown", "left"): [
        "BBBBBBBBBB", "B..B..B..B", "..........", "h.........", "..........", "BBBBABBBBB"],
    ("crown", "back"): [
        "BBBBBBBBBB", "B..B..B..B", "..........", "..........", "..........", "BBBBRBBBBB"],
    ("bodice", "front"): [
        ".........",
        "BBBBRBBBB",
        "BBBBBBBBB",
        ".........",
    ],
}


def _ermine(t):
    x, y, z = t.pos
    spot = hash3(math.floor(x * 1.0 + 64), math.floor(y + 64), math.floor(z + 64), 55) < 0.16
    return Px(EBONY[1]) if spot else ivory(t, 0.05)


def paint_king(t):
    n = t.cube.name
    if n == "base":
        return base_trim(t)
    if n == "base_ring" and t.is_side:
        if t.j == 0:
            return brass(t)
        if t.j == 1:
            return checker_band(t)
    if n == "skirt" and t.is_side:
        if t.j == t.fh - 1:
            return brass(t)
        if t.i == t.fw // 2:
            return brass(t, -0.1)
    if n == "waist" and t.face == "front" and t.i in (3,):
        return _ermine(t)
    if n == "collar" and t.face != "bottom":
        return _ermine(t)
    if n == "crown_rim":
        return brass(t, 0.05)
    if n == "crown_top" and t.face == "top":
        x, _, z = t.pos
        return Px(pick(JEWEL["amethyst"], 0.25 + 0.1 * (abs(x) < 2 and abs(z) < 2), t.tx, t.ty))
    if n.startswith("cross"):
        center = n == "cross_v" and t.face in ("front", "back") and t.j == 2
        return ivory(t, 0.1) if center else brass(t, 0.05)
    return None


# ------------------------------------------------------------------------------- driver

PAINTERS = {"pawn": (paint_pawn, PAWN_MAPS), "knight": (paint_knight, KNIGHT_MAPS),
            "bishop": (paint_bishop, BISHOP_MAPS), "rook": (paint_rook, ROOK_MAPS),
            "queen": (paint_queen, QUEEN_MAPS), "king": (paint_king, KING_MAPS)}

GLOW_RGB = {"brass": (255, 214, 120), "ivory": (255, 246, 226)}


def _paint(kind, t, cracks):
    painter, maps = PAINTERS[kind]
    ch = face_map_lookup(maps, t)
    if ch:
        return map_char(kind, t, ch)
    px = painter(t)
    if px is None:
        px = Px(lacquer(t))
    elif not isinstance(px, Px):
        px = Px(px)
    cr = cracks.get((t.cube.name, t.face))
    if cr and px.glow is None and px.eye is None:
        crack, chips = cr
        if (t.i, t.j) in crack:
            px = Px(EBONY[0])
        elif (t.i, t.j) in chips:
            px = Px(mix(px.color, CHIP, 0.55))
    return px


def generate(kind):
    tex_w, tex_h, cubes = javamodel.load_model(MODEL_CLASS[kind])
    body = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    glow = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    cracks = _crack_sets(kind, cubes)
    for cube in cubes.values():
        for t in cube.texels():
            px = _paint(kind, t, cracks)
            body.putpixel((t.tx, t.ty), px.color)
            if px.eye is not None:
                eyes.putpixel((t.tx, t.ty), px.eye)
            if px.glow is not None:
                if isinstance(px.glow, str):
                    rgb = GLOW_RGB[px.glow]
                    # keep a little of the painted shading so the glow is not a flat sticker
                    lum = sum(px.color[:3]) / (3 * 255)
                    a = int(150 + 105 * clamp(lum * 1.4))
                    glow.putpixel((t.tx, t.ty), rgb + (a,))
                else:
                    glow.putpixel((t.tx, t.ty), px.glow[:3] + (255,))
    base = f"textures/entity/piece/{kind}"
    return {base + ".png": body, base + "_eyes.png": eyes, base + "_glow.png": glow}, cubes
