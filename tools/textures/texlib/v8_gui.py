"""v8 base command GUI (ARCHITECTURE.md §51/§57): textures/gui/base_command.png, 256x200.

Same frame as army_command.png (texlib/v7_gui.frame: chessboard border, gold lines, crown, title plaque). The whole
texture is the panel (blit (0,0)-(256,200)). Layout (x, y, w, h), also in LAYOUT for the preview / the screen:
  inner          (8, 8, 240, 184)      area inside the border
  crown          (116, 1, 24, 16)      gold crown breaking the top border
  header         (64, 14, 128, 16)     title plaque («База» / «Замок теперь ваш!» ...)
  materials      (16, 36, 110, 58)     dark inset, gold frame: three material rows, each an engraved icon well
                                       + a text line:
      mat_icon_0 (20, 40, 12, 12)  white stone (ivory brick)   mat_text_0 (36, 42, 86, 9)
      mat_icon_1 (20, 57, 12, 12)  planks                      mat_text_1 (36, 59, 86, 9)
      mat_icon_2 (20, 74, 12, 12)  glass                       mat_text_2 (36, 76, 86, 9)
  status         (130, 36, 110, 58)    dark inset, gold frame: four status lines with small engraved glyphs
      st_icon_k  (134, 40 + 13k, 9, 9)   flag (base), hammer (builders), house (houses), castle (territory)
      st_text_k  (146, 40 + 13k, 90, 9)  k = 0..3
  progress       (16, 100, 224, 12)    progress bar track (gold frame, recessed); the fill goes in
  progress_fill  (18, 102, 220, 8)     the inner channel (Code fills 0..220 px, suggested gradient
                                       #a8781a -> #fbe07c with a #fff4c4 top line); ticks every 22 px (10 %)
  buttons        recessed wells 110x20: btn_make_base (16,120)  btn_rebuild (130,120)
                                        btn_build_house (16,144) btn_cancel (130,144)
  divider        gold dotted line at y = 169, x 16..239
  hint           (16, 176, 224, 12)    text line («Нужно белого камня: N» ...)
The screen draws vanilla buttons (or text) on top of the wells.
"""
from PIL import Image

from . import v7_gui
from .pixel import hexc, mix, pick
from .v7_gui import EBONY, GOLD, IVORY, PANEL, W, H, _box, _frame, _well

LAYOUT = {
    "panel": (0, 0, W, H),
    "inner": (8, 8, 240, 184),
    "crown": (116, 1, 24, 16),
    "header": (64, 14, 128, 16),
    "materials": (16, 36, 110, 58),
    "status": (130, 36, 110, 58),
    "progress": (16, 100, 224, 12),
    "progress_fill": (18, 102, 220, 8),
    "btn_make_base": (16, 120, 110, 20),
    "btn_rebuild": (130, 120, 110, 20),
    "btn_build_house": (16, 144, 110, 20),
    "btn_cancel": (130, 144, 110, 20),
    "hint": (16, 176, 224, 12),
}
for _k in range(3):
    LAYOUT[f"mat_icon_{_k}"] = (20, 40 + 17 * _k, 12, 12)
    LAYOUT[f"mat_text_{_k}"] = (36, 42 + 17 * _k, 86, 9)
for _k in range(4):
    LAYOUT[f"st_icon_{_k}"] = (134, 40 + 13 * _k, 9, 9)
    LAYOUT[f"st_text_{_k}"] = (146, 40 + 13 * _k, 90, 9)

# 10x10 engraved material icons: '#' ivory, '+' gold, 'd' dark line, 'b' plank brown, 'g' glass blue
MAT_ICONS = [
    # ivory bricks
    ["##########", "#####d####", "#####d####", "dddddddddd", "##d#######", "##d#######", "dddddddddd",
     "######d###", "######d###", "##########"],
    # planks
    ["bbbbbbbbbb", "bbbbdbbbbb", "dddddddddd", "bbbbbbbdbb", "bbbbbbbbbb", "dddddddddd", "bdbbbbbbbb",
     "bbbbbbbbbb", "dddddddddd", "bbbbbdbbbb"],
    # glass pane
    ["dddddddddd", "dggggggggd", "dg+ggggggd", "dgg+gggggd", "dggggggggd", "dggggg+ggd", "dgggggg+gd",
     "dggggggggd", "dggggggggd", "dddddddddd"],
]
# 7x7 status glyphs
ST_ICONS = [
    # flag (base)
    ["#+++++.", "#++++..", "#+++++.", "#......", "#......", "#......", "###...."],
    # hammer (builders)
    [".+++++.", ".+++++.", "...#...", "...#...", "...#...", "...#...", "...#..."],
    # house
    ["...#...", "..###..", ".#####.", "#######", ".#+.#+.", ".#..##.", ".#..##."],
    # castle (territory)
    ["#.#.#.#", "#######", ".#####.", ".##+##.", ".#####.", ".##.##.", "#######"],
]
GLASS = hexc("#7fb6d9")
PLANK = hexc("#8a6a44")


