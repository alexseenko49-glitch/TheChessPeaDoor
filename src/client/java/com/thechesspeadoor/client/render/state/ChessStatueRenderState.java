package com.thechesspeadoor.client.render.state;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/** Snapshot of a {@link com.thechesspeadoor.block.entity.ChessStatueBlockEntity}: the frozen monster pose. */
public class ChessStatueRenderState extends BlockEntityRenderState {
    /** The pose fed to ChessMonsterModel (phase, phase time, head pitch); never animated. */
    public final ChessMonsterRenderState monster = new ChessMonsterRenderState();
    /** Body yaw in degrees (world space). */
    public float yaw;
    /** 0..1 hunch it froze in. */
    public float hunch;
}
