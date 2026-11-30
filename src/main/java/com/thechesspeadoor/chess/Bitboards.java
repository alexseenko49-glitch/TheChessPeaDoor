package com.thechesspeadoor.chess;

/**
 * Precomputed attack tables (leapers) and magic bitboards (sliders).
 * Square indexing: a1 = 0, b1 = 1, ..., h1 = 7, a2 = 8, ..., h8 = 63.
 * Pure Java, no Minecraft dependencies.
 */
public final class Bitboards {
    public static final long FILE_A = 0x0101010101010101L;
    public static final long FILE_H = FILE_A << 7;
    public static final long RANK_1 = 0xFFL;
    public static final long RANK_2 = RANK_1 << 8;
    public static final long RANK_3 = RANK_1 << 16;
    public static final long RANK_4 = RANK_1 << 24;
    public static final long RANK_5 = RANK_1 << 32;
    public static final long RANK_6 = RANK_1 << 40;
    public static final long RANK_7 = RANK_1 << 48;
    public static final long RANK_8 = RANK_1 << 56;
    public static final long LIGHT_SQUARES = 0x55AA55AA55AA55AAL;
    public static final long DARK_SQUARES = ~LIGHT_SQUARES;

    public static final long[] KNIGHT_ATTACKS = new long[64];
    public static final long[] KING_ATTACKS = new long[64];
    /** PAWN_ATTACKS[color][sq]: squares attacked by a pawn of {@code color} standing on {@code sq}. */
    public static final long[][] PAWN_ATTACKS = new long[2][64];
    public static final long[] FILE_MASK = new long[8];
    public static final long[] RANK_MASK = new long[8];
    /** Files adjacent to the given file. */
    public static final long[] ADJACENT_FILES = new long[8];
    /** PASSED_MASK[color][sq]: squares in front of the pawn on its file and adjacent files. */
    public static final long[][] PASSED_MASK = new long[2][64];
    /** FORWARD_FILE[color][sq]: squares in front of sq on the same file. */
    public static final long[][] FORWARD_FILE = new long[2][64];
    /** Chebyshev distance between squares. */
    public static final int[][] DISTANCE = new int[64][64];

    private static final long[] ROOK_MASK = new long[64];
    private static final long[] BISHOP_MASK = new long[64];
    private static final long[] ROOK_MAGIC = new long[64];
    private static final long[] BISHOP_MAGIC = new long[64];
    private static final int[] ROOK_SHIFT = new int[64];
    private static final int[] BISHOP_SHIFT = new int[64];
    private static final long[][] ROOK_TABLE = new long[64][];
    private static final long[][] BISHOP_TABLE = new long[64][];

