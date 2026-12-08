"""v7 mob textures (ARCHITECTURE.md §42-§48), painted texel by texel on the posed rest geometry read from the Java
models (texlib/rig.py), lit from the front-left-top like the v3/v4 creatures.

black_sentinel   black-lacquered plate armour (blue-black steel with a hard specular streak, brass rivets and
                 rims), a crenellated rook helm with a visor slit, a tower shield (lacquer field, brass rim, an
                 ivory rook emblem and a red-brass boss), a flail with a chess-oak grip, iron chain links and a
                 spiked ball. _eyes: red ember eyes in the visor slit, a faint glow in the ball's cracks.
checker_wraith   translucent smoke-violet shroud (per-texel alpha, thicker at folds, thinning toward the tatters),
                 a checkered ivory/onyx hem, ragged tatters, a void inside the hood, bone claws.
                 _eyes: two pale cyan hollow eyes with a cold halo.
trian_hunter     near-black green hide with faint triangular scales, pale spine tips and claws, a point-down
                 triangular mask (alpha-cut) of dark jade. _mask (emissive): mint rim, three triangle eyes, vein
                 lines; also a faint glow along the spines and the tail triangle.
trigon           emerald plate cut to a point-up triangle with a mint rim and engraved inner triangle (like the Trian
                 sky emblem), one eye (white with a green iris), three small orbiting triangles. All drawn as
                 emissive; _glow is the bloom layer (additive).
checker_boar     black/ivory checkerboard hide in world-aligned 2 px squares, a coarse bristle crest, dusky snout,
                 ivory crenellated tusks, dark hooves, small amber eyes.
ebony_hen        glossy jet feathers with a violet/green sheen, ivory crown-comb on a gold band, pale beak, a
                 crimson wattle, ivory legs, amber eyes.
chess_citizen    porcelain ball head with a friendly face; robes per trade (_farmer/_smith/_scribe/_jeweller):
                 straw hat, leather apron, gold-rimmed glasses + book, gold chain + medal.
rook_guard       white marble plate (veined) with gold trim, a checkered tabard down the tower, a gold crown badge,
                 a visor slit in the battlement collar; a halberd with a steel axe and a dark-wood pole.
                 _eyes: azure eyes in the visor slit.
"""
import math

from PIL import Image

from . import rig
from .miners import LIGHT, _bevel, _dot
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

T = "textures/entity/"

STEEL_BLACK = ramp("#040408", "#08080e", "#0e0e16", "#15151f", "#1e1e2b", "#2a2a3a", "#3a3a4e", "#525268",
                   "#7a7a94", "#b4b4cc")
BRASS = ramp("#2e200c", "#56401a", "#86652a", "#b48b3e", "#d8b25e", "#f2d68e")
GOLD = ramp("#3a2606", "#6e4a0c", "#a5761a", "#d4a32c", "#f0c84a", "#fde68a", "#fff6cc")
IVORY = ramp("#5a5244", "#7d7461", "#a99f88", "#cdc3aa", "#e6dec8", "#f8f3e6")
MARBLE = ramp("#8d887e", "#aaa597", "#c6c0b0", "#dcd6c6", "#ece7da", "#f7f4ec", "#fffdf8")
IRON = ramp("#141418", "#24242b", "#383841", "#52525d", "#73737f", "#9a9aa6")
OAK = ramp("#1d120c", "#2e1d12", "#43291a", "#5a3822", "#714a2d")
RED_EYE = (255, 70, 40)


def _n(v):
    l = math.sqrt(sum(c * c for c in v)) or 1.0
    return tuple(c / l for c in v)


def diffuse(wn):
    return max(0.0, _dot(wn, LIGHT))


def lit(t, wn, base=0.35, amp=0.36, bevel=True):
    return base + amp * diffuse(wn) + (_bevel(t) if bevel else 0.0)


def fmap(t, rows):
    """Character of an ASCII face map at this texel ('.' if outside)."""
    if t.j < len(rows) and t.i < len(rows[t.j]):
        return rows[t.j][t.i]
    return "."


def _new(r):
    return Image.new("RGBA", (r.tex_w, r.tex_h), (0, 0, 0, 0))


def specular(wp, wn, power=24):
    """A hard turned-metal highlight from the cylinder angle of side texels."""
    x, _, z = wp
    if abs(wn[1]) > 0.7:
        return 0.0
    theta = math.atan2(x, -z)
    return max(0.0, math.cos(theta + 0.6)) ** power


# =============================================================================== black sentinel

SHIELD_EMBLEM = [        # 14 x 22, outer face of the tower shield (col 0 = front edge)
    "bbbbbbbbbbbbbb",
    "b............b",
    "b............b",
    "b..I.II.II.I.b",
    "b..IIIIIIIII.b",
    "b...IIIIIII..b",
    "b...IIkIkII..b",
    "b...IIIIIII..b",
    "b....IIIII...b",
    "b....IIIII...b",
    "b....IIkII...b",
    "b....IIkII...b",
    "b....IIIII...b",
    "b...IIIIIII..b",
    "b..IIIIIIIII.b",
    "b..iiiiiiiii.b",
    "b............b",
    "b..r.r.r.r.r.b",
    "b.r.r.r.r.r..b",
    "b............b",
    "b............b",
    "bbbbbbbbbbbbbb",
]


