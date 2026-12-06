#!/usr/bin/env python3
"""3D review renders of the v3 models (real part hierarchy + rotations, see texlib/rig.py) to
build/texture-previews/v3_<name>.png: a row of day views (front, 3/4, side, back, 3/4 back from above), a row of
night views (body darkened, emissive layers added) and a row of animation poses.

    python3 tools/textures/preview_v3.py            (all)
    python3 tools/textures/preview_v3.py spider     (names containing "spider")
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from texlib import rig  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

OUT = os.path.join(REPO, "build", "texture-previews")
TEX = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures", "entity")


def _load(rel):
    p = os.path.join(TEX, rel)
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None


def _label(img, text):
    d = ImageDraw.Draw(img)
    d.text((3, 2), text, fill=(255, 255, 255, 255))
    return img


MINER_POSES = {
    "mine_up": {"right_arm": dict(xr=-2.95 + 0.45), "pickaxe": dict(xr=0.15 + 0.95), "left_arm": dict(xr=-1.6)},
    "mine_hit": {"right_arm": dict(xr=-0.55 + 0.45), "pickaxe": dict(xr=-0.55 + 0.95), "body": dict(xr=0.2)},
    "crashed": {"body": dict(zr=1.5708, x=-14.0, y=-6.0), "right_arm": dict(zr=-0.9), "left_arm": dict(zr=0.7)},
}


def jobs():
    j = []
    for name, cls in (("diamond_rook_miner", "DiamondRookMinerModel"), ("golden_knight_miner", "GoldenKnightMinerModel"),
                      ("copper_bishop_miner", "CopperBishopMinerModel")):
        base = f"miner/{name}"
        j.append((name, cls, base, MINER_POSES, {"beam": dict(hide=True)}))
    j.append(("diamond_bird", "DiamondBirdModel", "diamond_bird/diamond_bird", BIRD_POSES, {}))
    j.append(("chess_spider", "ChessSpiderModel", "chess_spider/chess_spider", SPIDER_POSES, {}))
    return j


BIRD_POSES = {
    "wings_up": {"right_wing": dict(zr=0.9), "left_wing": dict(zr=-0.9), "right_wing_tip": dict(zr=0.5),
                 "left_wing_tip": dict(zr=-0.5)},
    "wings_down": {"right_wing": dict(zr=-0.7), "left_wing": dict(zr=0.7), "right_wing_tip": dict(zr=-0.3),
                   "left_wing_tip": dict(zr=0.3)},
    "dive": {"body": dict(xr=0.6), "right_wing": dict(yr=1.05, zr=-0.1), "left_wing": dict(yr=-1.05, zr=0.1),
             "right_wing_tip": dict(yr=0.55), "left_wing_tip": dict(yr=-0.55), "right_leg": dict(xr=-0.7),
             "left_leg": dict(xr=-0.7), "right_foot": dict(xr=-0.6), "left_foot": dict(xr=-0.6)},
    "carry": {"right_leg": dict(xr=-0.85), "left_leg": dict(xr=-0.85), "right_foot": dict(xr=1.25),
              "left_foot": dict(xr=1.25), "right_hallux": dict(xr=-1.1), "left_hallux": dict(xr=-1.1)},
}
SPIDER_POSES = {
    "scared": {**{f"{s}_leg_{i}": dict(zr=(0.9 if s == "right" else -0.9)) for s in ("left", "right") for i in range(4)},
               **{f"{s}_shin_{i}": dict(zr=(0.8 if s == "left" else -0.8)) for s in ("left", "right") for i in range(4)}},
    "drop": {**{f"{s}_leg_{i}": dict(zr=(-0.5 if s == "right" else 0.5)) for s in ("left", "right") for i in range(4)},
             **{f"{s}_shin_{i}": dict(zr=(-0.9 if s == "left" else 0.9)) for s in ("left", "right") for i in range(4)}},
}


def main(argv):
    flt = argv[1] if len(argv) > 1 else ""
    os.makedirs(OUT, exist_ok=True)
    for name, cls, base, poses, rest in jobs():
        if flt not in name:
            continue
        body = _load(base + ".png")
        if body is None:
            print("skip (no texture yet)", name)
            continue
        r = rig.parse(cls)
        emissive = [(_load(base + s), "emissive") for s in ("_eyes.png", "_glow.png", "_sparkle_0.png")]
        emissive = [e for e in emissive if e[0] is not None]
        scale = 6 if "spider" not in name else 10
        views = [(0, 12), (35, 18), (90, 10), (180, 12), (215, 30)]
        day = [_label(r.render([(body, "base")], pose=rest, yaw=y, pitch=p, scale=scale), f"{y}") for y, p in views]
        night = [r.render([(body, "base"), emissive[0]] if emissive else [(body, "base")], pose=rest, yaw=y, pitch=p,
                          scale=scale, night=0.3) for y, p in views]
        anim = []
        for pname, pose in poses.items():
            merged = dict(rest)
            merged.update(pose)
            anim.append(_label(r.render([(body, "base")] + emissive[:1], pose=merged, yaw=35, pitch=18, scale=scale), pname))
        rows = [rig.sheet(day), rig.sheet(night), rig.sheet(anim)]
        w = max(x.width for x in rows)
        out = Image.new("RGBA", (w, sum(x.height for x in rows)), (10, 10, 12, 255))
        y = 0
        for x in rows:
            out.alpha_composite(x, (0, y))
            y += x.height
        path = os.path.join(OUT, f"v3_{name}.png")
        out.save(path)
        print(path)


if __name__ == "__main__":
    main(sys.argv)
