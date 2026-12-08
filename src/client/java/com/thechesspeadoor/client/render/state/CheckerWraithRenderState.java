package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.hostile.CheckerWraithEntity}. */
public class CheckerWraithRenderState extends LivingEntityRenderState {
    /** 0..1 eased: arms thrust forward, eyes flaring (isCharging). */
    public float charge;
    /** Overall opacity of the shroud (flickers a little). */
    public float alpha = 0.8F;
    /** Brightness of the eyes (0..1). */
    public float eyeGlow = 0.8F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
