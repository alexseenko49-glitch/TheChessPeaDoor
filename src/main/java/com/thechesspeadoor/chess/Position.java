package com.thechesspeadoor.chess;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.thechesspeadoor.chess.Bitboards.*;

/**
 * Bitboard chess position with make/unmake, Zobrist hashing, pseudo-legal move generation
 * (legality is verified in {@link #makeMove(int)}), FEN, SAN/UCI conversion and game-state detection.
 * Not thread-safe: give each thread its own copy ({@link #copy()}).
 */
public final class Position {
    public static final int WHITE = 0, BLACK = 1;
    public static final int PAWN = 0, KNIGHT = 1, BISHOP = 2, ROOK = 3, QUEEN = 4, KING = 5;
    public static final int NO_PIECE = -1;
    public static final String START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static final int CASTLE_WK = 1, CASTLE_WQ = 2, CASTLE_BK = 4, CASTLE_BQ = 8;
    private static final int[] CASTLE_MASK = new int[64];

    static {
        Arrays.fill(CASTLE_MASK, 15);
        CASTLE_MASK[0] = 15 & ~CASTLE_WQ;
        CASTLE_MASK[4] = 15 & ~(CASTLE_WK | CASTLE_WQ);
        CASTLE_MASK[7] = 15 & ~CASTLE_WK;
        CASTLE_MASK[56] = 15 & ~CASTLE_BQ;
        CASTLE_MASK[60] = 15 & ~(CASTLE_BK | CASTLE_BQ);
        CASTLE_MASK[63] = 15 & ~CASTLE_BK;
    }

    /** Piece bitboards indexed by piece code (color * 6 + type). */
    public final long[] pieces = new long[12];
    /** Occupancy per color. */
    public final long[] occ = new long[2];
    public long all;
    /** Mailbox: piece code per square or {@link #NO_PIECE}. */
    public final int[] board = new int[64];
    public int side;
    public int castling;
    /** En-passant target square, only set when an en-passant capture is pseudo-legal; else -1. */
    public int ep = -1;
    public int halfmove;
    public int fullmove = 1;
    public long key;

    // undo stacks (also hold the position-key history for repetition detection)
    private int hply;
    private long[] keyHist = new long[512];
    private int[] capHist = new int[512];
    private int[] castleHist = new int[512];
    private int[] epHist = new int[512];
    private int[] halfHist = new int[512];

    public Position() {
        setFen(START_FEN);
    }

    public Position(String fen) {
        setFen(fen);
    }

    public static int pieceCode(int color, int type) {
        return color * 6 + type;
    }

    public static int colorOf(int piece) {
        return piece / 6;
    }

    public static int typeOf(int piece) {
        return piece % 6;
    }

    public Position copy() {
        Position p = new Position(this);
        return p;
    }

    private Position(Position o) {
        System.arraycopy(o.pieces, 0, pieces, 0, 12);
        occ[0] = o.occ[0];
        occ[1] = o.occ[1];
        all = o.all;
        System.arraycopy(o.board, 0, board, 0, 64);
        side = o.side;
        castling = o.castling;
        ep = o.ep;
        halfmove = o.halfmove;
        fullmove = o.fullmove;
        key = o.key;
        hply = o.hply;
        int cap = Math.max(512, o.keyHist.length);
        keyHist = Arrays.copyOf(o.keyHist, cap);
        capHist = Arrays.copyOf(o.capHist, cap);
        castleHist = Arrays.copyOf(o.castleHist, cap);
        epHist = Arrays.copyOf(o.epHist, cap);
        halfHist = Arrays.copyOf(o.halfHist, cap);
    }

    // ------------------------------------------------------------------ FEN

