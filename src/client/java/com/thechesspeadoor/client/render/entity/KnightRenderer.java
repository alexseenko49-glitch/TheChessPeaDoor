package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.KnightModel;
import com.thechesspeadoor.client.render.state.KnightRenderState;
import com.thechesspeadoor.entity.piece.KnightEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class KnightRenderer extends ChessPieceRenderer<KnightEntity, KnightRenderState, KnightModel> {
    public KnightRenderer(EntityRendererProvider.Context context) {
        super(context, new KnightModel(context.bakeLayer(ModModelLayers.KNIGHT)), 0.4F, "knight");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.KNIGHT, ModModelLayers.WHITE_ARMOR_KNIGHT, 6.5F, -1.75F);
    }

    @Override
    public KnightRenderState createRenderState() {
        return new KnightRenderState();
    }

    @Override
    protected void extractPiece(KnightEntity entity, KnightRenderState state, float partialTick, Tracker tracker) {
        state.ticksSinceLanding = Mth.clamp(entity.tickCount - tracker.landTick() + partialTick, 0.0F, 100.0F);
    }
}
