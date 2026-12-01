package com.thechesspeadoor.chess;

import org.junit.jupiter.api.Test;

class GradeProbeTest {
    @Test
    void probe() {
        if (System.getenv("PROBE") == null) return;
        String[][] cases = {
                {"8/8/8/4k3/8/8/8/3QK3 w - - 0 1", "d1d3"},
                {"8/8/3k4/8/8/2Q5/8/4K3 w - - 0 1", "c3c4"},
                {"7k/8/8/8/8/2K5/8/3Q4 w - - 0 1", "d1d7"},
                {"6k1/8/5K2/8/8/8/8/1Q6 w - - 0 1", "b1b7"},
                {"8/8/8/8/3k4/8/8/R3K3 w - - 0 1", "a1a4"},
                {"8/8/8/2k5/8/8/1Q6/K7 w - - 0 1", "b2b3"},
        };
        MoveGrader g = new MoveGrader(new MoveGrader.Settings(14, 30000, 2));
        for (String[] c : cases) {
            Position p = new Position(c[0]);
            int m = p.parseUci(c[1]);
            long t0 = System.currentTimeMillis();
            MoveGrader.Analysis a = g.analyze(p, m, true, false);
            System.out.println("PROBE " + c[1] + " -> " + a + " best=" + Move.toUci(a.bestMove()) + " t=" + (System.currentTimeMillis() - t0));
        }
    }
}
