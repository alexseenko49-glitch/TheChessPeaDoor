package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.KnightModel;
import com.thechesspeadoor.client.render.state.KnightRenderState;
import com.thechesspeadoor.entity.piece.KnightEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class KnightRenderer extends ChessPieceRenderer<KnightEntity, KnightRenderState, KnightModel> {
    public KnightRenderer(EntityRendererProvider.Context context) {
        super(context, new KnightModel(context.bakeLayer(ModModelLayers.KNIGHT)), 0.4F, "knight");
    }

    @Override
    public KnightRenderState createRenderState() {
        return new KnightRenderState();
    }

    @Override
    protected void extractPiece(KnightEntity entity, KnightRenderState state, float partialTick, Tracker tracker) {
        state.ticksSinceLanding = Math.min(100.0F, entity.tickCount - tracker.landTick() + partialTick);
    }
}
