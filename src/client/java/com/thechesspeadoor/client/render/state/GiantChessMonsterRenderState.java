package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.boss.BossPhase;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.boss.GiantChessMonsterEntity} (ARCHITECTURE.md §36). */
public class GiantChessMonsterRenderState extends LivingEntityRenderState {
    public BossPhase phase = BossPhase.IDLE;
    /** Phase before the last change (pose blending); equals {@link #phase} if unknown. */
    public BossPhase previousPhase = BossPhase.IDLE;
    /** Ticks (with partial tick) since the phase changed. */
    public float phaseTime;
    /** Ticks the previous phase had run when it ended + time since. */
    public float previousPhaseTime;
    /** 0..1: how far it has risen out of the ground (EMERGING rises, DYING sinks; 1 otherwise). */
    public float emerge = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
    /** Brightness of the emissive eyes (0..1). */
    public float eyeGlow = 1.0F;
}
