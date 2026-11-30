package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Common per-frame snapshot of a living chess piece. Piece-specific states extend this. */
public class ChessPieceRenderState extends LivingEntityRenderState {
    public PieceKind kind = PieceKind.PAWN;
    public PieceAction action = PieceAction.IDLE;
    /** Action before the last change (for pose blending); equals {@link #action} if unknown. */
    public PieceAction previousAction = PieceAction.IDLE;
    /** Ticks (with partial tick) since the action changed. */
    public float actionTime;
    /** Ticks the previous action had been running when it ended + time since. */
    public float previousActionTime;
    /** Vertical speed in blocks/tick (positive = rising). */
    public float verticalSpeed;
    /** Horizontal speed in blocks/tick. */
    public float horizontalSpeed;
    /** True while not standing on the ground. */
    public boolean airborne;
    /** -1 or +1: stable per-entity side (e.g. which way it leans out when peeking). */
    public float side = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
    /** Brightness of the emissive eyes (0..1). */
    public float eyeGlow = 0.9F;
    /** Brightness of the emissive inlay glow (0..1): telegraphs wind-ups, commands, promotion. */
    public float inlayGlow;
}
