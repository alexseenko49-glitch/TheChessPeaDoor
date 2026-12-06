package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.MinerRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Golden knight miner: ~28 px tall (hitbox 0.8 x 1.8). Polished gold knight with a hard hat between its ears,
 * short arms and a golden pickaxe; "!?" on the back of its neck. Long leaps: crouch, stretch out nose-first
 * with the pick raised, then a trampoline "boing" squash on landing (see {@link MinerModel}); the jaw
 * clacks while it mines.
 * Geometry: tools/textures/specs/golden_knight_miner.py (layergen.py writes createBodyLayer below).
 */
public class GoldenKnightMinerModel extends MinerModel<MinerRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;
    private final ModelPart jaw;

    public GoldenKnightMinerModel(ModelPart root) {
        super(root);
        this.jaw = this.head.getChild("jaw");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py golden_knight_miner; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -6.0F, -3.0F, -6.0F, 12, 3, 12, 28, 0)
                .addBox("base_ring", -5.0F, -5.0F, -5.0F, 10, 2, 10, 0, 19)
                .addBox("plinth", -4.0F, -7.0F, -4.0F, 8, 2, 8, 74, 19),
                PartPose.ZERO);
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("neck", -3.5F, -12.0F, -3.5F, 7, 12, 7, 0, 0)
                .addBox("chest_front", -3.0F, -7.0F, -5.5F, 6, 6, 2, 6, 31),
                PartPose.offsetAndRotation(0.0F, -7.0F, 0.5F, 0.1F, 0.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -3.0F, -6.0F, -4.0F, 6, 6, 8, 76, 0)
                .addBox("muzzle", -2.0F, -4.0F, -9.0F, 4, 4, 5, 108, 0)
                .addBox("ear_r", -4.0F, -10.0F, 1.0F, 2, 4, 1, 12, 40)
                .addBox("ear_l", 2.0F, -10.0F, 1.0F, 2, 4, 1, 18, 40)
                .addBox("head_mane", -1.0F, -6.0F, 4.0F, 2, 8, 1, 0, 31),
                PartPose.offsetAndRotation(0.0F, -12.0F, -0.5F, 0.28F, 0.0F, 0.0F));
        PartDefinition jawPart = headPart.addOrReplaceChild("jaw", CubeListBuilder.create()
                .addBox("jaw", -2.0F, 0.0F, -4.0F, 4, 1, 4, 96, 31),
                PartPose.offset(0.0F, 0.0F, -4.0F));
        PartDefinition helmetPart = headPart.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helmet_brim", -4.0F, -1.0F, -5.0F, 8, 1, 9, 40, 19)
                .addBox("helmet_dome", -2.5F, -4.0F, -3.0F, 5, 3, 6, 106, 19)
                .addBox("helmet_ridge", -1.0F, -5.0F, -2.5F, 2, 1, 5, 38, 31)
                .addBox("lamp_housing", -1.5F, -3.5F, -4.0F, 3, 3, 1, 24, 40)
                .addBox("lamp_lens", -1.0F, -3.0F, -4.5F, 2, 2, 1, 40, 40),
                PartPose.offsetAndRotation(0.0F, -6.0F, -0.5F, -0.12F, 0.0F, 0.06F));
        PartDefinition rightArmPart = upperPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_arm", -1.0F, -0.5F, -1.0F, 2, 6, 2, 22, 31)
                .addBox("r_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 52, 31)
                .addBox("r_fist", -1.5F, 4.5F, -1.5F, 3, 2, 3, 112, 31),
                PartPose.offsetAndRotation(-4.5F, -9.0F, -1.0F, 0.0F, 0.0F, 0.08F));
        PartDefinition leftArmPart = upperPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_arm", -1.0F, -0.5F, -1.0F, 2, 6, 2, 30, 31)
                .addBox("l_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 64, 31)
                .addBox("l_fist", -1.5F, 4.5F, -1.5F, 3, 2, 3, 0, 40),
                PartPose.offsetAndRotation(4.5F, -9.0F, -1.0F, 0.0F, 0.0F, -0.08F));
        PartDefinition pickaxePart = rightArmPart.addOrReplaceChild("pickaxe", CubeListBuilder.create()
                .addBox("pick_handle", -0.5F, -2.0F, -0.5F, 1, 12, 1, 104, 0)
                .addBox("pick_socket", -1.0F, 8.5F, -1.0F, 2, 2, 2, 32, 40)
                .addBox("pick_blade_f", -0.5F, 8.5F, -5.0F, 1, 2, 4, 76, 31)
                .addBox("pick_tip_f", -0.5F, 9.5F, -7.0F, 1, 1, 2, 46, 40)
                .addBox("pick_blade_b", -0.5F, 8.5F, 1.0F, 1, 2, 4, 86, 31)
                .addBox("pick_tip_b", -0.5F, 9.5F, 5.0F, 1, 1, 2, 52, 40),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    protected Gait gait() {
        return Gait.CANTER;
    }

    @Override
    protected void animatePiece(MinerRenderState s, PieceAction action, float t) {
        super.animatePiece(s, action, t);
        float age = s.ageInTicks;
        switch (action) {
            case LEAP -> {
                // nose first through the air, ears flat
                if (s.airborne) {
                    this.upper.xRot += 0.35F;
                    this.head.xRot -= 0.25F;
                    this.jaw.xRot += 0.35F;
                }
            }
            case WINDUP -> this.jaw.xRot += 0.2F + Mth.sin(age * 1.5F) * 0.1F;
            case MINE -> this.jaw.xRot += Math.max(0.0F, Mth.sin(age * 0.9F)) * 0.3F;
            case STUNNED -> this.jaw.xRot += 0.4F;
            default -> this.jaw.xRot += Math.max(0.0F, Mth.sin(age * 0.05F + s.seed)) * 0.06F;
        }
    }
}
