"""Chess citizen: 24 px tall (hitbox 0.6 x 1.6). A pawn-shaped townsperson: pawn base hem, robe, a narrow body
with two short arms, a collar and a big round porcelain head with a friendly face. Outfit parts (only one set is
visible, by trade): farmer straw hat, smith leather apron, scribe glasses + book, jeweller gold chain + medal."""

CLASS = "ChessCitizenModel"
TEX_W, TEX_H = 64, 64

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, 0.0, 0.0), cubes=[
        ("base", -5.0, -2.0, -5.0, 10, 2, 10),
        ("robe", -4.0, -9.0, -4.0, 8, 7, 8),
        ("torso", -3.0, -16.0, -2.5, 6, 7, 5),
    ]),
    dict(name="apron", parent="body", pivot=(0.0, 0.0, 0.0), cubes=[
        ("apron", -3.5, -14.0, -4.6, 7, 11, 1),
    ]),
    dict(name="chain", parent="body", pivot=(0.0, 0.0, 0.0), cubes=[
        ("chain", -3.5, -16.5, -3.2, 7, 4, 1),
        ("medal", -1.0, -13.0, -3.6, 2, 2, 1),
    ]),
    dict(name="upper", parent="body", pivot=(0.0, -16.0, 0.0), cubes=[
        ("collar", -3.5, -1.0, -3.0, 7, 1, 6),
    ]),
    dict(name="head", parent="upper", pivot=(0.0, -1.0, 0.0), cubes=[
        ("head", -3.5, -7.0, -3.5, 7, 7, 7),
        ("nose", -0.5, -3.0, -4.5, 1, 2, 1),
    ]),
    dict(name="hat", parent="head", pivot=(0.0, 0.0, 0.0), cubes=[
        ("hat_brim", -6.0, -6.0, -6.0, 12, 1, 12),
        ("hat_top", -3.5, -9.0, -3.5, 7, 3, 7),
    ]),
    dict(name="glasses", parent="head", pivot=(0.0, 0.0, 0.0), cubes=[
        ("glasses", -3.5, -5.0, -4.2, 7, 2, 1),
    ]),
    dict(name="right_arm", parent="body", pivot=(-4.0, -15.0, 0.0), cubes=[("r_arm", -1.5, 0.0, -1.5, 2, 7, 3)]),
    dict(name="left_arm", parent="body", pivot=(4.0, -15.0, 0.0), cubes=[("l_arm", -0.5, 0.0, -1.5, 2, 7, 3)]),
    dict(name="book", parent="left_arm", pivot=(0.5, 6.0, -1.0), rot=(-0.3, 0.0, 0.0), cubes=[
        ("book", -2.0, -1.0, -3.5, 4, 5, 1),
    ]),
]
