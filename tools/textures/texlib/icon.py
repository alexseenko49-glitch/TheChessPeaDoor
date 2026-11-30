"""Mod icon (128x128): the Chess Monster's silhouette standing on a chessboard under the moon.
Painted at 64x64 pixel-art resolution and doubled, so it stays readable when shrunk."""
import math

from PIL import Image

from .pixel import clamp, hash3, hexc, mix

S = 64
HORIZON = 38


def generate():
    img = Image.new("RGBA", (S, S))
    sky_top, sky_low = hexc("#06050c"), hexc("#1d1430")
    for y in range(S):
        for x in range(S):
            if y < HORIZON:
                c = mix(sky_top, sky_low, (y / HORIZON) ** 1.6)
                if hash3(x, y, 0, 77) > 0.985 and y < 26:
                    c = hexc("#8d86a8")
            else:
                # perspective chessboard floor fading into fog
                depth = 26.0 / (y - HORIZON + 0.5)
                wx = (x - 31.5) * depth / 14.0
                wz = depth * 1.2
                cell = (math.floor(wx) + math.floor(wz)) & 1
                c = hexc("#cfc4aa") if cell else hexc("#100b10")
                fog = clamp(depth / 9.0) ** 0.7
                c = mix(c, hexc("#2a1f3a"), fog * 0.85)
            img.putpixel((x, y), c)
    # moon
    for y in range(4, 18):
        for x in range(42, 58):
            d = math.hypot(x - 50, y - 10)
            if d < 6.2:
                c = mix(hexc("#f1ead2"), hexc("#b9b09a"), clamp((x - 46) / 10))
                if math.hypot(x - 52.5, y - 8) < 1.6 or math.hypot(x - 48, y - 12.5) < 1.1:
                    c = hexc("#a39a85")
                img.putpixel((x, y), c)
            elif d < 8:
                img.putpixel((x, y), mix(img.getpixel((x, y)), hexc("#5b5170"), 0.35))

    body = hexc("#07060a")
    rim = hexc("#3d2f52")

    def rect(x0, y0, x1, y1, c=body):
        for yy in range(y0, y1 + 1):
            for xx in range(x0, x1 + 1):
                img.putpixel((xx, yy), c)

    # legs, pelvis, waist, chest, neck
    rect(28, 35, 29, 57)
    rect(34, 35, 35, 57)
    rect(26, 57, 29, 58)
    rect(34, 57, 37, 58)
    rect(28, 33, 35, 35)
    rect(30, 27, 33, 33)
    rect(27, 19, 36, 27)
    rect(31, 17, 32, 19)
    # long arms hanging past the knees, with splayed claws
    rect(24, 19, 26, 21)
    rect(37, 19, 39, 21)
    rect(24, 21, 25, 46)
    rect(38, 21, 39, 46)
    for dx, length in ((-1, 5), (0, 6), (1, 5)):
        for k in range(length):
            img.putpixel((24 + dx + (k // 3) * dx, 47 + k), body)
            img.putpixel((39 + dx + (k // 3) * dx, 47 + k), body)
    # head: pale porcelain mask with hollow sockets, glowing eyes and a too-wide grin
    rect(29, 9, 34, 16, hexc("#d9d1c1"))
    rect(29, 9, 29, 16, hexc("#a89f8f"))
    rect(29, 11, 30, 12, hexc("#050405"))
    rect(33, 11, 34, 12, hexc("#050405"))
    img.putpixel((30, 11), hexc("#ff3a2a"))
    img.putpixel((33, 11), hexc("#ff3a2a"))
    for xx in range(29, 35):
        img.putpixel((xx, 15), hexc("#120608"))
    img.putpixel((29, 14), hexc("#120608"))
    img.putpixel((34, 14), hexc("#120608"))
    # crown ridge
    for xx, top in ((29, 7), (31, 6), (32, 6), (34, 7)):
        rect(xx, top, xx, 8, body)
    img.putpixel((31, 6), hexc("#e8e0cb"))
    img.putpixel((32, 6), hexc("#e8e0cb"))
    rect(29, 8, 34, 8, body)
    # cold rim light on the silhouette's right edge (from the moon)
    base = img.copy()
    for y in range(S):
        for x in range(1, S - 1):
            if base.getpixel((x, y)) == body and base.getpixel((x + 1, y)) != body and x > 31:
                img.putpixel((x, y), rim)
    # red eye glow halo
    for (ex, ey) in ((30, 11), (33, 11)):
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                p = (ex + dx, ey + dy)
                if (dx or dy) and img.getpixel(p) == hexc("#050405"):
                    img.putpixel(p, hexc("#5a0a0e"))
    return img.resize((128, 128), Image.NEAREST)
