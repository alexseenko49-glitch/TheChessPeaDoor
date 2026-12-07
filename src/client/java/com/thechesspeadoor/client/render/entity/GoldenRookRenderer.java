package com.thechesspeadoor.client.render.entity;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.GoldenRookModel;
import com.thechesspeadoor.client.render.state.GoldenRookRenderState;
import com.thechesspeadoor.entity.creature.GoldenRookEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Golden Rook ({@code textures/entity/golden_rook/golden_rook*.png}): polished gold body, an emissive layer for
 * the eye shine / violet crown gem, and gold glints that hop across the surface ({@code _sparkle_0..2}),
 * twinkling much brighter while it examines gold. The barter pose eases in and out (the arms come down
 * smoothly after {@link GoldenRookEntity#isBartering()} turns off: the last barter time is held meanwhile).
 */
public class GoldenRookRenderer extends MobRenderer<GoldenRookEntity, GoldenRookRenderState, GoldenRookModel> {
    public static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/golden_rook/golden_rook.png");
    public static final Identifier EYES = TheChessPeaDoor.id("textures/entity/golden_rook/golden_rook_eyes.png");
    private static final Identifier[] SPARKLES = {
            TheChessPeaDoor.id("textures/entity/golden_rook/golden_rook_sparkle_0.png"),
            TheChessPeaDoor.id("textures/entity/golden_rook/golden_rook_sparkle_1.png"),
            TheChessPeaDoor.id("textures/entity/golden_rook/golden_rook_sparkle_2.png")};

    private final Map<GoldenRookEntity, Tracker> trackers = new WeakHashMap<>();

    public GoldenRookRenderer(EntityRendererProvider.Context context) {
        super(context, new GoldenRookModel(context.bakeLayer(ModModelLayers.GOLDEN_ROOK)), 0.6F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> SPARKLES[state.sparkleFrame], (state, age) -> state.sparkle, this.getModel(),
                RenderTypes::eyes, false));
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> EYES, (state, age) -> 0.55F + 0.45F * state.barter, this.getModel(),
                RenderTypes::eyes, false));
    }

    @Override
    public GoldenRookRenderState createRenderState() {
        return new GoldenRookRenderState();
    }

    @Override
    public Identifier getTextureLocation(GoldenRookRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(GoldenRookEntity entity, GoldenRookRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Tracker tr = this.trackers.computeIfAbsent(entity, e -> new Tracker(state.ageInTicks));
        float dt = Mth.clamp(state.ageInTicks - tr.lastAge, 0.0F, 5.0F);
        tr.lastAge = state.ageInTicks;
        boolean bartering = entity.isBartering();
        if (bartering) {
            tr.time = entity.getBarterTicks() + partialTick;
        }
        // ease in fast (it snatches the gold), out slower
        float target = bartering ? 1.0F : 0.0F;
        tr.barter += (target - tr.barter) * Math.min(1.0F, dt * (bartering ? 0.3F : 0.12F));
        state.bartering = bartering;
        state.barter = tr.barter;
        state.barterTime = tr.time;
        state.hurt = entity.hurtTime > 0 ? Math.max(0.0F, (entity.hurtTime - partialTick) / 10.0F) : 0.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        float rate = bartering ? 2.0F : 4.0F;
        state.sparkleFrame = Math.floorMod((int) ((state.ageInTicks + state.seed) / rate), 3);
        state.sparkle = Mth.clamp(0.4F + 0.25F * Mth.sin(state.ageInTicks * 0.6F + state.seed)
                + 0.5F * tr.barter, 0.0F, 1.0F);
    }

    private static final class Tracker {
        float lastAge;
        float barter;
        float time;

        Tracker(float age) {
            this.lastAge = age;
        }
    }
}