def _sentinel_px(t, wp, wn):
    n = t.cube.name
    d = diffuse(wn)
    eye = None
    if n == "shield_plate":
        if t.face == "left":
            ch = SHIELD_EMBLEM[t.j][t.fw - 1 - t.i] if t.j < 22 else "."
            if ch == "b":
                return pick(BRASS, 0.45 + 0.4 * d + _bevel(t), t.tx, t.ty, 0.2), None
            if ch in "Ii":
                return pick(IVORY, (0.7 if ch == "I" else 0.35) + 0.25 * d, t.tx, t.ty, 0.2), None
            if ch == "k":
                return STEEL_BLACK[1], None
            if ch == "r":
                return pick(BRASS, 0.3 + 0.2 * d, t.tx, t.ty, 0.2), None
            v = 0.3 + 0.28 * d + (fbm(wp[1] * 0.3, wp[2] * 0.6, seed=711) - 0.5) * 0.12
            if hash3(t.tx, t.ty, 3, 712) > 0.96:
                v += 0.25                                       # dents catching light
            return pick(STEEL_BLACK, v, t.tx, t.ty, 0.25), None
        if t.face == "right":                                   # inner side: straps and wood
            if t.j in (5, 6, 15, 16):
                return pick(OAK, 0.4 + 0.3 * d, t.tx, t.ty, 0.2), None
            return pick(OAK, 0.15 + 0.2 * d + (hash3(t.i, 0, 0, 713) - 0.5) * 0.1, t.tx, t.ty, 0.2), None
        return pick(BRASS, 0.35 + 0.35 * d, t.tx, t.ty, 0.2), None   # rim edge
    if n == "shield_boss":
        return pick(BRASS, 0.45 + 0.45 * d + (0.2 if (t.i, t.j) == (1, 1) else 0.0), t.tx, t.ty, 0.15), None
    if n == "flail_handle":
        if wp[2] > -3.0 and wp[2] < 1.0:
            return pick(OAK, 0.35 + 0.35 * d + (0.15 if t.i % 2 == 0 else 0.0), t.tx, t.ty, 0.2), None
        return pick(IRON, 0.35 + 0.4 * d, t.tx, t.ty, 0.2), None
    if n == "chain_link":
        return pick(IRON, (0.55 if t.j % 2 == 0 else 0.2) + 0.3 * d, t.tx, t.ty, 0.1), None
    if n.startswith("spike"):
        tip = t.i in (0, t.fw - 1) if n == "spike_x" else (t.j == 0 if n == "spike_y" else t.i in (0, t.fw - 1))
        return pick(IRON, 0.6 + 0.3 * d + (0.15 if tip else 0.0), t.tx, t.ty, 0.1), None
    if n == "ball_core":
        v = 0.25 + 0.4 * d + _bevel(t)
        col = pick(STEEL_BLACK, v, t.tx, t.ty, 0.2)
        if hash3(t.tx, t.ty, 1, 714) > 0.9:
            col = mix(col, hexc("#7a1a10"), 0.6)
            eye = (255, 80, 30, 90)
        return col, eye
    # plate armour
    v = 0.24 + 0.32 * d + _bevel(t)
    v += 0.5 * specular(wp, wn, 30) if n in ("chest", "helm", "r_pauldron", "l_pauldron", "breastplate") else 0.0
    v += (fbm(wp[0] * 0.4, wp[1] * 0.4, wp[2] * 0.4, seed=715) - 0.5) * 0.08
    col = pick(STEEL_BLACK, v, t.tx, t.ty, 0.2)
    i0, i1, j0, j1 = t.edge()
    # brass rims on plate edges
    rim_cubes = ("fauld", "r_pauldron", "l_pauldron", "r_gauntlet", "l_gauntlet", "gorget", "r_sabaton", "l_sabaton")
    if t.is_side and n in rim_cubes and (j1 == 0 or (n.endswith("pauldron") and j0 == 0)):
        col = pick(BRASS, 0.4 + 0.4 * d, t.tx, t.ty, 0.2)
    if t.is_side and n == "fauld" and t.i % 3 == 2 and j1 > 0:
        col = pick(STEEL_BLACK, v - 0.2, t.tx, t.ty, 0.2)       # lame splits
    if n == "breastplate" and t.face == "front":
        # a brass-inlaid rook on the breastplate, rivets in the corners
        rook = ["..........", "..I.II.I..", "..IIIIII..", "...IIII...", "...IIII...", "...IIII...", "..IIIIII..",
                ".........."]
        ch = fmap(t, rook)
        if ch == "I":
            col = pick(BRASS, 0.5 + 0.35 * d, t.tx, t.ty, 0.2)
        if (t.i, t.j) in ((0, 0), (9, 0), (0, 7), (9, 7)):
            col = BRASS[4]
    if n in ("chest", "r_leg", "l_leg", "r_arm", "l_arm") and t.is_side and t.j % 4 == 3:
        col = pick(STEEL_BLACK, v - 0.15, t.tx, t.ty, 0.2)      # plate seams
    if n == "helm":
        if t.face == "front":
            # visor slit (row 3) with two red embers, breathing holes below
            if t.j == 3 and 1 <= t.i <= 6:
                col = hexc("#050204")
                if t.i in (2, 5):
                    col = hexc("#ff5a3a")
                    eye = RED_EYE + (255,)
                elif t.i in (1, 3, 4, 6):
                    eye = (200, 30, 20, 80)
            if t.j == 2 and 1 <= t.i <= 6:
                col = pick(BRASS, 0.45 + 0.3 * d, t.tx, t.ty, 0.2)
            if t.j in (5, 6) and t.i in (2, 4) and t.j == 5:
                col = STEEL_BLACK[0]
            if t.j == 6 and t.i in (3, 5):
                col = STEEL_BLACK[0]
            if t.i in (3, 4) and t.j < 2:
                col = pick(BRASS, 0.4 + 0.3 * d, t.tx, t.ty, 0.2)    # nasal ridge
        elif t.is_side and t.j == 0:
            col = pick(BRASS, 0.35 + 0.35 * d, t.tx, t.ty, 0.2)
    if n.startswith("merlon") and t.face == "top":
        col = pick(STEEL_BLACK, 0.55, t.tx, t.ty, 0.2)
    if n.endswith("gauntlet") and t.is_side and t.j == 1 and t.i % 2 == 0:
        col = pick(BRASS, 0.5 + 0.3 * d, t.tx, t.ty, 0.2)        # knuckle studs
    return col, eye


