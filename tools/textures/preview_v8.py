#!/usr/bin/env python3
"""Review renders of the v8 assets (ARCHITECTURE.md §50-§57) to tools/textures/previews/:

    v8_white_armor.png     the six white pieces in every armour material (leather dyed, chainmail, copper, iron,
                           gold, diamond, netherite, turtle helmet, rookite, knight), a mixed set, dual wield (sword
                           in the main hand + pickaxe in the off hand) and the garrison pennant
    v8_white_actions.png   the four v8 work poses (EAT, BUILD, CRAFT, THROW) at key phases, for every kind, with
                           both held items following the "hands" exactly like WhitePieceRenderer.armPitch
    v8_mine_flag.png       the mine flag block in its 4 facings, a scene with a white miner beside it, the
                           textures / pennant ripple frames, the item sprite and the claimed Black Crown frames
    v8_base_gui.png        base_command.png at 2x: as drawn, the layout rectangles, and a mock-up with sample text

    python3 tools/textures/preview_v8.py [armor|actions|flag|gui]
Reads the PNGs written by generate_all.py (run that first). Poses mirror the Java setupAnim deltas; everything is
rasterised in one z-buffer (piece + armour plates + held items + block model), so plates and items occlude properly.
"""
import io
import json
import math
import os
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

from texlib import rig, v8_armor  # noqa: E402
from texlib.boxuv import Cube  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

OUT = os.path.join(REPO, "tools", "textures", "previews")
ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor")
TEX = os.path.join(ASSETS, "textures")
JAR = os.path.expanduser("~/.gradle/caches/fabric-loom/1.21.11/minecraft-client.jar")
BG = (24, 22, 30, 255)
CELL_BG = (30, 28, 38, 255)
KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]
MODEL = {k: k.capitalize() + "Model" for k in KINDS}
SCALE = {"pawn": 7, "knight": 6, "bishop": 5, "rook": 5, "queen": 4, "king": 4}
# WhitePieceRenderer.create: hand anchor (upper space px), item scale, garrison staff foot (upper space px)
HAND = {"pawn": (-5.0, -1.0, -1.0, 0.7), "knight": (-4.5, -4.0, -2.0, 0.8), "bishop": (-6.0, -1.0, -1.5, 0.9),
        "rook": (-6.5, 9.0, -1.5, 1.0), "queen": (-5.0, 3.0, -1.5, 0.95), "king": (-5.5, 4.0, -1.5, 1.0)}
FLAG = {"pawn": (1.5, 3.0, 3.6), "knight": (2.2, -1.0, 4.0), "bishop": (2.0, 0.0, 3.6), "rook": (2.5, 4.0, 5.6),
        "queen": (2.0, 1.0, 4.6), "king": (2.5, 1.0, 5.1)}
ATTACH = {"pawn": ("head", "body", "body", "body"), "rook": ("head", "body", "body", "body")}
SLOTS = ["helmet", "chestplate", "leggings", "boots"]
_FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def font(size):
    try:
        return ImageFont.truetype(_FONT, size)
    except OSError:
        return ImageFont.load_default()


def load(rel):
    p = os.path.join(TEX, rel)
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None


def vanilla(rel):
    try:
        with zipfile.ZipFile(JAR) as z:
            return Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + rel))).convert("RGBA")
    except (OSError, KeyError):
        return Image.new("RGBA", (16, 16), (255, 0, 255, 255))


# ============================================================================================ scene rasteriser

class Mat:
    """A texture (+ tint / emissive overlays) for a group of polygons."""

    def __init__(self, img, tint=(1.0, 1.0, 1.0), emissive=(), shade=True):
        self.arr = np.asarray(img.convert("RGBA"), dtype=np.float32)
        self.h, self.w = self.arr.shape[:2]
        self.tint = np.array(tint, dtype=np.float32)
        self.emissive = [np.asarray(e.convert("RGBA"), dtype=np.float32) for e in emissive if e is not None]
        self.shade = shade


def _rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]])


def _ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]])


def _t(x, y, z):
    m = np.eye(4)
    m[:3, 3] = (x, y, z)
    return m


