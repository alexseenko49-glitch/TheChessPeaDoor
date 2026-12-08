"""Black sentinel: 40 px tall (hitbox 1.1 x 2.4). A hulking black-armoured guard: crenellated rook helm with a
visor slit, heavy pauldrons, armoured skirt and sabatons, a tower shield on the left arm and a spiked flail
(handle, chain, ball) in the right fist."""

CLASS = "BlackSentinelModel"
TEX_W, TEX_H = 128, 128

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -14.0, 0.0), cubes=[
        ("pelvis", -5.0, -2.0, -3.0, 10, 4, 6),
        ("fauld", -5.5, 1.0, -3.5, 11, 4, 7),
    ]),
    dict(name="torso", parent="body", pivot=(0.0, -2.0, 0.0), cubes=[
        ("chest", -6.0, -12.0, -3.5, 12, 12, 7),
        ("breastplate", -5.0, -11.0, -4.5, 10, 8, 1),
        ("gorget", -4.0, -14.0, -3.0, 8, 2, 6),
    ]),
    dict(name="head", parent="torso", pivot=(0.0, -14.0, 0.0), cubes=[
        ("helm", -4.0, -8.0, -4.0, 8, 8, 8),
        ("merlon_a", -4.5, -10.0, -4.5, 3, 2, 3),
        ("merlon_b", 1.5, -10.0, -4.5, 3, 2, 3),
        ("merlon_c", -4.5, -10.0, 1.5, 3, 2, 3),
        ("merlon_d", 1.5, -10.0, 1.5, 3, 2, 3),
    ]),
    dict(name="right_arm", parent="torso", pivot=(-7.5, -10.0, 0.0), cubes=[
        ("r_pauldron", -3.5, -3.0, -4.0, 6, 5, 8),
        ("r_arm", -2.0, 0.0, -2.0, 4, 9, 4),
        ("r_gauntlet", -2.5, 7.0, -2.5, 5, 4, 5),
    ]),
    dict(name="flail", parent="right_arm", pivot=(0.0, 9.5, 0.0), cubes=[
        ("flail_handle", -0.5, -0.5, -8.0, 1, 1, 10),
    ]),
    dict(name="chain", parent="flail", pivot=(0.0, 0.0, -7.5), cubes=[
        ("chain_link", -0.5, 0.0, -0.5, 1, 6, 1),
    ]),
    dict(name="ball", parent="chain", pivot=(0.0, 6.0, 0.0), cubes=[
        ("ball_core", -2.0, 0.0, -2.0, 4, 4, 4),
        ("spike_x", -3.0, 1.5, -0.5, 6, 1, 1),
        ("spike_z", -0.5, 1.5, -3.0, 1, 1, 6),
        ("spike_y", -0.5, 4.0, -0.5, 1, 1, 1),
    ]),
    dict(name="left_arm", parent="torso", pivot=(7.5, -10.0, 0.0), cubes=[
        ("l_pauldron", -2.5, -3.0, -4.0, 6, 5, 8),
        ("l_arm", -2.0, 0.0, -2.0, 4, 9, 4),
        ("l_gauntlet", -2.5, 7.0, -2.5, 5, 4, 5),
    ]),
    dict(name="shield", parent="left_arm", pivot=(3.0, 6.0, 0.0), cubes=[
        ("shield_plate", 0.0, -11.0, -7.0, 1, 22, 14),
        ("shield_boss", 1.0, -2.0, -2.0, 1, 4, 4),
    ]),
    dict(name="right_leg", parent="root", pivot=(-2.8, -14.0, 0.0), cubes=[
        ("r_leg", -2.5, 0.0, -2.5, 5, 11, 5),
        ("r_sabaton", -3.0, 11.0, -4.0, 6, 3, 7),
    ]),
    dict(name="left_leg", parent="root", pivot=(2.8, -14.0, 0.0), cubes=[
        ("l_leg", -2.5, 0.0, -2.5, 5, 11, 5),
        ("l_sabaton", -3.0, 11.0, -4.0, 6, 3, 7),
    ]),
]
