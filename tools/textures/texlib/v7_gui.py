"""v7 army command GUI (ARCHITECTURE.md §47/§48): textures/gui/army_command.png, 256x200.

The whole texture is the panel (blit (0,0)-(256,200)). Layout (x, y, w, h), also in LAYOUT for the preview:
  border        8 px chessboard band (ivory / ebony 8x8 squares) with a gold inner line; the inner area is
                (8, 8)-(248, 192)
  crown         (116, 1, 24, 16)  gold crown breaking through the top border
  header        (64, 14, 128, 16) dark plaque under the crown for the title text
  piece_slots   six 20x20 recessed wells at y=34, x = 23, 61, 99, 137, 175, 213 (pawn, knight, bishop, rook,
                queen, king), each with an engraved ivory silhouette; counts go in (x, 56, 20, 9) under each
  status        (16, 68, 224, 36) dark inset for 3-4 text lines (order, base, pickaxes/swords, raid status)
  buttons       recessed wells 72x20: FOLLOW (16,110) STAY (92,110) GUARD (168,110)
                                     MINE (16,134)   RAID (92,134) CANCEL (168,134)
  raid targets  wells 110x18: raid_castle (16,160) raid_village (130,160)
  hint          (16, 181, 224, 9) text line for hints («Дайте фигурам кирки» ...)
The screen draws vanilla buttons (or text) on top of the wells.
"""
from PIL import Image

from .pixel import hash3, hexc, mix, pick, ramp

W, H = 256, 200
SLOT = 20
PANEL = ramp("#09080c", "#100e14", "#17141c", "#1f1b25", "#29242f", "#342e3c", "#433b4c")
IVORY = ramp("#7d7464", "#988f7c", "#b2a993", "#c9c1aa", "#ddd6c0", "#ebe5d2", "#f7f3e7")
EBONY = ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a")
GOLD = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4")
RUBY = hexc("#c0182a")

SLOT_X = [23, 61, 99, 137, 175, 213]
SLOT_Y = 34
LAYOUT = {
    "panel": (0, 0, W, H),
    "inner": (8, 8, 240, 184),
    "crown": (116, 1, 24, 16),
    "header": (64, 14, 128, 16),
    "piece_slots": ([(x, SLOT_Y) for x in SLOT_X], None, None, None),
    "status": (16, 68, 224, 36),
    "btn_follow": (16, 110, 72, 20),
    "btn_stay": (92, 110, 72, 20),
    "btn_guard": (168, 110, 72, 20),
    "btn_mine": (16, 134, 72, 20),
    "btn_raid": (92, 134, 72, 20),
    "btn_cancel": (168, 134, 72, 20),
    "raid_castle": (16, 160, 110, 18),
    "raid_village": (130, 160, 110, 18),
    "hint": (16, 181, 224, 9),
}
for _i, _x in enumerate(SLOT_X):
    LAYOUT[f"count_{_i}"] = (_x, 56, 20, 9)

# 12x16 engraved piece silhouettes (pawn .. king), '#' = ivory, '+' = gold
SILHOUETTES = {
    "pawn": ["............", "............", ".....##.....", "....####....", "....####....", ".....##.....",
             "....####....", ".....##.....", ".....##.....", "....####....", "....####....", "...######...",
             "..########..", "..++++++++..", "............", "............"],
    "knight": ["............", "......#.....", ".....###....", "....#####...", "...######...", "..###.###...",
               "..##..####..", "......####..", ".....####...", ".....####...", "....#####...", "....#####...",
               "...#######..", "..########..", "..++++++++..", "............"],
    "bishop": [".....+......", ".....##.....", "....####....", "....#.##....", "....##.#....", "....####....",
               ".....##.....", "....####....", ".....##.....", ".....##.....", "....####....", "....####....",
               "...######...", "..########..", "..++++++++..", "............"],
    "rook": ["............", "..#.##.##.#.", "..########..", "..########..", "...######...", "...######...",
             "...######...", "...######...", "...######...", "...######...", "...######...", "..########..",
             "..########..", ".##########.", ".++++++++++.", "............"],
    "queen": ["..+..+..+...", "..+.+++.+...", "..+++++++...", "...#####....", "....###.....", "....###.....",
              "....###.....", "....###.....", "....###.....", "...#####....", "....###.....", "...#####....",
              "..#######...", "..########..", "..++++++++..", "............"],
    "king": [".....+......", "....+++.....", ".....+......", "...#####....", "...#####....", "....###.....",
             "....###.....", "....###.....", "....###.....", "...#####....", "....###.....", "...#####....",
             "..#######...", "..########..", "..++++++++..", "............"],
}
KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]


