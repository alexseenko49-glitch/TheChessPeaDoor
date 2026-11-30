package com.thechesspeadoor.chess;

/**
 * Result of {@link Engine#findBestMove(Position, long)}.
 *
 * @param move     best move (never {@link Move#NONE} unless the position has no legal move)
 * @param score    centipawns from the side to move's perspective (mate scores near +/-{@link Engine#MATE})
 * @param depth    completed iterative-deepening depth (0 for book moves)
 * @param nodes    nodes searched
 * @param timeMs   wall time used
 * @param fromBook true if the move came from the opening book
 * @param pv       principal variation in UCI notation (space separated)
 */
public record SearchResult(int move, int score, int depth, long nodes, long timeMs, boolean fromBook, String pv) {
    public String uci() {
        return Move.toUci(move);
    }

    public boolean isMateScore() {
        return Math.abs(score) >= Engine.MATE_BOUND;
    }
}
