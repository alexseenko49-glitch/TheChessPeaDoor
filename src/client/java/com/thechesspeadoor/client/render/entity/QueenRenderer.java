package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.RenderHooks;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.model.QueenModel;
import com.thechesspeadoor.client.render.state.QueenRenderState;
import com.thechesspeadoor.entity.piece.QueenEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public class QueenRenderer extends ChessPieceRenderer<QueenEntity, QueenRenderState, QueenModel> {
    private static final Identifier SHADOW_TEXTURE = TheChessPeaDoor.id("textures/entity/piece/queen_shadow.png");
    private static final Identifier SHADOW_EYES = TheChessPeaDoor.id("textures/entity/piece/queen_shadow_eyes.png");
    private static final Identifier SHADOW_GLOW = TheChessPeaDoor.id("textures/entity/piece/queen_shadow_glow.png");

    /** Last game tick smoke was emitted per shadow queen (one puff batch per tick, not per frame). */
    private final Map<QueenEntity, Integer> lastSmokeTick = new WeakHashMap<>();

    public QueenRenderer(EntityRendererProvider.Context context) {
        super(context, new QueenModel(context.bakeLayer(ModModelLayers.QUEEN)), 0.45F, "queen");
        this.addShackles(context, com.thechesspeadoor.entity.piece.PieceKind.QUEEN, ModModelLayers.WHITE_ARMOR_QUEEN, 7.5F, -1.75F);
    }

    @Override
    public QueenRenderState createRenderState() {
        return new QueenRenderState();
    }

    @Override
    protected void extractPiece(QueenEntity entity, QueenRenderState state, float partialTick, Tracker tracker) {
        float target = Mth.clamp((state.horizontalSpeed - 0.12F) / 0.3F, 0.0F, 1.0F);
        state.hover = tracker.ease(target, 0.08F);
        state.shadow = RenderHooks.isShadow(entity);
        if (state.shadow) {
            float age = state.ageInTicks;
            float flicker = PoseBlender.hash((int) (age / 2.0F), state.seed) < 0.12F ? 0.2F : 0.0F;
            state.shadowAlpha = Mth.clamp(0.72F + 0.12F * Mth.sin(age * 0.13F + state.seed) - flicker, 0.3F, 0.9F);
            emitSmoke(entity);
        } else {
            state.shadowAlpha = 1.0F;
        }
    }

    /** Dark smoke trailing off a shadow queen, mostly from her skirt. */
    private void emitSmoke(QueenEntity entity) {
        Level level = entity.level();
        Integer last = this.lastSmokeTick.get(entity);
        if (last != null && last == entity.tickCount) {
            return;
        }
        this.lastSmokeTick.put(entity, entity.tickCount);
        RandomSource random = level.getRandom();
        for (int i = 0; i < 2; i++) {
            double x = entity.getX() + (random.nextDouble() - 0.5) * 0.9;
            double y = entity.getY() + random.nextDouble() * (i == 0 ? 0.7 : 2.4);
            double z = entity.getZ() + (random.nextDouble() - 0.5) * 0.9;
            level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.015, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, entity.getX(), entity.getY() + 0.3, entity.getZ(),
                    (random.nextDouble() - 0.5) * 0.02, 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    @Override
    public Identifier getTextureLocation(QueenRenderState state) {
        return state.shadow ? SHADOW_TEXTURE : super.getTextureLocation(state);
    }

    @Override
    protected Identifier eyesTexture(QueenRenderState state) {
        return state.shadow ? SHADOW_EYES : super.eyesTexture(state);
    }

    @Override
    protected Identifier glowTexture(QueenRenderState state) {
        return state.shadow ? SHADOW_GLOW : super.glowTexture(state);
    }

    @Override
    protected @Nullable RenderType getRenderType(QueenRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (state.shadow && bodyVisible) {
            return RenderTypes.entityTranslucent(SHADOW_TEXTURE);
        }
        return super.getRenderType(state, bodyVisible, translucent, glowing);
    }

    @Override
    protected int getModelTint(QueenRenderState state) {
        return state.shadow ? ARGB.white(state.shadowAlpha) : super.getModelTint(state);
    }
}
