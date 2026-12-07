package com.thechesspeadoor.client.render.model;

import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Snapshots the transforms of a list of model parts so that two procedural poses can be
 * cross-faded (used to blend from the previous phase/action pose into the current one).
 */
public final class PoseBlender {
    private static final int FIELDS = 9;
    private final List<ModelPart> parts;
    private final float[] saved;

    public PoseBlender(List<ModelPart> parts) {
        this.parts = parts;
        this.saved = new float[parts.size() * FIELDS];
    }

    /** Stores the current transform of every part. */
    public void save() {
        int i = 0;
        for (ModelPart part : this.parts) {
            this.saved[i++] = part.x;
            this.saved[i++] = part.y;
            this.saved[i++] = part.z;
            this.saved[i++] = part.xRot;
            this.saved[i++] = part.yRot;
            this.saved[i++] = part.zRot;
            this.saved[i++] = part.xScale;
            this.saved[i++] = part.yScale;
            this.saved[i++] = part.zScale;
        }
    }

    /** part = lerp(saved, part, t): t = 0 keeps the saved pose, t = 1 keeps the current pose. */
    public void blendFromSaved(float t) {
        if (t >= 1.0F) {
            return;
        }
        int i = 0;
        for (ModelPart part : this.parts) {
            part.x = Mth.lerp(t, this.saved[i++], part.x);
            part.y = Mth.lerp(t, this.saved[i++], part.y);
            part.z = Mth.lerp(t, this.saved[i++], part.z);
            part.xRot = Mth.rotLerpRad(t, this.saved[i++], part.xRot);
            part.yRot = Mth.rotLerpRad(t, this.saved[i++], part.yRot);
            part.zRot = Mth.rotLerpRad(t, this.saved[i++], part.zRot);
            part.xScale = Mth.lerp(t, this.saved[i++], part.xScale);
            part.yScale = Mth.lerp(t, this.saved[i++], part.yScale);
            part.zScale = Mth.lerp(t, this.saved[i++], part.zScale);
        }
    }

    /** True when every transform value of every part is a finite number. */
    public static boolean allFinite(List<ModelPart> parts) {
        for (ModelPart p : parts) {
            float sum = p.x + p.y + p.z + p.xRot + p.yRot + p.zRot + p.xScale + p.yScale + p.zScale;
            if (!Float.isFinite(sum)) {
                return false;
            }
        }
        return true;
    }

    /** Hermite smoothstep of x clamped to 0..1. */
    public static float smooth(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    /** Smoothstep between edge0 and edge1. */
    public static float smooth(float edge0, float edge1, float x) {
        return smooth((x - edge0) / (edge1 - edge0));
    }

    /** Cheap deterministic pseudo-noise in -1..1, smooth in t. */
    public static float noise(float t, float seed) {
        return (Mth.sin(t * 1.31F + seed) * 0.5F + Mth.sin(t * 2.17F + seed * 1.7F) * 0.3F
                + Mth.sin(t * 3.73F + seed * 2.3F) * 0.2F);
    }

    /** Deterministic hash of an integer step to 0..1 (for twitches/flicker). */
    public static float hash(int step, float seed) {
        int h = step * 374761393 + (int) (seed * 668265263.0F);
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535.0F;
    }
}
