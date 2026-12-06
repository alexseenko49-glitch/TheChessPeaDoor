"""Tiny supersampled vector toolkit for icons: masks are drawn at SS x resolution with PIL, composited as
premultiplied float RGBA in numpy, then box-downsampled to the final pixel size (clean anti-aliasing).

All coordinates passed to the drawing helpers are in *final* pixels (floats allowed); they are scaled
by the canvas' supersampling factor internally.
"""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter


class Canvas:
    def __init__(self, w, h, ss=8):
        self.w, self.h, self.ss = w, h, ss
        self.rgba = np.zeros((h * ss, w * ss, 4), dtype=np.float32)   # premultiplied, 0..1

    # ------------------------------------------------------------------ masks
    def mask(self):
        return Image.new("L", (self.w * self.ss, self.h * self.ss), 0)

    def draw(self, m):
        return ImageDraw.Draw(m)

    def p(self, x, y):
        return x * self.ss, y * self.ss

    def ellipse(self, m, x0, y0, x1, y1, fill=255):
        s = self.ss
        ImageDraw.Draw(m).ellipse([x0 * s, y0 * s, x1 * s - 1, y1 * s - 1], fill=fill)

    def circle(self, m, cx, cy, r, fill=255):
        self.ellipse(m, cx - r, cy - r, cx + r, cy + r, fill)

    def polygon(self, m, pts, fill=255):
        s = self.ss
        ImageDraw.Draw(m).polygon([(x * s, y * s) for x, y in pts], fill=fill)

    def rect(self, m, x0, y0, x1, y1, fill=255):
        s = self.ss
        ImageDraw.Draw(m).rectangle([x0 * s, y0 * s, x1 * s - 1, y1 * s - 1], fill=fill)

    def stroke(self, m, pts, width, fill=255, closed=False):
        """Polyline with round joins and caps."""
        s = self.ss
        d = ImageDraw.Draw(m)
        r = width * s / 2.0
        pts = list(pts) + ([pts[0]] if closed else [])
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            d.line([(x0 * s, y0 * s), (x1 * s, y1 * s)], fill=fill, width=max(1, int(round(width * s))))
        for x, y in pts:
            d.ellipse([x * s - r, y * s - r, x * s + r, y * s + r], fill=fill)

    def arc_points(self, cx, cy, rx, ry, a0, a1, n=48):
        """Points along an elliptical arc, angles in degrees (0 = +x, 90 = down, screen space)."""
        return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)),
                 cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]

    # ------------------------------------------------------------------ mask ops
    @staticmethod
    def arr(m):
        return np.asarray(m, dtype=np.float32) / 255.0

    def dilate(self, m, px):
        """Round dilation by px final pixels (exact Euclidean distance, soft 1-subpixel edge)."""
        from scipy.ndimage import distance_transform_edt
        inside = np.asarray(m) > 127
        dist = distance_transform_edt(~inside)
        a = np.clip(px * self.ss - dist + 0.5, 0.0, 1.0)
        return Image.fromarray(np.round(np.maximum(a, np.asarray(m) / 255.0) * 255).astype(np.uint8), "L")

    def shift(self, m, dx, dy):
        return m.transform(m.size, Image.AFFINE, (1, 0, -dx * self.ss, 0, 1, -dy * self.ss))

    # ------------------------------------------------------------------ painting
    def fill(self, mask, color, alpha=1.0):
        """Paints a flat colour (r,g,b[,a] 0..255) through a mask (PIL 'L' or float array)."""
        a = mask if isinstance(mask, np.ndarray) else self.arr(mask)
        ca = (color[3] / 255.0 if len(color) > 3 else 1.0) * alpha
        a = a * ca
        rgb = np.array(color[:3], dtype=np.float32) / 255.0
        self._over(rgb[None, None, :] * a[..., None], a)

    def fill_field(self, mask, rgb_field, alpha=1.0):
        """Paints a per-pixel colour field (H x W x 3 floats 0..1) through a mask."""
        a = (mask if isinstance(mask, np.ndarray) else self.arr(mask)) * alpha
        self._over(rgb_field * a[..., None], a)

    def _over(self, prem_rgb, a):
        inv = 1.0 - a
        self.rgba[..., :3] = prem_rgb + self.rgba[..., :3] * inv[..., None]
        self.rgba[..., 3] = a + self.rgba[..., 3] * inv

    def grid(self):
        """Pixel-centre coordinates (final-pixel units) of the supersampled grid."""
        s = self.ss
        ys, xs = np.mgrid[0:self.h * s, 0:self.w * s].astype(np.float32)
        return (xs + 0.5) / s, (ys + 0.5) / s

    def image(self):
        s = self.ss
        h, w = self.h, self.w
        small = self.rgba.reshape(h, s, w, s, 4).mean(axis=(1, 3))
        a = small[..., 3]
        rgb = np.where(a[..., None] > 1e-4, small[..., :3] / np.maximum(a[..., None], 1e-4), 0.0)
        out = np.concatenate([rgb, a[..., None]], axis=-1)
        out = np.clip(np.round(out * 255.0), 0, 255).astype(np.uint8)
        return Image.fromarray(out, "RGBA")


def hex_rgb(h):
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


def mixf(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))
