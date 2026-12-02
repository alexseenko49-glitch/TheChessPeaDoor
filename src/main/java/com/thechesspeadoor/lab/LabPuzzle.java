package com.thechesspeadoor.lab;

/**
 * The lab's code chain (ARCHITECTURE.md section 14), pure Java (unit-tested with the engine).
 *
 * <ul>
 *   <li>Part I: the observation-hall floor board {@link #FLOOR_FEN}: White mates in one only with Qa7#. The square
 *       in "Protocol F-92" notation (a1 = 1 ... h1 = 8, a2 = 9 ... h8 = 64): a7 = 49.</li>
 *   <li>Part II: the subject's world ranking place 14, written mirrored: 41.</li>
 *   <li>Staff code = "49" + "41" = {@link #STAFF_CODE}.</li>
 *   <li>Personnel office (smaller puzzle): the number of White's legal first moves = 20 ({@link #OFFICE_CODE}).</li>
 * </ul>
 */
public final class LabPuzzle {
    /** Black: Kb8, Rd8, Qe5, pawns f7 g7 h7. White: Kg1, Qa1, Bh3, pawns b6 f2 g2 h2. White to move. */
    public static final String FLOOR_FEN = "1k1r4/5ppp/1P6/4q3/8/7B/5PPP/Q5K1 w - - 0 1";
    /** The mating square of the floor puzzle. */
    public static final String MATE_SQUARE = "a7";
    public static final int SUBJECT_RANKING = 14;
    public static final String STAFF_CODE = "4941";
    public static final String OFFICE_CODE = "20";
    /** Lever cabinet: the number of pieces each side has at the start (16) in binary, levers west to east. */
    public static final boolean[] LEVER_PATTERN = {true, false, false, false, false};
    /** Technicians' locker: the knight's path on the 5x5 plate grid (files a-e, ranks 1-5). */
    public static final String[] KNIGHT_PATH = {"b1", "c3", "e4", "d2", "b3", "a5"};
    /** Pressure plates on the grid that are not on the path (stepping on one resets the lock). */
    public static final String[] KNIGHT_DECOYS = {"a1", "e2", "c5", "d4"};

    private LabPuzzle() {}

    /** Protocol F-92 square number: a1 = 1 ... h1 = 8, a2 = 9 ... h8 = 64. */
    public static int protocolF92(String square) {
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        return rank * 8 + file + 1;
    }

    /** "14" -> "41". */
    public static String mirrored(int number) {
        return new StringBuilder(Integer.toString(number)).reverse().toString();
    }

    /** The staff code derived from the clues. */
    public static String deriveStaffCode() {
        return protocolF92(MATE_SQUARE) + mirrored(SUBJECT_RANKING);
    }
}
