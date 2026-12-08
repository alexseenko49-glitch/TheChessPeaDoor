package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.hostile.BlackSentinelEntity}. */
public class BlackSentinelRenderState extends LivingEntityRenderState {
    public PieceAction action = PieceAction.IDLE;
    /** Ticks (with partial tick) since the action changed. */
    public float actionTime;
    /** 0..1 eased: how far the tower shield is raised in front of the body. */
    public float shield;
    /** Vanilla melee swing progress 0..1 (0 = not swinging). */
    public float attackTime;
    /** Brightness of the visor eyes (0..1). */
    public float eyeGlow = 0.85F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
