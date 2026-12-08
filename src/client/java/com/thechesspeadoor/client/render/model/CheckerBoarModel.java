package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.CheckerBoarRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Checker boar (hitbox 0.95 x 0.9): stocky body with a black/ivory checkerboard hide, a bristle crest, broad
 * snout and two crenellated tusks. Babies use the same model at half size with a bigger head (renderer scale).
 *
 * <p>Animations: trotting quadruped legs, body bob and roll, the head nodding with the step and rooting about when
 * idle, ears flicking, tail swishing; {@code charge} (aggressive): head lowered, tusks forward, body pitched into
 * the charge, faster scrabbling legs.
 * Geometry: tools/textures/specs/checker_boar.py (layergen.py writes createBodyLayer below).
 */
public class CheckerBoarModel extends EntityModel<CheckerBoarRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rf;
    private final ModelPart lf;
    private final ModelPart rh;
    private final ModelPart lh;
    private final ModelPart tail;

    public CheckerBoarModel(ModelPart root) {
        super(root);
        this.body = root.getChild("root").getChild("body");
        this.head = this.body.getChild("head");
        this.rf = this.body.getChild("right_front_leg");
        this.lf = this.body.getChild("left_front_leg");
        this.rh = this.body.getChild("right_hind_leg");
        this.lh = this.body.getChild("left_hind_leg");
        this.tail = this.body.getChild("tail");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py checker_boar; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("torso", -5.0F, -3.0F, -8.0F, 10, 8, 16, 0, 0)
                .addBox("bristles", -1.5F, -5.0F, -7.0F, 3, 2, 13, 0, 24),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        PartDefinition headPart = bodyPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -4.0F, -5.0F, -6.0F, 8, 7, 6, 32, 24)
                .addBox("snout", -2.5F, -1.0F, -9.0F, 5, 3, 3, 36, 39)
                .addBox("tusk_r", -3.5F, -2.0F, -8.0F, 1, 3, 1, 0, 48)
                .addBox("tusk_l", 2.5F, -2.0F, -8.0F, 1, 3, 1, 4, 48)
                .addBox("ear_r", -5.0F, -6.0F, -2.0F, 2, 3, 1, 52, 39)
                .addBox("ear_l", 3.0F, -6.0F, -2.0F, 2, 3, 1, 58, 39),
                PartPose.offset(0.0F, 1.0F, -8.0F));
        PartDefinition rightFrontLegPart = bodyPart.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .addBox("rf_leg", -1.5F, 0.0F, -1.5F, 3, 6, 3, 52, 0),
                PartPose.offset(-3.0F, 5.0F, -5.0F));
        PartDefinition leftFrontLegPart = bodyPart.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .addBox("lf_leg", -1.5F, 0.0F, -1.5F, 3, 6, 3, 0, 39),
                PartPose.offset(3.0F, 5.0F, -5.0F));
        PartDefinition rightHindLegPart = bodyPart.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .addBox("rh_leg", -1.5F, 0.0F, -1.5F, 3, 6, 3, 12, 39),
                PartPose.offset(-3.0F, 5.0F, 5.5F));
        PartDefinition leftHindLegPart = bodyPart.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .addBox("lh_leg", -1.5F, 0.0F, -1.5F, 3, 6, 3, 24, 39),
                PartPose.offset(3.0F, 5.0F, 5.5F));
        PartDefinition tailPart = bodyPart.addOrReplaceChild("tail", CubeListBuilder.create()
                .addBox("tail", -0.5F, 0.0F, 0.0F, 1, 5, 1, 60, 24),
                PartPose.offsetAndRotation(0.0F, -2.0F, 8.0F, 0.5F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(CheckerBoarRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);
        float pos = s.walkAnimationPos;
        float c = s.charge;
        float gait = pos * (0.6662F + 0.25F * c);
        float a = Mth.cos(gait) * 1.1F * speed;
        this.rf.xRot = a;
        this.lh.xRot = a;
        this.lf.xRot = -a;
        this.rh.xRot = -a;
        this.body.y -= Math.abs(Mth.sin(gait)) * 0.9F * speed;
        this.body.zRot = Mth.sin(gait) * 0.04F * speed;
        this.body.xRot = 0.12F * c;
        this.head.xRot = Mth.clamp(s.xRot, -30.0F, 30.0F) * DEG + Mth.sin(gait * 2.0F) * 0.06F * speed;
        this.head.yRot = Mth.clamp(s.yRot, -45.0F, 45.0F) * DEG;
        // rooting about when standing
        float idle = 1.0F - speed;
        float root = Math.max(0.0F, Mth.sin(age * 0.04F) - 0.3F);
        this.head.xRot += root * 0.7F * idle;
        this.head.yRot += Mth.sin(age * 0.3F) * 0.08F * root * idle;
        // charge: head down, tusks forward
        this.head.xRot += 0.45F * c;
        this.head.y += 1.0F * c;
        this.tail.zRot = Mth.sin(age * 0.35F) * 0.4F;
        this.tail.xRot += -0.3F * speed;
        if (s.isBaby) {
            this.head.xScale = this.head.yScale = this.head.zScale = 1.45F;
            this.head.z -= 1.0F;
        }
    }
}
