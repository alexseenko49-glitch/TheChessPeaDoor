"""HUD overlay textures: the heartbeat vignette (256x256) and film-grain static (128x128)."""
import math

from PIL import Image

from .pixel import clamp, fbm, rng, smoothstep


def _vignette():
    img = Image.new("RGBA", (256, 256))
    for y in range(256):
        for x in range(256):
            nx, ny = (x + 0.5) / 128.0 - 1.0, (y + 0.5) / 128.0 - 1.0
            # slightly squarish falloff so the corners close in, ragged with noise like creeping rot
            d = (abs(nx) ** 2.6 + abs(ny) ** 2.6) ** (1 / 2.6)
            ang = math.atan2(ny, nx)
            d += (fbm(math.cos(ang) * 2.5 + 5, math.sin(ang) * 2.5 + 5, d * 3.0, seed=61) - 0.5) * 0.22
            a = smoothstep(0.52, 1.08, d)
            # dark red ring fading into black at the very edge
            red = clamp(1.0 - smoothstep(0.85, 1.15, d))
            r = int(95 * red * (0.8 + 0.2 * fbm(x * 0.05, y * 0.05, 0, seed=3)))
            img.putpixel((x, y), (r, 0, int(4 * red), int(255 * clamp(a * 1.05))))
    return img


def _static():
    r = rng(4242)
    img = Image.new("RGBA", (128, 128))
    for y in range(128):
        line = r.random()
        scan = 0.75 if y % 2 else 1.0
        streak = line < 0.06            # occasional bright horizontal tear
        for x in range(128):
            v = r.random()
            v = v * v if r.random() < 0.5 else v
            if streak:
                v = 0.6 + 0.4 * r.random()
            g = int(255 * v * scan)
            img.putpixel((x, y), (g, g, int(g * 0.96), 150 + int(105 * r.random())))
    return img


def generate():
    return {"textures/gui/overlay/vignette.png": _vignette(), "textures/gui/overlay/static.png": _static()}
