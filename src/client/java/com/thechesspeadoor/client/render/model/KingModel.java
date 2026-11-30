package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.KingRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * King: 48 px tall (hitbox 1.0 x 3.0): broad skirt, long waist, collar, a flared crown and a
 * cross on top. On COMMAND it lifts its crown off its head, the cross turns and glows.
 */
public class KingModel extends ChessPieceModel<KingRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private final ModelPart cross;

    public KingModel(ModelPart root) {
        super(root);
        this.cross = this.head.getChild("cross");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 68, 0)
                .addBox("base_ring", -6.0F, -6.0F, -6.0F, 12, 3, 12, 40, 20)
                .addBox("skirt", -5.0F, -14.0F, -5.0F, 10, 8, 10, 28, 0)
                .addBox("waist", -3.5F, -27.0F, -3.5F, 7, 13, 7, 0, 0),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("bodice", -4.5F, -4.0F, -4.5F, 9, 4, 9, 88, 20)
                .addBox("collar", -6.0F, -6.0F, -6.0F, 12, 2, 12, 0, 36)
                .addBox("neck", -4.0F, -8.0F, -4.0F, 8, 2, 8, 96, 36),
                PartPose.offset(0.0F, -27.0F, 0.0F));
        PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("crown", -5.0F, -6.0F, -5.0F, 10, 6, 10, 0, 20)
                .addBox("crown_rim", -6.0F, -7.0F, -6.0F, 12, 1, 12, 48, 36)
                .addBox("crown_top", -4.0F, -8.0F, -4.0F, 8, 1, 8, 0, 50),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        head.addOrReplaceChild("cross", CubeListBuilder.create()
                .addBox("cross_v", -1.0F, -5.0F, -1.0F, 2, 5, 2, 32, 50)
                .addBox("cross_r", -3.0F, -4.0F, -1.0F, 2, 2, 2, 40, 50)
                .addBox("cross_l", 1.0F, -4.0F, -1.0F, 2, 2, 2, 48, 50),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.SHUFFLE;
    }

    @Override
    protected void animatePiece(KingRenderState s, PieceAction action, float t) {
        float age = s.ageInTicks;
        float c = s.commandProgress;
        if (action == PieceAction.COMMAND) {
            // raise the crown off the head, the cross spins and the whole piece stands tall
            this.head.y -= 4.0F * c + Mth.sin(age * 0.4F) * 0.4F * c;
            this.head.xRot -= 0.15F * c;
            this.cross.yRot += t * 0.4F * c;
            squash(1.0F + 0.06F * c);
            this.upper.zRot += Mth.sin(age * 2.9F) * 0.012F * c;
        } else if (action == PieceAction.STUNNED || action == PieceAction.WINDUP) {
            this.cross.zRot += Mth.sin(age * 1.2F) * 0.15F;
        } else {
            // the cross sways a little with the king's shuffle
            this.cross.zRot -= Mth.sin(s.walkAnimationPos * 0.45F) * 0.08F * Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        }
    }
}
