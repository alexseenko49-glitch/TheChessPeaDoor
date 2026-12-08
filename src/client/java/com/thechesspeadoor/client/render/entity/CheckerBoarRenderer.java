package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.CheckerBoarModel;
import com.thechesspeadoor.client.render.state.CheckerBoarRenderState;
import com.thechesspeadoor.entity.creature.CheckerBoarEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Checker boar ({@code textures/entity/checker_boar/checker_boar.png}); babies at half size with a big head. */
public class CheckerBoarRenderer extends MobRenderer<CheckerBoarEntity, CheckerBoarRenderState, CheckerBoarModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/checker_boar/checker_boar.png");
    private final EntityTrackers<CheckerBoarEntity, Smoother> trackers = new EntityTrackers<>();

    public CheckerBoarRenderer(EntityRendererProvider.Context context) {
        super(context, new CheckerBoarModel(context.bakeLayer(ModModelLayers.CHECKER_BOAR)), 0.55F);
    }

    @Override
    public CheckerBoarRenderState createRenderState() {
        return new CheckerBoarRenderState();
    }

    @Override
    public Identifier getTextureLocation(CheckerBoarRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(CheckerBoarEntity entity, CheckerBoarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Smoother sm = this.trackers.get(entity, e -> new Smoother(1)).frame(state.ageInTicks);
        state.charge = sm.ease(0, entity.isAggressive() ? 1.0F : 0.0F, 0.3F);
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    protected void scale(CheckerBoarRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
    }

    @Override
    protected float getShadowRadius(CheckerBoarRenderState state) {
        return super.getShadowRadius(state) * (state.isBaby ? 0.5F : 1.0F);
    }
}
