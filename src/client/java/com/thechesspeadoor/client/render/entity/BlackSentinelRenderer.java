package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.BlackSentinelModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.state.BlackSentinelRenderState;
import com.thechesspeadoor.entity.hostile.BlackSentinelEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Black sentinel ({@code textures/entity/black_sentinel/black_sentinel{,_eyes}.png}): black plate armour, emissive
 * red visor eyes (flaring on WINDUP / DASH). The tower shield eases up and down with {@code isShielding()}.
 */
public class BlackSentinelRenderer extends MobRenderer<BlackSentinelEntity, BlackSentinelRenderState, BlackSentinelModel> {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/black_sentinel/black_sentinel.png");
    private static final Identifier EYES = TheChessPeaDoor.id("textures/entity/black_sentinel/black_sentinel_eyes.png");
    private final EntityTrackers<BlackSentinelEntity, Smoother> trackers = new EntityTrackers<>();

    public BlackSentinelRenderer(EntityRendererProvider.Context context) {
        super(context, new BlackSentinelModel(context.bakeLayer(ModModelLayers.BLACK_SENTINEL)), 0.7F);
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> EYES, (s, age) -> s.eyeGlow, this.getModel(),
                RenderTypes::eyes, false));
    }

    @Override
    public BlackSentinelRenderState createRenderState() {
        return new BlackSentinelRenderState();
    }

    @Override
    public Identifier getTextureLocation(BlackSentinelRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(BlackSentinelEntity entity, BlackSentinelRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Smoother sm = this.trackers.get(entity, e -> new Smoother(1)).frame(state.ageInTicks);
        state.action = entity.getAction();
        state.actionTime = entity.getActionTicks() + partialTick;
        state.shield = sm.ease(0, entity.isShielding() ? 1.0F : 0.0F, 0.3F);
        state.attackTime = entity.getAttackAnim(partialTick);
        state.seed = (entity.getId() * 7919) % 1000;
        float glow = 0.7F + 0.12F * Mth.sin(state.ageInTicks * 0.08F + state.seed);
        if (state.action == PieceAction.WINDUP) {
            glow = PoseBlender.hash((int) state.ageInTicks, state.seed) < 0.15F ? 0.5F : 1.0F;
        } else if (state.action == PieceAction.DASH) {
            glow = 1.0F;
        } else if (state.action == PieceAction.STUNNED) {
            glow = 0.25F;
        }
        state.eyeGlow = glow;
    }
}
