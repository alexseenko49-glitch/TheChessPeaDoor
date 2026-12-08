"""Trian hunter: ~21 px tall, long and low (hitbox 0.9 x 1.3). A gaunt four-legged stalker with a ridge of
spines, long jointed legs with three-toed claws, a whip tail ending in a triangle, and a green triangular mask
(point down) with three triangle eyes for a face."""

CLASS = "TrianHunterModel"
TEX_W, TEX_H = 64, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -13.0, 0.0), cubes=[
        ("chest", -3.5, -4.0, -8.0, 7, 7, 8),
        ("loin", -2.5, -3.0, 0.0, 5, 5, 7),
        ("spines", -0.5, -6.0, -7.0, 1, 2, 13),
    ]),
    dict(name="neck", parent="body", pivot=(0.0, -2.0, -7.5), rot=(-0.45, 0.0, 0.0), cubes=[
        ("neck", -1.5, -1.5, -5.0, 3, 3, 5),
    ]),
    dict(name="head", parent="neck", pivot=(0.0, 0.0, -4.5), rot=(0.45, 0.0, 0.0), cubes=[
        ("skull", -2.5, -2.5, -5.0, 5, 5, 5),
        ("mask", -3.5, -4.5, -5.6, 7, 7, 1),
    ]),
    dict(name="jaw", parent="head", pivot=(0.0, 2.0, -0.5), cubes=[
        ("jaw", -2.0, 0.0, -4.5, 4, 1, 4),
    ]),
    dict(name="right_front_leg", parent="body", pivot=(-3.0, 1.0, -6.0), cubes=[
        ("rf_thigh", -1.0, -1.0, -1.0, 2, 7, 2),
    ]),
    dict(name="right_front_shin", parent="right_front_leg", pivot=(0.0, 6.0, 0.0), cubes=[
        ("rf_shin", -0.5, 0.0, -0.5, 1, 5, 1),
        ("rf_claw", -1.5, 5.0, -2.5, 3, 1, 3),
    ]),
    dict(name="left_front_leg", parent="body", pivot=(3.0, 1.0, -6.0), cubes=[
        ("lf_thigh", -1.0, -1.0, -1.0, 2, 7, 2),
    ]),
    dict(name="left_front_shin", parent="left_front_leg", pivot=(0.0, 6.0, 0.0), cubes=[
        ("lf_shin", -0.5, 0.0, -0.5, 1, 5, 1),
        ("lf_claw", -1.5, 5.0, -2.5, 3, 1, 3),
    ]),
    dict(name="right_hind_leg", parent="body", pivot=(-2.5, 0.0, 5.0), cubes=[
        ("rh_thigh", -1.5, -1.0, -1.5, 3, 7, 3),
    ]),
    dict(name="right_hind_shin", parent="right_hind_leg", pivot=(0.0, 6.0, 0.0), cubes=[
        ("rh_shin", -0.5, 0.0, -0.5, 1, 4, 1),
        ("rh_claw", -1.5, 4.0, -2.5, 3, 1, 3),
    ]),
    dict(name="left_hind_leg", parent="body", pivot=(2.5, 0.0, 5.0), cubes=[
        ("lh_thigh", -1.5, -1.0, -1.5, 3, 7, 3),
    ]),
    dict(name="left_hind_shin", parent="left_hind_leg", pivot=(0.0, 6.0, 0.0), cubes=[
        ("lh_shin", -0.5, 0.0, -0.5, 1, 4, 1),
        ("lh_claw", -1.5, 4.0, -2.5, 3, 1, 3),
    ]),
    dict(name="tail", parent="body", pivot=(0.0, -2.0, 6.5), rot=(0.35, 0.0, 0.0), cubes=[
        ("tail", -0.5, -0.5, 0.0, 1, 1, 9),
    ]),
    dict(name="tail_tip", parent="tail", pivot=(0.0, 0.0, 9.0), cubes=[
        ("tail_tip", -2.0, -0.5, 0.0, 4, 1, 4),
    ]),
]
