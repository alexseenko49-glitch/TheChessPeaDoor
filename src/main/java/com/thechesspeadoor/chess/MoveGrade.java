package com.thechesspeadoor.chess;

import java.util.Locale;

/**
 * Move quality grades, best to worst (ARCHITECTURE.md section 11).
 *
 * CONTRACT: order is fixed (ordinal = column in {@code textures/gui/chess/grades.png}, synced over the network).
 */
public enum MoveGrade {
    /** Forced mate in at most 4 moves that did not exist before (incl. the mating move of a game that ends before move 5). */
    ALIEN("!!!!", 0x0B6B2E, true),
    /** Starts a forced mate of 5+ moves that did not exist before. */
    TOTAL_ANNIHILATION("!!!!", 0xFF5FC8, true),
    /** Best/only move that sacrifices at least a rook and leads to a winning evaluation. */
    NETHERITE("!!!", 0x3B1F4A, true),
    /** Best or near-best sound sacrifice of at least a minor piece. */
    BRILLIANT("!!", 0x4FD8FF, true),
    /** Best move clearly better than the second best, or the only non-losing move. */
    GREAT("!", 0x1F4FB5, false),
    /** A good move (loses at most 50 centipawns). */
    INTERESTING("★", 0x5DBB3F, false),
    /** Loses 50..300 centipawns. */
    WEAK("?", 0x8B5A2B, false),
    /** There was a winning move / forced mate, the played move only keeps the game about equal. */
    MISSED_WIN("?", 0xF2607A, false),
    /** Loses 300+ centipawns or hangs a piece. */
    BLUNDER("??", 0xE02020, false),
    /** The worst legal move, allows mate in one or loses 900+ centipawns. */
    WORST("???", 0x8E2BD6, false),
    /** Player only: a shallow search calls it a blunder, the full search calls it (nearly) the best move. */
    UNCERTAIN("?!", 0xE02020, false),
    // ---------------------------------------------------------------- v3 (append only; see ARCHITECTURE.md §20)
    /** Theory move from the opening book within the first four moves. Icon: white open book. */
    BOOK("\uD83D\uDCD6", 0xC8A27A, false),
    /** Best or near-best (<= 10 cp loss). Between INTERESTING and GREAT. Icon: white thumbs-up. */
    EXCELLENT("\uD83D\uDC4D", 0x3FA34D, false),
    /** Solid move (25..50 cp loss). Icon: white check mark. */
    GOOD("\u2714", 0x5DBB3F, false),
    /** Average move (50..90 cp loss). Grey "?". */
    AVERAGE("?", 0x8A8A8A, false),
    /** The opponent offered a poisoned piece and the player correctly declined it. Icon: piece with red slash. */
    ANTI_SACRIFICE("\u2298", 0x3B1F5A, false),
    /** Between BLUNDER and WORST (600+ cp loss, not the worst move). Grey-white "!?". Monster stays silent. */
    BROKEN("!?", 0xC9C9C9, false),
    /** Sound sacrifice that is not brilliant. Icon: the sacrificed piece tilted right (variant per piece). */
    SACRIFICE("\u265E", 0x4FD8FF, false),
    /** Checkmate. Icon: white king tilted right. */
    MATE("#", 0xD02020, false),
    /** Player sacrifices a rook to deliver mate. Icon: white rook. Plays sacraficestherook + monster shout. */
    ROOK_SACRIFICE("\u265C", 0xFFFFFF, false),
    /** Rarest brilliant (queen-level sacrifice that is the only winning move). Rainbow sectors, "!?⭐". Plays music. */
    EXTREME_BRILLIANT("!?\u2B50", 0xFFFFFF, false),
    /** The mover gave check five (or more) moves in a row. Dark blue, two waves + "!", animated waves. */
    CHECKWAVE("!", 0x1B2F7A, false);

    /** Bit mask of the four grades needed (all in one rematch game) for the secret ending. */
    public static final int SECRET_MASK = (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3);

    private static final MoveGrade[] VALUES = values();

    private final String symbol;
    private final int color;
    private final boolean secret;

    MoveGrade(String symbol, int color, boolean secret) {
        this.symbol = symbol;
        this.color = color;
        this.secret = secret;
    }

    public static MoveGrade byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : INTERESTING;
    }

    /** The symbol drawn on the badge and in the move list. */
    public String symbol() {
        return symbol;
    }

    /** RGB colour of the badge. */
    public int color() {
        return color;
    }

    /** One of the four grades needed for the secret ending. */
    public boolean isSecret() {
        return secret;
    }

    public boolean isGood() {
        return ordinal() <= INTERESTING.ordinal();
    }

    public boolean isBad() {
        return this == WEAK || this == MISSED_WIN || this == BLUNDER || this == WORST;
    }

    /** Translation key of the grade name. */
    public String translationKey() {
        return "chess.thechesspeadoor.grade." + name().toLowerCase(Locale.ROOT);
    }

    /** Bit of this grade in a grade mask. */
    public int bit() {
        return 1 << ordinal();
    }
}
