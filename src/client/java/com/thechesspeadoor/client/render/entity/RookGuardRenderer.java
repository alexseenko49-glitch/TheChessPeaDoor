package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.RookGuardModel;
import com.thechesspeadoor.client.render.state.RookGuardRenderState;
import com.thechesspeadoor.entity.city.RookGuardEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Rook guard ({@code textures/entity/rook_guard/rook_guard{,_eyes}.png}): white marble armour, azure visor eyes
 * (brighter when aggressive / swinging), the guard stance eases in while {@code isAggressive()}.
 */
public class RookGuardRenderer extends MobRenderer<RookGuardEntity, RookGuardRenderState, RookGuardModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/rook_guard/rook_guard.png");
    private static final Identifier EYES = TheChessPeaDoor.id("textures/entity/rook_guard/rook_guard_eyes.png");
    private final EntityTrackers<RookGuardEntity, Smoother> trackers = new EntityTrackers<>();

    public RookGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new RookGuardModel(context.bakeLayer(ModModelLayers.ROOK_GUARD)), 0.75F);
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> EYES, (s, age) -> s.eyeGlow, this.getModel(),
                RenderTypes::eyes, false));
    }

    @Override
    public RookGuardRenderState createRenderState() {
        return new RookGuardRenderState();
    }

    @Override
    public Identifier getTextureLocation(RookGuardRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(RookGuardEntity entity, RookGuardRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Smoother sm = this.trackers.get(entity, e -> new Smoother(1)).frame(state.ageInTicks);
        state.action = entity.getAction();
        state.actionTime = entity.getActionTicks() + partialTick;
        state.guard = sm.ease(0, entity.isAggressive() ? 1.0F : 0.0F, 0.15F);
        state.attackTime = entity.getAttackAnim(partialTick);
        state.seed = (entity.getId() * 7919) % 1000;
        float glow = 0.6F + 0.1F * Mth.sin(state.ageInTicks * 0.05F + state.seed) + 0.3F * state.guard;
        if (state.action == PieceAction.DASH || state.attackTime > 0.0F) {
            glow = 1.0F;
        }
        state.eyeGlow = Mth.clamp(glow, 0.0F, 1.0F);
    }
}
