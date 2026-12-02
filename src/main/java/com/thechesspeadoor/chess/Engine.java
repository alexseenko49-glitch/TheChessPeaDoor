package com.thechesspeadoor.chess;

import java.util.Random;

/**
 * Alpha-beta chess engine: iterative deepening, PVS, aspiration windows, transposition table,
 * quiescence search (captures + promotions with delta/SEE pruning), null-move pruning, reverse
 * futility pruning, razoring, futility + late-move pruning, late-move reductions, check extensions,
 * internal iterative reductions, MVV-LVA / SEE / killer / counter-move / history ordering,
 * mate-distance pruning, contempt, opening book and time management with a hard deadline.
 *
 * <p>An instance is <b>not</b> thread-safe and must be used by one thread at a time. {@link #stop()}
 * may be called from any thread. The caller's {@link Position} is never modified (searched on a copy).
 */
public final class Engine {
    public static final int INF = 32000;
    public static final int MATE = 31000;
    public static final int MATE_BOUND = 30000;
    public static final int MAX_PLY = 128;
    public static final int MAX_DEPTH = 64;

    private static final int[][] LMR = new int[64][64];

    static {
        for (int d = 1; d < 64; d++) {
            for (int m = 1; m < 64; m++) {
                LMR[d][m] = (int) (0.8 + Math.log(d) * Math.log(m) / 2.3);
            }
        }
    }

    private static final int SCORE_TT = 4_000_000;
    private static final int SCORE_GOOD_CAPTURE = 2_000_000;
    private static final int SCORE_PROMO = 1_900_000;
    private static final int SCORE_KILLER1 = 1_800_000;
    private static final int SCORE_KILLER2 = 1_790_000;
    private static final int SCORE_COUNTER = 1_780_000;
    private static final int SCORE_BAD_CAPTURE = -2_000_000;
    private static final int HISTORY_MAX = 16384;

    private final TranspositionTable tt;
    private final OpeningBook book = OpeningBook.get();
    private final Random random;
    private final int[][] killers = new int[MAX_PLY + 2][2];
    private final int[][] history = new int[12][64];
    private final int[][] counterMoves = new int[12][64];
    private final int[] moveStack = new int[(MAX_PLY + 2) * 256];
    private final int[] scoreStack = new int[(MAX_PLY + 2) * 256];
    private final int[] evalStack = new int[MAX_PLY + 2];
    private final int[] prevMove = new int[MAX_PLY + 2];
    private final int[] prevPiece = new int[MAX_PLY + 2];
    private final int[][] quietsTried = new int[MAX_PLY + 2][64];
    private final int[][] pvTable = new int[MAX_PLY + 2][MAX_PLY + 2];
    private final int[] pvLength = new int[MAX_PLY + 2];

    private Position pos;
    private int moveTop;
    private volatile boolean stopRequested;
    private boolean stopped;
    private long hardDeadline;
    private long nodes;
    private int engineSide;
    private int contempt = 15;
    private boolean useBook = true;
    private static final int[] NO_MOVES = new int[0];
    private int[] rootExclude = NO_MOVES;

    public Engine() {
        this(32, new Random());
    }

    public Engine(int hashMb, Random random) {
        this.tt = new TranspositionTable(hashMb);
        this.random = random;
    }

    /** Draw score bias in centipawns: positive = the engine avoids draws. */
    public void setContempt(int contempt) {
        this.contempt = contempt;
    }

    public void setUseBook(boolean useBook) {
        this.useBook = useBook;
    }

    /** Clears hash and history tables. */
    public void newGame() {
        tt.clear();
        for (int[] h : history) java.util.Arrays.fill(h, 0);
        for (int[] c : counterMoves) java.util.Arrays.fill(c, 0);
    }

    /** Requests the running search to stop as soon as possible (thread-safe). */
    public void stop() {
        stopRequested = true;
    }

    public SearchResult findBestMove(Position position, long timeMs) {
        return search(position, timeMs, MAX_DEPTH);
    }

    /** Searches until {@code timeMs} elapses (hard deadline), {@code maxDepth} is reached or {@link #stop()} is called. */
    public SearchResult search(Position position, long timeMs, int maxDepth) {
        return search(position, timeMs, maxDepth, null);
    }

