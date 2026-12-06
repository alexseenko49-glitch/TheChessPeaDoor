"""Diamond Bird (hitbox 1.2 x 0.9, wingspan ~36 px = 2.25 blocks): faceted diamond raptor. Body centred 8 px
above the feet origin; wings are horizontal plates (inner wing + tip with jagged crystal primaries) hinged at
the shoulders; hooked beak, crystal crest, fanned tail; legs with curling talons (open / closed around prey).

Wing hinge signs (MC model space, y down): right wing (-x) tip up = +zRot, swept back = +yRot; left mirrored.
"""
CLASS = "DiamondBirdModel"
TEX_W, TEX_H = 128, 64


def _wing(side, s):
    p = side[0] + "_"
    return [
        dict(name=f"{side}_wing", parent="body", pivot=(3.0 * s, -2.0, -2.5), cubes=[
            (p + "wing_inner", -0.0 if s > 0 else -7.0, -0.5, -1.0, 7, 1, 7),
            (p + "wing_bone", -0.0 if s > 0 else -7.0, -1.5, -2.0, 7, 2, 1),
            (p + "covert", 0.0 if s > 0 else -5.0, -1.0, 0.0, 5, 1, 4),
        ]),
        dict(name=f"{side}_wing_tip", parent=f"{side}_wing", pivot=(7.0 * s, 0.0, 0.0), cubes=[
            (p + "wing_outer", -0.0 if s > 0 else -6.0, -0.5, -1.5, 6, 1, 6),
            (p + "tip_bone", -0.0 if s > 0 else -6.0, -1.0, -2.0, 6, 1, 1),
            (p + "primary_0", 5.0 if s > 0 else -8.0, -0.5, -1.5, 3, 1, 2),
            (p + "primary_1", 4.0 if s > 0 else -7.0, -0.5, 0.5, 3, 1, 2),
            (p + "primary_2", 3.0 if s > 0 else -6.0, -0.5, 2.5, 3, 1, 3),
            (p + "primary_3", 1.0 if s > 0 else -4.0, -0.5, 4.5, 3, 1, 2),
        ]),
    ]


def _leg(side, s):
    p = side[0] + "_"
    return [
        dict(name=f"{side}_leg", parent="body", pivot=(1.5 * s, 2.5, 1.0), rot=(0.9, 0.0, 0.0), cubes=[
            (p + "thigh", -1.0, -0.5, -1.0, 2, 3, 2),
            (p + "shank", -0.5, 2.5, -0.5, 1, 3, 1),
        ]),
        dict(name=f"{side}_foot", parent=f"{side}_leg", pivot=(0.0, 5.5, 0.0), cubes=[
            (p + "toe_in", -1.0 if s > 0 else 0.0, 0.0, -3.0, 1, 1, 3),
            (p + "toe_out", 0.0 if s > 0 else -1.0, 0.0, -3.0, 1, 1, 3),
            (p + "talon_in", -1.0 if s > 0 else 0.0, 1.0, -3.0, 1, 1, 1),
            (p + "talon_out", 0.0 if s > 0 else -1.0, 1.0, -3.0, 1, 1, 1),
        ]),
        dict(name=f"{side}_hallux", parent=f"{side}_leg", pivot=(0.0, 5.5, 0.0), cubes=[
            (p + "toe_back", -0.5, 0.0, 0.0, 1, 1, 2),
            (p + "talon_back", -0.5, 1.0, 1.0, 1, 1, 1),
        ]),
    ]


PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -8.0, 0.0), cubes=[
        ("torso", -3.0, -3.0, -6.0, 6, 6, 12),
        ("keel", -2.0, 2.0, -5.0, 4, 2, 7),
        ("spine", -1.0, -4.0, -4.0, 2, 1, 9),
    ]),
    dict(name="neck", parent="body", pivot=(0.0, -1.0, -6.0), rot=(-0.35, 0.0, 0.0), cubes=[
        ("neck", -1.5, -2.0, -4.0, 3, 3, 4),
    ]),
    dict(name="head", parent="neck", pivot=(0.0, -0.5, -4.0), rot=(0.35, 0.0, 0.0), cubes=[
        ("skull", -2.0, -3.0, -4.0, 4, 4, 5),
        ("brow", -2.5, -3.5, -4.0, 5, 1, 2),
        ("beak", -1.0, -1.5, -8.0, 2, 2, 4),
        ("beak_hook", -0.5, 0.5, -8.0, 1, 1, 1),
        ("crest_0", -0.5, -6.0, -1.0, 1, 3, 1),
        ("crest_1", -0.5, -5.0, 0.0, 1, 2, 2),
    ]),
    dict(name="tail", parent="body", pivot=(0.0, -1.0, 6.0), rot=(-0.1, 0.0, 0.0), cubes=[
        ("tail_base", -2.0, -1.0, -1.0, 4, 2, 3),
        ("tail_c", -1.0, -0.5, 1.0, 2, 1, 9),
        ("tail_r", -3.5, -0.5, 1.0, 2, 1, 7),
        ("tail_l", 1.5, -0.5, 1.0, 2, 1, 7),
    ]),
    *_wing("right", -1.0),
    *_wing("left", 1.0),
    *_leg("right", -1.0),
    *_leg("left", 1.0),
]
