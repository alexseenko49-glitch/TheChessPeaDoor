#!/usr/bin/env python3
"""Checks that every thechesspeadoor:* model / texture referenced from blockstates, item definitions,
models and equipment JSON exists, and that animated textures have whole frames.

    python3 tools/textures/check_assets.py        (exit code 1 on problems)
"""
import json
import os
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
    for p in problems:
        print("PROBLEM", p)
    print(f"{len(problems)} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
