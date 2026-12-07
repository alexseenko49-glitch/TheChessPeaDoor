package com.thechesspeadoor.world.gen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** v5 realm terrain sanity: biome shares, chasm/pool/island rates, plateau heights, column fill speed. */
class ChessboardTerrainTest {
    private static final int MIN_Y = -64;

    @Test
    void distributionIsSane() {
        ChessboardTerrain t = new ChessboardTerrain(12345L);
        int n = 0;
        int[] biomes = new int[4];
        int chasms = 0, pools = 0, islands = 0, minH = 999, maxH = -999;
        for (int cx = -300; cx < 300; cx += 3) {
            for (int cz = -300; cz < 300; cz += 3) {
                n++;
                biomes[t.biome(cx, cz)]++;
                int k = t.kind(cx, cz);
                if (k == ChessboardTerrain.CHASM) chasms++;
                if (k == ChessboardTerrain.POOL) pools++;
                if (t.islandTop(cx, cz) != ChessboardTerrain.NO_ISLAND) islands++;
                int h = t.height(cx, cz);
                minH = Math.min(minH, h);
                maxH = Math.max(maxH, h);
            }
        }
        System.out.printf("biomes zash=%.2f ladv=%.2f pos=%.2f pres=%.2f chasm=%.3f pool=%.3f island=%.3f h=%d..%d%n",
                biomes[0] / (double) n, biomes[1] / (double) n, biomes[2] / (double) n, biomes[3] / (double) n,
                chasms / (double) n, pools / (double) n, islands / (double) n, minH, maxH);
        for (int b : biomes) assertTrue(b > n * 0.08, "every biome is common enough");
        assertTrue(chasms > n * 0.01 && chasms < n * 0.12);
        assertTrue(islands > 0 && islands < n * 0.08);
        assertTrue(minH > MIN_Y + 30 && maxH < 250);
    }

    @Test
    void columnsHaveFloorAndSurface() {
        ChessboardTerrain t = new ChessboardTerrain(7L);
        byte[] col = new byte[384];
        for (int i = 0; i < 4096; i++) t.fillColumn(i * 7, i * 3, MIN_Y, col, true); // warm-up
        long start = System.nanoTime();
        int columns = 0;
        for (int x = 0; x < 64; x++) {
            for (int z = 0; z < 64; z++) {
                t.fillColumn(x, z, MIN_Y, col, true);
                columns++;
                assertEquals(ChessboardTerrain.BEDROCK, col[0]);
                int cx = ChessboardTerrain.cellOf(x), cz = ChessboardTerrain.cellOf(z);
                if (t.kind(cx, cz) == ChessboardTerrain.NORMAL) {
                    int h = t.height(cx, cz);
                    assertEquals(ChessboardTerrain.TOP, col[h - 1 - MIN_Y]);
                    if (t.islandTop(cx, cz) == ChessboardTerrain.NO_ISLAND) assertEquals(ChessboardTerrain.AIR, col[h - MIN_Y]);
                }
            }
        }
        double perChunkMs = (System.nanoTime() - start) / 1e6 / (columns / 256.0);
        System.out.printf("column fill: %.2f ms per chunk%n", perChunkMs);
    }
}
