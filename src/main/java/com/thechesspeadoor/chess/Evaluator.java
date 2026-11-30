package com.thechesspeadoor.chess;

import static com.thechesspeadoor.chess.Bitboards.*;
import static com.thechesspeadoor.chess.Position.*;

/**
 * Tapered evaluation: PeSTO piece-square tables (midgame/endgame) + mobility, pawn structure
 * (doubled / isolated / passed), king safety (pawn shield + attack units), bishop pair, rooks on
 * open files, tempo. Score in centipawns from the side to move's point of view.
 */
public final class Evaluator {
    public static final int[] MG_VALUE = {82, 337, 365, 477, 1025, 0};
    public static final int[] EG_VALUE = {94, 281, 297, 512, 936, 0};
    /** Simple values used by SEE / ordering / delta pruning. */
    public static final int[] SEE_VALUE = {100, 320, 330, 500, 950, 20000};
    private static final int[] PHASE_INC = {0, 1, 1, 2, 4, 0};

    // PeSTO tables, laid out visually (index 0 = a8). For white use [sq ^ 56], for black [sq].
    private static final int[] MG_PAWN = {
            0, 0, 0, 0, 0, 0, 0, 0,
            98, 134, 61, 95, 68, 126, 34, -11,
            -6, 7, 26, 31, 65, 56, 25, -20,
            -14, 13, 6, 21, 23, 12, 17, -23,
            -27, -2, -5, 12, 17, 6, 10, -25,
            -26, -4, -4, -10, 3, 3, 33, -12,
            -35, -1, -20, -23, -15, 24, 38, -22,
            0, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] EG_PAWN = {
            0, 0, 0, 0, 0, 0, 0, 0,
            178, 173, 158, 134, 147, 132, 165, 187,
            94, 100, 85, 67, 56, 53, 82, 84,
            32, 24, 13, 5, -2, 4, 17, 17,
            13, 9, -3, -7, -7, -8, 3, -1,
            4, 7, -6, 1, 0, -5, -1, -8,
            13, 8, 8, 10, 13, 0, 2, -7,
            0, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] MG_KNIGHT = {
            -167, -89, -34, -49, 61, -97, -15, -107,
            -73, -41, 72, 36, 23, 62, 7, -17,
            -47, 60, 37, 65, 84, 129, 73, 44,
            -9, 17, 19, 53, 37, 69, 18, 22,
            -13, 4, 16, 13, 28, 19, 21, -8,
            -23, -9, 12, 10, 19, 17, 25, -16,
            -29, -53, -12, -3, -1, 18, -14, -19,
            -105, -21, -58, -33, -17, -28, -19, -23};
    private static final int[] EG_KNIGHT = {
            -58, -38, -13, -28, -31, -27, -63, -99,
            -25, -8, -25, -2, -9, -25, -24, -52,
            -24, -20, 10, 9, -1, -9, -19, -41,
            -17, 3, 22, 22, 22, 11, 8, -18,
            -18, -6, 16, 25, 16, 17, 4, -18,
            -23, -3, -1, 15, 10, -3, -20, -22,
            -42, -20, -10, -5, -2, -20, -23, -44,
            -29, -51, -23, -15, -22, -18, -50, -64};
    private static final int[] MG_BISHOP = {
            -29, 4, -82, -37, -25, -42, 7, -8,
            -26, 16, -18, -13, 30, 59, 18, -47,
            -16, 37, 43, 40, 35, 50, 37, -2,
            -4, 5, 19, 50, 37, 37, 7, -2,
            -6, 13, 13, 26, 34, 12, 10, 4,
            0, 15, 15, 15, 14, 27, 18, 10,
            4, 15, 16, 0, 7, 21, 33, 1,
            -33, -3, -14, -21, -13, -12, -39, -21};
    private static final int[] EG_BISHOP = {
            -14, -21, -11, -8, -7, -9, -17, -24,
            -8, -4, 7, -12, -3, -13, -4, -14,
            2, -8, 0, -1, -2, 6, 0, 4,
            -3, 9, 12, 9, 14, 10, 3, 2,
            -6, 3, 13, 19, 7, 10, -3, -9,
            -12, -3, 8, 10, 13, 3, -7, -15,
            -14, -18, -7, -1, 4, -9, -15, -27,
            -23, -9, -23, -5, -9, -16, -5, -17};
    private static final int[] MG_ROOK = {
            32, 42, 32, 51, 63, 9, 31, 43,
            27, 32, 58, 62, 80, 67, 26, 44,
            -5, 19, 26, 36, 17, 45, 61, 16,
            -24, -11, 7, 26, 24, 35, -8, -20,
            -36, -26, -12, -1, 9, -7, 6, -23,
            -45, -25, -16, -17, 3, 0, -5, -33,
            -44, -16, -20, -9, -1, 11, -6, -71,
            -19, -13, 1, 17, 16, 7, -37, -26};
    private static final int[] EG_ROOK = {
            13, 10, 18, 15, 12, 12, 8, 5,
            11, 13, 13, 11, -3, 3, 8, 3,
            7, 7, 7, 5, 4, -3, -5, -3,
            4, 3, 13, 1, 2, 1, -1, 2,
            3, 5, 8, 4, -5, -6, -8, -11,
            -4, 0, -5, -1, -7, -12, -8, -16,
            -6, -6, 0, 2, -9, -9, -11, -3,
            -9, 2, 3, -1, -5, -13, 4, -20};
    private static final int[] MG_QUEEN = {
            -28, 0, 29, 12, 59, 44, 43, 45,
            -24, -39, -5, 1, -16, 57, 28, 54,
            -13, -17, 7, 8, 29, 56, 47, 57,
            -27, -27, -16, -16, -1, 17, -2, 1,
            -9, -26, -9, -10, -2, -4, 3, -3,
            -14, 2, -11, -2, -5, 2, 14, 5,
            -35, -8, 11, 2, 8, 15, -3, 1,
            -1, -18, -9, 10, -15, -25, -31, -50};
    private static final int[] EG_QUEEN = {
            -9, 22, 22, 27, 27, 19, 10, 20,
            -17, 20, 32, 41, 58, 25, 30, 0,
            -20, 6, 9, 49, 47, 35, 19, 9,
            3, 22, 24, 45, 57, 40, 57, 36,
            -18, 28, 19, 47, 31, 34, 39, 23,
            -16, -27, 15, 6, 9, 17, 10, 5,
            -22, -23, -30, -16, -16, -23, -36, -32,
            -33, -28, -22, -43, -5, -32, -20, -41};
    private static final int[] MG_KING = {
            -65, 23, 16, -15, -56, -34, 2, 13,
            29, -1, -20, -7, -8, -4, -38, -29,
            -9, 24, 2, -16, -20, 6, 22, -22,
            -17, -20, -12, -27, -30, -25, -14, -36,
            -49, -1, -27, -39, -46, -44, -33, -51,
            -14, -14, -22, -46, -44, -30, -15, -27,
            1, 7, -8, -64, -43, -16, 9, 8,
            -15, 36, 12, -54, 8, -28, 24, 14};
    private static final int[] EG_KING = {
            -74, -35, -18, -18, -11, 15, 4, -17,
            -12, 17, 14, 17, 17, 38, 23, 11,
            10, 17, 23, 15, 20, 45, 44, 13,
            -8, 22, 24, 27, 26, 33, 26, 3,
            -18, -4, 21, 24, 27, 23, 9, -11,
            -19, -3, 11, 21, 23, 16, 7, -9,
            -27, -11, 4, 13, 14, 4, -5, -17,
            -53, -34, -21, -11, -28, -14, -24, -43};

