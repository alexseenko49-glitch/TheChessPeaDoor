"""Second half of preview_v7.py: white army, blocks, items, GUI sheets (see preview_v7.py)."""
import io
import math
import os
import zipfile

import numpy as np
from PIL import Image, ImageDraw

from preview_v7 import BG, NIGHT_BG, OUT, TEX, label, load, stack, title_bar
from texlib import rig

JAR = os.path.expanduser("~/.gradle/caches/fabric-loom/1.21.11/minecraft-client.jar")
KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]
MODEL = {k: k.capitalize() + "Model" for k in KINDS}
SCALE = {"pawn": 9, "knight": 7, "bishop": 6, "rook": 6, "queen": 5, "king": 5}


def vanilla(rel):
    try:
        with zipfile.ZipFile(JAR) as z:
            return Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + rel))).convert("RGBA")
    except (OSError, KeyError):
        return None


def white_army():
    rows = []
    sword, pick_ = vanilla("item/iron_sword.png"), vanilla("item/diamond_pickaxe.png")
    for kind in KINDS:
        r = rig.parse(MODEL[kind])
        s = SCALE[kind]
        black = load(f"entity/piece/{kind}.png")
        white = load(f"entity/white_piece/white_{kind}.png")
        tamed = load(f"entity/white_piece/white_{kind}_tamed.png")
        eyes = load(f"entity/white_piece/white_{kind}_eyes.png")
        glow = load(f"entity/white_piece/white_{kind}_glow.png")
        if white is None:
            return
        cells = [label(r.render([(black, "base"), (load(f"entity/piece/{kind}_eyes.png"), "emissive")], yaw=30,
                                pitch=12, scale=s, bg=BG), "black"),
                 label(r.render([(white, "base"), (eyes, "emissive")], yaw=30, pitch=12, scale=s, bg=BG), "white"),
                 label(r.render([(white, "base"), (eyes, "emissive")], yaw=160, pitch=12, scale=s, bg=BG), "back")]
        tc = r.render([(tamed, "base"), (eyes, "emissive")], yaw=30, pitch=12, scale=s, bg=BG)
        item = sword if kind in ("knight", "rook", "king", "pawn") else pick_
        if item is not None:
            it = item.resize((16 * s // 2 + 16, 16 * s // 2 + 16), Image.NEAREST)
            tc.alpha_composite(it, (max(0, tc.width - it.width - 2), tc.height // 2 - it.height // 2))
        cells.append(label(tc, "tamed + item"))
        cells.append(label(r.render([(white, "base"), (eyes, "emissive"), (glow, "emissive")], yaw=30, pitch=12,
                                    scale=s, night=0.3, bg=NIGHT_BG), "night, glow"))
        row = rig.sheet(cells, pad=6, bg=(10, 10, 14, 255))
        rows.append(stack([title_bar(f"white_{kind}", row.width), row]))
    out = stack([title_bar("TheChessPeaDoor v7 - the White Army", max(r.width for r in rows),
                           "ivory marble + gold; tamed = gold collar / crest; held pickaxe/sword floats at the right side")]
                + rows)
    path = os.path.join(OUT, "v7_white_army.png")
    out.save(path)
    print(path)


# ------------------------------------------------------------------------------------------- blocks

def _iso_cube(top, left, right, size=64):
    """Isometric block from three 16x16 face images."""
    w = size
    out = Image.new("RGBA", (w, w), (0, 0, 0, 0))
    h = w // 4

    def warp(img, coeffs, shade):
        img = img.convert("RGBA")
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] *= shade
        img = Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGBA")
        return img.transform((w, w), Image.AFFINE, coeffs, Image.NEAREST)

    # top: map unit square to rhombus (w/2,0),(w,h),(w/2,2h),(0,h)
    s = 16.0
    # inverse affine: out(x,y) -> tex(u,v)
    def inv(ax, ay, bx, by, ox, oy):
        m = np.array([[ax, bx], [ay, by]], dtype=np.float64) / s
        mi = np.linalg.inv(m)
        return (mi[0, 0], mi[0, 1], -(mi[0, 0] * ox + mi[0, 1] * oy), mi[1, 0], mi[1, 1], -(mi[1, 0] * ox + mi[1, 1] * oy))

    t = warp(top, inv(w / 2, h, -w / 2, h, w / 2, 0), 1.0)
    l = warp(left, inv(w / 2, h, 0, 2 * h, 0, h), 0.72)
    r_ = warp(right, inv(w / 2, -h, 0, 2 * h, w / 2, 2 * h), 0.86)
    out.alpha_composite(l)
    out.alpha_composite(r_)
    out.alpha_composite(t)
    return out


def blocks():
    b = lambda n: load(f"block/{n}.png")  # noqa: E731
    cells = []
    for name in ("black_bricks", "cracked_black_bricks", "ivory_bricks"):
        img = b(name)
        if img is None:
            return
        cells.append(label(_pad(_iso_cube(img, img, img, 96), 110), name))
        cells.append(label(_pad(img.resize((96, 96), Image.NEAREST), 110), ""))
    altar_top, altar_side, altar_lit = b("trian_altar_top"), b("trian_altar_side"), b("trian_altar_top_lit")
    cells.append(label(_pad(_iso_cube(altar_top, altar_side, altar_side, 96), 110), "trian_altar"))
    lit = altar_top.copy()
    lit.alpha_composite(altar_lit)
    cells.append(label(_pad(_iso_cube(lit, altar_side, altar_side, 96), 110, NIGHT_BG), "altar lit"))
    cells.append(label(_pad(b("trian_lantern").resize((96, 96), Image.NEAREST), 110, NIGHT_BG), "trian_lantern"))
    for age in range(4):
        cells.append(label(_pad(b(f"chess_berry_bush_stage{age}").resize((96, 96), Image.NEAREST), 110),
                           f"bush age={age}"))
    row = rig.sheet(cells, pad=6, bg=(10, 10, 14, 255), cols=8)
    out = stack([title_bar("TheChessPeaDoor v7 - blocks", row.width,
                           "bricks (+ stairs/slab/wall use the same faces), Trian altar (lit = emissive triangle), "
                           "Trian lantern, chess berry bush 4 ages"), row])
    path = os.path.join(OUT, "v7_blocks.png")
    out.save(path)
    print(path)


def _pad(img, size, bg=BG):
    out = Image.new("RGBA", (size, size), bg)
    out.alpha_composite(img, ((size - img.width) // 2, (size - img.height) // 2))
    return out


# ------------------------------------------------------------------------------------------- items

ITEMS = ["chess_berries", "raw_checker_pork", "cooked_checker_pork", "raw_ebony_chicken", "cooked_ebony_chicken",
         "ebony_egg", "ebony_omelette", "chess_berry_pie", "checker_hide", "trian_shard", "trian_tonic",
         "trian_compass_00", "trian_compass_08", "trian_compass_16", "trian_compass_24", "black_crown"]
EGGS = ["black_sentinel", "checker_wraith", "trian_hunter", "trigon", "checker_boar", "ebony_hen", "chess_citizen",
        "rook_guard", "white_pawn", "white_knight", "white_bishop", "white_rook", "white_queen", "white_king"]


def items():
    cells = []
    for name in ITEMS + [e + "_spawn_egg" for e in EGGS]:
        img = load(f"item/{name}.png")
        if img is None:
            continue
        cell = Image.new("RGBA", (88, 88), BG)
        cell.alpha_composite(img.resize((64, 64), Image.NEAREST), (12, 16))
        ImageDraw.Draw(cell).text((3, 2), name.replace("_spawn_egg", " egg")[:15], fill=(225, 220, 205, 255))
        cells.append(cell)
    row = rig.sheet(cells, pad=4, bg=(10, 10, 14, 255), cols=10)
    out = stack([title_bar("TheChessPeaDoor v7 - items (4x)", row.width,
                           "food, Trian items (compass: 4 of its 32 needle frames), the Black Crown trophy, spawn eggs"),
                 row])
    path = os.path.join(OUT, "v7_items.png")
    out.save(path)
    print(path)


# ------------------------------------------------------------------------------------------- gui

def gui():
    from texlib import v7_gui
    img = load("gui/army_command.png")
    if img is None:
        return
    big = img.resize((img.width * 2, img.height * 2), Image.NEAREST)
    bg = Image.new("RGBA", big.size, (40, 40, 48, 255))
    bg.alpha_composite(big)
    d = ImageDraw.Draw(bg)
    for name, (x, y, w, h) in v7_gui.LAYOUT.items():
        if isinstance(x, list):
            continue
        d.rectangle((x * 2, y * 2, (x + w) * 2 - 1, (y + h) * 2 - 1), outline=(255, 60, 200, 255))
    for (x, y) in v7_gui.LAYOUT["piece_slots"][0]:
        s = v7_gui.SLOT
        d.rectangle((x * 2, y * 2, (x + s) * 2 - 1, (y + s) * 2 - 1), outline=(60, 255, 200, 255))
    clean = Image.new("RGBA", big.size, (40, 40, 48, 255))
    clean.alpha_composite(big)
    out = rig.sheet([clean, bg], pad=10, bg=(10, 10, 14, 255))
    out = stack([title_bar("army_command.png (2x): as drawn / layout rectangles", out.width), out])
    path = os.path.join(OUT, "v7_army_gui.png")
    out.save(path)
    print(path)
