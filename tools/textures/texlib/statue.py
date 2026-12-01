"""The petrified Chess Monster: a carved grey stone version of the monster texture (same 64x64 UV) and the
seven cutout "stone is spreading" stages drawn over the living monster while it is PETRIFYING.

chess_monster_statue.png   every texel of the monster re-cut in weathered grey stone: the painted values
                           become relief (light checker patches stay as pale inlay, sockets and the maw
                           become deep carved shadow), plus chisel highlights on the edges and hairline
                           cracks that wrap around the cubes.
chess_monster_petrify_k    (k = 1..7) the statue texels whose spread value is below k/8 (stone climbs from
                           the feet with a ragged front), everything else transparent; stage 8 is the
                           full statue texture.
"""
from PIL import Image

from . import monster
from .pixel import clamp, fbm, hash3, mix, pick, ramp

STONE = ramp("#141416", "#202022", "#2d2c2e", "#3b3a3b", "#4a4847", "#5a5856", "#6b6966", "#7d7b77",
             "#908d88", "#a4a19b", "#b9b6af")
DUST = (196, 192, 184, 255)
STAGES = 8


def _lum(c):
    return (0.3 * c[0] + 0.55 * c[1] + 0.15 * c[2]) / 255.0


def _world(t):
    ox, oy, oz = monster.rest_offset(t.cube.name)
    x, y, z = t.pos
    return x + ox, y + oy, z + oz


def _stone(t, src):
    wx, wy, wz = _world(t)
    lum = _lum(src)
    # compress the skin values into stone relief: the painted contrast survives, softened
    v = 0.3 + lum * 0.95
    if lum < 0.05:
        v = 0.08          # sockets, the maw: deep carved shadow
    if t.face == "top":
        v += 0.1
    elif t.face == "bottom":
        v -= 0.15
    if t.is_side:
        l, r, top, bottom = t.edge()
        if top == 0:
            v += 0.08     # chisel highlight
        if t.fw > 1 and (l == 0 or r == 0):
            v -= 0.05
        v -= 0.06 * t.height_frac
    # weathering: big soft stains, fine grit
    v += (fbm(wx * 0.18, wy * 0.18, wz * 0.18, seed=71) - 0.5) * 0.22
    v += (hash3(wx * 4, wy * 4, wz * 4, 72) - 0.5) * 0.07
    # hairline cracks (ridged noise in world space, so they run across cube edges)
    ridge = abs(fbm(wx * 0.21 + 3, wy * 0.13, wz * 0.21, seed=73) - 0.5)
    if ridge < 0.014:
        v -= 0.28
    elif ridge < 0.024:
        v += 0.07
    col = pick(STONE, v, t.tx, t.ty, dither=0.3)
    # a faint green-grey lichen bloom low on the legs and feet
    if wy > 14 and fbm(wx * 0.5, wy * 0.5, wz * 0.5, seed=74) > 0.66:
        col = mix(col, (88, 96, 78, 255), 0.35)
    return col


def _spread(t):
    """0 at the soles, 1 at the crown, with a ragged noisy front."""
    wx, wy, wz = _world(t)
    height = clamp((24.0 - wy) / 50.0)
    return height * 0.8 + fbm(wx * 0.35, wy * 0.35, wz * 0.35, seed=75) * 0.3


def generate(monster_body, cubes):
    w, h = monster_body.size
    statue = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    spread = {}
    src = monster_body.load()
    for cube in cubes.values():
        for t in cube.texels():
            statue.putpixel((t.tx, t.ty), _stone(t, src[t.tx, t.ty]))
            spread[(t.tx, t.ty)] = _spread(t)
    # rank-normalise so every stage turns about 1/8 of the body to stone
    order = sorted(spread, key=lambda k: spread[k])
    rank = {k: i / max(1, len(order) - 1) for i, k in enumerate(order)}
    out = {"textures/entity/chess_monster/chess_monster_statue.png": statue}
    spx = statue.load()
    for k in range(1, STAGES):
        img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        limit = k / STAGES
        for xy, r in rank.items():
            if r < limit - 0.025:
                img.putpixel(xy, spx[xy])
            elif r < limit:
                img.putpixel(xy, mix(spx[xy], DUST, 0.55))   # the pale, powdery advancing edge
        out[f"textures/entity/chess_monster/chess_monster_petrify_{k}.png"] = img
    return out