    /** Combined material + PST per piece code and square (a1 = 0 indexing). */
    static final int[][] MG_TABLE = new int[12][64];
    static final int[][] EG_TABLE = new int[12][64];

    private static final int[] PASSED_MG = {0, 5, 10, 15, 30, 55, 90, 0};
    private static final int[] PASSED_EG = {0, 10, 18, 32, 55, 95, 150, 0};
    private static final int[] KING_ATTACK_WEIGHT = {0, 2, 2, 3, 5, 0};
    /** Penalty by accumulated king attack units (CPW-style safety table, scaled). */
    private static final int[] SAFETY_TABLE = new int[100];

    static {
        int[][] mg = {MG_PAWN, MG_KNIGHT, MG_BISHOP, MG_ROOK, MG_QUEEN, MG_KING};
        int[][] eg = {EG_PAWN, EG_KNIGHT, EG_BISHOP, EG_ROOK, EG_QUEEN, EG_KING};
        for (int t = 0; t < 6; t++) {
            for (int sq = 0; sq < 64; sq++) {
                MG_TABLE[t][sq] = MG_VALUE[t] + mg[t][sq ^ 56];
                EG_TABLE[t][sq] = EG_VALUE[t] + eg[t][sq ^ 56];
                MG_TABLE[6 + t][sq] = MG_VALUE[t] + mg[t][sq];
                EG_TABLE[6 + t][sq] = EG_VALUE[t] + eg[t][sq];
            }
        }
        for (int i = 0; i < 100; i++) {
            // smooth quadratic ramp capped at 500
            SAFETY_TABLE[i] = Math.min(500, (i * i) / 2 + i * 2);
        }
    }

