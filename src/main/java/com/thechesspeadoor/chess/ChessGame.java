package com.thechesspeadoor.chess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A game record: the current position plus the played moves (UCI and SAN).
 * Replaying the UCI list from the start FEN reproduces the position including repetition history.
 */
public final class ChessGame {
    private final String startFen;
    private final Position position;
    private final List<String> uciMoves = new ArrayList<>();
    private final List<String> sanMoves = new ArrayList<>();
    private int lastMove = Move.NONE;

    public ChessGame() {
        this(Position.START_FEN);
    }

    public ChessGame(String startFen) {
        this.startFen = startFen;
        this.position = new Position(startFen);
    }

    /** Rebuilds a game from a start FEN and a list of UCI moves (stops at the first illegal move). */
    public static ChessGame replay(String startFen, List<String> uci) {
        ChessGame g = new ChessGame(startFen);
        for (String s : uci) {
            int m = g.position.parseUci(s);
            if (m == Move.NONE || !g.play(m)) break;
        }
        return g;
    }

    /** Plays a move if it is legal. Returns false (unchanged) otherwise. */
    public boolean play(int move) {
        if (!position.isLegal(move)) return false;
        String san = position.toSan(move);
        position.makeMove(move);
        uciMoves.add(Move.toUci(move));
        sanMoves.add(san);
        lastMove = move;
        return true;
    }

    public boolean playUci(String uci) {
        int m = position.parseUci(uci);
        return m != Move.NONE && play(m);
    }

    public Position position() {
        return position;
    }

    public String startFen() {
        return startFen;
    }

    public List<String> uciMoves() {
        return Collections.unmodifiableList(uciMoves);
    }

    public List<String> sanMoves() {
        return Collections.unmodifiableList(sanMoves);
    }

    public int lastMove() {
        return lastMove;
    }

    public int sideToMove() {
        return position.side;
    }

    public GameStatus status() {
        return position.status();
    }
}
