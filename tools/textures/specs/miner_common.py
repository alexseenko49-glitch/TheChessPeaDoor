"""Shared miner gear: stubby arms (right one holds the pickaxe), the pickaxe, the hard hat with headlamp.

Part names are the contract with MinerModel.java: right_arm, left_arm, pickaxe, helmet, (beam).
The pickaxe hangs along the arm (+y) from the hand; its head crosses the handle's end front (-z) to back.
"""


def arms(parent, shoulder_x, shoulder_y, shoulder_z, arm_w, arm_len, pad_w, handle, prefix=""):
    half = arm_w / 2.0
    parts = []
    for side, s in (("right", -1.0), ("left", 1.0)):
        p = side[0] + "_"
        parts.append(dict(name=f"{side}_arm", parent=parent, pivot=(s * shoulder_x, shoulder_y, shoulder_z),
                          rot=(0.0, 0.0, -0.08 * s), cubes=[
                              (p + "arm", -half, -0.5, -half, arm_w, arm_len, arm_w),
                              (p + "pauldron", -pad_w / 2.0, -2.0, -pad_w / 2.0, pad_w, 3, pad_w),
                              (p + "fist", -half - 0.5, arm_len - 1.5, -half - 0.5, arm_w + 1, 2, arm_w + 1),
                          ]))
    parts.append(dict(name="pickaxe", parent="right_arm", pivot=(0.0, arm_len - 0.5, 0.0), rot=(0.0, 0.0, 0.0), cubes=[
        ("pick_handle", -0.5, -2.0, -0.5, 1, handle + 2, 1),
        ("pick_socket", -1.0, handle - 1.5, -1.0, 2, 2, 2),
        ("pick_blade_f", -0.5, handle - 1.5, -5.0, 1, 2, 4),
        ("pick_tip_f", -0.5, handle - 0.5, -7.0, 1, 1, 2),
        ("pick_blade_b", -0.5, handle - 1.5, 1.0, 1, 2, 4),
        ("pick_tip_b", -0.5, handle - 0.5, 5.0, 1, 1, 2),
    ]))
    return parts


def helmet(parent, pivot, rot, brim, dome, lamp_z, beam=False):
    """brim/dome = (w, d) footprints; the brim sits at y -1..0 of the helmet pivot."""
    bw, bd = brim
    dw, dd = dome
    cubes = [
        ("helmet_brim", -bw / 2.0, -1.0, -bd / 2.0 - 0.5, bw, 1, bd),
        ("helmet_dome", -dw / 2.0, -4.0, -dd / 2.0, dw, 3, dd),
        ("helmet_ridge", -1.0, -5.0, -dd / 2.0 + 0.5, 2, 1, dd - 1),
        ("lamp_housing", -1.5, -3.5, lamp_z - 1.0, 3, 3, 1),
        ("lamp_lens", -1.0, -3.0, lamp_z - 1.5, 2, 2, 1),
    ]
    parts = [dict(name="helmet", parent=parent, pivot=pivot, rot=rot, cubes=cubes)]
    if beam:
        # the headlamp's light cone: invisible in the base texture, a soft additive glow in the emissive one
        parts.append(dict(name="beam", parent="helmet", pivot=(0.0, -2.0, lamp_z - 1.5), rot=(0.1, 0.0, 0.0), cubes=[
            ("beam_0", -1.5, -1.5, -4.0, 3, 3, 4),
            ("beam_1", -3.0, -3.0, -10.0, 6, 6, 6),
            ("beam_2", -5.0, -5.0, -18.0, 10, 10, 8),
        ]))
    return parts