    private Evaluator() {}

    /** Static evaluation from the side-to-move's perspective. */
    public static int evaluate(Position p) {
        int mg = 0, eg = 0, phase = 0;
        int[] mgSide = new int[2];
        int[] egSide = new int[2];

        long all = p.all;
        long wPawns = p.pieces[PAWN], bPawns = p.pieces[6 + PAWN];
        long wPawnAtt = ((wPawns & ~FILE_A) << 7) | ((wPawns & ~FILE_H) << 9);
        long bPawnAtt = ((bPawns & ~FILE_A) >>> 9) | ((bPawns & ~FILE_H) >>> 7);
        int wKing = p.kingSquare(WHITE), bKing = p.kingSquare(BLACK);
        long[] kingZone = {KING_ATTACKS[wKing] | (1L << wKing), KING_ATTACKS[bKing] | (1L << bKing)};
        // extend zone one rank forward
        kingZone[WHITE] |= kingZone[WHITE] << 8;
        kingZone[BLACK] |= kingZone[BLACK] >>> 8;
        int[] attackUnits = new int[2]; // units attacking the king of [color]
        int[] attackers = new int[2];

        for (int piece = 0; piece < 12; piece++) {
            long b = p.pieces[piece];
            if (b == 0) continue;
            int color = piece / 6, type = piece % 6;
            int them = 1 - color;
            long own = p.occ[color];
            long enemyPawnAtt = color == WHITE ? bPawnAtt : wPawnAtt;
            while (b != 0) {
                int sq = Long.numberOfTrailingZeros(b);
                b &= b - 1;
                mgSide[color] += MG_TABLE[piece][sq];
                egSide[color] += EG_TABLE[piece][sq];
                phase += PHASE_INC[type];
                long att;
                switch (type) {
                    case KNIGHT -> {
                        att = KNIGHT_ATTACKS[sq];
                        int mob = Long.bitCount(att & ~own & ~enemyPawnAtt);
                        mgSide[color] += (mob - 4) * 4;
                        egSide[color] += (mob - 4) * 4;
                    }
                    case BISHOP -> {
                        att = bishopAttacks(sq, all);
                        int mob = Long.bitCount(att & ~own & ~enemyPawnAtt);
                        mgSide[color] += (mob - 6) * 5;
                        egSide[color] += (mob - 6) * 5;
                    }
                    case ROOK -> {
                        att = rookAttacks(sq, all);
                        int mob = Long.bitCount(att & ~own & ~enemyPawnAtt);
                        mgSide[color] += (mob - 6) * 2;
                        egSide[color] += (mob - 6) * 4;
                        long file = FILE_MASK[sq & 7];
                        long ownPawns = p.pieces[color * 6 + PAWN];
                        long theirPawns = p.pieces[them * 6 + PAWN];
                        if ((file & ownPawns) == 0) {
                            if ((file & theirPawns) == 0) {
                                mgSide[color] += 25;
                                egSide[color] += 10;
                            } else {
                                mgSide[color] += 12;
                                egSide[color] += 6;
                            }
                        }
                        // rook on 7th
                        int rel = color == WHITE ? (sq >>> 3) : 7 - (sq >>> 3);
                        if (rel == 6) {
                            mgSide[color] += 10;
                            egSide[color] += 20;
                        }
                    }
                    case QUEEN -> {
                        att = queenAttacks(sq, all);
                        int mob = Long.bitCount(att & ~own & ~enemyPawnAtt);
                        mgSide[color] += (mob - 12);
                        egSide[color] += (mob - 12) * 2;
                    }
                    default -> att = 0L;
                }
                if (att != 0 && type != PAWN && type != KING) {
                    long hits = att & kingZone[them];
                    if (hits != 0) {
                        attackers[them]++;
                        attackUnits[them] += KING_ATTACK_WEIGHT[type] * Long.bitCount(hits);
                    }
                }
            }
        }

        // pawn structure
        for (int color = 0; color < 2; color++) {
            long pawns = p.pieces[color * 6 + PAWN];
            long theirPawns = p.pieces[(1 - color) * 6 + PAWN];
            long b = pawns;
            while (b != 0) {
                int sq = Long.numberOfTrailingZeros(b);
                b &= b - 1;
                int f = sq & 7;
                int rel = color == WHITE ? (sq >>> 3) : 7 - (sq >>> 3);
                if ((ADJACENT_FILES[f] & pawns) == 0) {
                    mgSide[color] -= 12;
                    egSide[color] -= 16;
                }
                if ((FORWARD_FILE[color][sq] & pawns) != 0) {
                    // doubled (penalise the rear pawn)
                    mgSide[color] -= 10;
                    egSide[color] -= 22;
                }
                if ((PASSED_MASK[color][sq] & theirPawns) == 0 && (FORWARD_FILE[color][sq] & pawns) == 0) {
                    int bonusMg = PASSED_MG[rel], bonusEg = PASSED_EG[rel];
                    int front = color == WHITE ? sq + 8 : sq - 8;
                    if (front >= 0 && front < 64 && (p.all & (1L << front)) != 0) {
                        bonusMg /= 2;
                        bonusEg /= 2;
                    }
                    // king proximity in the endgame
                    int ownK = p.kingSquare(color), theirK = p.kingSquare(1 - color);
                    if (front >= 0 && front < 64) {
                        bonusEg += (DISTANCE[theirK][front] * 5 - DISTANCE[ownK][front] * 2) * rel / 6;
                    }
                    mgSide[color] += bonusMg;
                    egSide[color] += bonusEg;
                }
            }
            // bishop pair
            if (Long.bitCount(p.pieces[color * 6 + BISHOP]) >= 2) {
                mgSide[color] += 30;
                egSide[color] += 50;
            }
        }

        // king safety (midgame)
        for (int color = 0; color < 2; color++) {
            int ksq = p.kingSquare(color);
            int kf = ksq & 7;
            int rel = color == WHITE ? (ksq >>> 3) : 7 - (ksq >>> 3);
            long pawns = p.pieces[color * 6 + PAWN];
            int shieldPenalty = 0;
            if (rel <= 1) {
                for (int f = Math.max(0, kf - 1); f <= Math.min(7, kf + 1); f++) {
                    long filePawns = pawns & FILE_MASK[f] & PASSED_MASK[color][ksq] /* in front */;
                    if (filePawns == 0) {
                        shieldPenalty += 25;
                        // fully open file next to the king
                        if (((p.pieces[(1 - color) * 6 + PAWN]) & FILE_MASK[f]) == 0) shieldPenalty += 10;
                    } else {
                        int nearest = color == WHITE ? Long.numberOfTrailingZeros(filePawns) : 63 - Long.numberOfLeadingZeros(filePawns);
                        int dist = Math.abs((nearest >>> 3) - (ksq >>> 3));
                        if (dist >= 2) shieldPenalty += 10 * (dist - 1);
                    }
                }
            }
            mgSide[color] -= shieldPenalty;
            if (attackers[color] >= 2 && p.pieces[(1 - color) * 6 + QUEEN] != 0) {
                mgSide[color] -= SAFETY_TABLE[Math.min(99, attackUnits[color])];
            } else if (attackers[color] >= 2) {
                mgSide[color] -= SAFETY_TABLE[Math.min(99, attackUnits[color])] / 3;
            }
        }

        mg = mgSide[WHITE] - mgSide[BLACK];
        eg = egSide[WHITE] - egSide[BLACK];
        int mgPhase = Math.min(24, phase);
        int score = (mg * mgPhase + eg * (24 - mgPhase)) / 24;

        // drawish material scaling: the stronger side has no pawns and is up less than a rook
        int strong = score > 0 ? WHITE : BLACK;
        if (p.pieces[strong * 6 + PAWN] == 0) {
            int matStrong = nonPawnMaterial(p, strong), matWeak = nonPawnMaterial(p, 1 - strong);
            if (matStrong - matWeak < 400) score /= 8;
        }

        score += p.side == WHITE ? 10 : -10; // tempo
        return p.side == WHITE ? score : -score;
    }