def cube_polys(cubes, mtx, mat):
    """Box-UV polygons of cubes under a 4x4 matrix (same corner/UV mapping as texlib.rig)."""
    part = rig.Part("p", None, (0.0, 0.0, 0.0), (0.0, 0.0, 0.0), cubes)
    r = rig.Rig("tmp", mat.w, mat.h, {"p": part}, {c.name: c for c in cubes}, {})
    return [([(mtx @ np.array([*p[:3], 1.0]))[:3] for p in pts], uvs, mat) for pts, uvs, _ in r.polygons()]


def quad(corners, uvs, mat):
    return [([np.array(c, dtype=float) for c in corners], uvs, mat)]


def render(polys, yaw=30.0, pitch=14.0, scale=6, bg=CELL_BG, size=None, center=None, night=1.0, margin=2):
    ry, rp = math.radians(yaw), math.radians(pitch)
    cam = (np.array([[1, 0, 0], [0, math.cos(rp), -math.sin(rp)], [0, math.sin(rp), math.cos(rp)]])
           @ np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]]))
    tp = [([cam @ p for p in pts], uvs, mat) for pts, uvs, mat in polys]
    allp = np.array([p for q, _, _ in tp for p in q])
    mn, mx = allp.min(axis=0), allp.max(axis=0)
    if center is None:
        center = (mn + mx) / 2.0
    if size is None:
        ext = mx - mn
        size = (int(ext[0] * scale) + 2 * margin * scale, int(ext[1] * scale) + 2 * margin * scale)
    W, H = size
    ox, oy = W / 2.0 - center[0] * scale, H / 2.0 - center[1] * scale
    zbuf = np.full((H, W), np.inf)
    ubuf = np.zeros((H, W))
    vbuf = np.zeros((H, W))
    shade = np.zeros((H, W))
    mbuf = np.full((H, W), -1, dtype=int)
    mats = []
    mat_id = {}
    light = np.array([-0.45, -0.75, -0.5])
    light /= np.linalg.norm(light)
    for q, uvs, mat in tp:
        if id(mat) not in mat_id:
            mat_id[id(mat)] = len(mats)
            mats.append(mat)
        mi = mat_id[id(mat)]
        base = mat.arr
        s = [(p[0] * scale + ox, p[1] * scale + oy, p[2]) for p in q]
        n = np.cross(np.array(q[3]) - np.array(q[0]), np.array(q[1]) - np.array(q[0]))
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            continue
        lam = 0.55 + 0.45 * abs(float(np.dot(n / ln, light))) if mat.shade else 1.0
        for tri in ((0, 1, 2), (0, 2, 3)):
            (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = (s[k] for k in tri)
            (u0, v0), (u1, v1), (u2, v2) = (uvs[k] for k in tri)
            den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(den) < 1e-9:
                continue
            bx0, bx1 = max(int(math.floor(min(x0, x1, x2))), 0), min(int(math.ceil(max(x0, x1, x2))), W - 1)
            by0, by1 = max(int(math.floor(min(y0, y1, y2))), 0), min(int(math.ceil(max(y0, y1, y2))), H - 1)
            if bx0 > bx1 or by0 > by1:
                continue
            ys, xs = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
            px, py = xs + 0.5, ys + 0.5
            a = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / den
            b = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / den
            c = 1.0 - a - b
            inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
            if not inside.any():
                continue
            z = a * z0 + b * z1 + c * z2
            u = a * u0 + b * u1 + c * u2
            v = a * v0 + b * v1 + c * v2
            ui = np.clip(np.floor(u).astype(int), 0, mat.w - 1)
            vi = np.clip(np.floor(v).astype(int), 0, mat.h - 1)
            alpha = base[vi, ui, 3]
            sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
            ok = inside & (alpha > 8) & (z < sub_z - 1e-6)
            sub_z[ok] = z[ok]
            ubuf[by0:by1 + 1, bx0:bx1 + 1][ok] = u[ok]
            vbuf[by0:by1 + 1, bx0:bx1 + 1][ok] = v[ok]
            shade[by0:by1 + 1, bx0:bx1 + 1][ok] = lam
            mbuf[by0:by1 + 1, bx0:bx1 + 1][ok] = mi
    out = np.zeros((H, W, 4), dtype=np.float32)
    out[...] = np.array(bg, dtype=np.float32)
    for mi, mat in enumerate(mats):
        sel = mbuf == mi
        if not sel.any():
            continue
        ui = np.clip(np.floor(ubuf[sel]).astype(int), 0, mat.w - 1)
        vi = np.clip(np.floor(vbuf[sel]).astype(int), 0, mat.h - 1)
        col = mat.arr[vi, ui, :3] * mat.tint[None, :] * (shade[sel] * night)[:, None]
        for em in mat.emissive:
            t = em[vi, ui]
            col = np.minimum(255, col + t[:, :3] * (t[:, 3:4] / 255.0))
        out[sel, :3] = col
        out[sel, 3] = 255
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


# ============================================================================================ poses (Java ports)

def smooth(x):
    c = min(1.0, max(0.0, x))
    return c * c * (3 - 2 * c)


def hammer(p):
    if p < 0.55:
        return -smooth(p / 0.55)
    if p < 0.62:
        return -1.0 + 2.0 * ((p - 0.55) / 0.07)
    return 1.0 - smooth((p - 0.62) / 0.38)


def fling(p):
    if p < 0.5:
        return -smooth(p / 0.5)
    if p < 0.62:
        return -1.0 + 2.0 * ((p - 0.5) / 0.12)
    return 1.0 - smooth((p - 0.62) / 0.38)


class Pose:
    def __init__(self):
        self.d = {"body": {}, "upper": {}, "head": {}, "jaw": {}}

    def add(self, part, key, val):
        p = self.d.setdefault(part, {})
        if key in ("sx", "sy", "sz"):
            p[key] = p.get(key, 1.0) * val
        else:
            p[key] = p.get(key, 0.0) + val

    def squash(self, ys):
        self.add("body", "sy", ys)
        side = 1.0 / math.sqrt(max(ys, 0.2))
        self.add("body", "sx", side)
        self.add("body", "sz", side)


def action_pose(action, t, side=1.0, kind="pawn"):
    """ChessPieceModel.eat/build/craft/throwPose (+ the knight's jaw)."""
    P = Pose()
    if action == "EAT":
        i = smooth(t / 5)
        chew = math.sin(t * 1.3)
        P.add("body", "y", -abs(math.sin(t * 0.32)) * 1.4 * i)
        P.squash(1 + math.sin(t * 0.64) * 0.035 * i)
        P.add("upper", "xr", 0.18 * i)
        P.add("head", "xr", (0.32 + 0.06 * chew) * i)
        P.add("head", "sy", 1 - 0.07 * max(0, chew) * i)
        P.add("head", "sx", 1 + 0.04 * max(0, chew) * i)
        P.add("head", "sz", 1 + 0.04 * max(0, chew) * i)
        happy = smooth((t - 22) / 6)
        P.add("body", "zr", math.sin(t * 0.9) * 0.09 * happy)
        P.add("head", "zr", math.sin(t * 0.9 + 1) * 0.12 * happy)
        if kind == "knight":
            P.add("jaw", "xr", max(0.0, math.sin(t * 1.3)) * 0.45)
    elif action == "BUILD":
        i = smooth(t / 5)
        h = hammer((t / 10.0) % 1.0)
        imp = max(0.0, h)
        P.add("body", "xr", (0.2 + 0.12 * h) * i)
        P.add("upper", "xr", (0.12 + 0.22 * h) * i)
        P.add("head", "xr", (0.22 - 0.1 * h) * i)
        P.add("body", "zr", 0.05 * side * i)
        P.squash(1 - 0.06 * imp * imp * i)
        P.add("body", "y", imp * imp * 0.5 * i)
    elif action == "CRAFT":
        i = smooth(t / 6)
        sh = math.sin(t * 0.55)
        P.add("body", "zr", sh * 0.1 * i)
        P.add("body", "yr", math.sin(t * 0.27 + 3) * 0.22 * i)
        P.add("body", "y", -abs(math.sin(t * 1.1)) * 0.9 * i)
        P.add("body", "xr", 0.12 * i)
        P.add("upper", "zr", -sh * 0.06 * i)
        P.add("head", "xr", (0.35 + math.sin(t * 0.8) * 0.06) * i)
        P.add("head", "yr", math.sin(t * 0.25) * 0.3 * i)
    elif action == "THROW":
        i = smooth(t / 3)
        f = fling((t / 10.0) % 1.0)
        P.add("body", "xr", 0.28 * f * i)
        P.add("upper", "xr", 0.2 * f * i)
        P.add("upper", "yr", -0.25 * f * side * i)
        P.add("head", "xr", -0.12 * f * i)
        P.squash(1 + 0.06 * max(0, -f) * i - 0.05 * max(0, f) * i)
        if kind == "knight":
            P.add("jaw", "xr", max(0.0, f) * 0.35)
    return P.d


def arm_pitch(action, t, main):
    """WhitePieceRenderer.armPitch (idle sway left out)."""
    arm = -0.25
    i = smooth(t / 4)
    if action == "BUILD":
        w = -1.25 + 0.65 * hammer((t / 10.0) % 1.0) if main else -0.75
    elif action == "CRAFT":
        w = -0.8 + math.sin(t * 0.9 + (0 if main else math.pi)) * 0.35
    elif action == "THROW":
        w = -0.35 - 1.25 * fling((t / 10.0) % 1.0) if main else -0.1
    elif action == "EAT":
        w = 0.05
    else:
        return arm
    return arm + (w - arm) * i


# ============================================================================================ piece assembly

_RIGS = {}
_GEO = None
_ITEM_CACHE = {}


def piece_rig(kind):
    if kind not in _RIGS:
        _RIGS[kind] = rig.parse(MODEL[kind])
    return _RIGS[kind]


def armor_geo():
    global _GEO
    if _GEO is None:
        _GEO = v8_armor.load_armor()
    return _GEO


def item_mat(rel):
    if rel not in _ITEM_CACHE:
        img = vanilla(rel) if not rel.startswith("mod:") else load(rel[4:])
        _ITEM_CACHE[rel] = Mat(img)
    return _ITEM_CACHE[rel]


def held_item_polys(kind, mats, main, item_rel, pitch):
    """A held item as a flat sprite quad: grip in the 'hand', blade up/forward, swung about the virtual shoulder."""
    hx, hy, hz, s = HAND[kind]
    side = 1.0 if main else -1.0
    shoulder = mats["upper"] @ _t(side * hx, hy - 10.0 * s, hz)
    m = shoulder @ _rx(pitch) @ _t(0.0, 10.0 * s, -1.0 * s)
    k = 0.85 * s
    mat = item_mat(item_rel)

    def pt(u, v):
        return (m @ np.array([side * 0.2, (v - 12.5) * k, -(u - 3.5) * k, 1.0]))[:3]

    corners = [pt(0, 0), pt(16, 0), pt(16, 16), pt(0, 16)]
    return quad(corners, [(0, 0), (16, 0), (16, 16), (0, 16)], mat)


def piece_polys(kind, pose=None, armor=None, main=None, off=None, garrison=False, action=None, t=0.0, tamed=True,
                tints=None):
    """armor: {slot: material}; main/off: vanilla item texture paths; action/t: v8 work pose."""
    r = piece_rig(kind)
    pose = pose or {}
    if action:
        ap = action_pose(action, t, kind=kind)
        for part, d in ap.items():
            if part in r.parts:
                pose.setdefault(part, {}).update({k: pose.get(part, {}).get(k, 0.0) + v if k not in ("sx", "sy", "sz")
                                                  else pose.get(part, {}).get(k, 1.0) * v for k, v in d.items()})
    mats = r.world_matrices(pose)
    tex = load(f"entity/white_piece/white_{kind}{'_tamed' if tamed else ''}.png")
    eyes = load(f"entity/white_piece/white_{kind}_eyes.png")
    body = Mat(tex, emissive=[eyes])
    polys = [(pts, uvs, body) for pts, uvs, _ in r.polygons(pose)]
    attach = ATTACH.get(kind, ("head", "upper", "body", "body"))
    for i, slot in enumerate(SLOTS):
        mat_name = (armor or {}).get(slot)
        if not mat_name:
            continue
        tint = (tints or {}).get(slot, (1.0, 1.0, 1.0))
        m = Mat(load(f"entity/white_piece/armor/{kind}_{mat_name}.png"), tint=tint)
        polys += cube_polys(armor_geo()[kind][slot], mats[attach[i]], m)
    if main:
        polys += held_item_polys(kind, mats, True, main, arm_pitch(action, t, True))
    if off:
        polys += held_item_polys(kind, mats, False, off, arm_pitch(action, t, False))
    if garrison:
        fr = rig.parse("GarrisonFlagModel")
        fm = Mat(load("entity/white_piece/garrison_flag.png"))
        fx, fy, fz = FLAG[kind]
        pole_m = mats["upper"] @ _t(fx, fy, fz) @ _rx(0.12)
        flag_m = pole_m @ _t(0.5, -14.0, 0.0) @ _ry(-0.65)
        polys += cube_polys(fr.parts["pole"].cubes, pole_m, fm)
        polys += cube_polys(fr.parts["flag"].cubes, flag_m, fm)
    return polys


# ============================================================================================ sheet helpers

def label(img, text, sub=None, color=(235, 230, 215, 255)):
    d = ImageDraw.Draw(img)
    d.text((5, 3), text, fill=color, font=font(11))
    if sub:
        d.text((5, 16), sub, fill=(165, 160, 182, 255), font=font(9))
    return img


def title_bar(text, width, sub=""):
    bar = Image.new("RGBA", (width, 44 if sub else 28), (34, 29, 44, 255))
    d = ImageDraw.Draw(bar)
    d.text((10, 5), text, fill=(250, 222, 140, 255), font=font(15))
    if sub:
        d.text((10, 26), sub, fill=(175, 170, 190, 255), font=font(10))
    return bar


def stack(rows, bg=(12, 11, 16, 255)):
    w = max(r.width for r in rows)
    out = Image.new("RGBA", (w, sum(r.height for r in rows)), bg)
    y = 0
    for r in rows:
        out.alpha_composite(r, (0, y))
        y += r.height
    return out


def grid(cells, cols, pad=6, bg=(12, 11, 16, 255)):
    cw = max(c.width for c in cells)
    ch = max(c.height for c in cells)
    rows = (len(cells) + cols - 1) // cols
    out = Image.new("RGBA", (cols * (cw + pad) + pad, rows * (ch + pad) + pad), bg)
    for k, c in enumerate(cells):
        cell = Image.new("RGBA", (cw, ch), CELL_BG)
        cell.alpha_composite(c, ((cw - c.width) // 2, ch - c.height))
        out.alpha_composite(cell, (pad + (k % cols) * (cw + pad), pad + (k // cols) * (ch + pad)))
    return out


# ============================================================================================ sheets

ARMOR_SETS = [
    ("bare + dual wield", None, {}),
    ("leather (dyed)", "leather", {"helmet": (0.75, 0.24, 0.2), "chestplate": (0.75, 0.24, 0.2),
                                    "leggings": (0.25, 0.35, 0.7), "boots": (0.63, 0.4, 0.25)}),
    ("chainmail", "chainmail", {}),
    ("copper", "copper", {}),
    ("iron", "iron", {}),
    ("gold", "gold", {}),
    ("diamond", "diamond", {}),
    ("netherite", "netherite", {}),
    ("rookite", "rookite", {}),
    ("knight set", "knight", {}),
    ("mixed + turtle", "mixed", {}),
    ("garrison", "iron", {}),
]


def armor_sheet():
    rows = []
    for kind in KINDS:
        s = SCALE[kind] + 1
        size = (int(26 * s), int(40 * s) if kind in ("queen", "king", "rook", "bishop") else int(34 * s))
        cells = []
        for name, mat, tints in ARMOR_SETS:
            if mat is None:
                armor = None
            elif mat == "mixed":
                armor = {"helmet": "turtle", "chestplate": "diamond", "leggings": "gold", "boots": "netherite"}
            else:
                armor = {sl: mat for sl in SLOTS}
            main = "item/diamond_sword.png" if name != "garrison" else "item/iron_sword.png"
            off = "item/iron_pickaxe.png" if name in ("bare + dual wield", "iron", "netherite", "mixed + turtle") else None
            polys = piece_polys(kind, armor=armor, main=main, off=off, garrison=(name == "garrison"), tints=tints)
            img = render(polys, yaw=32 if name != "garrison" else 150, scale=s, margin=3)
            cells.append(label(img, name))
        row = grid(cells, len(cells))
        rows.append(stack([title_bar(f"white_{kind}", row.width), row]))
    out = stack([title_bar("TheChessPeaDoor v8 - the White Army dresses up", max(r.width for r in rows),
                           "armour per vanilla slot drawn as plates fitted to each piece (helmet / chestplate / "
                           "leggings / boots); leather takes its dye colour; sword in the main hand (right), pickaxe in "
                           "the off hand (left); GARRISON = white pennant on the back (seen from behind)")] + rows)
    path = os.path.join(OUT, "v8_white_armor.png")
    out.save(path)
    print(path)


ACTIONS = [("EAT", 6.0, "munch"), ("EAT", 25.0, "happy wiggle"),
           ("BUILD", 4.0, "hammer raised"), ("BUILD", 6.4, "strike!"),
           ("CRAFT", 10.0, "shuffle left"), ("CRAFT", 16.0, "shuffle right"),
           ("THROW", 4.6, "wound back"), ("THROW", 6.5, "fling")]


def actions_sheet():
    rows = []
    for kind in KINDS:
        s = SCALE[kind] + 1
        size = (int(30 * s), int(42 * s) if kind in ("queen", "king", "rook", "bishop") else int(36 * s))
        cells = []
        for action, t, what in ACTIONS:
            armor = {"helmet": "iron", "chestplate": "iron", "leggings": "iron", "boots": "iron"} \
                if kind in ("rook", "king") else ({"chestplate": "gold", "boots": "leather"} if kind == "queen" else None)
            main = "item/iron_pickaxe.png" if action == "BUILD" else (
                "item/bread.png" if action == "THROW" else "item/stone_sword.png")
            off = "item/apple.png" if action == "EAT" else ("item/iron_pickaxe.png" if action == "CRAFT" else None)
            if action == "EAT":
                main = None
            polys = piece_polys(kind, armor=armor, main=main, off=off, action=action, t=t,
                                tints={"boots": (0.63, 0.4, 0.25)})
            img = render(polys, yaw=58, scale=s, margin=3)
            cells.append(label(img, f"{action}", what))
        row = grid(cells, len(cells))
        rows.append(stack([title_bar(f"white_{kind}", row.width), row]))
    out = stack([title_bar("TheChessPeaDoor v8 - work poses of the White Army", max(r.width for r in rows),
                           "EAT: bob + head dip + chewing (knight munches with its jaw), BUILD: hammering lean "
                           "(10-tick cycle), CRAFT: busy shuffle, THROW: lean back + fling (10-tick cycle); "
                           "held items follow the invisible hands")] + rows)
    path = os.path.join(OUT, "v8_white_actions.png")
    out.save(path)
    print(path)


# ------------------------------------------------------------------------------------------- mine flag

def block_model_polys(model_rel, textures, rot_y=0, offset=(0.0, 0.0, 0.0), frame=0):
    """Block model elements -> polygons in entity model space (x flipped, y down: ground at y = 24)."""
    data = json.load(open(os.path.join(ASSETS, "models", model_rel + ".json"), encoding="utf-8"))
    tex = {k: v.split(":")[-1] for k, v in data["textures"].items()}
    polys = []
    mats = {}
    for el in data["elements"]:
        f, t = el["from"], el["to"]
        for face, spec in el["faces"].items():
            key = spec["texture"].lstrip("#")
            if key not in mats:
                img = load(tex[key] + ".png")
                if img.height > img.width:                                  # animated strip: one frame
                    img = img.crop((0, frame * img.width, img.width, (frame + 1) * img.width))
                mats[key] = Mat(img, shade=el.get("shade", True))
            u0, v0, u1, v1 = spec["uv"]
            x0, y0, z0 = f
            x1, y1, z1 = t
            # corners as seen from outside: top-left, top-right, bottom-right, bottom-left
            c = {
                "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            }[face]
            uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            a = math.radians(rot_y)
            pts = []
            for (x, y, z) in c:
                # blockstate y rotation (clockwise seen from above) around the block centre
                dx, dz = x - 8, z - 8
                rx, rz = dx * math.cos(a) - dz * math.sin(a), dx * math.sin(a) + dz * math.cos(a)
                pts.append(np.array([-rx + offset[0], 24.0 - y + offset[1], rz + offset[2]]))
            polys.append((pts, uvs, mats[key]))
    return polys


def ground_polys(n=3, tex="block/grass_block_top.png", tint=(0.55, 0.75, 0.4)):
    m = Mat(vanilla(tex), tint=tint)
    polys = []
    for i in range(-n // 2 + 1, n // 2 + 1):
        for j in range(-n // 2 + 1, n // 2 + 1):
            x0, z0 = i * 16 - 8, j * 16 - 8
            polys += quad([(x0, 24, z0), (x0 + 16, 24, z0), (x0 + 16, 24, z0 + 16), (x0, 24, z0 + 16)],
                          [(0, 0), (16, 0), (16, 16), (0, 16)], m)
    return polys


def flag_sheet():
    cells = []
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        img = render(block_model_polys("block/mine_flag", None, rot), yaw=35, pitch=22, scale=9, margin=2)
        cells.append(label(img, f"facing={facing}", "pennant points where they dig"))
    close = render(block_model_polys("block/mine_flag", None, 0), yaw=95, pitch=8, scale=14, margin=1)
    cells.append(label(close, "close-up", "crossed picks on a chess square"))
    base_row = grid(cells, len(cells))

    # scene: a white pawn with a pickaxe next to the flag, on grass
    scene = ground_polys(3) + block_model_polys("block/mine_flag", None, 90, offset=(0, 0, 0))
    pawn = piece_polys("pawn", armor={"helmet": "iron", "boots": "leather"}, main="item/iron_pickaxe.png",
                       tints={"boots": (0.63, 0.4, 0.25)})
    move = _t(-16.0, 0.0, 6.0) @ _ry(-0.9)
    scene += [([(move @ np.array([*p, 1.0]))[:3] for p in pts], uvs, m) for pts, uvs, m in pawn]
    knight = piece_polys("knight", armor={"chestplate": "diamond", "leggings": "diamond"},
                         main="item/diamond_pickaxe.png", off="item/iron_sword.png")
    move = _t(12.0, 0.0, 14.0) @ _ry(0.5)
    scene += [([(move @ np.array([*p, 1.0]))[:3] for p in pts], uvs, m) for pts, uvs, m in knight]
    sc = render(scene, yaw=25, pitch=24, scale=6, margin=1)
    scene_cell = label(sc, "in the field", "miners gather at the flag (facing east)")

    # textures + pennant frames + item + crown frames
    pole = load("block/mine_flag_pole.png").resize((128, 128), Image.NEAREST)
    pennant = load("block/mine_flag_pennant.png")
    frames = [pennant.crop((0, 16 * f, 16, 16 * f + 16)).resize((128, 128), Image.NEAREST) for f in range(4)]
    item = load("item/mine_flag.png").resize((128, 128), Image.NEAREST)
    crown = load("item/black_crown.png").resize((96, 96), Image.NEAREST)
    claimed = load("item/black_crown_castle.png")
    cframes = [claimed.crop((0, 16 * f, 16, 16 * f + 16)).resize((96, 96), Image.NEAREST) for f in range(8)]
    tex_cells = [label(_on(pole, 136), "mine_flag_pole")] + \
                [label(_on(fr, 136), f"pennant frame {k}") for k, fr in enumerate(frames)] + \
                [label(_on(item, 136), "item sprite")]
    tex_row = grid(tex_cells, len(tex_cells))
    crown_cells = [label(_on(crown, 104), "black_crown")] + \
                  [label(_on(c, 104), f"claimed {k}") for k, c in enumerate(cframes)]
    crown_row = grid(crown_cells, len(crown_cells))
    width = max(base_row.width, tex_row.width, crown_row.width, scene_cell.width + 12)
    out = stack([title_bar("TheChessPeaDoor v8 - Mine Flag", width,
                           "slim ebony post, gold finial, chessboard plinth; the white pennant (rippling, 4 frames) "
                           "flies towards `facing` = the tunnel direction; cutout block, 4 facings"),
                 base_row, grid([scene_cell], 1), tex_row,
                 title_bar("Black Crown with crown_castle: shimmering light sweep + glowing rubies "
                           "(item definition has_component thechesspeadoor:crown_castle)", width),
                 crown_row])
    path = os.path.join(OUT, "v8_mine_flag.png")
    out.save(path)
    print(path)


def _on(img, size, bg=CELL_BG):
    out = Image.new("RGBA", (size, size + 14), bg)
    out.alpha_composite(img, ((size - img.width) // 2, 14 + (size - img.height) // 2))
    return out


# ------------------------------------------------------------------------------------------- base GUI

def gui_sheet():
    from texlib import v8_gui
    img = load("gui/base_command.png")
    big = img.resize((img.width * 2, img.height * 2), Image.NEAREST)
    clean = big.copy()
    lay = big.copy()
    d = ImageDraw.Draw(lay)
    f = font(9)
    for name, (x, y, w, h) in v8_gui.LAYOUT.items():
        if name in ("panel",):
            continue
        d.rectangle((x * 2, y * 2, (x + w) * 2 - 1, (y + h) * 2 - 1), outline=(255, 60, 200, 255))
        if not name.startswith(("mat_text", "st_text", "st_icon", "mat_icon")):
            d.text((x * 2 + 3, y * 2 + 2), f"{name} {x},{y} {w}x{h}", fill=(255, 160, 230, 255), font=f)
    # mock-up of the screen with sample text (the real text is drawn by the Code side's BaseCommandScreen)
    mock = big.copy()
    d = ImageDraw.Draw(mock)
    ft = font(15)
    fs = font(13)
    tx, ty, tw, th = v8_gui.LAYOUT["header"]
    d.text(((tx + tw / 2) * 2, (ty + th / 2) * 2), "База: Чёрный замок", fill=(250, 224, 140, 255), font=ft,
           anchor="mm")
    mats = ["Белый камень: 54 / 120", "Доски: 40 / 32", "Стекло: 1 / 2"]
    cols = [(255, 160, 140, 255), (170, 235, 160, 255), (255, 160, 140, 255)]
    for k in range(3):
        x, y, w, h = v8_gui.LAYOUT[f"mat_text_{k}"]
        d.text((x * 2, y * 2 - 2), mats[k], fill=cols[k], font=fs)
    sts = ["База: 812 64 -1290", "Строителей: 7", "Домики в очереди: 2", "Территория: замок"]
    for k in range(4):
        x, y, w, h = v8_gui.LAYOUT[f"st_text_{k}"]
        d.text((x * 2, y * 2 - 2), sts[k], fill=(225, 220, 205, 255), font=fs)
    fx, fy, fw, fh = v8_gui.LAYOUT["progress_fill"]
    filled = int(fw * 0.45)
    for yy in range(fh):
        for xx in range(filled):
            t = yy / max(fh - 1, 1)
            c = (int(251 - 83 * t), int(224 - 104 * t), int(124 - 98 * t), 255) if yy else (255, 244, 196, 255)
            d.rectangle(((fx + xx) * 2, (fy + yy) * 2, (fx + xx) * 2 + 1, (fy + yy) * 2 + 1), fill=c)
    px, py, pw, ph = v8_gui.LAYOUT["progress"]
    d.text(((px + pw / 2) * 2, (py + ph / 2) * 2), "45 %", fill=(255, 255, 255, 255), font=fs, anchor="mm")
    for name, text in (("btn_make_base", "Сделать базой"), ("btn_rebuild", "Перестроить под белый"),
                       ("btn_build_house", "Построить домик (1)"), ("btn_cancel", "Отставить")):
        x, y, w, h = v8_gui.LAYOUT[name]
        d.rectangle((x * 2 + 2, y * 2 + 2, (x + w) * 2 - 3, (y + h) * 2 - 3), outline=(150, 150, 160, 255),
                    fill=(70, 70, 78, 255))
        d.text(((x + w / 2) * 2, (y + h / 2) * 2), text, fill=(240, 240, 240, 255), font=fs, anchor="mm")
    hx, hy, hw, hh = v8_gui.LAYOUT["hint"]
    d.text(((hx + hw / 2) * 2, (hy + hh / 2) * 2), "Нужно белого камня: 66", fill=(255, 200, 120, 255), font=fs,
           anchor="mm")
    cells = [label(_frame(clean), "as drawn (2x)"), label(_frame(lay), "layout (texture px)"),
             label(_frame(mock), "mock-up with sample text")]
    row = grid(cells, 3, pad=10)
    out = stack([title_bar("TheChessPeaDoor v8 - base_command.png (256x200)", row.width,
                           "same frame as army_command.png: chessboard border, crown, title plaque; materials + status "
                           "insets, progress track, 4 button wells, hint line"), row])
    path = os.path.join(OUT, "v8_base_gui.png")
    out.save(path)
    print(path)


def _frame(img):
    out = Image.new("RGBA", (img.width + 16, img.height + 30), (40, 40, 48, 255))
    out.alpha_composite(img, (8, 22))
    return out


def main(what=""):
    os.makedirs(OUT, exist_ok=True)
    if what in ("", "armor"):
        armor_sheet()
    if what in ("", "actions"):
        actions_sheet()
    if what in ("", "flag"):
        flag_sheet()
    if what in ("", "gui"):
        gui_sheet()


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "")
