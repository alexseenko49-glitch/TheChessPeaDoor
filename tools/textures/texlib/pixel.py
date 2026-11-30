"""Small deterministic pixel-art helpers: colours, palette ramps, hash noise, dithering."""
import math
import random


def hexc(s, a=255):
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


def ramp(*hexes):
    return [hexc(h) for h in hexes]


def mix(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a + (b - a) * t)) for a, b in zip(c1, c2))


def with_alpha(c, a):
    return c[0], c[1], c[2], int(max(0, min(255, a)))


def clamp(x, lo=0.0, hi=1.0):
    return lo if x < lo else hi if x > hi else x


def smoothstep(e0, e1, x):
    t = clamp((x - e0) / (e1 - e0))
    return t * t * (3 - 2 * t)


# 4x4 Bayer matrix, normalised to -0.5..0.5
_BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]


def bayer(x, y):
    return (_BAYER[y & 3][x & 3] + 0.5) / 16.0 - 0.5


def pick(pal, value, x=0, y=0, dither=0.35):
    """Quantises value (0..1) onto a palette ramp with a little ordered dithering."""
    n = len(pal)
    f = clamp(value) * (n - 1) + bayer(x, y) * dither
    idx = int(round(f))
    return pal[max(0, min(n - 1, idx))]


def hash3(x, y, z, seed=0):
    h = (int(x) * 374761393 + int(y) * 668265263 + int(z) * 1274126177 + seed * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h ^= h >> 16
    return (h & 0xFFFF) / 65535.0


def value_noise(x, y, z=0.0, seed=0):
    """Trilinear value noise in 0..1."""
    xi, yi, zi = math.floor(x), math.floor(y), math.floor(z)
    xf, yf, zf = x - xi, y - yi, z - zi
    u, v, w = xf * xf * (3 - 2 * xf), yf * yf * (3 - 2 * yf), zf * zf * (3 - 2 * zf)

    def h(a, b, c):
        return hash3(xi + a, yi + b, zi + c, seed)

    x00 = h(0, 0, 0) + (h(1, 0, 0) - h(0, 0, 0)) * u
    x10 = h(0, 1, 0) + (h(1, 1, 0) - h(0, 1, 0)) * u
    x01 = h(0, 0, 1) + (h(1, 0, 1) - h(0, 0, 1)) * u
    x11 = h(0, 1, 1) + (h(1, 1, 1) - h(0, 1, 1)) * u
    y0 = x00 + (x10 - x00) * v
    y1 = x01 + (x11 - x01) * v
    return y0 + (y1 - y0) * w


def fbm(x, y, z=0.0, seed=0, octaves=3):
    total, amp, freq, norm = 0.0, 1.0, 1.0, 0.0
    for o in range(octaves):
        total += value_noise(x * freq, y * freq, z * freq, seed + o * 31) * amp
        norm += amp
        amp *= 0.5
        freq *= 2.0
    return total / norm


def rng(seed):
    return random.Random(seed)


def put(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def blend_over(img, x, y, c):
    """Alpha-composites colour c over the pixel at (x, y)."""
    if not (0 <= x < img.width and 0 <= y < img.height):
        return
    a = c[3] / 255.0
    if a >= 1.0:
        img.putpixel((x, y), c)
        return
    base = img.getpixel((x, y))
    ba = base[3] / 255.0
    oa = a + ba * (1 - a)
    if oa <= 0:
        return
    rgb = [int(round((c[k] * a + base[k] * ba * (1 - a)) / oa)) for k in range(3)]
    img.putpixel((x, y), (rgb[0], rgb[1], rgb[2], int(round(oa * 255))))


def shade(c, f):
    """Multiplies RGB by f (>1 brightens toward white)."""
    if f <= 1.0:
        return tuple(int(c[k] * f) for k in range(3)) + (c[3],)
    t = f - 1.0
    return tuple(int(c[k] + (255 - c[k]) * t) for k in range(3)) + (c[3],)


def from_map(rows, palette, img=None, ox=0, oy=0):
    """Draws an ASCII pixel map; '.' or ' ' is transparent, other chars index the palette dict."""
    from PIL import Image
    h = len(rows)
    w = max(len(r) for r in rows)
    if img is None:
        img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in ". ":
                continue
            put(img, ox + x, oy + y, palette[ch])
    return img
