package com.thechesspeadoor.chess;

/** Zobrist hashing keys (fixed seed, deterministic across runs). */
final class Zobrist {
    static final long[][] PIECE = new long[12][64];
    static final long[] CASTLING = new long[16];
    static final long[] EP_FILE = new long[8];
    static final long SIDE;

    static {
        long s = 0x9E3779B97F4A7C15L;
        for (int p = 0; p < 12; p++) {
            for (int sq = 0; sq < 64; sq++) {
                s = splitmix(s);
                PIECE[p][sq] = mix(s);
            }
        }
        for (int i = 0; i < 16; i++) {
            s = splitmix(s);
            CASTLING[i] = mix(s);
        }
        for (int i = 0; i < 8; i++) {
            s = splitmix(s);
            EP_FILE[i] = mix(s);
        }
        s = splitmix(s);
        SIDE = mix(s);
    }

    private Zobrist() {}

    private static long splitmix(long s) {
        return s + 0x9E3779B97F4A7C15L;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