def generate_black_sentinel():
    r = rig.parse("BlackSentinelModel")
    body, eyes = _new(r), _new(r)
    for t, wp, wn in r.texels():
        col, e = _sentinel_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), col[:3] + (255,))
        if e:
            eyes.putpixel((t.tx, t.ty), e)
    b = T + "black_sentinel/black_sentinel"
    return {b + ".png": body, b + "_eyes.png": eyes}


# =============================================================================== checker wraith

SHROUD = ramp("#07060b", "#0e0c15", "#16131f", "#201b2c", "#2b253b", "#38304b", "#4a4062", "#62577e")
ONYX = hexc("#0b0a10")
BONE = ramp("#4a463e", "#7a7466", "#a8a08e", "#d2cab4", "#efe8d4")


def _wraith_px(t, wp, wn):
    n = t.cube.name
    x, y, z = wp
    d = diffuse(wn)
    fold = math.sin(math.atan2(x, -z) * 5.0 + fbm(x * 0.25, y * 0.15, z * 0.25, seed=721) * 4.0)
    v = 0.3 + 0.25 * d + 0.12 * fold + _bevel(t)
    a = 0.62 + 0.18 * fold + (fbm(x * 0.3, y * 0.3, z * 0.3, seed=722) - 0.5) * 0.3
    eye = None
    if n == "hood" and t.face == "front":
        # void inside the hood: cloth rim of 1 px, darkness, two eyes
        i0, i1, j0, j1 = t.edge()
        if min(i0, i1) >= 1 and j0 >= 1:
            depth = min(i0, i1, j0 + 1, j1 + 1)
            col = mix(hexc("#020104"), SHROUD[1], 0.25 / depth)
            a = 0.97
            if t.j == 3 and t.i in (2, 5):
                col = hexc("#d9fbff")
                eye = (190, 250, 255, 255)
            elif (t.j == 3 and t.i in (1, 3, 4, 6)) or (t.j in (2, 4) and t.i in (2, 5)):
                eye = (90, 200, 230, 110)
            return col[:3] + (int(a * 255),), eye
    if n in ("r_claw", "l_claw"):
        col = pick(BONE, 0.35 + 0.45 * d + (0.15 if t.j == 0 else 0) - (0.3 if t.j == t.fh - 1 and t.i % 2 else 0), t.tx,
                   t.ty, 0.2)
        if t.j == t.fh - 1 and t.i % 2 == 1:
            return (0, 0, 0, 0), None
        return col[:3] + (235,), None
    if n == "hem" and t.face != "top":
        # checkered ivory/onyx band, 1 px squares
        sq = (math.floor(x + 0.5 * (t.face in ("left", "right"))) + math.floor(z) * (t.face in ("left", "right")) + t.j) & 1
        if t.face in ("front", "back"):
            sq = (t.i + t.j) & 1
        col = pick(IVORY, 0.45 + 0.35 * d, t.tx, t.ty, 0.2) if sq else ONYX
        return col[:3] + (int(clamp(0.85) * 255),), None
    if n == "tatter":
        if t.face == "top":
            return (0, 0, 0, 0), None
        # ragged strips: each column ends at a random length, gaps between strips
        col_id = t.i
        length = 1 + int(hash3(col_id, 0, 0, 723 + len(t.face)) * 4.0)
        gap = hash3(col_id, 1, 0, 724 + len(t.face)) < 0.22
        if t.j >= length or gap or t.face == "bottom":
            return (0, 0, 0, 0), None
        a *= 0.85 - 0.18 * t.j
        col = pick(SHROUD, v - 0.05 * t.j, t.tx, t.ty, 0.3)
        return col[:3] + (int(clamp(a) * 255),), None
    if n in ("skirt_upper",):
        a *= 0.9
    if n in ("r_cuff", "l_cuff") and t.is_side and t.j == t.fh - 1:
        if t.i % 2:
            return (0, 0, 0, 0), None
    col = pick(SHROUD, v, t.tx, t.ty, 0.3)
    if n == "shoulders" and t.is_side and t.j == t.fh - 1 and t.i % 2 == 0:
        col = pick(IVORY, 0.25, t.tx, t.ty, 0)          # stitched trim
    if n == "hood_brim" and t.face in ("front", "bottom"):
        col = pick(SHROUD, v + 0.15, t.tx, t.ty, 0.3)
    return col[:3] + (int(clamp(a, 0.35, 0.95) * 255),), eye


def generate_checker_wraith():
    r = rig.parse("CheckerWraithModel")
    body, eyes = _new(r), _new(r)
    for t, wp, wn in r.texels():
        col, e = _wraith_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), col)
        if e:
            eyes.putpixel((t.tx, t.ty), e)
    b = T + "checker_wraith/checker_wraith"
    return {b + ".png": body, b + "_eyes.png": eyes}


# =============================================================================== trian hunter

HIDE = ramp("#030605", "#071009", "#0c1810", "#122318", "#1a3022", "#24402e", "#30543c")
JADE = ramp("#03120a", "#082414", "#0e3a20", "#16552f", "#227542")
MINT = (150, 255, 190)
TRI_EYE = ["#...#", ".#.#.", "..#.."]


def _point_down(i, j, w, h):
    """Inside a point-down triangle spanning a w x h face (row 0 = wide top)."""
    half = (w / 2.0) * (1.0 - j / max(h - 1.0, 1.0)) + 0.35
    return abs(i + 0.5 - w / 2.0) <= half


