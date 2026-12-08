package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.CheckerBoarEntity}. */
public class CheckerBoarRenderState extends LivingEntityRenderState {
    /** 0..1 eased: head lowered, tusks forward (charging back after being hit). */
    public float charge;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