    private static final int[][] ROOK_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] BISHOP_DIRS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    static {
        for (int f = 0; f < 8; f++) {
            FILE_MASK[f] = FILE_A << f;
            RANK_MASK[f] = RANK_1 << (8 * f);
        }
        for (int f = 0; f < 8; f++) {
            long adj = 0L;
            if (f > 0) adj |= FILE_MASK[f - 1];
            if (f < 7) adj |= FILE_MASK[f + 1];
            ADJACENT_FILES[f] = adj;
        }
        for (int sq = 0; sq < 64; sq++) {
            int r = sq >>> 3, f = sq & 7;
            KNIGHT_ATTACKS[sq] = leaper(r, f, new int[][]{{1, 2}, {2, 1}, {-1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, -2}, {-2, -1}});
            KING_ATTACKS[sq] = leaper(r, f, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}});
            PAWN_ATTACKS[0][sq] = leaper(r, f, new int[][]{{1, 1}, {1, -1}});
            PAWN_ATTACKS[1][sq] = leaper(r, f, new int[][]{{-1, 1}, {-1, -1}});
            long fw = 0L, bw = 0L;
            for (int rr = r + 1; rr < 8; rr++) fw |= 1L << (rr * 8 + f);
            for (int rr = r - 1; rr >= 0; rr--) bw |= 1L << (rr * 8 + f);
            FORWARD_FILE[0][sq] = fw;
            FORWARD_FILE[1][sq] = bw;
            long span = FILE_MASK[f] | ADJACENT_FILES[f];
            long wAhead = 0L, bAhead = 0L;
            for (int rr = r + 1; rr < 8; rr++) wAhead |= RANK_MASK[rr];
            for (int rr = r - 1; rr >= 0; rr--) bAhead |= RANK_MASK[rr];
            PASSED_MASK[0][sq] = span & wAhead;
            PASSED_MASK[1][sq] = span & bAhead;
            for (int s2 = 0; s2 < 64; s2++) {
                DISTANCE[sq][s2] = Math.max(Math.abs(r - (s2 >>> 3)), Math.abs(f - (s2 & 7)));
            }
        }
        initMagics(true);
        initMagics(false);
    }

    private Bitboards() {}

    private static long leaper(int r, int f, int[][] deltas) {
        long b = 0L;
        for (int[] d : deltas) {
            int rr = r + d[0], ff = f + d[1];
            if (rr >= 0 && rr < 8 && ff >= 0 && ff < 8) b |= 1L << (rr * 8 + ff);
        }
        return b;
    }

    /** Slow ray attack computation used for table initialisation. */
    static long slidingAttacks(int sq, long occ, int[][] dirs) {
        long attacks = 0L;
        int r0 = sq >>> 3, f0 = sq & 7;
        for (int[] d : dirs) {
            int r = r0 + d[0], f = f0 + d[1];
            while (r >= 0 && r < 8 && f >= 0 && f < 8) {
                long b = 1L << (r * 8 + f);
                attacks |= b;
                if ((occ & b) != 0) break;
                r += d[0];
                f += d[1];
            }
        }
        return attacks;
    }

    private static long relevantMask(int sq, int[][] dirs) {
        long mask = 0L;
        int r0 = sq >>> 3, f0 = sq & 7;
        for (int[] d : dirs) {
            int r = r0 + d[0], f = f0 + d[1];
            // stop one short of the edge in the moving direction
            while (r + d[0] >= 0 && r + d[0] < 8 && f + d[1] >= 0 && f + d[1] < 8) {
                mask |= 1L << (r * 8 + f);
                r += d[0];
                f += d[1];
            }
        }
        return mask;
    }

    /** xorshift64* generator seeded per rank (seeds known to find magics quickly). */
    private static final class Prng {
        private long s;

        Prng(long seed) {
            this.s = seed;
        }

        long next() {
            s ^= s >>> 12;
            s ^= s << 25;
            s ^= s >>> 27;
            return s * 2685821657736338717L;
        }

        long sparse() {
            return next() & next() & next();
        }
    }

    private static void initMagics(boolean rook) {
        final long[] seeds = {728, 10316, 55013, 32803, 12281, 15100, 16645, 255};
        int[][] dirs = rook ? ROOK_DIRS : BISHOP_DIRS;
        long[] occupancy = new long[4096];
        long[] reference = new long[4096];
        int[] epoch = new int[4096];
        int attempt = 0;
        for (int sq = 0; sq < 64; sq++) {
            long mask = relevantMask(sq, dirs);
            int bits = Long.bitCount(mask);
            int shift = 64 - bits;
            int size = 0;
            long b = 0L;
            do {
                occupancy[size] = b;
                reference[size] = slidingAttacks(sq, b, dirs);
                size++;
                b = (b - mask) & mask;
            } while (b != 0);

            long[] table = new long[1 << bits];
            Prng rng = new Prng(seeds[sq >>> 3]);
            long magic;
            outer:
            while (true) {
                do {
                    magic = rng.sparse();
                } while (Long.bitCount((magic * mask) >>> 56) < 6);
                attempt++;
                for (int i = 0; i < size; i++) {
                    int idx = (int) ((occupancy[i] * magic) >>> shift);
                    if (epoch[idx] < attempt) {
                        epoch[idx] = attempt;
                        table[idx] = reference[i];
                    } else if (table[idx] != reference[i]) {
                        continue outer;
                    }
                }
                break;
            }
            if (rook) {
                ROOK_MASK[sq] = mask;
                ROOK_MAGIC[sq] = magic;
                ROOK_SHIFT[sq] = shift;
                ROOK_TABLE[sq] = table;
            } else {
                BISHOP_MASK[sq] = mask;
                BISHOP_MAGIC[sq] = magic;
                BISHOP_SHIFT[sq] = shift;
                BISHOP_TABLE[sq] = table;
            }
        }
    }

    public static long rookAttacks(int sq, long occ) {
        return ROOK_TABLE[sq][(int) (((occ & ROOK_MASK[sq]) * ROOK_MAGIC[sq]) >>> ROOK_SHIFT[sq])];
    }

    public static long bishopAttacks(int sq, long occ) {
        return BISHOP_TABLE[sq][(int) (((occ & BISHOP_MASK[sq]) * BISHOP_MAGIC[sq]) >>> BISHOP_SHIFT[sq])];
    }

    public static long queenAttacks(int sq, long occ) {
        return rookAttacks(sq, occ) | bishopAttacks(sq, occ);
    }

    public static int lsb(long b) {
        return Long.numberOfTrailingZeros(b);
    }

    public static int popcount(long b) {
        return Long.bitCount(b);
    }

    public static long northFill(long b) {
        b |= b << 8;
        b |= b << 16;
        b |= b << 32;
        return b;
    }

    public static long southFill(long b) {
        b |= b >>> 8;
        b |= b >>> 16;
        b |= b >>> 32;
        return b;
    }

    /** Forces static initialisation (magic generation) eagerly. */
    public static void init() {}
}
