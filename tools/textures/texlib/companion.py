"""The generator knight (companion_knight, 64x64): an ordinary old cream/white plastic chess knight from a
1990s set that has been lying in a machine since 1992, plus its emissive eyes texture.

Plastic: soft matte shading with a broad satin highlight, yellowed in the crevices and toward the base,
a raised mould seam running over the middle of the piece, hairline scratches, grey scuffs, two melted /
heat-blistered spots and soot burns around the cable plugs, a green felt pad under the base.
Eyes: dark glass beads on the forehead (round eyes and the freed "^ ^" smile arcs); the emissive texture
lights them pale cyan.
"""
import math

from PIL import Image

from . import javamodel
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

PLASTIC = ramp("#3e372d", "#5b5245", "#7b705f", "#998d78", "#b4a890", "#c9bea5", "#d9cfb7", "#e6ddc7", "#f1ead8",
               "#faf6ea")
FELT = ramp("#0b1f12", "#123020", "#1a4029", "#235232")
GLASS = ramp("#06090c", "#0e1419", "#1a242c", "#2e3f4b", "#9fc6d4")
RUBBER = {"cable_0": ramp("#050506", "#0e0e10", "#1b1b1f", "#2c2c31"),
          "cable_1": ramp("#1a0606", "#330c0c", "#521616", "#6e2420"),
          "cable_2": ramp("#0e0f12", "#1e2026", "#33363e", "#4b4f59")}
BRASS = ramp("#3a2a10", "#6a4c1d", "#987030", "#c49a48", "#e6c46e")
MELT = hexc("#7a5a2e")
MELT_RIM = hexc("#3b2614")
SOOT = hexc("#1b1612")
EYE_GLOW = hexc("#c8fbff")
EYE_GLOW_EDGE = (110, 228, 255, 255)
EYE_GLOW_SIDE = (90, 210, 255, 150)

LIGHT_ANGLE = -0.65


def rest_offset(name):
    """Origin of the part that owns each cube (rotations ignored), absolute model space."""
    if name in ("base", "base_ring", "chest"):
        return (0, 24, 0)
    if name in ("neck", "mane"):
        return (0, 13, 0)
    if name in ("skull", "muzzle", "forelock"):
        return (0, 7, -0.5)
    if name == "ear_r":
        return (-2, 1, 0.5)
    if name == "ear_l":
        return (2, 1, 0.5)
    if name.startswith("r_"):
        return (-1.6, 2.5, -4.5)
    if name.startswith("l_"):
        return (1.6, 2.5, -4.5)
    if name in ("plug_0", "cable_0_a"):
        return (0, 17, 3)
    if name == "cable_0_b":
        return (0, 17, 10)
    if name in ("plug_1", "cable_1_a"):
        return (-3, 18, 0.5)
    if name == "cable_1_b":
        return (-10, 18, 0.5)
    if name in ("plug_2", "cable_2_a"):
        return (0, 10, 2.5)
    raise KeyError(name)


def _world(t):
    ox, oy, oz = rest_offset(t.cube.name)
    x, y, z = t.pos
    return x + ox, y + oy, z + oz


# blistered / melted spots and burn marks (world centre, radius, kind)
SPOTS = [
    ((2.8, 15.5, -1.5), 1.7, "melt"),     # chest, left front: heat blister
    ((-2.0, 1.5, 1.5), 1.3, "melt"),      # skull, behind the right ear
    ((0.0, 17.0, 3.2), 2.4, "soot"),      # around the back plug
    ((-3.2, 18.0, 0.5), 2.0, "soot"),     # around the flank plug
    ((0.0, 10.0, 2.7), 1.8, "soot"),      # around the neck plug
]


def _plastic_value(t):
    x, y, z = _world(t)
    if t.face == "top":
        v = 0.78
    elif t.face == "bottom":
        v = 0.3
    else:
        th = math.atan2(t.pos[0], -t.pos[2])
        v = 0.62 + 0.14 * math.cos(th - LIGHT_ANGLE) + 0.12 * max(0.0, math.cos(th - LIGHT_ANGLE)) ** 6
        _, _, top, bottom = t.edge()
        if top == 0:
            v += 0.06
        if bottom == 0 and t.fh > 2:
            v -= 0.08    # yellowed grime collecting at the lower edge
    v -= 0.1 * clamp((y - 16.0) / 8.0)          # older, dirtier toward the base
    v += (fbm(x * 0.35, y * 0.35, z * 0.35, seed=301) - 0.5) * 0.12
    v += (hash3(x * 4, y * 4, z * 4, 302) - 0.5) * 0.05
    return v


