package com.thechesspeadoor.chess;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {
    private static Engine engine() {
        Engine e = new Engine(16, new Random(42));
        e.setUseBook(false);
        return e;
    }

    @Test
    void findsMateInOne() {
        String[][] cases = {
                {"6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8"},
                {"r5k1/8/8/8/8/8/5PPP/6K1 b - - 0 1", "a8a1"},
                {"r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7"},
        };
        for (String[] c : cases) {
            SearchResult r = engine().findBestMove(new Position(c[0]), 2000);
            assertEquals(c[1], r.uci(), c[0]);
            assertEquals(Engine.MATE - 1, r.score(), "mate score for " + c[0]);
        }
    }

    @Test
    void findsMateInTwo() {
        String[] fens = {
                "r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 1",
                // black to mate in two (mirror of the above)
                PositionTest.mirror("r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 1"),
                "kbK5/pp6/1P6/8/8/8/8/R7 w - - 0 1",
        };
        for (String fen : fens) {
            Position p = new Position(fen);
            SearchResult r = engine().findBestMove(p, 3000);
            assertEquals(Engine.MATE - 3, r.score(), "mate-in-2 score for " + fen + " (move " + r.uci() + ")");
            assertTrue(p.isLegal(r.move()));
        }
    }

    @Test
    void avoidsHangingQueen() {
        // black queen attacked by a pawn: engine must move/save it
        Position p = new Position("rnb1kbnr/pppp1ppp/8/4p1q1/3P4/5N2/PPP1PPPP/RNBQKB1R b KQkq - 0 3");
        SearchResult r = engine().findBestMove(p, 1000);
        Position after = p.copy();
        after.makeMove(r.move());
        // no white capture may win the queen afterwards
        for (int m : after.legalMoves()) {
            if (Move.isCapture(m)) {
                assertTrue(Evaluator.see(after, m) < 500, "engine left the queen hanging: " + r.uci());
            }
        }
    }

    @Test
    void neverReturnsIllegalMoves() {
        Random rnd = new Random(7);
        Engine white = new Engine(8, new Random(1));
        Engine black = new Engine(8, new Random(2));
        for (int game = 0; game < 4; game++) {
            ChessGame g = new ChessGame();
            // random opening to diversify
            for (int i = 0; i < 4; i++) {
                int[] legal = g.position().legalMoves();
                g.play(legal[rnd.nextInt(legal.length)]);
            }
            for (int ply = 0; ply < 80 && g.status() == GameStatus.ONGOING; ply++) {
                Engine e = g.sideToMove() == Position.WHITE ? white : black;
                SearchResult r = e.findBestMove(g.position(), 15);
                assertTrue(g.position().isLegal(r.move()), "illegal " + r.uci() + " in " + g.position().toFen());
                assertTrue(g.play(r.move()));
            }
        }
    }

    @Test
    void respectsHardDeadline() {
        Position p = new Position("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        Engine e = engine();
        long t0 = System.currentTimeMillis();
        SearchResult r = e.findBestMove(p, 300);
        long dt = System.currentTimeMillis() - t0;
        assertTrue(dt < 600, "took " + dt + " ms");
        assertTrue(p.isLegal(r.move()));
    }

    @Test
    void stopFlagInterruptsSearch() throws Exception {
        Position p = new Position();
        Engine e = engine();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignored) {
            }
            e.stop();
        });
        t.start();
        long t0 = System.currentTimeMillis();
        SearchResult r = e.findBestMove(p, 60_000);
        long dt = System.currentTimeMillis() - t0;
        t.join();
        assertTrue(dt < 2000, "stop took " + dt + " ms");
        assertTrue(p.isLegal(r.move()));
    }

    @Test
    void bookMoveIsLegalAndFast() {
        Engine e = new Engine(8, new Random(3));
        Position p = new Position();
        p.makeMove(p.parseUci("e2e4"));
        SearchResult r = e.findBestMove(p, 1000);
        assertTrue(r.fromBook());
        assertTrue(p.isLegal(r.move()));
    }

    @Test
    void searchSpeedReport() {
        Engine e = engine();
        Position p = new Position("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        SearchResult r = e.findBestMove(p, 2500);
        System.out.printf("[search] kiwipete 2.5s: depth %d, %d nodes, %d ms, %.0f knps, best %s score %d pv %s%n",
                r.depth(), r.nodes(), r.timeMs(), r.nodes() / Math.max(1.0, r.timeMs()), r.uci(), r.score(), r.pv());
        SearchResult s = engine().findBestMove(new Position(), 2500);
        System.out.printf("[search] start 2.5s: depth %d, %d nodes, %d ms, %.0f knps, best %s score %d pv %s%n",
                s.depth(), s.nodes(), s.timeMs(), s.nodes() / Math.max(1.0, s.timeMs()), s.uci(), s.score(), s.pv());
        assertTrue(r.depth() >= 6);
    }
}