    private static int nonPawnMaterial(Position p, int color) {
        int b = color * 6;
        return Long.bitCount(p.pieces[b + KNIGHT]) * 320 + Long.bitCount(p.pieces[b + BISHOP]) * 330
                + Long.bitCount(p.pieces[b + ROOK]) * 500 + Long.bitCount(p.pieces[b + QUEEN]) * 950;
    }

    /** Static exchange evaluation of a capture (or quiet move to a possibly attacked square). */
    public static int see(Position p, int move) {
        if (Move.isCastle(move)) return 0;
        int from = Move.from(move), to = Move.to(move);
        int[] gain = new int[32];
        int d = 0;
        long occupied = p.all;
        int moving = p.board[from] % 6;
        int captured;
        if (Move.flag(move) == Move.EP_CAPTURE) {
            captured = PAWN;
            int capSq = p.side == WHITE ? to - 8 : to + 8;
            occupied ^= 1L << capSq;
        } else {
            captured = p.board[to] == NO_PIECE ? -1 : p.board[to] % 6;
        }
        gain[0] = captured < 0 ? 0 : SEE_VALUE[captured];
        int onSquare = moving;
        if (Move.isPromotion(move)) {
            int pt = Move.promotionType(move);
            gain[0] += SEE_VALUE[pt] - SEE_VALUE[PAWN];
            onSquare = pt;
        }
        occupied ^= 1L << from;
        long bq = p.pieces[BISHOP] | p.pieces[6 + BISHOP] | p.pieces[QUEEN] | p.pieces[6 + QUEEN];
        long rq = p.pieces[ROOK] | p.pieces[6 + ROOK] | p.pieces[QUEEN] | p.pieces[6 + QUEEN];
        long attackersBB = p.attackersTo(to, occupied) & occupied;
        int stm = 1 - p.side;
        while (true) {
            long mine = attackersBB & p.occ[stm];
            if (mine == 0) break;
            int lvaType = -1;
            long lvaBit = 0;
            for (int t = PAWN; t <= KING; t++) {
                long b = mine & p.pieces[stm * 6 + t];
                if (b != 0) {
                    lvaType = t;
                    lvaBit = b & -b;
                    break;
                }
            }
            if (lvaType == KING && (attackersBB & p.occ[1 - stm]) != 0) break; // king cannot capture into check
            d++;
            gain[d] = SEE_VALUE[onSquare] - gain[d - 1];
            if (Math.max(-gain[d - 1], gain[d]) < 0) break;
            occupied ^= lvaBit;
            attackersBB |= (bishopAttacks(to, occupied) & bq) | (rookAttacks(to, occupied) & rq);
            attackersBB &= occupied;
            onSquare = lvaType;
            stm = 1 - stm;
            if (d >= 31) break;
        }
        // every gain[1..d] corresponds to a capture that can really be made
        for (; d > 0; d--) {
            gain[d - 1] = -Math.max(-gain[d - 1], gain[d]);
        }
        return gain[0];
    }
}