def _hunter_px(t, wp, wn):
    n = t.cube.name
    x, y, z = wp
    d = diffuse(wn)
    glow = None
    if n == "mask":
        if t.face in ("front", "back"):
            if not _point_down(t.i, t.j, t.fw, t.fh):
                return (0, 0, 0, 0), None
            edge = not (_point_down(t.i - 1, t.j, t.fw, t.fh) and _point_down(t.i + 1, t.j, t.fw, t.fh)) or t.j == 0
            col = pick(JADE, 0.35 + 0.3 * d, t.tx, t.ty, 0.2)
            if t.face == "front":
                if edge:
                    col = hexc("#7af0a6")
                    glow = MINT + (230,)
                # three little triangle eyes: two upper, one lower (a triangle of triangles)
                eyes = {(1, 1), (2, 1), (4, 1), (5, 1), (3, 4)}
                if (t.i, t.j) in eyes:
                    col = hexc("#e9fff0")
                    glow = (230, 255, 240, 255)
                elif (t.i, t.j) in ((1, 2), (2, 2), (4, 2), (5, 2)):
                    col = hexc("#062b16")
                elif t.j == 2 and t.i == 3:
                    glow = (90, 220, 140, 120)                  # vein between the eyes
            return col[:3] + (255,), glow
        if t.face == "top":
            return pick(JADE, 0.5, t.tx, t.ty, 0.2)[:3] + (255,), (110, 240, 160, 90)
        return (0, 0, 0, 0), None
    v = 0.25 + 0.3 * d + _bevel(t)
    # faint triangular scale pattern
    u = x * 0.8 + z * 0.8
    tri = ((math.floor(u) + math.floor(y * 0.9)) & 1) ^ (1 if (u % 1.0) > (y * 0.9 % 1.0) else 0)
    v += 0.06 * tri + (fbm(x * 0.5, y * 0.5, z * 0.5, seed=731) - 0.5) * 0.1
    col = pick(HIDE, v, t.tx, t.ty, 0.25)
    if n == "spines":
        if t.face in ("left", "right", "front", "back", "top"):
            # alternating spikes along the ridge
            if t.face in ("left", "right") and t.j == 0 and t.i % 2 == 1:
                return (0, 0, 0, 0), None
            col = pick(BONE, 0.2 + 0.3 * d + (0.2 if t.j == 0 else 0.0), t.tx, t.ty, 0.2)
            if t.j == 0:
                glow = (100, 230, 150, 70)
    if n.endswith("claw"):
        col = pick(BONE, 0.15 + 0.3 * d, t.tx, t.ty, 0.2)
        if t.face == "front" and t.i == 1:
            col = pick(HIDE, 0.1, t.tx, t.ty, 0)                 # three toes
    if n == "jaw":
        if t.face in ("front", "left", "right") and t.j == 0 and t.i % 2 == 0:
            col = BONE[3]                                        # teeth
        if t.face == "top":
            col = hexc("#1b0b10")
    if n == "skull" and t.face in ("left", "right") and t.j == 4 and t.i % 2 == 0:
        col = BONE[3]
    if n == "tail_tip":
        if t.face in ("top", "bottom"):
            # point-back triangle on the flat tail tip
            jj = t.j if t.face == "top" else t.fh - 1 - t.j
            if not _point_down(t.i, t.fh - 1 - jj, t.fw, t.fh):
                return (0, 0, 0, 0), None
            col = pick(JADE, 0.4 + 0.3 * d, t.tx, t.ty, 0.2)
            glow = (110, 240, 160, 140)
        else:
            return (0, 0, 0, 0), None
    return col[:3] + (255,), glow


def generate_trian_hunter():
    r = rig.parse("TrianHunterModel")
    body, mask = _new(r), _new(r)
    for t, wp, wn in r.texels():
        col, g = _hunter_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), col)
        if g:
            mask.putpixel((t.tx, t.ty), g)
    b = T + "trian_hunter/trian_hunter"
    return {b + ".png": body, b + "_mask.png": mask}


# =============================================================================== trigon

EMERALD = ramp("#04301a", "#085028", "#0f7438", "#1a9a4c", "#2fc066", "#62e08e", "#a8f7c4", "#e6fff0")


def _point_up(i, j, w, h):
    half = (w / 2.0) * (j + 0.6) / h + 0.15
    return abs(i + 0.5 - w / 2.0) <= half


def _tri_face(i, j, w, h, inner=True):
    """(alpha, value) of a point-up triangle face with rim and an engraved inner triangle."""
    if not _point_up(i, j, w, h):
        return 0, 0.0
    rim = (not _point_up(i - 1, j, w, h)) or (not _point_up(i + 1, j, w, h)) or j == h - 1
    if rim:
        return 255, 0.8
    # engraved inner triangle (2 px inset)
    if inner and w >= 10:
        inside = _point_up(i, j - 3, w, h - 1) if j >= 3 else False
        inside2 = _point_up(i - 2, j - 4, w - 4, h - 5) if j >= 4 and 2 <= i < w - 2 else False
        if inside and not inside2 and j < h - 2:
            return 255, 0.72
    return 255, 0.3 + 0.25 * (j / h)


