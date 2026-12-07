#!/usr/bin/env python3
"""Pose review of the Giant Chess Monster boss (build/texture-previews/v5_boss.png).

Runs the REAL Java animation (GiantChessMonsterModel.setupAnim) through tools/textures/harness/BossHarness.java
(compiled against build/classes + the Loom jars; run ./gradlew compileClientJava first), reads back every posed
cube's 8 corners and draws them flat-shaded from the side and in 3/4 view, with the ground line at the hips
(the renderer sinks the model so everything below it is underground) and a 1.8-block player for scale.

    python3 tools/textures/preview_boss.py
"""
import math
import os
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from texlib import rig  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(REPO, "build", "texture-previews")
GROUND_Y = 3.0      # model px: the hips' pivot
SCALE = 12.0        # blocks per 16 model px * 16 ... 1 model px = 12/16 block

POSES = [
    ("IDLE", "IDLE:30:1:0:25"),
    ("IDLE look left", "IDLE:30:1:50:30"),
    ("EMERGING 25%", "EMERGING:20:0.25:0:0"),
    ("EMERGING 70%", "EMERGING:70:0.7:0:0"),
    ("SLAM_RIGHT raise", "SLAM_RIGHT:16:1:0:25"),
    ("SLAM_RIGHT smash", "SLAM_RIGHT:27:1:0:25"),
    ("SLAM_LEFT smash", "SLAM_LEFT:30:1:-20:25"),
    ("SWEEP out", "SWEEP:14:1:0:25"),
    ("SWEEP across", "SWEEP:28:1:0:25"),
    ("ROAR", "ROAR:20:1:0:0"),
    ("GRAB reach", "GRAB:12:1:0:30"),
    ("GRAB lift", "GRAB:40:1:0:30"),
    ("SUMMON", "SUMMON:20:1:0:0"),
    ("STAGGER", "STAGGER:30:1:0:30"),
    ("DYING", "DYING:40:0.6:0:0"),
]

COLORS = {
    "crown": (214, 178, 92), "jaw": (150, 140, 128), "head": (226, 218, 202), "neck": (196, 188, 174),
    "leg": (120, 112, 104), "shin": (120, 112, 104), "foot": (110, 100, 94), "hips": (170, 160, 150),
    "finger": (90, 84, 92), "thumb": (90, 84, 92), "hand": (200, 190, 178),
}


def run_harness(specs):
    out = os.path.join(REPO, "build", "boss_harness.txt")
    subprocess.run(["bash", os.path.join(HERE, "harness", "run.sh"), out] + specs, check=True,
                   stdout=subprocess.DEVNULL)
    poses, cur = [], None
    for line in open(out):
        if line.startswith("P "):
            cur = []
            poses.append(cur)
        elif line.startswith("C "):
            parts = line.split()
            vals = list(map(float, parts[3:]))
            cur.append((parts[1], [tuple(vals[i:i + 3]) for i in range(0, 24, 3)]))
    return poses


def colour(path):
    name = path.rsplit("/", 1)[-1]
    for k, c in COLORS.items():
        if k in name:
            return c
    return (222, 214, 198)


FACES = [(0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)]


def draw(cubes, yaw_deg, pitch_deg, size=300, label=""):
    img = Image.new("RGBA", (size, size), (26, 24, 32, 255))
    d = ImageDraw.Draw(img, "RGBA")
    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    px = size / 70.0                    # pixels per model px
    ox, oy = size * 0.5, size * 0.62

    def proj(p):
        x, y, z = p
        y -= GROUND_Y
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return ox + x * px, oy + y * px, z

    # ground plane (a big square at y = GROUND_Y) and underground tint
    g = [proj((x, GROUND_Y, z)) for x, z in ((-40, -40), (40, -40), (40, 40), (-40, 40))]
    d.polygon([(p[0], p[1]) for p in g], fill=(58, 50, 46, 255))
    polys = []
    light = (0.3, -0.8, -0.5)
    for path, corners in cubes:
        pts = [proj(c) for c in corners]
        base = colour(path)
        for f in FACES:
            q = [pts[i] for i in f]
            w = [corners[i] for i in f]
            # normal from world corners
            ax = [w[1][k] - w[0][k] for k in range(3)]
            bx = [w[3][k] - w[0][k] for k in range(3)]
            n = (ax[1] * bx[2] - ax[2] * bx[1], ax[2] * bx[0] - ax[0] * bx[2], ax[0] * bx[1] - ax[1] * bx[0])
            ln = math.sqrt(sum(v * v for v in n)) or 1.0
            shade = 0.55 + 0.45 * abs(sum(n[k] / ln * light[k] for k in range(3)))
            centre_y = sum(c[1] for c in w) / 4
            under = centre_y > GROUND_Y
            col = tuple(int(v * shade) for v in base)
            col = (col + (70,)) if under else (col + (255,))
            depth = sum(p[2] for p in q) / 4
            polys.append((depth, [(p[0], p[1]) for p in q], col, under))
    # underground faces first (seen through the ground as ghosts), then the visible ones far to near
    polys.sort(key=lambda t: (not t[3], -t[0]))
    for _, q, col, under in polys:
        d.polygon(q, fill=col)
    # a 1.8-block player 16 blocks in front (1 block = 16/12 model px)
    bp = 16.0 / SCALE
    for (x, z) in ((0, -21 * bp),):
        a = proj((x, GROUND_Y, z))
        b = proj((x, GROUND_Y - 1.8 * bp, z))
        d.line([(a[0], a[1]), (b[0], b[1])], fill=(90, 200, 255, 255), width=2)
    d.text((4, 3), label, fill=(255, 255, 255, 255))
    return img


def main():
    poses = run_harness([s for _, s in POSES])
    tiles = []
    for (label, _), cubes in zip(POSES, poses):
        side = draw(cubes, 90, 0, label=label + " (side)")
        three = draw(cubes, 35, 18, label=label)
        t = Image.new("RGBA", (side.width * 2 + 4, side.height), (10, 10, 12, 255))
        t.paste(side, (0, 0))
        t.paste(three, (side.width + 4, 0))
        tiles.append(t)
    os.makedirs(OUT, exist_ok=True)
    img = rig.sheet(tiles, cols=3)
    img.save(os.path.join(OUT, "v5_boss.png"))
    print("wrote", os.path.join(OUT, "v5_boss.png"), img.size)


if __name__ == "__main__":
    main()
