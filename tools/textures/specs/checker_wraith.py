"""Checker wraith: ~32 px tall (hitbox 0.7 x 1.9). A hooded floating shroud with a checkered hem and ragged
tatters instead of legs, long sleeves with bony claws. Rendered translucent (per-texel alpha)."""

CLASS = "CheckerWraithModel"
TEX_W, TEX_H = 64, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -11.0, 0.0), cubes=[
        ("robe", -4.0, -10.0, -2.5, 8, 10, 5),
        ("shoulders", -5.0, -12.0, -3.0, 10, 3, 6),
    ]),
    dict(name="skirt", parent="body", pivot=(0.0, 0.0, 0.0), cubes=[
        ("skirt_upper", -4.5, 0.0, -3.0, 9, 5, 6),
        ("hem", -5.0, 5.0, -3.5, 10, 3, 7),
    ]),
    dict(name="tatters", parent="skirt", pivot=(0.0, 8.0, 0.0), cubes=[
        ("tatter", -5.0, 0.0, -3.5, 10, 4, 7),
    ]),
    dict(name="head", parent="body", pivot=(0.0, -12.0, 0.0), cubes=[
        ("hood", -4.0, -7.0, -4.0, 8, 7, 8),
        ("hood_peak", -2.0, -9.0, -0.5, 4, 2, 4),
        ("hood_brim", -4.5, -7.5, -4.5, 9, 1, 2),
    ]),
    dict(name="right_arm", parent="body", pivot=(-5.0, -10.0, 0.0), rot=(0.12, 0.0, 0.1), cubes=[
        ("r_sleeve", -1.5, -1.0, -1.5, 3, 8, 3),
        ("r_cuff", -2.0, 6.0, -2.0, 4, 3, 4),
        ("r_claw", -1.0, 9.0, -1.0, 2, 3, 2),
    ]),
    dict(name="left_arm", parent="body", pivot=(5.0, -10.0, 0.0), rot=(0.12, 0.0, -0.1), cubes=[
        ("l_sleeve", -1.5, -1.0, -1.5, 3, 8, 3),
        ("l_cuff", -2.0, 6.0, -2.0, 4, 3, 4),
        ("l_claw", -1.0, 9.0, -1.0, 2, 3, 2),
    ]),
]