def _trigon_px(t):
    n = t.cube.name
    if n == "tri":
        if t.face in ("front", "back"):
            a, v = _tri_face(t.i, t.j, t.fw, t.fh)
            if not a:
                return (0, 0, 0, 0)
            return pick(EMERALD, v, t.tx, t.ty, 0.15)[:3] + (a,)
        if t.face == "bottom":
            return EMERALD[5][:3] + (255,)
        return (0, 0, 0, 0)
    if n == "eye":
        if t.face == "front":
            if (t.i, t.j) == (1, 1):
                return hexc("#03140a")
            if (t.i, t.j) == (0, 0):
                return hexc("#ffffff")
            return hexc("#dfffe9") if (t.i + t.j) % 2 == 0 else hexc("#3ad27a")
        if t.face == "back":
            return EMERALD[5]
        return EMERALD[4]
    # little orbiters
    if t.face in ("front", "back"):
        a, v = _tri_face(t.i, t.j, t.fw, t.fh, inner=False)
        if not a:
            return (0, 0, 0, 0)
        return pick(EMERALD, v - 0.05, t.tx, t.ty, 0.15)[:3] + (a,)
    if t.face == "bottom":
        return EMERALD[6]
    return (0, 0, 0, 0)


def generate_trigon():
    r = rig.parse("TrigonModel")
    body, glow = _new(r), _new(r)
    for t, wp, wn in r.texels():
        col = _trigon_px(t)
        body.putpixel((t.tx, t.ty), col)
        if col[3]:
            lum = max(col[:3]) / 255.0
            glow.putpixel((t.tx, t.ty), (int(col[0] * 0.5), int(col[1] * 0.9), int(col[2] * 0.6),
                                         int(60 + 110 * lum)))
    b = T + "trigon/trigon"
    return {b + ".png": body, b + "_glow.png": glow}


# =============================================================================== checker boar

BOAR_DARK = ramp("#07060a", "#100d14", "#1a1620", "#26202e", "#352d40")
BOAR_LIGHT = ramp("#6d6556", "#998f7a", "#bdb39b", "#d9d0b8", "#ede6d2")
SNOUT = ramp("#2a1c22", "#46303a", "#664652", "#8a6270", "#ad8492")
HOOF = ramp("#060508", "#111016", "#1e1c24")


def _boar_px(t, wp, wn):
    n = t.cube.name
    x, y, z = wp
    d = diffuse(wn)
    v = 0.3 + 0.45 * d + _bevel(t) + (fbm(x * 0.7, y * 0.7, z * 0.7, seed=741) - 0.5) * 0.12
    if n in ("torso", "skull", "rf_leg", "lf_leg", "rh_leg", "lh_leg", "ear_r", "ear_l", "tail"):
        if n.endswith("_leg") and y > -2.0:
            return pick(HOOF, v * 0.6, t.tx, t.ty, 0.2)
        # world-aligned 2 px checkerboard (x and z on the top, the vertical faces pick the visible axis)
        cx, cy, cz = math.floor((x + 0.01) / 2.0), math.floor((y + 0.01) / 2.0), math.floor((z + 0.01) / 2.0)
        if t.face in ("top", "bottom"):
            sq = (cx + cz) & 1
        elif t.face in ("front", "back"):
            sq = (cx + cy) & 1
        else:
            sq = (cz + cy) & 1
        pal = BOAR_LIGHT if sq else BOAR_DARK
        col = pick(pal, v - (0.1 if sq else 0.0), t.tx, t.ty, 0.25)
        # coarse hair: occasional darker / lighter strands
        if hash3(t.tx, t.ty, 2, 742) > 0.9:
            col = mix(col, pal[0] if sq else pal[-1], 0.35)
        if n == "skull" and t.face == "front":
            if (t.i, t.j) in ((1, 2), (6, 2)):
                return hexc("#ffb43a")                        # amber eyes
            if (t.i, t.j) in ((1, 1), (6, 1), (2, 2), (5, 2)):
                return hexc("#0a0708")
        if n.startswith("ear") and t.face == "front":
            col = pick(SNOUT, 0.35, t.tx, t.ty, 0.2)
        return col
    if n == "bristles":
        tip = t.j == 0 and t.is_side
        if tip and hash3(t.i, t.face == "left", 0, 743) < 0.35:
            return (0, 0, 0, 0)
        return pick(BOAR_DARK if (t.i // 2) % 2 else BOAR_LIGHT, v - 0.05, t.tx, t.ty, 0.3)
    if n == "snout":
        col = pick(SNOUT, v, t.tx, t.ty, 0.2)
        if t.face == "front" and t.j == 1 and t.i in (1, 3):
            col = hexc("#120709")                             # nostrils
        return col
    if n.startswith("tusk"):
        if t.j == 0 and t.face in ("front", "back") or (t.face == "top"):
            return pick(IVORY, 0.85, t.tx, t.ty, 0)
        return pick(IVORY, 0.45 + 0.35 * d - (0.25 if t.j == 1 else 0.0), t.tx, t.ty, 0.1)   # crenel notch
    return pick(BOAR_DARK, v, t.tx, t.ty, 0.2)


def generate_checker_boar():
    r = rig.parse("CheckerBoarModel")
    body = _new(r)
    for t, wp, wn in r.texels():
        c = _boar_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), c if len(c) == 4 else c + (255,))
    return {T + "checker_boar/checker_boar.png": body}


# =============================================================================== ebony hen

FEATHER = ramp("#020203", "#060509", "#0c0a12", "#14111d", "#1e1a2b", "#2c263e", "#3f3758")
SHEEN_V = hexc("#5a3a8a")
SHEEN_G = hexc("#2a6a5a")


