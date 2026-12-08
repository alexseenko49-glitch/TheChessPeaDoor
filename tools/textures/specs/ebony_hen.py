"""Ebony hen: ~18 px tall (hitbox 0.45 x 0.75). A jet-black hen with an ivory crown-shaped comb (three little
prongs on a band, like a tiny queen), a pale beak and wattle, flapping wings and thin legs."""

CLASS = "EbonyHenModel"
TEX_W, TEX_H = 64, 32

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -7.0, 0.0), cubes=[
        ("torso", -3.0, -3.0, -4.0, 6, 6, 8),
        ("tail_feathers", -2.0, -6.0, 2.5, 4, 4, 3),
    ]),
    dict(name="head", parent="body", pivot=(0.0, -2.0, -3.0), cubes=[
        ("head", -2.0, -6.0, -2.0, 4, 6, 3),
        ("beak", -1.0, -4.0, -4.0, 2, 1, 2),
        ("wattle", -0.5, -3.0, -3.0, 1, 2, 1),
        ("comb_band", -1.5, -7.0, -1.5, 3, 1, 2),
        ("comb_r", -1.5, -8.0, -1.0, 1, 1, 1),
        ("comb_m", -0.5, -9.0, -1.0, 1, 2, 1),
        ("comb_l", 0.5, -8.0, -1.0, 1, 1, 1),
    ]),
    dict(name="right_wing", parent="body", pivot=(-3.0, -2.0, 0.0), cubes=[("r_wing", -1.0, 0.0, -3.0, 1, 4, 6)]),
    dict(name="left_wing", parent="body", pivot=(3.0, -2.0, 0.0), cubes=[("l_wing", 0.0, 0.0, -3.0, 1, 4, 6)]),
    dict(name="right_leg", parent="root", pivot=(-1.5, -4.0, 1.0), cubes=[
        ("r_leg", -0.5, 0.0, -0.5, 1, 3, 1),
        ("r_foot", -1.5, 3.0, -2.5, 3, 1, 3),
    ]),
    dict(name="left_leg", parent="root", pivot=(1.5, -4.0, 1.0), cubes=[
        ("l_leg", -0.5, 0.0, -0.5, 1, 3, 1),
        ("l_foot", -1.5, 3.0, -2.5, 3, 1, 3),
    ]),
]