def _box(img, x0, y0, w, h, pal, v, raised, depth=2, seed=0):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            dx0, dy0, dx1, dy1 = x - x0, y - y0, x0 + w - 1 - x, y0 + h - 1 - y
            edge = min(dx0, dy0, dx1, dy1)
            vv = v
            if edge < depth:
                lit = dx0 == edge or dy0 == edge
                vv += (0.2 if lit else -0.2) * (1 if raised else -1)
            vv += (hash3(x, y, 7, seed) - 0.5) * 0.05
            img.putpixel((x, y), pick(pal, vv, x, y, dither=0.2))


def _frame(img, x0, y0, w, h, col):
    for x in range(x0, x0 + w):
        img.putpixel((x, y0), col)
        img.putpixel((x, y0 + h - 1), col)
    for y in range(y0, y0 + h):
        img.putpixel((x0, y), col)
        img.putpixel((x0 + w - 1, y), col)


def _well(img, rect, seed):
    x, y, w, h = rect
    _frame(img, x - 1, y - 1, w + 2, h + 2, GOLD[1])
    _box(img, x, y, w, h, EBONY, 0.32, raised=False, depth=2, seed=seed)


def frame(header=None):
    """The shared command-panel frame (also used by v8 base_command.png): ebony panel, chessboard border, gold
    lines + corner studs, the title plaque at `header` (x, y, w, h) and the crown breaking the top border."""
    img = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    # inner panel: dark ebony with a faint large checker (24 px) and a subtle vignette
    for y in range(H):
        for x in range(W):
            sq = ((x - 8) // 24 + (y - 8) // 24) % 2
            v = 0.42 + (0.05 if sq else 0.0)
            dx, dy = (x - W / 2) / (W / 2), (y - H / 2) / (H / 2)
            v -= 0.12 * (dx * dx + dy * dy)
            v += (hash3(x, y, 1, 901) - 0.5) * 0.06
            img.putpixel((x, y), pick(PANEL, v, x, y, 0.25))
    # chessboard border, 8 px squares
    for y in range(H):
        for x in range(W):
            if 8 <= x < W - 8 and 8 <= y < H - 8:
                continue
            light = ((x // 8) + (y // 8)) % 2 == 0
            lx, ly = x % 8, y % 8
            if light:
                v = 0.62 + (0.18 if (lx == 0 or ly == 0) else 0) - (0.18 if (lx == 7 or ly == 7) else 0)
                img.putpixel((x, y), pick(IVORY, v + (hash3(x, y, 2, 902) - 0.5) * 0.1, x, y, 0.2))
            else:
                v = 0.45 + (0.18 if (lx == 0 or ly == 0) else 0) - (0.18 if (lx == 7 or ly == 7) else 0)
                img.putpixel((x, y), pick(EBONY, v, x, y, 0.2))
    _frame(img, 0, 0, W, H, hexc("#030204"))
    _frame(img, 8, 8, W - 16, H - 16, GOLD[4])
    _frame(img, 9, 9, W - 18, H - 18, GOLD[1])
    # gold corner studs
    for (cx, cy) in ((8, 8), (W - 9, 8), (8, H - 9), (W - 9, H - 9)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                img.putpixel((cx + dx, cy + dy), GOLD[5] if dx == dy == 0 else GOLD[3])
    # header plaque
    hx, hy, hw, hh = header or LAYOUT["header"]
    _frame(img, hx - 1, hy - 1, hw + 2, hh + 2, GOLD[4])
    _box(img, hx, hy, hw, hh, EBONY, 0.38, raised=True, depth=1, seed=903)
    for k in range(6):                                           # little gold diamonds at the plaque ends
        for (px, py) in ((hx + 3, hy + hh // 2), (hx + hw - 4, hy + hh // 2)):
            img.putpixel((px, py), GOLD[5])
            img.putpixel((px - 1, py), GOLD[2])
            img.putpixel((px + 1, py), GOLD[2])
            img.putpixel((px, py - 1), GOLD[2])
            img.putpixel((px, py + 1), GOLD[2])
    # crown (24x16) breaking the top border
    crown = [
        "..........o..o..........",
        "..o......oYo.oYo......o.",
        ".oYo.....oYo.oYo.....oYo",
        ".oYYo...oYYYoYYYo...oYYo",
        ".oYYYo.oYYYYYYYYYo.oYYYo",
        ".oYYYYoYYYYYYYYYYYoYYYYo",
        ".oYYYYYYYYYYYYYYYYYYYYYo",
        ".oYYYYYYYYYRRYYYYYYYYYYo",
        ".oYYYYYYYYRRRRYYYYYYYYYo",
        ".oYYYYYYYYYRRYYYYYYYYYYo",
        ".oZZZZZZZZZZZZZZZZZZZZZo",
        ".oyyIyyyyyIyyyyyIyyyyyyo",
        ".oyyyyyyyyyyyyyyyyyyyyyo",
        ".ooooooooooooooooooooooo",
        "........................",
        "........................",
    ]
    cx0, cy0 = LAYOUT["crown"][0], LAYOUT["crown"][1]
    for y, row in enumerate(crown):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "o":
                c = hexc("#1a1206")
            elif ch == "Y":
                v = 0.55 + 0.35 * (1 - y / 10.0) - 0.15 * (x / 24.0)
                c = pick(GOLD, v, x, y, 0.25)
            elif ch == "Z":
                c = GOLD[6]
            elif ch == "y":
                c = GOLD[2]
            elif ch == "R":
                c = RUBY if (x + y) % 3 else hexc("#ff6a72")
            else:
                c = IVORY[6]
            img.putpixel((cx0 + x, cy0 + y), c)
    return img


def army_command():
    img = frame()
    # piece slots + engraved silhouettes + count tags
    for i, x in enumerate(SLOT_X):
        _well(img, (x, SLOT_Y, SLOT, SLOT), 910 + i)
        sil = SILHOUETTES[KINDS[i]]
        for sy, row in enumerate(sil):
            for sx, ch in enumerate(row):
                if ch == "#":
                    img.putpixel((x + 4 + sx, SLOT_Y + 2 + sy), mix(IVORY[3], EBONY[3], 0.45))
                elif ch == "+":
                    img.putpixel((x + 4 + sx, SLOT_Y + 2 + sy), GOLD[2])
        cx, cy, cw, ch_ = LAYOUT[f"count_{i}"]
        _box(img, cx, cy, cw, ch_, EBONY, 0.22, raised=False, depth=1, seed=920 + i)
    # status inset
    sx, sy, sw, sh = LAYOUT["status"]
    _frame(img, sx - 1, sy - 1, sw + 2, sh + 2, GOLD[2])
    _box(img, sx, sy, sw, sh, EBONY, 0.18, raised=False, depth=2, seed=930)
    # buttons and raid targets
    for k, name in enumerate(("btn_follow", "btn_stay", "btn_guard", "btn_mine", "btn_raid", "btn_cancel",
                              "raid_castle", "raid_village")):
        _well(img, LAYOUT[name], 940 + k)
    # divider between orders and raid targets with a small gold "vs" lozenge
    for x in range(16, 240):
        img.putpixel((x, 157), GOLD[1] if x % 4 else GOLD[3])
    hx, hy, hw, hh = LAYOUT["hint"]
    _box(img, hx, hy, hw, hh, PANEL, 0.25, raised=False, depth=1, seed=950)
    return img


def generate():
    return {"textures/gui/army_command.png": army_command()}
