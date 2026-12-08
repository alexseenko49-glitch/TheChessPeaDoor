package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.EbonyHenEntity} (flap like the vanilla chicken). */
public class EbonyHenRenderState extends LivingEntityRenderState {
    public float flap;
    public float flapSpeed;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
