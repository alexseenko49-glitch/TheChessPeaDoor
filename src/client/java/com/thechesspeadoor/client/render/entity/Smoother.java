package com.thechesspeadoor.client.render.entity;

import net.minecraft.util.Mth;

/**
 * Per-entity eased values for the v7 renderers (kept in an {@link EntityTrackers}): each slot eases toward a target
 * at a rate per tick, independent of the frame rate (the elapsed time is taken from the render state's age).
 */
public final class Smoother {
    private final float[] values;
    private float lastAge = Float.NaN;
    private float dt;

    public Smoother(int slots) {
        this.values = new float[slots];
    }

    /** Call once per frame before {@link #ease}. */
    public Smoother frame(float ageInTicks) {
        this.dt = Float.isNaN(this.lastAge) ? 0.0F : Mth.clamp(ageInTicks - this.lastAge, 0.0F, 5.0F);
        this.lastAge = ageInTicks;
        return this;
    }

    /** Eases slot {@code i} toward {@code target} with {@code rate} per tick (0..1) and returns it. */
    public float ease(int i, float target, float rate) {
        this.values[i] += (target - this.values[i]) * Math.min(1.0F, this.dt * rate);
        if (!Float.isFinite(this.values[i])) {
            this.values[i] = target;
        }
        return this.values[i];
    }

    public float get(int i) {
        return this.values[i];
    }
}
