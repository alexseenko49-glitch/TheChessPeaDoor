package com.thechesspeadoor.client;

/**
 * v6 CONTRACT between the Code side (writes, from the realm-time S2C packet) and the Texture/visual side (reads,
 * for the Chess Realm sky). All on the client thread. See ARCHITECTURE.md §41.
 */
public final class RealmSkyState {
    /** True while the local player is in the Chess Realm and the realm clock is in the Trian phase. */
    public static boolean inTrian = false;
    /** 0..1 progress through the current Trian (0 = it just began after the night, 1 = day is about to start). */
    public static float trianProgress = 0.0F;
    /** 0..1 how strongly the green Trian look applies (smooth fade in at the end of night, fade out into day). */
    public static float trianBlend = 0.0F;
    /** Realm clock in ticks within the full realm cycle (day 12000 + night 12000 + Trian 4800 = 28800). */
    public static long realmTime = 0L;
    /** v6 (Code): the realm clock is running (advance_time game rule); false = frozen, do not interpolate. */
    public static boolean advancing = true;
    /** v6 (Code): the local player is in the Chess Realm and the realm clock has been received. */
    public static boolean inRealm = false;

    private RealmSkyState() {}

    /**
     * v6 (Code): {@link #trianBlend} interpolated with the frame's partial tick (smooth at high frame rates).
     * Same smoothstep curve as the server clock ({@code world.RealmClock#trianBlend}).
     */
    public static float trianBlend(float partialTick) {
        if (!inRealm) return 0.0F;
        return com.thechesspeadoor.world.RealmClock.trianBlend(realmTime + (advancing ? partialTick : 0.0F));
    }

    /** v6 (Code): {@link #trianProgress} interpolated with the frame's partial tick. */
    public static float trianProgress(float partialTick) {
        if (!inTrian) return 0.0F;
        return com.thechesspeadoor.world.RealmClock.trianProgress(realmTime + (advancing ? partialTick : 0.0F));
    }

    public static void reset() {
        inTrian = false;
        trianProgress = 0.0F;
        trianBlend = 0.0F;
        realmTime = 0L;
        advancing = true;
        inRealm = false;
    }
}
