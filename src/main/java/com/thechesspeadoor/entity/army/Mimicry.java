package com.thechesspeadoor.entity.army;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * v9 §60 L4 movement mimicry: records the last {@link #STEPS} ticks of every player's movement style (sprint, jump,
 * sneak); L4 pieces following their owner replay the style with a short delay.
 */
public final class Mimicry {
    private Mimicry() {}

    public static final int STEPS = 200;
    public static final int SPRINT = 1, JUMP = 2, SNEAK = 4;

    private static final class Track {
        final byte[] flags = new byte[STEPS];
        int head;
        boolean wasOnGround = true;
    }

    private static final Map<UUID, Track> TRACKS = new ConcurrentHashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Mimicry::tick);
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Track t = TRACKS.computeIfAbsent(p.getUUID(), k -> new Track());
            int f = 0;
            if (p.isSprinting()) f |= SPRINT;
            if (t.wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0.1) f |= JUMP;
            if (p.isShiftKeyDown()) f |= SNEAK;
            t.wasOnGround = p.onGround();
            t.flags[t.head] = (byte) f;
            t.head = (t.head + 1) % STEPS;
        }
        if (server.getTickCount() % 1200 == 0) TRACKS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    /** The owner's style flags {@code delay} ticks ago (0 if unknown). */
    public static int flags(UUID owner, int delay) {
        Track t = TRACKS.get(owner);
        if (t == null) return 0;
        int i = Math.floorMod(t.head - 1 - Math.min(STEPS - 1, Math.max(0, delay)), STEPS);
        return t.flags[i];
    }
}
