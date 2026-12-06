package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Per-frame snapshot of a {@link com.thechesspeadoor.entity.creature.ChessSpiderEntity}. */
public class ChessSpiderRenderState extends LivingEntityRenderState {
    /** Eased orientation that puts the feet on the cling face (world space, applied before the model flip). */
    public final Quaternionf orientation = new Quaternionf();
    /** Eased offset of the feet origin from the entity position (blocks, world space). */
    public final Vector3f footOffset = new Vector3f();
    /** True while clinging to a wall or the ceiling (the renderer then ignores the body yaw). */
    public boolean clinging;
    /** 0..1 eased: legs curled up over the body (scared by cannon light). */
    public float scared;
    /** 0..1 eased: legs splayed wide (dropping from the ceiling). */
    public float dropping;
    /** Stable per-entity random seed (0..1000). */
    public float seed;
}
