"""Copper bishop miner: 33 px tall (hitbox 0.9 x 1.95), oxidising copper bishop with verdigris, a hard hat
over its mitre with a big headlamp (emissive lens + translucent light cone part "beam"), copper pickaxe.
"!" is painted on the back of the upper stem."""
from .miner_common import arms, helmet

CLASS = "CopperBishopMinerModel"
TEX_W, TEX_H = 128, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", cubes=[
        ("base", -6.0, -3.0, -6.0, 12, 3, 12),
        ("base_ring", -5.0, -5.0, -5.0, 10, 2, 10),
        ("stem", -3.5, -11.0, -3.5, 7, 6, 7),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -11.0, 0.0), cubes=[
        ("stem_upper", -2.5, -7.0, -2.5, 5, 7, 5),
        ("collar", -4.5, -9.0, -4.5, 9, 2, 9),
        ("collar_top", -3.5, -10.0, -3.5, 7, 1, 7),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -10.0, 0.0), cubes=[
        ("mitre_low", -3.0, -3.0, -3.0, 6, 3, 6),
        ("mitre_mid", -3.5, -7.0, -3.5, 7, 4, 7),
    ]),
    *helmet("head", (0.0, -7.0, 0.0), (0.0, 0.0, 0.0), brim=(9, 9), dome=(7, 7), lamp_z=-3.5, beam=True),
    *arms("upper", 5.0, -7.5, 0.0, 2, 7, 3, 11),
]
