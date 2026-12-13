"""v9 White King menu pages (ARCHITECTURE.md §59-§63): textures/gui/king_pages.png (256x200) and the intellect level
icons textures/gui/intellect_1.png .. intellect_5.png (16x16).

king_pages.png — same style as army_command.png (ebony panel, 8 px chessboard border, gold lines + studs). The whole
texture is the panel (blit (0,0)-(256,200)). Layout (x, y, w, h), also in LAYOUT:
  tabs          strip y=4 h=14 over the top border: five raised ivory-rimmed tabs 44x14 at
                x = 12, 59, 106, 153, 200 («Армия», «Комнаты», «Интеллект», «Карта», «Город»), each with a small
                gold lozenge at its left end (x+3); text goes from x+8. No active-tab sprite (the texture is exactly
                256x200): the screen marks the active tab, e.g. fill(x+1, 5, x+43, 17, 0x40FBE07C) or a 1 px gold
                underline at y=17.
  list          (12, 24, 110, 150) dark inset, gold frame; faint ruled rows every 12 px (12 rows: row k at
                y = 26 + 12k, height 12, text at x 16); scroll track (114, 26, 6, 146) at its right edge.
  detail        (130, 24, 114, 150) dark inset, gold frame; an icon well (134, 28, 18, 18) for the 16x16 intellect
                icon / piece glyph at (135, 29); title line (156, 30, 84, 10); ruled text lines from y = 50 every
                11 px. The «Карта» page can draw the 128x128 map scaled into (131, 25, 112, 148) (or 112x112 at
                (131, 37)).
  divider       gold dotted line at y = 176, x 12..243
  buttons       row y=178: four recessed wells 55x12 at x = 12, 71, 130, 189 (the screen puts vanilla buttons /
                text over them; one wider button may span two wells).
"""
from PIL import Image

from .pixel import hash3, hexc, mix, pick, ramp
from .v7_gui import EBONY, GOLD, IVORY, PANEL, W, H, _box, _frame, _well

TAB_X = [12, 59, 106, 153, 200]
BTN_X = [12, 71, 130, 189]
LAYOUT = {
    "panel": (0, 0, W, H),
    "list": (12, 24, 110, 150),
    "list_scroll": (114, 26, 6, 146),
    "detail": (130, 24, 114, 150),
    "detail_icon": (134, 28, 18, 18),
    "detail_title": (156, 30, 84, 10),
}
for _k, _x in enumerate(TAB_X):
    LAYOUT[f"tab_{_k}"] = (_x, 4, 44, 14)
for _k, _x in enumerate(BTN_X):
    LAYOUT[f"btn_{_k}"] = (_x, 178, 55, 12)


