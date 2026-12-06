"""Chess Spider (hitbox 1.0 x 0.5): a black lacquered rook lying on its side is the body (battlements = the
front/face, the rook's foot = the abdomen), eight ivory bishops are the legs: each leg is two bishops joined
knob-to-base at the knee (upper "femur" bishop rising from the hip, lower "tibia" bishop standing on its knob).
Two tiny glossy bead eyes sit between the front battlements.

Leg naming: {left,right}_leg_{0..3} (hips, 0 = front) with child {left,right}_shin_{0..3} (knees).
Left legs point +x; right legs point -x. Rest: femur raised (zRot -0.65 left / +0.65 right), knees bent down.
"""
CLASS = "ChessSpiderModel"
TEX_W, TEX_H = 128, 64

HIP_Z = (-3.0, -1.0, 1.0, 3.0)
YAW = (0.6, 0.2, -0.2, -0.6)


def _bishop(prefix, s, sizes):
    """Cubes of a bishop lying along +x (s=1) or -x (s=-1), base at x=0: [(name, length, thickness)...]."""
    cubes = []
    x = 0.0
    for name, length, th in sizes:
        x0 = x if s > 0 else -x - length
        cubes.append((f"{prefix}_{name}", x0, -th / 2.0, -th / 2.0, length, th, th))
        x += length
    return cubes, x


FEMUR = [("base", 2, 3), ("stem", 2, 1), ("collar", 1, 2), ("mitre", 2, 2), ("knob", 1, 1)]
TIBIA = [("base", 2, 2), ("stem", 3, 1), ("collar", 1, 2), ("mitre", 2, 2), ("knob", 1, 1)]


def _legs():
    parts = []
    for side, s in (("left", 1.0), ("right", -1.0)):
        for i, (z, yaw) in enumerate(zip(HIP_Z, YAW)):
            c = side[0]
            femur, length = _bishop(f"{c}{i}_f", s, FEMUR)
            tibia, _ = _bishop(f"{c}{i}_t", s, TIBIA)
            parts.append(dict(name=f"{side}_leg_{i}", parent="body", pivot=(2.5 * s, 0.5, z),
                              rot=(0.0, yaw * s, -0.65 * s), cubes=femur))
            parts.append(dict(name=f"{side}_shin_{i}", parent=f"{side}_leg_{i}", pivot=(length * s, 0.0, 0.0),
                              rot=(0.0, 0.0, 2.05 * s), cubes=tibia))
    return parts


PARTS = [
    dict(name="root", parent=None, pivot=(0.0, 24.0, 0.0), cubes=[]),
    dict(name="body", parent="root", pivot=(0.0, -5.0, 0.0), cubes=[
        ("tower", -2.5, -2.5, -4.0, 5, 5, 9),
        ("flare", -3.5, -3.5, -6.0, 7, 7, 2),
        ("base_ring", -3.5, -3.5, 5.0, 7, 7, 1),
        ("base", -4.0, -4.0, 6.0, 8, 8, 2),
    ]),
    dict(name="head", parent="body", pivot=(0.0, 0.0, -6.0), cubes=[
        ("merlon_0", -3.5, -3.5, -2.0, 2, 2, 2),
        ("merlon_1", 1.5, -3.5, -2.0, 2, 2, 2),
        ("merlon_2", -3.5, 1.5, -2.0, 2, 2, 2),
        ("merlon_3", 1.5, 1.5, -2.0, 2, 2, 2),
        ("eye_r", -2.5, -1.0, -1.0, 2, 2, 1),
        ("eye_l", 0.5, -1.0, -1.0, 2, 2, 1),
    ]),
    *_legs(),
]
