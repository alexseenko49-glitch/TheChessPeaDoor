"""The night-8 monster_arm textures (64x64): the Chess Monster's ash-grey skin on a long arm that runs
along +z (the hand faces -z), with glossy black claws, and three progressively beaten variants.

monster_arm.png         clean: mottled ash skin, knuckle creases, tendons, a checker birthmark on the
                        upper arm, a bony elbow
monster_arm_hits_1..3   accumulated damage: purple-black bruises, then split skin (black cracks with a
                        raw dark-red core), and on the third beating a claw snapped off (cut out).
"""
from PIL import Image

from . import javamodel, monster
from .pixel import clamp, fbm, hash3, hexc, mix, pick

BRUISE = hexc("#2a0d1c")
BRUISE_EDGE = hexc("#4a2a2a")
CRACK = hexc("#050304")
RAW = hexc("#5a0d14")

# checker birthmark on the upper arm (part space centre, radius)
PATCHES = {"upper": [((0.0, 0.0, 9.0), 2.6)]}


def _checker(t):
    patches = PATCHES.get(t.cube.name)
    if not patches:
        return None
    x, y, z = t.pos
    best = 0.0
    for (cx, cy, cz), r in patches:
        d = ((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2) ** 0.5
        best = max(best, clamp((r + (fbm(x, y, z, seed=13) - 0.5) * 1.6 - d) / 0.8))
    if best <= 0:
        return None
    cell = (int((x + 64) // 1) + int((y + 64) // 1) + int((z + 64) // 2)) & 1
    return (monster.CHECK_IVORY if cell else monster.CHECK_BLACK), best * 0.8


def _skin(t, base, extra=0.0):
    col = pick(monster.SKIN, monster._skin_value(t, base) + extra, t.tx, t.ty)
    ch = _checker(t)
    if ch:
        col = mix(col, ch[0], ch[1])
    return col


def _claw(t, tip_z):
    """Glossy black, lighter ridge on top, sharpening toward the tip (the -z end)."""
    x, y, z = t.pos
    if t.face == "bottom":
        return monster.CLAW[0]
    v = 0.35 + (0.3 if t.face == "top" else 0.0) + (0.2 if t.face == "front" else 0.0)
    v -= 0.15 * clamp((z - tip_z) / 3.0)
    return pick(monster.CLAW, v, t.tx, t.ty, dither=0)


def _paint(t):
    n = t.cube.name
    x, y, z = t.pos
    if n.startswith("claw") or n == "thumb_claw":
        return _claw(t, -3.0 if n.startswith("claw") else -2.0)
    if n.startswith("finger") or n == "thumb":
        # knuckle creases every 2 px along the finger
        crease = -0.14 if (t.face != "front" and int(-z) % 2 == 1) else 0.0
        return _skin(t, 0.42, crease + (0.06 if t.face == "top" else 0.0))
    if n == "palm":
        extra = 0.0
        if t.face == "top" and int(x + 2) in (0, 2) and z > -4:
            extra += 0.12   # tendons on the back of the hand
        if t.face == "front":
            extra += 0.12   # knuckles
        if t.face == "bottom":
            extra -= 0.12
        return _skin(t, 0.42, extra)
    if n == "wrist":
        return _skin(t, 0.36)
    if n == "forearm":
        extra = 0.0
        if t.face == "top" and int(x + 1) == 0:
            extra += 0.1    # ulna ridge
        if z > 14:
            extra -= 0.05
        # stringy tendons near the wrist
        if z < 4 and t.face in ("left", "right") and int(y + 1) == 1:
            extra += 0.08
        return _skin(t, 0.4, extra)
    if n == "elbow":
        return _skin(t, 0.5, 0.12 if t.face in ("top", "back") else 0.0)
    if n == "upper":
        extra = -0.08 * clamp(z / 16.0)   # darker toward the shoulder outside
        return _skin(t, 0.44, extra)
    raise KeyError(n)


def _damage(t, col, hits):
    """Bruises (hits >= 1), split skin (>= 2), more of both (3)."""
    n = t.cube.name
    if n.startswith("claw") or n == "thumb_claw":
        return col
    x, y, z = t.pos
    # bruises: blotches whose count grows with the hits
    seeds = [(n, 3), (n, 7), (n, 11)][:hits]
    for name, s in seeds:
        b = fbm(x * 0.55 + s, y * 0.55, z * 0.35 + s * 2, seed=200 + s)
        if b > 0.62:
            col = mix(col, BRUISE, clamp((b - 0.62) * 5.0) * 0.85)
        elif b > 0.58:
            col = mix(col, BRUISE_EDGE, 0.4)
    if hits >= 2 and n in ("forearm", "upper", "palm", "elbow"):
        ridge = abs(fbm(x * 0.6 + 5, y * 0.6, z * 0.22, seed=210) - 0.5)
        width = 0.02 if hits == 2 else 0.032
        if ridge < width * 0.45:
            col = RAW
        elif ridge < width:
            col = CRACK
    return col


def generate():
    tex_w, tex_h, cubes = javamodel.load_model("MonsterArmModel")
    base = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    texels = []
    for cube in cubes.values():
        for t in cube.texels():
            col = _paint(t)
            base.putpixel((t.tx, t.ty), col)
            texels.append((t, col))
    out = {"textures/entity/chess_monster/monster_arm.png": base}
    for hits in (1, 2, 3):
        img = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        for t, col in texels:
            c = _damage(t, col, hits)
            if hits == 3 and t.cube.name == "claw_1":
                continue   # snapped off
            img.putpixel((t.tx, t.ty), c)
        out[f"textures/entity/chess_monster/monster_arm_hits_{hits}.png"] = img
    return out, cubes


def rest_offset(name):
    """Part origins in rest pose (reach 2 blocks), for previews."""
    hand_y = 24 - 5.6
    if name in ("wrist", "palm"):
        return (0, hand_y, 0)
    if name.startswith("finger_"):
        return ((int(name[-1]) - 1) * 1.5, hand_y, -5)
    if name.startswith("claw_"):
        return ((int(name[-1]) - 1) * 1.5, hand_y, -9)
    if name == "thumb":
        return (2, hand_y + 0.3, -2.5)
    if name == "thumb_claw":
        return (2, hand_y + 0.3, -5.5)
    if name in ("forearm",):
        return (0, hand_y, 0)
    if name in ("elbow", "upper"):
        return (0, hand_y, 16)
    raise KeyError(name)
