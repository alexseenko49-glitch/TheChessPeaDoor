package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.RookModel;
import com.thechesspeadoor.client.render.state.RookRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.RookEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class RookRenderer extends ChessPieceRenderer<RookEntity, RookRenderState, RookModel> {
    /** Charge speed (blocks/tick) treated as "full speed" (~14 blocks/s). */
    private static final float FULL_CHARGE = 0.7F;

    public RookRenderer(EntityRendererProvider.Context context) {
        super(context, new RookModel(context.bakeLayer(ModModelLayers.ROOK)), 0.55F, "rook");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.ROOK, ModModelLayers.WHITE_ARMOR_ROOK, 7.5F, -1.75F);
    }

    @Override
    public RookRenderState createRenderState() {
        return new RookRenderState();
    }

    @Override
    protected void extractPiece(RookEntity entity, RookRenderState state, float partialTick, Tracker tracker) {
        float target = state.action == PieceAction.DASH ? Mth.clamp(state.horizontalSpeed / FULL_CHARGE, 0.0F, 1.0F) : 0.0F;
        state.chargeSpeed = tracker.ease(target, 0.3F);
    }
}
