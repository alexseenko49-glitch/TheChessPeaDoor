#!/usr/bin/env python3
"""Regenerates every PNG asset of TheChessPeaDoor deterministically.

    python3 tools/textures/generate_all.py

Entity textures read their cube sizes and UV offsets from the Java models in
src/client/java/com/thechesspeadoor/client/render/model (single source of truth).
Requires Pillow.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from texlib import arm, blocks, chess_oak, realm, trian, v5_ores, v5_grounds, v5_woods, v5_items, rookite, v4_mobs, companion, gear, grades_v3, gui, gui_v2, infection, items_v3, miners, creatures, icon, items, monster, overlay, particles, pieces, statue, variants, v7_blocks, v7_gui, v7_items, v7_mobs, v7_white, v8_armor, v8_blocks, v8_gui, v9_assets, v9_gui, v9_render  # noqa: E402
from texlib.javamodel import REPO  # noqa: E402

ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "thechesspeadoor")


def save(rel_path, img):
    path = os.path.join(ASSETS, rel_path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, optimize=True)
    return path


def main():
    outputs = {}
    textures, monster_cubes = monster.generate()
    outputs.update(textures)
    outputs.update(statue.generate(textures["textures/entity/chess_monster/chess_monster.png"], monster_cubes))
    outputs.update(arm.generate()[0])
    outputs.update(companion.generate()[0])
    outputs.update(variants.generate())
    outputs.update(gear.generate())
    outputs.update(gui_v2.generate())
    outputs.update(grades_v3.generate())
    outputs.update(infection.particle_textures())
    outputs.update(infection.generate_overlay())
    outputs.update(items_v3.generate())
    outputs.update(rookite.generate())
    outputs.update(v4_mobs.generate())
    outputs.update(v5_items.generate())
    outputs.update(miners.generate())
    outputs.update(creatures.generate())
    for kind in pieces.KINDS:
        textures, _ = pieces.generate(kind)
        outputs.update(textures)
    outputs.update(items.generate())
    outputs.update(gui.generate())
    outputs.update(overlay.generate())
    outputs.update(particles.generate())
    outputs["icon.png"] = icon.generate()
    # v7 (§48): Chess City mobs, the white army, items + spawn eggs, army command GUI
    outputs.update(v7_mobs.generate())
    outputs.update(v7_white.generate())
    outputs.update(v7_items.generate())
    outputs.update(v7_gui.generate())
    # v8 (§57): white army armour per kind x material + garrison pennant, base command GUI
    outputs.update(v8_armor.generate())
    outputs.update(v8_gui.generate())
    # v9 (§63): King menu pages GUI + intellect level icons
    outputs.update(v9_gui.generate())
    # v9 (§63): closed-eye sleep overlays of the white pieces, prisoner shackles of the black pieces
    outputs.update(v9_render.generate(outputs))
    for rel, img in sorted(outputs.items()):
        save(rel, img)
        print(f"{img.width:4d}x{img.height:<4d} {rel}")
    json_files = dict(particles.particle_json())
    json_files.update(gear.json_files())
    json_files.update(blocks.generate_json())
    block_textures, mcmeta = blocks.generate_textures()
    for rel, img in sorted(block_textures.items()):
        save(rel, img)
        print(f"{img.width:4d}x{img.height:<4d} {rel}")
    json_files.update(mcmeta)
    v3_textures, v3_meta = infection.generate_textures()
    for rel, img in sorted(v3_textures.items()):
        save(rel, img)
        print(f"{img.width:4d}x{img.height:<4d} {rel}")
    json_files.update(v3_meta)
    json_files.update(infection.generate_json())
    json_files.update(infection.particle_json())
    json_files.update(items_v3.json_files())
    json_files.update(rookite.json_files())
    json_files.update(v4_mobs.json_files())
    json_files.update(v5_items.json_files())
    json_files.update(v7_items.json_files())
    # v4: Chess Realm blocks, Rookite ore/block, Chess Oak wood set
    # v5: chess-stone ores (+ biome grounds and wood sets)
    # v6: Trian sky emblem + halo (§41)
    # v7: black / ivory bricks, Trian altar + lantern, chess berry bush (§48)
    # v8: mine flag (+ item), claimed black crown variant (replaces v7's items/black_crown.json) (§57)
    # v9: room divider (+ bound variant), country flag, King menu pages GUI + intellect icons (§63)
    for mod in (realm, chess_oak, v5_ores, v5_grounds, v5_woods, trian, v7_blocks, v8_blocks, v9_assets):
        res = mod.generate_textures()
        tex, meta = res if isinstance(res, tuple) else (res, {})
        for rel, img in sorted(tex.items()):
            save(rel, img)
            print(f"{img.width:4d}x{img.height:<4d} {rel}")
        json_files.update(meta)
        json_files.update(mod.generate_json())
    for egg in items.EGGS:
        json_files[f"models/item/{egg}_spawn_egg.json"] = {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"thechesspeadoor:item/{egg}_spawn_egg"},
        }
        json_files[f"items/{egg}_spawn_egg.json"] = {
            "model": {"type": "minecraft:model", "model": f"thechesspeadoor:item/{egg}_spawn_egg"},
        }
    for rel, obj in sorted(json_files.items()):
        path = os.path.join(ASSETS, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(particles.dumps(obj))
        print(f"     json {rel}")
    print(f"{len(outputs)} textures + {len(json_files)} json files written to {os.path.relpath(ASSETS, REPO)}")


if __name__ == "__main__":
    main()
