#!/usr/bin/env python3
"""Dev helper for the v3 models: writes a model's createBodyLayer() from a Python geometry spec.

    python3 tools/textures/layergen.py diamond_rook_miner      (spec: tools/textures/specs/diamond_rook_miner.py)

A spec defines TEX_W, TEX_H, CLASS (Java model class name) and PARTS: a list of
    dict(name=..., parent=..., pivot=(x, y, z), rot=(xr, yr, zr), cubes=[(cube_name, x, y, z, w, h, d), ...])
in hierarchy order (parent before child; the first part's parent is None = mesh root). Box-UV islands are
shelf-packed automatically (uvpack.py) and the method is written between the markers
    // BEGIN GENERATED LAYER ... // END GENERATED LAYER
of the Java file. The Java file stays the single source of truth: generate_all.py and the previews read the
geometry and UVs back from it (texlib/rig.py). Specs exist only to make the many small cubes of the
v3 creatures (16 spider leg segments, wing feathers) maintainable; edit the spec, rerun, re-texture.
"""
import importlib
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from texlib.javamodel import MODEL_DIR  # noqa: E402
from uvpack import pack  # noqa: E402

BEGIN = "// BEGIN GENERATED LAYER"
END = "// END GENERATED LAYER"


def _f(v):
    s = repr(float(round(v, 4)))
    return s + "F"


def _var(name):
    parts = name.split("_")
    return parts[0] + "".join(p.capitalize() for p in parts[1:]) + "Part"


def emit(spec):
    cubes = [(c[0], (c[4], c[5], c[6])) for p in spec.PARTS for c in p["cubes"]]
    names = [c[0] for c in cubes]
    if len(set(names)) != len(names):
        dup = sorted({n for n in names if names.count(n) > 1})
        raise SystemExit(f"duplicate cube names: {dup}")
    uv = dict(pack(spec.TEX_W, spec.TEX_H, cubes, pad=getattr(spec, "PAD", 0)))
    lines = [f"    {BEGIN} (tools/textures/layergen.py {spec.__name__.split('.')[-1]}; do not edit by hand)",
             "    public static LayerDefinition createBodyLayer() {",
             "        MeshDefinition mesh = new MeshDefinition();"]
    var = {None: "mesh.getRoot()"}
    for p in spec.PARTS:
        v = _var(p["name"])
        var[p["name"]] = v
        px, py, pz = p.get("pivot", (0, 0, 0))
        xr, yr, zr = p.get("rot", (0, 0, 0))
        if (xr, yr, zr) == (0, 0, 0):
            pose = "PartPose.ZERO" if (px, py, pz) == (0, 0, 0) else f"PartPose.offset({_f(px)}, {_f(py)}, {_f(pz)})"
        else:
            pose = f"PartPose.offsetAndRotation({_f(px)}, {_f(py)}, {_f(pz)}, {_f(xr)}, {_f(yr)}, {_f(zr)})"
        head = f"        PartDefinition {v} = {var[p['parent']]}.addOrReplaceChild(\"{p['name']}\", CubeListBuilder.create()"
        if not p["cubes"]:
            lines.append(head + f", {pose});")
            continue
        lines.append(head)
        for (cn, x, y, z, w, h, d, *rest) in p["cubes"]:
            u, vv = uv[cn]
            lines.append(f"                .addBox(\"{cn}\", {_f(x)}, {_f(y)}, {_f(z)}, {w}, {h}, {d}, {u}, {vv})")
        lines[-1] += ","
        lines.append(f"                {pose});")
    lines.append(f"        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);")
    lines.append("    }")
    lines.append(f"    {END}")
    return "\n".join(lines)


def main(argv):
    spec = importlib.import_module("specs." + argv[1])
    code = emit(spec)
    path = os.path.join(MODEL_DIR, spec.CLASS + ".java")
    src = open(path, encoding="utf-8").read()
    pat = re.compile(r"    " + re.escape(BEGIN) + r".*?" + re.escape(END), re.S)
    if not pat.search(src):
        raise SystemExit(f"markers not found in {path}")
    src = pat.sub(lambda _: code, src)
    src = re.sub(r"TEXTURE_WIDTH = \d+;", f"TEXTURE_WIDTH = {spec.TEX_W};", src)
    src = re.sub(r"TEXTURE_HEIGHT = \d+;", f"TEXTURE_HEIGHT = {spec.TEX_H};", src)
    open(path, "w", encoding="utf-8").write(src)
    print(f"wrote createBodyLayer of {spec.CLASS} ({sum(len(p['cubes']) for p in spec.PARTS)} cubes)")


if __name__ == "__main__":
    main(sys.argv)
