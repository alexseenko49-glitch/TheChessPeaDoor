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

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;

/**
 * Diamond rook miner: 34 px tall (hitbox 1.0 x 2.2). A faceted diamond tower with arrow-slit eyes, a hard hat
 * perched on its battlements (headlamp), stubby diamond arms and a diamond pickaxe; "!!" on its back.
 * Heavy stomping gait; when it mines, the battlements and the hat rattle with every blow.
 * Geometry: tools/textures/specs/diamond_rook_miner.py (layergen.py writes createBodyLayer below).
 */
public class DiamondRookMinerModel extends MinerModel<MinerRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    public DiamondRookMinerModel(ModelPart root) {
        super(root);
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py diamond_rook_miner; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 40, 0)
                .addBox("base_ring", -6.0F, -5.0F, -6.0F, 12, 2, 12, 48, 25)
                .addBox("tower", -5.0F, -20.0F, -5.0F, 10, 15, 10, 0, 0),
                PartPose.ZERO);
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("flare", -6.0F, -4.0F, -6.0F, 12, 4, 12, 0, 25),
                PartPose.offset(0.0F, -20.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("merlon_0", -6.0F, -5.0F, -6.0F, 4, 5, 4, 44, 41)
                .addBox("merlon_1", 2.0F, -5.0F, -6.0F, 4, 5, 4, 60, 41)
                .addBox("merlon_2", -6.0F, -5.0F, 2.0F, 4, 5, 4, 76, 41)
                .addBox("merlon_3", 2.0F, -5.0F, 2.0F, 4, 5, 4, 92, 41),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        PartDefinition helmetPart = headPart.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helmet_brim", -5.5F, -1.0F, -6.0F, 11, 1, 11, 0, 41)
                .addBox("helmet_dome", -4.0F, -4.0F, -4.0F, 8, 3, 8, 96, 25)
                .addBox("helmet_ridge", -1.0F, -5.0F, -3.5F, 2, 1, 7, 108, 41)
                .addBox("lamp_housing", -1.5F, -3.5F, -5.0F, 3, 3, 1, 84, 53)
                .addBox("lamp_lens", -1.0F, -3.0F, -5.5F, 2, 2, 1, 100, 53),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.0F, 0.04F, 0.0F, -0.08F));
        PartDefinition rightArmPart = upperPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_arm", -1.5F, -0.5F, -1.5F, 3, 8, 3, 100, 0)
                .addBox("r_pauldron", -2.0F, -2.0F, -2.0F, 4, 3, 4, 0, 53)
                .addBox("r_fist", -2.0F, 6.5F, -2.0F, 4, 2, 4, 32, 53),
                PartPose.offsetAndRotation(-6.5F, 3.0F, 0.0F, 0.0F, 0.0F, 0.08F));
        PartDefinition leftArmPart = upperPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_arm", -1.5F, -0.5F, -1.5F, 3, 8, 3, 112, 0)
                .addBox("l_pauldron", -2.0F, -2.0F, -2.0F, 4, 3, 4, 16, 53)
                .addBox("l_fist", -2.0F, 6.5F, -2.0F, 4, 2, 4, 48, 53),
                PartPose.offsetAndRotation(6.5F, 3.0F, 0.0F, 0.0F, 0.0F, -0.08F));
        PartDefinition pickaxePart = rightArmPart.addOrReplaceChild("pickaxe", CubeListBuilder.create()
                .addBox("pick_handle", -0.5F, -2.0F, -0.5F, 1, 14, 1, 96, 0)
                .addBox("pick_socket", -1.0F, 10.5F, -1.0F, 2, 2, 2, 92, 53)
                .addBox("pick_blade_f", -0.5F, 10.5F, -5.0F, 1, 2, 4, 64, 53)
                .addBox("pick_tip_f", -0.5F, 11.5F, -7.0F, 1, 1, 2, 106, 53)
                .addBox("pick_blade_b", -0.5F, 10.5F, 1.0F, 1, 2, 4, 74, 53)
                .addBox("pick_tip_b", -0.5F, 11.5F, 5.0F, 1, 1, 2, 112, 53),
                PartPose.offset(0.0F, 7.5F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    protected Gait gait() {
        return Gait.STOMP;
    }

    @Override
    protected float swingPeriod() {
        return 16.0F;    // slow, heavy blows
    }

    @Override
    protected void look(MinerRenderState s, float weight) {
        // a tower does not turn its battlements; only the hat follows the target a little
        this.helmet.yRot += Mth.clamp(s.yRot, -40.0F, 40.0F) * DEG * 0.3F * weight;
    }

    @Override
    protected void animatePiece(MinerRenderState s, PieceAction action, float t) {
        super.animatePiece(s, action, t);
        float age = s.ageInTicks;
        if (action == PieceAction.MINE) {
            float p = ((t + s.seed) % swingPeriod()) / swingPeriod();
            if (p > 0.62F && p < 0.85F) {
                float k = 1.0F - (p - 0.62F) / 0.23F;
                this.head.y -= Math.abs(noise(age * 4.0F, s.seed)) * 0.9F * k;
                this.helmet.zRot += noise(age * 3.0F, s.seed + 2.0F) * 0.1F * k;
                this.helmet.y -= 0.8F * k;
            }
        } else if (action == PieceAction.DASH) {
            this.head.y -= Math.abs(noise(age * 3.0F, s.seed)) * 1.0F;
            this.helmet.zRot += noise(age * 2.0F, s.seed + 4.0F) * 0.08F;
        }
    }
}
