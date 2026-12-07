package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.GoldenRookEntity}. */
public class GoldenRookRenderState extends LivingEntityRenderState {
    /** True while it examines a gold ingot. */
    public boolean bartering;
    /** Ticks (with partial tick) since bartering started; 0 when not bartering. */
    public float barterTime;
    /** 0..1 eased in/out: how far into the "examining gold" pose it is (keeps the exit smooth). */
    public float barter;
    /** Sparkle frame 0..2 and brightness of the glint layer. */
    public int sparkleFrame;
    public float sparkle;
    /** 1 right after being hit, fading to 0 over the vanilla hurt time. */
    public float hurt;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
