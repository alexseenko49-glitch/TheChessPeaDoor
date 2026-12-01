package com.thechesspeadoor.chess;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Concrete positions for every {@link MoveGrade} (ARCHITECTURE.md section 11). */
class MoveGraderTest {
    /** Deterministic: fixed depth, generous time cap. */
    private static final MoveGrader.Settings SETTINGS = new MoveGrader.Settings(14, 60_000, 2);

    private static MoveGrader.Analysis grade(String fen, String uci, boolean player, boolean mateExistedBefore) {
        Position p = new Position(fen);
        int m = p.parseUci(uci);
        assertNotEquals(Move.NONE, m, "illegal test move " + uci + " in " + fen);
        MoveGrader.Analysis a = new MoveGrader(SETTINGS).analyze(p, m, player, mateExistedBefore);
        System.out.println(uci + " @ " + fen + " -> " + a);
        return a;
    }

    private static MoveGrader.Analysis grade(String fen, String uci) {
        return grade(fen, uci, true, false);
    }

    @Test
    void scholarsMateIsAlien() {
        // 1.e4 e5 2.Bc4 Nc6 3.Qh5 Nf6?? 4.Qxf7#
        MoveGrader.Analysis a = grade("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7");
        assertEquals(MoveGrade.ALIEN, a.grade());
        assertEquals(1, a.mateIn());
        // the mating move of a game that ends before move 5 is ALIEN even if the mate was known before
        assertEquals(MoveGrade.ALIEN, grade("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4",
                "h5f7", true, true).grade());
    }

    @Test
    void shortForcedMateIsAlien() {
        // Ra8+ Rb8 Rxb8#: a mate in 2 appears
        MoveGrader.Analysis a = grade("6k1/5ppp/8/8/8/8/1r3PPP/R5K1 w - - 0 30", "a1a8");
        assertEquals(MoveGrade.ALIEN, a.grade());
        assertEquals(2, a.mateIn());
        // continuing a mate that already existed after the mover's previous move is just a good move
        MoveGrade continued = grade("6k1/5ppp/8/8/8/8/1r3PPP/R5K1 w - - 0 30", "a1a8", true, true).grade();
        assertTrue(continued == MoveGrade.GREAT || continued == MoveGrade.INTERESTING, continued.toString());
    }

    @Test
    void longForcedMateIsTotalAnnihilation() {
        // KQ vs K: Qd7 starts a forced mate in 6
        MoveGrader.Analysis a = grade("7k/8/8/8/8/2K5/8/3Q4 w - - 0 50", "d1d7");
        assertEquals(MoveGrade.TOTAL_ANNIHILATION, a.grade());
        assertTrue(a.mateIn() >= 5, "mate in " + a.mateIn());
    }

    @Test
    void queenSacrificeIsNetherite() {
        // Qxf6!! gives the queen (gxf6 / Bxf6 ...) for a winning attack
        MoveGrader.Analysis a = grade("r2q3k/1p2b1p1/2p1prn1/3p2Np/p1PQ1P1P/3RB1P1/PP2P2N/5RK1 w - - 1 22", "d4f6");
        assertTrue(a.grade() == MoveGrade.NETHERITE || a.grade() == MoveGrade.TOTAL_ANNIHILATION, a.toString());
        assertTrue(a.sacrifice() >= MoveGrader.ROOK_SAC);
    }

    @Test
    void rookDeflectionSacrificeIsNetherite() {
        // Re8+! Qxe8 (forced) Nf6+ forks king and queen
        MoveGrader.Analysis a = grade("3q2k1/5p1p/6p1/7N/8/8/5PPP/2B1R1K1 w - - 0 1", "e1e8");
        assertEquals(MoveGrade.NETHERITE, a.grade());
        assertEquals(500, a.sacrifice());
    }

    @Test
    void friedLiverKnightSacrificeIsBrilliant() {
        // 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6 4.Ng5 d5 5.exd5 Nxd5 6.Nxf7!
        MoveGrader.Analysis a = grade("r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w KQkq - 0 6", "g5f7");
        assertEquals(MoveGrade.BRILLIANT, a.grade());
        assertTrue(a.sacrifice() >= MoveGrader.MINOR_SAC);
    }

