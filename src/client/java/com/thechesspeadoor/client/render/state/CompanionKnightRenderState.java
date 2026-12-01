package com.thechesspeadoor.client.render.state;

import com.thechesspeadoor.entity.companion.KnightMood;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.companion.CompanionKnightEntity}. */
public class CompanionKnightRenderState extends LivingEntityRenderState {
    public KnightMood mood = KnightMood.CAPTIVE_DORMANT;
    /** Mood before the last change (for pose blending); equals {@link #mood} if unknown. */
    public KnightMood previousMood = KnightMood.CAPTIVE_DORMANT;
    /** Ticks (with partial tick) since the mood changed. */
    public float moodTime;
    /** Ticks the previous mood had been running when it ended + time since. */
    public float previousMoodTime;
    /** Remaining life energy 0..1 (eye glow brightness). */
    public float energy = 0.66F;
    /** 0..1 eased: lying on its side (captive) .. upright (freed). */
    public float lie = 1.0F;
    /** Brightness of the emissive eyes (0..1). */
    public float eyeGlow;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
