"""v2 GUI textures (ARCHITECTURE §11 / §16 / §17).

gui/chess/grades.png  176x16: 11 round 16x16 move-grade badges in MoveGrade order; plain shaded discs with
                      a dark outline and no text (the screen draws the symbol on top with the font).
gui/keypad.png        256x256: the staff-door keypad. Panel (0,0)-(176,200) with the LCD window at
                      (24,16) 128x28 and recessed key wells under the 40x28 buttons (rows y = 56, 92, 128,
                      164; columns x = 20, 68, 116); button sprites normal (0,208) and hover (40,208).
"""
import math

from PIL import Image

from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

GRADES = [
    ("ALIEN", "#0B6B2E"),
    ("TOTAL_ANNIHILATION", "#FF5FC8"),
    ("NETHERITE", "#3B1F4A"),
    ("BRILLIANT", "#4FD8FF"),
    ("GREAT", "#1F4FB5"),
    ("INTERESTING", "#5DBB3F"),
    ("WEAK", "#8B5A2B"),
    ("MISSED_WIN", "#F2607A"),
    ("BLUNDER", "#E02020"),
    ("WORST", "#8E2BD6"),
    ("UNCERTAIN", None),   # split: red | light blue
]
SPLIT = ("#E02020", "#4FD8FF")
BLACK = (0, 0, 0, 255)
WHITE = (255, 255, 255, 255)


def _badge(color_left, color_right):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            # 4x4 supersampled coverage for a soft round edge
            inside = rim = 0
            for sy in range(4):
                for sx in range(4):
                    d = math.hypot(x + (sx + 0.5) / 4 - 8.0, y + (sy + 0.5) / 4 - 8.0)
                    if d <= 7.75:
                        inside += 1
                        if d > 6.6:
                            rim += 1
            if not inside:
                continue
            base = hexc(color_left if x < 8 else color_right)
            d = math.hypot(x - cx, y - cy)
            # soft dome shading: light from the upper left, darker lower right
            light = ((cx - x) + (cy - y)) / 15.0
            col = mix(base, WHITE, clamp(light * 0.35)) if light > 0 else mix(base, BLACK, clamp(-light * 0.4))
            # small specular highlight
            if math.hypot(x - 5.0, y - 4.5) < 1.6:
                col = mix(col, WHITE, 0.45)
            if rim / inside > 0.5:
                col = mix(base, BLACK, 0.68)
            elif d > 5.8:
                col = mix(col, BLACK, 0.15)
            img.putpixel((x, y), col[:3] + (int(255 * inside / 16),))
    if color_left != color_right:
        for y in range(2, 14):
            img.putpixel((8, y), mix(img.getpixel((8, y)), BLACK, 0.4))
    return img


def grades():
    sheet = Image.new("RGBA", (176, 16), (0, 0, 0, 0))
    for i, (_, col) in enumerate(GRADES):
        left, right = (col, col) if col else SPLIT
        sheet.alpha_composite(_badge(left, right), (16 * i, 0))
    return sheet


# ------------------------------------------------------------------------------- keypad

PANEL = ramp("#0c0d10", "#15171b", "#1e2126", "#282c32", "#33383f", "#40464e", "#505761", "#666e79", "#8a93a0")
LCD = ramp("#020a04", "#04140a", "#082212", "#0e341c", "#174c2a")
KEY = ramp("#16181c", "#23262c", "#30343b", "#3e434b", "#4e545d", "#626973", "#7c8590", "#a3acb8")
KEY_HOVER_TINT = hexc("#5affa0")

PANEL_W, PANEL_H = 176, 200
DISPLAY = (24, 16, 128, 28)
BUTTON_W, BUTTON_H = 40, 28
BUTTON_X = (20, 68, 116)
BUTTON_Y = (56, 92, 128, 164)


def _bevel_box(img, x0, y0, w, h, pal, v, raised=True, depth=2):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            dx0, dy0, dx1, dy1 = x - x0, y - y0, x0 + w - 1 - x, y0 + h - 1 - y
            edge = min(dx0, dy0, dx1, dy1)
            vv = v
            if edge < depth:
                lit = dx0 == edge or dy0 == edge
                vv += (0.22 if lit else -0.22) * (1 if raised else -1)
            vv += (hash3(x, y, 7, 801) - 0.5) * 0.05
            img.putpixel((x, y), pick(pal, vv, x, y, dither=0.2))


