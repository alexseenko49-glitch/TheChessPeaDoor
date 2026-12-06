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
        assertTrue(continued == MoveGrade.GREAT || continued == MoveGrade.INTERESTING || continued == MoveGrade.EXCELLENT, continued.toString());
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
    void normalOpeningMoveIsBookThenInteresting() {
        // v3: 1.e4 is a book move within the first four moves -> BOOK takes precedence over the quality grade
        assertEquals(MoveGrade.BOOK, grade(Position.START_FEN, "e2e4").grade());
        // a sensible but not best middlegame move (10..25 cp) is still INTERESTING
        MoveGrader.Analysis a = grade(ITALIAN, "c4b3");
        assertEquals(MoveGrade.INTERESTING, a.grade(), a.toString());
    }

    // ------------------------------------------------------------------ v3 (ARCHITECTURE.md section 20)

    /** Giuoco Pianissimo after 6...O-O (not in the book). */
    private static final String ITALIAN = "r1bq1rk1/ppp2ppp/2np1n2/2b1p3/2B1P3/2PP1N2/PP3PPP/RNBQ1RK1 w - - 0 7";
    /** 1.e4 e5 2.Qf3 Nc6 (not in the book). */
    private static final String EARLY_QUEEN = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5Q2/PPPP1PPP/RNB1KBNR w KQkq - 2 3";

    private static MoveGrader.Analysis grade(String fen, String uci, MoveGrader.Context ctx) {
        Position p = new Position(fen);
        int m = p.parseUci(uci);
        assertNotEquals(Move.NONE, m, "illegal test move " + uci + " in " + fen);
        MoveGrader.Analysis a = new MoveGrader(SETTINGS).analyze(p, m, ctx);
        System.out.println(uci + " @ " + fen + " " + ctx + " -> " + a);
        return a;
    }

    @Test
    void bookMoveOnlyInTheFirstFourMoves() {
        // 1.e4 c5 2.d4 cxd4 3.c3 (Smith-Morra, in the book): BOOK even though it offers a pawn
        MoveGrader.Analysis morra = grade("rnbqkbnr/pp1ppppp/8/8/3pP3/8/PPP2PPP/RNBQKBNR w KQkq - 0 3", "c2c3");
        assertEquals(MoveGrade.BOOK, morra.grade(), morra.toString());
        // the monster gets BOOK too
        assertEquals(MoveGrade.BOOK, grade("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", "c7c5", false, false).grade());
        // a move that is not in the book is never BOOK
        assertNotEquals(MoveGrade.BOOK, grade(Position.START_FEN, "g1h3").grade());
        assertTrue(OpeningBook.get().isBookMove(new Position(), new Position().parseUci("d2d4")));
    }

    @Test
    void qualityBands() {
        // castling: best move, not clearly better than the alternatives -> EXCELLENT
        MoveGrader.Analysis ex = grade("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 1 5", "e1g1");
        assertEquals(MoveGrade.EXCELLENT, ex.grade(), ex.toString());
        // 25..50 cp -> GOOD
        MoveGrader.Analysis good = grade(ITALIAN, "b1a3");
        assertEquals(MoveGrade.GOOD, good.grade(), good.toString());
        // 50..90 cp -> AVERAGE
        MoveGrader.Analysis avg = grade(EARLY_QUEEN, "a2a3");
        assertEquals(MoveGrade.AVERAGE, avg.grade(), avg.toString());
    }

    @Test
    void queenForAPawnIsBrokenNotWorst() {
        // 3.Qxf7+?? Kxf7: 600..900 cp, but 3.Qf6?? (the queen for nothing) is worse
        MoveGrader.Analysis broken = grade(EARLY_QUEEN, "f3f7");
        assertEquals(MoveGrade.BROKEN, broken.grade(), broken.toString());
        assertEquals(MoveGrade.WORST, grade(EARLY_QUEEN, "f3f6").grade());
    }

    @Test
    void pawnSacrificeIsSacrifice() {
        // 7.d4!? exd4 cxd4 is fine: a sound pawn offer that is not brilliant
        MoveGrader.Analysis a = grade(ITALIAN, "d3d4");
        assertEquals(MoveGrade.SACRIFICE, a.grade(), a.toString());
        assertEquals(Position.PAWN, a.sacrificedPiece());
        assertEquals(Position.PAWN, a.variant());
    }

    @Test
    void decliningAPoisonedBishopIsAntiSacrifice() {
        // ...Rxa5?? allows Re8# (the a8 rook is the only back-rank guard); ...h6 declines the bait and makes luft
        String fen = "r5k1/5ppp/8/B7/8/8/5PPP/4R1K1 b - - 0 25";
        MoveGrader.Analysis a = grade(fen, "h7h6", false, false);
        assertEquals(MoveGrade.ANTI_SACRIFICE, a.grade(), a.toString());
        // taking it is a disaster
        assertTrue(grade(fen, "a8a5", false, false).grade().isBad());
    }

    @Test
    void checkmateIsMateUnlessAlien() {
        // a back-rank mate in the middle game
        MoveGrader.Analysis a = grade("6k1/5ppp/8/8/8/1P6/1r3PPP/R5K1 w - - 0 30", "a1a8");
        assertEquals(MoveGrade.MATE, a.grade(), a.toString());
        // the monster mates before move 5 (Fool's mate): MATE, ALIEN is player-only
        assertEquals(MoveGrade.MATE, grade("rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq g3 0 2", "d8h4", false, false).grade());
        // the player mates before move 5: ALIEN
        assertEquals(MoveGrade.ALIEN, grade("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7").grade());
    }

    @Test
    void rookSacrificeForMateIsRookSacrificeForThePlayer() {
        // 30.Re8+! Qxe8 31.Qxe8#
        String fen = "3q2k1/5ppp/8/8/8/8/4RPPP/4Q1K1 w - - 0 30";
        MoveGrader.Analysis a = grade(fen, "e2e8");
        assertEquals(MoveGrade.ROOK_SACRIFICE, a.grade(), a.toString());
        // the secret-ending ALIEN bit is still earned (a new forced mate in 2)
        assertTrue((a.secretBits() & MoveGrade.ALIEN.bit()) != 0);
        // never for the monster
        assertNotEquals(MoveGrade.ROOK_SACRIFICE, grade(fen, "e2e8", false, false).grade());
    }

    @Test
    void anastasiaQueenSacrificeIsExtremeBrilliant() {
        // 25.Qxh7+!! Kxh7 26.Rh3# - the queen for a pawn is the only winning move (Ne7 hangs to the queen otherwise)
        MoveGrader.Analysis a = grade("r2q3k/4Nppp/8/7Q/8/4R3/5PPP/6K1 w - - 0 25", "h5h7");
        assertEquals(MoveGrade.EXTREME_BRILLIANT, a.grade(), a.toString());
        assertTrue(a.sacrifice() >= MoveGrader.QUEEN_SAC);
        assertEquals(2, a.mateIn());
    }

    @Test
    void fifthCheckInARowIsCheckwave() {
        // KQ vs K, the mate is already known: a good fifth consecutive check -> CHECKWAVE (variant = streak)
        String fen = "7k/8/8/8/8/2K5/8/3Q4 w - - 0 50";
        MoveGrader.Analysis a = grade(fen, "d1d8", new MoveGrader.Context(true, true, 4));
        assertTrue(a.givesCheck());
        assertEquals(5, a.checkStreak());
        assertEquals(MoveGrade.CHECKWAVE, a.grade(), a.toString());
        assertEquals(5, a.variant());
        // the fourth check is not a wave yet
        assertNotEquals(MoveGrade.CHECKWAVE, grade(fen, "d1d8", new MoveGrader.Context(true, true, 3)).grade());
    }

    @Test
    void precedenceRules() {
        // CHECKWAVE never hides a bad grade
        MoveGrader.Facts badCheck = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 0, -400, 400, 400, 400,
                false, 0, 0, 0, false, -1, false, false, 7);
        assertEquals(MoveGrade.BLUNDER, MoveGrader.classify(badCheck));
        // CHECKWAVE replaces GREAT
        MoveGrader.Facts greatCheck = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 100, 100, 0, 0, 0,
                false, 200, -100, 0, false, -1, false, false, 6);
        assertEquals(MoveGrade.CHECKWAVE, MoveGrader.classify(greatCheck));
        // SACRIFICE does not replace GREAT, but BRILLIANT stays BRILLIANT
        MoveGrader.Facts greatSac = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 100, 100, 0, 0, 0,
                false, 200, -100, 120, false, 0, false, false, 0);
        assertEquals(MoveGrade.GREAT, MoveGrader.classify(greatSac));
        MoveGrader.Facts brill = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 100, 100, 0, 0, 0,
                false, 20, 80, 320, false, 1, false, false, 0);
        assertEquals(MoveGrade.BRILLIANT, MoveGrader.classify(brill));
        // SACRIFICE beats CHECKWAVE (special), BOOK beats SACRIFICE
        MoveGrader.Facts sacCheck = new MoveGrader.Facts(true, 30, false, 20, 0, false, false, 100, 90, 10, 10, 0,
                false, 20, 80, 100, false, 0, false, false, 5);
        assertEquals(MoveGrade.SACRIFICE, MoveGrader.classify(sacCheck));
        MoveGrader.Facts bookSac = new MoveGrader.Facts(true, 30, false, 3, 0, false, false, 30, 20, 10, 10, 0,
                false, 20, 10, 100, true, 0, false, false, 0);
        assertEquals(MoveGrade.BOOK, MoveGrader.classify(bookSac));
        // ALIEN > ROOK_SACRIFICE > EXTREME_BRILLIANT > MATE
        MoveGrader.Facts all = new MoveGrader.Facts(true, 30, true, 4, 1, false, false, 2000, 2000, 0, 0, 0,
                false, 900, -500, 950, false, 4, true, false, 0);
        assertEquals(MoveGrade.ALIEN, MoveGrader.classify(all));
        MoveGrader.Facts late = new MoveGrader.Facts(true, 30, true, 30, 1, false, false, 2000, 2000, 0, 0, 0,
                false, 900, -500, 950, false, 4, true, false, 0);
        assertEquals(MoveGrade.ROOK_SACRIFICE, MoveGrader.classify(late));
        MoveGrader.Facts monster = new MoveGrader.Facts(false, 30, true, 30, 1, false, false, 2000, 2000, 0, 0, 0,
                false, 900, -500, 950, false, 4, true, false, 0);
        assertEquals(MoveGrade.EXTREME_BRILLIANT, MoveGrader.classify(monster));
        MoveGrader.Facts plainMate = new MoveGrader.Facts(false, 30, true, 30, 1, false, false, 2000, 2000, 0, 0, 0,
                false, 900, -500, 0, false, -1, false, false, 0);
        assertEquals(MoveGrade.MATE, MoveGrader.classify(plainMate));
        // v2 bands keep their v2 grades
        assertEquals(MoveGrade.WEAK, MoveGrader.classify(new MoveGrader.Facts(true, 30, false, 20, 0, false, false,
                0, -150, 150, 150, 150, false, 0, 0, 0)));
        assertEquals(MoveGrade.BLUNDER, MoveGrader.classify(new MoveGrader.Facts(true, 30, false, 20, 0, false, false,
                0, -350, 350, 350, 350, false, 0, 0, 0)));
        assertEquals(MoveGrade.BROKEN, MoveGrader.classify(new MoveGrader.Facts(true, 30, false, 20, 0, false, false,
                0, -700, 700, 700, 700, false, 0, 0, 0)));
        assertEquals(MoveGrade.WORST, MoveGrader.classify(new MoveGrader.Facts(true, 30, false, 20, 0, false, false,
                0, -700, 700, 700, 700, true, 0, 0, 0)));
    }

    @Test
    void ranks() {
        assertTrue(MoveGrade.ALIEN.rank() > MoveGrade.ROOK_SACRIFICE.rank());
        assertEquals(MoveGrade.ROOK_SACRIFICE.rank(), MoveGrade.EXTREME_BRILLIANT.rank());
        MoveGrade[] order = {MoveGrade.EXTREME_BRILLIANT, MoveGrade.TOTAL_ANNIHILATION, MoveGrade.NETHERITE,
                MoveGrade.BRILLIANT, MoveGrade.GREAT, MoveGrade.EXCELLENT, MoveGrade.INTERESTING, MoveGrade.GOOD,
                MoveGrade.AVERAGE, MoveGrade.WEAK, MoveGrade.MISSED_WIN, MoveGrade.BLUNDER, MoveGrade.BROKEN, MoveGrade.WORST};
        for (int i = 1; i < order.length; i++) {
            assertTrue(order[i - 1].rank() > order[i].rank(), order[i - 1] + " > " + order[i]);
        }
        assertTrue(MoveGrade.GOOD.isGood() && MoveGrade.INTERESTING.isGood() && !MoveGrade.AVERAGE.isGood());
        assertTrue(MoveGrade.BROKEN.isBad() && MoveGrade.WEAK.isBad() && !MoveGrade.AVERAGE.isBad());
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
        assertEquals(22, v.length);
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
        String[] v3 = {"BOOK", "EXCELLENT", "GOOD", "AVERAGE", "ANTI_SACRIFICE", "BROKEN", "SACRIFICE", "MATE",
                "ROOK_SACRIFICE", "EXTREME_BRILLIANT", "CHECKWAVE"};
        for (int i = 0; i < v3.length; i++) assertEquals(v3[i], v[11 + i].name());
        int secret = 0;
        for (MoveGrade g : v) if (g.isSecret()) secret |= g.bit();
        assertEquals(MoveGrade.SECRET_MASK, secret);
    }
}
