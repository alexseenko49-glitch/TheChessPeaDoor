package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.PawnRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Pawn: 19 px tall (hitbox 0.7 x 1.2), base + stem + collar + ball head. Hops. */
public class PawnModel extends ChessPieceModel<PawnRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;

    public PawnModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -5.0F, -2.0F, -5.0F, 10, 2, 10, 0, 0)
                .addBox("base_ring", -4.0F, -4.0F, -4.0F, 8, 2, 8, 0, 23)
                .addBox("stem", -3.0F, -9.0F, -3.0F, 6, 5, 6, 28, 12)
                .addBox("stem_top", -2.5F, -11.0F, -2.5F, 5, 2, 5, 0, 33),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("collar", -4.0F, -1.0F, -4.0F, 8, 1, 8, 32, 23),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("ball", -3.0F, -6.0F, -3.0F, 6, 6, 6, 40, 0)
                .addBox("ball_wide", -3.5F, -5.0F, -3.5F, 7, 4, 7, 0, 12)
                .addBox("ball_top", -2.0F, -7.0F, -2.0F, 4, 1, 4, 20, 33),
                PartPose.offset(0.0F, -1.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.HOP;
    }

    @Override
    protected void animatePiece(PawnRenderState s, PieceAction action, float t) {
        if (action == PieceAction.PROMOTE) {
            float p = s.promoteProgress;
            // accelerating spin, rising and pulsing as it swells into a queen
            this.body.yRot += p * p * 34.0F;
            this.body.y -= Mth.sin(p * Mth.PI) * 7.0F;
            float pulse = 1.0F + (0.08F + 0.22F * p) * Mth.sin(t * 0.9F) * p;
            this.body.xScale *= pulse;
            this.body.yScale *= pulse + 0.25F * p;
            this.body.zScale *= pulse;
            this.head.xRot -= 0.3F * p;
        } else if (action == PieceAction.WINDUP || action == PieceAction.DASH) {
            // pawns headbutt: the ball head tips forward
            this.head.xRot += 0.35F;
        }
    }
}
