"""Trigon: a floating glowing triangle (12 x 11 px plate, point up) with a single eye in its centre and three
small triangles orbiting it on a ring. Fully emissive; the plate faces are alpha-cut to the triangle."""

CLASS = "TrigonModel"
TEX_W, TEX_H = 64, 32

PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -8.0, 0.0), cubes=[
        ("tri", -6.0, -6.5, -0.5, 12, 11, 1),
    ]),
    dict(name="eye", parent="body", pivot=(0.0, 0.0, 0.0), cubes=[
        ("eye", -1.5, -1.5, -1.0, 3, 3, 2),
    ]),
    dict(name="orbit", parent="root", pivot=(0.0, -8.0, 0.0), cubes=[]),
    dict(name="orb_0", parent="orbit", pivot=(0.0, 0.0, -10.0), cubes=[("orb_a", -2.5, -2.5, -0.5, 5, 4, 1)]),
    dict(name="orb_1", parent="orbit", pivot=(8.66, 0.0, 5.0), cubes=[("orb_b", -2.5, -2.5, -0.5, 5, 4, 1)]),
    dict(name="orb_2", parent="orbit", pivot=(-8.66, 0.0, 5.0), cubes=[("orb_c", -2.5, -2.5, -0.5, 5, 4, 1)]),
]
