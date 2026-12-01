package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.model.ChessMonsterModel;
import com.thechesspeadoor.client.render.state.ChessMonsterRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * PETRIFYING: grey stone creeps up the Chess Monster from the feet. The same model is drawn a second
 * time with one of eight cutout "stone stage" textures (stage k covers the texels whose spread value is
 * below k/8; stage 8 is the full statue texture), so the stone visibly spreads over 60 ticks.
 */
public class PetrifyLayer extends RenderLayer<ChessMonsterRenderState, ChessMonsterModel> {
    public static final Identifier STATUE_TEXTURE = TheChessPeaDoor.id("textures/entity/chess_monster/chess_monster_statue.png");
    public static final int STAGES = 8;
    private static final Identifier[] STAGE_TEXTURES = new Identifier[STAGES + 1];

    static {
        for (int i = 1; i < STAGES; i++) {
            STAGE_TEXTURES[i] = TheChessPeaDoor.id("textures/entity/chess_monster/chess_monster_petrify_" + i + ".png");
        }
        STAGE_TEXTURES[STAGES] = STATUE_TEXTURE;
    }

    public PetrifyLayer(RenderLayerParent<ChessMonsterRenderState, ChessMonsterModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, ChessMonsterRenderState state, float yRot, float xRot) {
        if (state.petrify <= 0.0F || state.isInvisible) {
            return;
        }
        int stage = Mth.clamp(Mth.ceil(state.petrify * STAGES), 1, STAGES);
        collector.order(2).submitModel(
                this.getParentModel(),
                state,
                poseStack,
                RenderTypes.entityCutoutNoCull(STAGE_TEXTURES[stage]),
                light,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F),
                -1,
                null,
                state.outlineColor,
                null);
    }
}
