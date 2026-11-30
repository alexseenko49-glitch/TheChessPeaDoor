package com.thechesspeadoor.chess;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PositionTest {
    @Test
    void fenRoundTrip() {
        String[] fens = {
                Position.START_FEN,
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
                "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
                "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
                "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
                "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3",
                "8/8/8/8/8/8/8/K6k b - - 99 120",
        };
        for (String fen : fens) {
            Position p = new Position(fen);
            assertEquals(fen, p.toFen());
            assertEquals(p.computeKey(), p.key);
        }
    }

    @Test
    void epSquareOnlyKeptWhenCapturable() {
        Position p = new Position("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1");
        assertEquals(-1, p.ep);
        assertTrue(p.toFen().contains(" - "));
    }

    @Test
    void incrementalKeyMatchesFullRecompute() {
        Position p = new Position("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        java.util.Random rnd = new java.util.Random(1);
        for (int i = 0; i < 400; i++) {
            int[] moves = p.legalMoves();
            if (moves.length == 0) break;
            int m = moves[rnd.nextInt(moves.length)];
            p.makeMove(m);
            assertEquals(p.computeKey(), p.key, "after " + Move.toUci(m) + " in " + p.toFen());
        }
    }

    @Test
    void uciAndSan() {
        Position p = new Position();
        int e4 = p.parseUci("e2e4");
        assertNotEquals(Move.NONE, e4);
        assertEquals("e4", p.toSan(e4));
        assertEquals("Nf3", p.toSan(p.parseUci("g1f3")));
        assertEquals(Move.NONE, p.parseUci("e2e5"));

        Position mate = new Position("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1");
        assertEquals("Ra8#", mate.toSan(mate.parseUci("a1a8")));

        Position promo = new Position("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        assertEquals("a8=Q", promo.toSan(promo.parseUci("a7a8q")));
        assertEquals("a7a8n", Move.toUci(promo.parseUci("a7a8n")));

        Position castle = new Position("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        assertEquals("O-O", castle.toSan(castle.parseUci("e1g1")));
        assertEquals("O-O-O", castle.toSan(castle.parseUci("e1c1")));

        Position amb = new Position("k7/8/8/8/8/8/8/KN3N2 w - - 0 1");
        assertEquals("Nbd2", amb.toSan(amb.parseUci("b1d2")));
    }

    @Test
    void checkmateAndStalemate() {
        assertEquals(GameStatus.CHECKMATE,
                new Position("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3").status());
        assertEquals(GameStatus.STALEMATE, new Position("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").status());
        assertEquals(GameStatus.ONGOING, new Position().status());
    }

    @Test
    void insufficientMaterial() {
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, new Position("8/8/4k3/8/8/3K4/8/8 w - - 0 1").status());
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, new Position("8/8/4k3/8/8/3KB3/8/8 w - - 0 1").status());
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, new Position("8/8/4k3/8/8/3KN3/8/8 b - - 0 1").status());
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, new Position("8/8/4kb2/8/8/3KB3/8/8 w - - 0 1").status());
        assertEquals(GameStatus.ONGOING, new Position("8/8/4k1b1/8/8/3KB3/8/8 w - - 0 1").status());
        assertEquals(GameStatus.ONGOING, new Position("8/8/4k3/8/8/3KR3/8/8 w - - 0 1").status());
        assertEquals(GameStatus.ONGOING, new Position("8/8/4k3/8/8/3KP3/8/8 w - - 0 1").status());
    }

    @Test
    void threefoldRepetition() {
        ChessGame g = new ChessGame();
        String[] moves = {"g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1"};
        for (String m : moves) {
            assertTrue(g.playUci(m), m);
            assertEquals(GameStatus.ONGOING, g.status(), "premature draw after " + m);
        }
        assertTrue(g.playUci("f6g8"));
        assertEquals(GameStatus.DRAW_REPETITION, g.status());
    }

    @Test
    void fiftyMoveRule() {
        assertEquals(GameStatus.DRAW_FIFTY_MOVE, new Position("8/8/4k3/8/8/3K4/8/R7 w - - 100 80").status());
        assertEquals(GameStatus.ONGOING, new Position("8/8/4k3/8/8/3K4/8/R7 w - - 99 80").status());
    }

    @Test
    void openingBookLinesAreLegal() {
        assertEquals(0, OpeningBook.get().invalidLines());
        assertTrue(OpeningBook.get().contains(new Position()));
    }

    @Test
    void seeBasics() {
        // pawn takes defended knight: +knight -pawn
        Position p = new Position("4k3/8/2p5/3n4/4P3/8/8/4K3 w - - 0 1");
        assertEquals(320 - 100, Evaluator.see(p, p.parseUci("e4d5")));
        // queen takes pawn defended by pawn: loses the queen
        Position q = new Position("4k3/8/2p5/3p4/8/8/3Q4/4K3 w - - 0 1");
        assertEquals(100 - 950, Evaluator.see(q, q.parseUci("d2d5")));
        // undefended pawn
        Position u = new Position("4k3/8/8/3p4/8/8/3Q4/4K3 w - - 0 1");
        assertEquals(100, Evaluator.see(u, u.parseUci("d2d5")));
    }

    @Test
    void evaluationIsSymmetric() {
        String[] fens = {
                Position.START_FEN,
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
                "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
        };
        for (String fen : fens) {
            Position p = new Position(fen);
            Position m = new Position(mirror(fen));
            assertEquals(Evaluator.evaluate(p), Evaluator.evaluate(m), fen);
        }
    }

    /** Colour-flipped FEN (side to move swapped). */
    static String mirror(String fen) {
        String[] parts = fen.split(" ");
        String[] ranks = parts[0].split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = ranks.length - 1; i >= 0; i--) {
            for (char c : ranks[i].toCharArray()) {
                sb.append(Character.isLetter(c) ? (Character.isUpperCase(c) ? Character.toLowerCase(c) : Character.toUpperCase(c)) : c);
            }
            if (i > 0) sb.append('/');
        }
        String side = parts[1].equals("w") ? "b" : "w";
        StringBuilder castle = new StringBuilder();
        if (!parts[2].equals("-")) {
            for (char c : parts[2].toCharArray()) {
                castle.append(Character.isUpperCase(c) ? Character.toLowerCase(c) : Character.toUpperCase(c));
            }
        }
        String c = castle.length() == 0 ? "-" : sortCastle(castle.toString());
        return sb + " " + side + " " + c + " - " + parts[4] + " " + parts[5];
    }

    private static String sortCastle(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : "KQkq".toCharArray()) {
            if (s.indexOf(c) >= 0) out.append(c);
        }
        return out.toString();
    }
}
