#!/usr/bin/env python3
"""Checks that every thechesspeadoor:* model / texture referenced from blockstates, item definitions,
models and equipment JSON exists, and that animated textures have whole frames.

    python3 tools/textures/check_assets.py        (exit code 1 on problems)
"""
import glob
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image  # noqa: E402

from texlib.javamodel import REPO  # noqa: E402

ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor")
NS = "thechesspeadoor:"


def _walk(obj, key=None):
    if isinstance(obj, dict):
        for k, v in obj.items():
            yield from _walk(v, k)
    elif isinstance(obj, list):
        for v in obj:
            yield from _walk(v, key)
    elif isinstance(obj, str):
        yield key, obj


# Block ids of the ARCHITECTURE contract that must have a blockstate even before the Code side registers them.
WOODS_V5 = ("ivory_birch", "ebony_pine", "ebony_willow")
WOOD_PARTS = ("{w}_log", "stripped_{w}_log", "{w}_wood", "stripped_{w}_wood", "{w}_planks", "{w}_leaves",
              "{w}_sapling", "{w}_stairs", "{w}_slab", "{w}_door", "{w}_trapdoor", "{w}_fence", "{w}_fence_gate",
              "{w}_button", "{w}_pressure_plate")
CONTRACT_BLOCKS = (["chess_oak_planks", "rook_stone", "rook_gravel", "ivory_sand", "ivory_grass_block", "ebony_mud",
                    "ebony_moss"]
                   + [f"chess_{k}_ore" for k in ("coal", "iron", "copper", "gold", "redstone", "lapis", "diamond",
                                                 "emerald")]
                   + [p.format(w=w) for w in WOODS_V5 for p in WOOD_PARTS])
REG_RE = re.compile(r'register(?:NoItem|Block)?\(\s*"([a-z0-9_]+)"\s*,\s*([\w.:]+)')


def registered_blocks():
    """{id: factory expression} scraped from the gameplay side's block registries (best effort)."""
    out = {}
    for path in glob.glob(os.path.join(REPO, "src", "main", "java", "**", "*.java"), recursive=True):
        if "Block" not in os.path.basename(path):
            continue
        src = open(path, encoding="utf-8").read()
        if "Registries.BLOCK" not in src and "BuiltInRegistries.BLOCK" not in src and "ModBlocks" not in path:
            continue
        for m in REG_RE.finditer(src):
            out[m.group(1)] = m.group(2)
    return out


def check_blockstates():
    """Every registered / contract block id needs a blockstate; plain Blocks need a property-less variant
    (v4 lesson: a `snowy=` blockstate on a plain Block renders as the missing texture)."""
    problems = []
    reg = registered_blocks()
    for bid in sorted(set(reg) | set(CONTRACT_BLOCKS)):
        path = os.path.join(ASSETS, "blockstates", bid + ".json")
        if not os.path.exists(path):
            src = "registered" if bid in reg else "contract"
            problems.append(f"block {bid} ({src}) has no blockstates/{bid}.json")
            continue
        data = json.load(open(path, encoding="utf-8"))
        factory = reg.get(bid, "")
        if factory in ("Block::new", "TransparentBlock::new") and "variants" in data:
            keys = [k for k in data["variants"] if k != ""]
            if keys:
                problems.append(f"block {bid} is a plain {factory} but its blockstate has property variants {keys}")
    return problems


def main():
    problems = []
    for folder in ("blockstates", "items", "models", "equipment"):
        root = os.path.join(ASSETS, folder)
        if not os.path.isdir(root):
            continue
        for dirpath, _, files in os.walk(root):
            for f in files:
                path = os.path.join(dirpath, f)
                rel = os.path.relpath(path, ASSETS)
                data = json.load(open(path, encoding="utf-8"))
                for key, value in _walk(data):
                    if not value.startswith(NS):
                        continue
                    name = value[len(NS):]
                    if key in ("model", "parent", "base"):
                        target = os.path.join(ASSETS, "models", name + ".json")
                    elif folder == "equipment":
                        target = os.path.join(ASSETS, "textures", "entity", "equipment", "humanoid", name + ".png")
                    else:
                        target = os.path.join(ASSETS, "textures", name + ".png")
                    if not os.path.exists(target):
                        problems.append(f"{rel}: {key} -> {value} missing ({os.path.relpath(target, ASSETS)})")
    for dirpath, _, files in os.walk(os.path.join(ASSETS, "textures")):
        for f in files:
            if f.endswith(".png.mcmeta"):
                img = Image.open(os.path.join(dirpath, f[:-7]))
                if img.height % img.width:
                    problems.append(f"{f}: frames not square ({img.size})")
    problems += check_blockstates()
    for p in problems:
        print("PROBLEM", p)
    print(f"{len(problems)} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
