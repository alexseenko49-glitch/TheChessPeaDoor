package com.thechesspeadoor.chess;

import org.junit.jupiter.api.Test;

import java.util.Random;

/**
 * Self-play match used to calibrate {@link EngineProfile#REMATCH} against the full engine.
 * Opt-in (slow): {@code CALIBRATE=<games> ./gradlew test --tests '*EngineCalibrationTest*' -i}.
 *
 * <p>Elo difference from the score fraction S of the weaker side: {@code D = -400 * log10(1/S - 1)}.
 * With the full engine at 300 ms/move (it uses 2500 ms in game) the rematch profile scored 2.5/20 = 12.5%
 * (-340 Elo); the full engine itself gains ~+350 from 300 ms to 2500 ms, so the rematch monster plays about
 * 690 Elo below the night-2 monster (see {@link EngineProfile}).
 */
class EngineCalibrationTest {
    @Test
    void match() {
        String env = System.getenv("CALIBRATE");
        if (env == null) return;
        int games = Integer.parseInt(env);
        long fullMs = 300;
        Random rnd = new Random(2026);
        double weakScore = 0;
        int wins = 0, draws = 0, losses = 0;
        for (int g = 0; g < games; g++) {
            Engine full = new Engine(16, new Random(rnd.nextLong()));
            Engine weak = new Engine(16, new Random(rnd.nextLong()));
            boolean weakWhite = g % 2 == 0;
            ChessGame game = new ChessGame();
            int decisive = 0;
            int lastSign = 0;
            double result = -1;
            for (int ply = 0; ply < 220; ply++) {
                GameStatus st = game.status();
                if (st.isOver()) {
                    if (st == GameStatus.CHECKMATE) {
                        boolean whiteMated = game.sideToMove() == Position.WHITE;
                        result = (whiteMated != weakWhite) ? 1.0 : 0.0;
                    } else {
                        result = 0.5;
                    }
                    break;
                }
                boolean weakToMove = (game.sideToMove() == Position.WHITE) == weakWhite;
                SearchResult r = weakToMove
                        ? EngineProfile.REMATCH.choose(weak, game.position(), fullMs, rnd)
                        : full.findBestMove(game.position(), fullMs);
                // adjudication: the full engine sees a decisive score for 6 of its moves in a row
                if (!weakToMove && !r.fromBook()) {
                    int sign = r.score() > 700 ? 1 : r.score() < -700 ? -1 : 0;
                    if (sign != 0 && sign == lastSign) decisive++;
                    else decisive = sign != 0 ? 1 : 0;
                    lastSign = sign;
                    if (decisive >= 6) {
                        result = sign > 0 ? 0.0 : 1.0;
                        break;
                    }
                }
                game.play(r.move());
            }
            if (result < 0) result = 0.5;
            weakScore += result;
            if (result == 1.0) wins++;
            else if (result == 0.5) draws++;
            else losses++;
            System.out.println("CAL game " + (g + 1) + " weakWhite=" + weakWhite + " result(weak)=" + result
                    + " plies=" + game.uciMoves().size());
        }
        double s = weakScore / games;
        double clamped = Math.min(0.99, Math.max(0.01, s));
        double elo = -400.0 * Math.log10(1.0 / clamped - 1.0);
        System.out.printf("CAL weak +%d =%d -%d score %.3f -> Elo diff %.0f%n", wins, draws, losses, s, elo);
    }
}
