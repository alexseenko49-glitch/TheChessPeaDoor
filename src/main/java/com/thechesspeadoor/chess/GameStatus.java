package com.thechesspeadoor.chess;

/** Game-state classification of a {@link Position} (from the side to move's point of view). */
public enum GameStatus {
    ONGOING,
    /** The side to move is checkmated. */
    CHECKMATE,
    STALEMATE,
    DRAW_FIFTY_MOVE,
    DRAW_REPETITION,
    DRAW_INSUFFICIENT_MATERIAL;

    public boolean isOver() {
        return this != ONGOING;
    }

    public boolean isDraw() {
        return this == STALEMATE || this == DRAW_FIFTY_MOVE || this == DRAW_REPETITION
                || this == DRAW_INSUFFICIENT_MATERIAL;
    }
}
