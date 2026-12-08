package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.CheckerWraithModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.CheckerWraithRenderState;
import com.thechesspeadoor.entity.hostile.CheckerWraithEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Checker wraith ({@code textures/entity/checker_wraith/checker_wraith{,_eyes}.png}): the shroud is drawn translucent
 * (per-texel alpha times a slowly flickering overall opacity), the hollow cyan eyes are emissive and always visible
 * (even through invisibility), brighter while charging. No shadow worth speaking of: it floats.
 */
public class CheckerWraithRenderer extends MobRenderer<CheckerWraithEntity, CheckerWraithRenderState, CheckerWraithModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/checker_wraith/checker_wraith.png");
    private static final Identifier EYES = TheChessPeaDoor.id("textures/entity/checker_wraith/checker_wraith_eyes.png");
    private final EntityTrackers<CheckerWraithEntity, Smoother> trackers = new EntityTrackers<>();

    public CheckerWraithRenderer(EntityRendererProvider.Context context) {
        super(context, new CheckerWraithModel(context.bakeLayer(ModModelLayers.CHECKER_WRAITH)), 0.2F);
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> EYES, (s, age) -> s.eyeGlow, this.getModel(),
                RenderTypes::eyes, true));
    }

    @Override
    public CheckerWraithRenderState createRenderState() {
        return new CheckerWraithRenderState();
    }

    @Override
    public Identifier getTextureLocation(CheckerWraithRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(CheckerWraithEntity entity, CheckerWraithRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Smoother sm = this.trackers.get(entity, e -> new Smoother(1)).frame(state.ageInTicks);
        state.seed = (entity.getId() * 7919) % 1000;
        state.charge = sm.ease(0, entity.isCharging() ? 1.0F : 0.0F, 0.25F);
        float age = state.ageInTicks;
        float flicker = PoseBlender.hash((int) (age / 3.0F), state.seed) < 0.06F ? 0.25F : 0.0F;
        state.alpha = Mth.clamp(0.78F + 0.1F * Mth.sin(age * 0.07F + state.seed) - flicker + 0.12F * state.charge, 0.3F, 1.0F);
        state.eyeGlow = Mth.clamp(0.65F + 0.2F * Mth.sin(age * 0.15F + state.seed) + 0.35F * state.charge - flicker, 0.0F, 1.0F);
    }

    @Override
    protected int getModelTint(CheckerWraithRenderState state) {
        return ARGB.white(state.alpha);
    }
}
