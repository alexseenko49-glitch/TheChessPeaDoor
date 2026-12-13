package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.KingModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.KingRenderState;
import com.thechesspeadoor.entity.piece.KingEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class KingRenderer extends ChessPieceRenderer<KingEntity, KingRenderState, KingModel> {
    public KingRenderer(EntityRendererProvider.Context context) {
        super(context, new KingModel(context.bakeLayer(ModModelLayers.KING)), 0.5F, "king");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.KING, ModModelLayers.WHITE_ARMOR_KING, 7.5F, -2.25F);
    }

    @Override
    public KingRenderState createRenderState() {
        return new KingRenderState();
    }

    @Override
    protected void extractPiece(KingEntity entity, KingRenderState state, float partialTick, Tracker tracker) {
        // ramps up over 10 ticks and holds for as long as the server keeps the COMMAND action
        state.commandProgress = state.action == PieceAction.COMMAND ? PoseBlender.smooth(state.actionTime / 10.0F) : 0.0F;
    }

    @Override
    protected float inlayGlow(KingRenderState s) {
        if (s.action == PieceAction.COMMAND) {
            return s.commandProgress * (0.8F + 0.2F * Mth.sin(s.ageInTicks * 0.9F));
        }
        return super.inlayGlow(s);
    }
}
