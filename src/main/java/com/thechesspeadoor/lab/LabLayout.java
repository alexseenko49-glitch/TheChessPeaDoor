package com.thechesspeadoor.lab;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Fixed layout of the chess lab, relative to its origin (the lab's min corner; room floors at y = 0, normal rooms
 * are 5 high, the generator hall 9). North = -z. See the room table in {@link LabBuilder}.
 *
 * <pre>
 *   z  0..8   reception (x 22..37) + entrance shaft (x 23..24, z 1..2)
 *   z  9..48  main corridor (x 28..31)
 *        west: specimen hall (z 9..26), medical bay (z 28..37), offices (z 39..48: B x 1..12 locked, A x 14..26)
 *        east: observation hall (z 9..26), archive (z 28..37), equipment (z 39..48)   [x 33..57]
 *   z 50..57  staff section (x 22..37) behind the keypad door (29,1,49)
 *   z 54..55  emergency exit corridor (x 2..20) + exit shaft (x 2..3)
 *   z 50..58  generator hall (x 39..57, 9 high): generator, the knight's chamber, hatch, switch
 * </pre>
 */
public final class LabLayout {
    public static final int SIZE = 60;
    /** Top interior Y of the generator hall. */
    public static final int HALL_TOP = 9;

    public static final BlockPos STAFF_DOOR = new BlockPos(29, 1, 49);
    public static final BlockPos STAFF_KEYPAD = new BlockPos(30, 2, 48);
    public static final BlockPos OFFICE_DOOR = new BlockPos(13, 1, 43);
    public static final BlockPos OFFICE_KEYPAD = new BlockPos(14, 2, 44);
    public static final BlockPos MEDICAL_SINK = new BlockPos(5, 1, 29);
    /** 3 east, 2 south of the sink, under a rug. */
    public static final BlockPos STASH_TRAPDOOR = new BlockPos(8, 0, 31);
    /** Archive cabinet levers on the north wall, west to east. */
    public static final List<BlockPos> LEVERS = List.of(new BlockPos(44, 2, 28), new BlockPos(45, 2, 28), new BlockPos(46, 2, 28),
            new BlockPos(47, 2, 28), new BlockPos(48, 2, 28));
    public static final BlockPos CABINET_CHEST = new BlockPos(59, 1, 32);
    public static final BlockPos LOCKER_CHEST = new BlockPos(59, 1, 43);
    public static final BlockPos CHAMBER_MIN = new BlockPos(45, 1, 53);
    public static final BlockPos CHAMBER_MAX = new BlockPos(47, 3, 55);
    public static final BlockPos HATCH = new BlockPos(46, 4, 54);
    public static final BlockPos SWITCH = new BlockPos(42, 1, 51);
    public static final BlockPos MAIN_SHAFT = new BlockPos(23, 1, 1);
    public static final BlockPos EXIT_SHAFT = new BlockPos(2, 1, 54);

    private LabLayout() {}

    /** North-west block of board square (file 0..7 = a..h, rank 0..7 = 1..8); squares are 2x2, a1 at the south-west. */
    public static BlockPos boardSquare(int file, int rank) {
        return new BlockPos(38 + 2 * file, 0, 24 - 2 * rank);
    }

    /** Pressure-plate cell of the equipment-room grid square "a1".."e5" (files west to east, ranks south to north). */
    public static BlockPos gridSquare(String square) {
        int f = square.charAt(0) - 'a';
        int r = square.charAt(1) - '1';
        return new BlockPos(46 + f, 1, 45 - r);
    }
}
