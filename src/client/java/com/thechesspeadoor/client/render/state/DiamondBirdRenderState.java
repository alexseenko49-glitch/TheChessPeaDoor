package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.DiamondBirdEntity}. */
public class DiamondBirdRenderState extends LivingEntityRenderState {
    /** Wing-beat phase in radians (advances faster while climbing / carrying, slower when gliding). */
    public float flapPhase;
    /** 0..1 eased: wings folded back into a stoop (diving). */
    public float dive;
    /** 0..1 eased: talons clenched around a carried player. */
    public float carry;
    /** Body pitch in radians from the flight direction (positive = nose down). */
    public float pitch;
    /** Body roll in radians from turning (banking). */
    public float roll;
    /** Sparkle frame 0..2 and brightness. */
    public int sparkleFrame;
    public float sparkle;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