def _panel_and_border():
    img = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    for y in range(H):
        for x in range(W):
            if 8 <= x < W - 8 and 8 <= y < H - 8:
                sq = ((x - 8) // 24 + (y - 8) // 24) % 2
                v = 0.42 + (0.05 if sq else 0.0)
                dx, dy = (x - W / 2) / (W / 2), (y - H / 2) / (H / 2)
                v -= 0.12 * (dx * dx + dy * dy)
                v += (hash3(x, y, 1, 9301) - 0.5) * 0.06
                img.putpixel((x, y), pick(PANEL, v, x, y, 0.25))
                continue
            light = ((x // 8) + (y // 8)) % 2 == 0
            lx, ly = x % 8, y % 8
            edge = (0.18 if (lx == 0 or ly == 0) else 0) - (0.18 if (lx == 7 or ly == 7) else 0)
            if light:
                img.putpixel((x, y), pick(IVORY, 0.62 + edge + (hash3(x, y, 2, 9302) - 0.5) * 0.1, x, y, 0.2))
            else:
                img.putpixel((x, y), pick(EBONY, 0.45 + edge, x, y, 0.2))
    _frame(img, 0, 0, W, H, hexc("#030204"))
    _frame(img, 8, 8, W - 16, H - 16, GOLD[4])
    _frame(img, 9, 9, W - 18, H - 18, GOLD[1])
    for (cx, cy) in ((8, H - 9), (W - 9, H - 9)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                img.putpixel((cx + dx, cy + dy), GOLD[5] if dx == dy == 0 else GOLD[3])
    return img


def _inset(img, rect, seed):
    x, y, w, h = rect
    _frame(img, x - 1, y - 1, w + 2, h + 2, GOLD[2])
    _box(img, x, y, w, h, EBONY, 0.18, raised=False, depth=2, seed=seed)
    for cx, cy in ((x - 1, y - 1), (x + w, y - 1), (x - 1, y + h), (x + w, y + h)):
        img.putpixel((cx, cy), GOLD[5])


def _tab(img, rect, seed):
    x, y, w, h = rect
    # dark backing strip so the tab reads over the chessboard border
    _frame(img, x - 1, y - 1, w + 2, h + 2, hexc("#030204"))
    _frame(img, x, y, w, h, GOLD[3])
    _box(img, x + 1, y + 1, w - 2, h - 2, EBONY, 0.4, raised=True, depth=1, seed=seed)
    for xx in range(x + 1, x + w - 1):                 # ivory top lip
        img.putpixel((xx, y + 1), mix(IVORY[4], EBONY[4], 0.35))
    px, py = x + 3, y + h // 2                          # gold lozenge
    img.putpixel((px, py), GOLD[5])
    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        img.putpixel((px + dx, py + dy), GOLD[2])


def king_pages():
    img = _panel_and_border()
    for k in range(5):
        _tab(img, LAYOUT[f"tab_{k}"], 9310 + k)
    # list inset: ruled rows + scroll track
    _inset(img, LAYOUT["list"], 9320)
    lx, ly, lw, lh = LAYOUT["list"]
    for k in range(1, 12):
        yy = 26 + 12 * k - 1
        for xx in range(lx + 3, lx + lw - 10):
            if xx % 2 == 0:
                img.putpixel((xx, yy), mix(EBONY[3], GOLD[1], 0.35))
    sx, sy, sw, sh = LAYOUT["list_scroll"]
    _box(img, sx, sy, sw, sh, EBONY, 0.08, raised=False, depth=1, seed=9321)
    for yy in (sy, sy + sh - 1):
        for xx in range(sx, sx + sw):
            img.putpixel((xx, yy), GOLD[1])
    # detail inset: icon well, title plaque, ruled lines
    _inset(img, LAYOUT["detail"], 9330)
    _well(img, (135, 29, 16, 16), 9331)
    tx, ty, tw, th = LAYOUT["detail_title"]
    _box(img, tx, ty, tw, th, EBONY, 0.3, raised=True, depth=1, seed=9332)
    for xx in range(tx, tx + tw):
        img.putpixel((xx, ty + th), GOLD[2] if xx % 3 else GOLD[4])
    for k in range(11):
        yy = 50 + 11 * k + 9
        if yy >= 24 + 150 - 3:
            break
        for xx in range(134, 240):
            if xx % 2 == 0:
                img.putpixel((xx, yy), mix(EBONY[3], GOLD[1], 0.3))
    # divider + buttons
    for x in range(12, 244):
        img.putpixel((x, 176), GOLD[1] if x % 4 else GOLD[3])
    for x in (127, 128):
        for dy in (-1, 0, 1):
            img.putpixel((x, 176 + dy), GOLD[5] if dy == 0 else GOLD[2])
    for k in range(4):
        _well(img, LAYOUT[f"btn_{k}"], 9340 + k)
    return img


# ------------------------------------------------------------------------------------------ intellect icons

# per level: brain palette (dark -> light), outline, star count, glow
BRAIN = {
    1: ramp("#5a4a50", "#7d6870", "#a08a92", "#bfaab1"),
    2: ramp("#7a3c52", "#a8566f", "#cf7c95", "#eba7b9"),
    3: ramp("#8a3456", "#b94d77", "#e0789d", "#ffadc8"),
    4: ramp("#4f3a8a", "#7458b8", "#9c80e0", "#cbb6ff"),
    5: ramp("#7a540e", "#d2a12c", "#fbe07c", "#fff4c4"),
}
# 14 x 11 brain (side view, front to the left): h highlight, # tissue, d sulcus, stem at the bottom right
BRAIN_MAP = [
    "....hhh.hhh...",
    "..hh##hdh##h..",
    ".h#dd##d#dd##.",
    ".##d####d##d#.",
    "h#d##dd#d#d###",
    "###dd##d##dd##",
    "##d###dd#d###d",
    ".#d#d##d##d##.",
    ".##dd###d#dd#.",
    "..###d##d###..",
    "......#d##....",
]
STAR = [hexc("#a8781a"), hexc("#ecc449"), hexc("#fff4c4")]


def intellect_icon(level):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pal = BRAIN[level]
    out = hexc("#1a1206") if level == 5 else hexc("#1c1418")
    for j, row in enumerate(BRAIN_MAP):
        for i, ch in enumerate(row):
            if ch == ".":
                continue
            x, y = 1 + i, 4 + j
            if ch == "h":
                c = pal[3]
            elif ch == "d":
                c = pal[0]
            else:
                c = pal[2] if j < 6 else pal[1]
                if (x + y) % 5 == 0 and j < 8:
                    c = mix(c, pal[3], 0.5)
            img.putpixel((x, y), c)
    # outline
    src = img.copy()
    for y in range(16):
        for x in range(16):
            if src.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 16 and 0 <= ny < 16 and src.getpixel((nx, ny))[3]:
                    img.putpixel((x, y), out)
                    break
    # stars across the top (one per level), plus-shaped
    xs = {1: [7], 2: [4, 11], 3: [2, 7, 12], 4: [1, 5, 10, 14], 5: [1, 4, 7, 10, 13]}[level]
    for i, sx in enumerate(xs):
        sy = 1 if level < 5 or i % 2 == 0 else 2
        img.putpixel((sx, sy), STAR[2])
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            px, py = sx + dx, sy + dy
            if 0 <= px < 16 and 0 <= py < 16 and not img.getpixel((px, py))[3]:
                img.putpixel((px, py), STAR[1] if level >= 4 else STAR[0])
    if level == 5:                                     # radiant sparkles beside the golden brain
        for (x, y) in ((0, 7), (15, 7), (0, 11), (15, 11)):
            if not img.getpixel((x, y))[3]:
                img.putpixel((x, y), STAR[1])
    return img


def generate():
    out = {"textures/gui/king_pages.png": king_pages()}
    for lvl in range(1, 6):
        out[f"textures/gui/intellect_{lvl}.png"] = intellect_icon(lvl)
    return out
