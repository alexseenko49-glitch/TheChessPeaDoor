package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.projectile.CannonShotEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Chess Cannon's light shot: a full-bright camera-facing orb (white-hot core over a soft gold halo,
 * slowly spinning rays, a quick pulse) trailing a short comet tail of fading halo sprites along its
 * flight path. All drawn with the translucent emissive {@code eyes} render type so it glows in the dark.
 */
public class CannonShotRenderer extends EntityRenderer<CannonShotEntity, CannonShotRenderer.State> {
    private static final Identifier CORE = TheChessPeaDoor.id("textures/entity/cannon_shot/cannon_shot.png");
    private static final Identifier HALO = TheChessPeaDoor.id("textures/entity/cannon_shot/cannon_shot_halo.png");
    private static final RenderType CORE_TYPE = RenderTypes.eyes(CORE);
    private static final RenderType HALO_TYPE = RenderTypes.eyes(HALO);
    private static final int TRAIL = 6;

    public CannonShotRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected int getBlockLightLevel(CannonShotEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CannonShotEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        Vec3 v = entity.getDeltaMovement();
        state.vx = (float) v.x;
        state.vy = (float) v.y;
        state.vz = (float) v.z;
        state.seed = (entity.getId() * 7919) % 1000;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        float pulse = 1.0F + 0.12F * Mth.sin(age * 1.7F + state.seed) + 0.05F * Mth.sin(age * 4.3F);
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.2F, 0.0F);
        // comet tail: halo sprites spaced back along the velocity, shrinking and fading
        for (int i = TRAIL; i >= 1; i--) {
            float k = i / (float) TRAIL;
            poseStack.pushPose();
            poseStack.translate(-state.vx * k * 1.4F, -state.vy * k * 1.4F, -state.vz * k * 1.4F);
            poseStack.mulPose(camera.orientation);
            float s = (0.55F - 0.35F * k) * pulse;
            poseStack.scale(s, s, s);
            int color = ARGB.color(Math.round(200 * (1.0F - k) * (1.0F - k)), 255, 236, 170);
            collector.submitCustomGeometry(poseStack, HALO_TYPE, (pose, vc) -> quad(vc, pose, color, 0.0F));
            poseStack.popPose();
        }
        poseStack.mulPose(camera.orientation);
        // halo
        poseStack.pushPose();
        float hs = 1.1F * pulse;
        poseStack.scale(hs, hs, hs);
        collector.submitCustomGeometry(poseStack, HALO_TYPE, (pose, vc) -> quad(vc, pose, ARGB.color(230, 255, 240, 190), 0.0F));
        poseStack.popPose();
        // core with slowly turning rays
        float cs = 0.55F * pulse;
        poseStack.scale(cs, cs, cs);
        float spin = age * 0.08F;
        collector.submitCustomGeometry(poseStack, CORE_TYPE, (pose, vc) -> quad(vc, pose, -1, spin));
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** A unit quad centred on the origin, rotated by roll radians in its plane. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, int color, float roll) {
        float c = Mth.cos(roll) * 0.5F;
        float s = Mth.sin(roll) * 0.5F;
        vertex(vc, pose, color, -c + s, -s - c, 0, 1);
        vertex(vc, pose, color, c + s, s - c, 1, 1);
        vertex(vc, pose, color, c - s, s + c, 1, 0);
        vertex(vc, pose, color, -c - s, -s + c, 0, 0);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int color, float x, float y, int u, int v) {
        vc.addVertex(pose, x, y, 0.0F)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** Render state of the cannon shot: its velocity (for the tail) and a stable seed. */
    public static class State extends EntityRenderState {
        public float vx;
        public float vy;
        public float vz;
        public float seed;
    }
}
