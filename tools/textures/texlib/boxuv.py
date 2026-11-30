"""Minecraft box-UV layout (verified against net.minecraft.client.model.geom.ModelPart.Cube).

A cube with size (w, h, d) and texture offset (u, v) unfolds into:

    (u+d, v)        top    w x d     row 0 = back (+z), last row = front (-z), col 0 = -x
    (u+d+w, v)      bottom w x d     same orientation as top
    (u, v+d)        right  d x h     (-x side, the entity's right) col 0 = back, last col = front
    (u+d, v+d)      front  w x h     (-z) col 0 = -x (entity's right), row 0 = top
    (u+d+w, v+d)    left   d x h     (+x side) col 0 = front, last col = back
    (u+2d+w, v+d)   back   w x h     (+z) col 0 = +x, last col = -x

Model space: y grows downwards, the model faces -z.
"""
from dataclasses import dataclass

FACES = ("top", "bottom", "right", "front", "left", "back")
NORMALS = {
    "top": (0.0, -1.0, 0.0),
    "bottom": (0.0, 1.0, 0.0),
    "right": (-1.0, 0.0, 0.0),
    "front": (0.0, 0.0, -1.0),
    "left": (1.0, 0.0, 0.0),
    "back": (0.0, 0.0, 1.0),
}


@dataclass
class Cube:
    name: str
    x: float
    y: float
    z: float
    w: int
    h: int
    d: int
    u: int
    v: int

    def face_rects(self):
        u, v, w, h, d = self.u, self.v, self.w, self.h, self.d
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + 2 * d + w, v + d, w, h),
        }

    def island(self):
        return self.u, self.v, 2 * self.d + 2 * self.w, self.d + self.h

    def texels(self):
        """Yields Texel objects for every pixel of every face."""
        for face, (fx, fy, fw, fh) in self.face_rects().items():
            for j in range(fh):
                for i in range(fw):
                    yield Texel(self, face, i, j, fw, fh, fx + i, fy + j)


class Texel:
    """One texture pixel of a cube face, with its position on the cube surface."""
    __slots__ = ("cube", "face", "i", "j", "fw", "fh", "tx", "ty", "lx", "ly", "lz")

    def __init__(self, cube, face, i, j, fw, fh, tx, ty):
        self.cube, self.face, self.i, self.j, self.fw, self.fh, self.tx, self.ty = cube, face, i, j, fw, fh, tx, ty
        w, h, d = cube.w, cube.h, cube.d
        ci, cj = i + 0.5, j + 0.5
        # local surface coordinates measured from the box minimum corner (model units)
        if face == "top":
            lx, ly, lz = ci, 0.0, d - cj
        elif face == "bottom":
            lx, ly, lz = ci, float(h), d - cj
        elif face == "right":
            lx, ly, lz = 0.0, cj, d - ci
        elif face == "front":
            lx, ly, lz = ci, cj, 0.0
        elif face == "left":
            lx, ly, lz = float(w), cj, ci
        else:  # back
            lx, ly, lz = w - ci, cj, float(d)
        self.lx, self.ly, self.lz = lx, ly, lz

    # --- convenient views -------------------------------------------------------------
    @property
    def pos(self):
        """Point on the surface in part space (model units, y down)."""
        c = self.cube
        return c.x + self.lx, c.y + self.ly, c.z + self.lz

    @property
    def height_frac(self):
        """0 at the top of the cube, 1 at the bottom (world up is -y)."""
        return self.ly / max(self.cube.h, 1e-6)

    @property
    def normal(self):
        return NORMALS[self.face]

    @property
    def is_side(self):
        return self.face in ("right", "front", "left", "back")

    def edge(self):
        """Distances (in texels) to the face's left/right/top/bottom edges."""
        return self.i, self.fw - 1 - self.i, self.j, self.fh - 1 - self.j
