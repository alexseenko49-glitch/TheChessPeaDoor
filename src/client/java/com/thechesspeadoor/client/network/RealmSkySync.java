package com.thechesspeadoor.client.network;

import com.thechesspeadoor.client.RealmSkyState;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.RealmClock;
import net.minecraft.client.Minecraft;

/**
 * v6 client side of the Chess Realm clock (ARCHITECTURE.md section 41): receives {@link ModPayloads.RealmTime},
 * extrapolates it every client tick, fills {@link RealmSkyState} and keeps the client level's day time on the mapped
 * vanilla value (the vanilla client would add +1 per tick, which runs ahead during the slow Trian dawn).
 * Outside the realm everything is reset.
 */
public final class RealmSkySync {
    private static boolean received;
    private static boolean advancing = true;
    /** Extrapolated realm clock (ticks). */
    private static long time;

    private RealmSkySync() {}

    public static void onPayload(ModPayloads.RealmTime payload) {
        if (!payload.inRealm()) {
            reset();
            return;
        }
        received = true;
        advancing = payload.advancing();
        time = payload.realmTime();
        apply(Minecraft.getInstance());
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || !ChessRealm.isRealm(mc.level)) {
            // the sync can arrive a tick before the client switched levels: keep it, only clear the visible state
            if (RealmSkyState.inRealm) RealmSkyState.reset();
            return;
        }
        if (!received) return;
        if (advancing && !mc.isPaused() && mc.level.tickRateManager().runsNormally()) time++;
        apply(mc);
    }

    private static void apply(Minecraft mc) {
        if (mc.level == null || !ChessRealm.isRealm(mc.level)) return;
        RealmSkyState.realmTime = RealmClock.inCycle(time);
        RealmSkyState.inRealm = true;
        RealmSkyState.inTrian = RealmClock.phaseOf(time) == RealmClock.Phase.TRIAN;
        RealmSkyState.trianProgress = RealmClock.trianProgress(time);
        RealmSkyState.trianBlend = RealmClock.trianBlend(time);
        RealmSkyState.advancing = advancing;
        mc.level.getLevelData().setDayTime(RealmClock.toVanilla(time));
    }

    public static void reset() {
        received = false;
        advancing = true;
        time = 0L;
        RealmSkyState.reset();
    }
}
