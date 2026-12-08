package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.city.ChessCitizenEntity}. */
public class ChessCitizenRenderState extends LivingEntityRenderState {
    /** 0 farmer, 1 smith, 2 scribe, 3 jeweller. */
    public int trade;
    /** Head shake (vanilla unhappy counter, e.g. trade refused). */
    public boolean unhappy;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
