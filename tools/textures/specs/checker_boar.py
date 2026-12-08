"""Checker boar: 16 px tall, 10 wide, 25 long (hitbox 0.95 x 0.9). A stocky boar with a black/ivory
checkerboard hide, a bristle crest, a broad snout and two little crenellated (rook-merlon) tusks."""

CLASS = "CheckerBoarModel"
TEX_W, TEX_H = 64, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -11.0, 0.0), cubes=[
        ("torso", -5.0, -3.0, -8.0, 10, 8, 16),
        ("bristles", -1.5, -5.0, -7.0, 3, 2, 13),
    ]),
    dict(name="head", parent="body", pivot=(0.0, 1.0, -8.0), cubes=[
        ("skull", -4.0, -5.0, -6.0, 8, 7, 6),
        ("snout", -2.5, -1.0, -9.0, 5, 3, 3),
        ("tusk_r", -3.5, -2.0, -8.0, 1, 3, 1),
        ("tusk_l", 2.5, -2.0, -8.0, 1, 3, 1),
        ("ear_r", -5.0, -6.0, -2.0, 2, 3, 1),
        ("ear_l", 3.0, -6.0, -2.0, 2, 3, 1),
    ]),
    dict(name="right_front_leg", parent="body", pivot=(-3.0, 5.0, -5.0), cubes=[("rf_leg", -1.5, 0.0, -1.5, 3, 6, 3)]),
    dict(name="left_front_leg", parent="body", pivot=(3.0, 5.0, -5.0), cubes=[("lf_leg", -1.5, 0.0, -1.5, 3, 6, 3)]),
    dict(name="right_hind_leg", parent="body", pivot=(-3.0, 5.0, 5.5), cubes=[("rh_leg", -1.5, 0.0, -1.5, 3, 6, 3)]),
    dict(name="left_hind_leg", parent="body", pivot=(3.0, 5.0, 5.5), cubes=[("lh_leg", -1.5, 0.0, -1.5, 3, 6, 3)]),
    dict(name="tail", parent="body", pivot=(0.0, -2.0, 8.0), rot=(0.5, 0.0, 0.0), cubes=[("tail", -0.5, 0.0, 0.0, 1, 5, 1)]),
]
