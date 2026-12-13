package com.thechesspeadoor.entity.army;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;

/**
 * v9 §60 L3 shared memory of an owner's army (runtime only): claimed ore spots and mine lanes, so two smart pieces never
 * dig the same spot. Claims expire after {@link #TTL} ticks of game time.
 */
public final class ArmyMemory {
    private ArmyMemory() {}

    public static final long TTL = 1200;

    private record Claim(int piece, long until) {}

    private static final Map<UUID, Map<Long, Claim>> ORES = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<Integer, Claim>> LANES = new ConcurrentHashMap<>();

    /** Claims {@code pos} for {@code piece}; false if another live claim holds it. */
    public static boolean claimOre(UUID owner, BlockPos pos, int piece, long now) {
        Map<Long, Claim> m = ORES.computeIfAbsent(owner, k -> new HashMap<>());
        synchronized (m) {
            m.values().removeIf(c -> c.until < now);
            Claim c = m.get(pos.asLong());
            if (c != null && c.piece != piece) return false;
            m.put(pos.asLong(), new Claim(piece, now + TTL));
            return true;
        }
    }

    public static boolean oreClaimedByOther(UUID owner, BlockPos pos, int piece, long now) {
        Map<Long, Claim> m = ORES.get(owner);
        if (m == null) return false;
        synchronized (m) {
            Claim c = m.get(pos.asLong());
            return c != null && c.piece != piece && c.until >= now;
        }
    }

    public static void releaseOre(UUID owner, BlockPos pos) {
        Map<Long, Claim> m = ORES.get(owner);
        if (m != null) synchronized (m) { m.remove(pos.asLong()); }
    }

    /** A mine lane in -2..2 nobody else holds (the piece's own claim is kept), renewed for {@link #TTL}. */
    public static int claimLane(UUID owner, int piece, long now) {
        Map<Integer, Claim> m = LANES.computeIfAbsent(owner, k -> new HashMap<>());
        synchronized (m) {
            m.values().removeIf(c -> c.until < now);
            for (Map.Entry<Integer, Claim> e : m.entrySet()) {
                if (e.getValue().piece == piece) { m.put(e.getKey(), new Claim(piece, now + TTL * 10)); return e.getKey(); }
            }
            int[] order = {0, 1, -1, 2, -2};
            for (int lane : order) {
                if (!m.containsKey(lane)) { m.put(lane, new Claim(piece, now + TTL * 10)); return lane; }
            }
            return Math.floorMod(piece, 5) - 2;
        }
    }

    public static void clear() {
        ORES.clear();
        LANES.clear();
    }
}
