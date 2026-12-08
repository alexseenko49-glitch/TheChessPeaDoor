package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.BlackSentinelRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Black sentinel: 40 px tall (hitbox 1.1 x 2.4). Black-lacquered plate armour, a crenellated rook helm with a
 * glowing visor slit, a tower shield on the left arm and a spiked flail in the right fist.
 *
 * <p>Animations: heavy stomping walk (legs, counter-swinging flail arm, the flail ball swinging on its chain, which
 * always hangs from the handle under gravity), breathing idle; {@code shield} (isShielding) brings the tower shield
 * round in front of the body and crouches behind it; WINDUP raises the flail overhead and whirls the ball; DASH is
 * the shield bash (lunge, shield thrust forward); STUNNED staggers; the vanilla attack swing chops the flail down.
 * Geometry: tools/textures/specs/black_sentinel.py (layergen.py writes createBodyLayer below).
 */
public class BlackSentinelModel extends EntityModel<BlackSentinelRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart flail;
    private final ModelPart chain;
    private final ModelPart ball;
    private final ModelPart shield;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public BlackSentinelModel(ModelPart root) {
        super(root);
        ModelPart r = root.getChild("root");
        this.body = r.getChild("body");
        this.torso = this.body.getChild("torso");
        this.head = this.torso.getChild("head");
        this.rightArm = this.torso.getChild("right_arm");
        this.leftArm = this.torso.getChild("left_arm");
        this.flail = this.rightArm.getChild("flail");
        this.chain = this.flail.getChild("chain");
        this.ball = this.chain.getChild("ball");
        this.shield = this.leftArm.getChild("shield");
        this.rightLeg = r.getChild("right_leg");
        this.leftLeg = r.getChild("left_leg");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py black_sentinel; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("pelvis", -5.0F, -2.0F, -3.0F, 10, 4, 6, 58, 52)
                .addBox("fauld", -5.5F, 1.0F, -3.5F, 11, 4, 7, 0, 52),
                PartPose.offset(0.0F, -14.0F, 0.0F));
        PartDefinition torsoPart = bodyPart.addOrReplaceChild("torso", CubeListBuilder.create()
                .addBox("chest", -6.0F, -12.0F, -3.5F, 12, 12, 7, 30, 0)
                .addBox("breastplate", -5.0F, -11.0F, -4.5F, 10, 8, 1, 26, 63)
                .addBox("gorget", -4.0F, -14.0F, -3.0F, 8, 2, 6, 68, 63),
                PartPose.offset(0.0F, -2.0F, 0.0F));
        PartDefinition headPart = torsoPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("helm", -4.0F, -8.0F, -4.0F, 8, 8, 8, 68, 0)
                .addBox("merlon_a", -4.5F, -10.0F, -4.5F, 3, 2, 3, 0, 73)
                .addBox("merlon_b", 1.5F, -10.0F, -4.5F, 3, 2, 3, 12, 73)
                .addBox("merlon_c", -4.5F, -10.0F, 1.5F, 3, 2, 3, 24, 73)
                .addBox("merlon_d", 1.5F, -10.0F, 1.5F, 3, 2, 3, 36, 73),
                PartPose.offset(0.0F, -14.0F, 0.0F));
        PartDefinition rightArmPart = torsoPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_pauldron", -3.5F, -3.0F, -4.0F, 6, 5, 8, 20, 36)
                .addBox("r_arm", -2.0F, 0.0F, -2.0F, 4, 9, 4, 76, 36)
                .addBox("r_gauntlet", -2.5F, 7.0F, -2.5F, 5, 4, 5, 108, 36),
                PartPose.offset(-7.5F, -10.0F, 0.0F));
        PartDefinition flailPart = rightArmPart.addOrReplaceChild("flail", CubeListBuilder.create()
                .addBox("flail_handle", -0.5F, -0.5F, -8.0F, 1, 1, 10, 36, 52),
                PartPose.offset(0.0F, 9.5F, 0.0F));
        PartDefinition chainPart = flailPart.addOrReplaceChild("chain", CubeListBuilder.create()
                .addBox("chain_link", -0.5F, 0.0F, -0.5F, 1, 6, 1, 120, 0),
                PartPose.offset(0.0F, 0.0F, -7.5F));
        PartDefinition ballPart = chainPart.addOrReplaceChild("ball", CubeListBuilder.create()
                .addBox("ball_core", -2.0F, 0.0F, -2.0F, 4, 4, 4, 96, 63)
                .addBox("spike_x", -3.0F, 1.5F, -0.5F, 6, 1, 1, 48, 73)
                .addBox("spike_z", -0.5F, 1.5F, -3.0F, 1, 1, 6, 112, 63)
                .addBox("spike_y", -0.5F, 4.0F, -0.5F, 1, 1, 1, 124, 0),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        PartDefinition leftArmPart = torsoPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_pauldron", -2.5F, -3.0F, -4.0F, 6, 5, 8, 48, 36)
                .addBox("l_arm", -2.0F, 0.0F, -2.0F, 4, 9, 4, 92, 36)
                .addBox("l_gauntlet", -2.5F, 7.0F, -2.5F, 5, 4, 5, 48, 63),
                PartPose.offset(7.5F, -10.0F, 0.0F));
        PartDefinition shieldPart = leftArmPart.addOrReplaceChild("shield", CubeListBuilder.create()
                .addBox("shield_plate", 0.0F, -11.0F, -7.0F, 1, 22, 14, 0, 0)
                .addBox("shield_boss", 1.0F, -2.0F, -2.0F, 1, 4, 4, 116, 52),
                PartPose.offset(3.0F, 6.0F, 0.0F));
        PartDefinition rightLegPart = rootPart.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .addBox("r_leg", -2.5F, 0.0F, -2.5F, 5, 11, 5, 100, 0)
                .addBox("r_sabaton", -3.0F, 11.0F, -4.0F, 6, 3, 7, 90, 52),
                PartPose.offset(-2.8F, -14.0F, 0.0F));
        PartDefinition leftLegPart = rootPart.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .addBox("l_leg", -2.5F, 0.0F, -2.5F, 5, 11, 5, 0, 36)
                .addBox("l_sabaton", -3.0F, 11.0F, -4.0F, 6, 3, 7, 0, 63),
                PartPose.offset(2.8F, -14.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(BlackSentinelRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float t = s.actionTime;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);
        float pos = s.walkAnimationPos;

        // heavy stomp
        float step = Mth.cos(pos * 0.6662F);
        this.rightLeg.xRot = step * 0.9F * speed;
        this.leftLeg.xRot = -step * 0.9F * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.6662F)) * -1.2F * speed;
        this.body.zRot = Mth.sin(pos * 0.3331F) * 0.05F * speed;
        this.torso.yRot = step * 0.08F * speed;
        this.rightArm.xRot = -step * 0.55F * speed;
        this.leftArm.xRot = step * 0.25F * speed;
        // breathing
        float breath = Mth.sin(age * 0.07F + s.seed);
        this.torso.xRot += breath * 0.015F;
        this.rightArm.zRot += 0.06F + breath * 0.02F;
        this.leftArm.zRot -= 0.05F + breath * 0.02F;
        this.head.yRot = Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG;
        this.head.xRot = Mth.clamp(s.xRot, -30.0F, 30.0F) * DEG;

        switch (s.action) {
            case WINDUP -> {
                float in = smooth(t / 6.0F);
                this.rightArm.xRot = Mth.lerp(in, this.rightArm.xRot, -2.75F);
                this.rightArm.zRot += 0.25F * in;
                this.torso.xRot -= 0.12F * in;
                this.torso.yRot -= 0.25F * in;
            }
            case DASH -> {
                // shield bash: lunge behind the raised shield
                float in = smooth(t / 3.0F);
                this.body.xRot += 0.3F * in;
                this.torso.xRot += 0.15F * in;
                this.leftLeg.xRot -= 0.7F * in;
                this.rightLeg.xRot += 0.5F * in;
                this.rightArm.xRot = Mth.lerp(in, this.rightArm.xRot, 0.35F);
            }
            case STUNNED -> {
                float decay = (float) Math.exp(-t / 20.0F);
                this.body.zRot += Mth.sin(t * 0.8F) * 0.25F * decay;
                this.torso.xRot -= 0.3F * (float) Math.exp(-t / 6.0F);
                this.head.zRot += Mth.sin(t * 0.55F) * 0.35F * decay;
                this.head.yRot += Mth.sin(t * 0.4F) * 0.6F * decay;
            }
            default -> { }
        }

        // the tower shield comes round in front of the body
        float sh = Math.max(s.shield, s.action == PieceAction.DASH ? smooth(t / 3.0F) : 0.0F);
        if (sh > 0.0F) {
            this.leftArm.xRot = Mth.lerp(sh, this.leftArm.xRot, -0.35F);
            this.shield.yRot += 1.57F * sh;
            this.shield.x -= 9.0F * sh;
            this.shield.z -= 6.0F * sh;
            this.shield.y -= 1.0F * sh;
            this.torso.yRot += 0.15F * sh;
            this.body.y += 1.0F * sh;
            this.rightLeg.xRot += 0.2F * sh;
            this.leftLeg.xRot -= 0.3F * sh;
            if (s.action == PieceAction.DASH) {
                this.shield.z -= 3.0F * smooth(t / 3.0F);
            }
        }

        // melee swing: the flail arm chops down
        if (s.attackTime > 0.0F) {
            float a = Mth.sin(s.attackTime * Mth.PI);
            this.rightArm.xRot = Mth.lerp(a, this.rightArm.xRot, -2.2F + s.attackTime * 2.6F);
            this.torso.yRot -= 0.3F * a;
        }

        // the flail handle points forward, the chain hangs under gravity (counter-rotates the arm) and swings
        this.flail.xRot = 0.25F;
        float hang = -(this.rightArm.xRot + this.flail.xRot + this.body.xRot + this.torso.xRot);
        float swing = Mth.sin(pos * 0.6662F - 0.8F) * 0.5F * speed + noise(age * 0.05F, s.seed) * 0.08F;
        this.chain.xRot = hang + swing;
        this.chain.zRot = -this.rightArm.zRot + Mth.cos(age * 0.06F + s.seed) * 0.05F;
        if (s.action == PieceAction.WINDUP) {
            // whirl the ball round over the head
            float in = smooth(t / 6.0F);
            this.chain.xRot += Mth.cos(age * 0.9F) * 1.3F * in;
            this.chain.zRot += Mth.sin(age * 0.9F) * 1.3F * in;
        }
        this.ball.yRot = age * 0.05F;
    }
}
