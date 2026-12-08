package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.TrianHunterModel;
import com.thechesspeadoor.client.render.state.TrianHunterRenderState;
import com.thechesspeadoor.entity.hostile.TrianHunterEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Trian hunter ({@code textures/entity/trian_hunter/trian_hunter{,_mask}.png}). While {@code isCloaked()} the hide
 * fades to a ~6 % translucent shimmer (a slow ripple of opacity running over it) and the green mask to a faint
 * glint, so a still hunter is only noticed by its outline against the sky; uncloaking takes ~1 s, cloaking ~2 s.
 * The shadow fades with it. Pouncing eases into the leap pose.
 */
public class TrianHunterRenderer extends MobRenderer<TrianHunterEntity, TrianHunterRenderState, TrianHunterModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/trian_hunter/trian_hunter.png");
    private static final Identifier MASK = TheChessPeaDoor.id("textures/entity/trian_hunter/trian_hunter_mask.png");
    private final EntityTrackers<TrianHunterEntity, Smoother> trackers = new EntityTrackers<>();

    public TrianHunterRenderer(EntityRendererProvider.Context context) {
        super(context, new TrianHunterModel(context.bakeLayer(ModModelLayers.TRIAN_HUNTER)), 0.5F);
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> MASK, (s, age) -> s.maskGlow, this.getModel(),
                RenderTypes::eyes, false));
    }

    @Override
    public TrianHunterRenderState createRenderState() {
        return new TrianHunterRenderState();
    }

    @Override
    public Identifier getTextureLocation(TrianHunterRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(TrianHunterEntity entity, TrianHunterRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Smoother sm = this.trackers.get(entity, e -> new Smoother(2)).frame(state.ageInTicks);
        state.seed = (entity.getId() * 7919) % 1000;
        boolean cloaked = entity.isCloaked();
        state.cloak = sm.ease(0, cloaked ? 1.0F : 0.0F, cloaked ? 0.05F : 0.12F);
        state.pounce = sm.ease(1, entity.isPouncing() ? 1.0F : 0.0F, 0.35F);
        state.verticalSpeed = (float) (entity.getY() - entity.yOld);
        float age = state.ageInTicks;
        float shimmer = 0.04F + 0.05F * Math.max(0.0F, Mth.sin(age * 0.21F + state.seed)) ;
        state.alpha = Mth.lerp(state.cloak, 1.0F, shimmer);
        state.maskGlow = Mth.lerp(state.cloak, 0.85F + 0.15F * Mth.sin(age * 0.1F + state.seed), 0.08F + shimmer);
    }

    @Override
    protected @Nullable RenderType getRenderType(TrianHunterRenderState state, boolean bodyVisible, boolean translucent,
                                                 boolean glowing) {
        if (bodyVisible && state.alpha < 0.99F) {
            return RenderTypes.entityTranslucent(TEXTURE);
        }
        return super.getRenderType(state, bodyVisible, translucent, glowing);
    }

    @Override
    protected int getModelTint(TrianHunterRenderState state) {
        return ARGB.white(state.alpha);
    }

    @Override
    protected float getShadowRadius(TrianHunterRenderState state) {
        return super.getShadowRadius(state) * (1.0F - 0.9F * state.cloak);
    }
}
