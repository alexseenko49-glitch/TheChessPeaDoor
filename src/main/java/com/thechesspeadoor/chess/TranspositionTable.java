package com.thechesspeadoor.chess;

/**
 * Single-entry-per-slot transposition table. Each slot is two longs: the key and packed data
 * (move 16 bits | score 16 bits | depth 8 bits | bound 2 bits | age 6 bits). Single-threaded use.
 */
final class TranspositionTable {
    static final int BOUND_NONE = 0, BOUND_UPPER = 1, BOUND_LOWER = 2, BOUND_EXACT = 3;

    private final long[] keys;
    private final long[] data;
    private final int mask;
    private int age;

    TranspositionTable(int sizeMb) {
        long entries = Math.max(1024L, (sizeMb * 1024L * 1024L) / 16L);
        int pow = Long.numberOfTrailingZeros(Long.highestOneBit(entries));
        int n = 1 << Math.min(pow, 26);
        keys = new long[n];
        data = new long[n];
        mask = n - 1;
    }

    void clear() {
        java.util.Arrays.fill(keys, 0L);
        java.util.Arrays.fill(data, 0L);
        age = 0;
    }

    void newSearch() {
        age = (age + 1) & 63;
    }

    /** Returns the packed data for {@code key}, or 0 if absent. */
    long probe(long key) {
        int idx = (int) key & mask;
        return keys[idx] == key ? data[idx] : 0L;
    }

    void store(long key, int move, int score, int depth, int bound) {
        int idx = (int) key & mask;
        long old = data[idx];
        boolean sameKey = keys[idx] == key;
        if (sameKey || old == 0L || ageOf(old) != age || depth + 2 >= depthOf(old) || bound == BOUND_EXACT) {
            if (move == Move.NONE && sameKey) move = moveOf(old);
            keys[idx] = key;
            data[idx] = (move & 0xFFFFL)
                    | ((long) (score + 32768) & 0xFFFFL) << 16
                    | ((long) (Math.max(0, Math.min(255, depth + 1))) << 32)
                    | ((long) bound << 40)
                    | ((long) age << 42);
        }
    }

    static int moveOf(long d) {
        return (int) (d & 0xFFFFL);
    }

    static int scoreOf(long d) {
        return (int) ((d >>> 16) & 0xFFFFL) - 32768;
    }

    /** Stored depth (stored +1 so that depth 0 entries are distinguishable from empty). */
    static int depthOf(long d) {
        return (int) ((d >>> 32) & 0xFFL) - 1;
    }

    static int boundOf(long d) {
        return (int) ((d >>> 40) & 3L);
    }

    static int ageOf(long d) {
        return (int) ((d >>> 42) & 63L);
    }
}
