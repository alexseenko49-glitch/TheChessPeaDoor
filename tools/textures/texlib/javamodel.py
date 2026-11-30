"""Reads cube geometry and box-UV offsets straight from a Java model's createBodyLayer().

Models are written with the named overload
    .addBox("name", x, y, z, w, h, d, [new CubeDeformation(..),] u, v)
and loops for left/right limbs use the pattern
    .addBox(p + "thigh", ..., side == 0 ? 56 : 0, side == 0 ? 0 : 16)
or a per-side table (int[][] fingerUv). This parser understands exactly those forms so that the
Java file stays the single source of truth for texture layout.
"""
import os
import re

from .boxuv import Cube

REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
MODEL_DIR = os.path.join(REPO, "src", "client", "java", "com", "thechesspeadoor", "client", "render", "model")

_NUM = r"-?\d+(?:\.\d+)?F?"
_ADDBOX = re.compile(
    r"\.addBox\(\s*(?P<name>(?:p\s*\+\s*)?\"[\w]+\")\s*,"
    r"\s*(?P<x>" + _NUM + r")\s*,\s*(?P<y>" + _NUM + r")\s*,\s*(?P<z>" + _NUM + r")\s*,"
    r"\s*(?P<w>\d+)\s*,\s*(?P<h>\d+)\s*,\s*(?P<d>\d+)\s*,"
    r"(?:\s*new CubeDeformation\([^)]*\)\s*,)?"
    r"\s*(?P<u>[^,]+?)\s*,\s*(?P<v>[^)]+?)\s*\)"
)
_TEXSIZE_W = re.compile(r"TEXTURE_WIDTH\s*=\s*(\d+)")
_TEXSIZE_H = re.compile(r"TEXTURE_HEIGHT\s*=\s*(\d+)")
_TERNARY = re.compile(r"side\s*==\s*0\s*\?\s*(\d+)\s*:\s*(\d+)")
_FINGER_TABLE = re.compile(r"fingerUv\s*=\s*side\s*==\s*0\s*\?\s*new int\[\]\[\]\s*\{(?P<a>.*?)\}\s*:\s*new int\[\]\[\]\s*\{(?P<b>.*?)\};", re.S)


def _f(s):
    return float(s.rstrip("F"))


def _resolve(expr, side, finger_tables, finger_index):
    expr = expr.strip()
    if re.fullmatch(r"\d+", expr):
        return int(expr)
    m = _TERNARY.fullmatch(expr)
    if m:
        return int(m.group(1) if side == 0 else m.group(2))
    m = re.fullmatch(r"fingerUv\[f\]\[(\d)\]", expr)
    if m:
        return finger_tables[side][finger_index][int(m.group(1))]
    raise ValueError("cannot resolve UV expression: " + expr)


def _parse_table(body):
    return [tuple(int(v) for v in row.split(",")) for row in re.findall(r"\{\s*(\d+\s*,\s*\d+)\s*\}", body)]


def load_model(class_name):
    """Returns (tex_w, tex_h, {cube_name: Cube}) for e.g. 'ChessMonsterModel'."""
    path = os.path.join(MODEL_DIR, class_name + ".java")
    src = open(path, encoding="utf-8").read()
    tex_w = int(_TEXSIZE_W.search(src).group(1))
    tex_h = int(_TEXSIZE_H.search(src).group(1))
    finger_tables = None
    m = _FINGER_TABLE.search(src)
    if m:
        finger_tables = [_parse_table(m.group("a")), _parse_table(m.group("b"))]
    cubes = {}
    for m in _ADDBOX.finditer(src):
        raw = m.group("name")
        geo = (_f(m.group("x")), _f(m.group("y")), _f(m.group("z")),
               int(m.group("w")), int(m.group("h")), int(m.group("d")))
        if raw.startswith("p"):
            base = re.search(r"\"(\w+)\"", raw).group(1)
            for side, prefix in ((0, "r_"), (1, "l_")):
                if base.startswith("finger_"):
                    for f in range(3):
                        name = prefix + "finger_" + str(f)
                        u = _resolve(m.group("u"), side, finger_tables, f)
                        v = _resolve(m.group("v"), side, finger_tables, f)
                        x = geo[0]
                        cubes[name] = Cube(name, x, geo[1], geo[2], geo[3], geo[4], geo[5], u, v)
                else:
                    name = prefix + base
                    u = _resolve(m.group("u"), side, finger_tables, 0)
                    v = _resolve(m.group("v"), side, finger_tables, 0)
                    x = geo[0]
                    cubes[name] = Cube(name, x, geo[1], geo[2], geo[3], geo[4], geo[5], u, v)
        else:
            name = raw.strip('"')
            u = _resolve(m.group("u"), 0, finger_tables, 0)
            v = _resolve(m.group("v"), 0, finger_tables, 0)
            cubes[name] = Cube(name, *geo, u, v)
    if not cubes:
        raise ValueError("no cubes parsed from " + path)
    _validate(class_name, tex_w, tex_h, cubes)
    return tex_w, tex_h, cubes


def _validate(class_name, tex_w, tex_h, cubes):
    """Fails loudly if two cubes' UV islands overlap or leave the texture."""
    owner = {}
    for cube in cubes.values():
        for face, (fx, fy, fw, fh) in cube.face_rects().items():
            for yy in range(fy, fy + fh):
                for xx in range(fx, fx + fw):
                    if not (0 <= xx < tex_w and 0 <= yy < tex_h):
                        raise ValueError(f"{class_name}: {cube.name}.{face} outside texture at {xx},{yy}")
                    prev = owner.get((xx, yy))
                    if prev is not None and prev != cube.name:
                        raise ValueError(f"{class_name}: UV overlap {prev} / {cube.name} at {xx},{yy}")
                    owner[(xx, yy)] = cube.name
