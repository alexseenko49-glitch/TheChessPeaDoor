package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.TrigonModel;
import com.thechesspeadoor.client.render.state.TrigonRenderState;
import com.thechesspeadoor.entity.creature.TrigonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Trigon ({@code textures/entity/trigon/trigon{,_glow}.png}): rendered full-bright and translucent (alpha =
 * {@code getFade}), plus an additive bloom layer that pulses slowly. No shadow.
 */
public class TrigonRenderer extends MobRenderer<TrigonEntity, TrigonRenderState, TrigonModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/trigon/trigon.png");
    private static final Identifier GLOW = TheChessPeaDoor.id("textures/entity/trigon/trigon_glow.png");

    public TrigonRenderer(EntityRendererProvider.Context context) {
        super(context, new TrigonModel(context.bakeLayer(ModModelLayers.TRIGON)), 0.0F);
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> GLOW,
                (s, age) -> s.fade * (0.55F + 0.25F * Mth.sin(age * 0.13F + s.seed)), this.getModel(),
                RenderTypes::eyes, true));
    }

    @Override
    public TrigonRenderState createRenderState() {
        return new TrigonRenderState();
    }

    @Override
    public Identifier getTextureLocation(TrigonRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(TrigonEntity entity, TrigonRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.fade = Mth.clamp(entity.getFade(partialTick), 0.0F, 1.0F);
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    protected int getModelTint(TrigonRenderState state) {
        return ARGB.white(state.fade);
    }

    @Override
    protected int getBlockLightLevel(TrigonEntity entity, BlockPos pos) {
        return 15;
    }
}
