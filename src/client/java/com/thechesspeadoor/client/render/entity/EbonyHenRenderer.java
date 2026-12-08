package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.EbonyHenModel;
import com.thechesspeadoor.client.render.state.EbonyHenRenderState;
import com.thechesspeadoor.entity.creature.EbonyHenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ebony hen ({@code textures/entity/ebony_hen/ebony_hen.png}); flap from the public flap fields like the vanilla chicken. */
public class EbonyHenRenderer extends MobRenderer<EbonyHenEntity, EbonyHenRenderState, EbonyHenModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/ebony_hen/ebony_hen.png");

    public EbonyHenRenderer(EntityRendererProvider.Context context) {
        super(context, new EbonyHenModel(context.bakeLayer(ModModelLayers.EBONY_HEN)), 0.3F);
    }

    @Override
    public EbonyHenRenderState createRenderState() {
        return new EbonyHenRenderState();
    }

    @Override
    public Identifier getTextureLocation(EbonyHenRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(EbonyHenEntity entity, EbonyHenRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.flap = Mth.lerp(partialTick, entity.oFlap, entity.flap);
        state.flapSpeed = Mth.lerp(partialTick, entity.oFlapSpeed, entity.flapSpeed);
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    protected void scale(EbonyHenRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
    }

    @Override
    protected float getShadowRadius(EbonyHenRenderState state) {
        return super.getShadowRadius(state) * (state.isBaby ? 0.5F : 1.0F);
    }
}
