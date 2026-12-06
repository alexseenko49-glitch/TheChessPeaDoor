"""Full model-hierarchy reader + software renderer for review previews of the v3 models.

parse(class_name) reads createBodyLayer() of a Java model written in the plain style

    PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
            .addBox("name", x, y, z, w, h, d, [new CubeDeformation(..),] u, v) ...,
            PartPose.offsetAndRotation(x, y, z, xr, yr, zr));      // or .offset(..) / .rotation(..) / ZERO

and returns the part tree (pivots, rest rotations, cubes). render() rasterises the posed model exactly like
ModelPart does (translate pivot/16, rotate ZYX, box UV polygons with Minecraft's UV corner mapping) with a
z-buffer, so previews show rotated wings, legs and helmets correctly; extra pose deltas can be applied per
part to preview animation poses.
"""
import math
import os
import re

import numpy as np
from PIL import Image

from .boxuv import Cube
from .javamodel import MODEL_DIR, _ADDBOX, _TEXSIZE_H, _TEXSIZE_W, _f, _validate

_CHILD = re.compile(
    r"(?:PartDefinition\s+(?P<var>\w+)\s*=\s*)?(?P<parent>[\w.()]+?)\.addOrReplaceChild\(\s*\"(?P<name>\w+)\"\s*,"
    r"\s*CubeListBuilder\.create\(\)(?P<cubes>.*?),\s*PartPose\.(?P<pose>ZERO|offset|offsetAndRotation|rotation)"
    r"(?:\((?P<args>[^)]*)\))?\s*\)\s*;", re.S)


class Part:
    def __init__(self, name, parent, pivot, rot, cubes):
        self.name, self.parent, self.pivot, self.rot, self.cubes = name, parent, pivot, rot, cubes
        self.children = []


def _num(s):
    s = s.strip()
    m = re.fullmatch(r"(-?)(?:\(float\)\s*)?Math\.PI\s*(?:/\s*([\d.]+)F?)?", s)
    if m:
        v = math.pi / (float(m.group(2)) if m.group(2) else 1.0)
        return -v if m.group(1) else v
    return _f(s)


def parse(class_name):
    path = os.path.join(MODEL_DIR, class_name + ".java")
    src = open(path, encoding="utf-8").read()
    body = src[src.index("createBodyLayer"):]
    tex_w = int(_TEXSIZE_W.search(src).group(1))
    tex_h = int(_TEXSIZE_H.search(src).group(1))
    var_to_part = {"mesh.getRoot()": None}
    parts = {}
    all_cubes = {}
    for m in _CHILD.finditer(body):
        parent_var = m.group("parent")
        parent = var_to_part.get(parent_var, parent_var)
        if parent_var not in var_to_part:
            raise ValueError(f"{class_name}: unknown parent variable {parent_var}")
        args = [_num(a) for a in (m.group("args") or "").split(",") if a.strip()]
        pose = m.group("pose")
        pivot, rot = (0.0, 0.0, 0.0), (0.0, 0.0, 0.0)
        if pose == "offset":
            pivot = tuple(args[:3])
        elif pose == "offsetAndRotation":
            pivot, rot = tuple(args[:3]), tuple(args[3:6])
        elif pose == "rotation":
            rot = tuple(args[:3])
        cubes = []
        for c in _ADDBOX.finditer(m.group("cubes")):
            name = c.group("name").strip('"')
            cube = Cube(name, _f(c.group("x")), _f(c.group("y")), _f(c.group("z")), int(c.group("w")),
                        int(c.group("h")), int(c.group("d")), int(c.group("u")), int(c.group("v")))
            cubes.append(cube)
            if name in all_cubes:
                raise ValueError(f"{class_name}: duplicate cube name {name}")
            all_cubes[name] = cube
        part = Part(m.group("name"), parent, pivot, rot, cubes)
        parts[part.name] = part
        if m.group("var"):
            var_to_part[m.group("var")] = part.name
        if parent is not None:
            parts[parent].children.append(part.name)
    _validate(class_name, tex_w, tex_h, all_cubes)
    owner = {c.name: p.name for p in parts.values() for c in p.cubes}
    return Rig(class_name, tex_w, tex_h, parts, all_cubes, owner)


def _rot_zyx(xr, yr, zr):
    cx, sx = math.cos(xr), math.sin(xr)
    cy, sy = math.cos(yr), math.sin(yr)
    cz, sz = math.cos(zr), math.sin(zr)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