def _key(hover):
    img = Image.new("RGBA", (BUTTON_W, BUTTON_H), (0, 0, 0, 0))
    for y in range(BUTTON_H):
        for x in range(BUTTON_W):
            edge = min(x, y, BUTTON_W - 1 - x, BUTTON_H - 1 - y)
            if edge == 0:
                img.putpixel((x, y), PANEL[0])
                continue
            v = 0.55 - 0.18 * (y / BUTTON_H)              # concave rubber key: lighter top
            if edge <= 2:
                v += 0.22 if (x == edge or y == edge) else -0.25
            v += (fbm(x * 0.3, y * 0.3, 1, seed=802) - 0.5) * 0.08
            col = pick(KEY, v, x, y, dither=0.15)
            if hover:
                col = mix(col, KEY_HOVER_TINT, 0.22 if edge > 2 else 0.35)
            img.putpixel((x, y), col)
    return img


def keypad():
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    # brushed, scratched steel plate with a raised bevel
    for y in range(PANEL_H):
        for x in range(PANEL_W):
            edge = min(x, y, PANEL_W - 1 - x, PANEL_H - 1 - y)
            v = 0.42 + (fbm(x * 0.02, y * 0.6, 3, seed=803) - 0.5) * 0.12
            v += (fbm(x * 0.08, y * 0.08, 4, seed=804) - 0.5) * 0.12
            if edge == 0:
                v = 0.02
            elif edge <= 3:
                v += 0.18 if (x == edge or y == edge) else -0.18
            if abs((x * 0.8 + y * 1.7) % 61 - 30) < 0.5 and hash3(x // 5, y // 5, 1, 805) < 0.3:
                v += 0.2                                      # scratches
            col = pick(PANEL, v, x, y, dither=0.2)
            # grime in the lower corners
            g = fbm(x * 0.05, y * 0.05, 6, seed=806)
            if y > 150 and g > 0.6:
                col = mix(col, hexc("#2a2418"), (g - 0.6) * 1.5)
            img.putpixel((x, y), col)
    # rivets
    for x, y in ((7, 7), (166, 7), (7, 190), (166, 190)):
        for dx in range(3):
            for dy in range(3):
                c = PANEL[7] if dx + dy < 2 else PANEL[3] if dx + dy < 4 else PANEL[1]
                img.putpixel((x + dx, y + dy), c)
    # LCD window: recessed frame + dark green glass with faint segment ghosts
    dx, dy, dw, dh = DISPLAY
    _bevel_box(img, dx - 3, dy - 3, dw + 6, dh + 6, PANEL, 0.25, raised=False, depth=3)
    for y in range(dy, dy + dh):
        for x in range(dx, dx + dw):
            v = 0.45 + 0.25 * (1 - abs((y - dy) / dh - 0.35)) - (0.2 if (y - dy) % 2 else 0.0) * 0.3
            col = pick(LCD, v, x, y, dither=0.15)
            if y - dy < 3:
                col = mix(col, (0, 0, 0, 255), 0.4)            # top inner shadow
            img.putpixel((x, y), col)
    # status LEDs above the window (red armed, green off)
    for i, c in enumerate(("#ff3b30", "#1c4d2a")):
        x0 = 140 + i * 6
        for ddx in range(3):
            for ddy in range(2):
                img.putpixel((x0 + ddx, 6 + ddy), hexc(c))
    # recessed key wells
    for by in BUTTON_Y:
        for bx in BUTTON_X:
            _bevel_box(img, bx - 2, by - 2, BUTTON_W + 4, BUTTON_H + 4, PANEL, 0.12, raised=False, depth=2)
            img.alpha_composite(_key(False), (bx, by))
    # button sprites
    img.alpha_composite(_key(False), (0, 208))
    img.alpha_composite(_key(True), (40, 208))
    return img


def generate():
    return {"textures/gui/chess/grades.png": grades(), "textures/gui/keypad.png": keypad()}
