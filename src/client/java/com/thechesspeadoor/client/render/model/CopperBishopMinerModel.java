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
 * Copper bishop miner: 33 px tall (hitbox 0.9 x 1.95). An oxidising copper bishop wearing a hard hat over its
 * mitre with a big headlamp; the {@code beam} part is the lamp's light cone (transparent in the base texture,
 * a soft additive glow in the emissive one). "!" on the back of its stem. It sweeps the beam while it hunts,
 * charges leaning forward (DASH) and lies on its side when CRASHED (the renderer tips it over).
 * Geometry: tools/textures/specs/copper_bishop_miner.py (layergen.py writes createBodyLayer below).
 */
public class CopperBishopMinerModel extends MinerModel<MinerRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;
    private final ModelPart beam;

    public CopperBishopMinerModel(ModelPart root) {
        super(root);
        this.beam = this.helmet.getChild("beam");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py copper_bishop_miner; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -6.0F, -3.0F, -6.0F, 12, 3, 12, 36, 0)
                .addBox("base_ring", -5.0F, -5.0F, -5.0F, 10, 2, 10, 0, 18)
                .addBox("stem", -3.5F, -11.0F, -3.5F, 7, 6, 7, 88, 0),
                PartPose.ZERO);
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("stem_upper", -2.5F, -7.0F, -2.5F, 5, 7, 5, 64, 18)
                .addBox("collar", -4.5F, -9.0F, -4.5F, 9, 2, 9, 84, 18)
                .addBox("collar_top", -3.5F, -10.0F, -3.5F, 7, 1, 7, 0, 41),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("mitre_low", -3.0F, -3.0F, -3.0F, 6, 3, 6, 92, 30)
                .addBox("mitre_mid", -3.5F, -7.0F, -3.5F, 7, 4, 7, 0, 30),
                PartPose.offset(0.0F, -10.0F, 0.0F));
        PartDefinition helmetPart = headPart.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helmet_brim", -4.5F, -1.0F, -5.0F, 9, 1, 9, 28, 30)
                .addBox("helmet_dome", -3.5F, -4.0F, -3.5F, 7, 3, 7, 64, 30)
                .addBox("helmet_ridge", -1.0F, -5.0F, -3.0F, 2, 1, 6, 28, 41)
                .addBox("lamp_housing", -1.5F, -3.5F, -4.5F, 3, 3, 1, 114, 41)
                .addBox("lamp_lens", -1.0F, -3.0F, -5.0F, 2, 2, 1, 122, 41),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        PartDefinition beamPart = helmetPart.addOrReplaceChild("beam", CubeListBuilder.create()
                .addBox("beam_0", -1.5F, -1.5F, -4.0F, 3, 3, 4, 44, 41)
                .addBox("beam_1", -3.0F, -3.0F, -10.0F, 6, 6, 6, 40, 18)
                .addBox("beam_2", -5.0F, -5.0F, -18.0F, 10, 10, 8, 0, 0),
                PartPose.offsetAndRotation(0.0F, -2.0F, -5.0F, 0.1F, 0.0F, 0.0F));
        PartDefinition rightArmPart = upperPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_arm", -1.0F, -0.5F, -1.0F, 2, 7, 2, 116, 0)
                .addBox("r_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 116, 30)
                .addBox("r_fist", -1.5F, 5.5F, -1.5F, 3, 2, 3, 90, 41),
                PartPose.offsetAndRotation(-5.0F, -7.5F, 0.0F, 0.0F, 0.0F, 0.08F));
        PartDefinition leftArmPart = upperPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_arm", -1.0F, -0.5F, -1.0F, 2, 7, 2, 120, 18)
                .addBox("l_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 58, 41)
                .addBox("l_fist", -1.5F, 5.5F, -1.5F, 3, 2, 3, 102, 41),
                PartPose.offsetAndRotation(5.0F, -7.5F, 0.0F, 0.0F, 0.0F, -0.08F));
        PartDefinition pickaxePart = rightArmPart.addOrReplaceChild("pickaxe", CubeListBuilder.create()
                .addBox("pick_handle", -0.5F, -2.0F, -0.5F, 1, 13, 1, 84, 0)
                .addBox("pick_socket", -1.0F, 9.5F, -1.0F, 2, 2, 2, 0, 49)
                .addBox("pick_blade_f", -0.5F, 9.5F, -5.0F, 1, 2, 4, 70, 41)
                .addBox("pick_tip_f", -0.5F, 10.5F, -7.0F, 1, 1, 2, 8, 49)
                .addBox("pick_blade_b", -0.5F, 9.5F, 1.0F, 1, 2, 4, 80, 41)
                .addBox("pick_tip_b", -0.5F, 10.5F, 5.0F, 1, 1, 2, 14, 49),
                PartPose.offset(0.0F, 6.5F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    protected Gait gait() {
        return Gait.GLIDE;
    }

    @Override
    protected void animatePiece(MinerRenderState s, PieceAction action, float t) {
        super.animatePiece(s, action, t);
        float age = s.ageInTicks;
        this.beam.visible = s.beam > 0.01F;
        // the lamp sweeps slowly while it searches, steadies when it charges
        float sweep = action == PieceAction.DASH || action == PieceAction.WINDUP ? 0.0F : 1.0F;
        this.beam.yRot += Mth.sin(age * 0.05F + s.seed) * 0.12F * sweep;
        this.beam.xRot += Mth.sin(age * 0.037F + s.seed) * 0.05F * sweep;
        // the beam flickers in its length when the lamp is jolted
        if (action == PieceAction.STUNNED || action == PieceAction.CRASHED) {
            this.beam.zScale = 0.6F + 0.4F * Math.abs(Mth.sin(age * 1.7F));
        }
        if (action == PieceAction.WINDUP) {
            // spotted you: the hat tips up, the lamp locks on
            this.helmet.xRot -= 0.15F;
        }
    }
}
