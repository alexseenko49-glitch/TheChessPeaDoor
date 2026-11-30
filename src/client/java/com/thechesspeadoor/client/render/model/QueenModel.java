package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.QueenRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Queen: 41 px tall (hitbox 0.9 x 2.6): skirt, slender waist, bodice and collar, a head with a
 * spiked crown (eight points around a dome) and an orb on top. Glides and floats when fast.
 */
public class QueenModel extends ChessPieceModel<QueenRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    public QueenModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 0, 0)
                .addBox("base_ring", -6.0F, -5.0F, -6.0F, 12, 2, 12, 0, 17)
                .addBox("skirt", -5.0F, -11.0F, -5.0F, 10, 6, 10, 56, 0)
                .addBox("waist", -3.0F, -21.0F, -3.0F, 6, 10, 6, 96, 0),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("bodice", -4.0F, -4.0F, -4.0F, 8, 4, 8, 0, 31)
                .addBox("collar", -5.0F, -6.0F, -5.0F, 10, 2, 10, 80, 17)
                .addBox("neck", -3.0F, -8.0F, -3.0F, 6, 2, 6, 96, 31),
                PartPose.offset(0.0F, -21.0F, 0.0F));
        upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("head", -4.0F, -5.0F, -4.0F, 8, 5, 8, 48, 17)
                .addBox("crown_band", -5.0F, -6.0F, -5.0F, 10, 1, 10, 32, 31)
                .addBox("crown_core", -3.0F, -9.0F, -3.0F, 6, 3, 6, 72, 31)
                .addBox("orb", -1.0F, -11.0F, -1.0F, 2, 2, 2, 8, 43)
                .addBox("orb_top", -0.5F, -12.0F, -0.5F, 1, 1, 1, 16, 43)
                .addBox("spike_0", -5.0F, -10.0F, -5.0F, 1, 4, 1, 120, 0)
                .addBox("spike_1", 4.0F, -10.0F, -5.0F, 1, 4, 1, 124, 0)
                .addBox("spike_2", -5.0F, -10.0F, 4.0F, 1, 4, 1, 120, 17)
                .addBox("spike_3", 4.0F, -10.0F, 4.0F, 1, 4, 1, 124, 17)
                .addBox("spike_4", -0.5F, -10.0F, -5.0F, 1, 4, 1, 120, 31)
                .addBox("spike_5", -0.5F, -10.0F, 4.0F, 1, 4, 1, 124, 31)
                .addBox("spike_6", -5.0F, -10.0F, -0.5F, 1, 4, 1, 0, 43)
                .addBox("spike_7", 4.0F, -10.0F, -0.5F, 1, 4, 1, 4, 43),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.GLIDE;
    }

    @Override
    protected void animatePiece(QueenRenderState s, PieceAction action, float t) {
        float age = s.ageInTicks;
        // floats a little above the ground when gliding fast
        this.body.y -= s.hover * (2.5F + Mth.sin(age * 0.3F) * 0.5F);
        switch (action) {
            case WINDUP -> {
                // she rises to her full height instead of coiling, head tipped back haughtily
                float in = smooth(t / 5.0F);
                squash(1.0F + 0.2F * in);
                this.head.xRot -= 0.2F * in;
                this.upper.zRot += Mth.sin(age * 3.7F) * 0.03F * in;
            }
            case DASH -> this.head.xRot -= 0.1F;
            default -> this.head.xRot -= 0.06F;
        }
    }
}
