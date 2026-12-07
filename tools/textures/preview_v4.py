#!/usr/bin/env python3
"""Review renders of the v4 assets to build/texture-previews/:

    v4_diorama.png   isometric Chess Realm diorama (grass/dirt/stone/ore, a Chess Oak, the 4x4 log ring with the
                     2x2 portal, tiles, planks) at two portal frames
    v4_blocks.png    every v4 block texture tiled 3x3 (seams show immediately), day and night
    v4_items.png     item sprites at 8x on a checker and on dark
    v4_<mob>.png     3D model views (day / night with emissive layers / animation poses), like preview_v3.py

    python3 tools/textures/preview_v4.py [filter]
Reads the PNGs written by generate_all.py.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

from texlib import rig  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

OUT = os.path.join(REPO, "build", "texture-previews")
TEX = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures")


def load(rel, frame=0):
    img = Image.open(os.path.join(TEX, rel)).convert("RGBA")
    if img.height > img.width:
        n = img.height // img.width
        f = frame % n
        img = img.crop((0, f * img.width, img.width, (f + 1) * img.width))
    return img


def vload(rel):
    """Vanilla texture straight from the client jar (for the oak log frame of the portal)."""
    import glob
    import io
    import zipfile
    jar = glob.glob(os.path.expanduser("~/.gradle/caches/fabric-loom/1.21.11/minecraft-client.jar"))
    with zipfile.ZipFile(jar[0]) as z:
        return Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + rel))).convert("RGBA")


# ------------------------------------------------------------------------------- isometric renderer

S = 40          # half width of a block on screen


def _proj(p, ox, oy):
    x, y, z = p
    return ox + (x - z) * S, oy + (x + z) * S * 0.5 - y * S


def _face(canvas, tex, o, u, v, light, ox, oy, mirror=False):
    """Draws texture tex on the 3D parallelogram o + a*u + b*v (a, b in 0..1)."""
    arr = np.asarray(tex, dtype=np.float32)
    th, tw = arr.shape[:2]
    p0 = np.array(_proj(o, ox, oy))
    pu = np.array(_proj((o[0] + u[0], o[1] + u[1], o[2] + u[2]), ox, oy)) - p0
    pv = np.array(_proj((o[0] + v[0], o[1] + v[1], o[2] + v[2]), ox, oy)) - p0
    pts = [p0, p0 + pu, p0 + pv, p0 + pu + pv]
    x0, x1 = int(min(p[0] for p in pts)) - 1, int(max(p[0] for p in pts)) + 2
    y0, y1 = int(min(p[1] for p in pts)) - 1, int(max(p[1] for p in pts)) + 2
    H, W = canvas.shape[:2]
    x0, y0, x1, y1 = max(0, x0), max(0, y0), min(W, x1), min(H, y1)
    if x0 >= x1 or y0 >= y1:
        return
    m = np.array([[pu[0], pv[0]], [pu[1], pv[1]]])
    if abs(np.linalg.det(m)) < 1e-6:
        return
    inv = np.linalg.inv(m)
    ys, xs = np.mgrid[y0:y1, x0:x1]
    dx, dy = xs + 0.5 - p0[0], ys + 0.5 - p0[1]
    a = inv[0, 0] * dx + inv[0, 1] * dy
    b = inv[1, 0] * dx + inv[1, 1] * dy
    ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
    if mirror:
        a = 1 - a
    ti = np.clip((a * tw).astype(int), 0, tw - 1)
    tj = np.clip((b * th).astype(int), 0, th - 1)
    t = arr[tj, ti]
    alpha = (t[..., 3:4] / 255.0) * ok[..., None]
    sub = canvas[y0:y1, x0:x1]
    sub[..., :3] = sub[..., :3] * (1 - alpha) + t[..., :3] * light * alpha
    sub[..., 3:4] = np.maximum(sub[..., 3:4], alpha * 255)


def render_scene(blocks, size=(1100, 900), origin=(550, 250), frame=0, night=1.0):
    canvas = np.zeros((size[1], size[0], 4), dtype=np.float32)
    canvas[...] = (18, 16, 26, 255)
    ox, oy = origin
    cache = {}

    def T(rel, f=0, vanilla=False):
        k = (rel, f, vanilla)
        if k not in cache:
            cache[k] = vload(rel) if vanilla else load(rel, f)
        return cache[k]

    order = sorted(blocks.items(), key=lambda kv: (kv[0][0] + kv[0][2] + kv[0][1], kv[0][1]))
    for (x, y, z), kind in order:
        top = (x, y + 1, z)
        if kind == "portal":
            _face(canvas, T("block/chess_portal_depths.png", frame // 2), (x, y + 6 / 16, z), (1, 0, 0), (0, 0, 1),
                  1.0, ox, oy)
            _face(canvas, T("block/chess_portal.png", frame), (x, y + 12 / 16, z), (1, 0, 0), (0, 0, 1), 1.0, ox, oy)
            continue
        if kind == "sapling":
            spr = T("block/chess_oak_sapling.png")
            _face(canvas, spr, (x, y + 1, z + 1), (1, 0, -1), (0, -1, 0), night, ox, oy)
            continue
        if kind == "grass":
            t_top, t_s, t_e, mir = T("block/chess_grass_block_top.png"), T("block/chess_grass_block_side.png"), \
                T("block/chess_grass_block_side.png"), True
        elif kind == "oaklog":
            t_top, t_s, t_e, mir = T("block/oak_log_top.png", vanilla=True), T("block/oak_log.png", vanilla=True), \
                T("block/oak_log.png", vanilla=True), False
        elif kind == "log":
            t_top, t_s, t_e, mir = T("block/chess_oak_log_top.png"), T("block/chess_oak_log.png"), \
                T("block/chess_oak_log.png"), False
        else:
            t = T(f"block/{kind}.png")
            t_top, t_s, t_e, mir = t, t, t, False
        if (x, y + 1, z) not in blocks or blocks[(x, y + 1, z)] in ("leaves", "chess_oak_leaves", "sapling", "portal"):
            _face(canvas, t_top, (x, y + 1, z), (1, 0, 0), (0, 0, 1), 1.0 * night, ox, oy)
        if (x, y, z + 1) not in blocks or blocks[(x, y, z + 1)] in ("chess_oak_leaves", "sapling", "portal"):
            _face(canvas, t_s, (x, y + 1, z + 1), (1, 0, 0), (0, -1, 0), 0.8 * night, ox, oy)
        if (x + 1, y, z) not in blocks or blocks[(x + 1, y, z)] in ("chess_oak_leaves", "sapling", "portal"):
            _face(canvas, t_e, (x + 1, y + 1, z + 1), (0, 0, -1), (0, -1, 0), 0.62 * night, ox, oy, mirror=mir)
    return Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8), "RGBA")


def diorama():
    b = {}
    N = 10
    for x in range(N):
        for z in range(N):
            b[(x, -3, z)] = "chess_stone"
            b[(x, -2, z)] = "chess_dirt" if (x + z) % 7 else "chess_stone"
            b[(x, -1, z)] = "chess_dirt"
            b[(x, 0, z)] = "grass"
    for p in ((9, -3, 3), (9, -3, 4), (6, -3, 9), (9, -2, 7)):
        b[p] = "rookite_ore"
    # tiles path
    for x in range(0, 6):
        b[(x, 0, 7)] = "chess_tiles"
    # portal: 4x4 ring of oak logs on the ground, 2x2 hole with portal blocks
    px, pz = 5, 1
    for i in range(4):
        for k in range(4):
            b[(px + i, 1, pz + k)] = "portal" if 1 <= i <= 2 and 1 <= k <= 2 else "oaklog"
    # chess oak tree
    tx, tz = 2, 3
    for y in range(1, 6):
        b[(tx, y, tz)] = "log"
    for x in range(tx - 2, tx + 3):
        for z in range(tz - 2, tz + 3):
            for y in range(4, 8):
                d = abs(x - tx) + abs(z - tz) + max(0, y - 6) * 2
                if d <= 3 and (x, y, z) not in b and not (abs(x - tx) == 2 and abs(z - tz) == 2):
                    b[(x, y, z)] = "chess_oak_leaves"
    b[(4, 1, 8)] = "sapling"
    for x in range(6, 9):
        b[(x, 1, 7)] = "chess_oak_planks"
    b[(1, 1, 8)] = "rookite_block"
    b[(8, 1, 8)] = "stripped_chess_oak_log"
    return b


def blocks_sheet():
    names = ["chess_grass_block_top", "chess_grass_block_side", "chess_grass_block_snow", "chess_dirt", "chess_stone",
             "chess_tiles", "rookite_ore", "rookite_block", "chess_portal", "chess_portal_depths", "chess_oak_log",
             "chess_oak_log_top", "stripped_chess_oak_log", "stripped_chess_oak_log_top", "chess_oak_planks",
             "chess_oak_leaves", "chess_oak_sapling", "chess_oak_door_top", "chess_oak_door_bottom",
             "chess_oak_trapdoor"]
    sc = 6
    tiles = []
    for n in names:
        t = load(f"block/{n}.png")
        reps = 1 if any(k in n for k in ("sapling", "door", "trapdoor", "_top")) and "grass" not in n else 3
        if n.endswith("log_top"):
            reps = 1
        big = Image.new("RGBA", (16 * reps, 16 * reps))
        for i in range(reps):
            for j in range(reps):
                big.alpha_composite(t, (16 * i, 16 * j))
        big = big.resize((big.width * (sc * 3 // reps), big.height * (sc * 3 // reps)), Image.NEAREST)
        tile = Image.new("RGBA", (big.width * 2 + 6, big.height + 14), (30, 30, 36, 255))
        bgc = Image.new("RGBA", big.size, (200, 200, 210, 255))
        bgc.alpha_composite(big)
        dark = Image.new("RGBA", big.size, (10, 10, 14, 255))
        night = big.copy()
        arr = np.asarray(night, dtype=np.float32)
        arr[..., :3] *= 0.35
        dark.alpha_composite(Image.fromarray(arr.astype(np.uint8), "RGBA"))
        tile.alpha_composite(bgc, (0, 14))
        tile.alpha_composite(dark, (big.width + 6, 14))
        ImageDraw.Draw(tile).text((2, 1), n, fill=(255, 255, 255, 255))
        tiles.append(tile)
    return rig.sheet(tiles, cols=4)


def items_sheet(names):
    sc = 8
    tiles = []
    for n in names:
        p = os.path.join(TEX, "item", n + ".png")
        if not os.path.exists(p):
            continue
        t = load(f"item/{n}.png")
        big = t.resize((t.width * sc * 16 // t.width, t.height * sc * 16 // t.width), Image.NEAREST)
        a = Image.new("RGBA", big.size, (150, 150, 160, 255))
        for y in range(0, big.height, sc):
            for x in range(0, big.width, sc):
                if (x // sc + y // sc) % 2:
                    ImageDraw.Draw(a).rectangle([x, y, x + sc - 1, y + sc - 1], fill=(190, 190, 200, 255))
        a.alpha_composite(big)
        b = Image.new("RGBA", big.size, (14, 14, 18, 255))
        b.alpha_composite(big)
        tile = Image.new("RGBA", (big.width * 2 + 6, big.height + 14), (30, 30, 36, 255))
        tile.alpha_composite(a, (0, 14))
        tile.alpha_composite(b, (big.width + 6, 14))
        ImageDraw.Draw(tile).text((2, 1), n, fill=(255, 255, 255, 255))
        tiles.append(tile)
    return rig.sheet(tiles, cols=4)


ITEMS = ["chess_oak_door", "raw_rookite", "rookite_ingot", "rookite_nugget", "rookite_sword", "rookite_pickaxe",
         "rookite_axe", "rookite_shovel", "rookite_hoe", "rookite_helmet", "rookite_chestplate", "rookite_leggings",
         "rookite_boots", "rookite_shield", "pawn_miner_spawn_egg", "golden_rook_spawn_egg"]


def main(argv):
    flt = argv[1] if len(argv) > 1 else ""
    os.makedirs(OUT, exist_ok=True)
    if flt in ("", "diorama"):
        b = diorama()
        render_scene(b, frame=0).save(os.path.join(OUT, "v4_diorama.png"))
        render_scene(b, frame=10, night=0.45).save(os.path.join(OUT, "v4_diorama_night.png"))
        print(os.path.join(OUT, "v4_diorama.png"))
    if flt in ("", "blocks"):
        blocks_sheet().save(os.path.join(OUT, "v4_blocks.png"))
        print(os.path.join(OUT, "v4_blocks.png"))
    if flt in ("", "items"):
        items_sheet(ITEMS).save(os.path.join(OUT, "v4_items.png"))
        print(os.path.join(OUT, "v4_items.png"))
    if flt in ("", "portal"):
        tiles = []
        for f in range(0, 32, 4):
            fr, dp = load("block/chess_portal.png", f), load("block/chess_portal_depths.png", f // 2)
            big = Image.new("RGBA", (32, 32), (20, 10, 30, 255))
            for i in range(2):
                for j in range(2):
                    big.alpha_composite(dp, (16 * i, 16 * j))
                    big.alpha_composite(fr, (16 * i, 16 * j))
            tiles.append(big.resize((192, 192), Image.NEAREST))
        rig.sheet(tiles, cols=4).save(os.path.join(OUT, "v4_portal_frames.png"))
        print(os.path.join(OUT, "v4_portal_frames.png"))
    try:
        import preview_v4_mobs
        preview_v4_mobs.main(flt)
    except ImportError:
        pass


if __name__ == "__main__":
    main(sys.argv)
