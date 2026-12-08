package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.EbonyHenRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Ebony hen (hitbox 0.45 x 0.75): jet-black hen with an ivory crown-comb, pale beak and wattle. Babies use the
 * same model at half size with a bigger head (renderer scale).
 *
 * <p>Animations as the vanilla chicken (flap / flapSpeed drive the wings, legs from the limb swing) plus a
 * pecking head bob while walking, little idle pecks at the ground and a tail flick.
 * Geometry: tools/textures/specs/ebony_hen.py (layergen.py writes createBodyLayer below).
 */
public class EbonyHenModel extends EntityModel<EbonyHenRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 32;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public EbonyHenModel(ModelPart root) {
        super(root);
        ModelPart r = root.getChild("root");
        this.body = r.getChild("body");
        this.head = this.body.getChild("head");
        this.rightWing = this.body.getChild("right_wing");
        this.leftWing = this.body.getChild("left_wing");
        this.rightLeg = r.getChild("right_leg");
        this.leftLeg = r.getChild("left_leg");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py ebony_hen; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("torso", -3.0F, -3.0F, -4.0F, 6, 6, 8, 0, 0)
                .addBox("tail_feathers", -2.0F, -6.0F, 2.5F, 4, 4, 3, 14, 14),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        PartDefinition headPart = bodyPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("head", -2.0F, -6.0F, -2.0F, 4, 6, 3, 0, 14)
                .addBox("beak", -1.0F, -4.0F, -4.0F, 2, 1, 2, 0, 23)
                .addBox("wattle", -0.5F, -3.0F, -3.0F, 1, 2, 1, 8, 23)
                .addBox("comb_band", -1.5F, -7.0F, -1.5F, 3, 1, 2, 52, 14)
                .addBox("comb_r", -1.5F, -8.0F, -1.0F, 1, 1, 1, 16, 23)
                .addBox("comb_m", -0.5F, -9.0F, -1.0F, 1, 2, 1, 12, 23)
                .addBox("comb_l", 0.5F, -8.0F, -1.0F, 1, 1, 1, 20, 23),
                PartPose.offset(0.0F, -2.0F, -3.0F));
        PartDefinition rightWingPart = bodyPart.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .addBox("r_wing", -1.0F, 0.0F, -3.0F, 1, 4, 6, 28, 0),
                PartPose.offset(-3.0F, -2.0F, 0.0F));
        PartDefinition leftWingPart = bodyPart.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .addBox("l_wing", 0.0F, 0.0F, -3.0F, 1, 4, 6, 42, 0),
                PartPose.offset(3.0F, -2.0F, 0.0F));
        PartDefinition rightLegPart = rootPart.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .addBox("r_leg", -0.5F, 0.0F, -0.5F, 1, 3, 1, 56, 0)
                .addBox("r_foot", -1.5F, 3.0F, -2.5F, 3, 1, 3, 28, 14),
                PartPose.offset(-1.5F, -4.0F, 1.0F));
        PartDefinition leftLegPart = rootPart.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .addBox("l_leg", -0.5F, 0.0F, -0.5F, 1, 3, 1, 60, 0)
                .addBox("l_foot", -1.5F, 3.0F, -2.5F, 3, 1, 3, 40, 14),
                PartPose.offset(1.5F, -4.0F, 1.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(EbonyHenRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float flap = (Mth.sin(s.flap) + 1.0F) * s.flapSpeed;
        float speed = s.walkAnimationSpeed;
        float pos = s.walkAnimationPos;
        this.rightLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
        this.leftLeg.xRot = Mth.cos(pos * 0.6662F + Mth.PI) * 1.4F * speed;
        this.rightWing.zRot = flap;
        this.leftWing.zRot = -flap;
        this.head.xRot = s.xRot * DEG;
        this.head.yRot = s.yRot * DEG;
        // the hen's walk: head thrusts forward and back
        this.head.z -= Math.max(0.0F, Mth.sin(pos * 0.6662F * 2.0F)) * 0.9F * Math.min(1.0F, speed * 2.0F);
        // idle pecking
        float peck = Math.max(0.0F, Mth.sin(age * 0.045F) - 0.75F) * 4.0F * (1.0F - Math.min(1.0F, speed * 2.0F));
        this.head.xRot += peck * 0.9F;
        this.body.xRot += peck * 0.12F;
        this.body.y -= Math.abs(Mth.sin(pos * 0.6662F)) * 0.4F * speed;
        if (s.isBaby) {
            this.head.xScale = this.head.yScale = this.head.zScale = 1.5F;
        }
    }
}
