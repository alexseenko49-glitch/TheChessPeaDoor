#!/usr/bin/env python3
"""Review renders of the v7 assets (ARCHITECTURE.md §42-§48) to tools/textures/previews/:

    v7_mobs.png          every new mob: front 3/4 day view + night view (emissive layers), key animation poses
    v7_white_army.png    the six white pieces (untamed / tamed with gold collar), next to their black originals,
                         one holding a sword and one a pickaxe (item drawn flat where the renderer puts it)
    v7_blocks.png        block textures + isometric block renders (bricks, stairs/slab/wall shapes, altar lit/unlit,
                         lantern, berry bush ages)
    v7_items.png         all item sprites (food, Trian items, compass frames, crown, spawn eggs) at 4x
    v7_army_gui.png      the army command GUI at 2x with its layout rectangles outlined

    python3 tools/textures/preview_v7.py [mobs|white|blocks|items|gui]
Reads the PNGs written by generate_all.py (run that first). Poses mirror the Java setupAnim deltas.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

from texlib import rig  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

OUT = os.path.join(REPO, "tools", "textures", "previews")
ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor")
TEX = os.path.join(ASSETS, "textures")
BG = (18, 17, 24, 255)
NIGHT_BG = (6, 6, 10, 255)


def load(rel):
    p = os.path.join(TEX, rel)
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None


def label(img, text, color=(235, 230, 215, 255)):
    ImageDraw.Draw(img).text((4, 3), text, fill=color)
    return img


def title_bar(text, width, sub=""):
    bar = Image.new("RGBA", (width, 34 if sub else 22), (30, 26, 38, 255))
    d = ImageDraw.Draw(bar)
    d.text((8, 5), text, fill=(250, 222, 140, 255))
    if sub:
        d.text((8, 19), sub, fill=(170, 165, 185, 255))
    return bar


def stack(rows, bg=(10, 10, 14, 255)):
    w = max(r.width for r in rows)
    out = Image.new("RGBA", (w, sum(r.height for r in rows)), bg)
    y = 0
    for r in rows:
        out.alpha_composite(r, (0, y))
        y += r.height
    return out


def merge(*poses):
    out = {}
    for p in poses:
        for k, v in p.items():
            d = dict(out.get(k, {}))
            for kk, vv in v.items():
                d[kk] = d.get(kk, 0.0) + vv if isinstance(vv, float) and kk not in ("hide",) else vv
            out[k] = d
    return out


# ------------------------------------------------------------------------------------------- mobs

SENTINEL_REST = {"right_arm": dict(zr=0.06), "left_arm": dict(zr=-0.05), "flail": dict(xr=0.25),
                 "chain": dict(xr=-0.25)}
SENTINEL_POSES = {
    "shield up": {"left_arm": dict(xr=-0.35, zr=-0.05), "shield": dict(yr=1.57, x=-9.0, z=-6.0, y=-1.0),
                  "torso": dict(yr=0.15), "body": dict(y=1.0), "right_leg": dict(xr=0.2), "left_leg": dict(xr=-0.3),
                  "right_arm": dict(zr=0.06), "flail": dict(xr=0.25), "chain": dict(xr=-0.25)},
    "windup": {"right_arm": dict(xr=-2.75, zr=0.31), "torso": dict(xr=-0.12, yr=-0.25), "flail": dict(xr=0.25),
               "chain": dict(xr=2.5 + 1.0, zr=0.9), "left_arm": dict(zr=-0.05)},
    "walk": {"right_leg": dict(xr=0.8), "left_leg": dict(xr=-0.8), "right_arm": dict(xr=-0.5, zr=0.06),
             "left_arm": dict(xr=0.22, zr=-0.05), "flail": dict(xr=0.25), "chain": dict(xr=0.25 + 0.4)},
}
WRAITH_REST = {"body": dict(y=-3.0)}
WRAITH_POSES = {
    "charge": {"body": dict(y=-3.0, xr=0.35), "right_arm": dict(xr=-1.55, zr=-0.15), "left_arm": dict(xr=-1.55, zr=0.15),
               "head": dict(xr=-0.2), "skirt": dict(xr=0.15), "tatters": dict(xr=0.3)},
    "drift": {"body": dict(y=-2.0, zr=0.04), "head": dict(zr=0.3), "tatters": dict(xr=0.25, zr=0.06),
              "right_arm": dict(xr=0.12), "left_arm": dict(xr=-0.12)},
}
HUNTER_POSES = {
    "pounce": {"body": dict(xr=-0.3, y=-2.0), "right_front_leg": dict(xr=-1.35, zr=0.2),
               "left_front_leg": dict(xr=-1.25, zr=-0.2), "right_front_shin": dict(xr=-0.3),
               "left_front_shin": dict(xr=-0.3), "right_hind_leg": dict(xr=1.05), "left_hind_leg": dict(xr=1.15),
               "right_hind_shin": dict(xr=0.5), "left_hind_shin": dict(xr=0.5), "jaw": dict(xr=0.85),
               "head": dict(xr=-0.25), "tail": dict(xr=-0.45)},
    "prowl": {"right_front_leg": dict(xr=0.6), "left_hind_leg": dict(xr=0.5), "left_front_leg": dict(xr=-0.6),
              "right_hind_leg": dict(xr=-0.5), "left_front_shin": dict(xr=0.6), "neck": dict(yr=0.3),
              "tail": dict(yr=0.3)},
}
BOAR_POSES = {"charge": {"head": dict(xr=0.45, y=1.0), "body": dict(xr=0.12), "right_front_leg": dict(xr=0.9),
                         "left_front_leg": dict(xr=-0.9), "right_hind_leg": dict(xr=-0.9), "left_hind_leg": dict(xr=0.9)},
              "rooting": {"head": dict(xr=0.6, yr=0.1)}}
HEN_POSES = {"flap": {"right_wing": dict(zr=1.6), "left_wing": dict(zr=-1.6), "right_leg": dict(xr=0.5)},
             "peck": {"head": dict(xr=0.9), "body": dict(xr=0.12)}}
GUARD_REST = {"right_arm": dict(xr=-0.35, zr=0.08), "halberd": dict(xr=0.35), "left_arm": dict(zr=-0.1)}
GUARD_POSES = {
    "guard": {"right_arm": dict(xr=-0.9, yr=0.15, zr=0.08), "halberd": dict(xr=-0.35), "left_arm": dict(xr=-0.7, yr=-0.5),
              "right_leg": dict(zr=0.08), "left_leg": dict(zr=-0.08), "body": dict(y=0.8)},
    "raise": {"right_arm": dict(xr=-2.8, zr=0.08), "halberd": dict(xr=0.1), "body": dict(xr=-0.08)},
    "chop": {"right_arm": dict(xr=-0.55, zr=0.08), "halberd": dict(xr=-0.6), "body": dict(xr=0.18), "left_leg": dict(xr=-0.4)},
}
TRIGON_POSES = {"spin": {"body": dict(yr=0.9), "orbit": dict(yr=-0.8, xr=0.35)}}


def citizen_rest(trade):
    hide = {"hat": trade != 0, "apron": trade != 1, "glasses": trade != 2, "book": trade != 2, "chain": trade != 3}
    pose = {k: dict(hide=True) for k, v in hide.items() if v}
    pose["right_arm"] = dict(zr=0.08)
    pose["left_arm"] = dict(zr=-0.08)
    if trade == 2:
        pose["left_arm"] = dict(xr=-0.9, yr=-0.35, zr=-0.08)
    return pose


MOBS = [
    # name, model class, base texture, emissive layers, rest pose, poses, scale
    ("black_sentinel", "BlackSentinelModel", "entity/black_sentinel/black_sentinel", ["_eyes"], SENTINEL_REST,
     SENTINEL_POSES, 6),
    ("checker_wraith", "CheckerWraithModel", "entity/checker_wraith/checker_wraith", ["_eyes"], WRAITH_REST,
     WRAITH_POSES, 7),
    ("trian_hunter", "TrianHunterModel", "entity/trian_hunter/trian_hunter", ["_mask"], {}, HUNTER_POSES, 8),
    ("trigon", "TrigonModel", "entity/trigon/trigon", ["_glow"], {}, TRIGON_POSES, 10),
    ("rook_guard", "RookGuardModel", "entity/rook_guard/rook_guard", ["_eyes"], GUARD_REST, GUARD_POSES, 5),
    ("checker_boar", "CheckerBoarModel", "entity/checker_boar/checker_boar", [], {}, BOAR_POSES, 9),
    ("ebony_hen", "EbonyHenModel", "entity/ebony_hen/ebony_hen", [], {}, HEN_POSES, 12),
]


def render_mob(name, cls, base, emissive, rest, poses, scale):
    body = load(base + ".png")
    if body is None:
        return None
    r = rig.parse(cls)
    em = [(load(base + s + ".png"), "emissive") for s in emissive]
    em = [e for e in em if e[0] is not None]
    trigon = name == "trigon"
    views = [(30, 14), (-35, 14), (150, 18)]
    cells = []
    for yaw, pitch in views:
        layers = [(body, "base")] + (em if trigon else [])
        cells.append(label(r.render(layers, pose=rest, yaw=yaw, pitch=pitch, scale=scale, bg=BG), f"{yaw}"))
    cells.append(label(r.render([(body, "base")] + em, pose=rest, yaw=30, pitch=14, scale=scale,
                                night=0.85 if trigon else 0.28, bg=NIGHT_BG), "night"))
    for pname, pose in poses.items():
        cells.append(label(r.render([(body, "base")] + em, pose=pose, yaw=40 if "shield" not in pname else -25,
                                    pitch=16, scale=scale, bg=BG), pname))
    row = rig.sheet(cells, pad=6, bg=(10, 10, 14, 255))
    return stack([title_bar(name, row.width), row])


def render_citizens():
    r = rig.parse("ChessCitizenModel")
    cells = []
    for k, trade in enumerate(("farmer", "smith", "scribe", "jeweller")):
        tex = load(f"entity/chess_citizen/chess_citizen_{trade}.png")
        if tex is None:
            return None
        for yaw in (30, 160):
            cells.append(label(r.render([(tex, "base")], pose=citizen_rest(k), yaw=yaw, pitch=12, scale=8, bg=BG),
                               trade if yaw == 30 else ""))
    row = rig.sheet(cells, pad=6, bg=(10, 10, 14, 255))
    return stack([title_bar("chess_citizen (4 trades)", row.width), row])


def baby_row():
    cells = []
    for cls, base, s in (("CheckerBoarModel", "entity/checker_boar/checker_boar", 9),
                         ("EbonyHenModel", "entity/ebony_hen/ebony_hen", 12)):
        r = rig.parse(cls)
        tex = load(base + ".png")
        adult = r.render([(tex, "base")], yaw=35, pitch=14, scale=s, bg=BG)
        baby = r.render([(tex, "base")], pose={"head": dict(sx=1.45, sy=1.45, sz=1.45)}, yaw=35, pitch=14,
                        scale=s // 2, bg=BG)
        cells += [label(adult, "adult"), label(baby, "baby")]
    row = rig.sheet(cells, pad=6, bg=(10, 10, 14, 255))
    return stack([title_bar("babies (half size, big head)", row.width), row])


def mobs():
    rows = []
    for spec in MOBS:
        img = render_mob(*spec)
        if img is not None:
            rows.append(img)
    c = render_citizens()
    if c is not None:
        rows.append(c)
    rows.append(baby_row())
    out = stack([title_bar("TheChessPeaDoor v7 - new mobs", max(r.width for r in rows),
                           "day views, night view with emissive layers, key animation poses")] + rows)
    path = os.path.join(OUT, "v7_mobs.png")
    out.save(path)
    print(path)


# ------------------------------------------------------------------------------------------- main

def main(what=""):
    os.makedirs(OUT, exist_ok=True)
    if what in ("", "mobs"):
        mobs()
    if what in ("", "white"):
        import preview_v7_extra
        preview_v7_extra.white_army()
    if what in ("", "blocks"):
        import preview_v7_extra
        preview_v7_extra.blocks()
    if what in ("", "items"):
        import preview_v7_extra
        preview_v7_extra.items()
    if what in ("", "gui"):
        import preview_v7_extra
        preview_v7_extra.gui()


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "")
