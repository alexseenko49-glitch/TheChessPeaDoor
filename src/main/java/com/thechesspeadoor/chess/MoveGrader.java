package com.thechesspeadoor.chess;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Grades a played move by real engine analysis (ARCHITECTURE.md section 11). Pure Java, no Minecraft.
 *
 * <p>For a move {@code m} played in position {@code P} by the "mover":
 * <ol>
 *   <li>full search of {@code P}: best move + evaluation {@code Eb} (mover's point of view);</li>
 *   <li>full search of {@code P+m}: evaluation {@code Ea} (negated), forced-mate distance for the mover;</li>
 *   <li>shallow (depth 2) evaluation of <em>every</em> legal move of {@code P}: worst-move detection and the
 *       shallow loss of {@code m} (for {@link MoveGrade#UNCERTAIN});</li>
 *   <li>a full search of {@code P} excluding {@code m} (only when {@code m} is the best move): the gap to the
 *       second best move ({@link MoveGrade#GREAT});</li>
 *   <li>material balance + static exchange evaluation of every capture the opponent can make after {@code m}:
 *       the material the move offers ({@link #MINOR_SAC} / {@link #ROOK_SAC} thresholds), the piece it hangs;</li>
 *   <li>a scan of the opponent's replies for a mate in one.</li>
 * </ol>
 *
 * <p>Thresholds (centipawns, mover's view; see {@link #classify}): loss = best eval - played eval, where evaluations
 * are capped at +/-1500 (mates rank above, shorter first) and, if the position stays decided (|eval| &ge; 300 on the
 * same side), the loss is measured in win probability (logistic, scale 250) times 1000 so that "winning slower" is
 * not a blunder.
 *
 * <p>Not thread-safe: one instance per thread. {@link #stop()} may be called from any thread.
 */
public final class MoveGrader {
    /** Material offered for a sacrifice of a minor piece (bishop for a pawn = 230). */
    public static final int MINOR_SAC = 200;
    /** Material offered for a rook / queen sacrifice. */
    public static final int ROOK_SAC = 400;
    public static final int EVAL_CAP = 1500;
    /** v3: material offered for a plain {@link MoveGrade#SACRIFICE} (a pawn). */
    public static final int PLAIN_SAC = 100;
    /** v3: material offered for an {@link MoveGrade#EXTREME_BRILLIANT} (queen level). */
    public static final int QUEEN_SAC = 800;
    /** v3: a capture of a "poisoned" piece is this much worse than the best move ({@link MoveGrade#ANTI_SACRIFICE}). */
    public static final int POISON_LOSS = 150;
    /** v3: consecutive checks needed for {@link MoveGrade#CHECKWAVE}. */
    public static final int CHECKWAVE_STREAK = 5;

    /**
     * @param fullDepth    depth of the full searches
     * @param fullTimeMs   time cap of one full search
     * @param shallowDepth depth of the "shallow" look (2 = the move + one reply + quiescence)
     */
    public record Settings(int fullDepth, long fullTimeMs, int shallowDepth) {
        /** In-game grading (background thread). */
        public static final Settings DEFAULT = new Settings(12, 900, 2);
        /** Unit tests: deterministic depth, generous time. */
        public static final Settings TEST = new Settings(9, 20_000, 2);
    }

    /**
     * Result of one analysis.
     *
     * @param grade           the grade
     * @param bestMove        engine's best move in the position before
     * @param evalBefore      best evaluation before the move (mover's view, engine units, may be a mate score)
     * @param evalAfter       evaluation after the move (mover's view)
     * @param loss            effective centipawn loss (win-probability based in decided positions)
     * @param shallowLoss     loss according to the shallow look
     * @param mateIn          the mover has a forced mate in this many moves (counting the move played), 0 = none
     * @param sacrifice       material offered by the move (centipawns)
     * @param threatenedPiece piece type ({@link Position#PAWN}..{@link Position#KING}) the opponent can now win,
     *                        or -1 (used for the "I can take your ..." line)
     * @param sacrificedPiece v3: type of the piece the move offers ({@link Position#PAWN}..{@link Position#QUEEN}), or -1
     * @param givesCheck      v3: the move gives check
     * @param checkStreak     v3: consecutive own moves giving check, including this one (0 if it is no check)
     * @param secretBits      v3: secret-ending grade bits this move earns (see {@link #secretBits(Facts)})
     */
    public record Analysis(MoveGrade grade, int move, int bestMove, int evalBefore, int evalAfter, int loss,
                           int shallowLoss, int mateIn, int sacrifice, int threatenedPiece,
                           int sacrificedPiece, boolean givesCheck, int checkStreak, int secretBits) {
        public boolean moverHasMate() {
            return mateIn > 0;
        }

        /**
         * Extra value sent with the grade: the sacrificed piece type for {@link MoveGrade#SACRIFICE}, the check streak
         * for {@link MoveGrade#CHECKWAVE}, otherwise 0.
         */
        public int variant() {
            return switch (grade) {
                case SACRIFICE -> Math.max(0, Math.min(Position.QUEEN, sacrificedPiece));
                case CHECKWAVE -> checkStreak;
                default -> 0;
            };
        }
    }

    /**
     * v3 game context of the move.
     *
     * @param player            the mover is the human player (ALIEN / UNCERTAIN / ROOK_SACRIFICE are player-only)
     * @param mateExistedBefore after the mover's own previous move the mover already had a forced mate
     * @param previousChecks    how many of the mover's own previous moves in a row gave check
     */
    public record Context(boolean player, boolean mateExistedBefore, int previousChecks) {}

    private final Settings settings;
    private final Engine full;
    private final Engine shallow;
    private final Map<Long, SearchResult> cache = new HashMap<>();

    public MoveGrader() {
        this(Settings.DEFAULT);
    }

    public MoveGrader(Settings settings) {
        this.settings = settings;
        this.full = new Engine(16, new Random(7));
        this.full.setUseBook(false);
        this.full.setContempt(0);
        this.shallow = new Engine(4, new Random(7));
        this.shallow.setUseBook(false);
        this.shallow.setContempt(0);
    }

    /** Clears caches and tables (new game). */
    public void newGame() {
        cache.clear();
        full.newGame();
        shallow.newGame();
    }

    public void stop() {
        full.stop();
        shallow.stop();
    }

    /**
     * Analyses {@code move} in {@code before}.
     *
     * @param player             the mover is the human player ({@link MoveGrade#UNCERTAIN} is player-only)
     * @param mateExistedBefore  after the mover's own previous move the mover already had a forced mate (so a
     *                           mating continuation does not "find" a new mate)
     */
    public Analysis analyze(Position before, int move, boolean player, boolean mateExistedBefore) {
        return analyze(before, move, new Context(player, mateExistedBefore, 0));
    }

    /** v3 analysis with the full game context (book, check streak). */
    public Analysis analyze(Position before, int move, Context ctx) {
        boolean player = ctx.player();
        boolean mateExistedBefore = ctx.mateExistedBefore();
        int[] legal = before.legalMoves();
        if (!contains(legal, move)) throw new IllegalArgumentException("Illegal move " + Move.toUci(move) + " in " + before.toFen());
        int mover = before.side;
        Position after = before.copy();
        after.makeMove(move);
        GameStatus st = after.status();
        boolean deliversMate = st == GameStatus.CHECKMATE;
        boolean givesCheck = after.inCheck();
        int checkStreak = givesCheck ? Math.max(0, ctx.previousChecks()) + 1 : 0;
        boolean inBook = before.fullmove <= 4 && OpeningBook.get().isBookMove(before, move);
        int movedType = Position.typeOf(before.board[Move.from(move)]);

        // 1. the position before
        SearchResult rb = searchFull(before);
        int best = rb.move();
        int evalBefore = rb.score();

        // 2. the position after
        int evalAfter;
        int mateIn = 0;
        String afterPv = "";
        if (deliversMate) {
            evalAfter = Engine.MATE - 1;
            mateIn = 1;
        } else if (st.isDraw()) {
            evalAfter = 0;
        } else {
            SearchResult ra = searchFull(after);
            evalAfter = -ra.score();
            afterPv = ra.pv();
            if (ra.score() <= -Engine.MATE_BOUND) {
                int plies = Engine.MATE + ra.score();
                mateIn = 1 + plies / 2;
            }
        }
        if (legal.length == 1) {
            evalBefore = evalAfter;
            best = move;
        }
        int nb = norm(evalBefore), na = norm(evalAfter);
        if (na > nb) {
            // search noise: the played move is at least as good as what we thought was best
            nb = na;
            evalBefore = evalAfter;
        }
        int rawLoss = move == best ? 0 : Math.max(0, nb - na);
        int loss = move == best ? 0 : effectiveLoss(nb, na);

        // 3. shallow look at every legal move
        int shallowPlayed = 0, shallowBest = -Engine.INF, shallowWorst = Engine.INF;
        for (int m : legal) {
            int s = norm(shallowScore(before, m));
            if (m == move) shallowPlayed = s;
            shallowBest = Math.max(shallowBest, s);
            shallowWorst = Math.min(shallowWorst, s);
        }
        int shallowLoss = Math.max(0, shallowBest - shallowPlayed);
        boolean worstMove = legal.length >= 3 && shallowPlayed <= shallowWorst + 5;

        // 4. second best (only for the best move)
        int gap = 0;
        int second = -Engine.INF;
        if (rawLoss <= 10 && legal.length >= 2) {
            SearchResult rs = full.search(before, settings.fullTimeMs(), settings.fullDepth(), new int[]{move});
            second = norm(rs.score());
            gap = Math.max(nb, na) - second;
        }

        // 5. material / sacrifice
        int opp = 1 - mover;
        int matDelta = (material(after, mover) - material(after, opp)) - (material(before, mover) - material(before, opp));
        int oppGain = 0;
        int victimSq = -1;
        boolean allowsMateIn1 = false;
        for (int r : after.legalMoves()) {
            if (Move.isCapture(r)) {
                int g = Evaluator.see(after, r);
                if (g > oppGain) {
                    oppGain = g;
                    victimSq = Move.flag(r) == Move.EP_CAPTURE ? (mover == Position.WHITE ? Move.to(r) - 8 : Move.to(r) + 8) : Move.to(r);
                }
            }
            Position c = after.copy();
            c.makeMove(r);
            if (c.inCheck() && !c.hasLegalMove()) allowsMateIn1 = true;
        }
        int sacrifice = Math.max(0, oppGain - Math.max(0, matDelta));
        int threatened = -1;
        if (oppGain >= 100 && victimSq >= 0 && after.board[victimSq] != Position.NO_PIECE) {
            threatened = Position.typeOf(after.board[victimSq]);
        }
        int sacrificedPiece = sacrifice >= PLAIN_SAC && threatened >= Position.PAWN && threatened <= Position.QUEEN ? threatened : -1;
        // v3: a rook given away: offered by SEE, or the forced reply in the main line takes the rook that just moved
        // (a defended rook check the opponent must take), or a mating rook on a square a pinned enemy piece attacks
        boolean rookSacrifice = (sacrificedPiece == Position.ROOK && sacrifice >= MINOR_SAC)
                || (movedType == Position.ROOK && mateIn > 1 && replyCaptures(after, afterPv, Move.to(move)))
                || (deliversMate && movedType == Position.ROOK && attackedByNonKing(after, Move.to(move), opp));
        // v3: a poisoned piece of the opponent declined (only worth the extra searches for good moves)
        boolean antiSacrifice = false;
        if (loss <= 25 && !deliversMate && legal.length >= 2) {
            antiSacrifice = declinedPoison(before, move, legal, Math.max(nb, na));
        }
        if (allowsMateIn1 || evalAfter <= -Engine.MATE_BOUND) {
            threatened = Position.KING;
        } else if (threatened < 0) {
            threatened = firstCaptureVictim(after, afterPv);
        }

        Facts facts = new Facts(player, legal.length, deliversMate, before.fullmove, mateIn, mateExistedBefore,
                allowsMateIn1, nb, na, loss, rawLoss, shallowLoss, worstMove, gap, second, sacrifice,
                inBook, sacrificedPiece, rookSacrifice, antiSacrifice, checkStreak);
        MoveGrade grade = classify(facts);
        return new Analysis(grade, move, best, evalBefore, evalAfter, loss, shallowLoss, mateIn, sacrifice, threatened,
                sacrificedPiece, givesCheck, checkStreak, secretBits(facts));
    }

    /**
     * {@link MoveGrade#ANTI_SACRIFICE}: in {@code before} an opponent piece can be captured with an apparent material
     * gain (SEE at least a pawn), the engine says every capture of it is at least {@link #POISON_LOSS} worse than the
     * best move, and the played move does not capture it.
     */
    private boolean declinedPoison(Position before, int played, int[] legal, int bestNorm) {
        int opp = 1 - before.side;
        // candidate squares: opponent pieces that look free, most valuable first (at most two searches)
        int[] squares = new int[2];
        int[] values = new int[2];
        int n = 0;
        for (int m : legal) {
            if (!Move.isCapture(m) || Move.flag(m) == Move.EP_CAPTURE) continue;
            int sq = Move.to(m);
            int victim = before.board[sq];
            if (victim == Position.NO_PIECE || Position.colorOf(victim) != opp || Position.typeOf(victim) == Position.KING) continue;
            if (Evaluator.see(before, m) < PLAIN_SAC) continue;
            int v = Evaluator.SEE_VALUE[Position.typeOf(victim)];
            boolean dup = false;
            for (int i = 0; i < n; i++) if (squares[i] == sq) dup = true;
            if (dup) continue;
            if (n < 2) {
                squares[n] = sq;
                values[n++] = v;
            } else if (v > Math.min(values[0], values[1])) {
                int i = values[0] < values[1] ? 0 : 1;
                squares[i] = sq;
                values[i] = v;
            }
        }
        boolean found = false;
        for (int i = 0; i < n; i++) {
            int sq = squares[i];
            if (Move.isCapture(played) && Move.to(played) == sq) return false; // it took the bait
            // search only the captures of that square
            int[] exclude = new int[legal.length];
            int k = 0;
            for (int m : legal) {
                if (!(Move.isCapture(m) && Move.to(m) == sq)) exclude[k++] = m;
            }
            SearchResult r = full.search(before, settings.fullTimeMs(), Math.max(1, settings.fullDepth() - 2),
                    java.util.Arrays.copyOf(exclude, k));
            if (r.move() == Move.NONE) continue;
            if (bestNorm - norm(r.score()) >= POISON_LOSS) found = true;
        }
        return found;
    }

    /** Does the first move of {@code pv} (the opponent's reply in {@code after}) capture on {@code sq}? */
    private static boolean replyCaptures(Position after, String pv, int sq) {
        if (pv == null || pv.isBlank()) return false;
        int m = after.parseUci(pv.trim().split("\\s+")[0]);
        return m != Move.NONE && Move.isCapture(m) && Move.to(m) == sq;
    }

    /** Is {@code sq} attacked by a piece of {@code by} other than its king (pins ignored)? */
    private static boolean attackedByNonKing(Position p, int sq, int by) {
        long attackers = p.attackersTo(sq, p.all) & p.occ[by] & ~p.pieces[by * 6 + Position.KING];
        return attackers != 0;
    }

    /** Everything {@link #classify} needs (exposed for tests and tuning). */
    public record Facts(boolean player, int legalMoves, boolean deliversMate, int fullmove, int mateIn,
                        boolean mateExistedBefore, boolean allowsMateIn1, int evalBest, int evalAfter, int loss,
                        int rawLoss, int shallowLoss, boolean worstMove, int gapToSecond, int secondBest, int sacrifice,
                        boolean inBook, int sacrificedPiece, boolean rookSacrifice, boolean antiSacrifice, int checkStreak) {
        /** v2 facts (not in book, no v3 special conditions). */
        public Facts(boolean player, int legalMoves, boolean deliversMate, int fullmove, int mateIn,
                     boolean mateExistedBefore, boolean allowsMateIn1, int evalBest, int evalAfter, int loss,
                     int rawLoss, int shallowLoss, boolean worstMove, int gapToSecond, int secondBest, int sacrifice) {
            this(player, legalMoves, deliversMate, fullmove, mateIn, mateExistedBefore, allowsMateIn1, evalBest, evalAfter,
                    loss, rawLoss, shallowLoss, worstMove, gapToSecond, secondBest, sacrifice, false, -1, false, false, 0);
        }
    }

    /**
     * The grading rules (ARCHITECTURE.md section 20). Precedence for one move:
     * <ol>
     *   <li>ALIEN (player mates before move 5) &gt; ROOK_SACRIFICE (player) &gt; EXTREME_BRILLIANT &gt; MATE
     *       &gt; ALIEN (player, v2 rule: a new forced mate in 2..4);</li>
     *   <li>TOTAL_ANNIHILATION (new forced mate of 5+) &gt; WORST (allows mate in one);</li>
     *   <li>NETHERITE &gt; BRILLIANT &gt; UNCERTAIN (player) &gt; MISSED_WIN;</li>
     *   <li>bad bands: WORST (900+ or worst move with 300+) &gt; BROKEN (600+) &gt; BLUNDER (300+) &gt; WEAK (90+);</li>
     *   <li>BOOK (first four moves of the side, in book) replaces every remaining quality grade;</li>
     *   <li>SACRIFICE / ANTI_SACRIFICE replace EXCELLENT / INTERESTING / GOOD;</li>
     *   <li>CHECKWAVE (5th+ consecutive check) replaces GREAT / EXCELLENT / INTERESTING / GOOD / AVERAGE;</li>
     *   <li>quality: GREAT, EXCELLENT (&le; 10), INTERESTING (&le; 25), GOOD (&le; 50), AVERAGE (&lt; 90).</li>
     * </ol>
     */
    public static MoveGrade classify(Facts f) {
        // player only: mates the monster before move 5
        if (f.player() && f.deliversMate() && f.fullmove() <= 4) return MoveGrade.ALIEN;
        // player only: gives a rook and has a forced mate (or mates with the rook en prise)
        if (f.player() && f.rookSacrifice() && f.mateIn() > 0 && f.rawLoss() <= 30) return MoveGrade.ROOK_SACRIFICE;
        // queen-level sacrifice that is the only move keeping a winning line
        if (f.sacrifice() >= QUEEN_SAC && f.rawLoss() <= 10 && f.legalMoves() >= 2
                && (f.evalAfter() >= 500 || f.mateIn() > 0) && f.gapToSecond() >= 300) {
            return MoveGrade.EXTREME_BRILLIANT;
        }
        if (f.deliversMate()) return MoveGrade.MATE;
        // v2 ALIEN kept for the player: a short forced mate (in at most 4) that did not exist before
        if (f.player() && f.mateIn() > 0 && f.mateIn() <= 4 && !f.mateExistedBefore()) return MoveGrade.ALIEN;
        // a long forced mate found by this move
        if (f.mateIn() >= 5 && !f.mateExistedBefore()) return MoveGrade.TOTAL_ANNIHILATION;
        if (f.allowsMateIn1()) return MoveGrade.WORST;
        // sound sacrifices
        if (f.rawLoss() <= 10 && f.sacrifice() >= ROOK_SAC && f.evalAfter() >= 300) return MoveGrade.NETHERITE;
        if (f.rawLoss() <= 20 && f.sacrifice() >= MINOR_SAC && f.evalAfter() >= 50) return MoveGrade.BRILLIANT;
        // looks like a blunder, is (nearly) the best move
        if (f.player() && f.shallowLoss() >= 300 && f.rawLoss() <= 30) return MoveGrade.UNCERTAIN;
        // a win thrown away
        if (f.evalBest() >= 300 && f.evalAfter() < 150 && f.evalAfter() > -150 && f.loss() >= 150) return MoveGrade.MISSED_WIN;
        if (f.loss() >= 900 || (f.worstMove() && f.loss() >= 300)) return MoveGrade.WORST;
        if (f.loss() >= 600) return MoveGrade.BROKEN;
        if (f.loss() >= 300 || (f.sacrifice() >= MINOR_SAC && f.loss() >= 150)) return MoveGrade.BLUNDER;
        if (f.inBook() && f.fullmove() <= 4) return MoveGrade.BOOK;
        MoveGrade quality = quality(f);
        if (quality == MoveGrade.WEAK) return quality;
        boolean replaceable = quality == MoveGrade.EXCELLENT || quality == MoveGrade.INTERESTING || quality == MoveGrade.GOOD;
        if (replaceable && f.sacrifice() >= PLAIN_SAC && f.loss() <= 50) return MoveGrade.SACRIFICE;
        if (replaceable && f.antiSacrifice() && f.loss() <= 25) return MoveGrade.ANTI_SACRIFICE;
        if (f.checkStreak() >= CHECKWAVE_STREAK) return MoveGrade.CHECKWAVE;
        return quality;
    }

    /**
     * Secret-ending grades ({@link MoveGrade#SECRET_MASK}) the move qualifies for by their own rules, even when a v3
     * special (ROOK_SACRIFICE, EXTREME_BRILLIANT, MATE...) is what gets shown - so the showpieces never cost the
     * player the secret ending.
     */
    public static int secretBits(Facts f) {
        int bits = classify(f).bit() & MoveGrade.SECRET_MASK;
        if (!f.player()) return bits;
        if ((f.deliversMate() && f.fullmove() <= 4) || (f.mateIn() > 1 && f.mateIn() <= 4 && !f.mateExistedBefore())) {
            bits |= MoveGrade.ALIEN.bit();
        }
        if (f.mateIn() >= 5 && !f.mateExistedBefore()) bits |= MoveGrade.TOTAL_ANNIHILATION.bit();
        if (!f.allowsMateIn1() && f.rawLoss() <= 10 && f.sacrifice() >= ROOK_SAC && f.evalAfter() >= 300) {
            bits |= MoveGrade.NETHERITE.bit();
        } else if (!f.allowsMateIn1() && f.rawLoss() <= 20 && f.sacrifice() >= MINOR_SAC && f.evalAfter() >= 50) {
            bits |= MoveGrade.BRILLIANT.bit();
        }
        return bits;
    }

    /** The plain quality band of a move that is not bad (loss below 300). */
    static MoveGrade quality(Facts f) {
        if (f.loss() >= 90) return MoveGrade.WEAK;
        if (f.loss() >= 50) return MoveGrade.AVERAGE;
        if (f.rawLoss() <= 10 && f.legalMoves() >= 2
                && (f.gapToSecond() >= 100 || (f.evalAfter() >= -100 && f.secondBest() <= -250))) {
            return MoveGrade.GREAT;
        }
        if (f.loss() <= 10) return MoveGrade.EXCELLENT;
        if (f.loss() <= 25) return MoveGrade.INTERESTING;
        return MoveGrade.GOOD;
    }

    // ------------------------------------------------------------------ helpers

    private SearchResult searchFull(Position p) {
        SearchResult r = cache.get(p.key);
        if (r != null) return r;
        r = full.search(p, settings.fullTimeMs(), settings.fullDepth());
        if (p.legalMoves().length == 1) {
            // the engine does not search single-reply positions: look one move deeper
            Position c = p.copy();
            c.makeMove(r.move());
            GameStatus st = c.status();
            int score;
            if (st == GameStatus.CHECKMATE) {
                score = Engine.MATE - 1;
            } else if (st.isDraw()) {
                score = 0;
            } else {
                SearchResult rc = full.search(c, settings.fullTimeMs(), settings.fullDepth());
                score = -rc.score();
                if (score >= Engine.MATE_BOUND) score--;
                else if (score <= -Engine.MATE_BOUND) score++;
            }
            r = new SearchResult(r.move(), score, r.depth(), r.nodes(), r.timeMs(), false, r.pv());
        }
        if (cache.size() > 4096) cache.clear();
        cache.put(p.key, r);
        return r;
    }

    private int shallowScore(Position before, int m) {
        Position c = before.copy();
        c.makeMove(m);
        GameStatus st = c.status();
        if (st == GameStatus.CHECKMATE) return Engine.MATE - 1;
        if (st.isDraw()) return 0;
        int depth = Math.max(1, settings.shallowDepth() - 1);
        return -shallow.search(c, 2000, depth).score();
    }

    /** Engine score to a capped centipawn scale where mates rank above everything (shorter first). */
    public static int norm(int score) {
        if (score >= Engine.MATE_BOUND) return EVAL_CAP + 500 - Math.min(400, Engine.MATE - score);
        if (score <= -Engine.MATE_BOUND) return -(EVAL_CAP + 500 - Math.min(400, Engine.MATE + score));
        return Math.max(-EVAL_CAP, Math.min(EVAL_CAP, score));
    }

    private static double winProbability(int cp) {
        return 1.0 / (1.0 + Math.exp(-cp / 250.0));
    }

    static int effectiveLoss(int best, int played) {
        int raw = Math.max(0, best - played);
        boolean decided = (best >= 300 && played >= 300) || (best <= -300 && played <= -300);
        if (!decided) return raw;
        int wp = (int) Math.round((winProbability(best) - winProbability(played)) * 1000.0);
        return Math.max(0, Math.min(raw, wp));
    }

    private static int material(Position p, int color) {
        int b = color * 6;
        int sum = 0;
        for (int t = Position.PAWN; t <= Position.QUEEN; t++) {
            sum += Long.bitCount(p.pieces[b + t]) * Evaluator.SEE_VALUE[t];
        }
        return sum;
    }

    /** Victim type of the first capture the opponent makes in the principal variation, or -1. */
    private static int firstCaptureVictim(Position after, String pv) {
        if (pv == null || pv.isBlank()) return -1;
        Position c = after.copy();
        String[] moves = pv.trim().split("\\s+");
        for (int i = 0; i < moves.length && i < 8; i++) {
            int m = c.parseUci(moves[i]);
            if (m == Move.NONE) return -1;
            if (i % 2 == 0 && Move.isCapture(m)) {
                if (Move.flag(m) == Move.EP_CAPTURE) return Position.PAWN;
                int victim = c.board[Move.to(m)];
                return victim == Position.NO_PIECE ? -1 : Position.typeOf(victim);
            }
            c.makeMove(m);
        }
        return -1;
    }

    private static boolean contains(int[] arr, int m) {
        for (int x : arr) {
            if (x == m) return true;
        }
        return false;
    }
}
