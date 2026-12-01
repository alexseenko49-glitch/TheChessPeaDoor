package com.thechesspeadoor.chess;

import java.util.Random;

/**
 * A playing-strength profile of the {@link Engine}.
 *
 * <p>{@link #FULL} is the night-2 monster (full time budget, unlimited depth). {@link #REMATCH} is the
 * night-6 monster, calibrated to about 2500 Elo, i.e. roughly 600-700 Elo below the full engine: a depth
 * limit, a small time budget and, now and then, the second best move when it is almost as good
 * (see {@code EngineCalibrationTest} for the self-play match used to tune it).
 *
 * @param timeMs              time budget per move (0 = use the caller's budget)
 * @param maxDepth            depth limit
 * @param secondBestPercent   chance to consider the second best move
 * @param secondBestMarginCp  the second best move is played only if it is at most this much worse
 */
public record EngineProfile(long timeMs, int maxDepth, int secondBestPercent, int secondBestMarginCp) {
    public static final EngineProfile FULL = new EngineProfile(0, Engine.MAX_DEPTH, 0, 0);
    public static final EngineProfile REMATCH = new EngineProfile(400, 6, 30, 60);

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
