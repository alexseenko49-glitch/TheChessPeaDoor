package com.thechesspeadoor.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.entity.ChessMonsterRenderer;
import com.thechesspeadoor.client.render.entity.PetrifyLayer;
import com.thechesspeadoor.client.render.model.ChessMonsterModel;
import com.thechesspeadoor.client.render.state.ChessMonsterRenderState;
import com.thechesspeadoor.client.render.state.ChessStatueRenderState;
import com.thechesspeadoor.entity.MonsterPhase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The petrified Chess Monster: {@link ChessMonsterModel} posed exactly as the block entity stored it
 * (phase, phase time, hunch, yaw, head pitch), drawn with the carved stone texture. Never animates,
 * lit by the world light at the block.
 */
public class ChessStatueRenderer implements BlockEntityRenderer<ChessStatueBlockEntity, ChessStatueRenderState> {
    private final ChessMonsterModel model;

    public ChessStatueRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new ChessMonsterModel(context.bakeLayer(ModModelLayers.CHESS_MONSTER));
    }

    @Override
    public ChessStatueRenderState createRenderState() {
        return new ChessStatueRenderState();
    }

    @Override
    public void extractRenderState(ChessStatueBlockEntity statue, ChessStatueRenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(statue, state, partialTick, cameraPos, crumbling);
        state.yaw = statue.getYaw();
        state.hunch = statue.getHunch();
        pose(state.monster, statue.getPose(), statue.getPoseTime(), statue.getHeadPitch());
    }

    /** Fills a monster render state with a frozen pose (shared with the statue item preview if ever needed). */
    public static void pose(ChessMonsterRenderState m, MonsterPhase phase, float poseTime, float headPitch) {
        m.phase = phase;
        m.previousPhase = phase;
        m.phaseTime = poseTime;
        m.previousPhaseTime = poseTime;
        m.ageInTicks = poseTime;          // deterministic: the same stored pose always looks the same
        m.walkAnimationPos = 0.0F;
        m.walkAnimationSpeed = 0.0F;
        m.xRot = headPitch;
        m.yRot = 0.0F;
        m.emergeProgress = 1.0F;
        m.defeatProgress = 0.0F;
        m.side = 1.0F;
        m.seed = 0.0F;
        m.petrify = 1.0F;
        m.eyeGlow = 0.0F;
    }

    @Override
    public void submit(ChessStatueRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        if (state.hunch > 0.001F) {
            // the same bend the living monster uses under low ceilings
            poseStack.translate(0.0F, 1.501F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-ChessMonsterRenderer.HUNCH_DEGREES * state.hunch));
            poseStack.scale(1.0F, 1.0F - 0.22F * state.hunch, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
        }
        poseStack.translate(0.0F, -1.501F, 0.0F);
        state.monster.lightCoords = state.lightCoords;
        collector.submitModel(this.model, state.monster, poseStack,
                RenderTypes.entityCutoutNoCull(PetrifyLayer.STATUE_TEXTURE),
                state.lightCoords, OverlayTexture.NO_OVERLAY, 0, state.breakProgress);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;   // the 3-block figure towers over its 1-block footprint
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
