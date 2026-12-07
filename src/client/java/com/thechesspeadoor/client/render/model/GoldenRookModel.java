package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.GoldenRookRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.hash;
import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Golden rook: 30 px tall (hitbox 1.0 x 1.9). A polished gold tower with a friendly face (two big separate eyes,
 * rosy cheeks and a smile painted on the tower), stubby arms with mitten hands and four battlements that are
 * separate parts.
 *
 * <p>Animations: IDLE breathing sway, blinking, the eyes drifting toward the look direction, little arm
 * swings; WALK a heavy side-to-side waddle with bobbing battlements; HURT flinch (vanilla red flash +
 * a recoil). BARTERING (driven by the barter time): raises the gold ingot above its face in both hands
 * (0-8 ticks), the battlements lift and tilt open like a lid (crown opening), the eyes widen, then it turns the
 * ingot this way and that while shaking harder and harder (the "examining" shiver), and finally lowers the arms
 * when the pose eases out ({@link GoldenRookRenderState#barter} -> 0).
 * Geometry: tools/textures/specs/golden_rook.py (layergen.py writes createBodyLayer below).
 */
public class GoldenRookModel extends EntityModel<GoldenRookRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart upper;
    private final ModelPart head;
    private final ModelPart[] merlons = new ModelPart[4];
    private final ModelPart rightEye;
    private final ModelPart leftEye;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart ingot;

    public GoldenRookModel(ModelPart root) {
        super(root);
        this.body = root.getChild("root").getChild("body");
        this.upper = this.body.getChild("upper");
        this.head = this.upper.getChild("head");
        for (int i = 0; i < 4; i++) {
            this.merlons[i] = this.head.getChild("merlon_" + i);
        }
        this.rightEye = this.body.getChild("right_eye");
        this.leftEye = this.body.getChild("left_eye");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.ingot = this.rightArm.getChild("ingot");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py golden_rook; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 40, 0)
                .addBox("base_ring", -6.0F, -5.0F, -6.0F, 12, 2, 12, 48, 24)
                .addBox("tower", -5.0F, -19.0F, -5.0F, 10, 14, 10, 0, 0),
                PartPose.ZERO);
        PartDefinition rightEyePart = bodyPart.addOrReplaceChild("right_eye", CubeListBuilder.create()
                .addBox("eye_r", -1.5F, -2.0F, -0.6F, 3, 4, 1, 120, 0),
                PartPose.offset(-2.5F, -14.0F, -5.0F));
        PartDefinition leftEyePart = bodyPart.addOrReplaceChild("left_eye", CubeListBuilder.create()
                .addBox("eye_l", -1.5F, -2.0F, -0.6F, 3, 4, 1, 110, 40),
                PartPose.offset(2.5F, -14.0F, -5.0F));
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("flare", -6.0F, -4.0F, -6.0F, 12, 4, 12, 0, 24)
                .addBox("gem", -1.0F, -3.0F, -6.6F, 2, 2, 1, 118, 40),
                PartPose.offset(0.0F, -19.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, -4.0F, 0.0F));
        PartDefinition merlon0Part = headPart.addOrReplaceChild("merlon_0", CubeListBuilder.create()
                .addBox("merlon_a", -2.0F, -5.0F, -2.0F, 4, 5, 4, 96, 24),
                PartPose.offset(-4.0F, 0.0F, -4.0F));
        PartDefinition merlon1Part = headPart.addOrReplaceChild("merlon_1", CubeListBuilder.create()
                .addBox("merlon_b", -2.0F, -5.0F, -2.0F, 4, 5, 4, 112, 24),
                PartPose.offset(4.0F, 0.0F, -4.0F));
        PartDefinition merlon2Part = headPart.addOrReplaceChild("merlon_2", CubeListBuilder.create()
                .addBox("merlon_c", -2.0F, -5.0F, -2.0F, 4, 5, 4, 0, 40),
                PartPose.offset(-4.0F, 0.0F, 4.0F));
        PartDefinition merlon3Part = headPart.addOrReplaceChild("merlon_3", CubeListBuilder.create()
                .addBox("merlon_d", -2.0F, -5.0F, -2.0F, 4, 5, 4, 16, 40),
                PartPose.offset(4.0F, 0.0F, 4.0F));
        PartDefinition rightArmPart = bodyPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_shoulder", -2.0F, -1.5F, -2.0F, 3, 3, 4, 64, 40)
                .addBox("r_arm", -1.5F, 0.0F, -1.5F, 3, 7, 3, 96, 0)
                .addBox("r_hand", -2.0F, 6.5F, -2.0F, 4, 3, 4, 32, 40),
                PartPose.offsetAndRotation(-5.5F, -15.0F, 0.0F, 0.0F, 0.0F, 0.12F));
        PartDefinition leftArmPart = bodyPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_shoulder", -1.0F, -1.5F, -2.0F, 3, 3, 4, 78, 40)
                .addBox("l_arm", -1.5F, 0.0F, -1.5F, 3, 7, 3, 108, 0)
                .addBox("l_hand", -2.0F, 6.5F, -2.0F, 4, 3, 4, 48, 40),
                PartPose.offsetAndRotation(5.5F, -15.0F, 0.0F, 0.0F, 0.0F, -0.12F));
        PartDefinition ingotPart = rightArmPart.addOrReplaceChild("ingot", CubeListBuilder.create()
                .addBox("ingot_bar", -2.0F, -1.0F, -1.5F, 6, 2, 3, 92, 40),
                PartPose.offset(3.0F, 11.5F, -0.5F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(GoldenRookRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float seed = s.seed;
        // ---- idle: breathing, a slow sway, arms swinging a little
        float breathe = Mth.sin(age * 0.09F + seed);
        this.body.yScale = 1.0F + breathe * 0.012F;
        this.body.zRot += Mth.sin(age * 0.04F + seed) * 0.025F;
        this.rightArm.zRot += Mth.sin(age * 0.07F + seed) * 0.05F;
        this.leftArm.zRot -= Mth.sin(age * 0.07F + seed + 0.8F) * 0.05F;
        // ---- walk: waddle (rock side to side, bob, battlements jiggling a beat later)
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        if (speed > 0.01F) {
            float pos = s.walkAnimationPos;
            float rock = Mth.sin(pos * 0.5F);
            this.body.zRot += rock * 0.1F * speed;
            this.body.y -= Math.abs(Mth.cos(pos * 0.5F)) * 1.2F * speed;
            this.upper.zRot -= rock * 0.04F * speed;
            this.rightArm.xRot += rock * 0.5F * speed;
            this.leftArm.xRot -= rock * 0.5F * speed;
            for (int i = 0; i < 4; i++) {
                this.merlons[i].y -= Math.max(0.0F, Mth.sin(pos * 1.0F + i * 0.9F)) * 0.6F * speed;
            }
        }
        // ---- eyes: follow the look direction, blink every few seconds
        float look = Mth.clamp(s.yRot, -50.0F, 50.0F) / 50.0F;
        float lookUp = Mth.clamp(s.xRot, -30.0F, 30.0F) / 30.0F;
        this.rightEye.x += look * 0.6F;
        this.leftEye.x += look * 0.6F;
        this.rightEye.y += lookUp * 0.5F;
        this.leftEye.y += lookUp * 0.5F;
        this.upper.yRot += look * 0.12F;
        float blinkPhase = (age + seed * 7.0F) % 70.0F;
        float blink = blinkPhase < 3.0F ? Mth.sin(blinkPhase / 3.0F * Mth.PI) : 0.0F;
        float eyeY = 1.0F - 0.85F * blink;
        float eyeX = 1.0F;
        // ---- hurt: recoil
        if (s.hurt > 0.0F) {
            float h = s.hurt;
            this.body.xRot -= 0.18F * h;
            eyeY *= 1.0F - 0.6F * h;     // squeezes its eyes shut
        }
        // ---- bartering
        float b = s.barter;
        if (b > 0.001F) {
            float t = s.barterTime;
            float raise = smooth(t / 8.0F) * b;
            // both arms up, angled in so the hands meet above the face; the ingot sits between them
            this.rightArm.xRot += (-2.45F - this.rightArm.xRot) * raise;
            this.leftArm.xRot += (-2.45F - this.leftArm.xRot) * raise;
            this.rightArm.zRot += 0.45F * raise;
            this.leftArm.zRot -= 0.45F * raise;
            // turning the ingot this way and that, peering at it
            float turn = Mth.sin(t * 0.25F) * smooth((t - 10.0F) / 6.0F) * b;
            this.rightArm.yRot += turn * 0.3F;
            this.leftArm.yRot += turn * 0.3F;
            this.ingot.zRot += turn * 0.4F;
            // crown opening: battlements lift and tilt outward like a lid
            float open = smooth((t - 4.0F) / 10.0F) * b;
            float rattle = noise(age * 3.5F, seed) * smooth((t - 14.0F) / 20.0F) * b;
            for (int i = 0; i < 4; i++) {
                float sx = (i % 2 == 0) ? -1.0F : 1.0F;
                float sz = (i < 2) ? -1.0F : 1.0F;
                ModelPart m = this.merlons[i];
                m.y -= (1.8F + Math.abs(Mth.sin(age * 0.9F + i)) * rattle * 1.5F) * open;
                m.zRot += sx * 0.35F * open;
                m.xRot -= sz * 0.35F * open;
                m.x += sx * 0.6F * open;
                m.z += sz * 0.6F * open;
            }
            // eyes widen in delight and look up at the gold
            eyeX *= 1.0F + 0.35F * open;
            eyeY = Math.max(eyeY, 1.0F) * (1.0F + 0.55F * open);
            this.rightEye.y -= 0.8F * open;
            this.leftEye.y -= 0.8F * open;
            this.upper.xRot -= 0.08F * open;
            // the examining shiver grows the longer it looks, with a jolt now and then
            float shake = smooth((t - 12.0F) / 30.0F) * b;
            float jolt = hash((int) (age / 3.0F), seed) > 0.8F ? 1.0F : 0.0F;
            this.body.zRot += noise(age * 4.0F, seed) * (0.05F + 0.04F * jolt) * shake;
            this.body.xRot += noise(age * 3.3F, seed + 5.0F) * 0.03F * shake;
            this.body.y -= Math.abs(noise(age * 5.0F, seed + 2.0F)) * 0.8F * shake;
        }
        this.ingot.visible = b > 0.05F;
        this.rightEye.xScale = eyeX;
        this.leftEye.xScale = eyeX;
        this.rightEye.yScale = Math.max(0.12F, eyeY);
        this.leftEye.yScale = Math.max(0.12F, eyeY);
    }
}
