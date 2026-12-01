#!/usr/bin/env python3
"""Contact sheet of flat textures (items, blocks, GUI) for review: build/texture-previews/sheet_<filter>.png

    python3 tools/textures/preview_sheet.py item          (every texture path containing "item")
    python3 tools/textures/preview_sheet.py block 8       (scale 8)
Reads the PNGs already written by generate_all.py. Each tile is shown on a checkerboard and on a dark
background (to judge alpha and night readability).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from preview_uv import OUT, checker_bg  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

TEX = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures")


def main(argv):
    flt = argv[1] if len(argv) > 1 else "item"
    scale = int(argv[2]) if len(argv) > 2 else 8
    paths = []
    for root, _, files in os.walk(TEX):
        for f in sorted(files):
            p = os.path.join(root, f)
            if f.endswith(".png") and flt in os.path.relpath(p, TEX):
                paths.append(p)
    paths.sort()
    tiles = []
    for p in paths:
        img = Image.open(p).convert("RGBA")
        if img.height > img.width and img.height % img.width == 0:
            img = img.crop((0, 0, img.width, img.width))   # animated strip: first frame
        w, h = img.width * scale, img.height * scale
        big = img.resize((w, h), Image.NEAREST)
        a = checker_bg(w, h, scale)
        a.alpha_composite(big)
        b = Image.new("RGBA", (w, h), (14, 14, 18, 255))
        b.alpha_composite(big)
        tile = Image.new("RGBA", (2 * w + 6, h + 14), (30, 30, 36, 255))
        tile.alpha_composite(a, (0, 14))
        tile.alpha_composite(b, (w + 6, 14))
        ImageDraw.Draw(tile).text((2, 1), os.path.relpath(p, TEX), fill=(255, 255, 255, 255))
        tiles.append(tile)
    if not tiles:
        print("nothing matches", flt)
        return
    cols = max(1, min(4, 1200 // max(t.width for t in tiles)))
    rows = (len(tiles) + cols - 1) // cols
    cw = max(t.width for t in tiles) + 8
    ch = max(t.height for t in tiles) + 8
    sheet = Image.new("RGBA", (cols * cw, rows * ch), (10, 10, 12, 255))
    for i, t in enumerate(tiles):
        sheet.alpha_composite(t, ((i % cols) * cw, (i // cols) * ch))
    os.makedirs(OUT, exist_ok=True)
    out = os.path.join(OUT, f"sheet_{flt.replace('/', '_')}.png")
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main(sys.argv)
