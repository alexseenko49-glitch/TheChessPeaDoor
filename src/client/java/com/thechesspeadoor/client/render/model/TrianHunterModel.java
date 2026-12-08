package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.TrianHunterRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;

/**
 * Trian hunter: gaunt four-legged stalker (hitbox 0.9 x 1.3), spined back, long jointed legs, whip tail with a
 * triangle tip, a green triangular mask with three triangle eyes for a face (emissive layer).
 *
 * <p>Animations: a low prowling diagonal gait (front-right with hind-left), shins folding back; idle: a slow
 * crouch-breath, the head scanning in small jerks, the tail tip twitching. {@code pounce}: the body stretches,
 * nose up while rising and down while falling, forelegs thrown forward with the claws spread, hind legs kicked back,
 * jaw wide open, tail straight out as a rudder.
 * Geometry: tools/textures/specs/trian_hunter.py (layergen.py writes createBodyLayer below).
 */
public class TrianHunterModel extends EntityModel<TrianHunterRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rf;
    private final ModelPart rfShin;
    private final ModelPart lf;
    private final ModelPart lfShin;
    private final ModelPart rh;
    private final ModelPart rhShin;
    private final ModelPart lh;
    private final ModelPart lhShin;
    private final ModelPart tail;
    private final ModelPart tailTip;

    public TrianHunterModel(ModelPart root) {
        super(root);
        this.body = root.getChild("root").getChild("body");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rf = this.body.getChild("right_front_leg");
        this.rfShin = this.rf.getChild("right_front_shin");
        this.lf = this.body.getChild("left_front_leg");
        this.lfShin = this.lf.getChild("left_front_shin");
        this.rh = this.body.getChild("right_hind_leg");
        this.rhShin = this.rh.getChild("right_hind_shin");
        this.lh = this.body.getChild("left_hind_leg");
        this.lhShin = this.lh.getChild("left_hind_shin");
        this.tail = this.body.getChild("tail");
        this.tailTip = this.tail.getChild("tail_tip");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py trian_hunter; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("chest", -3.5F, -4.0F, -8.0F, 7, 7, 8, 0, 0)
                .addBox("loin", -2.5F, -3.0F, 0.0F, 5, 5, 7, 0, 15)
                .addBox("spines", -0.5F, -6.0F, -7.0F, 1, 2, 13, 30, 0),
                PartPose.offset(0.0F, -13.0F, 0.0F));
        PartDefinition neckPart = bodyPart.addOrReplaceChild("neck", CubeListBuilder.create()
                .addBox("neck", -1.5F, -1.5F, -5.0F, 3, 3, 5, 40, 27),
                PartPose.offsetAndRotation(0.0F, -2.0F, -7.5F, -0.45F, 0.0F, 0.0F));
        PartDefinition headPart = neckPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -2.5F, -2.5F, -5.0F, 5, 5, 5, 24, 15)
                .addBox("mask", -3.5F, -4.5F, -5.6F, 7, 7, 1, 0, 37),
                PartPose.offsetAndRotation(0.0F, 0.0F, -4.5F, 0.45F, 0.0F, 0.0F));
        PartDefinition jawPart = headPart.addOrReplaceChild("jaw", CubeListBuilder.create()
                .addBox("jaw", -2.0F, 0.0F, -4.5F, 4, 1, 4, 16, 37),
                PartPose.offset(0.0F, 2.0F, -0.5F));
        PartDefinition rightFrontLegPart = bodyPart.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .addBox("rf_thigh", -1.0F, -1.0F, -1.0F, 2, 7, 2, 24, 27),
                PartPose.offset(-3.0F, 1.0F, -6.0F));
        PartDefinition rightFrontShinPart = rightFrontLegPart.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .addBox("rf_shin", -0.5F, 0.0F, -0.5F, 1, 5, 1, 58, 0)
                .addBox("rf_claw", -1.5F, 5.0F, -2.5F, 3, 1, 3, 52, 37),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        PartDefinition leftFrontLegPart = bodyPart.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .addBox("lf_thigh", -1.0F, -1.0F, -1.0F, 2, 7, 2, 32, 27),
                PartPose.offset(3.0F, 1.0F, -6.0F));
        PartDefinition leftFrontShinPart = leftFrontLegPart.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .addBox("lf_shin", -0.5F, 0.0F, -0.5F, 1, 5, 1, 56, 27)
                .addBox("lf_claw", -1.5F, 5.0F, -2.5F, 3, 1, 3, 0, 45),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        PartDefinition rightHindLegPart = bodyPart.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .addBox("rh_thigh", -1.5F, -1.0F, -1.5F, 3, 7, 3, 0, 27),
                PartPose.offset(-2.5F, 0.0F, 5.0F));
        PartDefinition rightHindShinPart = rightHindLegPart.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .addBox("rh_shin", -0.5F, 0.0F, -0.5F, 1, 4, 1, 60, 27)
                .addBox("rh_claw", -1.5F, 4.0F, -2.5F, 3, 1, 3, 12, 45),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        PartDefinition leftHindLegPart = bodyPart.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .addBox("lh_thigh", -1.5F, -1.0F, -1.5F, 3, 7, 3, 12, 27),
                PartPose.offset(2.5F, 0.0F, 5.0F));
        PartDefinition leftHindShinPart = leftHindLegPart.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .addBox("lh_shin", -0.5F, 0.0F, -0.5F, 1, 4, 1, 48, 37)
                .addBox("lh_claw", -1.5F, 4.0F, -2.5F, 3, 1, 3, 24, 45),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        PartDefinition tailPart = bodyPart.addOrReplaceChild("tail", CubeListBuilder.create()
                .addBox("tail", -0.5F, -0.5F, 0.0F, 1, 1, 9, 44, 15),
                PartPose.offsetAndRotation(0.0F, -2.0F, 6.5F, 0.35F, 0.0F, 0.0F));
        PartDefinition tailTipPart = tailPart.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .addBox("tail_tip", -2.0F, -0.5F, 0.0F, 4, 1, 4, 32, 37),
                PartPose.offset(0.0F, 0.0F, 9.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(TrianHunterRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
        float pos = s.walkAnimationPos * 0.9F;
        float p = s.pounce;
        float idle = 1.0F - Math.max(speed, p);

        // diagonal gait, shins folding on the back swing
        float a = Mth.cos(pos);
        float b = Mth.cos(pos + Mth.PI);
        this.rf.xRot += a * 0.75F * speed;
        this.lh.xRot += a * 0.65F * speed;
        this.lf.xRot += b * 0.75F * speed;
        this.rh.xRot += b * 0.65F * speed;
        this.rfShin.xRot += Math.max(0.0F, Mth.sin(pos)) * 0.7F * speed;
        this.lfShin.xRot += Math.max(0.0F, Mth.sin(pos + Mth.PI)) * 0.7F * speed;
        this.rhShin.xRot -= Math.max(0.0F, Mth.sin(pos + Mth.PI)) * 0.5F * speed;
        this.lhShin.xRot -= Math.max(0.0F, Mth.sin(pos)) * 0.5F * speed;
        this.body.y += Mth.abs(Mth.sin(pos)) * -0.8F * speed;
        this.body.zRot += Mth.sin(pos) * 0.04F * speed;

        // idle: crouched breathing, scanning head, twitching tail
        float breath = Mth.sin(age * 0.08F);
        this.body.y += (1.0F + breath * 0.3F) * idle;
        this.rf.xRot -= 0.12F * idle;
        this.lf.xRot -= 0.12F * idle;
        this.rfShin.xRot += 0.25F * idle;
        this.lfShin.xRot += 0.25F * idle;
        this.rh.xRot -= 0.15F * idle;
        this.lh.xRot -= 0.15F * idle;
        this.rhShin.xRot += 0.15F * idle;
        this.lhShin.xRot += 0.15F * idle;

        // look: the neck takes part of the turn, the head the rest (in small jerky steps when idle)
        float yaw = Mth.clamp(s.yRot, -70.0F, 70.0F) * DEG;
        float pitch = Mth.clamp(s.xRot, -40.0F, 40.0F) * DEG;
        float scan = (float) Math.floor(noise(age * 0.03F, 7.0F) * 4.0F) / 4.0F * 0.5F * idle;
        this.neck.yRot += yaw * 0.4F;
        this.head.yRot += yaw * 0.6F + scan;
        this.head.xRot += pitch * 0.7F;
        this.jaw.xRot += Math.max(0.0F, Mth.sin(age * 0.05F) - 0.85F) * 2.0F;

        this.tail.yRot += Mth.sin(age * 0.07F) * 0.25F + Mth.sin(pos * 0.5F) * 0.2F * speed;
        this.tail.xRot += breath * 0.05F - 0.15F * speed;
        this.tailTip.yRot += Mth.sin(age * 0.23F) * 0.35F;

        if (p > 0.0F) {
            float tilt = Mth.clamp(-s.verticalSpeed * 1.5F, -0.5F, 0.45F);
            this.body.xRot += (tilt - 0.15F) * p;
            this.body.y -= 2.0F * p;
            this.rf.xRot = Mth.lerp(p, this.rf.xRot, -1.35F);
            this.lf.xRot = Mth.lerp(p, this.lf.xRot, -1.25F);
            this.rfShin.xRot = Mth.lerp(p, this.rfShin.xRot, -0.3F);
            this.lfShin.xRot = Mth.lerp(p, this.lfShin.xRot, -0.3F);
            this.rf.zRot += 0.2F * p;
            this.lf.zRot -= 0.2F * p;
            this.rh.xRot = Mth.lerp(p, this.rh.xRot, 1.05F);
            this.lh.xRot = Mth.lerp(p, this.lh.xRot, 1.15F);
            this.rhShin.xRot = Mth.lerp(p, this.rhShin.xRot, 0.5F);
            this.lhShin.xRot = Mth.lerp(p, this.lhShin.xRot, 0.5F);
            this.jaw.xRot = Mth.lerp(p, this.jaw.xRot, 0.85F);
            this.head.xRot -= 0.25F * p;
            this.tail.xRot = Mth.lerp(p, this.tail.xRot, -0.1F);
            this.tail.yRot *= 1.0F - p;
        }
    }
}