    @Test
    void onlyRecaptureIsGreat() {
        // 4.Nxe5 in the Four Knights: Black must take back
        assertEquals(MoveGrade.GREAT, grade("r1bqkb1r/pppp1ppp/2n2n2/4N3/4P3/2N5/PPPP1PPP/R1BQKB1R b KQkq - 0 4", "c6e5").grade());
    }

    @Test
    void normalOpeningMoveIsInteresting() {
        assertEquals(MoveGrade.INTERESTING, grade(Position.START_FEN, "e2e4").grade());
    }

    @Test
    void dubiousOpeningMoveIsWeak() {
        // 1.e4 e5 2.Nf3 f6?! (Damiano)
        assertEquals(MoveGrade.WEAK, grade("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2", "f7f6").grade());
    }

    @Test
    void missingMateInOneIsMissedWin() {
        // Ra8# is mate (the b3 pawn blocks the rook's defence); h3 keeps only an equal-ish rook ending
        MoveGrader.Analysis a = grade("6k1/5ppp/8/8/8/1P6/1r3PPP/R5K1 w - - 0 30", "h2h3");
        assertEquals(MoveGrade.MISSED_WIN, a.grade());
        assertEquals("a1a8", Move.toUci(a.bestMove()));
    }

    @Test
    void hangingBishopIsBlunder() {
        // 1.e4 d5 2.Ba6?? bxa6
        MoveGrader.Analysis a = grade("rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2", "f1a6");
        assertEquals(MoveGrade.BLUNDER, a.grade());
        assertEquals(Position.BISHOP, a.threatenedPiece());
    }

    @Test
    void hangingQueenIsWorst() {
        // 1.e4 d5 2.Qg4?? Bxg4 - the worst move in the position
        MoveGrader.Analysis a = grade("rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2", "d1g4");
        assertEquals(MoveGrade.WORST, a.grade());
        assertEquals(Position.QUEEN, a.threatenedPiece());
    }

    @Test
    void allowingMateInOneIsWorst() {
        // Fool's mate: 1.f3 e5 2.g4?? Qh4#
        assertEquals(MoveGrade.WORST, grade("rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2", "g2g4").grade());
    }

    @Test
    void uncertainSacrificeForThePlayerOnly() {
        // Bd6!? looks like it drops the bishop at depth 2, the full search finds it (nearly) best
        String fen = "4k1r1/2R1bp2/2p2p2/7p/3P3p/2P2PBK/5P2/8 w - - 0 33";
        MoveGrader.Analysis a = grade(fen, "g3d6", true, false);
        assertTrue(a.shallowLoss() >= 300, a.toString());
        assertTrue(a.grade() == MoveGrade.UNCERTAIN || a.grade() == MoveGrade.BRILLIANT, a.toString());
        // never UNCERTAIN for the monster
        assertNotEquals(MoveGrade.UNCERTAIN, grade(fen, "g3d6", false, false).grade());
    }

    @Test
    void uncertainRuleItself() {
        MoveGrader.Facts f = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 40, 20, 20, 20, 420, false, 0, 0, 150);
        assertEquals(MoveGrade.UNCERTAIN, MoveGrader.classify(f));
        MoveGrader.Facts monster = new MoveGrader.Facts(false, 30, false, 20, 0, false, false, 40, 20, 20, 20, 420, false, 0, 0, 150);
        assertNotEquals(MoveGrade.UNCERTAIN, MoveGrader.classify(monster));
    }

    @Test
    void gradeOrderIsTheContract() {
        MoveGrade[] v = MoveGrade.values();
        assertEquals(11, v.length);
        assertEquals(MoveGrade.ALIEN, v[0]);
        assertEquals(MoveGrade.TOTAL_ANNIHILATION, v[1]);
        assertEquals(MoveGrade.NETHERITE, v[2]);
        assertEquals(MoveGrade.BRILLIANT, v[3]);
        assertEquals(MoveGrade.GREAT, v[4]);
        assertEquals(MoveGrade.INTERESTING, v[5]);
        assertEquals(MoveGrade.WEAK, v[6]);
        assertEquals(MoveGrade.MISSED_WIN, v[7]);
        assertEquals(MoveGrade.BLUNDER, v[8]);
        assertEquals(MoveGrade.WORST, v[9]);
        assertEquals(MoveGrade.UNCERTAIN, v[10]);
        int secret = 0;
        for (MoveGrade g : v) if (g.isSecret()) secret |= g.bit();
        assertEquals(MoveGrade.SECRET_MASK, secret);
    }
}