    public void setFen(String fen) {
        String[] parts = fen.trim().split("\\s+");
        if (parts.length < 2) throw new IllegalArgumentException("Bad FEN: " + fen);
        Arrays.fill(pieces, 0L);
        occ[0] = occ[1] = all = 0L;
        Arrays.fill(board, NO_PIECE);
        int r = 7, f = 0;
        for (char c : parts[0].toCharArray()) {
            if (c == '/') {
                r--;
                f = 0;
            } else if (c >= '1' && c <= '8') {
                f += c - '0';
            } else {
                int idx = "PNBRQKpnbrqk".indexOf(c);
                if (idx < 0 || r < 0 || f > 7) throw new IllegalArgumentException("Bad FEN: " + fen);
                int color = idx < 6 ? WHITE : BLACK;
                addPiece(r * 8 + f, pieceCode(color, idx % 6));
                f++;
            }
        }
        if (Long.bitCount(pieces[pieceCode(WHITE, KING)]) != 1 || Long.bitCount(pieces[pieceCode(BLACK, KING)]) != 1) {
            throw new IllegalArgumentException("FEN must contain exactly one king per side: " + fen);
        }
        side = parts[1].equals("b") ? BLACK : WHITE;
        castling = 0;
        if (parts.length > 2) {
            for (char c : parts[2].toCharArray()) {
                switch (c) {
                    case 'K' -> castling |= CASTLE_WK;
                    case 'Q' -> castling |= CASTLE_WQ;
                    case 'k' -> castling |= CASTLE_BK;
                    case 'q' -> castling |= CASTLE_BQ;
                    default -> { }
                }
            }
        }
        // drop castling rights that are inconsistent with the piece placement
        if (board[4] != pieceCode(WHITE, KING)) castling &= ~(CASTLE_WK | CASTLE_WQ);
        if (board[7] != pieceCode(WHITE, ROOK)) castling &= ~CASTLE_WK;
        if (board[0] != pieceCode(WHITE, ROOK)) castling &= ~CASTLE_WQ;
        if (board[60] != pieceCode(BLACK, KING)) castling &= ~(CASTLE_BK | CASTLE_BQ);
        if (board[63] != pieceCode(BLACK, ROOK)) castling &= ~CASTLE_BK;
        if (board[56] != pieceCode(BLACK, ROOK)) castling &= ~CASTLE_BQ;
        ep = -1;
        if (parts.length > 3 && !parts[3].equals("-")) {
            int sq = Move.parseSquare(parts[3]);
            if (sq >= 0 && (PAWN_ATTACKS[1 - side][sq] & pieces[pieceCode(side, PAWN)]) != 0) {
                ep = sq;
            }
        }
        halfmove = parts.length > 4 ? parseIntOr(parts[4], 0) : 0;
        fullmove = parts.length > 5 ? Math.max(1, parseIntOr(parts[5], 1)) : 1;
        hply = 0;
        key = computeKey();
    }

