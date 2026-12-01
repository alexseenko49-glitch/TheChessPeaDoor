package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.MonsterArmEntity}. */
public class MonsterArmRenderState extends LivingEntityRenderState {
    /** The monster's left arm (mirrors the thumb side). */
    public boolean left;
    /** Visible arm length behind the hand, in blocks. */
    public float reach = 2.0F;
    /** 0..1 eased: claw clenched around the player. */
    public float grab;
    /** Times it was beaten (0..3): selects the bruised/cracked texture. */
    public int hits;
    /** Entity yaw (degrees): the direction the hand reaches; the arm runs the opposite way. */
    public float armYaw;
    /** Entity pitch (degrees, positive = reaching downwards). */
    public float armPitch;
    /** Stable per-entity random seed. */
    public float seed;
}
