"""v5 Extreme-Mode items (ARCHITECTURE §37/§39): flint_knife, wood_chips (16x16 item sprites, hand-placed).

  flint_knife  a knapped flint blade (black-grey, conchoidal ripples catching the light along a pale cutting
               edge) lashed with ivory twine to a short chess-oak handle; held diagonally like vanilla tools.
  wood_chips   a little heap of shavings and splinters: ebony bark flakes, ivory curls, a pale splinter.
"""
from .pixel import from_map, hexc

FLINT = {
    "o": hexc("#0b0a0d"),                                         # outline
    "1": hexc("#1d1c22"), "2": hexc("#2e2d36"), "3": hexc("#45444f"), "4": hexc("#63626e"),
    "5": hexc("#8c8b97"), "E": hexc("#d9d6e2"),                   # flint ramp, pale edge
    "T": hexc("#e6dcc2"), "t": hexc("#a89c80"),                   # twine
    "H": hexc("#3d2c3b"), "h": hexc("#1b141a"), "W": hexc("#c4ba9f"),  # handle (chess oak: ebony + ivory)
}

KNIFE = [
    "............ooo.",
    "...........oE5o.",
    "..........oE54o.",
    ".........oE543o.",
    "........oE5432o.",
    ".......oE5423o..",
    "......oE4531o...",
    ".....oE5421o....",
    "....o5E431o.....",
    "...oTtTo2o......",
    "...otTtTo.......",
    "..oHWto.........",
    ".oHhHo..........",
    "oHWho...........",
    "ohHo............",
    ".oo.............",
]

CHIPS = {
    "o": hexc("#0b090c"),
    "K": hexc("#1b141a"), "k": hexc("#30232f"), "V": hexc("#4c3749"),   # ebony bark flakes
    "I": hexc("#ece6d2"), "i": hexc("#c4ba9f"), "j": hexc("#8f8670"),   # ivory curls
    "S": hexc("#d9c7a3"), "s": hexc("#9e8a66"),                          # pale splinter
}

WOOD_CHIPS = [
    "................",
    "................",
    "................",
    "..........oo....",
    ".........oSso...",
    "........oSso....",
    "..oo...oSso.....",
    ".oIio.oSso..oo..",
    "oIjjio.oo..oVko.",
    "oiooIio...oVkKo.",
    ".o..oijo..okKo..",
    "...ooIjo...oo...",
    "..oVkoo.oIIio...",
    ".oVkKko.oijjio..",
    ".okKKo...oooo...",
    "..ooo...........",
]


def generate():
    return {
        "textures/item/flint_knife.png": from_map(KNIFE, FLINT),
        "textures/item/wood_chips.png": from_map(WOOD_CHIPS, CHIPS),
    }


def json_files():
    files = {}
    for name, parent in (("flint_knife", "minecraft:item/handheld"), ("wood_chips", "minecraft:item/generated")):
        files[f"models/item/{name}.json"] = {"parent": parent,
                                             "textures": {"layer0": f"thechesspeadoor:item/{name}"}}
        files[f"items/{name}.json"] = {"model": {"type": "minecraft:model",
                                                 "model": f"thechesspeadoor:item/{name}"}}
    return files
