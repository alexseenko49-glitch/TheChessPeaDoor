package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.QueenModel;
import com.thechesspeadoor.client.render.state.QueenRenderState;
import com.thechesspeadoor.entity.piece.QueenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class QueenRenderer extends ChessPieceRenderer<QueenEntity, QueenRenderState, QueenModel> {
    public QueenRenderer(EntityRendererProvider.Context context) {
        super(context, new QueenModel(context.bakeLayer(ModModelLayers.QUEEN)), 0.45F, "queen");
    }

    @Override
    public QueenRenderState createRenderState() {
        return new QueenRenderState();
    }

    @Override
    protected void extractPiece(QueenEntity entity, QueenRenderState state, float partialTick, Tracker tracker) {
        float target = Mth.clamp((state.horizontalSpeed - 0.12F) / 0.3F, 0.0F, 1.0F);
        state.hover = tracker.ease(target, 0.08F);
    }
}
