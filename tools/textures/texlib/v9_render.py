"""v9 entity render art (ARCHITECTURE.md §60/§63).

textures/entity/white_piece/white_<kind>_sleep.png
    Closed-eye overlay of the sleeping white pieces (PieceAction.SLEEP), same UV as the piece texture: every glowing
    eye texel of white_<kind>_eyes.png becomes an ivory lid, the lowest texel of each eye column a dark lash line, and
    the texel above each eye a soft lid shadow. Drawn as a cutout model copy by WhitePieceRenderer while asleep (the
    emissive eyes are switched off).

textures/entity/piece/shackles/<kind>.png  (128x64, PieceArmorModel UV: only the `boots` slot is painted)
    Rusty iron shackle band with rivets round the base of a captured black piece (tag `thechesspeadoor.prisoner`).
textures/entity/piece/shackle_chain.png    (32x16, ShackleChainModel: three links trailing back to an iron ball)
"""
from PIL import Image

from . import v8_armor
from .boxuv import Cube
from .pixel import hash3, hexc, mix, pick, ramp

KINDS = ["pawn", "knight", "bishop", "rook", "queen", "king"]
LID = ramp("#9c937f", "#c9c1aa", "#ddd6c0", "#ebe5d2")
LASH = hexc("#2a2230")
SHACKLE = ramp("#1e1a18", "#2f2925", "#433a33", "#5a4c41", "#6f6153", "#8a7c6c", "#a89a88", "#c4b8a6")
RUST = ramp("#4a2410", "#6e3816", "#93501f")


def sleep_overlay(eyes):
    w, h = eyes.size
    lit = {(x, y) for y in range(h) for x in range(w) if eyes.getpixel((x, y))[3] > 0}
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for (x, y) in lit:
        if (x, y + 1) in lit:
            img.putpixel((x, y), LID[2])
        else:
            img.putpixel((x, y), LASH)
        if y > 0 and (x, y - 1) not in lit:
            img.putpixel((x, y - 1), LID[1])                  # heavy upper lid shadow
    return img


def shackle_textures():
    geo = v8_armor.load_armor()
    v8_armor.MATERIALS["shackle"] = (SHACKLE, 0.45, 0.35)
    try:
        out = {}
        for kind in KINDS:
            img = Image.new("RGBA", (v8_armor.TEX_W, v8_armor.TEX_H), (0, 0, 0, 0))
            for cube in geo[kind]["boots"]:
                for t in cube.texels():
                    c = v8_armor.paint(t, "shackle", "boots")
                    x, y, z = t.pos
                    if hash3(x * 5, y * 5, z * 5, 9401) > 0.82 and t.face != "bottom":
                        c = mix(c, pick(RUST, hash3(x, y, z, 9402), t.tx, t.ty, 0.2), 0.6)   # rust blotches
                    if cube.name == "boots_toe" and t.face != "bottom":                       # the padlock
                        c = pick(ramp("#5a4410", "#8a6a1c", "#b8902c", "#d8b450"), 0.55 + 0.3 * (t.j == 0),
                                 t.tx, t.ty, 0.2)
                    img.putpixel((t.tx, t.ty), tuple(c[:3]) + (255,))
            out[f"textures/entity/piece/shackles/{kind}.png"] = img
        return out
    finally:
        del v8_armor.MATERIALS["shackle"]


# ShackleChainModel cubes (keep in sync with the Java model)
CHAIN_CUBES = [
    Cube("link_0", -0.5, -0.5, 0.0, 1, 1, 2, 0, 0),
    Cube("link_1", -0.5, 0.25, 1.5, 1, 1, 2, 0, 3),
    Cube("link_2", -0.5, 0.25, 3.5, 1, 1, 2, 0, 6),
    Cube("ball", -1.5, -1.75, 5.5, 3, 3, 3, 8, 0),
]


def shackle_chain():
    img = Image.new("RGBA", (32, 16), (0, 0, 0, 0))
    for cube in CHAIN_CUBES:
        for t in cube.texels():
            v = 0.55 if t.face == "top" else 0.2 if t.face == "bottom" else 0.4
            if cube.name.startswith("link"):
                v += 0.15 if (t.i + t.j) % 2 == 0 else -0.05          # ring highlights
            else:
                v += 0.12 * (1 - t.j / max(1, t.fh - 1)) - 0.1 * (t.i / max(1, t.fw - 1))
                if hash3(t.tx, t.ty, 1, 9403) > 0.8:
                    img.putpixel((t.tx, t.ty), RUST[1])
                    continue
            img.putpixel((t.tx, t.ty), pick(SHACKLE, v, t.tx, t.ty, 0.2))
    return img


def generate(outputs):
    out = {}
    for kind in KINDS:
        eyes = outputs[f"textures/entity/white_piece/white_{kind}_eyes.png"]
        out[f"textures/entity/white_piece/white_{kind}_sleep.png"] = sleep_overlay(eyes.convert("RGBA"))
    out.update(shackle_textures())
    out["textures/entity/piece/shackle_chain.png"] = shackle_chain()
    return out
