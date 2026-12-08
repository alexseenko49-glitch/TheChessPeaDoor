"""v7 white pieces (ARCHITECTURE.md §46/§48): the black pieces repainted texel by texel in ivory marble + gold.

Same UV layout as the black pieces (the models are shared). Every texel is re-painted from the material the black
piece painter chose for it (texlib/pieces.py):
  lacquer     -> warm ivory marble (the lacquer's brightness mapped onto a marble ramp, soft grey-blue veins; the
                 black piece's cracks become fine veins)
  brass       -> polished gold
  ivory inlay -> onyx inlay (the checker bands invert: onyx / ivory)
  jewels      -> sapphires
  eyes        -> calm azure (dark sockets stay, so the face reads on the pale body)

    textures/entity/white_piece/white_<kind>.png         untamed
    textures/entity/white_piece/white_<kind>_tamed.png   tamed: a gold collar (pawn/bishop/queen/king), a gold
                                                         crest mane (knight), a gold band under the battlements (rook)
    textures/entity/white_piece/white_<kind>_eyes.png    emissive azure eyes
    textures/entity/white_piece/white_<kind>_glow.png    emissive gold inlay (wind-up telegraph, command, promote)
"""
import math

from PIL import Image

from . import javamodel, pieces
from .pixel import clamp, fbm, hexc, mix, pick, ramp

MARBLE = ramp("#7c776c", "#9c968a", "#b9b3a4", "#d0cabb", "#e2ddcf", "#efebe1", "#f8f5ee", "#fffdf9")
GOLD = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4")
ONYX = ramp("#08080c", "#121219", "#1d1d27", "#2a2a37")
SAPPHIRE = ramp("#06103a", "#0e2272", "#1d44b8", "#5a8cff")
AZURE = (120, 205, 255)
VEIN = hexc("#8e96a8")

TAMED = {"pawn": {"collar"}, "knight": {"mane", "head_mane"}, "bishop": {"collar", "collar_top"},
         "rook": {"flare"}, "queen": {"collar"}, "king": {"collar"}}


def _ebony_index(c):
    best, idx = 1e9, None
    for k, e in enumerate(pieces.EBONY):
        d = sum((a - b) ** 2 for a, b in zip(c[:3], e[:3]))
        if d < best:
            best, idx = d, k
    return idx if best < 40 else None


def _marble(t, v):
    x, y, z = t.pos
    col = pick(MARBLE, clamp(v), t.tx, t.ty, 0.25)
    vein = abs(fbm(x * 0.35 + 5, y * 0.2, z * 0.35, seed=771, octaves=4) - 0.5)
    if vein < 0.03:
        col = mix(col, VEIN, 0.4)
    return col


def _gold(t, extra=0.0):
    return pieces.metal(t, GOLD, 0.6, extra)


def _repaint(kind, t, px, tamed):
    """(body colour, eye rgba or None, glow rgba or None)."""
    eye = None
    if px.eye is not None:
        a = px.eye[3] if len(px.eye) > 3 else 255
        lum = max(px.eye[:3]) / 255.0
        eye = tuple(int(c * (0.6 + 0.4 * lum)) for c in AZURE) + (a,)
        if px.color == pieces.SOCKET or px.color == pieces.MOUTH:
            return hexc("#0d1420"), eye, None
    if tamed and t.cube.name in TAMED[kind] and t.face != "bottom":
        if kind == "rook" and t.is_side and t.j < 2:
            pass                                          # the rook's band sits on the lower half of the flare
        else:
            col = _gold(t, 0.08)
            if t.is_side and (t.i % 3 == 1) and t.j == t.fh - 1:
                col = pick(SAPPHIRE, 0.7, t.tx, t.ty, 0)  # little sapphire studs on the collar
            return col, eye, (255, 220, 120, 200)
    if px.glow == "brass":
        return _gold(t), eye, (255, 214, 120, 220)
    if px.glow == "ivory":
        return pick(ONYX, 0.35 + 0.4 * clamp(max(px.color[:3]) / 255.0), t.tx, t.ty, 0.2), eye, (255, 236, 190, 150)
    if isinstance(px.glow, tuple):
        lum = max(px.color[:3]) / 255.0
        return pick(SAPPHIRE, 0.3 + 0.7 * lum, t.tx, t.ty, 0), eye, SAPPHIRE[3][:3] + (255,)
    idx = _ebony_index(px.color)
    if idx is None:
        # crack chips / mouth / sockets: fine veins on marble, dark mouth stays dark
        if px.color == pieces.MOUTH:
            return hexc("#1a1418"), eye, None
        return mix(_marble(t, 0.55), VEIN, 0.55), eye, None
    v = 0.2 + 0.85 * idx / (len(pieces.EBONY) - 1)
    if idx == 0 and t.face != "bottom":
        return mix(_marble(t, 0.5), VEIN, 0.7), eye, None    # cracks become veins
    return _marble(t, v), eye, None


def generate_kind(kind):
    tex_w, tex_h, cubes = javamodel.load_model(pieces.MODEL_CLASS[kind])
    cracks = pieces._crack_sets(kind, cubes)
    imgs = {k: Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0)) for k in ("body", "tamed", "eyes", "glow")}
    for cube in cubes.values():
        for t in cube.texels():
            px = pieces._paint(kind, t, cracks)
            col, eye, glow = _repaint(kind, t, px, False)
            imgs["body"].putpixel((t.tx, t.ty), col[:3] + (255,))
            tcol, _, tglow = _repaint(kind, t, px, True)
            imgs["tamed"].putpixel((t.tx, t.ty), tcol[:3] + (255,))
            if eye:
                imgs["eyes"].putpixel((t.tx, t.ty), eye)
            if glow and px.glow is not None:
                imgs["glow"].putpixel((t.tx, t.ty), glow)
    b = f"textures/entity/white_piece/white_{kind}"
    return {b + ".png": imgs["body"], b + "_tamed.png": imgs["tamed"], b + "_eyes.png": imgs["eyes"],
            b + "_glow.png": imgs["glow"]}


def generate():
    out = {}
    for kind in pieces.KINDS:
        out.update(generate_kind(kind))
    return out
