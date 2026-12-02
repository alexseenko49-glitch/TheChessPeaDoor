package com.thechesspeadoor.chess;

import java.util.Random;

/**
 * A playing-strength profile of the {@link Engine}.
 *
 * <p>{@link #FULL} is the night-2 monster (full time budget, unlimited depth). {@link #REMATCH} is the
 * night-6 monster, calibrated to about 2500 Elo, i.e. roughly 700 Elo below the full engine: a depth limit
 * (12), a 1 s budget and, in 10% of the moves, the second best move when it is at most 25 cp worse.
 *
 * <p>Calibration (self-play, {@code EngineCalibrationTest}, reference = full engine at 300 ms/move, adjudicated
 * at |eval| &gt; 700 for 6 moves):
 * <ul>
 *   <li>full engine at 1000 ms: +11 of 14 vs the 300 ms reference (about +250 Elo for 3.3x the time, so the
 *       in-game 2500 ms night-2 engine is roughly +350 above the reference);</li>
 *   <li>(600 ms, depth 10, 10%/30 cp): 0.5/16 = 3% (-600 vs reference): too weak;</li>
 *   <li>(700 ms, depth 8, 15%/35 cp): 0/30 (&lt; -800): far too weak;</li>
 *   <li><b>(1000 ms, depth 12, 10%/25 cp): 2.5/20 = 12.5% (-340 vs reference), i.e. about 690 below the
 *       night-2 engine</b> - the chosen profile.</li>
 * </ul>
 *
 * @param timeMs              time budget per move (0 = use the caller's budget)
 * @param maxDepth            depth limit
 * @param secondBestPercent   chance to consider the second best move
 * @param secondBestMarginCp  the second best move is played only if it is at most this much worse
 */
public record EngineProfile(long timeMs, int maxDepth, int secondBestPercent, int secondBestMarginCp) {
    public static final EngineProfile FULL = new EngineProfile(0, Engine.MAX_DEPTH, 0, 0);
    public static final EngineProfile REMATCH = new EngineProfile(1000, 12, 10, 25);

    /** Picks a move for the side to move of {@code pos}. */
    public SearchResult choose(Engine engine, Position pos, long defaultTimeMs, Random random) {
        long t = timeMs > 0 ? timeMs : defaultTimeMs;
        SearchResult best = engine.search(pos, t, maxDepth);
        if (best.fromBook() || best.move() == Move.NONE || secondBestPercent <= 0) return best;
        if (best.isMateScore() || random.nextInt(100) >= secondBestPercent) return best;
        SearchResult second = engine.search(pos, Math.max(20, t / 2), maxDepth, new int[]{best.move()});
        if (second.move() == Move.NONE || second.isMateScore()) return best;
        return best.score() - second.score() <= secondBestMarginCp ? second : best;
    }
}