def _engrave(img, x0, y0, rows):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "#":
                c = mix(IVORY[4], EBONY[3], 0.35)
            elif ch == "+":
                c = GOLD[4]
            elif ch == "d":
                c = EBONY[1]
            elif ch == "b":
                c = mix(PLANK, EBONY[3], 0.25)
            else:
                c = mix(GLASS, EBONY[3], 0.35)
            img.putpixel((x0 + x, y0 + y), c)


def base_command():
    img = v7_gui.frame(LAYOUT["header"])
    # little ivory turrets flanking the title plaque (base / castle motif)
    turret = ["#.#.#", "#####", ".###.", ".#+#.", ".###.", ".###.", "#####"]
    for tx in (50, 201):
        _engrave(img, tx, 17, turret)
    # materials + status insets
    for name, seed in (("materials", 960), ("status", 961)):
        x, y, w, h = LAYOUT[name]
        _frame(img, x - 1, y - 1, w + 2, h + 2, GOLD[2])
        _box(img, x, y, w, h, EBONY, 0.18, raised=False, depth=2, seed=seed)
        for cx, cy in ((x - 1, y - 1), (x + w, y - 1), (x - 1, y + h), (x + w, y + h)):
            img.putpixel((cx, cy), GOLD[5])
    for k in range(3):
        x, y, w, h = LAYOUT[f"mat_icon_{k}"]
        _frame(img, x - 1, y - 1, w + 2, h + 2, GOLD[1])
        _box(img, x, y, w, h, EBONY, 0.3, raised=False, depth=1, seed=962 + k)
        _engrave(img, x + 1, y + 1, MAT_ICONS[k])
        tx, ty, tw, th = LAYOUT[f"mat_text_{k}"]
        for xx in range(tx, tx + tw):                      # faint ruled line under each text row
            if xx % 2 == 0:
                img.putpixel((xx, ty + th), mix(EBONY[3], GOLD[1], 0.4))
    for k in range(4):
        x, y, w, h = LAYOUT[f"st_icon_{k}"]
        _engrave(img, x + 1, y + 1, ST_ICONS[k])
        tx, ty, tw, th = LAYOUT[f"st_text_{k}"]
        for xx in range(tx, tx + tw):
            if xx % 2 == 0:
                img.putpixel((xx, ty + th), mix(EBONY[3], GOLD[1], 0.4))
    # progress track: gold frame, recessed channel, tick marks every 10 %
    px, py, pw, ph = LAYOUT["progress"]
    _frame(img, px - 1, py - 1, pw + 2, ph + 2, GOLD[1])
    _frame(img, px, py, pw, ph, GOLD[4])
    _box(img, px + 1, py + 1, pw - 2, ph - 2, EBONY, 0.12, raised=False, depth=1, seed=966)
    fx, fy, fw, fh = LAYOUT["progress_fill"]
    for k in range(1, 10):
        x = fx + k * fw // 10
        img.putpixel((x, fy - 1), GOLD[5])
        img.putpixel((x, fy + fh), GOLD[5])
        img.putpixel((x, fy), mix(EBONY[3], GOLD[2], 0.5))
    for cx in (px - 2, px + pw + 1):                        # end caps
        for dy in range(ph):
            img.putpixel((cx, py + dy), GOLD[3] if 2 < dy < ph - 3 else GOLD[1])
    # buttons
    for k, name in enumerate(("btn_make_base", "btn_rebuild", "btn_build_house", "btn_cancel")):
        _well(img, LAYOUT[name], 970 + k)
    # divider + hint
    for x in range(16, 240):
        img.putpixel((x, 169), GOLD[1] if x % 4 else GOLD[3])
    for x in (127, 128):                                    # little lozenge in the middle of the divider
        for dy in (-1, 0, 1):
            img.putpixel((x, 169 + dy), GOLD[5] if dy == 0 else GOLD[2])
    hx, hy, hw, hh = LAYOUT["hint"]
    _box(img, hx, hy, hw, hh, PANEL, 0.25, raised=False, depth=1, seed=975)
    return img


def generate():
    return {"textures/gui/base_command.png": base_command()}