def _plastic(t, extra=0.0):
    x, y, z = _world(t)
    v = _plastic_value(t) + extra
    # the mould seam: a raised line down the middle of the piece (front, back and top)
    if t.face in ("front", "back", "top") and abs(x) < 0.5 and t.cube.name not in ("r_eye", "l_eye"):
        v += 0.1
    elif t.face in ("front", "back", "top") and abs(x) < 1.0 and t.cube.w >= 4:
        v -= 0.05
    col = pick(PLASTIC, v, t.tx, t.ty, dither=0.25)
    # yellowing in crevices / toward the base
    yellow = clamp((y - 18.0) / 6.0) * 0.25 + max(0.0, fbm(x * 0.2, y * 0.2, z * 0.2, seed=303) - 0.6) * 0.8
    col = mix(col, hexc("#b39a5e"), yellow * 0.5)
    # scuffs: grey smudges
    sc = fbm(x * 0.6 + 9, y * 0.6, z * 0.6, seed=304)
    if sc > 0.71:
        col = mix(col, hexc("#8d877b"), clamp((sc - 0.71) * 6.0) * 0.4)
    # hairline scratches: thin bright-then-dark lines
    ridge = abs(fbm(x * 0.5 + 3, y * 0.17, z * 0.5, seed=305) - 0.5)
    if ridge < 0.005:
        col = mix(col, hexc("#6a6050"), 0.45)
    elif ridge < 0.011:
        col = mix(col, hexc("#fffaf0"), 0.3)
    # melted blisters and soot
    for (cx, cy, cz), r, kind in SPOTS:
        d = ((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2) ** 0.5
        d += (fbm(x * 0.9, y * 0.9, z * 0.9, seed=306) - 0.5) * 1.2
        if d < r:
            if kind == "melt":
                bubble = hash3(x * 3, y * 3, z * 3, 307)
                if d > r - 0.6:
                    col = MELT_RIM
                else:
                    col = mix(MELT, hexc("#c49a5a"), 0.5 if bubble > 0.7 else 0.0)
            else:
                col = mix(col, SOOT, clamp((r - d) / r * 1.4) * 0.85)
    return col


def _paint(t):
    n = t.cube.name
    x, y, z = _world(t)
    if n == "base":
        if t.face == "bottom":
            return pick(FELT, 0.5 + (hash3(t.i, t.j, 1, 310) - 0.5) * 0.5, t.tx, t.ty)
        if t.is_side and t.j == 1:
            return _plastic(t, -0.08)
        return _plastic(t)
    if n == "base_ring":
        if t.is_side and t.j == 0:
            return _plastic(t, 0.06)
        return _plastic(t, -0.04)
    if n == "chest":
        if t.is_side and t.j == t.fh - 1:
            return _plastic(t, -0.1)    # groove where the body meets the base ring
        return _plastic(t)
    if n == "neck":
        if t.face == "front" and t.j < t.fh - 1:
            return _plastic(t, 0.05 if t.j % 2 == 0 else -0.03)    # moulded throat ridges
        return _plastic(t)
    if n == "mane":
        # carved mane: horizontal grooves
        return _plastic(t, -0.12 if int(y) % 2 == 0 else 0.02)
    if n == "forelock":
        return _plastic(t, -0.06 if int(z) % 2 == 0 else 0.04)
    if n in ("ear_r", "ear_l"):
        inner = t.face == "front"
        return _plastic(t, -0.22 if inner else 0.02)
    if n == "muzzle":
        if t.face == "front" and t.j == 1 and t.i in (0, 3):
            return pick(PLASTIC, 0.12, t.tx, t.ty, dither=0)    # nostrils
        if t.face == "bottom":
            return _plastic(t, -0.1)
        return _plastic(t, 0.02)
    if n == "skull":
        if t.face == "front" and t.j <= 3:
            return _plastic(t, 0.04)    # the forehead the eyes sit on
        return _plastic(t)
    if n in ("r_eye", "l_eye"):
        if t.face == "front":
            return GLASS[4] if (t.i, t.j) == (0, 0) else GLASS[1 + (t.i + t.j) % 2]
        return GLASS[0]
    if "smile" in n:
        return GLASS[1] if t.face != "top" else GLASS[2]
    if n.startswith("plug"):
        return pick(BRASS, 0.55 + (0.2 if t.face in ("top", "front") else -0.1) + (hash3(t.i, t.j, 2, 311) - 0.5) * 0.2,
                    t.tx, t.ty, dither=0)
    if n.startswith("cable"):
        key = "cable_" + n.split("_")[1]
        pal = RUBBER[key]
        v = 0.65 if t.face == "top" else 0.3 if t.face == "bottom" else 0.48
        # braided ribbing every other pixel along the cable
        rib = (int(x * 2 + 64) + int(y * 2 + 64) + int(z * 2 + 64)) % 3 == 0
        return pick(pal, v - (0.15 if rib else 0.0), t.tx, t.ty, dither=0)
    raise KeyError(n)


def _eye(t):
    n = t.cube.name
    if n in ("r_eye", "l_eye"):
        if t.face == "front":
            return EYE_GLOW if (t.i, t.j) != (1, 1) else EYE_GLOW_EDGE
        if t.face in ("left", "right", "top", "bottom"):
            return EYE_GLOW_SIDE
    if "smile" in n and t.face != "back":
        return EYE_GLOW if t.face == "front" else EYE_GLOW_SIDE
    return None


def generate():
    tex_w, tex_h, cubes = javamodel.load_model("CompanionKnightModel")
    body = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    eyes = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    for cube in cubes.values():
        for t in cube.texels():
            body.putpixel((t.tx, t.ty), _paint(t))
            e = _eye(t)
            if e:
                eyes.putpixel((t.tx, t.ty), e)
    base = "textures/entity/companion_knight/companion_knight"
    return {base + ".png": body, base + "_eyes.png": eyes}, cubes
