package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.ChessSpiderRenderState;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Chess Spider (hitbox 1.0 x 0.5): a black rook lying on its side (battlements = face, two tiny glossy eyes
 * between them) on eight legs made of ivory bishops, two per leg joined at the knee.
 *
 * <p>Gait: alternating tetrapod (legs L0 R1 L2 R3 vs R0 L1 R2 L3): the swinging group lifts its femurs and
 * reaches forward while the planted group pushes back; the body sways and bobs a little. Scared: every leg
 * curls up over the body, trembling, the body hunkers down. Dropping: legs splayed straight out, slowly
 * pedalling. Idle: the face twitches and a leg taps now and then.
 * Geometry: tools/textures/specs/chess_spider.py (layergen.py writes createBodyLayer below).
 */
public class ChessSpiderModel extends EntityModel<ChessSpiderRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart[] legs = new ModelPart[8];
    private final ModelPart[] shins = new ModelPart[8];

    public ChessSpiderModel(ModelPart root) {
        super(root);
        Function<String, ModelPart> part = root.createPartLookup();
        this.body = part.apply("body");
        this.head = part.apply("head");
        for (int i = 0; i < 4; i++) {
            this.legs[i] = part.apply("left_leg_" + i);
            this.shins[i] = part.apply("left_shin_" + i);
            this.legs[4 + i] = part.apply("right_leg_" + i);
            this.shins[4 + i] = part.apply("right_shin_" + i);
        }
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py chess_spider; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("tower", -2.5F, -2.5F, -4.0F, 5, 5, 9, 0, 0)
                .addBox("flare", -3.5F, -3.5F, -6.0F, 7, 7, 2, 48, 0)
                .addBox("base_ring", -3.5F, -3.5F, 5.0F, 7, 7, 1, 66, 0)
                .addBox("base", -4.0F, -4.0F, 6.0F, 8, 8, 2, 28, 0),
                PartPose.offset(0.0F, -5.0F, 0.0F));
        PartDefinition headPart = bodyPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("merlon_0", -3.5F, -3.5F, -2.0F, 2, 2, 2, 40, 14)
                .addBox("merlon_1", 1.5F, -3.5F, -2.0F, 2, 2, 2, 48, 14)
                .addBox("merlon_2", -3.5F, 1.5F, -2.0F, 2, 2, 2, 56, 14)
                .addBox("merlon_3", 1.5F, 1.5F, -2.0F, 2, 2, 2, 64, 14)
                .addBox("eye_r", -2.5F, -1.0F, -1.0F, 2, 2, 1, 98, 24)
                .addBox("eye_l", 0.5F, -1.0F, -1.0F, 2, 2, 1, 104, 24),
                PartPose.offset(0.0F, 0.0F, -6.0F));
        PartDefinition leftLeg0Part = bodyPart.addOrReplaceChild("left_leg_0", CubeListBuilder.create()
                .addBox("l0_f_base", 0.0F, -1.5F, -1.5F, 2, 3, 3, 82, 0)
                .addBox("l0_f_stem", 2.0F, -0.5F, -0.5F, 2, 1, 1, 48, 28)
                .addBox("l0_f_collar", 4.0F, -1.0F, -1.0F, 1, 2, 2, 122, 0)
                .addBox("l0_f_mitre", 5.0F, -1.0F, -1.0F, 2, 2, 2, 72, 14)
                .addBox("l0_f_knob", 7.0F, -0.5F, -0.5F, 1, 1, 1, 96, 28),
                PartPose.offsetAndRotation(2.5F, 0.5F, -3.0F, 0.0F, 0.6F, -0.65F));
        PartDefinition leftShin0Part = leftLeg0Part.addOrReplaceChild("left_shin_0", CubeListBuilder.create()
                .addBox("l0_t_base", 0.0F, -1.0F, -1.0F, 2, 2, 2, 80, 14)
                .addBox("l0_t_stem", 2.0F, -0.5F, -0.5F, 3, 1, 1, 110, 24)
                .addBox("l0_t_collar", 5.0F, -1.0F, -1.0F, 1, 2, 2, 8, 24)
                .addBox("l0_t_mitre", 6.0F, -1.0F, -1.0F, 2, 2, 2, 88, 14)
                .addBox("l0_t_knob", 8.0F, -0.5F, -0.5F, 1, 1, 1, 100, 28),
                PartPose.offsetAndRotation(8.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.05F));
        PartDefinition leftLeg1Part = bodyPart.addOrReplaceChild("left_leg_1", CubeListBuilder.create()
                .addBox("l1_f_base", 0.0F, -1.5F, -1.5F, 2, 3, 3, 92, 0)
                .addBox("l1_f_stem", 2.0F, -0.5F, -0.5F, 2, 1, 1, 54, 28)
                .addBox("l1_f_collar", 4.0F, -1.0F, -1.0F, 1, 2, 2, 14, 24)
                .addBox("l1_f_mitre", 5.0F, -1.0F, -1.0F, 2, 2, 2, 96, 14)
                .addBox("l1_f_knob", 7.0F, -0.5F, -0.5F, 1, 1, 1, 104, 28),
                PartPose.offsetAndRotation(2.5F, 0.5F, -1.0F, 0.0F, 0.2F, -0.65F));
        PartDefinition leftShin1Part = leftLeg1Part.addOrReplaceChild("left_shin_1", CubeListBuilder.create()
                .addBox("l1_t_base", 0.0F, -1.0F, -1.0F, 2, 2, 2, 104, 14)
                .addBox("l1_t_stem", 2.0F, -0.5F, -0.5F, 3, 1, 1, 118, 24)
                .addBox("l1_t_collar", 5.0F, -1.0F, -1.0F, 1, 2, 2, 20, 24)
                .addBox("l1_t_mitre", 6.0F, -1.0F, -1.0F, 2, 2, 2, 112, 14)
                .addBox("l1_t_knob", 8.0F, -0.5F, -0.5F, 1, 1, 1, 108, 28),
                PartPose.offsetAndRotation(8.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.05F));
        PartDefinition leftLeg2Part = bodyPart.addOrReplaceChild("left_leg_2", CubeListBuilder.create()
                .addBox("l2_f_base", 0.0F, -1.5F, -1.5F, 2, 3, 3, 102, 0)
                .addBox("l2_f_stem", 2.0F, -0.5F, -0.5F, 2, 1, 1, 60, 28)
                .addBox("l2_f_collar", 4.0F, -1.0F, -1.0F, 1, 2, 2, 26, 24)
                .addBox("l2_f_mitre", 5.0F, -1.0F, -1.0F, 2, 2, 2, 120, 14)
                .addBox("l2_f_knob", 7.0F, -0.5F, -0.5F, 1, 1, 1, 112, 28),
                PartPose.offsetAndRotation(2.5F, 0.5F, 1.0F, 0.0F, -0.2F, -0.65F));
        PartDefinition leftShin2Part = leftLeg2Part.addOrReplaceChild("left_shin_2", CubeListBuilder.create()
                .addBox("l2_t_base", 0.0F, -1.0F, -1.0F, 2, 2, 2, 0, 20)
                .addBox("l2_t_stem", 2.0F, -0.5F, -0.5F, 3, 1, 1, 0, 28)
                .addBox("l2_t_collar", 5.0F, -1.0F, -1.0F, 1, 2, 2, 32, 24)
                .addBox("l2_t_mitre", 6.0F, -1.0F, -1.0F, 2, 2, 2, 8, 20)
                .addBox("l2_t_knob", 8.0F, -0.5F, -0.5F, 1, 1, 1, 116, 28),
                PartPose.offsetAndRotation(8.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.05F));
        PartDefinition leftLeg3Part = bodyPart.addOrReplaceChild("left_leg_3", CubeListBuilder.create()
                .addBox("l3_f_base", 0.0F, -1.5F, -1.5F, 2, 3, 3, 112, 0)
                .addBox("l3_f_stem", 2.0F, -0.5F, -0.5F, 2, 1, 1, 66, 28)
                .addBox("l3_f_collar", 4.0F, -1.0F, -1.0F, 1, 2, 2, 38, 24)
                .addBox("l3_f_mitre", 5.0F, -1.0F, -1.0F, 2, 2, 2, 16, 20)
                .addBox("l3_f_knob", 7.0F, -0.5F, -0.5F, 1, 1, 1, 120, 28),
                PartPose.offsetAndRotation(2.5F, 0.5F, 3.0F, 0.0F, -0.6F, -0.65F));
        PartDefinition leftShin3Part = leftLeg3Part.addOrReplaceChild("left_shin_3", CubeListBuilder.create()
                .addBox("l3_t_base", 0.0F, -1.0F, -1.0F, 2, 2, 2, 24, 20)
                .addBox("l3_t_stem", 2.0F, -0.5F, -0.5F, 3, 1, 1, 8, 28)
                .addBox("l3_t_collar", 5.0F, -1.0F, -1.0F, 1, 2, 2, 44, 24)
                .addBox("l3_t_mitre", 6.0F, -1.0F, -1.0F, 2, 2, 2, 32, 20)
                .addBox("l3_t_knob", 8.0F, -0.5F, -0.5F, 1, 1, 1, 124, 28),
                PartPose.offsetAndRotation(8.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.05F));
        PartDefinition rightLeg0Part = bodyPart.addOrReplaceChild("right_leg_0", CubeListBuilder.create()
                .addBox("r0_f_base", -2.0F, -1.5F, -1.5F, 2, 3, 3, 0, 14)
                .addBox("r0_f_stem", -4.0F, -0.5F, -0.5F, 2, 1, 1, 72, 28)
                .addBox("r0_f_collar", -5.0F, -1.0F, -1.0F, 1, 2, 2, 50, 24)
                .addBox("r0_f_mitre", -7.0F, -1.0F, -1.0F, 2, 2, 2, 40, 20)
                .addBox("r0_f_knob", -8.0F, -0.5F, -0.5F, 1, 1, 1, 0, 30),
                PartPose.offsetAndRotation(-2.5F, 0.5F, -3.0F, 0.0F, -0.6F, 0.65F));
        PartDefinition rightShin0Part = rightLeg0Part.addOrReplaceChild("right_shin_0", CubeListBuilder.create()
                .addBox("r0_t_base", -2.0F, -1.0F, -1.0F, 2, 2, 2, 48, 20)
                .addBox("r0_t_stem", -5.0F, -0.5F, -0.5F, 3, 1, 1, 16, 28)
                .addBox("r0_t_collar", -6.0F, -1.0F, -1.0F, 1, 2, 2, 56, 24)
                .addBox("r0_t_mitre", -8.0F, -1.0F, -1.0F, 2, 2, 2, 56, 20)
                .addBox("r0_t_knob", -9.0F, -0.5F, -0.5F, 1, 1, 1, 4, 30),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 0.0F, 0.0F, 0.0F, -2.05F));
        PartDefinition rightLeg1Part = bodyPart.addOrReplaceChild("right_leg_1", CubeListBuilder.create()
                .addBox("r1_f_base", -2.0F, -1.5F, -1.5F, 2, 3, 3, 10, 14)
                .addBox("r1_f_stem", -4.0F, -0.5F, -0.5F, 2, 1, 1, 78, 28)
                .addBox("r1_f_collar", -5.0F, -1.0F, -1.0F, 1, 2, 2, 62, 24)
                .addBox("r1_f_mitre", -7.0F, -1.0F, -1.0F, 2, 2, 2, 64, 20)
                .addBox("r1_f_knob", -8.0F, -0.5F, -0.5F, 1, 1, 1, 8, 30),
                PartPose.offsetAndRotation(-2.5F, 0.5F, -1.0F, 0.0F, -0.2F, 0.65F));
        PartDefinition rightShin1Part = rightLeg1Part.addOrReplaceChild("right_shin_1", CubeListBuilder.create()
                .addBox("r1_t_base", -2.0F, -1.0F, -1.0F, 2, 2, 2, 72, 20)
                .addBox("r1_t_stem", -5.0F, -0.5F, -0.5F, 3, 1, 1, 24, 28)
                .addBox("r1_t_collar", -6.0F, -1.0F, -1.0F, 1, 2, 2, 68, 24)
                .addBox("r1_t_mitre", -8.0F, -1.0F, -1.0F, 2, 2, 2, 80, 20)
                .addBox("r1_t_knob", -9.0F, -0.5F, -0.5F, 1, 1, 1, 12, 30),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 0.0F, 0.0F, 0.0F, -2.05F));
        PartDefinition rightLeg2Part = bodyPart.addOrReplaceChild("right_leg_2", CubeListBuilder.create()
                .addBox("r2_f_base", -2.0F, -1.5F, -1.5F, 2, 3, 3, 20, 14)
                .addBox("r2_f_stem", -4.0F, -0.5F, -0.5F, 2, 1, 1, 84, 28)
                .addBox("r2_f_collar", -5.0F, -1.0F, -1.0F, 1, 2, 2, 74, 24)
                .addBox("r2_f_mitre", -7.0F, -1.0F, -1.0F, 2, 2, 2, 88, 20)
                .addBox("r2_f_knob", -8.0F, -0.5F, -0.5F, 1, 1, 1, 16, 30),
                PartPose.offsetAndRotation(-2.5F, 0.5F, 1.0F, 0.0F, 0.2F, 0.65F));
        PartDefinition rightShin2Part = rightLeg2Part.addOrReplaceChild("right_shin_2", CubeListBuilder.create()
                .addBox("r2_t_base", -2.0F, -1.0F, -1.0F, 2, 2, 2, 96, 20)
                .addBox("r2_t_stem", -5.0F, -0.5F, -0.5F, 3, 1, 1, 32, 28)
                .addBox("r2_t_collar", -6.0F, -1.0F, -1.0F, 1, 2, 2, 80, 24)
                .addBox("r2_t_mitre", -8.0F, -1.0F, -1.0F, 2, 2, 2, 104, 20)
                .addBox("r2_t_knob", -9.0F, -0.5F, -0.5F, 1, 1, 1, 20, 30),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 0.0F, 0.0F, 0.0F, -2.05F));
        PartDefinition rightLeg3Part = bodyPart.addOrReplaceChild("right_leg_3", CubeListBuilder.create()
                .addBox("r3_f_base", -2.0F, -1.5F, -1.5F, 2, 3, 3, 30, 14)
                .addBox("r3_f_stem", -4.0F, -0.5F, -0.5F, 2, 1, 1, 90, 28)
                .addBox("r3_f_collar", -5.0F, -1.0F, -1.0F, 1, 2, 2, 86, 24)
                .addBox("r3_f_mitre", -7.0F, -1.0F, -1.0F, 2, 2, 2, 112, 20)
                .addBox("r3_f_knob", -8.0F, -0.5F, -0.5F, 1, 1, 1, 24, 30),
                PartPose.offsetAndRotation(-2.5F, 0.5F, 3.0F, 0.0F, 0.6F, 0.65F));
        PartDefinition rightShin3Part = rightLeg3Part.addOrReplaceChild("right_shin_3", CubeListBuilder.create()
                .addBox("r3_t_base", -2.0F, -1.0F, -1.0F, 2, 2, 2, 120, 20)
                .addBox("r3_t_stem", -5.0F, -0.5F, -0.5F, 3, 1, 1, 40, 28)
                .addBox("r3_t_collar", -6.0F, -1.0F, -1.0F, 1, 2, 2, 92, 24)
                .addBox("r3_t_mitre", -8.0F, -1.0F, -1.0F, 2, 2, 2, 0, 24)
                .addBox("r3_t_knob", -9.0F, -0.5F, -0.5F, 1, 1, 1, 28, 30),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 0.0F, 0.0F, 0.0F, -2.05F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(ChessSpiderRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
        float pos = s.walkAnimationPos * 1.3F;
        float calm = (1.0F - s.scared) * (1.0F - s.dropping);

        for (int k = 0; k < 8; k++) {
            int i = k % 4;
            boolean left = k < 4;
            float side = left ? 1.0F : -1.0F;
            // tetrapod groups: (L0, R1, L2, R3) and (R0, L1, R2, L3)
            float group = ((i + (left ? 0 : 1)) % 2 == 0) ? 0.0F : Mth.PI;
            float ph = pos + group;
            float swing = Mth.sin(ph);
            float lift = Math.max(0.0F, Mth.cos(ph));
            ModelPart leg = this.legs[k];
            ModelPart shin = this.shins[k];
            // walking: swing forward/back (yaw), lift while swinging forward
            leg.yRot += swing * 0.35F * speed * calm * side;
            leg.zRot -= lift * 0.35F * speed * calm * side;
            shin.zRot -= lift * 0.25F * speed * calm * side;
            // idle: a slow breathing of the legs and an occasional tap
            float tap = (age + s.seed * 3.0F + k * 37.0F) % 120.0F;
            if (tap < 8.0F) {
                float t = Mth.sin(tap / 8.0F * Mth.PI) * (1.0F - speed) * calm;
                leg.zRot -= 0.25F * t * side;
                shin.zRot += 0.2F * t * side;
            }
            leg.zRot += Mth.sin(age * 0.06F + k) * 0.02F * side;
            // scared: legs fold up over the back, trembling
            float sc = s.scared;
            float tremble = Mth.sin(age * 3.1F + k * 1.7F) * 0.05F * sc;
            leg.zRot -= (0.85F + tremble) * sc * side;
            shin.zRot += 0.95F * sc * side;
            leg.yRot -= (i - 1.5F) * 0.15F * sc * side;
            // dropping: splayed straight out, pedalling slowly
            float dr = s.dropping;
            leg.zRot += 0.55F * dr * side;
            shin.zRot -= (1.25F + Mth.sin(age * 0.4F + k) * 0.15F) * dr * side;
            leg.yRot += Mth.sin(age * 0.3F + k * 0.8F) * 0.12F * dr;
        }
        // body: sway with the gait, hunker when scared, bob
        this.body.y += Math.abs(Mth.sin(pos)) * 0.5F * speed * calm + 1.6F * s.scared;
        this.body.zRot += Mth.sin(pos) * 0.05F * speed * calm;
        this.body.xRot += 0.06F * speed * calm;
        // the face: looks around, twitches, shivers when scared
        this.head.yRot += Mth.clamp(s.yRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.3F;
        float tw = (age + s.seed) % 70.0F;
        if (tw < 3.0F) {
            this.head.zRot += Mth.sin(tw / 3.0F * Mth.PI) * 0.12F;
        }
        this.head.zRot += Mth.sin(age * 2.9F) * 0.04F * s.scared;
    }
}
