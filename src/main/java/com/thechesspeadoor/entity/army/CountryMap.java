package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.network.ModPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * v9 §62 the King menu «Карта»: a top-down {@link #SIZE}×{@link #SIZE} map of packed MapColor ids around the king
 * ({@link #SCALE} blocks per pixel ≈ radius 500; only loaded chunks are drawn, the rest stays dark), plus markers for
 * the owner's territories (white), Black countries (black), villages (grey), the king and the city.
 */
public final class CountryMap {
    private CountryMap() {}

    public static final int SIZE = 112, SCALE = 9;

    private record Cached(long time, BlockPos center, byte[] data) {}

    private static final Map<UUID, Cached> CACHE = new ConcurrentHashMap<>();

    public static byte[] sample(ServerLevel level, BlockPos center) {
        return sample(level, center, null);
    }

    public static byte[] sample(ServerLevel level, BlockPos center, UUID cacheKey) {
        if (cacheKey != null) {
            Cached c = CACHE.get(cacheKey);
            if (c != null && level.getGameTime() - c.time < 200 && c.center.distSqr(center) < 64) return c.data;
        }
        byte[] out = new byte[SIZE * SIZE];
        int x0 = center.getX() - SIZE / 2 * SCALE, z0 = center.getZ() - SIZE / 2 * SCALE;
        int[] lastH = new int[SIZE];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                int x = x0 + px * SCALE + SCALE / 2, z = z0 + pz * SCALE + SCALE / 2;
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) { out[pz * SIZE + px] = 0; lastH[px] = Integer.MIN_VALUE; continue; }
                int h = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                m.set(x, h, z);
                BlockState st = chunk.getBlockState(m);
                while (h > level.getMinY() && st.getMapColor(level, m) == MapColor.NONE) {
                    h--;
                    m.set(x, h, z);
                    st = chunk.getBlockState(m);
                }
                MapColor col = st.getMapColor(level, m);
                MapColor.Brightness b = MapColor.Brightness.NORMAL;
                if (col != MapColor.WATER && lastH[px] != Integer.MIN_VALUE && pz > 0) {
                    b = h > lastH[px] ? MapColor.Brightness.HIGH : h < lastH[px] ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                }
                lastH[px] = h;
                out[pz * SIZE + px] = col.getPackedId(b);
            }
        }
        if (cacheKey != null) CACHE.put(cacheKey, new Cached(level.getGameTime(), center, out));
        return out;
    }

    private static void mark(List<ModPayloads.MapMarker> out, BlockPos center, BlockPos p, int type) {
        int px = (p.getX() - center.getX()) / SCALE + SIZE / 2, pz = (p.getZ() - center.getZ()) / SCALE + SIZE / 2;
        if (px < 0 || pz < 0 || px >= SIZE || pz >= SIZE) return;
        out.add(new ModPayloads.MapMarker(px, pz, type));
    }

    public static List<ModPayloads.MapMarker> markers(ServerLevel level, WhiteKingEntity king) {
        List<ModPayloads.MapMarker> out = new ArrayList<>();
        BlockPos c = king.blockPosition();
        UUID owner = king.ownerUUID();
        for (Countries.Country k : Countries.get(level.getServer()).all()) {
            if (k.dimension() != level.dimension()) continue;
            mark(out, c, k.box().getCenter(), k.owner() == 0 ? 0 : k.owner() == 1 ? 1 : 2);
        }
        if (owner != null) {
            for (Territories.Territory t : Territories.get(level.getServer()).ofOwner(owner)) {
                if (t.dimension() == level.dimension()) mark(out, c, t.center(), 0);
            }
            BlockPos city = CityBuilder.cityCenter(level, owner);
            if (city != null) mark(out, c, city, 4);
        }
        mark(out, c, c, 3);
        return out;
    }
}
