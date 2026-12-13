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
                   + [p.format(w=w) for w in WOODS_V5 for p in WOOD_PARTS]
                   # v7 (§45/§48)
                   + ["black_bricks", "black_brick_stairs", "black_brick_slab", "black_brick_wall",
                      "cracked_black_bricks", "ivory_bricks", "ivory_brick_stairs", "ivory_brick_slab",
                      "ivory_brick_wall", "trian_altar", "trian_lantern", "chess_berry_bush"]
                   # v8 (§50/§57)
                   + ["mine_flag"]
                   # v9 (§62/§63)
                   + ["country_flag"])
# v7 item ids that need an item definition, and entity textures the v7 renderers load.
CONTRACT_ITEMS = (["chess_berries", "raw_checker_pork", "cooked_checker_pork", "raw_ebony_chicken",
                   "cooked_ebony_chicken", "ebony_egg", "ebony_omelette", "chess_berry_pie", "checker_hide",
                   "trian_shard", "trian_tonic", "trian_compass", "black_crown"]
                  + [e + "_spawn_egg" for e in ("black_sentinel", "checker_wraith", "trian_hunter", "trigon",
                                                "checker_boar", "ebony_hen", "chess_citizen", "rook_guard",
                                                "white_pawn", "white_knight", "white_bishop", "white_rook",
                                                "white_queen", "white_king")]
                  # v8 (§50/§57)
                  + ["mine_flag"]
                  # v9 (§59/§63)
                  + ["room_divider", "country_flag"])
CONTRACT_TEXTURES = (["entity/black_sentinel/black_sentinel", "entity/black_sentinel/black_sentinel_eyes",
                      "entity/checker_wraith/checker_wraith", "entity/checker_wraith/checker_wraith_eyes",
                      "entity/trian_hunter/trian_hunter", "entity/trian_hunter/trian_hunter_mask",
                      "entity/trigon/trigon", "entity/trigon/trigon_glow", "entity/checker_boar/checker_boar",
                      "entity/ebony_hen/ebony_hen", "entity/rook_guard/rook_guard",
                      "entity/rook_guard/rook_guard_eyes", "gui/army_command"]
                     + [f"entity/chess_citizen/chess_citizen_{t}" for t in ("farmer", "smith", "scribe", "jeweller")]
                     + [f"entity/white_piece/white_{k}{s}" for k in ("pawn", "knight", "bishop", "rook", "queen",
                                                                       "king")
                        for s in ("", "_tamed", "_eyes", "_glow")]
                     # v8 (§51/§57): base GUI, garrison pennant, armour per kind x material (WhitePieceRenderer)
                     + ["gui/base_command", "entity/white_piece/garrison_flag", "block/mine_flag_pole",
                        "block/mine_flag_pennant", "item/mine_flag", "item/black_crown_castle"]
                     + [f"entity/white_piece/armor/{k}_{m}" for k in ("pawn", "knight", "bishop", "rook", "queen",
                                                                        "king")
                        for m in ("leather", "chainmail", "copper", "iron", "gold", "diamond", "netherite", "turtle",
                                  "rookite", "knight")]
                     # v9 (§63): King menu pages + intellect icons, sleep lids, prisoner shackles
                     + ["gui/king_pages", "entity/piece/shackle_chain"]
                     + [f"gui/intellect_{n}" for n in range(1, 6)]
                     + [f"entity/white_piece/white_{k}_sleep" for k in ("pawn", "knight", "bishop", "rook", "queen",
                                                                          "king")]
                     + [f"entity/piece/shackles/{k}" for k in ("pawn", "knight", "bishop", "rook", "queen", "king")])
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
                    if not value.startswith(NS) or key == "component":   # data component ids, not assets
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
    for item in CONTRACT_ITEMS:
        if not os.path.exists(os.path.join(ASSETS, "items", item + ".json")):
            problems.append(f"item {item} (contract) has no items/{item}.json")
    for tex in CONTRACT_TEXTURES:
        if not os.path.exists(os.path.join(ASSETS, "textures", tex + ".png")):
            problems.append(f"texture {tex}.png (contract) missing")
    for p in problems:
        print("PROBLEM", p)
    print(f"{len(problems)} problem(s)")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
