"""Diamond rook miner: 34 px tall (hitbox 1.0 x 2.2), faceted diamond tower, hard hat on the battlements,
stubby diamond arms, a diamond pickaxe in the right hand. "!!" is painted on the back of the tower."""
from .miner_common import arms, helmet

CLASS = "DiamondRookMinerModel"
TEX_W, TEX_H = 128, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", cubes=[
        ("base", -7.0, -3.0, -7.0, 14, 3, 14),
        ("base_ring", -6.0, -5.0, -6.0, 12, 2, 12),
        ("tower", -5.0, -20.0, -5.0, 10, 15, 10),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -20.0, 0.0), cubes=[
        ("flare", -6.0, -4.0, -6.0, 12, 4, 12),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -4.0, 0.0), cubes=[
        ("merlon_0", -6.0, -5.0, -6.0, 4, 5, 4),
        ("merlon_1", 2.0, -5.0, -6.0, 4, 5, 4),
        ("merlon_2", -6.0, -5.0, 2.0, 4, 5, 4),
        ("merlon_3", 2.0, -5.0, 2.0, 4, 5, 4),
    ]),
    *helmet("head", (0.0, -5.0, 0.0), (0.04, 0.0, -0.08), brim=(11, 11), dome=(8, 8), lamp_z=-4.0),
    *arms("upper", 6.5, 3.0, 0.0, 3, 8, 4, 12),
]
