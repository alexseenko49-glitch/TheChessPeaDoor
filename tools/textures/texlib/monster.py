"""The Chess Monster texture (64x64) and its emissive eyes texture.

Every cube of ChessMonsterModel is painted on every face with solid-texturing: each texel knows
its position on the cube surface, so mottling, veins and the checkerboard skin pattern wrap
seamlessly around edges, while the face, grin, ribs, spine, joints and claws are placed per face.
"""
from PIL import Image

from . import javamodel
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp, value_noise

SKIN = ramp("#0d0c10", "#17151a", "#221f26", "#2e2a32", "#3b373f", "#4a454d", "#5a555c", "#6c666c", "#807a7e", "#958f91")
PORCELAIN = ramp("#3f3a36", "#5e5750", "#82796d", "#a39a8b", "#beb5a5", "#d4ccbd", "#e5dfd2", "#f2eee4")
MOUTH = ramp("#040203", "#10060a", "#200a10", "#3a1219")
TEETH = ramp("#6e6656", "#9b927c", "#c7bea4", "#e4dcc6")
CLAW = ramp("#040405", "#0f0e12", "#1d1b21", "#34313a", "#5a5562")
IRON = ramp("#08070a", "#131117", "#1f1c24", "#2e2a35", "#423d4b")
CHECK_IVORY = hexc("#c2b89f")
CHECK_BLACK = hexc("#070609")
SOCKET = hexc("#050405")
SOCKET_RED = hexc("#2b0508")

EYE_CORE = hexc("#fff6dc")
EYE_GLOW = (255, 52, 40, 170)
EYE_GLOW_SIDE = (255, 40, 30, 95)

# ---------------------------------------------------------------- face maps
# skull front (6x6), columns from the viewer's left (= the monster's right side).
#   L/M/D porcelain light/mid/dark, K socket, E glowing eye pixel (socket), n nostril,
#   m mouth gap, T tooth, c crack
SKULL_FRONT = [
    "MLLLLM",
    "DLLcLD",
    "KEMcEK",
    "DKLMKD",
    "mLnnLm",
    "mTTTTm",
]
JAW_FRONT = [
    "DmmmmD",
    "DLLMLD",
]
CHIN_FRONT = ["DMD"]
# skull right side (6 wide, col 5 = front edge): mask on the front two columns, crooked grin rising
SKULL_RIGHT = [
    "ssssDM",
    "ssssDL",
    "ssssDK",
    "sssssD",
    "sssmmm",
    "ssssTT",
]
# skull left side (col 0 = front edge): the grin stays low and runs further back
SKULL_LEFT = [
    "MDssss",
    "LDssss",
    "KDssss",
    "Dsssss",
    "mDssss",
    "TTTmss",
]
JAW_RIGHT = [  # 5 wide, col 4 = front
    "sssmm",
    "sssDD",
]
JAW_LEFT = [  # col 0 = front
    "mmmms",
    "DDsss",
]


def _skin_value(t, base=0.5):
    x, y, z = t.pos
    v = base + 0.08
    face = t.face
    if face == "top":
        v += 0.12
    elif face == "bottom":
        v -= 0.22
    elif face == "back":
        v -= 0.04
    if t.is_side:
        v -= 0.12 * t.height_frac
        l, r, top, _ = t.edge()
        if t.fw > 1 and (l == 0 or r == 0):
            v -= 0.06
        if top == 0:
            v += 0.05
    # mottled ash: large blotches + fine grain
    v += (fbm(x * 0.45, y * 0.45, z * 0.45, seed=11) - 0.5) * 0.4
    v += (hash3(x * 2, y * 2, z * 2, 5) - 0.5) * 0.09
    # thin dark veins (ridged noise)
    ridge = abs(fbm(x * 0.33, y * 0.22, z * 0.33, seed=23) - 0.5)
    if ridge < 0.018:
        v -= 0.16
    return v


# Deliberately placed checkerboard "birthmarks" (part-space centre, radius) per cube.
CHECKER_PATCHES = {
    "ribcage": [((-1.6, -7.2, -2.0), 2.9), ((2.4, -4.2, 2.0), 2.6), ((4.0, -7.5, 0.0), 1.6)],
    "lower_ribs": [((1.5, -1.0, -1.5), 2.0)],
    "pelvis": [((-2.0, 0.0, -1.5), 1.7)],
    "shoulder_blades": [((-2.0, -7.0, 3.0), 2.2)],
    "spine": [((0.5, -3.5, 1.0), 1.4)],
    "r_upper_arm": [((0.0, 3.0, -1.0), 2.4)],
    "l_upper_arm": [((0.0, 7.5, 1.0), 2.0)],
    "l_thigh": [((0.0, 3.0, -1.0), 2.4)],
    "r_thigh": [((0.0, 6.5, 1.0), 1.8)],
    "r_shoulder": [((0.0, -1.0, 0.0), 2.0)],
}