def _hen_px(t, wp, wn):
    n = t.cube.name
    x, y, z = wp
    d = diffuse(wn)
    v = 0.25 + 0.45 * d + _bevel(t)
    if n in ("torso", "head", "r_wing", "l_wing", "tail_feathers"):
        col = pick(FEATHER, v, t.tx, t.ty, 0.25)
        # feather scallops: a lighter edge every other row
        if t.is_side and (t.j + (t.i // 2)) % 3 == 0 and n != "head":
            col = mix(col, FEATHER[5], 0.4)
        # iridescent sheen where the light hits
        s = specular(wp, wn, 8)
        if s > 0.25:
            col = mix(col, SHEEN_V if (t.i + t.j) % 2 else SHEEN_G, 0.25 + 0.4 * s)
        if n == "head" and t.face in ("left", "right") and t.j == 1 and t.i == 1:
            return hexc("#ffb43a")                            # amber eye
        if n == "head" and t.face == "front" and t.j == 1 and t.i in (0, 3):
            return hexc("#ffb43a")
        if n in ("r_wing", "l_wing") and t.is_side and t.j == t.fh - 1 and t.i % 2:
            col = FEATHER[0]                                  # primary tips
        if n == "tail_feathers" and t.face == "top" and t.i % 2:
            return (0, 0, 0, 0)
        return col
    if n.startswith("comb"):
        if n == "comb_band":
            return pick(GOLD, 0.5 + 0.35 * d, t.tx, t.ty, 0.2)
        return pick(IVORY, 0.6 + 0.35 * d + (0.15 if t.face == "top" else 0), t.tx, t.ty, 0.1)
    if n == "beak":
        return pick(IVORY, 0.4 + 0.4 * d, t.tx, t.ty, 0.15)
    if n == "wattle":
        return pick(ramp("#3a0610", "#6a0e1e", "#9a1a2c", "#c83040"), 0.3 + 0.5 * d, t.tx, t.ty, 0.1)
    # legs and feet
    return pick(IVORY, 0.25 + 0.35 * d, t.tx, t.ty, 0.15)


def generate_ebony_hen():
    r = rig.parse("EbonyHenModel")
    body = _new(r)
    for t, wp, wn in r.texels():
        c = _hen_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), c if len(c) == 4 else c + (255,))
    return {T + "ebony_hen/ebony_hen.png": body}


# =============================================================================== chess citizen

PORCELAIN = ramp("#7a7064", "#a39886", "#c7bca6", "#e2d9c4", "#f3ecdc", "#fffaf0")
OUTFITS = {
    # robe ramp, trim ramp, sash colour
    "farmer": (ramp("#14240e", "#203818", "#2e4f22", "#3f682e", "#55833e"),
               ramp("#2e1d10", "#4a301a", "#6a4626", "#8c6036")),
    "smith": (ramp("#121216", "#1d1d24", "#2a2a34", "#3a3a46", "#4f4f5e"),
              ramp("#3a1606", "#6a2a0c", "#a04516", "#d8692a")),
    "scribe": (ramp("#0a0f24", "#111a3a", "#1a2752", "#25376e", "#33498c"),
               ramp("#5a5244", "#a99f88", "#d9d0b6", "#f4eedc")),
    "jeweller": (ramp("#1a0a24", "#2a1238", "#3e1b52", "#552670", "#6f348e"),
                 ramp("#6e4a0c", "#a5761a", "#d4a32c", "#fde68a")),
}
TRADES = ["farmer", "smith", "scribe", "jeweller"]
STRAW = ramp("#4a3610", "#76581e", "#a6822e", "#cfaa48", "#ead070", "#f8e8a6")
LEATHER = ramp("#1e110a", "#311c10", "#4a2c18", "#653e22", "#82532e")

FACE = [            # 7 x 7 front of the head (row 0 = top)
    ".......",
    ".......",
    ".k...k.",
    ".w...w.",
    "c.....c",
    "..sss..",
    ".......",
]


