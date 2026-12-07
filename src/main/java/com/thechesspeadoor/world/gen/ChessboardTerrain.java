package com.thechesspeadoor.world.gen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v5 the Chess Realm's "broken giant chessboard" terrain (ARCHITECTURE.md section 34), as pure seeded math (no blocks):
 * the world is cut into {@link #CELL}x{@link #CELL} cells; each cell is a flat plateau at a quantised height (cliffs between
 * cells), belongs to one biome, and is either solid, a bottomless {@link #CHASM} or (Presensky only) a fresh-water
 * {@link #POOL}. Some cells carry a floating island above them. Below the surface: 3D-noise caves (spaghetti tunnels +
 * cheese caverns) and a bedrock floor. A chunk (16x16) always covers exactly 2x2 cells.
 *
 * <p>Column codes ({@link #fillColumn}) are mapped to block states per biome/checker by {@link ChessboardChunkGenerator}.
 * Thread-safe (immutable after construction).
 */
public final class ChessboardTerrain {
    public static final int CELL = 8;
    public static final int ZASHAKHMATYE = 0, LADVOSYE = 1, POSLAND = 2, PRESENSKY = 3;
    public static final int NORMAL = 0, CHASM = 1, POOL = 2;
    /** Column codes. */
    public static final byte AIR = 0, STONE = 1, TOP = 2, UNDER = 3, BEDROCK = 4, WATER = 5, ABYSS = 6, POOL_BED = 7;
    public static final int NO_ISLAND = Integer.MIN_VALUE;
    /** Blocks of {@link #UNDER} below the top block. */
    public static final int UNDER_DEPTH = 3;
    /** Caves stay this far below the plateau top. */
    public static final int CAVE_ROOF = 7;

    private final long seed;
    private final SimplexNoise biomeT, biomeH, heightBig, heightSmall, chasm, cave1, cave2, cave3;

    public ChessboardTerrain(long seed) {
        this.seed = seed;
        XoroshiroRandomSource r = new XoroshiroRandomSource(seed ^ 0x43484553534241L);
        this.biomeT = new SimplexNoise(r);
        this.biomeH = new SimplexNoise(r);
        this.heightBig = new SimplexNoise(r);
        this.heightSmall = new SimplexNoise(r);
        this.chasm = new SimplexNoise(r);
        this.cave1 = new SimplexNoise(r);
        this.cave2 = new SimplexNoise(r);
        this.cave3 = new SimplexNoise(r);
    }

    public long seed() {
        return seed;
    }

    public static int cellOf(int block) {
        return Math.floorDiv(block, CELL);
    }

    /** Light (true) or dark square of the giant checkerboard. */
    public static boolean light(int cx, int cz) {
        return ((cx + cz) & 1) == 0;
    }

    /** Deterministic 0..1 per cell and salt. */
    public double rand(int cx, int cz, int salt) {
        long h = seed + cx * 0x9E3779B97F4A7C15L + cz * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    private double rand3(int x, int y, int z) {
        return rand(x * 31 + y, z * 17 - y, 99);
    }

    public int biome(int cx, int cz) {
        double bx = cx * CELL + CELL * 0.5, bz = cz * CELL + CELL * 0.5;
        double t = biomeT.getValue(bx / 900.0, bz / 900.0) + 0.1 * biomeT.getValue(bx / 120.0 + 50.0, bz / 120.0);
        double h = biomeH.getValue(bx / 780.0 + 37.1, bz / 780.0 - 11.3) + 0.1 * biomeH.getValue(bx / 110.0, bz / 110.0 + 70.0);
        if (t > 0.3) return LADVOSYE;
        if (h > 0.2) return PRESENSKY;
        if (h < -0.2) return POSLAND;
        return ZASHAKHMATYE;
    }

    /** Plateau surface Y (the top block sits at {@code height - 1}). */
    public int height(int cx, int cz) {
        int b = biome(cx, cz);
        double n = heightBig.getValue(cx * 0.045, cz * 0.045) * 0.7 + heightSmall.getValue(cx * 0.17, cz * 0.17) * 0.3;
        double base, amp;
        int step;
        switch (b) {
            case LADVOSYE -> { base = 98; amp = 34; step = 4; }
            case POSLAND -> { base = 74; amp = 12; step = 2; }
            case PRESENSKY -> { base = 68; amp = 5; step = 2; }
            default -> { base = 80; amp = 22; step = 3; }
        }
        int h = Mth.floor((base + n * amp) / step) * step;
        double r = rand(cx, cz, 1);
        if (r < 0.12) h += step;
        else if (r < 0.22) h -= step;
        return Mth.clamp(h, 20, 240);
    }

    public int kind(int cx, int cz) {
        double c = chasm.getValue(cx * 0.075, cz * 0.075);
        if (c > 0.67 || rand(cx, cz, 2) < 0.012) return CHASM;
        if (biome(cx, cz) == PRESENSKY && rand(cx, cz, 3) < 0.25) return POOL;
        return NORMAL;
    }

    /** Surface Y of a floating island hovering over this cell, or {@link #NO_ISLAND}. */
    public int islandTop(int cx, int cz) {
        double chance = biome(cx, cz) == LADVOSYE ? 0.04 : 0.022;
        if (rand(cx, cz, 4) >= chance) return NO_ISLAND;
        return Math.min(height(cx, cz) + 14 + (int) (rand(cx, cz, 5) * 20), 290);
    }

    public boolean cave(int x, int y, int z) {
        double a = cave1.getValue(x / 44.0, y / 26.0, z / 44.0);
        if (a * a < 0.011) {
            double b = cave2.getValue(x / 44.0, y / 26.0, z / 44.0);
            if (a * a + b * b < 0.011) return true;
        }
        if (y < 32) {
            return cave3.getValue(x / 72.0, y / 38.0, z / 72.0) > 0.56;
        }
        return false;
    }

    /** Top solid floor of a chasm. */
    public static int abyssTop(int minY) {
        return minY + 6;
    }

    /**
     * Fills {@code out[y - minY]} with column codes for block column (x, z). {@code caves=false} skips the cave noise
     * (heights / quick queries).
     */
    public void fillColumn(int x, int z, int minY, byte[] out, boolean caves) {
        java.util.Arrays.fill(out, AIR);
        int cx = cellOf(x), cz = cellOf(z);
        int lx = x - cx * CELL, lz = z - cz * CELL;
        int floorTop = minY + 5;
        for (int y = minY; y < floorTop; y++) {
            out[y - minY] = y == minY || rand3(x, y, z) < (floorTop - y) / 5.0 ? BEDROCK : STONE;
        }
        int kind = kind(cx, cz);
        int h = height(cx, cz);
        if (kind == CHASM) {
            int top = abyssTop(minY);
            for (int y = floorTop; y < top; y++) out[y - minY] = STONE;
            out[top - minY] = ABYSS;
        } else {
            int top = h - 1;
            for (int y = floorTop; y <= top && y - minY < out.length; y++) {
                int depth = top - y;
                byte code = depth == 0 ? TOP : depth <= UNDER_DEPTH ? UNDER : STONE;
                if (caves && depth >= CAVE_ROOF && cave(x, y, z)) code = AIR;
                out[y - minY] = code;
            }
            if (kind == POOL && lx >= 1 && lx <= CELL - 2 && lz >= 1 && lz <= CELL - 2) {
                int depth = (lx >= 2 && lx <= CELL - 3 && lz >= 2 && lz <= CELL - 3) ? 3 : 2;
                for (int y = top - depth + 1; y <= top; y++) out[y - minY] = WATER;
                out[top - depth - minY] = POOL_BED;
            }
        }
        int island = islandTop(cx, cz);
        if (island != NO_ISLAND) {
            int edge = Math.min(Math.min(lx, CELL - 1 - lx), Math.min(lz, CELL - 1 - lz));
            int thick = 2 + edge * 2;
            int top = island - 1;
            for (int d = 0; d < thick; d++) {
                int y = top - d;
                if (y - minY < 0 || y - minY >= out.length) continue;
                out[y - minY] = d == 0 ? TOP : d <= 2 ? UNDER : STONE;
            }
        }
    }

    /** Surface Y a player can stand on in this cell (its plateau), or {@code Integer.MIN_VALUE} for chasms. */
    public int standHeight(int cx, int cz) {
        return kind(cx, cz) == CHASM ? Integer.MIN_VALUE : height(cx, cz);
    }
}
