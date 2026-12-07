"""Pawn miner: 19 px tall (hitbox 0.7 x 1.2), a black lacquer pawn with a hard hat + headlamp on its ball head,
stubby arms and a small steel pickaxe; a little slate tablet strapped to its back carries the glowing "??"."""
from .miner_common import arms, helmet

CLASS = "PawnMinerModel"
TEX_W, TEX_H = 128, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", cubes=[
        ("base", -5.0, -2.0, -5.0, 10, 2, 10),
        ("base_ring", -4.0, -4.0, -4.0, 8, 2, 8),
        ("stem", -3.0, -9.0, -3.0, 6, 5, 6),
        ("stem_top", -2.5, -11.0, -2.5, 5, 2, 5),
        ("pack", -4.0, -11.0, 3.0, 8, 7, 2),
        ("strap", -3.5, -11.0, -3.5, 7, 1, 7),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -11.0, 0.0), cubes=[
        ("collar", -4.0, -1.0, -4.0, 8, 1, 8),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -1.0, 0.0), cubes=[
        ("ball", -3.0, -6.0, -3.0, 6, 6, 6),
        ("ball_wide", -3.5, -5.0, -3.5, 7, 4, 7),
    ]),
    *helmet("head", (0.0, -5.5, 0.0), (0.06, 0.0, 0.05), brim=(9, 9), dome=(7, 7), lamp_z=-3.5),
    *arms("upper", 4.5, 0.5, 0.0, 2, 6, 3, 9),
]
