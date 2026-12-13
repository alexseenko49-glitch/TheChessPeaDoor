#!/usr/bin/env python3
"""Review sheets of the v9 assets (ARCHITECTURE.md §59-§63) to tools/textures/previews/:

    v9_items_blocks.png   room divider (+ bound), country flag items, the three animated cloths (4 frames) + pole
    v9_king_gui.png       king_pages.png at 3x with the §63 layout rectangles outlined, intellect icons 1..5
    v9_sleep_shackles.png white piece textures with the closed-eye overlay (eye areas zoomed), shackle textures

    python3 tools/textures/preview_v9.py   (run generate_all.py first)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from texlib import v9_gui  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor", "textures")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "previews")
BG = (52, 52, 62, 255)


def tex(rel):
    return Image.open(os.path.join(ASSETS, rel)).convert("RGBA")


def up(img, k):
    return img.resize((img.width * k, img.height * k), Image.NEAREST)


def items_blocks():
    sheet = Image.new("RGBA", (16 * 8 * 6 + 40, 16 * 8 * 4 + 40), BG)
    x = 10
    for name in ("room_divider", "room_divider_bound", "country_flag_white", "country_flag_black", "country_flag_grey"):
        sheet.alpha_composite(up(tex(f"item/{name}.png"), 8), (x, 10))
        x += 136
        if x > sheet.width - 130:
            break
    for k, owner in enumerate(("white", "black", "grey")):
        strip = tex(f"block/country_flag_{owner}.png")
        for f in range(4):
            sheet.alpha_composite(up(strip.crop((0, 16 * f, 16, 16 * f + 16)), 5), (10 + f * 85, 150 + k * 85))
    sheet.alpha_composite(up(tex("block/country_flag_pole.png"), 10), (360, 150))
    return sheet


def king_gui():
    gui = up(tex("gui/king_pages.png"), 3)
    sheet = Image.new("RGBA", (gui.width + 20, gui.height + 90), BG)
    sheet.alpha_composite(gui, (10, 10))
    d = ImageDraw.Draw(sheet)
    for name, (x, y, w, h) in v9_gui.LAYOUT.items():
        if name == "panel":
            continue
        d.rectangle((10 + 3 * x, 10 + 3 * y, 10 + 3 * (x + w) - 1, 10 + 3 * (y + h) - 1), outline=(80, 220, 255, 255))
        d.text((12 + 3 * x, 12 + 3 * y), name, fill=(120, 230, 255, 255))
    for n in range(1, 6):
        sheet.alpha_composite(up(tex(f"gui/intellect_{n}.png"), 4), (10 + (n - 1) * 80, gui.height + 20))
    return sheet


def sleep_shackles():
    kinds = ("pawn", "knight", "bishop", "rook", "queen", "king")
    sheet = Image.new("RGBA", (6 * 150 + 20, 520), BG)
    d = ImageDraw.Draw(sheet)
    for k, kind in enumerate(kinds):
        base = tex(f"entity/white_piece/white_{kind}.png")
        eyes = tex(f"entity/white_piece/white_{kind}_eyes.png")
        lids = tex(f"entity/white_piece/white_{kind}_sleep.png")
        bbox = eyes.getbbox()
        x0, y0, x1, y1 = bbox
        box = (max(0, x0 - 4), max(0, y0 - 4), min(base.width, x1 + 4), min(base.height, y1 + 4))
        awake = base.copy()
        awake.alpha_composite(eyes)
        asleep = base.copy()
        asleep.alpha_composite(lids)
        for j, img in enumerate((awake, asleep)):
            crop = img.crop(box)
            s = max(1, min(140 // crop.width, 100 // crop.height))
            sheet.alpha_composite(up(crop, s), (10 + k * 150, 20 + j * 110))
        d.text((10 + k * 150, 6), kind, fill=(230, 230, 230, 255))
        sheet.alpha_composite(up(tex(f"entity/piece/shackles/{kind}.png"), 1), (10 + k * 150, 250))
    sheet.alpha_composite(up(tex("entity/piece/shackle_chain.png"), 8), (10, 330))
    d.text((10, 236), "shackles (PieceArmorModel boots UV)", fill=(230, 230, 230, 255))
    return sheet


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, img in (("v9_items_blocks", items_blocks()), ("v9_king_gui", king_gui()),
                      ("v9_sleep_shackles", sleep_shackles())):
        path = os.path.join(OUT, name + ".png")
        img.save(path, optimize=True)
        print(path)


if __name__ == "__main__":
    main()