    private static int parseIntOr(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int r = 7; r >= 0; r--) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                int p = board[r * 8 + f];
                if (p == NO_PIECE) {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append("PNBRQKpnbrqk".charAt(p));
                }
            }
            if (empty > 0) sb.append(empty);
            if (r > 0) sb.append('/');
        }
        sb.append(side == WHITE ? " w " : " b ");
        if (castling == 0) {
            sb.append('-');
        } else {
            if ((castling & CASTLE_WK) != 0) sb.append('K');
            if ((castling & CASTLE_WQ) != 0) sb.append('Q');
            if ((castling & CASTLE_BK) != 0) sb.append('k');
            if ((castling & CASTLE_BQ) != 0) sb.append('q');
        }
        sb.append(' ').append(ep < 0 ? "-" : Move.squareName(ep));
        sb.append(' ').append(halfmove).append(' ').append(fullmove);
        return sb.toString();
    }

    public long computeKey() {
        long k = 0L;
        for (int sq = 0; sq < 64; sq++) {
            if (board[sq] != NO_PIECE) k ^= Zobrist.PIECE[board[sq]][sq];
        }
        k ^= Zobrist.CASTLING[castling];
        if (ep >= 0) k ^= Zobrist.EP_FILE[ep & 7];
        if (side == BLACK) k ^= Zobrist.SIDE;
        return k;
    }

    // ------------------------------------------------------------------ piece helpers

    private void addPiece(int sq, int piece) {
        long b = 1L << sq;
        pieces[piece] |= b;
        occ[piece / 6] |= b;
        all |= b;
        board[sq] = piece;
    }

    private void removePiece(int sq) {
        int piece = board[sq];
        long b = ~(1L << sq);
        pieces[piece] &= b;
        occ[piece / 6] &= b;
        all &= b;
        board[sq] = NO_PIECE;
    }

    private void movePiece(int from, int to) {
        int piece = board[from];
        long b = (1L << from) | (1L << to);
        pieces[piece] ^= b;
        occ[piece / 6] ^= b;
        all ^= b;
        board[from] = NO_PIECE;
        board[to] = piece;
    }

    public int kingSquare(int color) {
        return Long.numberOfTrailingZeros(pieces[color * 6 + KING]);
    }

    public long bb(int color, int type) {
        return pieces[color * 6 + type];
    }

    public int hply() {
        return hply;
    }

    // ------------------------------------------------------------------ attacks

    public boolean isSquareAttacked(int sq, int by) {
        int base = by * 6;
        if ((PAWN_ATTACKS[1 - by][sq] & pieces[base + PAWN]) != 0) return true;
        if ((KNIGHT_ATTACKS[sq] & pieces[base + KNIGHT]) != 0) return true;
        if ((KING_ATTACKS[sq] & pieces[base + KING]) != 0) return true;
        long bq = pieces[base + BISHOP] | pieces[base + QUEEN];
        if (bq != 0 && (bishopAttacks(sq, all) & bq) != 0) return true;
        long rq = pieces[base + ROOK] | pieces[base + QUEEN];
        return rq != 0 && (rookAttacks(sq, all) & rq) != 0;
    }

    /** All pieces (both colors) attacking {@code sq} given an occupancy. */
    public long attackersTo(int sq, long occupancy) {
        return (PAWN_ATTACKS[BLACK][sq] & pieces[PAWN])
                | (PAWN_ATTACKS[WHITE][sq] & pieces[6 + PAWN])
                | (KNIGHT_ATTACKS[sq] & (pieces[KNIGHT] | pieces[6 + KNIGHT]))
                | (KING_ATTACKS[sq] & (pieces[KING] | pieces[6 + KING]))
                | (bishopAttacks(sq, occupancy) & (pieces[BISHOP] | pieces[6 + BISHOP] | pieces[QUEEN] | pieces[6 + QUEEN]))
                | (rookAttacks(sq, occupancy) & (pieces[ROOK] | pieces[6 + ROOK] | pieces[QUEEN] | pieces[6 + QUEEN]));
    }

    public boolean inCheck() {
        return isSquareAttacked(kingSquare(side), 1 - side);
    }

    public boolean hasNonPawnMaterial(int color) {
        int b = color * 6;
        return (pieces[b + KNIGHT] | pieces[b + BISHOP] | pieces[b + ROOK] | pieces[b + QUEEN]) != 0;
    }

    // ------------------------------------------------------------------ move generation

    /**
     * Generates pseudo-legal moves into {@code moves} starting at {@code start}; returns the new end index.
     * When {@code tacticalOnly}, only captures and queen promotions are generated.
     */
    public int generate(int[] moves, int start, boolean tacticalOnly) {
        int n = start;
        final int us = side, them = 1 - us;
        final long own = occ[us], enemy = occ[them], empty = ~all;
        final int base = us * 6;

        // pawns
        long pawns = pieces[base + PAWN];
        long promoRank = us == WHITE ? RANK_8 : RANK_1;
        if (us == WHITE) {
            long single = (pawns << 8) & empty;
            long dbl = ((single & RANK_3) << 8) & empty;
            long capL = ((pawns & ~FILE_A) << 7) & enemy;
            long capR = ((pawns & ~FILE_H) << 9) & enemy;
            if (!tacticalOnly) n = addPawnMoves(moves, n, single & ~promoRank, -8, Move.QUIET);
            n = addPromotions(moves, n, single & promoRank, -8, false, tacticalOnly);
            if (!tacticalOnly) n = addPawnMoves(moves, n, dbl, -16, Move.DOUBLE_PUSH);
            n = addPawnMoves(moves, n, capL & ~promoRank, -7, Move.CAPTURE);
            n = addPawnMoves(moves, n, capR & ~promoRank, -9, Move.CAPTURE);
            n = addPromotions(moves, n, capL & promoRank, -7, true, tacticalOnly);
            n = addPromotions(moves, n, capR & promoRank, -9, true, tacticalOnly);
        } else {
            long single = (pawns >>> 8) & empty;
            long dbl = ((single & RANK_6) >>> 8) & empty;
            long capL = ((pawns & ~FILE_A) >>> 9) & enemy;
            long capR = ((pawns & ~FILE_H) >>> 7) & enemy;
            if (!tacticalOnly) n = addPawnMoves(moves, n, single & ~promoRank, 8, Move.QUIET);
            n = addPromotions(moves, n, single & promoRank, 8, false, tacticalOnly);
            if (!tacticalOnly) n = addPawnMoves(moves, n, dbl, 16, Move.DOUBLE_PUSH);
            n = addPawnMoves(moves, n, capL & ~promoRank, 9, Move.CAPTURE);
            n = addPawnMoves(moves, n, capR & ~promoRank, 7, Move.CAPTURE);
            n = addPromotions(moves, n, capL & promoRank, 9, true, tacticalOnly);
            n = addPromotions(moves, n, capR & promoRank, 7, true, tacticalOnly);
        }
        if (ep >= 0) {
            long attackers = PAWN_ATTACKS[them][ep] & pawns;
            while (attackers != 0) {
                int from = Long.numberOfTrailingZeros(attackers);
                attackers &= attackers - 1;
                moves[n++] = Move.of(from, ep, Move.EP_CAPTURE);
            }
        }

        long targets = tacticalOnly ? enemy : ~own;
        // knights
        long b = pieces[base + KNIGHT];
        while (b != 0) {
            int from = Long.numberOfTrailingZeros(b);
            b &= b - 1;
            n = addMoves(moves, n, from, KNIGHT_ATTACKS[from] & targets, enemy);
        }
        b = pieces[base + BISHOP];
        while (b != 0) {
            int from = Long.numberOfTrailingZeros(b);
            b &= b - 1;
            n = addMoves(moves, n, from, bishopAttacks(from, all) & targets, enemy);
        }
        b = pieces[base + ROOK];
        while (b != 0) {
            int from = Long.numberOfTrailingZeros(b);
            b &= b - 1;
            n = addMoves(moves, n, from, rookAttacks(from, all) & targets, enemy);
        }
        b = pieces[base + QUEEN];
        while (b != 0) {
            int from = Long.numberOfTrailingZeros(b);
            b &= b - 1;
            n = addMoves(moves, n, from, queenAttacks(from, all) & targets, enemy);
        }
        int ksq = kingSquare(us);
        n = addMoves(moves, n, ksq, KING_ATTACKS[ksq] & targets, enemy);

        if (!tacticalOnly && castling != 0) {
            if (us == WHITE) {
                if ((castling & CASTLE_WK) != 0 && (all & 0x60L) == 0
                        && !isSquareAttacked(4, BLACK) && !isSquareAttacked(5, BLACK) && !isSquareAttacked(6, BLACK)) {
                    moves[n++] = Move.of(4, 6, Move.KING_CASTLE);
                }
                if ((castling & CASTLE_WQ) != 0 && (all & 0x0EL) == 0
                        && !isSquareAttacked(4, BLACK) && !isSquareAttacked(3, BLACK) && !isSquareAttacked(2, BLACK)) {
                    moves[n++] = Move.of(4, 2, Move.QUEEN_CASTLE);
                }
            } else {
                if ((castling & CASTLE_BK) != 0 && (all & (0x60L << 56)) == 0
                        && !isSquareAttacked(60, WHITE) && !isSquareAttacked(61, WHITE) && !isSquareAttacked(62, WHITE)) {
                    moves[n++] = Move.of(60, 62, Move.KING_CASTLE);
                }
                if ((castling & CASTLE_BQ) != 0 && (all & (0x0EL << 56)) == 0
                        && !isSquareAttacked(60, WHITE) && !isSquareAttacked(59, WHITE) && !isSquareAttacked(58, WHITE)) {
                    moves[n++] = Move.of(60, 58, Move.QUEEN_CASTLE);
                }
            }
        }
        return n;
    }

    private static int addPawnMoves(int[] moves, int n, long targets, int delta, int flag) {
        while (targets != 0) {
            int to = Long.numberOfTrailingZeros(targets);
            targets &= targets - 1;
            moves[n++] = Move.of(to + delta, to, flag);
        }
        return n;
    }

    private static int addPromotions(int[] moves, int n, long targets, int delta, boolean capture, boolean queenOnly) {
        while (targets != 0) {
            int to = Long.numberOfTrailingZeros(targets);
            targets &= targets - 1;
            int from = to + delta;
            int base = capture ? Move.PROMO_CAPTURE_N : Move.PROMO_N;
            moves[n++] = Move.of(from, to, base + 3); // queen first
            if (!queenOnly) {
                moves[n++] = Move.of(from, to, base);
                moves[n++] = Move.of(from, to, base + 2);
                moves[n++] = Move.of(from, to, base + 1);
            }
        }
        return n;
    }

    private static int addMoves(int[] moves, int n, int from, long targets, long enemy) {
        while (targets != 0) {
            int to = Long.numberOfTrailingZeros(targets);
            targets &= targets - 1;
            moves[n++] = Move.of(from, to, (enemy & (1L << to)) != 0 ? Move.CAPTURE : Move.QUIET);
        }
        return n;
    }

    // ------------------------------------------------------------------ make / unmake

    private void ensureCapacity() {
        if (hply >= keyHist.length) {
            int cap = keyHist.length * 2;
            keyHist = Arrays.copyOf(keyHist, cap);
            capHist = Arrays.copyOf(capHist, cap);
            castleHist = Arrays.copyOf(castleHist, cap);
            epHist = Arrays.copyOf(epHist, cap);
            halfHist = Arrays.copyOf(halfHist, cap);
        }
    }

    /**
     * Makes a pseudo-legal move. Returns false (and leaves the position unchanged) if the move
     * would leave the mover's king in check.
     */
    public boolean makeMove(int m) {
        ensureCapacity();
        final int from = Move.from(m), to = Move.to(m), flag = Move.flag(m);
        final int us = side, them = 1 - us;
        final int piece = board[from];
        keyHist[hply] = key;
        castleHist[hply] = castling;
        epHist[hply] = ep;
        halfHist[hply] = halfmove;
        int captured = NO_PIECE;

        long k = key;
        if (ep >= 0) {
            k ^= Zobrist.EP_FILE[ep & 7];
            ep = -1;
        }
        if (flag == Move.EP_CAPTURE) {
            int capSq = us == WHITE ? to - 8 : to + 8;
            captured = board[capSq];
            k ^= Zobrist.PIECE[captured][capSq];
            removePiece(capSq);
        } else if ((flag & 4) != 0) {
            captured = board[to];
            k ^= Zobrist.PIECE[captured][to];
            removePiece(to);
        }
        capHist[hply] = captured;
        k ^= Zobrist.PIECE[piece][from] ^ Zobrist.PIECE[piece][to];
        movePiece(from, to);
        if ((flag & 8) != 0) {
            int promo = us * 6 + (flag & 3) + KNIGHT;
            k ^= Zobrist.PIECE[piece][to] ^ Zobrist.PIECE[promo][to];
            removePiece(to);
            addPiece(to, promo);
        } else if (flag == Move.KING_CASTLE) {
            int rf = to + 1, rt = to - 1;
            int rook = board[rf];
            k ^= Zobrist.PIECE[rook][rf] ^ Zobrist.PIECE[rook][rt];
            movePiece(rf, rt);
        } else if (flag == Move.QUEEN_CASTLE) {
            int rf = to - 2, rt = to + 1;
            int rook = board[rf];
            k ^= Zobrist.PIECE[rook][rf] ^ Zobrist.PIECE[rook][rt];
            movePiece(rf, rt);
        } else if (flag == Move.DOUBLE_PUSH) {
            int epSq = (from + to) >>> 1;
            if ((PAWN_ATTACKS[us][epSq] & pieces[them * 6 + PAWN]) != 0) {
                ep = epSq;
                k ^= Zobrist.EP_FILE[epSq & 7];
            }
        }
        int newCastling = castling & CASTLE_MASK[from] & CASTLE_MASK[to];
        if (newCastling != castling) {
            k ^= Zobrist.CASTLING[castling] ^ Zobrist.CASTLING[newCastling];
            castling = newCastling;
        }
        if (piece % 6 == PAWN || captured != NO_PIECE) {
            halfmove = 0;
        } else {
            halfmove++;
        }
        if (us == BLACK) fullmove++;
        side = them;
        k ^= Zobrist.SIDE;
        key = k;
        hply++;
        if (isSquareAttacked(kingSquare(us), them)) {
            unmakeMove(m);
            return false;
        }
        return true;
    }

    public void unmakeMove(int m) {
        hply--;
        side = 1 - side;
        final int us = side;
        final int from = Move.from(m), to = Move.to(m), flag = Move.flag(m);
        castling = castleHist[hply];
        ep = epHist[hply];
        halfmove = halfHist[hply];
        key = keyHist[hply];
        if (us == BLACK) fullmove--;
        if ((flag & 8) != 0) {
            removePiece(to);
            addPiece(to, us * 6 + PAWN);
        } else if (flag == Move.KING_CASTLE) {
            movePiece(to - 1, to + 1);
        } else if (flag == Move.QUEEN_CASTLE) {
            movePiece(to + 1, to - 2);
        }
        movePiece(to, from);
        int captured = capHist[hply];
        if (captured != NO_PIECE) {
            int capSq = flag == Move.EP_CAPTURE ? (us == WHITE ? to - 8 : to + 8) : to;
            addPiece(capSq, captured);
        }
    }

    public void makeNullMove() {
        ensureCapacity();
        keyHist[hply] = key;
        castleHist[hply] = castling;
        epHist[hply] = ep;
        halfHist[hply] = halfmove;
        capHist[hply] = NO_PIECE;
        if (ep >= 0) {
            key ^= Zobrist.EP_FILE[ep & 7];
            ep = -1;
        }
        halfmove++;
        side = 1 - side;
        key ^= Zobrist.SIDE;
        hply++;
    }

    public void unmakeNullMove() {
        hply--;
        side = 1 - side;
        castling = castleHist[hply];
        ep = epHist[hply];
        halfmove = halfHist[hply];
        key = keyHist[hply];
    }

    // ------------------------------------------------------------------ legal moves / conversion

    /** All legal moves of the side to move. */
    public int[] legalMoves() {
        int[] buf = new int[256];
        int n = generate(buf, 0, false);
        int[] out = new int[n];
        int c = 0;
        for (int i = 0; i < n; i++) {
            if (makeMove(buf[i])) {
                unmakeMove(buf[i]);
                out[c++] = buf[i];
            }
        }
        return Arrays.copyOf(out, c);
    }

    public boolean hasLegalMove() {
        int[] buf = new int[256];
        int n = generate(buf, 0, false);
        for (int i = 0; i < n; i++) {
            if (makeMove(buf[i])) {
                unmakeMove(buf[i]);
                return true;
            }
        }
        return false;
    }

    public boolean isLegal(int move) {
        if (move == Move.NONE) return false;
        for (int m : legalMoves()) {
            if (m == move) return true;
        }
        return false;
    }

    /** Parses a UCI move string and returns the matching legal move, or {@link Move#NONE}. */
    public int parseUci(String uci) {
        if (uci == null) return Move.NONE;
        uci = uci.trim().toLowerCase();
        for (int m : legalMoves()) {
            if (Move.toUci(m).equals(uci)) return m;
        }
        return Move.NONE;
    }

    /** Standard Algebraic Notation of a legal move in this position (with +/#). */
    public String toSan(int move) {
        int from = Move.from(move), to = Move.to(move), flag = Move.flag(move);
        int piece = board[from];
        if (piece == NO_PIECE) return Move.toUci(move);
        int type = piece % 6;
        StringBuilder sb = new StringBuilder();
        if (flag == Move.KING_CASTLE) {
            sb.append("O-O");
        } else if (flag == Move.QUEEN_CASTLE) {
            sb.append("O-O-O");
        } else if (type == PAWN) {
            if (Move.isCapture(move)) sb.append((char) ('a' + (from & 7))).append('x');
            sb.append(Move.squareName(to));
            if (Move.isPromotion(move)) sb.append('=').append("NBRQ".charAt(flag & 3));
        } else {
            sb.append("PNBRQK".charAt(type));
            boolean ambiguous = false, sameFile = false, sameRank = false;
            for (int m : legalMoves()) {
                if (m != move && Move.to(m) == to && board[Move.from(m)] == piece) {
                    ambiguous = true;
                    if ((Move.from(m) & 7) == (from & 7)) sameFile = true;
                    if ((Move.from(m) >>> 3) == (from >>> 3)) sameRank = true;
                }
            }
            if (ambiguous) {
                if (!sameFile) {
                    sb.append((char) ('a' + (from & 7)));
                } else if (!sameRank) {
                    sb.append((char) ('1' + (from >>> 3)));
                } else {
                    sb.append(Move.squareName(from));
                }
            }
            if (Move.isCapture(move)) sb.append('x');
            sb.append(Move.squareName(to));
        }
        if (makeMove(move)) {
            if (inCheck()) sb.append(hasLegalMove() ? '+' : '#');
            unmakeMove(move);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ game state

    /** True if the current position occurred at least {@code times} times before (since the last irreversible move). */
    public int repetitionCount() {
        int count = 0;
        int limit = Math.max(0, hply - halfmove);
        for (int i = hply - 2; i >= limit; i -= 2) {
            if (keyHist[i] == key) count++;
        }
        return count;
    }

    /** Search helper: the position repeated at least once since the last irreversible move. */
    public boolean isRepetition() {
        int limit = Math.max(0, hply - halfmove);
        for (int i = hply - 4; i >= limit; i -= 2) {
            if (keyHist[i] == key) return true;
        }
        return false;
    }

    public boolean isInsufficientMaterial() {
        if ((pieces[PAWN] | pieces[6 + PAWN] | pieces[ROOK] | pieces[6 + ROOK] | pieces[QUEEN] | pieces[6 + QUEEN]) != 0) {
            return false;
        }
        long knights = pieces[KNIGHT] | pieces[6 + KNIGHT];
        long bishops = pieces[BISHOP] | pieces[6 + BISHOP];
        int minors = Long.bitCount(knights | bishops);
        if (minors <= 1) return true;
        if (knights == 0) {
            // only bishops: dead if they all stand on the same colour
            return (bishops & LIGHT_SQUARES) == 0 || (bishops & DARK_SQUARES) == 0;
        }
        return false;
    }

    public GameStatus status() {
        boolean any = hasLegalMove();
        if (!any) return inCheck() ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        if (isInsufficientMaterial()) return GameStatus.DRAW_INSUFFICIENT_MATERIAL;
        if (halfmove >= 100) return GameStatus.DRAW_FIFTY_MOVE;
        if (repetitionCount() >= 2) return GameStatus.DRAW_REPETITION;
        return GameStatus.ONGOING;
    }

    // ------------------------------------------------------------------ perft

    public long perft(int depth) {
        if (depth == 0) return 1L;
        return perft(depth, new int[256 * (depth + 1)], 0);
    }

    private long perft(int depth, int[] stack, int start) {
        int end = generate(stack, start, false);
        long nodes = 0;
        for (int i = start; i < end; i++) {
            int m = stack[i];
            if (!makeMove(m)) continue;
            nodes += depth == 1 ? 1 : perft(depth - 1, stack, end);
            unmakeMove(m);
        }
        return nodes;
    }

    /** Debug helper: per-move perft counts. */
    public List<String> divide(int depth) {
        List<String> out = new ArrayList<>();
        for (int m : legalMoves()) {
            makeMove(m);
            out.add(Move.toUci(m) + ": " + perft(depth - 1));
            unmakeMove(m);
        }
        return out;
    }

    @Override
    public String toString() {
        return toFen();
    }
}
