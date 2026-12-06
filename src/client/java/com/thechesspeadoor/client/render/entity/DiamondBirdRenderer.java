package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.DiamondBirdModel;
import com.thechesspeadoor.client.render.state.DiamondBirdRenderState;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Diamond Bird: faceted diamond body, emissive eyes and glints that hop between facets. The body is pitched
 * along its flight path (nose down in a dive) and banks into turns; the wing-beat phase is integrated per
 * entity so the rate can change smoothly (fast while climbing or carrying a player, slow while gliding).
 */
public class DiamondBirdRenderer extends MobRenderer<DiamondBirdEntity, DiamondBirdRenderState, DiamondBirdModel> {
    public static final Identifier TEXTURE = TheChessPeaDoor.id("textures/entity/diamond_bird/diamond_bird.png");
    public static final Identifier EYES = TheChessPeaDoor.id("textures/entity/diamond_bird/diamond_bird_eyes.png");
    private static final Identifier[] SPARKLES = {
            TheChessPeaDoor.id("textures/entity/diamond_bird/diamond_bird_sparkle_0.png"),
            TheChessPeaDoor.id("textures/entity/diamond_bird/diamond_bird_sparkle_1.png"),
            TheChessPeaDoor.id("textures/entity/diamond_bird/diamond_bird_sparkle_2.png")};
    /** Height of the body centre above the entity position (pitch/roll pivot), blocks. */
    private static final float PIVOT = 0.5F;

    private final Map<DiamondBirdEntity, Tracker> trackers = new WeakHashMap<>();

    public DiamondBirdRenderer(EntityRendererProvider.Context context) {
        super(context, new DiamondBirdModel(context.bakeLayer(ModModelLayers.DIAMOND_BIRD)), 0.6F);
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> SPARKLES[state.sparkleFrame], (state, age) -> state.sparkle, this.getModel(),
                RenderTypes::eyes, false));
        this.addLayer(new LivingEntityEmissiveLayer<>(
                this, state -> EYES, (state, age) -> 1.0F, this.getModel(), RenderTypes::eyes, true));
    }

    @Override
    public DiamondBirdRenderState createRenderState() {
        return new DiamondBirdRenderState();
    }

    @Override
    public Identifier getTextureLocation(DiamondBirdRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(DiamondBirdEntity entity, DiamondBirdRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Tracker tr = this.trackers.computeIfAbsent(entity, e -> new Tracker(state.ageInTicks));
        float dt = Mth.clamp(state.ageInTicks - tr.lastAge, 0.0F, 5.0F);
        tr.lastAge = state.ageInTicks;
        Vec3 v = entity.getDeltaMovement();
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        boolean diving = entity.isDiving();
        boolean carrying = entity.isCarrying();
        // flap rate: hard work when climbing or carrying, lazy when gliding level, almost none in a dive
        float rate = 0.32F + (float) Mth.clamp(v.y * 2.0, 0.0, 0.25) + (carrying ? 0.18F : 0.0F);
        tr.phase += rate * dt;
        tr.dive += ((diving ? 1.0F : 0.0F) - tr.dive) * Math.min(1.0F, dt * 0.2F);
        tr.carry += ((carrying ? 1.0F : 0.0F) - tr.carry) * Math.min(1.0F, dt * 0.35F);
        float targetPitch = (float) Mth.clamp(-Math.atan2(v.y, Math.max(horiz, 0.05)), -0.7, 1.2);
        if (!diving && Math.abs(v.y) < 0.05) {
            targetPitch *= 0.5F;
        }
        tr.pitch += (targetPitch - tr.pitch) * Math.min(1.0F, dt * 0.15F);
        float yawRate = Mth.wrapDegrees(entity.yBodyRot - tr.lastYaw);
        tr.lastYaw = entity.yBodyRot;
        float targetRoll = Mth.clamp(yawRate * 0.06F, -0.6F, 0.6F);
        tr.roll += (targetRoll - tr.roll) * Math.min(1.0F, dt * 0.1F);
        state.flapPhase = tr.phase + (entity.getId() % 7);
        state.dive = tr.dive;
        state.carry = tr.carry;
        state.pitch = tr.pitch;
        state.roll = tr.roll;
        state.seed = (entity.getId() * 7919) % 1000;
        state.sparkleFrame = Math.floorMod((int) ((state.ageInTicks + state.seed) / 3.0F), 3);
        state.sparkle = 0.55F + 0.3F * Mth.sin(state.ageInTicks * 0.9F + state.seed) + 0.15F * tr.dive;
    }

    @Override
    protected void setupRotations(DiamondBirdRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        poseStack.translate(0.0F, PIVOT, 0.0F);
        poseStack.mulPose(Axis.XP.rotation(-state.pitch));
        poseStack.mulPose(Axis.ZP.rotation(state.roll));
        poseStack.translate(0.0F, -PIVOT, 0.0F);
    }

    private static final class Tracker {
        float lastAge;
        float phase;
        float dive;
        float carry;
        float pitch;
        float roll;
        float lastYaw;

        Tracker(float age) {
            this.lastAge = age;
        }
    }
}
