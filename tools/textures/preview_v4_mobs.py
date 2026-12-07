#!/usr/bin/env python3
"""3D review renders of the v4 mobs (pawn miner, golden rook) to build/texture-previews/v4_<name>.png:
day views, night views (emissive layers added), animation poses. Called by preview_v4.py as well.

    python3 tools/textures/preview_v4_mobs.py [filter]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from texlib import rig  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

OUT = os.path.join(REPO, "build", "texture-previews")
TEX = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures", "entity")

PAWN_POSES = {
    "mine_up": {"right_arm": dict(xr=-2.95 + 0.45), "pickaxe": dict(xr=0.15 + 0.95), "left_arm": dict(xr=-1.6),
                "head": dict(xr=0.25)},
    "mine_hit": {"right_arm": dict(xr=-0.55 + 0.45), "pickaxe": dict(xr=-0.55 + 0.95), "body": dict(xr=0.2),
                 "head": dict(xr=0.45), "helmet": dict(y=-0.9)},
    "stunned": {"body": dict(zr=0.5, xr=-0.3), "helmet": dict(zr=0.6, x=1.2), "right_arm": dict(xr=-1.0, zr=-0.5),
                "left_arm": dict(xr=1.0, zr=0.5)},
    "ready": {"right_arm": dict(xr=-0.45), "pickaxe": dict(xr=-0.95), "left_arm": dict(xr=-0.25)},
}


def _barter(open_=1.0, raise_=1.0):
    p = {"right_arm": dict(xr=-2.45 * raise_, zr=0.45 * raise_), "left_arm": dict(xr=-2.45 * raise_, zr=-0.45 * raise_),
         "right_eye": dict(sx=1.35, sy=1.55, y=-0.8), "left_eye": dict(sx=1.35, sy=1.55, y=-0.8),
         "upper": dict(xr=-0.08)}
    for i in range(4):
        sx = -1.0 if i % 2 == 0 else 1.0
        sz = -1.0 if i < 2 else 1.0
        p[f"merlon_{i}"] = dict(y=-1.8 * open_, zr=sx * 0.35 * open_, xr=-sz * 0.35 * open_, x=sx * 0.6 * open_,
                                z=sz * 0.6 * open_)
    return p


ROOK_POSES = {
    "barter": _barter(),
    "barter_shake": {**_barter(), "body": dict(zr=0.08)},
    "walk": {"body": dict(zr=0.1, y=-1.0), "right_arm": dict(xr=0.5), "left_arm": dict(xr=-0.5), "ingot": dict(hide=True)},
    "blink": {"right_eye": dict(sy=0.15), "left_eye": dict(sy=0.15), "ingot": dict(hide=True)},
}


def _load(rel):
    p = os.path.join(TEX, rel)
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None


def _label(img, text):
    ImageDraw.Draw(img).text((3, 2), text, fill=(255, 255, 255, 255))
    return img


def jobs():
    return [("pawn_miner", "PawnMinerModel", "miner/pawn_miner", PAWN_POSES, {"ingot": dict(hide=True)}, 10),
            ("golden_rook", "GoldenRookModel", "golden_rook/golden_rook", ROOK_POSES, {"ingot": dict(hide=True)}, 7)]


def main(flt=""):
    os.makedirs(OUT, exist_ok=True)
    for name, cls, base, poses, rest, scale in jobs():
        if flt and flt not in name and flt not in ("mobs",):
            continue
        body = _load(base + ".png")
        if body is None:
            continue
        r = rig.parse(cls)
        rest = {k: v for k, v in rest.items() if k in r.parts}
        emissive = [(_load(base + s), "emissive") for s in ("_eyes.png", "_sparkle_0.png")]
        emissive = [e for e in emissive if e[0] is not None]
        views = [(0, 12), (35, 18), (90, 10), (180, 12), (215, 30)]
        day = [_label(r.render([(body, "base")], pose=rest, yaw=y, pitch=p, scale=scale), f"{y}") for y, p in views]
        night = [r.render([(body, "base")] + emissive, pose=rest, yaw=y, pitch=p, scale=scale, night=0.3)
                 for y, p in views]
        anim = []
        for pname, pose in poses.items():
            merged = dict(rest)
            for k, v in pose.items():
                merged[k] = v
            if pname.startswith("barter"):
                merged.pop("ingot", None)
            anim.append(_label(r.render([(body, "base")] + emissive[:1], pose=merged, yaw=35 if pname != "stunned" else 160,
                                        pitch=18, scale=scale), pname))
        rows = [rig.sheet(day), rig.sheet(night), rig.sheet(anim)]
        w = max(x.width for x in rows)
        out = Image.new("RGBA", (w, sum(x.height for x in rows)), (10, 10, 12, 255))
        y = 0
        for x in rows:
            out.alpha_composite(x, (0, y))
            y += x.height
        path = os.path.join(OUT, f"v4_{name}.png")
        out.save(path)
        print(path)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "")
