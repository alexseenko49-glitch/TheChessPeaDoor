package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.ChessCitizenModel;
import com.thechesspeadoor.client.render.state.ChessCitizenRenderState;
import com.thechesspeadoor.entity.city.ChessCitizenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Chess citizen: one texture per trade ({@code textures/entity/chess_citizen/chess_citizen_<trade>.png}, trade order
 * farmer, smith, scribe, jeweller as {@link ChessCitizenEntity#getTrade()}); the model shows the trade's outfit parts.
 */
public class ChessCitizenRenderer extends MobRenderer<ChessCitizenEntity, ChessCitizenRenderState, ChessCitizenModel> {
    private static final String[] TRADES = {"farmer", "smith", "scribe", "jeweller"};
    private static final Identifier[] TEXTURES = new Identifier[TRADES.length];

    static {
        for (int i = 0; i < TRADES.length; i++) {
            TEXTURES[i] = TheChessPeaDoor.id("textures/entity/chess_citizen/chess_citizen_" + TRADES[i] + ".png");
        }
    }

    public ChessCitizenRenderer(EntityRendererProvider.Context context) {
        super(context, new ChessCitizenModel(context.bakeLayer(ModModelLayers.CHESS_CITIZEN)), 0.4F);
    }

    @Override
    public ChessCitizenRenderState createRenderState() {
        return new ChessCitizenRenderState();
    }

    @Override
    public Identifier getTextureLocation(ChessCitizenRenderState state) {
        return TEXTURES[Math.floorMod(state.trade, TEXTURES.length)];
    }

    @Override
    public void extractRenderState(ChessCitizenEntity entity, ChessCitizenRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.trade = entity.getTrade();
        state.unhappy = entity.isUnhappy();
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    protected void scale(ChessCitizenRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
    }
}
