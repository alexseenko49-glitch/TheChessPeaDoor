#!/usr/bin/env python3
"""Renders review images of every entity texture to build/texture-previews/.

For each model:
  <name>_uv.png    the texture enlarged on a checkerboard with every cube face outlined/labelled
  <name>_views.png the texture applied to the cubes in rest pose (front, right, back, left views,
                   ignoring the small rest rotations) plus the same views with the eyes texture lit

    python3 tools/textures/preview_uv.py            (all models)
    python3 tools/textures/preview_uv.py bishop     (only names containing "bishop")
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw  # noqa: E402

from texlib import javamodel, monster, pieces  # noqa: E402

OUT = os.path.join(javamodel.REPO, "build", "texture-previews")

FACE_COLORS = {
    "top": (80, 200, 255, 255), "bottom": (40, 90, 255, 255), "right": (255, 200, 40, 255),
    "front": (255, 60, 60, 255), "left": (80, 255, 120, 255), "back": (220, 90, 255, 255),
}

# Rest-pose origin of the part owning each cube (sum of PartPose offsets, rotations ignored).
# Preview only: keep in sync with the createBodyLayer() part offsets by hand.
def _monster_offsets(name):
    side = -1.0 if name.startswith("r_") else 1.0
    table = {
        "pelvis": (0, 3, 0), "spine": (0, 2, 0), "lower_ribs": (0, -3, 0), "ribcage": (0, -3, 0),
        "shoulder_blades": (0, -3, 0), "neck": (0, -12, -0.5), "skull": (0, -14, -0.5),
        "jaw": (0, -16, 1.0), "chin": (0, -16, 1.0),
    }
    if name in table:
        return table[name]
    if name == "crown_band" or name.startswith("spike"):
        return (0, -22, -0.5)
    base = name[2:]
    if base == "thigh":
        return (1.5 * side, 3, 0)
    if base == "shin":
        return (1.5 * side, 13, 0)
    if base == "foot":
        return (1.5 * side, 23, 0)
    if base in ("upper_arm", "shoulder"):
        return (5 * side, -11, 0)
    if base == "forearm":
        return (5 * side, 2, 0)
    if base == "palm":
        return (5 * side, 14, 0)
    if base.startswith("finger_"):
        f = int(base[-1])
        s = -side  # +1 = right
        return (5 * side + (f - 1) * s, 16, 0)
    if base == "thumb":
        return (5 * side - 1.5 * side, 14.5, -0.5)
    raise KeyError(name)


def _piece_offsets(kind):
    # body at (0,24,0); upper/head offsets per piece
    upper = {"pawn": -11, "knight": -7, "bishop": -11, "rook": -24, "queen": -21, "king": -27}[kind]
    head = {"pawn": -1, "knight": -12, "bishop": -10, "rook": -4, "queen": -8, "king": -8}[kind]
    upper_z = 0.5 if kind == "knight" else 0.0
    head_z = -0.5 if kind == "knight" else 0.0
    parts = pieces.PART_OF[kind]

    def offsets(name):
        part = parts.get(name, "body")
        y = 24.0
        z = 0.0
        x = 0.0
        if part in ("upper", "head", "jaw", "cross", "arm", "blade"):
            y += upper
            z += upper_z
        if part in ("head", "jaw", "cross"):
            y += head
            z += head_z
        if part == "jaw":
            z += -4.0
        if part == "cross":
            y += -8.0
        if part in ("arm", "blade"):
            x = -4.5 if name.startswith("r_") else 4.5
            y += -8.5
            if part == "blade":
                y += 8.0
        return (x, y - 24.0, z)
    return offsets


def checker_bg(w, h, cell=8):
    bg = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(bg)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            c = (60, 60, 66, 255) if (x // cell + y // cell) % 2 else (44, 44, 50, 255)
            d.rectangle([x, y, x + cell - 1, y + cell - 1], fill=c)
    return bg


def uv_sheet(tex, cubes, scale):
    w, h = tex.width * scale, tex.height * scale
    img = checker_bg(w, h, scale)
    img.alpha_composite(tex.resize((w, h), Image.NEAREST))
    d = ImageDraw.Draw(img)
    for cube in cubes.values():
        for face, (fx, fy, fw, fh) in cube.face_rects().items():
            d.rectangle([fx * scale, fy * scale, (fx + fw) * scale - 1, (fy + fh) * scale - 1],
                        outline=FACE_COLORS[face])
        ux, uy, _, _ = cube.island()
        d.text((ux * scale + 2, uy * scale + 1), cube.name, fill=(255, 255, 255, 255))
    return img


def render_views(tex, cubes, offsets, scale, eyes=None):
    """Orthographic rest-pose views: front, right side, back, left side."""
    views = []
    for view in ("front", "right", "back", "left"):
        quads = []
        for cube in cubes.values():
            ox, oy, oz = offsets(cube.name)
            fx, fy, fw, fh = cube.face_rects()[view]
            x0, y0, z0 = cube.x + ox, cube.y + oy, cube.z + oz
            if view == "front":
                sx, depth = x0, -z0
            elif view == "back":
                sx, depth = -(x0 + cube.w), z0 + cube.d
            elif view == "right":
                sx, depth = -(z0 + cube.d), -x0
            else:
                sx, depth = z0, x0 + cube.w
            quads.append((depth, sx, y0, (fx, fy, fw, fh)))
        quads.sort(key=lambda q: q[0])  # farthest first
        minx = min(q[1] for q in quads) - 2
        maxx = max(q[1] + q[3][2] for q in quads) + 2
        miny = min(q[2] for q in quads) - 2
        maxy = max(q[2] + q[3][3] for q in quads) + 2
        cw, ch = int((maxx - minx) * scale), int((maxy - miny) * scale)
        canvas = Image.new("RGBA", (cw, ch), (24, 24, 30, 255))
        for _, sx, sy, (fx, fy, fw, fh) in quads:
            for src in ([tex] + ([eyes] if eyes is not None else [])):
                part = src.crop((fx, fy, fx + fw, fy + fh)).resize((fw * scale, fh * scale), Image.NEAREST)
                canvas.alpha_composite(part, (int((sx - minx) * scale), int((sy - miny) * scale)))
        views.append(canvas)
    total_w = sum(v.width for v in views) + 10 * (len(views) - 1)
    total_h = max(v.height for v in views)
    sheet = Image.new("RGBA", (total_w, total_h), (16, 16, 20, 255))
    x = 0
    for v in views:
        sheet.alpha_composite(v, (x, 0))
        x += v.width + 10
    return sheet


def dark_scene(tex, eyes, factor=0.25):
    """Simulates night lighting: body darkened, emissive eyes added at full brightness."""
    dark = tex.copy()
    px = dark.load()
    for y in range(dark.height):
        for x in range(dark.width):
            r, g, b, a = px[x, y]
            px[x, y] = (int(r * factor), int(g * factor), int(b * factor), a)
    if eyes is not None:
        dark.alpha_composite(eyes)
    return dark


def main(argv):
    os.makedirs(OUT, exist_ok=True)
    flt = argv[1] if len(argv) > 1 else ""
    jobs = []
    if flt in "chess_monster":
        textures, cubes = monster.generate()
        jobs.append(("chess_monster", textures["textures/entity/chess_monster/chess_monster.png"],
                     textures["textures/entity/chess_monster/chess_monster_eyes.png"], None, cubes, _monster_offsets, 8))
    for kind in pieces.KINDS:
        if flt and flt not in kind:
            continue
        textures, cubes = pieces.generate(kind)
        base = f"textures/entity/piece/{kind}"
        jobs.append((kind, textures[base + ".png"], textures[base + "_eyes.png"], textures[base + "_glow.png"],
                     cubes, _piece_offsets(kind), 8 if kind == "pawn" else 6))
    for name, tex, eyes, glow, cubes, offsets, scale in jobs:
        uv_sheet(tex, cubes, scale).save(os.path.join(OUT, f"{name}_uv.png"))
        lit = render_views(tex, cubes, offsets, scale)
        night = render_views(dark_scene(tex, eyes), cubes, offsets, scale)
        rows = [lit, night]
        if glow is not None:
            rows.append(render_views(dark_scene(tex, glow, 0.25), cubes, offsets, scale))
        sheet = Image.new("RGBA", (max(r.width for r in rows), sum(r.height for r in rows) + 10 * len(rows)), (10, 10, 12, 255))
        y = 0
        for r in rows:
            sheet.alpha_composite(r, (0, y))
            y += r.height + 10
        sheet.save(os.path.join(OUT, f"{name}_views.png"))
        print("preview", name)


if __name__ == "__main__":
    main(sys.argv)
