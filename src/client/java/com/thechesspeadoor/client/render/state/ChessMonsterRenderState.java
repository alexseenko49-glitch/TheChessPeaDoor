package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.MonsterPhase;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.ChessMonsterEntity} for the model/renderer. */
public class ChessMonsterRenderState extends LivingEntityRenderState {
    /** Current phase. */
    public MonsterPhase phase = MonsterPhase.IDLE;
    /** Phase before the last change (for pose blending); equals {@link #phase} if unknown. */
    public MonsterPhase previousPhase = MonsterPhase.IDLE;
    /** Ticks (with partial tick) since the phase changed. */
    public float phaseTime;
    /** Ticks (with partial tick) the previous phase had been running when it ended + time since. */
    public float previousPhaseTime;
    /** 0..1 while EMERGING (1 otherwise). */
    public float emergeProgress = 1.0F;
    /** 0..1 during DEFEATED (60 ticks), 0 otherwise. */
    public float defeatProgress;
    /** Raw synced countdown (3,2,1 while COUNTING). */
    public int countdown;
    /** Ticks (with partial tick) since the countdown value last changed; large if never. */
    public float ticksSinceCount = 1000.0F;
    /** Horizontal speed in blocks/tick (from the entity's movement). */
    public float horizontalSpeed;
    /** -1 or +1: stable per-entity side used for asymmetric poses (which side it peeks from). */
    public float side = 1.0F;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
    /** Brightness of the emissive eyes (0..1), computed by the renderer. */
    public float eyeGlow = 1.0F;
    /** Overall opacity (dissolving while DEFEATED). */
    public float alpha = 1.0F;
    /** 0..1: hunched forward under a low ceiling (squeezing through a doorway). */
    public float hunch;
    /** 0..1 while PETRIFYING (60 ticks): how far the stone has spread; 0 otherwise. */
    public float petrify;
    /** 0..1: lying flat on its back (UNCONSCIOUS). */
    public float lying;
    /** Degrees the whole body is tipped backwards (FALLING). */
    public float fallTilt;
}
