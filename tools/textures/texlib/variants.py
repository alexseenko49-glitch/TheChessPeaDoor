"""v2 piece variants, derived texel by texel from the regular piece textures (same UV layout).

bishop_scout   (night 7) the bishop under a ragged charcoal shroud: base, stem and collar wrapped in
               coarse cloth with vertical folds and a frayed hem, the lacquer that shows (the mitre)
               darkened and dulled, brass tarnished to soot-bronze; eyes reduced to two dim amber embers.
queen_shadow   (night 8) the queen "from the shadows": near-black violet smoke-glass with per-texel
               alpha (rendered translucent), wisps of thicker smoke, dissolving toward the base; eyes
               burn lilac-white; the inlay glows violet when she winds up.
"""
import math

from PIL import Image

from . import pieces
from .pixel import clamp, fbm, hash3, hexc, mix, pick, ramp

SHROUD = ramp("#060608", "#0c0c10", "#131318", "#1b1b22", "#25252e", "#32323c")
SOOT_BRONZE = ramp("#120d08", "#22180e", "#34261a", "#4a3826")
DULL = ramp("#030304", "#07070a", "#0c0b10", "#121118", "#1a1822", "#25222f")
SCOUT_EYE = hexc("#ffbf5a")
SCOUT_EYE_GLOW = (255, 150, 40, 120)

SMOKE = ramp("#030106", "#08040e", "#0f0818", "#170c24", "#211233", "#2e1a45", "#3e2659")
SHADOW_EYE = hexc("#f6e6ff")
SHADOW_EYE_GLOW = (200, 120, 255, 170)

CLOAKED = {"base", "base_ring", "stem", "stem_upper", "collar", "collar_top"}


def _lum(c):
    return (0.3 * c[0] + 0.55 * c[1] + 0.15 * c[2]) / 255.0


def _is_brass(c):
    return c[0] > c[2] + 30 and c[0] > 60


def _scout_px(t, src):
    if src[3] == 0:
        return src
    x, y, z = t.pos
    if t.cube.name in CLOAKED and t.face != "bottom":
        if t.face == "top":
            v = 0.55 + (hash3(t.i, t.j, 3, 401) - 0.5) * 0.3
        else:
            th = pieces._angle(t)
            fold = math.sin(th * 7.0 + fbm(x * 0.3, y * 0.15, z * 0.3, seed=402) * 3.0)
            v = 0.45 + 0.2 * fold + 0.12 * math.cos(th - pieces.LIGHT_ANGLE)
            v += 0.1 if (t.i + t.j) % 2 == 0 else -0.05          # coarse weave
            # frayed hem: the bottom rows of the base are ragged
            if t.cube.name == "base" and t.j == t.fh - 1 and hash3(t.i, 0, 7, 403) < 0.5:
                v -= 0.35
        return pick(SHROUD, v, t.tx, t.ty, dither=0.3)
    if _is_brass(src):
        return pick(SOOT_BRONZE, _lum(src) * 1.3, t.tx, t.ty, dither=0.2)
    return pick(DULL, _lum(src) * 3.0, t.tx, t.ty, dither=0.2)


def _shadow_px(t, src):
    if src[3] == 0:
        return src
    x, y, z = t.pos
    v = _lum(src) * 2.2 + (fbm(x * 0.25, y * 0.25, z * 0.25, seed=410) - 0.5) * 0.5
    col = pick(SMOKE, v, t.tx, t.ty, dither=0.3)
    # thick swirling wisps vs thin smoke
    wisp = fbm(x * 0.3 + 4, y * 0.12, z * 0.3, seed=411)
    a = 0.55 + 0.45 * clamp((wisp - 0.35) * 2.5)
    # dissolving toward the base
    if t.cube.name in ("base", "base_ring"):
        a *= 0.55 if t.cube.name == "base" else 0.75
    if _is_brass(src):
        col = mix(col, hexc("#5b2f86"), 0.5)
        a = max(a, 0.85)
    return col[:3] + (int(clamp(a) * 255),)


def _map(img, cubes, fn):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    px = img.load()
    for cube in cubes.values():
        for t in cube.texels():
            out.putpixel((t.tx, t.ty), fn(t, px[t.tx, t.ty]))
    return out


def _recolor(img, rgb, alpha_scale):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    src = img.load()
    for y in range(img.height):
        for x in range(img.width):
            c = src[x, y]
            if c[3]:
                lum = max(c[:3]) / 255.0
                out.putpixel((x, y), tuple(int(v * (0.55 + 0.45 * lum)) for v in rgb) + (int(c[3] * alpha_scale),))
    return out


def generate():
    out = {}
    tex, cubes = pieces.generate("bishop")
    base = "textures/entity/piece/bishop"
    out[base + "_scout.png"] = _map(tex[base + ".png"], cubes, _scout_px)
    out[base + "_scout_eyes.png"] = _recolor(tex[base + "_eyes.png"], SCOUT_EYE[:3], 0.9)
    out[base + "_scout_glow.png"] = _recolor(tex[base + "_glow.png"], (255, 140, 40), 0.7)

    tex, cubes = pieces.generate("queen")
    base = "textures/entity/piece/queen"
    out[base + "_shadow.png"] = _map(tex[base + ".png"], cubes, _shadow_px)
    out[base + "_shadow_eyes.png"] = _recolor(tex[base + "_eyes.png"], SHADOW_EYE[:3], 1.0)
    out[base + "_shadow_glow.png"] = _recolor(tex[base + "_glow.png"], (170, 80, 255), 1.0)
    return out