def _citizen_px(t, wp, wn, trade):
    n = t.cube.name
    x, y, z = wp
    d = diffuse(wn)
    robe, trim = OUTFITS[trade]
    v = 0.3 + 0.45 * d + _bevel(t)
    if n in ("head", "nose"):
        col = pick(PORCELAIN, 0.4 + 0.45 * d + _bevel(t) * 0.5, t.tx, t.ty, 0.15)
        if n == "head" and t.face == "front":
            ch = fmap(t, FACE)
            if ch == "k":
                return hexc("#1a1210")
            if ch == "w":
                return mix(col, hexc("#1a1210"), 0.35)
            if ch == "c":
                return mix(col, hexc("#ff9a8a"), 0.45)
            if ch == "s":
                return hexc("#6a3a30")
        if n == "head" and t.face == "top" and trade != "farmer":
            # hair cap / headscarf in the trim colour
            return pick(trim, 0.4 + 0.3 * d, t.tx, t.ty, 0.2)
        if n == "head" and t.is_side and t.j == 0 and trade != "farmer":
            return pick(trim, 0.3 + 0.3 * d, t.tx, t.ty, 0.2)
        return col
    if n in ("robe", "torso", "base", "r_arm", "l_arm", "collar"):
        if n in ("r_arm", "l_arm") and t.j >= t.fh - 2 and t.face != "top":
            return pick(PORCELAIN, 0.35 + 0.4 * d, t.tx, t.ty, 0.15)      # hands
        col = pick(robe, v + (fbm(x * 0.6, y * 0.6, z * 0.6, seed=751) - 0.5) * 0.12, t.tx, t.ty, 0.25)
        if n == "robe" and t.is_side and t.j == t.fh - 1:
            col = pick(trim, 0.45 + 0.3 * d, t.tx, t.ty, 0.2)
        if n == "robe" and t.is_side and t.i % 4 == 1:
            col = pick(robe, v - 0.12, t.tx, t.ty, 0.25)                    # folds
        if n == "base" and t.is_side:
            # a pawn's base ring: checker band
            col = pick(IVORY, 0.45 + 0.3 * d, t.tx, t.ty, 0.2) if (t.i + t.j) % 2 else pick(robe, 0.15, t.tx, t.ty, 0.2)
        if n == "torso" and t.is_side and t.j == 5:
            col = pick(trim, 0.4 + 0.3 * d, t.tx, t.ty, 0.2)                # belt / sash
        if n == "collar":
            col = pick(trim, 0.5 + 0.35 * d, t.tx, t.ty, 0.2)
        if n in ("r_arm", "l_arm") and t.j == t.fh - 3 and t.is_side:
            col = pick(trim, 0.4 + 0.3 * d, t.tx, t.ty, 0.2)                # cuffs
        if trade == "scribe" and n == "torso" and t.face == "front" and t.i == 2:
            col = pick(trim, 0.6, t.tx, t.ty, 0.1)                           # buttons line
        return col
    if n in ("hat_brim", "hat_top"):
        weave = 0.1 if (t.i + t.j * 2) % 3 == 0 else 0.0
        col = pick(STRAW, 0.35 + 0.4 * d + weave + _bevel(t) * 0.5, t.tx, t.ty, 0.2)
        if n == "hat_top" and t.is_side and t.j == t.fh - 1:
            col = pick(ramp("#3a0a10", "#7a1a22", "#b02a34"), 0.5 + 0.3 * d, t.tx, t.ty, 0.1)   # ribbon
        if n == "hat_brim" and t.face in ("top", "bottom"):
            i0, i1, j0, j1 = t.edge()
            if min(i0, i1, j0, j1) == 0 and hash3(t.i, t.j, 0, 752) < 0.3:
                return (0, 0, 0, 0)                                          # frayed straw edge
        return col
    if n == "apron":
        col = pick(LEATHER, 0.3 + 0.45 * d + (fbm(x, y, seed=753) - 0.5) * 0.15, t.tx, t.ty, 0.25)
        if t.face == "front" and t.j in (6, 7) and 1 <= t.i <= 5:
            col = pick(LEATHER, 0.15, t.tx, t.ty, 0.2)                       # pocket
        if t.face == "front" and (t.i in (0, t.fw - 1) or t.j == 0):
            col = pick(IRON, 0.4, t.tx, t.ty, 0.2)                           # stitched edge
        if t.face == "front" and (t.i, t.j) in ((3, 2),):
            col = hexc("#d8692a")                                            # scorch
        return col
    if n == "glasses":
        if t.face != "front":
            return pick(GOLD, 0.45, t.tx, t.ty, 0.1)
        rims = ["GGG.GGG", "GLGGGLG"]
        ch = fmap(t, rims)
        if ch == "G":
            return pick(GOLD, 0.55 + 0.3 * d, t.tx, t.ty, 0.1)
        if ch == "L":
            return (200, 230, 255, 120)
        return (0, 0, 0, 0)
    if n == "book":
        if t.face in ("left",) or (t.face in ("top", "bottom")):
            return pick(IVORY, 0.7 if t.i % 2 else 0.5, t.tx, t.ty, 0)          # page edges
        col = pick(ramp("#2a0c08", "#4a1610", "#6e2418", "#943422"), 0.35 + 0.4 * d, t.tx, t.ty, 0.2)
        if t.face in ("front", "back") and (t.i in (0, t.fw - 1) or t.j in (0, t.fh - 1)):
            col = pick(GOLD, 0.6, t.tx, t.ty, 0.1)
        if t.face == "front" and (t.i, t.j) in ((1, 2), (2, 2), (1, 1)):
            col = pick(GOLD, 0.8, t.tx, t.ty, 0.1)
        return col
    if n == "chain":
        if t.face != "front":
            return (0, 0, 0, 0)
        links = ["G.....G", "G.....G", ".G...G.", "..GgG.."]
        ch = fmap(t, links)
        if ch in "Gg":
            return pick(GOLD, (0.7 if (t.i + t.j) % 2 else 0.45) + 0.2 * d, t.tx, t.ty, 0.1)
        return (0, 0, 0, 0)
    if n == "medal":
        if t.face == "front":
            return hexc("#c02a3a") if (t.i, t.j) == (0, 0) else pick(GOLD, 0.75, t.tx, t.ty, 0.1)
        return pick(GOLD, 0.5, t.tx, t.ty, 0.1)
    return pick(robe, v, t.tx, t.ty, 0.2)


def generate_chess_citizen():
    r = rig.parse("ChessCitizenModel")
    out = {}
    for trade in TRADES:
        img = _new(r)
        for t, wp, wn in r.texels():
            c = _citizen_px(t, wp, wn, trade)
            img.putpixel((t.tx, t.ty), c if len(c) == 4 else c + (255,))
        out[T + f"chess_citizen/chess_citizen_{trade}.png"] = img
    return out


# =============================================================================== rook guard

ONYX_R = ramp("#07070b", "#0f0f16", "#191923", "#252532")
STEEL = ramp("#2a2c34", "#4a4d58", "#6d717e", "#9aa0ae", "#c8cdd8", "#eef2fa")
AZURE_EYE = (140, 215, 255)


def _marble(t, wp, wn, base=0.38, extra=0.0):
    x, y, z = wp
    d = diffuse(wn)
    v = base + 0.38 * d + _bevel(t) + 0.35 * specular(wp, wn, 26) + extra
    v += (fbm(x * 0.3, y * 0.3, z * 0.3, seed=761) - 0.5) * 0.1
    col = pick(MARBLE, v, t.tx, t.ty, 0.2)
    vein = abs(fbm(x * 0.35 + 3, y * 0.18, z * 0.35, seed=762, octaves=4) - 0.5)
    if vein < 0.025:
        col = mix(col, hexc("#7f8aa0"), 0.45)                 # faint blue-grey veins
    return col


