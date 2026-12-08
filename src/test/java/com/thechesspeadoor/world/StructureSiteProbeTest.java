package com.thechesspeadoor.world;

import com.thechesspeadoor.world.gen.ChessboardTerrain;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

public class StructureSiteProbeTest {
    @Test
    void probe() {
        ChessboardTerrain t = new ChessboardTerrain(12345L);
        int[][] sizes = {{11, 11, 14, 0}, {48, 48, 22, 3}, {64, 64, 14, 3}, {16, 16, 14, 0}};
        for (int[] k : sizes) {
            int ok = 0, slope = 0, low = 0, chasm = 0, total = 0;
            int[] slopes = new int[400];
            for (int chx = -200; chx < 200; chx += 2) for (int chz = -200; chz < 200; chz += 2) {
                total++;
                int x0 = chx * 16, z0 = chz * 16;
                int cx0 = ChessboardTerrain.cellOf(x0), cz0 = ChessboardTerrain.cellOf(z0);
                int cx1 = ChessboardTerrain.cellOf(x0 + k[0] - 1), cz1 = ChessboardTerrain.cellOf(z0 + k[1] - 1);
                int n = (cx1 - cx0 + 1) * (cz1 - cz0 + 1), i = 0, ch = 0;
                int[] hs = new int[n];
                for (int cx = cx0; cx <= cx1; cx++) for (int cz = cz0; cz <= cz1; cz++) {
                    if (t.kind(cx, cz) == ChessboardTerrain.CHASM) ch++;
                    hs[i++] = t.height(cx, cz);
                }
                Arrays.sort(hs);
                int sl = hs[n - 1] - hs[0];
                if (sl >= 0 && sl < 400) slopes[sl]++;
                if (sl > k[2]) slope++;
                else if (hs[n / 2] < 61) low++;
                else if (ch > k[3]) chasm++;
                else ok++;
            }
            System.out.println("PROBE size " + k[0] + ": ok=" + ok + " slope=" + slope + " low=" + low + " chasm=" + chasm + " of " + total
                    + " median slope h=" + median(slopes));
        }
    }

    static int median(int[] hist) {
        int tot = Arrays.stream(hist).sum(), acc = 0;
        for (int i = 0; i < hist.length; i++) { acc += hist[i]; if (acc * 2 >= tot) return i; }
        return -1;
    }
}