def _checker(t, strength):
    """Faded black/ivory checkerboard patches growing on the skin like a birthmark."""
    patches = CHECKER_PATCHES.get(t.cube.name)
    if not patches:
        return None
    x, y, z = t.pos
    best = 0.0
    for (cx, cy, cz), r in patches:
        d = ((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2) ** 0.5
        ragged = (fbm(x * 0.9, y * 0.9, z * 0.9, seed=13) - 0.5) * 1.6
        best = max(best, clamp((r + ragged - d) / 0.8))
    if best <= 0.0:
        return None
    cell = (int((x + 64) // 2) + int((y + 64) // 2) + int((z + 64) // 2)) & 1
    wear = hash3(x * 3, y * 3, z * 3, 99)
    if wear < 0.1:
        return None
    return (CHECK_IVORY if cell else CHECK_BLACK), best * strength * (0.6 + 0.3 * wear)


def _skin(t, base=0.45, checker=0.0, extra=0.0):
    v = _skin_value(t, base) + extra
    col = pick(SKIN, v, t.tx, t.ty)
    if checker > 0:
        ch = _checker(t, checker)
        if ch:
            col = mix(col, ch[0], ch[1])
    return col


def _porcelain(t, ch, v_base):
    x, y, z = t.pos
    shadeval = {"L": 0.82, "M": 0.62, "D": 0.4}[ch] + v_base
    shadeval += (hash3(x * 4, y * 4, z * 4, 3) - 0.5) * 0.1
    return pick(PORCELAIN, shadeval, t.tx, t.ty, dither=0.2)


def _face_char(t, ch, side_base):
    if ch in "LMD":
        return _porcelain(t, ch, 0.0)
    if ch == "K":
        return SOCKET
    if ch == "E":
        return SOCKET_RED
    if ch == "x":
        return SOCKET
    if ch == "n":
        return pick(PORCELAIN, 0.05, t.tx, t.ty)
    if ch == "m":
        return MOUTH[0]
    if ch == "T":
        return TEETH[3 if (t.i * 7 + t.j) % 4 else 1]
    if ch == "c":
        return pick(PORCELAIN, 0.12, t.tx, t.ty)
    return side_base(t)


# ---------------------------------------------------------------- per cube painters

def _paint_skull(t):
    f = t.face
    if f == "front":
        return _face_char(t, SKULL_FRONT[t.j][t.i], lambda tt: _skin(tt))
    if f == "right":
        return _face_char(t, SKULL_RIGHT[t.j][t.i], lambda tt: _skin(tt, 0.4))
    if f == "left":
        return _face_char(t, SKULL_LEFT[t.j][t.i], lambda tt: _skin(tt, 0.4))
    if f == "bottom":
        # roof of the maw; the last row (front edge) is the upper teeth seen from below
        if t.j == t.fh - 1:
            return TEETH[1 if t.i % 2 else 2]
        if t.j == t.fh - 2 and t.i in (0, t.fw - 1):
            return TEETH[1]
        return pick(MOUTH, 0.55 - t.j * 0.08 + (hash3(t.i, t.j, 1, 8) - 0.5) * 0.3, t.tx, t.ty)
    if f == "back":
        # a stitched scar across the back of the skull
        if t.j == 3 and 1 <= t.i <= 4:
            return pick(SKIN, 0.75 if t.i % 2 else 0.15, t.tx, t.ty, dither=0)
        return _skin(t, 0.36)
    return _skin(t, 0.5)


def _paint_jaw(t):
    f = t.face
    if f == "front":
        return _face_char(t, JAW_FRONT[t.j][t.i], lambda tt: _skin(tt))
    if f == "right":
        return _face_char(t, JAW_RIGHT[t.j][t.i], lambda tt: _skin(tt, 0.38))
    if f == "left":
        return _face_char(t, JAW_LEFT[t.j][t.i], lambda tt: _skin(tt, 0.38))
    if f == "top":
        # floor of the maw: lower teeth along the front, a black tongue
        if t.j == t.fh - 1:
            return TEETH[2 if t.i % 2 == 0 else 1]
        if t.i in (0, t.fw - 1) and t.j >= t.fh - 3:
            return TEETH[1]
        tongue = 0.75 if 2 <= t.i <= 3 and t.j <= 2 else 0.35
        return pick(MOUTH, tongue - t.j * 0.05, t.tx, t.ty)
    if f == "bottom":
        return _skin(t, 0.3)
    return _skin(t, 0.36)


def _paint_chin(t):
    if t.face == "front":
        return _face_char(t, CHIN_FRONT[0][t.i], lambda tt: _skin(tt))
    if t.face in ("right", "left"):
        return _porcelain(t, "D", -0.08)
    return _skin(t, 0.3)


def _paint_crown_band(t):
    if t.is_side:
        # tarnished iron circlet set with ivory studs (a stud on every other square)
        stud = t.i % 3 == 1
        if stud:
            return mix(CHECK_IVORY, hexc("#f0e8d2"), 0.3)
        return pick(IRON, 0.55 if t.face in ("front", "left") else 0.35, t.tx, t.ty, dither=0)
    if t.face == "top":
        edge = min(t.edge())
        return pick(IRON, 0.35 + (0.25 if edge == 0 else 0.0) + (hash3(t.i, t.j, 0, 4) - 0.5) * 0.2, t.tx, t.ty)
    return IRON[1]


def _paint_spike(t):
    # black lacquer spike with a bone-white tip
    if t.face == "top" or (t.is_side and t.j == 0 and t.cube.h > 1):
        return TEETH[3] if t.face == "top" else TEETH[2]
    if t.is_side:
        return pick(IRON, 0.75 if t.face in ("front", "left") else 0.4, t.tx, t.ty, dither=0)
    return IRON[0]


def _paint_neck(t):
    tendon = 0.12 if (t.is_side and t.i == t.fw // 2 and t.face in ("front", "right", "left")) else 0.0
    return _skin(t, 0.38, extra=tendon)


def _paint_torso(t):
    name = t.cube.name
    x, y, z = t.pos
    extra = 0.0
    if name in ("ribcage", "lower_ribs") and t.face in ("front", "right", "left"):
        # ribs: ridges every other row, sternum in the middle
        rib = int(y + 64) % 2 == 0
        extra += 0.16 if rib else -0.14
        if t.face == "front" and abs(x) < 0.6:
            extra = 0.06
        if t.face == "front" and name == "ribcage" and abs(x) > 2.5 and t.j >= t.fh - 2:
            extra -= 0.12  # hollow below the ribs
    if t.face == "back" and name in ("ribcage", "lower_ribs", "spine", "pelvis"):
        # vertebrae
        if abs(x) < 0.6:
            extra += 0.2 if int(y + 64) % 2 == 0 else -0.05
        elif abs(x) < 1.6:
            extra -= 0.08
    if name == "spine" and t.face == "front":
        extra -= 0.08 if abs(x) < 0.6 else 0.0  # sunken belly line
    if name == "pelvis" and t.face == "front" and abs(x) > 1.9:
        extra += 0.15  # hip bones
    if name == "shoulder_blades":
        edge = min(t.edge())
        extra += 0.14 if edge == 0 else -0.04
    return _skin(t, 0.44, checker=0.95, extra=extra)


def _paint_upper_arm(t):
    extra = 0.0
    if t.is_side and t.j >= t.fh - 2:
        extra += 0.14 if t.j == t.fh - 2 else 0.04  # elbow knob
    return _skin(t, 0.44, checker=0.9, extra=extra)


def _paint_shoulder(t):
    return _skin(t, 0.52, checker=0.8, extra=0.08 if t.face == "top" else 0.0)


def _paint_forearm(t):
    extra = 0.0
    if t.is_side:
        if t.j == 0:
            extra += 0.1
        if t.face in ("front", "back") and t.i == 0:
            extra += 0.08  # tendon / ulna ridge
        if t.j >= t.fh - 2:
            extra -= 0.06  # bony wrist
    return _skin(t, 0.4, extra=extra)


def _paint_palm(t):
    extra = -0.12 if t.face == "back" else 0.0
    if t.face == "front" and t.j == t.fh - 1:
        extra += 0.12  # knuckles
    return _skin(t, 0.4, extra=extra)


def _claw(t, length):
    """Fingers/toes: the last `length` rows are a glossy black claw."""
    rows_from_tip = t.fh - 1 - t.j
    if t.face == "bottom":
        return CLAW[0]
    if t.is_side and rows_from_tip < length:
        gloss = 0.75 if (t.face in ("front", "left") and rows_from_tip == length - 1) else 0.3
        if rows_from_tip == 0:
            gloss -= 0.2
        return pick(CLAW, gloss, t.tx, t.ty, dither=0)
    return None


def _paint_finger(t):
    c = _claw(t, 2)
    if c:
        return c
    extra = -0.14 if (t.is_side and t.j in (1, 3)) else 0.0  # knuckle creases
    return _skin(t, 0.42, extra=extra)


def _paint_thumb(t):
    c = _claw(t, 2)
    if c:
        return c
    return _skin(t, 0.4, extra=-0.12 if t.j == 1 else 0.0)


def _paint_thigh(t):
    return _skin(t, 0.42, checker=0.9)


def _paint_shin(t):
    extra = 0.0
    if t.is_side:
        if t.j <= 1:
            extra += 0.16 if t.j == 0 else 0.06  # knee cap
        if t.face == "front":
            extra += 0.1 if t.i == 0 else -0.02  # shin bone ridge
        extra -= 0.08 * t.height_frac
    return _skin(t, 0.4, extra=extra)


def _paint_foot(t):
    # long feet with three clawed toes along the front
    if t.face == "front":
        return CLAW[3] if t.i == 0 else CLAW[1]
    if t.face == "top":
        if t.j == t.fh - 1:
            return CLAW[2]
        if t.j == t.fh - 2:
            return CLAW[3]
        return _skin(t, 0.42, extra=-0.1 if t.i == 1 else 0.05)
    if t.face in ("right", "left"):
        front_col = t.fw - 1 if t.face == "right" else 0
        if t.i == front_col:
            return CLAW[2]
    if t.face == "bottom":
        return SKIN[1]
    return _skin(t, 0.36)


PAINTERS = [
    ("skull", _paint_skull),
    ("jaw", _paint_jaw),
    ("chin", _paint_chin),
    ("crown_band", _paint_crown_band),
    ("spike", _paint_spike),
    ("neck", _paint_neck),
    ("ribcage", _paint_torso),
    ("lower_ribs", _paint_torso),
    ("shoulder_blades", _paint_torso),
    ("spine", _paint_torso),
    ("pelvis", _paint_torso),
    ("upper_arm", _paint_upper_arm),
    ("shoulder", _paint_shoulder),
    ("forearm", _paint_forearm),
    ("palm", _paint_palm),
    ("finger", _paint_finger),
    ("thumb", _paint_thumb),
    ("thigh", _paint_thigh),
    ("shin", _paint_shin),
    ("foot", _paint_foot),
]


def _painter_for(name):
    for key, fn in PAINTERS:
        if key in name:
            return fn
    raise KeyError("no painter for monster cube " + name)


def _eye(t):
    """Emissive pixels: the glowing pupils and a red glow filling the sockets."""
    name, f = t.cube.name, t.face
    if name == "skull":
        if f == "front":
            ch = SKULL_FRONT[t.j][t.i]
            if ch == "E":
                return EYE_CORE
            if ch == "K" and t.j in (2, 3):
                return EYE_GLOW
        if f == "right" and SKULL_RIGHT[t.j][t.i] == "K" and t.j in (2, 3):
            return EYE_GLOW_SIDE
        if f == "left" and SKULL_LEFT[t.j][t.i] in "Kx" and t.j in (2, 3):
            return EYE_GLOW_SIDE
    return None


def generate():
    tex_w, tex_h, cubes = javamodel.load_model("ChessMonsterModel")
    body = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    for cube in cubes.values():
        paint = _painter_for(cube.name)
        for t in cube.texels():
            body.putpixel((t.tx, t.ty), paint(t))
            e = _eye(t)
            if e:
                eyes.putpixel((t.tx, t.ty), e)
    return {"textures/entity/chess_monster/chess_monster.png": body,
            "textures/entity/chess_monster/chess_monster_eyes.png": eyes}, cubes


# ---------------------------------------------------------------- rest pose (previews, statue spread)

def rest_offset(name):
    """Rest-pose origin of the part owning each cube (sum of PartPose offsets, rotations ignored),
    relative to the model root at the feet (world up is -y). Keep in sync with createBodyLayer()."""
    side = -1.0 if name.startswith("r_") else 1.0
    table = {
        "pelvis": (0, 3, 0), "spine": (0, 2, 0), "lower_ribs": (0, -3, 0), "ribcage": (0, -3, 0),
        "shoulder_blades": (0, -3, 0), "neck": (0, -12, -0.5), "skull": (0, -14, -0.5),
        "jaw": (0, -16, 1.0), "chin": (0, -16, 1.0),
    }
    if name in table:
        return table[name]
    if name == "crown_band" or name.startswith("spike"):
        return (0, -22, -0.5)
    base = name[2:]
    if base == "thigh":
        return (1.5 * side, 3, 0)
    if base == "shin":
        return (1.5 * side, 13, 0)
    if base == "foot":
        return (1.5 * side, 23, 0)
    if base in ("upper_arm", "shoulder"):
        return (5 * side, -11, 0)
    if base == "forearm":
        return (5 * side, 2, 0)
    if base == "palm":
        return (5 * side, 14, 0)
    if base.startswith("finger_"):
        f = int(base[-1])
        s = -side  # +1 = right
        return (5 * side + (f - 1) * s, 16, 0)
    if base == "thumb":
        return (5 * side - 1.5 * side, 14.5, -0.5)
    raise KeyError(name)