    /**
     * Like {@link #search(Position, long, int)} but never considers the root moves in {@code excludeRoot}
     * (used for "second best move" queries by the move grader and the weaker rematch profile).
     * If every legal move is excluded the result has {@link Move#NONE} and score {@code -INF}.
     */
    public SearchResult search(Position position, long timeMs, int maxDepth, int[] excludeRoot) {
        long t0 = System.nanoTime();
        stopRequested = false;
        stopped = false;
        pos = position.copy();
        engineSide = pos.side;
        int[] legal = pos.legalMoves();
        if (legal.length == 0) {
            return new SearchResult(Move.NONE, pos.inCheck() ? -MATE : 0, 0, 0, 0, false, "");
        }
        rootExclude = excludeRoot == null ? NO_MOVES : excludeRoot;
        if (rootExclude.length > 0) {
            int[] kept = new int[legal.length];
            int n = 0;
            for (int m : legal) {
                if (!contains(rootExclude, m)) kept[n++] = m;
            }
            legal = java.util.Arrays.copyOf(kept, n);
            if (n == 0) {
                rootExclude = NO_MOVES;
                return new SearchResult(Move.NONE, -INF, 0, 0, 0, false, "");
            }
        }
        if (useBook && rootExclude.length == 0) {
            int bm = book.probe(pos, random);
            if (bm != Move.NONE && contains(legal, bm)) {
                return new SearchResult(bm, 0, 0, 0, (System.nanoTime() - t0) / 1_000_000L, true, Move.toUci(bm));
            }
        }
        if (legal.length == 1 && rootExclude.length == 0) {
            return new SearchResult(legal[0], Evaluator.evaluate(pos), 0, 0, 0, false, Move.toUci(legal[0]));
        }
        timeMs = Math.max(1L, timeMs);
        hardDeadline = t0 + timeMs * 1_000_000L;
        long softLimitNs = timeMs * 1_000_000L * 55 / 100;
        tt.newSearch();
        for (int[] h : history) {
            for (int i = 0; i < 64; i++) h[i] /= 2;
        }
        for (int[] k : killers) {
            k[0] = k[1] = Move.NONE;
        }
        nodes = 0;
        moveTop = 0;
        prevMove[0] = -1;

        int bestMove = legal[0];
        int bestScore = 0;
        int completedDepth = 0;
        String pv = Move.toUci(bestMove);
        int prevScore = 0;
        for (int depth = 1; depth <= maxDepth; depth++) {
            int window = 18;
            int alpha = -INF, beta = INF;
            if (depth >= 5) {
                alpha = Math.max(-INF, prevScore - window);
                beta = Math.min(INF, prevScore + window);
            }
            int score;
            while (true) {
                score = negamax(depth, alpha, beta, 0, true);
                if (stopped) break;
                if (score <= alpha) {
                    beta = (alpha + beta) / 2;
                    alpha = Math.max(-INF, score - window);
                } else if (score >= beta) {
                    beta = Math.min(INF, score + window);
                } else {
                    break;
                }
                window += window / 2 + 10;
                if (window > 900) {
                    alpha = -INF;
                    beta = INF;
                }
            }
            if (stopped) break;
            if (pvLength[0] > 0 && contains(legal, pvTable[0][0])) {
                bestMove = pvTable[0][0];
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < pvLength[0]; i++) {
                    if (i > 0) sb.append(' ');
                    sb.append(Move.toUci(pvTable[0][i]));
                }
                pv = sb.toString();
            }
            bestScore = score;
            completedDepth = depth;
            prevScore = score;
            long elapsed = System.nanoTime() - t0;
            if (elapsed >= softLimitNs) break;
            if (Math.abs(score) >= MATE_BOUND && depth >= (MATE - Math.abs(score)) + 4) break;
        }
        if (!contains(legal, bestMove)) bestMove = legal[0];
        rootExclude = NO_MOVES;
        return new SearchResult(bestMove, bestScore, completedDepth, nodes, (System.nanoTime() - t0) / 1_000_000L, false, pv);
    }

    private static boolean contains(int[] arr, int m) {
        for (int x : arr) {
            if (x == m) return true;
        }
        return false;
    }

    private void checkTime() {
        if (stopRequested || System.nanoTime() >= hardDeadline) stopped = true;
    }

    private int drawScore() {
        return pos.side == engineSide ? -contempt : contempt;
    }

    private static int scoreToTT(int s, int ply) {
        if (s >= MATE_BOUND) return s + ply;
        if (s <= -MATE_BOUND) return s - ply;
        return s;
    }

    private static int scoreFromTT(int s, int ply) {
        if (s >= MATE_BOUND) return s - ply;
        if (s <= -MATE_BOUND) return s + ply;
        return s;
    }

    // ------------------------------------------------------------------ main search

    private int negamax(int depth, int alpha, int beta, int ply, boolean pvNode) {
        if (ply > 0) {
            if ((nodes & 2047) == 0) checkTime();
            if (stopped) return 0;
            if (pos.halfmove >= 100 || pos.isRepetition() || pos.isInsufficientMaterial()) return drawScore();
            alpha = Math.max(alpha, -MATE + ply);
            beta = Math.min(beta, MATE - ply - 1);
            if (alpha >= beta) return alpha;
        }
        pvLength[ply] = ply;
        boolean inCheck = pos.inCheck();
        if (inCheck) depth++;
        if (depth <= 0) return quiesce(alpha, beta, ply);
        nodes++;
        if (ply >= MAX_PLY - 1) return Evaluator.evaluate(pos);

        long tte = tt.probe(pos.key);
        int ttMove = Move.NONE;
        if (tte != 0L) {
            ttMove = TranspositionTable.moveOf(tte);
            if (!pvNode && ply > 0 && TranspositionTable.depthOf(tte) >= depth) {
                int ttScore = scoreFromTT(TranspositionTable.scoreOf(tte), ply);
                int bound = TranspositionTable.boundOf(tte);
                if (bound == TranspositionTable.BOUND_EXACT
                        || (bound == TranspositionTable.BOUND_LOWER && ttScore >= beta)
                        || (bound == TranspositionTable.BOUND_UPPER && ttScore <= alpha)) {
                    return ttScore;
                }
            }
        }

        int staticEval = inCheck ? -INF : Evaluator.evaluate(pos);
        evalStack[ply] = staticEval;
        boolean improving = !inCheck && (ply < 2 || evalStack[ply - 2] == -INF || staticEval > evalStack[ply - 2]);

        if (!pvNode && !inCheck && ply > 0) {
            // reverse futility pruning
            if (depth <= 7 && Math.abs(beta) < MATE_BOUND && staticEval - (improving ? 65 : 85) * depth >= beta) {
                return staticEval;
            }
            // razoring (large margins: quiet tactics must survive)
            if (depth <= 3 && Math.abs(alpha) < MATE_BOUND && staticEval + 300 + 250 * depth * depth <= alpha) {
                int q = quiesce(alpha, alpha + 1, ply);
                if (q <= alpha) return q;
            }
            // null-move pruning
            if (depth >= 3 && staticEval >= beta && Math.abs(beta) < MATE_BOUND
                    && prevMove[ply] != Move.NONE && pos.hasNonPawnMaterial(pos.side)) {
                int r = 3 + depth / 4 + Math.min(3, (staticEval - beta) / 200);
                pos.makeNullMove();
                prevMove[ply + 1] = Move.NONE;
                int score = -negamax(depth - 1 - r, -beta, -beta + 1, ply + 1, false);
                pos.unmakeNullMove();
                if (stopped) return 0;
                if (score >= beta) {
                    return score >= MATE_BOUND ? beta : score;
                }
            }
        }
        // internal iterative reduction
        if (ttMove == Move.NONE && depth >= 4) depth--;

        final int start = moveTop;
        final int end = pos.generate(moveStack, start, false);
        moveTop = end;
        scoreMoves(start, end, ttMove, ply);

        int best = -INF;
        int bestMove = Move.NONE;
        int legal = 0;
        int quietCount = 0;
        int lmpLimit = (3 + depth * depth) / (improving ? 1 : 2);
        for (int i = start; i < end; i++) {
            pickBest(i, end);
            int m = moveStack[i];
            if (ply == 0 && rootExclude.length > 0 && contains(rootExclude, m)) continue;
            int moveScore = scoreStack[i];
            boolean quiet = Move.isQuiet(m);
            int from = Move.from(m), to = Move.to(m);
            int piece = pos.board[from];
            boolean prunable = false;
            if (ply > 0 && !inCheck && best > -MATE_BOUND) {
                if (quiet) {
                    // late-move / history / futility pruning; checking moves are exempt (tested after make)
                    if (!pvNode && depth <= 7 && legal >= lmpLimit) prunable = true;
                    if (depth <= 3 && history[piece][to] < -2000 * depth && moveScore < SCORE_COUNTER) prunable = true;
                    if (!pvNode && depth <= 6 && staticEval + 110 + 95 * depth <= alpha) prunable = true;
                } else if (depth <= 6 && moveScore < SCORE_GOOD_CAPTURE - 100_000 && !Move.isPromotion(m)) {
                    if (Evaluator.see(pos, m) < -90 * depth) continue;
                }
            }
            if (!pos.makeMove(m)) continue;
            legal++;
            boolean givesCheck = pos.inCheck();
            if (prunable && !givesCheck) {
                pos.unmakeMove(m);
                continue;
            }
            prevMove[ply + 1] = m;
            prevPiece[ply + 1] = piece;
            int newDepth = depth - 1;
            int score;
            if (legal == 1) {
                score = -negamax(newDepth, -beta, -alpha, ply + 1, pvNode);
            } else {
                int r = 0;
                if (depth >= 3 && legal > (pvNode ? 3 : 2) && !givesCheck && (quiet || moveScore < SCORE_GOOD_CAPTURE - 100_000)) {
                    r = LMR[Math.min(depth, 63)][Math.min(legal, 63)];
                    if (!pvNode) r++;
                    if (!improving) r++;
                    if (moveScore >= SCORE_COUNTER) r -= 2;
                    if (quiet) r -= history[piece][to] / 6000;
                    else r--;
                    r = Math.max(0, Math.min(r, newDepth - 1));
                }
                score = -negamax(newDepth - r, -alpha - 1, -alpha, ply + 1, false);
                if (score > alpha && r > 0) {
                    score = -negamax(newDepth, -alpha - 1, -alpha, ply + 1, false);
                }
                if (score > alpha && score < beta) {
                    score = -negamax(newDepth, -beta, -alpha, ply + 1, true);
                }
            }
            pos.unmakeMove(m);
            if (stopped) {
                moveTop = start;
                return 0;
            }
            if (score > best) {
                best = score;
                if (score > alpha) {
                    alpha = score;
                    bestMove = m;
                    pvTable[ply][ply] = m;
                    int len = pvLength[ply + 1];
                    for (int j = ply + 1; j < len; j++) pvTable[ply][j] = pvTable[ply + 1][j];
                    pvLength[ply] = Math.max(ply + 1, len);
                    if (score >= beta) {
                        if (quiet) updateQuietStats(m, piece, depth, ply, quietCount);
                        break;
                    }
                }
            }
            if (quiet && quietCount < 64) quietsTried[ply][quietCount++] = m;
        }
        moveTop = start;
        if (legal == 0) {
            return inCheck ? -MATE + ply : drawScore();
        }
        if (ply == 0 && rootExclude.length > 0) {
            // a partial root search must not pollute the table
            return legal == 0 ? -INF : best;
        }
        int bound = best >= beta ? TranspositionTable.BOUND_LOWER
                : (bestMove != Move.NONE ? TranspositionTable.BOUND_EXACT : TranspositionTable.BOUND_UPPER);
        tt.store(pos.key, bestMove, scoreToTT(best, ply), depth, bound);
        return best;
    }

    private void updateQuietStats(int m, int piece, int depth, int ply, int quietCount) {
        if (killers[ply][0] != m) {
            killers[ply][1] = killers[ply][0];
            killers[ply][0] = m;
        }
        int bonus = Math.min(1600, depth * depth * 16);
        addHistory(piece, Move.to(m), bonus);
        for (int i = 0; i < quietCount; i++) {
            int q = quietsTried[ply][i];
            int qp = pos.board[Move.from(q)];
            if (qp != Position.NO_PIECE) addHistory(qp, Move.to(q), -bonus);
        }
        int pm = prevMove[ply];
        if (ply > 0 && pm != Move.NONE && pm != -1) {
            counterMoves[prevPiece[ply]][Move.to(pm)] = m;
        }
    }

    private void addHistory(int piece, int to, int bonus) {
        int h = history[piece][to];
        history[piece][to] = h + bonus - h * Math.abs(bonus) / HISTORY_MAX;
    }

    private void scoreMoves(int start, int end, int ttMove, int ply) {
        int counter = Move.NONE;
        int pm = prevMove[ply];
        if (ply > 0 && pm != Move.NONE && pm != -1) counter = counterMoves[prevPiece[ply]][Move.to(pm)];
        for (int i = start; i < end; i++) {
            int m = moveStack[i];
            int s;
            if (m == ttMove) {
                s = SCORE_TT;
            } else if (Move.isCapture(m)) {
                int victim = Move.flag(m) == Move.EP_CAPTURE ? Position.PAWN : pos.board[Move.to(m)] % 6;
                int attacker = pos.board[Move.from(m)] % 6;
                int mvvLva = Evaluator.SEE_VALUE[victim] * 8 - attacker;
                if (Move.isPromotion(m)) mvvLva += 8000;
                boolean good = attacker == Position.PAWN || Evaluator.SEE_VALUE[victim] >= Evaluator.SEE_VALUE[attacker]
                        || Evaluator.see(pos, m) >= 0;
                s = (good ? SCORE_GOOD_CAPTURE : SCORE_BAD_CAPTURE) + mvvLva;
            } else if (Move.isPromotion(m)) {
                s = Move.promotionType(m) == Position.QUEEN ? SCORE_PROMO : SCORE_BAD_CAPTURE - 10_000;
            } else if (m == killers[ply][0]) {
                s = SCORE_KILLER1;
            } else if (m == killers[ply][1]) {
                s = SCORE_KILLER2;
            } else if (m == counter) {
                s = SCORE_COUNTER;
            } else {
                s = history[pos.board[Move.from(m)]][Move.to(m)];
            }
            scoreStack[i] = s;
        }
    }

    private void pickBest(int i, int end) {
        int bestIdx = i;
        int bestScore = scoreStack[i];
        for (int j = i + 1; j < end; j++) {
            if (scoreStack[j] > bestScore) {
                bestScore = scoreStack[j];
                bestIdx = j;
            }
        }
        if (bestIdx != i) {
            int tm = moveStack[i];
            moveStack[i] = moveStack[bestIdx];
            moveStack[bestIdx] = tm;
            int ts = scoreStack[i];
            scoreStack[i] = scoreStack[bestIdx];
            scoreStack[bestIdx] = ts;
        }
    }

    // ------------------------------------------------------------------ quiescence

    private int quiesce(int alpha, int beta, int ply) {
        if ((nodes & 2047) == 0) checkTime();
        if (stopped) return 0;
        nodes++;
        pvLength[ply] = ply;
        if (ply >= MAX_PLY - 1) return Evaluator.evaluate(pos);
        boolean inCheck = pos.inCheck();
        int best;
        int standPat = 0;
        if (inCheck) {
            best = -MATE + ply;
        } else {
            standPat = Evaluator.evaluate(pos);
            if (standPat >= beta) return standPat;
            if (standPat > alpha) alpha = standPat;
            best = standPat;
        }
        long tte = tt.probe(pos.key);
        if (tte != 0L) {
            int ttScore = scoreFromTT(TranspositionTable.scoreOf(tte), ply);
            int bound = TranspositionTable.boundOf(tte);
            if ((bound == TranspositionTable.BOUND_EXACT)
                    || (bound == TranspositionTable.BOUND_LOWER && ttScore >= beta)
                    || (bound == TranspositionTable.BOUND_UPPER && ttScore <= alpha)) {
                return ttScore;
            }
        }
        final int start = moveTop;
        final int end = pos.generate(moveStack, start, !inCheck);
        moveTop = end;
        for (int i = start; i < end; i++) {
            int m = moveStack[i];
            int s;
            if (Move.isCapture(m)) {
                int victim = Move.flag(m) == Move.EP_CAPTURE ? Position.PAWN : pos.board[Move.to(m)] % 6;
                s = Evaluator.SEE_VALUE[victim] * 8 - pos.board[Move.from(m)] % 6 + 100_000;
            } else if (Move.isPromotion(m)) {
                s = 90_000;
            } else {
                s = history[pos.board[Move.from(m)]][Move.to(m)];
            }
            scoreStack[i] = s;
        }
        int legal = 0;
        for (int i = start; i < end; i++) {
            pickBest(i, end);
            int m = moveStack[i];
            if (!inCheck) {
                if (!Move.isPromotion(m)) {
                    int victim = Move.flag(m) == Move.EP_CAPTURE ? Position.PAWN : pos.board[Move.to(m)] % 6;
                    if (standPat + Evaluator.SEE_VALUE[victim] + 200 <= alpha) continue; // delta pruning
                }
                if (Evaluator.see(pos, m) < 0) continue;
            }
            if (!pos.makeMove(m)) continue;
            legal++;
            int score = -quiesce(-beta, -alpha, ply + 1);
            pos.unmakeMove(m);
            if (stopped) {
                moveTop = start;
                return 0;
            }
            if (score > best) {
                best = score;
                if (score > alpha) {
                    alpha = score;
                    if (score >= beta) break;
                }
            }
        }
        moveTop = start;
        if (inCheck && legal == 0) return -MATE + ply;
        return best;
    }
}
