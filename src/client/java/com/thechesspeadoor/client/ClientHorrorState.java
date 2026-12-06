package com.thechesspeadoor.client;

/**
 * Shared client-side horror state (CONTRACT between Code side and Texture/visual side).
 * Written by the Code side (from S2C packets / client tick), read by visual effects
 * (HUD overlay, fog-like vignette, etc). All access happens on the render/client thread.
 */
public final class ClientHorrorState {
    /** Current story night for the local player: 0 = none, 1..5. */
    public static int night = 0;
    /** True while a chess game screen/session is active. */
    public static boolean inChessGame = false;
    /** True while the player is actively being chased by the Chess Monster. */
    public static boolean beingHunted = false;
    /** Target overlay intensity 0..1 set by the Code side (0 = calm, 1 = full panic e.g. BRILLIANT stage). */
    public static float targetIntensity = 0.0F;
    /** Smoothed intensity, advanced by the visual side each frame toward {@link #targetIntensity}. */
    public static float intensity = 0.0F;
    /** Client game time (ticks) of the last jump-scare flash trigger, or -1. Visual side flashes for ~10 ticks. */
    public static long flashStartTick = -1L;
    /**
     * v3: how strongly the local player is in / near the Chess Infection, 0..1 (1 = standing on infected blocks,
     * fading out over ~6 blocks). Smoothed by the Code side every client tick; read by the HUD infection tint.
     */
    public static float infectionLevel = 0.0F;

    private ClientHorrorState() {}

    public static void reset() {
        night = 0;
        inChessGame = false;
        beingHunted = false;
        targetIntensity = 0.0F;
        intensity = 0.0F;
        flashStartTick = -1L;
        infectionLevel = 0.0F;
    }
}
