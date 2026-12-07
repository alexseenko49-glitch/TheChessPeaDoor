"""Golden rook: 30 px tall (hitbox 1.0 x 1.9). A polished gold tower with a friendly face (big separate eyes
that widen, rosy cheeks, a smile), stubby arms with mitten hands, four battlements that lift and tilt open when
it examines gold, and a gold ingot held in the hands while bartering (hidden otherwise)."""

CLASS = "GoldenRookModel"
TEX_W, TEX_H = 128, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", cubes=[
        ("base", -7.0, -3.0, -7.0, 14, 3, 14),
        ("base_ring", -6.0, -5.0, -6.0, 12, 2, 12),
        ("tower", -5.0, -19.0, -5.0, 10, 14, 10),
    ]),
    dict(name="right_eye", parent="body", pivot=(-2.5, -14.0, -5.0), cubes=[
        ("eye_r", -1.5, -2.0, -0.6, 3, 4, 1),
    ]),
    dict(name="left_eye", parent="body", pivot=(2.5, -14.0, -5.0), cubes=[
        ("eye_l", -1.5, -2.0, -0.6, 3, 4, 1),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -19.0, 0.0), cubes=[
        ("flare", -6.0, -4.0, -6.0, 12, 4, 12),
        ("gem", -1.0, -3.0, -6.6, 2, 2, 1),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -4.0, 0.0), cubes=[]),
    dict(name="merlon_0", parent="head", pivot=(-4.0, 0.0, -4.0), cubes=[("merlon_a", -2.0, -5.0, -2.0, 4, 5, 4)]),
    dict(name="merlon_1", parent="head", pivot=(4.0, 0.0, -4.0), cubes=[("merlon_b", -2.0, -5.0, -2.0, 4, 5, 4)]),
    dict(name="merlon_2", parent="head", pivot=(-4.0, 0.0, 4.0), cubes=[("merlon_c", -2.0, -5.0, -2.0, 4, 5, 4)]),
    dict(name="merlon_3", parent="head", pivot=(4.0, 0.0, 4.0), cubes=[("merlon_d", -2.0, -5.0, -2.0, 4, 5, 4)]),
    dict(name="right_arm", parent="body", pivot=(-5.5, -15.0, 0.0), rot=(0.0, 0.0, 0.12), cubes=[
        ("r_shoulder", -2.0, -1.5, -2.0, 3, 3, 4),
        ("r_arm", -1.5, 0.0, -1.5, 3, 7, 3),
        ("r_hand", -2.0, 6.5, -2.0, 4, 3, 4),
    ]),
    dict(name="left_arm", parent="body", pivot=(5.5, -15.0, 0.0), rot=(0.0, 0.0, -0.12), cubes=[
        ("l_shoulder", -1.0, -1.5, -2.0, 3, 3, 4),
        ("l_arm", -1.5, 0.0, -1.5, 3, 7, 3),
        ("l_hand", -2.0, 6.5, -2.0, 4, 3, 4),
    ]),
    # the gold ingot: carried in the right hand, reaching across toward the left one when both are raised
    dict(name="ingot", parent="right_arm", pivot=(3.0, 11.5, -0.5), cubes=[
        ("ingot_bar", -2.0, -1.0, -1.5, 6, 2, 3),
    ]),
]
