package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.TrigonEntity}. */
public class TrigonRenderState extends LivingEntityRenderState {
    /** 0 = invisible, 1 = fully materialised (appear / dissolve). */
    public float fade = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
