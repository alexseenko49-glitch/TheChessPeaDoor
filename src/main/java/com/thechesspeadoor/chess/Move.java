package com.thechesspeadoor.chess;

/**
 * 16-bit move encoding packed in an int: bits 0-5 from, 6-11 to, 12-15 flag.
 * The value {@link #NONE} (0) is never a legal move.
 */
public final class Move {
    public static final int NONE = 0;

    public static final int QUIET = 0;
    public static final int DOUBLE_PUSH = 1;
    public static final int KING_CASTLE = 2;
    public static final int QUEEN_CASTLE = 3;
    public static final int CAPTURE = 4;
    public static final int EP_CAPTURE = 5;
    public static final int PROMO_N = 8;
    public static final int PROMO_B = 9;
    public static final int PROMO_R = 10;
    public static final int PROMO_Q = 11;
    public static final int PROMO_CAPTURE_N = 12;
    public static final int PROMO_CAPTURE_B = 13;
    public static final int PROMO_CAPTURE_R = 14;
    public static final int PROMO_CAPTURE_Q = 15;

    private Move() {}

    public static int of(int from, int to, int flag) {
        return from | (to << 6) | (flag << 12);
    }

    public static int from(int m) {
        return m & 63;
    }

    public static int to(int m) {
        return (m >>> 6) & 63;
    }

    public static int flag(int m) {
        return (m >>> 12) & 15;
    }

    public static boolean isCapture(int m) {
        return (flag(m) & 4) != 0;
    }

    public static boolean isPromotion(int m) {
        return (flag(m) & 8) != 0;
    }

    public static boolean isCastle(int m) {
        int f = flag(m);
        return f == KING_CASTLE || f == QUEEN_CASTLE;
    }

    public static boolean isQuiet(int m) {
        return (flag(m) & 12) == 0;
    }

    /** Promotion piece type (Position.KNIGHT..QUEEN); only valid when {@link #isPromotion(int)}. */
    public static int promotionType(int m) {
        return (flag(m) & 3) + Position.KNIGHT;
    }

    public static String squareName(int sq) {
        return "" + (char) ('a' + (sq & 7)) + (char) ('1' + (sq >>> 3));
    }

    public static int parseSquare(String s) {
        if (s == null || s.length() != 2) return -1;
        int f = s.charAt(0) - 'a', r = s.charAt(1) - '1';
        if (f < 0 || f > 7 || r < 0 || r > 7) return -1;
        return r * 8 + f;
    }

    /** UCI string, e.g. "e2e4", "e7e8q". */
    public static String toUci(int m) {
        if (m == NONE) return "0000";
        String s = squareName(from(m)) + squareName(to(m));
        if (isPromotion(m)) {
            s += "nbrq".charAt(flag(m) & 3);
        }
        return s;
    }
}
