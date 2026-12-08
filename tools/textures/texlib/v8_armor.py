"""v8 armour of the white pieces + the garrison pennant (ARCHITECTURE.md §55/§57).

The plates are the cubes of src/client/java/.../render/model/PieceArmorModel.java (one section per kind:
`private static void <kind>(PartDefinition r)`, slot parts helmet / chestplate / leggings / boots). Every texel is
painted from its cube (slot from the name prefix helm_ / chest_ / legs_ / boots_) and its place on the cube, per
material:

  leather     undyed light hide, greyscale (the renderer tints it with the dye colour, vanilla default #A06540),
              stitched rims, a darker welt line
  chainmail   steel rings with see-through holes (cutout), solid riveted rims
  copper      warm copper plates with a few verdigris freckles
  iron        bright steel plates, bevelled rims, rivets, lames on the cuirass
  gold        polished gold with a deep shadow tone
  diamond     faceted cyan plates with sparkles
  netherite   dark charcoal plates with a warm ember sheen on the rims
  turtle      green scute plates (turtle helmet)
  rookite     the mod's rookite: violet-black metal with a purple sheen and ivory inlay rims
  knight      the mod's knight set: ebony lacquer plates with brass rims

    textures/entity/white_piece/armor/<kind>_<material>.png   128x64
    textures/entity/white_piece/garrison_flag.png             32x16 (GarrisonFlagModel: gilt staff, white pennant
                                                              with a small gold rook, swallow-tailed)
"""
import math
import os
import re

from PIL import Image

from .boxuv import Cube
from .javamodel import MODEL_DIR, _ADDBOX, _f, _validate
from .pieces import LIGHT_ANGLE, SPEC_ANGLE, _angle
from .pixel import clamp, hash3, hexc, mix, pick, ramp

KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]
TEX_W, TEX_H = 128, 64