class Rig:
    def __init__(self, name, tex_w, tex_h, parts, cubes, owner):
        self.name, self.tex_w, self.tex_h, self.parts, self.cubes, self.owner = name, tex_w, tex_h, parts, cubes, owner

    def world_matrices(self, pose=None):
        """{part: 4x4 matrix} in model units (pivots in px). pose: {part: dict(x,y,z,xr,yr,zr,sx,sy,sz)} deltas."""
        pose = pose or {}
        out = {}

        def visit(name, parent_m):
            p = self.parts[name]
            d = pose.get(name, {})
            if d.get("hide"):
                out[name] = None
                return
            px, py, pz = p.pivot
            m = np.eye(4)
            m[:3, 3] = (px + d.get("x", 0.0), py + d.get("y", 0.0), pz + d.get("z", 0.0))
            r = _rot_zyx(p.rot[0] + d.get("xr", 0.0), p.rot[1] + d.get("yr", 0.0), p.rot[2] + d.get("zr", 0.0))
            rm = np.eye(4)
            rm[:3, :3] = r
            sm = np.diag([d.get("sx", 1.0), d.get("sy", 1.0), d.get("sz", 1.0), 1.0])
            world = parent_m @ m @ rm @ sm
            out[name] = world
            for c in p.children:
                visit(c, world)

        for name, p in self.parts.items():
            if p.parent is None:
                visit(name, np.eye(4))
        return out

    def texels(self, pose=None):
        """Yields (Texel, world position, world normal) of every texel in the rest pose (model units, y down;
        the root's +24 offset is removed so y = 0 is the ground and the piece rises to negative y)."""
        mats = self.world_matrices(pose)
        for pname, part in self.parts.items():
            mtx = mats.get(pname)
            if mtx is None:
                continue
            rot = mtx[:3, :3]
            for c in part.cubes:
                for t in c.texels():
                    p = mtx @ np.array([*t.pos, 1.0])
                    n = rot @ np.array(t.normal)
                    yield t, (p[0], p[1] - 24.0, p[2]), (n[0], n[1], n[2])

    def polygons(self, pose=None):
        """[(4 corners (x,y,z), 4 uvs, cube name)] in model space."""
        mats = self.world_matrices(pose)
        polys = []
        for pname, part in self.parts.items():
            mtx = mats.get(pname)
            if mtx is None:
                continue
            for c in part.cubes:
                x0, y0, z0 = c.x, c.y, c.z
                x1, y1, z1 = x0 + c.w, y0 + c.h, z0 + c.d
                v = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0),
                     (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
                u, vv, w, h, d = c.u, c.v, c.w, c.h, c.d
                U = [u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w]
                V = [vv, vv + d, vv + d + h]
                faces = [([5, 4, 0, 1], U[1], V[0], U[2], V[1]),       # down
                         ([2, 3, 7, 6], U[2], V[1], U[3], V[0]),       # up
                         ([0, 4, 7, 3], U[0], V[1], U[1], V[2]),       # west (-x)
                         ([1, 0, 3, 2], U[1], V[1], U[2], V[2]),       # north (-z, front)
                         ([5, 1, 2, 6], U[2], V[1], U[4], V[2]),       # east (+x)
                         ([4, 5, 6, 7], U[4], V[1], U[5], V[2])]       # south (back)
                for idx, f, g, hh, i in faces:
                    if (f == hh) or (g == i):
                        continue
                    pts = [mtx @ np.array([*v[k], 1.0]) for k in idx]
                    uvs = [(hh, g), (f, g), (f, i), (hh, i)]
                    polys.append(([p[:3] for p in pts], uvs, c.name))
        return polys

    def render(self, layers, pose=None, yaw=0.0, pitch=0.0, scale=8, night=1.0, bg=(24, 24, 30, 255),
               size=None, center=None):
        """layers: [(PIL texture, 'base'|'emissive'|'translucent')]. yaw/pitch in degrees (yaw 0 = front)."""
        polys = self.polygons(pose)
        ry = math.radians(yaw)
        rp = math.radians(pitch)
        cam = (np.array([[1, 0, 0], [0, math.cos(rp), -math.sin(rp)], [0, math.sin(rp), math.cos(rp)]])
               @ np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]]))
        tp = []
        for pts, uvs, name in polys:
            q = [cam @ p for p in pts]
            tp.append((q, uvs, name))
        allp = np.array([p for q, _, _ in tp for p in q])
        if center is None:
            mn, mx = allp.min(axis=0), allp.max(axis=0)
            center = (mn + mx) / 2.0
            extent = (mx - mn)
        else:
            extent = None
        if size is None:
            size = (int(extent[0] * scale) + 2 * scale, int(extent[1] * scale) + 2 * scale)
        W, H = size
        ox, oy = W / 2.0 - center[0] * scale, H / 2.0 - center[1] * scale
        zbuf = np.full((H, W), np.inf)
        ubuf = np.zeros((H, W))
        vbuf = np.zeros((H, W))
        shade = np.zeros((H, W))
        base = np.asarray(layers[0][0].convert("RGBA"), dtype=np.float32)
        light = np.array([-0.45, -0.75, -0.5])
        light /= np.linalg.norm(light)
        for q, uvs, _ in tp:
            s = [(p[0] * scale + ox, p[1] * scale + oy, p[2]) for p in q]
            e1 = np.array(q[1]) - np.array(q[0])
            e2 = np.array(q[3]) - np.array(q[0])
            n = np.cross(e2, e1)
            ln = np.linalg.norm(n)
            if ln < 1e-9:
                continue
            n /= ln
            lam = 0.55 + 0.45 * abs(float(np.dot(n, light)))
            for tri in ((0, 1, 2), (0, 2, 3)):
                (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = (s[k] for k in tri)
                (u0, v0), (u1, v1), (u2, v2) = (uvs[k] for k in tri)
                den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(den) < 1e-9:
                    continue
                bx0, bx1 = max(int(math.floor(min(x0, x1, x2))), 0), min(int(math.ceil(max(x0, x1, x2))), W - 1)
                by0, by1 = max(int(math.floor(min(y0, y1, y2))), 0), min(int(math.ceil(max(y0, y1, y2))), H - 1)
                if bx0 > bx1 or by0 > by1:
                    continue
                ys, xs = np.mgrid[by0:by1 + 1, bx0:bx1 + 1]
                px, py = xs + 0.5, ys + 0.5
                a = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / den
                b = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / den
                c = 1.0 - a - b
                inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
                if not inside.any():
                    continue
                z = a * z0 + b * z1 + c * z2
                u = a * u0 + b * u1 + c * u2
                v = a * v0 + b * v1 + c * v2
                ui = np.clip(np.floor(u).astype(int), 0, self.tex_w - 1)
                vi = np.clip(np.floor(v).astype(int), 0, self.tex_h - 1)
                alpha = base[vi, ui, 3]
                sub_z = zbuf[by0:by1 + 1, bx0:bx1 + 1]
                ok = inside & (alpha > 8) & (z < sub_z - 1e-6)
                sub_z[ok] = z[ok]
                ubuf[by0:by1 + 1, bx0:bx1 + 1][ok] = u[ok]
                vbuf[by0:by1 + 1, bx0:bx1 + 1][ok] = v[ok]
                shade[by0:by1 + 1, bx0:bx1 + 1][ok] = lam
        hit = np.isfinite(zbuf)
        out = np.zeros((H, W, 4), dtype=np.float32)
        out[...] = np.array(bg, dtype=np.float32)
        ui = np.clip(np.floor(ubuf).astype(int), 0, self.tex_w - 1)
        vi = np.clip(np.floor(vbuf).astype(int), 0, self.tex_h - 1)
        col = base[vi, ui, :3] * (shade * night)[..., None]
        out[hit, :3] = col[hit]
        out[hit, 3] = 255
        for tex, mode in layers[1:]:
            arr = np.asarray(tex.convert("RGBA"), dtype=np.float32)
            t = arr[vi, ui]
            a = (t[..., 3:4] / 255.0) * hit[..., None]
            if mode == "emissive":
                out[..., :3] = np.minimum(255, out[..., :3] + t[..., :3] * a)
            else:
                out[..., :3] = out[..., :3] * (1 - a) + t[..., :3] * shade[..., None] * night * a
        return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


def sheet(images, pad=8, bg=(10, 10, 12, 255), cols=None):
    cols = cols or len(images)
    rows = (len(images) + cols - 1) // cols
    cw = max(i.width for i in images) + pad
    ch = max(i.height for i in images) + pad
    out = Image.new("RGBA", (cols * cw, rows * ch), bg)
    for k, img in enumerate(images):
        out.alpha_composite(img, ((k % cols) * cw + (cw - img.width) // 2, (k // cols) * ch + (ch - img.height) // 2))
    return out
