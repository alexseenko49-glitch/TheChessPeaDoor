"""v3 move-grade pictograms (ARCHITECTURE §20): textures/gui/chess/grade_icons.png, 256x128.

8 x 4 cells of 32x32. Cell index = MoveGrade.ordinal() (0..21); cells 24..28 = SACRIFICE variants (white
pawn, knight, bishop, rook, queen tilted right on light blue); cells 29..31 = CHECKWAVE ring frames
(transparent, pale-blue double ring expanding) for the screen's wave animation. Cells 22, 23 are empty.

Every icon is drawn as vectors at 8x supersampling and box-filtered down: a domed, glossy disc with a dark
outline and a lit bevel, and a white pictogram (hand-drawn glyphs, no fonts) with a dark outline and a soft
drop shadow so it still reads at 16 px.
"""
import math

import numpy as np

from .vec import Canvas, hex_rgb, mixf

CELL = 32
CX = CY = 16.0
R = 15.0

ORDER = ["ALIEN", "TOTAL_ANNIHILATION", "NETHERITE", "BRILLIANT", "GREAT", "INTERESTING", "WEAK", "MISSED_WIN",
         "BLUNDER", "WORST", "UNCERTAIN", "BOOK", "EXCELLENT", "GOOD", "AVERAGE", "ANTI_SACRIFICE", "BROKEN",
         "SACRIFICE", "MATE", "ROOK_SACRIFICE", "EXTREME_BRILLIANT", "CHECKWAVE"]

COLORS = {
    "ALIEN": "#0B6B2E", "TOTAL_ANNIHILATION": "#FF5FC8", "NETHERITE": "#3B1F4A", "BRILLIANT": "#4FD8FF",
    "GREAT": "#1F4FB5", "INTERESTING": "#5DBB3F", "WEAK": "#8B5A2B", "MISSED_WIN": "#F2607A",
    "BLUNDER": "#E02020", "WORST": "#8E2BD6", "BOOK": "#C8A27A", "EXCELLENT": "#3FA34D", "GOOD": "#5DBB3F",
    "AVERAGE": "#8A8A8A", "ANTI_SACRIFICE": "#3B1F5A", "BROKEN": "#C9C9C9", "SACRIFICE": "#4FD8FF",
    "MATE": "#D02020", "ROOK_SACRIFICE": "#FFFFFF", "CHECKWAVE": "#1B2F7A",
}
# the other grades' colours, ordered like a rainbow around the wheel
SECTORS = ["#E02020", "#F2607A", "#8B5A2B", "#C8A27A", "#5DBB3F", "#3FA34D", "#0B6B2E", "#4FD8FF", "#1F4FB5",
           "#8E2BD6", "#3B1F4A", "#FF5FC8"]
WAVE = "#A8DDFF"
WHITE = (1.0, 1.0, 1.0)


# =============================================================================== the disc