MATERIALS = {
    #             palette (dark -> light)                                                              base  spec
    "leather": (ramp("#4a4a4a", "#636363", "#7c7c7c", "#959595", "#adadad", "#c4c4c4", "#d8d8d8", "#ececec"), 0.62, 0.15),
    "chainmail": (ramp("#1d2026", "#30343c", "#474c56", "#636873", "#828893", "#a3a9b3", "#c6cbd3", "#e9ecf0"), 0.6, 0.45),
    "copper": (ramp("#3a1a0e", "#5e2a15", "#86401f", "#ad5a2c", "#cf7a3f", "#e69a5c", "#f4bd88", "#ffe0bf"), 0.55, 0.5),
    "iron": (ramp("#2b2e34", "#464a52", "#636872", "#838893", "#a4a9b2", "#c3c7ce", "#dfe2e6", "#f7f8fa"), 0.6, 0.55),
    "gold": (ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4"), 0.55, 0.6),
    "diamond": (ramp("#0b3b3f", "#0f5d63", "#14858b", "#1fb0b3", "#3ed2cf", "#7ae9e3", "#c0fbf6", "#f2fffd"), 0.55, 0.6),
    "netherite": (ramp("#141114", "#1f1a1e", "#2b2429", "#3a3036", "#4b3f45", "#5f5157", "#7a686d", "#97848a"), 0.5, 0.45),
    "turtle": (ramp("#0e2b10", "#16401a", "#1f5a24", "#2b7630", "#3c923e", "#58ad53", "#80c771", "#b5e3a0"), 0.55, 0.3),
    "rookite": (ramp("#16141f", "#211e2d", "#2e2a3e", "#3d3851", "#4e4766", "#625a7d", "#7c7398", "#9c93b8", "#c3bbdb",
                     "#ebe6f8"), 0.55, 0.5),
    "knight": (ramp("#060508", "#0f0c13", "#1a1520", "#28212f", "#3a3045", "#54486a", "#7a6d92"), 0.5, 0.45),
}
TRIM = {
    "rookite": ramp("#6e6553", "#958b74", "#bcb197", "#d9d0b6", "#efe9d6"),      # ivory inlay rims
    "knight": ramp("#3b2a10", "#6a4c1d", "#987030", "#c49a48", "#e6c46e"),       # brass rims
    "netherite": ramp("#2b1d14", "#4a2e1c", "#6f4426", "#9a6236", "#c88a4c"),    # ember-warm rims
    "gold": ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449"),
}
SHEEN = ramp("#5b2a96", "#7d44c4", "#a16ee6", "#c8a4ff")
VERDIGRIS = ramp("#2b6d5e", "#3f937d", "#68b79c")
SPARKLE = hexc("#ffffff")


# ------------------------------------------------------------------------------------------ Java geometry

def load_armor():
    """{kind: {slot: [Cube]}} parsed from PieceArmorModel.java (validated per kind: no UV overlaps)."""
    src = open(os.path.join(MODEL_DIR, "PieceArmorModel.java"), encoding="utf-8").read()
    sections = list(re.finditer(r"private static void (\w+)\(PartDefinition r\)\s*\{", src))
    out = {}
    for k, m in enumerate(sections):
        body = src[m.end(): sections[k + 1].start() if k + 1 < len(sections) else len(src)]
        slots = {}
        for sm in re.finditer(r'addOrReplaceChild\("(\w+)",\s*CubeListBuilder\.create\(\)(.*?)PartPose\.ZERO', body, re.S):
            cubes = []
            for c in _ADDBOX.finditer(sm.group(2)):
                cubes.append(Cube(c.group("name").strip('"'), _f(c.group("x")), _f(c.group("y")), _f(c.group("z")),
                                  int(c.group("w")), int(c.group("h")), int(c.group("d")),
                                  int(c.group("u")), int(c.group("v"))))
            slots[sm.group(1)] = cubes
        _validate("PieceArmorModel." + m.group(1), TEX_W, TEX_H,
                  {c.name: c for cl in slots.values() for c in cl})
        out[m.group(1)] = slots
    return out


# ------------------------------------------------------------------------------------------ painting

def _shade(t, base, spec):
    """Metal-ish value of a texel: lit top, dark bottom, cylindrical highlight round the piece."""
    x, y, z = t.pos
    if t.face == "top":
        l, r, tp, bt = t.edge()
        v = base + 0.16 + (0.1 if min(l, r, tp, bt) == 0 else 0.0)
        v += 0.1 * max(0.0, math.cos(math.atan2(x, -z) - LIGHT_ANGLE))
    elif t.face == "bottom":
        v = base - 0.38
    else:
        th = _angle(t)
        v = base + 0.16 * math.cos(th - LIGHT_ANGLE) + spec * max(0.0, math.cos(th - SPEC_ANGLE)) ** 16
        v += 0.08 * (0.5 - t.height_frac)
    v += (hash3(x * 4, y * 4, z * 4, 811) - 0.5) * 0.08
    return v


def _rim(t):
    """'top' / 'bottom' rim row of a side face, 'edge' border of a top face, else None."""
    l, r, tp, bt = t.edge()
    if t.is_side:
        if t.fh >= 3 and tp == 0:
            return "top"
        if t.fh >= 3 and bt == 0:
            return "bottom"
        if t.fh == 2:
            return "top" if tp == 0 else "bottom"
        return None
    if t.face == "top" and min(l, r, tp, bt) == 0 and t.fw > 2 and t.fh > 2:
        return "edge"
    return None


def _rivet(t):
    """Rivet heads along the middle row of bands / plates (every 4 px round the piece)."""
    if not t.is_side or t.fh < 3:
        return False
    x, y, z = t.pos
    mid = t.j == t.fh // 2
    along = t.i if t.face in ("front", "back") else t.i + 1
    return mid and along % 4 == 1 and 0 < t.i < t.fw - 1


def paint(t, material, slot):
    """RGBA of one armour texel."""
    pal, base, spec = MATERIALS[material]
    trim = TRIM.get(material, pal)
    x, y, z = t.pos
    v = _shade(t, base, spec)
    rim = _rim(t)
    name = t.cube.name

    # ---------------------------------------------------------------- chainmail: rings + holes, solid rims
    if material == "chainmail":
        if rim is None and t.face != "bottom":
            ring = (t.i + (t.j % 2)) % 2 == 0
            if not ring:
                if (t.i + t.j * 3) % 4 == 0:
                    return (0, 0, 0, 0)                     # see-through link gap
                return pick(pal, v - 0.32, t.tx, t.ty, 0.2)
            return pick(pal, v + 0.06, t.tx, t.ty, 0.2)
        return pick(pal, v + (0.12 if rim in ("top", "edge") else -0.08), t.tx, t.ty, 0.2)

    # ---------------------------------------------------------------- leather: stitched hide
    if material == "leather":
        v += (hash3(x * 7, y * 7, z * 7, 812) - 0.5) * 0.1
        if rim == "top" or rim == "edge":
            v += 0.08
            if (t.i + t.j) % 2 == 0:
                v -= 0.28                                   # stitches
        elif rim == "bottom":
            v -= 0.12
        if t.is_side and t.fh >= 4 and t.j == t.fh // 2:
            v -= 0.1                                        # welt line
        return pick(pal, v, t.tx, t.ty, 0.25)

    # ---------------------------------------------------------------- plate materials
    col_pal = pal
    if rim is not None and material in TRIM:
        col_pal = trim
        v = v + 0.1
    elif rim == "top" or rim == "edge":
        v += 0.14                                           # bevel catching the light
    elif rim == "bottom":
        v -= 0.16
    # lames: horizontal seams on tall chest plates; a centre ridge on fronts
    if slot == "chestplate" and t.is_side and t.fh >= 4 and rim is None and (t.j % 2 == 0):
        v -= 0.07
    if t.face == "front" and t.fw >= 5 and t.i == t.fw // 2 and rim is None and slot in ("chestplate", "helmet"):
        v += 0.12
    col = pick(col_pal, v, t.tx, t.ty, 0.25)
    if _rivet(t) and slot in ("chestplate", "leggings", "boots"):
        col = pick(trim, 0.95, 0, 0, 0)
    # material accents
    if material == "copper" and hash3(x * 5, y * 5, z * 5, 813) > 0.93 and rim is None:
        col = pick(VERDIGRIS, 0.4 + 0.6 * hash3(x, y, z, 814), t.tx, t.ty, 0.2)
    if material == "diamond":
        facet = (math.floor(x + y * 0.5) + math.floor(z - y * 0.5)) % 2
        col = pick(pal, v + (0.08 if facet else -0.04), t.tx, t.ty, 0.2)
        if hash3(x * 9, y * 9, z * 9, 815) > 0.95:
            col = SPARKLE
    if material == "rookite" and t.is_side and rim is None:
        sheen = max(0.0, math.cos(_angle(t) - SPEC_ANGLE - 0.6)) ** 6
        if sheen > 0.3:
            col = mix(col, pick(SHEEN, sheen, t.tx, t.ty, 0.2), 0.55 * sheen)
    if material == "netherite" and rim is None and hash3(x * 3, y * 3, z * 3, 816) > 0.9:
        col = mix(col, (0, 0, 0, 255), 0.35)                # forged pits
    if material == "turtle" and t.is_side and rim is None:
        hexcell = (math.floor(x / 3.0) + math.floor(y / 2.0)) % 2
        col = mix(col, (0, 0, 0, 255), 0.18 if hexcell else 0.0)
    if material == "gold" and t.is_side and rim is None and hash3(x * 6, y * 6, z * 6, 817) > 0.96:
        col = pick(pal, 1.0, 0, 0, 0)
    # the helmet crest / spike / toe caps: brighter accents
    if name in ("helm_crest", "helm_spike", "boots_toe", "chest_boss", "chest_plate") and t.face != "bottom":
        col = pick(col_pal if rim is None else trim, v + 0.1, t.tx, t.ty, 0.2)
    return col


def armor_textures():
    out = {}
    geo = load_armor()
    for kind in KINDS:
        for material in MATERIALS:
            img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
            for slot, cubes in geo[kind].items():
                for cube in cubes:
                    for t in cube.texels():
                        c = paint(t, material, slot)
                        img.putpixel((t.tx, t.ty), tuple(c[:3]) + ((c[3],) if len(c) > 3 else (255,)))
            out[f"textures/entity/white_piece/armor/{kind}_{material}.png"] = img
    return out


# ------------------------------------------------------------------------------------------ garrison pennant

GOLD = ramp("#4a3008", "#7a540e", "#a8781a", "#d2a12c", "#ecc449", "#fbe07c", "#fff4c4")
CLOTH = ramp("#8f8a80", "#b4afa4", "#d3cfc5", "#e9e6df", "#f7f5f0", "#ffffff")

# 8x6 pennant face: '.' = cut away (swallow tail), 'w' cloth, 'g' gold rook, 'h' hem
PENNANT = [
    "hwwwwwww",
    "hwwgwgww",
    "hwwgggw.",
    "hwwgggw.",
    "hwgggggw",
    "hwwwwwww",
]


def garrison_flag():
    img = Image.new("RGBA", (32, 16), (0, 0, 0, 0))
    # staff: box UV 1x14x1 at (0,0): top (1,0) bottom (2,0), sides at y 1..14, x 0..3
    for y in range(0, 15):
        for x in range(0, 4):
            if y == 0 and x not in (1, 2):
                continue
            v = 0.45 + (0.25 if x == 1 else 0.0) - (0.2 if x == 3 else 0.0) + 0.05 * math.sin(y * 1.3)
            img.putpixel((x, y), pick(GOLD, v, x, y, 0.2))
    # finial 2x2x2 at (4,0): island 8x4
    for y in range(0, 4):
        for x in range(4, 12):
            if y < 2 and x not in (6, 7, 8, 9):
                continue
            img.putpixel((x, y), pick(GOLD, 0.75 if y < 2 else 0.55 + 0.15 * ((x % 2) == 0), x, y, 0.2))
    # pennant 8x6x0 at (4,4): front face (4,4) 8x6, back face (12,4) 8x6 (mirrored: col 0 = +x end)
    for j, row in enumerate(PENNANT):
        for i, ch in enumerate(row):
            if ch == ".":
                continue
            wave = 0.08 * math.sin(i * 1.1 + j * 0.3)
            if ch == "w":
                c = pick(CLOTH, 0.72 + wave - 0.08 * (j == 5), i, j, 0.2)
            elif ch == "h":
                c = pick(CLOTH, 0.4, i, j, 0.0)
            else:
                c = pick(GOLD, 0.7 + wave, i, j, 0.15)
            img.putpixel((4 + i, 4 + j), c)
            img.putpixel((12 + (7 - i), 4 + j), c)
    return img


def generate():
    out = armor_textures()
    out["textures/entity/white_piece/garrison_flag.png"] = garrison_flag()
    return out