def _guard_px(t, wp, wn):
    n = t.cube.name
    d = diffuse(wn)
    eye = None
    i0, i1, j0, j1 = t.edge()
    if n in ("pole",):
        if wp[1] > -16.0 and wp[1] < -10.0:
            return pick(GOLD, 0.45 + 0.35 * d + (0.15 if t.j % 2 else 0), t.tx, t.ty, 0.15), None   # grip wrap
        return pick(OAK, 0.3 + 0.35 * d + (fbm(0, wp[1] * 0.4, seed=763) - 0.5) * 0.2, t.tx, t.ty, 0.2), None
    if n == "axe_blade":
        v = 0.45 + 0.4 * d + (0.25 if t.face in ("front",) or i0 == 0 else 0.0)
        if t.face in ("left", "right"):
            # crescent: the blade edge (front columns) is bright, a fuller near the pole, holes cut to shape
            if (t.i, t.j) in ((4, 0), (4, 6)):
                return (0, 0, 0, 0), None
            if t.i == 0 or t.i == t.fw - 1 and t.face == "left":
                v += 0.25
            if t.j == 3 and 1 <= t.i <= 2:
                return pick(GOLD, 0.6, t.tx, t.ty, 0.1), None
        return pick(STEEL, v, t.tx, t.ty, 0.15), None
    if n in ("spike", "hook"):
        return pick(STEEL, 0.5 + 0.4 * d + (0.2 if t.j == 0 else 0), t.tx, t.ty, 0.15), None
    if n == "pommel":
        return pick(GOLD, 0.45 + 0.4 * d, t.tx, t.ty, 0.15), None
    if n == "flare" and t.face == "front":
        # visor slit across the battlement collar, two azure eyes
        if t.j == 2 and 3 <= t.i <= 11:
            if t.i in (5, 9):
                return hexc("#dff4ff"), AZURE_EYE + (255,)
            if t.i in (4, 6, 8, 10):
                return hexc("#06070c"), (80, 160, 230, 100)
            return hexc("#06070c"), None
        if t.j == 1 and 3 <= t.i <= 11:
            return pick(GOLD, 0.45 + 0.3 * d, t.tx, t.ty, 0.15), None
    col = _marble(t, wp, wn)
    # gold trim on the rims of plates
    trim_bottom = ("fauld", "flare", "r_pauldron", "l_pauldron", "r_gauntlet", "l_gauntlet", "r_sabaton", "l_sabaton")
    if t.is_side and n in trim_bottom and j1 == 0:
        col = pick(GOLD, 0.42 + 0.38 * d, t.tx, t.ty, 0.15)
    if t.is_side and n in ("flare", "r_pauldron", "l_pauldron") and j0 == 0:
        col = pick(GOLD, 0.5 + 0.35 * d, t.tx, t.ty, 0.15)
    if n.startswith("merlon"):
        if t.face == "top":
            col = _marble(t, wp, wn, 0.5)
        elif t.is_side and j0 == 0:
            col = pick(GOLD, 0.5 + 0.3 * d, t.tx, t.ty, 0.15)
    if n == "crown_floor" and t.face == "top":
        col = pick(ONYX_R, 0.4, t.tx, t.ty, 0.2)
    if n == "tower":
        if t.face == "front":
            # checkered tabard (onyx/ivory, 2 px squares) down the middle, gold-edged, a gold crown badge
            if 3 <= t.i <= 8:
                if t.i in (3, 8):
                    col = pick(GOLD, 0.4 + 0.3 * d, t.tx, t.ty, 0.15)
                else:
                    sq = ((t.i - 4) // 2 + t.j // 2) & 1
                    col = _marble(t, wp, wn, 0.42) if sq else pick(ONYX_R, 0.45 + 0.3 * d, t.tx, t.ty, 0.2)
            crown = {(4, 3), (5, 2), (6, 2), (7, 3), (4, 4), (5, 4), (6, 4), (7, 4), (5, 3), (6, 3)}
            if (t.i, t.j) in crown:
                col = pick(GOLD, 0.65 + 0.3 * d, t.tx, t.ty, 0.1)
                if (t.i, t.j) == (5, 3):
                    col = hexc("#3a66c8")
                    eye = (90, 150, 255, 120)
        elif t.is_side and t.j % 5 == 4:
            col = _marble(t, wp, wn, 0.26)                        # masonry courses
        elif t.is_side and (t.i + (t.j // 5) * 3) % 6 == 0:
            col = _marble(t, wp, wn, 0.3)
        if t.face == "back" and 4 <= t.i <= 7 and 6 <= t.j <= 10:
            col = pick(ONYX_R, 0.2, t.tx, t.ty, 0.2)              # arrow-slit
    if n in ("r_arm", "l_arm", "r_leg", "l_leg") and t.is_side:
        if t.j % 4 == 3:
            col = _marble(t, wp, wn, 0.24)
        if (t.i == 0 or t.i == t.fw - 1) and t.face in ("front", "back"):
            col = mix(col, GOLD[2], 0.25)
    if n.endswith("gauntlet") and t.is_side and t.j == 1 and t.i % 2 == 0:
        col = pick(GOLD, 0.6, t.tx, t.ty, 0.1)
    return col, eye


def generate_rook_guard():
    r = rig.parse("RookGuardModel")
    body, eyes = _new(r), _new(r)
    for t, wp, wn in r.texels():
        col, e = _guard_px(t, wp, wn)
        body.putpixel((t.tx, t.ty), col if len(col) == 4 else col + (255,))
        if e:
            eyes.putpixel((t.tx, t.ty), e)
    b = T + "rook_guard/rook_guard"
    return {b + ".png": body, b + "_eyes.png": eyes}


def generate():
    out = {}
    for fn in (generate_black_sentinel, generate_checker_wraith, generate_trian_hunter, generate_trigon,
               generate_checker_boar, generate_ebony_hen, generate_chess_citizen, generate_rook_guard):
        out.update(fn())
    return out
