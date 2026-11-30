"""Particle sprites (8x8) and their particle definition JSON files.

chess_shard_0..3: jagged lacquer (0,1) and ivory (2,3) shards with a lit edge.
void_mote_0..3:   a dark-violet glowing mote shrinking and fading over its life (frame by age).
"""
import json

from PIL import Image

from .pixel import from_map, hexc

SHARD_PAL = {
    "o": hexc("#020103"), "d": hexc("#141019"), "m": hexc("#2a2233"), "l": hexc("#5c4f70"), "h": hexc("#a99ac0"),
    "O": hexc("#3c3428"), "D": hexc("#9a8f78"), "M": hexc("#c9bfa6"), "L": hexc("#e8e0cb"), "H": hexc("#fffaee"),
    "b": hexc("#c49a48"),
}
SHARDS = [
    ["........", "...oo...", "..ohlo..", ".ohmmdo.", ".odmmdo.", "..odddo.", "...ooo..", "........"],
    ["........", ".o......", ".ohlo...", "..olmdo.", "..odbmdo", "...oddo.", "....oo..", "........"],
    ["........", "....OO..", "...OHLO.", "..OLMDO.", ".OMMDO..", ".ODDO...", "..OO....", "........"],
    ["........", "..O.....", ".OHO....", ".OLMOO..", "..OMMDO.", "...ODDO.", "....OO..", "........"],
]

MOTE_PAL = {
    "1": (40, 8, 70, 90), "2": (80, 24, 140, 170), "3": (150, 70, 230, 230), "4": (225, 180, 255, 255),
    "5": (60, 14, 100, 140),
}
MOTES = [
    ["..1111..", ".122221.", "12333321", "12344321", "12344321", "12333321", ".122221.", "..1111.."],
    ["........", "..1111..", ".123321.", ".134431.", ".134431.", ".123321.", "..1111..", "........"],
    ["........", "........", "..1221..", "..2342..", "..2432..", "..1221..", "........", "........"],
    ["........", "........", "........", "...15...", "...52...", "........", "........", "........"],
]


def generate():
    out = {}
    for i, rows in enumerate(SHARDS):
        out[f"textures/particle/chess_shard_{i}.png"] = from_map(rows, SHARD_PAL)
    for i, rows in enumerate(MOTES):
        out[f"textures/particle/void_mote_{i}.png"] = from_map(rows, MOTE_PAL)
    return out


def particle_json():
    return {
        "particles/chess_shard.json": {"textures": [f"thechesspeadoor:chess_shard_{i}" for i in range(4)]},
        "particles/void_mote.json": {"textures": [f"thechesspeadoor:void_mote_{i}" for i in range(4)]},
    }


def dumps(obj):
    return json.dumps(obj, indent=2) + "\n"