def _disc(c, grade):
    xs, ys = c.grid()
    dx, dy = xs - CX, ys - CY
    d = np.sqrt(dx * dx + dy * dy)
    if grade == "UNCERTAIN":
        base = np.where((dx < 0)[..., None], np.array(hex_rgb("#E02020")) / 255.0,
                        np.array(hex_rgb("#4FD8FF")) / 255.0).astype(np.float32)
    elif grade == "EXTREME_BRILLIANT":
        ang = (np.degrees(np.arctan2(dy, dx)) + 90.0 + 15.0) % 360.0
        idx = (ang // (360.0 / len(SECTORS))).astype(int)
        pal = np.array([hex_rgb(h) for h in SECTORS], dtype=np.float32) / 255.0
        base = pal[idx]
        # thin white spokes between the sectors
        frac = (ang % 30.0)
        arc = np.minimum(frac, 30.0 - frac) * math.pi / 180.0 * d      # distance to the spoke in pixels
        spoke = np.clip(0.55 - arc, 0.0, 1.0) * (d > 2.0)
        base = base * 1.12 + 0.04
        base = base + (1.0 - base) * spoke[..., None] * 0.7
    else:
        base = np.broadcast_to(np.array(hex_rgb(COLORS[grade]), dtype=np.float32) / 255.0, d.shape + (3,)).copy()
    nx, ny = dx / R, dy / R
    light = -(nx * 0.55 + ny * 0.8)                      # light from the upper left
    col = base.copy()
    up = np.clip(light, 0, 1)[..., None] * 0.32
    down = np.clip(-light, 0, 1)[..., None] * {"ROOK_SACRIFICE": 0.18, "EXTREME_BRILLIANT": 0.22}.get(grade, 0.38)
    col = col + (1.0 - col) * up
    col = col * (1.0 - down)
    if grade == "NETHERITE":
        # brushed netherite: fine diagonal streaks with a violet sheen
        streak = np.sin((xs + ys * 0.35) * 5.3) * 0.5 + np.sin((xs * 0.7 + ys) * 2.1 + 1.7) * 0.5
        col = col * (1.0 + 0.10 * streak[..., None])
        sheen = np.clip(1.0 - np.abs(nx + ny * 0.4 + 0.2) * 2.2, 0, 1)[..., None]
        col = col + np.array([0.35, 0.18, 0.45]) * sheen * 0.35
    if grade == "ROOK_SACRIFICE":
        col = col * (1.0 - np.clip(d / R, 0, 1) ** 3 * 0.12)[..., None]
    # bevel: bright inner rim on the lit side, darker rim on the far side
    rim = np.clip((d - (R - 2.6)) / 1.4, 0, 1) * (d < R - 1.0)
    col = col + (1.0 - col) * (rim * np.clip(light, 0, 1) * 0.45)[..., None]
    col = col * (1.0 - rim * np.clip(-light, 0, 1) * 0.3)[..., None]
    disc = np.clip(R - d + 0.5, 0, 1)
    c.fill_field(disc, np.clip(col, 0, 1))
    # dark outline ring
    if grade == "ROOK_SACRIFICE":
        outline = (0.30, 0.33, 0.40)
    elif grade == "EXTREME_BRILLIANT":
        outline = (0.08, 0.06, 0.12)
    else:
        b = np.array(hex_rgb(COLORS.get(grade, "#E02020") if grade != "UNCERTAIN" else "#7a3048")) / 255.0
        outline = tuple(b * 0.32)
    ring = np.clip(R - d + 0.5, 0, 1) * np.clip(d - (R - 1.15) + 0.5, 0, 1)
    c.fill_field(ring, np.broadcast_to(np.array(outline, dtype=np.float32), d.shape + (3,)))
    if grade == "ROOK_SACRIFICE":
        gold = np.clip(1.0 - np.abs(d - (R - 2.3)) * 1.6, 0, 1)
        c.fill_field(gold * 0.9, np.broadcast_to(np.array(hex_rgb("#D9A93A"), dtype=np.float32) / 255.0, d.shape + (3,)))
    # glossy highlight: a soft crescent across the top
    hx, hy = (xs - CX) / 10.5, (ys - (CY - 6.2)) / 6.2
    gloss = np.clip(1.0 - (hx * hx + hy * hy), 0, 1) ** 1.2 * np.clip((CY - 3.0 - ys) / 6.0, 0, 1)
    c.fill_field(gloss * (0.30 if grade != "ROOK_SACRIFICE" else 0.0) * (d < R - 1.2),
                 np.broadcast_to(np.array(WHITE, dtype=np.float32), d.shape + (3,)))


# =============================================================================== glyphs (masks)

def _bang(c, m, cx, w=4.0, top=6.6, bar_bottom=19.4, dot_y=23.4):
    hw0, hw1 = w / 2.0, w * 0.31
    c.polygon(m, [(cx - hw0, top + hw0 * 0.6), (cx + hw0, top + hw0 * 0.6), (cx + hw1, bar_bottom), (cx - hw1, bar_bottom)])
    c.ellipse(m, cx - hw0, top, cx + hw0, top + hw0 * 1.4)
    c.circle(m, cx, bar_bottom - 0.1, hw1)
    c.circle(m, cx, dot_y, w * 0.5)


def _question(c, m, cx, w=3.1, sx=1.0):
    rx, ry = 4.4 * sx, 4.1
    top_cy = 11.0
    pts = c.arc_points(cx, top_cy, rx, ry, 192.0, 395.0, 40)
    ex, ey = pts[-1]
    pts += [(cx + 0.9 * sx, 15.9), (cx, 17.4), (cx, 19.0)]
    c.stroke(m, pts, w)
    c.circle(m, cx, 23.4, w * 0.62)


def _star(c, m, cx, cy, ro, ri=None, rot=-90.0):
    ri = ri if ri is not None else ro * 0.44
    pts = []
    for i in range(10):
        r = ro if i % 2 == 0 else ri
        a = math.radians(rot + i * 36.0)
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    c.polygon(m, pts)


def _marks(c, m, text):
    """Lays out a run of '!' and '?' glyphs centred in the cell."""
    n = len(text)
    widths = {1: 4.4, 2: 4.0, 3: 3.6, 4: 3.0}[n]
    qscale = {1: 1.0, 2: 0.9, 3: 0.72, 4: 0.6}[n]
    adv = []
    for ch in text:
        adv.append(widths + 1.5 if ch == "!" else 9.6 * qscale + 1.2)
    total = sum(adv) - (1.5 if text[-1] == "!" else 1.2)
    x = CX - total / 2.0
    for ch, a in zip(text, adv):
        if ch == "!":
            _bang(c, m, x + widths / 2.0, widths)
            x += a
        else:
            gw = 9.6 * qscale
            _question(c, m, x + gw / 2.0, 3.1 if n < 3 else 2.6, qscale)
            x += a


# ------------------------------------------------------------------------------- chess pieces (vector)

def _ell(cx, cy, rx, ry, n=36):
    return [(cx + rx * math.cos(2 * math.pi * i / n), cy + ry * math.sin(2 * math.pi * i / n)) for i in range(n)]


def _rectp(x0, y0, x1, y1):
    return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def _trapp(y0, y1, h0, h1, cx=16.0):
    return [(cx - h0, y0), (cx + h0, y0), (cx + h1, y1), (cx - h1, y1)]


def _piece_shapes(kind):
    """(positive polygons, negative polygons, detail polylines) in a 32-unit box, base at y=28."""
    pos, neg, det = [], [], []
    pos += [_rectp(8.5, 24.5, 23.5, 26.2), _rectp(7.0, 26.0, 25.0, 28.2)]
    det += [[(9.0, 26.1), (23.0, 26.1)]]
    if kind == "pawn":
        pos += [_trapp(16.5, 24.8, 2.6, 5.6), _rectp(10.5, 14.6, 21.5, 16.8), _ell(16, 10.0, 5.4, 5.4)]
        det += [[(11.0, 15.7), (21.0, 15.7)]]
    elif kind == "rook":
        pos += [_trapp(12.5, 24.8, 5.0, 6.2), _rectp(8.6, 11.0, 23.4, 13.6), _rectp(8.6, 4.2, 23.4, 11.2)]
        neg += [_rectp(12.0, 4.0, 14.3, 7.4), _rectp(17.7, 4.0, 20.0, 7.4)]
        det += [[(9.4, 12.3), (22.6, 12.3)], [(11.5, 18.0), (20.5, 18.0)]]
    elif kind == "bishop":
        pos += [_trapp(17.5, 24.8, 2.6, 5.6), _rectp(10.4, 15.6, 21.6, 17.9), _ell(16, 10.3, 5.3, 6.4),
                _ell(16, 3.0, 1.8, 1.8)]
        neg += [[(13.6, 12.6), (14.6, 13.4), (19.2, 8.4), (18.2, 7.6)]]
        det += [[(11.0, 16.8), (21.0, 16.8)]]
    elif kind == "queen":
        pos += [_trapp(13.5, 24.8, 2.6, 6.0), _rectp(9.6, 11.4, 22.4, 13.8),
                [(9.8, 11.8), (22.2, 11.8), (23.6, 6.0), (23.4, 4.8), (21.4, 6.0), (19.7, 3.6), (17.9, 5.8),
                 (16.0, 3.0), (14.1, 5.8), (12.3, 3.6), (10.6, 6.0), (8.6, 4.8), (8.4, 6.0)]]
        for px, py in ((8.6, 4.6), (12.3, 3.4), (16.0, 2.6), (19.7, 3.4), (23.4, 4.6)):
            pos.append(_ell(px, py, 1.25, 1.25, 16))
        det += [[(10.2, 12.6), (21.8, 12.6)], [(9.4, 9.0), (22.6, 9.0)]]
    elif kind == "king":
        pos += [_trapp(12.5, 24.8, 3.0, 6.0), _rectp(9.4, 10.6, 22.6, 13.0),
                [(10.2, 11.0), (21.8, 11.0), (23.6, 5.4), (8.4, 5.4)], _ell(16.0, 5.6, 7.6, 2.4),
                _rectp(14.7, -1.4, 17.3, 4.4), _rectp(12.4, 0.4, 19.6, 2.8)]
        det += [[(10.0, 11.8), (22.0, 11.8)], [(9.6, 7.4), (22.4, 7.4)]]
    elif kind == "knight":
        pos += [[(9.0, 25.0), (23.4, 25.0), (22.6, 19.0), (23.6, 13.0), (21.6, 7.0), (17.6, 3.2), (16.4, 0.8),
                 (14.6, 3.0), (11.2, 5.8), (6.2, 11.0), (5.0, 15.0), (6.8, 17.4), (10.2, 16.4), (13.2, 14.2),
                 (14.0, 16.4), (10.2, 21.0)]]
        det += [[(12.0, 8.2), (13.6, 8.0)], [(21.4, 8.0), (22.6, 13.0), (21.6, 19.0)]]
    return pos, neg, det


def _xf(pts, k, ang, ox, oy):
    """Scale about the piece centre, rotate clockwise by ang degrees, move the centre to (ox, oy)."""
    a = math.radians(ang)
    ca, sa = math.cos(a), math.sin(a)
    out = []
    for x, y in pts:
        x, y = (x - 16.0) * k, (y - 15.0) * k
        out.append((ox + x * ca - y * sa, oy + x * sa + y * ca))
    return out


def _piece(c, kind, k=0.66, ang=0.0, ox=CX, oy=CY + 0.4):
    m = c.mask()
    det = c.mask()
    pos, neg, lines = _piece_shapes(kind)
    for p in pos:
        c.polygon(m, _xf(p, k, ang, ox, oy))
    for p in neg:
        c.polygon(m, _xf(p, k, ang, ox, oy), fill=0)
    for ln in lines:
        c.stroke(det, _xf(ln, k, ang, ox, oy), 0.75)
    return m, det


# =============================================================================== compositing

def _glyph(c, mask, fill_top=(1.0, 1.0, 1.0), fill_bottom=(0.86, 0.9, 0.95), outline=(0.06, 0.05, 0.09),
           outline_px=1.15, shadow=True, details=None, detail_col=(0.62, 0.66, 0.74)):
    ol = c.dilate(mask, outline_px)
    if shadow:
        c.fill(c.shift(ol, 0.7, 1.0), (0, 0, 0, 255), 0.45)
    c.fill_field(c.arr(ol), np.broadcast_to(np.array(outline, dtype=np.float32), c.rgba.shape[:2] + (3,)))
    xs, ys = c.grid()
    t = np.clip((ys - 6.0) / 18.0, 0, 1)[..., None]
    field = np.array(fill_top, dtype=np.float32) * (1 - t) + np.array(fill_bottom, dtype=np.float32) * t
    c.fill_field(c.arr(mask), field)
    if details is not None:
        c.fill_field(c.arr(details) * c.arr(mask) * 0.85,
                     np.broadcast_to(np.array(detail_col, dtype=np.float32), c.rgba.shape[:2] + (3,)))


def _icon(grade, variant=None):
    c = Canvas(CELL, CELL)
    _disc(c, grade)
    m = c.mask()
    if grade in ("ALIEN", "TOTAL_ANNIHILATION"):
        _marks(c, m, "!!!!")
    elif grade == "NETHERITE":
        _marks(c, m, "!!!")
    elif grade == "BRILLIANT":
        _marks(c, m, "!!")
    elif grade == "GREAT":
        _marks(c, m, "!")
    elif grade == "INTERESTING":
        _star(c, m, CX, CY + 0.6, 10.2, 4.3)
    elif grade in ("WEAK", "MISSED_WIN", "AVERAGE"):
        _marks(c, m, "?")
    elif grade == "BLUNDER":
        _marks(c, m, "??")
    elif grade == "WORST":
        _marks(c, m, "???")
    elif grade == "UNCERTAIN":
        _marks(c, m, "?!")
    elif grade == "BROKEN":
        _marks(c, m, "!?")
    elif grade == "GOOD":
        c.stroke(m, [(9.2, 16.4), (13.9, 21.2), (23.2, 10.6)], 3.8)
    elif grade == "EXCELLENT":
        _thumb(c, m)
    elif grade == "BOOK":
        return _book(c, m)
    elif grade == "ANTI_SACRIFICE":
        pm, det = _piece(c, "pawn", 0.66)
        _glyph(c, pm, details=det)
        slash = c.mask()
        c.stroke(slash, [(8.6, 23.6), (23.4, 8.4)], 3.0)
        _glyph(c, slash, fill_top=(1.0, 0.28, 0.25), fill_bottom=(0.82, 0.08, 0.08), shadow=False, outline_px=1.0)
        return c.image()
    elif grade in ("SACRIFICE", "MATE", "ROOK_SACRIFICE"):
        kind = variant or {"SACRIFICE": "knight", "MATE": "king", "ROOK_SACRIFICE": "rook"}[grade]
        tilt = 0.0 if grade == "ROOK_SACRIFICE" else 22.0
        k = 0.66
        pm, det = _piece(c, kind, k, tilt, CX + (0.6 if tilt else 0.0), CY + 0.6)
        if grade == "ROOK_SACRIFICE":
            _glyph(c, pm, fill_top=(1.0, 1.0, 1.0), fill_bottom=(0.9, 0.92, 0.96), outline=(0.07, 0.07, 0.11),
                   outline_px=1.35, details=det, detail_col=(0.45, 0.5, 0.6))
        else:
            _glyph(c, pm, details=det)
        return c.image()
    elif grade == "EXTREME_BRILLIANT":
        _bang(c, m, 8.8, 3.8, top=8.4, bar_bottom=20.0, dot_y=23.8)
        _question(c, m, 15.6, 3.0, 0.82)
        _glyph(c, m)
        star = c.mask()
        _star(c, star, 23.6, 9.0, 4.8, 2.1, -90.0)
        _glyph(c, star, fill_top=(1.0, 0.96, 0.55), fill_bottom=(1.0, 0.74, 0.12), outline_px=1.0)
        return c.image()
    elif grade == "CHECKWAVE":
        waves = c.mask()
        for r in (7.6, 11.0):
            c.stroke(waves, c.arc_points(CX, CY + 0.6, r, r * 1.02, 145.0, 215.0, 24), 1.7)
            c.stroke(waves, c.arc_points(CX, CY + 0.6, r, r * 1.02, -35.0, 35.0, 24), 1.7)
        wr = np.array(hex_rgb(WAVE)) / 255.0
        _glyph(c, waves, fill_top=tuple(wr), fill_bottom=tuple(wr * 0.85), outline_px=0.9, shadow=False,
               outline=(0.03, 0.06, 0.18))
        _bang(c, m, CX, 4.0)
    _glyph(c, m)
    return c.image()


def _thumb(c, m):
    # fist with folded fingers, thumb up, a cuff on the left
    c.rect(m, 11.0, 14.6, 20.2, 25.2)
    for cy in (15.9, 18.5, 21.1, 23.7):
        c.ellipse(m, 18.2, cy - 1.45, 22.8, cy + 1.45)
    c.stroke(m, [(13.2, 15.4), (14.2, 11.0), (15.4, 7.6)], 3.9)
    c.rect(m, 7.2, 14.0, 10.4, 25.8)
    _glyph(c, m)
    # finger creases / cuff gap drawn in the disc colour
    lines = c.mask()
    for y in (17.2, 19.8, 22.4):
        c.stroke(lines, [(16.4, y), (21.6, y)], 0.7)
    c.stroke(lines, [(10.7, 14.2), (10.7, 25.6)], 0.8)
    c.fill(lines, hex_rgb(COLORS["EXCELLENT"]) + (255,), 0.75)


def _book(c, m):
    left = [(16.0, 10.2), (13.0, 8.7), (9.6, 8.3), (6.8, 8.9), (6.8, 22.2), (9.6, 21.6), (13.0, 22.0), (16.0, 23.6)]
    right = [(32.0 - x, y) for x, y in left]
    cover = c.mask()
    c.polygon(cover, [(x, y + 1.4) for x, y in left] + [])
    c.polygon(cover, [(x, y + 1.4) for x, y in right])
    _glyph(c, cover, fill_top=(0.42, 0.24, 0.12), fill_bottom=(0.32, 0.17, 0.08))
    c.polygon(m, left)
    c.polygon(m, right)
    _glyph(c, m, shadow=False, outline_px=0.8)
    lines = c.mask()
    for i, y in enumerate((12.2, 14.8, 17.4, 20.0)):
        c.stroke(lines, [(8.6, y - 0.4), (11.0, y - 0.6), (14.2, y + 0.3)], 0.6)
        c.stroke(lines, [(23.4, y - 0.4), (21.0, y - 0.6), (17.8, y + 0.3)], 0.6)
    c.stroke(lines, [(16.0, 10.6), (16.0, 23.2)], 0.7)
    c.fill(lines, hex_rgb("#8a6a48") + (255,), 0.75)
    return c.image()


def _wave_frame(i):
    c = Canvas(CELL, CELL)
    xs, ys = c.grid()
    d = np.sqrt((xs - CX) ** 2 + (ys - CY) ** 2)
    r0 = (9.0, 12.2, 14.6)[i]
    alpha = (0.95, 0.75, 0.5)[i]
    w = (2.2, 1.9, 1.5)[i]
    wr = np.array(hex_rgb(WAVE), dtype=np.float32) / 255.0
    for r, a in ((r0, alpha), (r0 - 4.0, alpha * 0.6)):
        if r <= 1:
            continue
        ring = np.clip(w / 2.0 - np.abs(d - r) + 0.5, 0, 1)
        glow = np.clip(1.0 - np.abs(d - r) / (w * 1.8), 0, 1) ** 2 * 0.35
        c.fill_field(glow * a, np.broadcast_to(wr, d.shape + (3,)))
        core = wr + (1.0 - wr) * 0.55
        c.fill_field(ring * a, np.broadcast_to(core, d.shape + (3,)))
    return c.image()


def grade_icons():
    from PIL import Image
    sheet = Image.new("RGBA", (256, 128), (0, 0, 0, 0))

    def put(idx, img):
        sheet.alpha_composite(img, ((idx % 8) * CELL, (idx // 8) * CELL))

    for i, g in enumerate(ORDER):
        put(i, _icon(g))
    for j, kind in enumerate(("pawn", "knight", "bishop", "rook", "queen")):
        put(24 + j, _icon("SACRIFICE", kind))
    for j in range(3):
        put(29 + j, _wave_frame(j))
    return sheet


def generate():
    return {"textures/gui/chess/grade_icons.png": grade_icons()}
