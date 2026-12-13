package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.PawnModel;
import com.thechesspeadoor.client.render.state.PawnRenderState;
import com.thechesspeadoor.entity.piece.PawnEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class PawnRenderer extends ChessPieceRenderer<PawnEntity, PawnRenderState, PawnModel> {
    /** Duration of the PROMOTE action (ticks). */
    public static final float PROMOTE_TICKS = 40.0F;

    public PawnRenderer(EntityRendererProvider.Context context) {
        super(context, new PawnModel(context.bakeLayer(ModModelLayers.PAWN)), 0.35F, "pawn");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.PAWN, ModModelLayers.WHITE_ARMOR_PAWN, 5.5F, -1.25F);
    }

    @Override
    public PawnRenderState createRenderState() {
        return new PawnRenderState();
    }

    @Override
    protected void extractPiece(PawnEntity entity, PawnRenderState state, float partialTick, Tracker tracker) {
        state.promoteProgress = state.action == PieceAction.PROMOTE ? Mth.clamp(state.actionTime / PROMOTE_TICKS, 0.0F, 1.0F) : 0.0F;
    }

    @Override
    protected float inlayGlow(PawnRenderState s) {
        if (s.action == PieceAction.PROMOTE) {
            return 0.35F + 0.65F * s.promoteProgress * (0.75F + 0.25F * Mth.sin(s.ageInTicks * 1.7F));
        }
        return super.inlayGlow(s);
    }
}
