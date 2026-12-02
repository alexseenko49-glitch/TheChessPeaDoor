package com.thechesspeadoor.story;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Night 7 scout: turns the samples of the player's position (one every 5 s) into "where the base is".
 * <ul>
 *   <li>samples are binned into 8x8x8 cells; a sample weighs 1, +1 indoors, +3 while sleeping;</li>
 *   <li>the base cell is the cell whose 3x3x3 neighbourhood weighs most; the base centre is the weighted
 *       mean of the samples in that neighbourhood;</li>
 *   <li>the base height is the centre's Y minus the median terrain height on rings 12-24 blocks around it;</li>
 *   <li>paths: the heaviest other cells (up to 6), as their mean positions.</li>
 * </ul>
 */
public final class BaseLearning {
    private BaseLearning() {}

    public record Result(BlockPos center, int height, List<BlockPos> paths) {}

    private static long cellKey(BlockPos p) {
        return BlockPos.asLong(p.getX() >> 3, p.getY() >> 3, p.getZ() >> 3);
    }

    private static int weight(StoryMemory.ScoutSample s) {
        return 1 + (s.indoors() ? 1 : 0) + (s.sleeping() ? 3 : 0);
    }

    public static Result compute(ServerLevel level, List<StoryMemory.ScoutSample> samples, BlockPos fallback) {
        if (samples.isEmpty()) {
            return new Result(fallback, heightAboveGround(level, fallback), List.of());
        }
        Map<Long, Integer> cellWeight = new HashMap<>();
        for (StoryMemory.ScoutSample s : samples) {
            cellWeight.merge(cellKey(s.pos()), weight(s), Integer::sum);
        }
        long bestCell = 0L;
        int bestScore = -1;
        for (long cell : cellWeight.keySet()) {
            int cx = BlockPos.getX(cell), cy = BlockPos.getY(cell), cz = BlockPos.getZ(cell);
            int score = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        score += cellWeight.getOrDefault(BlockPos.asLong(cx + dx, cy + dy, cz + dz), 0) * (dx == 0 && dy == 0 && dz == 0 ? 2 : 1);
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestCell = cell;
            }
        }
        int bx = BlockPos.getX(bestCell), by = BlockPos.getY(bestCell), bz = BlockPos.getZ(bestCell);
        double sx = 0, sy = 0, sz = 0, sw = 0;
        for (StoryMemory.ScoutSample s : samples) {
            BlockPos p = s.pos();
            if (Math.abs((p.getX() >> 3) - bx) <= 1 && Math.abs((p.getY() >> 3) - by) <= 1 && Math.abs((p.getZ() >> 3) - bz) <= 1) {
                int w = weight(s);
                sx += p.getX() * (double) w;
                sy += p.getY() * (double) w;
                sz += p.getZ() * (double) w;
                sw += w;
            }
        }
        BlockPos center = sw > 0 ? BlockPos.containing(sx / sw + 0.5, sy / sw, sz / sw + 0.5) : fallback;
        // paths: other heavy cells
        List<Map.Entry<Long, Integer>> others = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : cellWeight.entrySet()) {
            long c = e.getKey();
            if (Math.abs(BlockPos.getX(c) - bx) <= 1 && Math.abs(BlockPos.getY(c) - by) <= 1 && Math.abs(BlockPos.getZ(c) - bz) <= 1) continue;
            others.add(e);
        }
        others.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<BlockPos> paths = new ArrayList<>();
        for (int i = 0; i < others.size() && paths.size() < 6; i++) {
            long c = others.get(i).getKey();
            double px = 0, py = 0, pz = 0;
            int n = 0;
            for (StoryMemory.ScoutSample s : samples) {
                if (cellKey(s.pos()) == c) {
                    px += s.pos().getX();
                    py += s.pos().getY();
                    pz += s.pos().getZ();
                    n++;
                }
            }
            if (n > 0) paths.add(BlockPos.containing(px / n, py / n, pz / n));
        }
        return new Result(center, heightAboveGround(level, center), paths);
    }

    /** Height of {@code pos} above the median terrain height around it (rings of radius 12, 18, 24). */
    public static int heightAboveGround(ServerLevel level, BlockPos pos) {
        List<Integer> heights = new ArrayList<>();
        for (int r : new int[]{12, 18, 24}) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2.0 / 16.0;
                int x = pos.getX() + Mth.floor(Math.cos(a) * r), z = pos.getZ() + Mth.floor(Math.sin(a) * r);
                if (!level.hasChunkAt(new BlockPos(x, pos.getY(), z))) continue;
                heights.add(level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z));
            }
        }
        if (heights.isEmpty()) return 0;
        int[] arr = heights.stream().mapToInt(Integer::intValue).toArray();
        Arrays.sort(arr);
        int ground = arr[arr.length / 2];
        return Math.max(0, pos.getY() - ground);
    }
}
