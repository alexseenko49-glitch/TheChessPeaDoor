#!/usr/bin/env python3
"""Review renders of the v5 assets to build/texture-previews/:

    v5_ores.png       the 8 chess-stone ores (+ lit redstone) tiled 3x3, day and night, next to plain chess stone
    v5_blocks.png     every v5 block texture tiled (seams show immediately), day and night
    v5_diorama.png    isometric diorama of the four realm biomes (Зашахматье, Ладьвосье, Послэнд, Пресенский),
                      day and night
    v5_items.png      item sprites (flint knife, wood chips, doors, saplings, spawn egg) at 8x
    v5_boss.png       the Giant Chess Monster (rendered by preview_boss.py; see there)

    python3 tools/textures/preview_v5.py [filter]
Reads the PNGs written by generate_all.py.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

import preview_v4 as pv4  # noqa: E402
from texlib import rig  # noqa: E402
WOODS = ["ivory_birch", "ebony_pine", "ebony_willow"]

OUT = pv4.OUT
load = pv4.load


def tiled(names, reps_fn=None, sc=6):
    tiles = []
    for n in names:
        t = load(f"block/{n}.png")
        reps = reps_fn(n) if reps_fn else 3
        big = Image.new("RGBA", (16 * reps, 16 * reps))
        for i in range(reps):
            for j in range(reps):
                big.alpha_composite(t, (16 * i, 16 * j))
        big = big.resize((big.width * (sc * 3 // reps), big.height * (sc * 3 // reps)), Image.NEAREST)
        tile = Image.new("RGBA", (big.width * 2 + 6, big.height + 14), (30, 30, 36, 255))
        day = Image.new("RGBA", big.size, (200, 200, 210, 255))
        day.alpha_composite(big)
        dark = Image.new("RGBA", big.size, (10, 10, 14, 255))
        arr = np.asarray(big, dtype=np.float32).copy()
        arr[..., :3] *= 0.35
        dark.alpha_composite(Image.fromarray(arr.astype(np.uint8), "RGBA"))
        tile.alpha_composite(day, (0, 14))
        tile.alpha_composite(dark, (big.width + 6, 14))
        ImageDraw.Draw(tile).text((2, 1), n, fill=(255, 255, 255, 255))
        tiles.append(tile)
    return tiles


def ores_sheet():
    names = ["chess_stone"] + [f"chess_{k}_ore" for k in
                               ("coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald")]
    names.append("chess_redstone_ore_lit")
    return rig.sheet(tiled(names), cols=4)


def _single(n):
    return 1 if any(k in n for k in ("sapling", "door", "trapdoor", "_top", "fringe")) and "grass" not in n else 3


def blocks_sheet():
    names = ["rook_stone", "rook_gravel", "ivory_sand", "ivory_grass_block_top", "ivory_grass_block_side",
             "ebony_mud", "ebony_moss"]
    for w in WOODS:
        names += [f"{w}_log", f"{w}_log_top", f"stripped_{w}_log", f"stripped_{w}_log_top", f"{w}_planks",
                  f"{w}_leaves", f"{w}_sapling", f"{w}_door_top", f"{w}_door_bottom", f"{w}_trapdoor"]
    names.append("ebony_willow_leaves_fringe")
    return rig.sheet(tiled(names, _single), cols=4)


ITEMS = ["flint_knife", "wood_chips", "giant_chess_monster_spawn_egg", "ivory_birch_door", "ebony_pine_door",
         "ebony_willow_door"]


def main(argv):
    flt = argv[1] if len(argv) > 1 else ""
    os.makedirs(OUT, exist_ok=True)
    jobs = {
        "v5_ores.png": ores_sheet,
        "v5_blocks.png": blocks_sheet,
        "v5_items.png": lambda: pv4.items_sheet(ITEMS),
    }
    try:
        import preview_v5_scene
        jobs["v5_diorama.png"] = preview_v5_scene.diorama_sheet
    except ImportError:
        pass
    for name, fn in jobs.items():
        if flt and flt not in name:
            continue
        img = fn()
        img.save(os.path.join(OUT, name))
        print("wrote", os.path.join(OUT, name), img.size)


if __name__ == "__main__":
    main(sys.argv)
