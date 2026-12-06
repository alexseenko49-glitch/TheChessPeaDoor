"""Golden knight miner: ~28 px tall (hitbox 0.8 x 1.8), polished gold knight with a hard hat between its
ears, short arms, a golden pickaxe. "!?" is painted on the back of the neck (no neck mane here)."""
from .miner_common import arms, helmet

CLASS = "GoldenKnightMinerModel"
TEX_W, TEX_H = 128, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", cubes=[
        ("base", -6.0, -3.0, -6.0, 12, 3, 12),
        ("base_ring", -5.0, -5.0, -5.0, 10, 2, 10),
        ("plinth", -4.0, -7.0, -4.0, 8, 2, 8),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -7.0, 0.5), rot=(0.1, 0.0, 0.0), cubes=[
        ("neck", -3.5, -12.0, -3.5, 7, 12, 7),
        ("chest_front", -3.0, -7.0, -5.5, 6, 6, 2),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -12.0, -0.5), rot=(0.28, 0.0, 0.0), cubes=[
        ("skull", -3.0, -6.0, -4.0, 6, 6, 8),
        ("muzzle", -2.0, -4.0, -9.0, 4, 4, 5),
        ("ear_r", -4.0, -10.0, 1.0, 2, 4, 1),
        ("ear_l", 2.0, -10.0, 1.0, 2, 4, 1),
        ("head_mane", -1.0, -6.0, 4.0, 2, 8, 1),
    ]),
    dict(name="jaw", parent="head", pivot=(0.0, 0.0, -4.0), cubes=[
        ("jaw", -2.0, 0.0, -4.0, 4, 1, 4),
    ]),
    *helmet("head", (0.0, -6.0, -0.5), (-0.12, 0.0, 0.06), brim=(8, 9), dome=(5, 6), lamp_z=-3.0),
    *arms("upper", 4.5, -9.0, -1.0, 2, 6, 3, 10),
]
