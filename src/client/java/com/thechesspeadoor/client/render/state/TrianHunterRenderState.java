package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.hostile.TrianHunterEntity}. */
public class TrianHunterRenderState extends LivingEntityRenderState {
    /** 0..1 eased: 1 = cloaked (almost invisible shimmer). */
    public float cloak;
    /** 0..1 eased: pounce pose (body stretched, forelegs reaching, jaw open). */
    public float pounce;
    /** Vertical speed in blocks/tick (positive = rising), for the airborne pounce arc. */
    public float verticalSpeed;
    /** Opacity of the hide (1 visible .. ~0.07 cloaked, with a shimmer). */
    public float alpha = 1.0F;
    /** Brightness of the green mask (0..1). */
    public float maskGlow = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
