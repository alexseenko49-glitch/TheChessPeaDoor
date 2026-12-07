package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.model.MinerModel;
import com.thechesspeadoor.client.render.state.MinerRenderState;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Shared renderer of the v3 miners ({@code textures/entity/miner/<name>*.png}): body, emissive eyes/headlamp
 * (+ the copper bishop's light cone), the telegraph inlay and, for the diamond and gold miners, glints that hop
 * between facets ({@code _sparkle_0..2}). Tracks landings for the trampoline squash and tips the piece over on
 * its side while {@link PieceAction#CRASHED}.
 */
public class MinerRenderer<T extends AbstractChessPieceEntity, M extends MinerModel<MinerRenderState>>
        extends ChessPieceRenderer<T, MinerRenderState, M> {
    /** Lying on its side: the tipped body's axis sits this high above the ground (base half-width). */
    private static final float LIE_PIVOT = 0.36F;
    private final Identifier[] sparkles;
    private final float lieCentre;

    public MinerRenderer(EntityRendererProvider.Context context, M model, float shadowRadius, String name,
                         boolean sparkle, float height) {
        super(context, model, shadowRadius, "miner", name);
        this.lieCentre = height * 0.5F;
        if (sparkle) {
            this.sparkles = new Identifier[3];
            for (int i = 0; i < 3; i++) {
                this.sparkles[i] = TheChessPeaDoor.id("textures/entity/miner/" + name + "_sparkle_" + i + ".png");
            }
            this.addLayer(new LivingEntityEmissiveLayer<>(
                    this, state -> this.sparkles[state.sparkleFrame], (state, age) -> state.sparkle, model,
                    RenderTypes::eyes, false));
        } else {
            this.sparkles = null;
        }
    }

    @Override
    public MinerRenderState createRenderState() {
        return new MinerRenderState();
    }

    @Override
    protected void extractPiece(T entity, MinerRenderState state, float partialTick, Tracker tracker) {
        state.sinceLand = Math.max(0.0F, entity.tickCount - tracker.landTick() + partialTick);
        float lieTarget = state.action == PieceAction.CRASHED ? 1.0F : 0.0F;
        state.lie = tracker.ease(lieTarget, lieTarget > tracker.smoothed ? 0.35F : 0.12F);
        int step = (int) ((state.ageInTicks + state.seed) / 4.0F);
        state.sparkleFrame = Math.floorMod(step, 3);
        // glints twinkle: brighter while moving or swinging (light catching the facets)
        float motion = Math.min(1.0F, state.horizontalSpeed * 6.0F) + (state.action == PieceAction.MINE ? 0.4F : 0.0F);
        state.sparkle = Mth.clamp(0.45F + 0.35F * motion + 0.2F * Mth.sin(state.ageInTicks * 0.7F + state.seed), 0.0F, 1.0F);
        state.beam = state.action == PieceAction.CRASHED ? 0.4F : 1.0F;
    }

    @Override
    protected float eyeGlow(MinerRenderState s) {
        float glow = super.eyeGlow(s);
        // the headlamp shares the eye layer: keep it burning while working
        return s.action == PieceAction.MINE || s.action == PieceAction.WALK ? Math.max(glow, 0.95F) : glow;
    }

    @Override
    protected void setupRotations(MinerRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.lie > 0.001F) {
            poseStack.translate(this.lieCentre * state.lie - LIE_PIVOT * state.lie, 0.0F, 0.0F);
            poseStack.translate(0.0F, LIE_PIVOT * state.lie, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * state.lie));
            poseStack.translate(0.0F, -LIE_PIVOT * state.lie, 0.0F);
        }
    }
}
