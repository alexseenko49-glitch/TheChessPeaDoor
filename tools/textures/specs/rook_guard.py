"""Rook guard: 44 px tall (hitbox 1.2 x 2.8). A big white-armoured rook: armoured legs and sabatons, a tower
torso with a fauld skirt, flared battlement collar with four merlons, a visor slit with glowing eyes, heavy
pauldrons and gauntlets, and a halberd (pole, axe blade, back hook, top spike) in the right fist."""

CLASS = "RookGuardModel"
TEX_W, TEX_H = 128, 128

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -10.0, 0.0), cubes=[
        ("fauld", -6.5, -4.0, -5.5, 13, 5, 11),
        ("tower", -6.0, -24.0, -5.0, 12, 20, 10),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -24.0, 0.0), cubes=[
        ("flare", -7.5, -4.0, -6.5, 15, 4, 13),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -4.0, 0.0), cubes=[
        ("merlon_a", -7.5, -6.0, -6.5, 4, 6, 4),
        ("merlon_b", 3.5, -6.0, -6.5, 4, 6, 4),
        ("merlon_c", -7.5, -6.0, 2.5, 4, 6, 4),
        ("merlon_d", 3.5, -6.0, 2.5, 4, 6, 4),
        ("crown_floor", -4.0, -1.0, -3.0, 8, 1, 6),
    ]),
    dict(name="right_arm", parent="body", pivot=(-7.5, -19.0, 0.0), cubes=[
        ("r_pauldron", -3.5, -3.0, -4.0, 6, 5, 8),
        ("r_arm", -2.0, 0.0, -2.0, 4, 11, 4),
        ("r_gauntlet", -2.5, 9.0, -2.5, 5, 4, 5),
    ]),
    dict(name="halberd", parent="right_arm", pivot=(0.0, 11.0, 0.0), cubes=[
        ("pole", -0.5, -24.0, -0.5, 1, 38, 1),
        ("axe_blade", -0.5, -22.0, -6.0, 1, 7, 5),
        ("hook", -0.5, -20.0, 0.5, 1, 2, 3),
        ("spike", -0.5, -28.0, -0.5, 1, 4, 1),
        ("pommel", -1.0, 14.0, -1.0, 2, 2, 2),
    ]),
    dict(name="left_arm", parent="body", pivot=(7.5, -19.0, 0.0), cubes=[
        ("l_pauldron", -2.5, -3.0, -4.0, 6, 5, 8),
        ("l_arm", -2.0, 0.0, -2.0, 4, 11, 4),
        ("l_gauntlet", -2.5, 9.0, -2.5, 5, 4, 5),
    ]),
    dict(name="right_leg", parent="root", pivot=(-3.2, -10.0, 0.0), cubes=[
        ("r_leg", -2.5, 0.0, -2.5, 5, 7, 5),
        ("r_sabaton", -3.0, 7.0, -4.0, 6, 3, 7),
    ]),
    dict(name="left_leg", parent="root", pivot=(3.2, -10.0, 0.0), cubes=[
        ("l_leg", -2.5, 0.0, -2.5, 5, 7, 5),
        ("l_sabaton", -3.0, 7.0, -4.0, 6, 3, 7),
    ]),
]
