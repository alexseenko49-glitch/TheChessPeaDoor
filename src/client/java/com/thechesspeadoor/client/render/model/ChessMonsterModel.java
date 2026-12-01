package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.ChessMonsterRenderState;
import com.thechesspeadoor.entity.MonsterPhase;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.hash;
import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * The Chess Monster: 48 px (3 blocks) tall, emaciated, with arms reaching below the knees and
 * long separate clawed fingers. Every cube is named; tools/textures reads the names, sizes and
 * texture offsets straight from {@link #createBodyLayer()} to paint the 64x64 texture.
 *
 * <p>Model space: y grows downwards, the front faces -z, the entity's right side is -x,
 * feet at y = 24.
 */
public class ChessMonsterModel extends EntityModel<ChessMonsterRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;

    private static final float LEG_LENGTH = 20.0F;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart hips;
    private final ModelPart waist;
    private final ModelPart chest;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart crown;
    private final Arm rightArm;
    private final Arm leftArm;
    private final Leg rightLeg;
    private final Leg leftLeg;
    private final PoseBlender blender;

    public ChessMonsterModel(ModelPart root) {
        super(root);
        ModelPart body = root.getChild("root");
        this.hips = body.getChild("hips");
        this.waist = this.hips.getChild("waist");
        this.chest = this.waist.getChild("chest");
        this.neck = this.chest.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.crown = this.head.getChild("crown");
        this.rightArm = new Arm(this.chest, "right", 1.0F);
        this.leftArm = new Arm(this.chest, "left", -1.0F);
        this.rightLeg = new Leg(this.hips, "right");
        this.leftLeg = new Leg(this.hips, "left");
        this.blender = new PoseBlender(this.allParts());
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .addBox("pelvis", -3.0F, -1.0F, -1.5F, 6, 2, 3, 22, 35),
                PartPose.offset(0.0F, -21.0F, 0.0F));

        // ---- legs (thigh 10 + shin 10 + foot 1 = 21 px)
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "right" : "left";
            String p = side == 0 ? "r_" : "l_";
            float x = side == 0 ? -1.5F : 1.5F;
            PartDefinition leg = hips.addOrReplaceChild(n + "_leg", CubeListBuilder.create()
                    .addBox(p + "thigh", -1.0F, 0.0F, -1.0F, 2, 10, 2, side == 0 ? 56 : 0, side == 0 ? 0 : 16),
                    PartPose.offset(x, 0.0F, 0.0F));
            PartDefinition shin = leg.addOrReplaceChild(n + "_shin", CubeListBuilder.create()
                    .addBox(p + "shin", -1.0F, 0.0F, -1.0F, 2, 10, 2, side == 0 ? 8 : 16, 16),
                    PartPose.offset(0.0F, 10.0F, 0.0F));
            shin.addOrReplaceChild(n + "_foot", CubeListBuilder.create()
                    .addBox(p + "foot", -1.0F, 0.0F, -3.0F, 2, 1, 4, side == 0 ? 0 : 12, 42),
                    PartPose.offset(0.0F, 10.0F, 0.0F));
        }

        // ---- torso
        PartDefinition waist = hips.addOrReplaceChild("waist", CubeListBuilder.create()
                .addBox("spine", -1.5F, -5.0F, -1.0F, 3, 5, 2, 48, 16),
                PartPose.offset(0.0F, -1.0F, 0.0F));
        PartDefinition chest = waist.addOrReplaceChild("chest", CubeListBuilder.create()
                .addBox("lower_ribs", -3.0F, -3.0F, -1.5F, 6, 3, 3, 4, 35)
                .addBox("ribcage", -4.0F, -9.0F, -2.0F, 8, 6, 4, 24, 16)
                .addBox("shoulder_blades", -3.5F, -9.0F, 2.0F, 7, 4, 1, 40, 35),
                PartPose.offsetAndRotation(0.0F, -5.0F, 0.0F, 0.12F, 0.0F, 0.0F));
        PartDefinition neck = chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .addBox("neck", -1.0F, -2.0F, -1.0F, 2, 2, 2, 10, 47),
                PartPose.offsetAndRotation(0.0F, -9.0F, -0.5F, 0.2F, 0.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -3.0F, -8.0F, -3.5F, 6, 6, 6, 32, 0),
                PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, -0.3F, 0.0F, 0.0F));
        head.addOrReplaceChild("crown", CubeListBuilder.create()
                .addBox("crown_band", -3.0F, 0.0F, -3.5F, 6, 1, 6, new CubeDeformation(0.2F), 0, 28)
                .addBox("spike_front", -0.5F, -2.0F, -3.7F, 1, 2, 1, 58, 42)
                .addBox("spike_front_r", -3.2F, -1.0F, -3.7F, 1, 1, 1, 32, 47)
                .addBox("spike_front_l", 2.2F, -1.0F, -3.7F, 1, 1, 1, 36, 47)
                .addBox("spike_back", -0.5F, -2.0F, 1.7F, 1, 2, 1, 28, 47)
                .addBox("spike_back_r", -3.2F, -1.0F, 1.7F, 1, 1, 1, 40, 47)
                .addBox("spike_back_l", 2.2F, -1.0F, 1.7F, 1, 1, 1, 44, 47),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .addBox("jaw", -3.0F, 0.0F, -5.0F, 6, 2, 5, 24, 28)
                .addBox("chin", -1.5F, 2.0F, -5.0F, 3, 1, 2, 18, 47),
                PartPose.offset(0.0F, -2.0F, 1.5F));

        // ---- arms: shoulder 35 px above the ground, finger tips ~2 px above it
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "right" : "left";
            String p = side == 0 ? "r_" : "l_";
            float s = side == 0 ? 1.0F : -1.0F;   // +1 = right side (-x)
            PartDefinition arm = chest.addOrReplaceChild(n + "_arm", CubeListBuilder.create()
                    .addBox(p + "upper_arm", -1.0F, -1.0F, -1.0F, 2, 14, 2, side == 0 ? 0 : 8, 0)
                    .addBox(p + "shoulder", -1.5F, -2.0F, -1.5F, 3, 2, 3, side == 0 ? 24 : 36, 42),
                    PartPose.offsetAndRotation(-5.0F * s, -8.0F, 0.0F, 0.0F, 0.0F, 0.07F * s));
            PartDefinition forearm = arm.addOrReplaceChild(n + "_forearm", CubeListBuilder.create()
                    .addBox(p + "forearm", -1.0F, 0.0F, -1.0F, 2, 12, 2, side == 0 ? 16 : 24, 0),
                    PartPose.offsetAndRotation(0.0F, 13.0F, 0.0F, -0.08F, 0.0F, 0.0F));
            PartDefinition hand = forearm.addOrReplaceChild(n + "_hand", CubeListBuilder.create()
                    .addBox(p + "palm", -1.5F, 0.0F, -1.0F, 3, 2, 2, side == 0 ? 48 : 0, side == 0 ? 42 : 47),
                    PartPose.offset(0.0F, 12.0F, 0.0F));
            int[][] fingerUv = side == 0
                    ? new int[][] {{58, 16}, {46, 28}, {50, 28}}
                    : new int[][] {{54, 28}, {58, 28}, {0, 35}};
            for (int f = 0; f < 3; f++) {
                // finger 0 is the outer one, finger 2 the inner one
                hand.addOrReplaceChild(n + "_finger_" + f, CubeListBuilder.create()
                                .addBox(p + "finger_" + f, -0.5F, 0.0F, -0.5F, 1, 6, 1, fingerUv[f][0], fingerUv[f][1]),
                        PartPose.offsetAndRotation((f - 1.0F) * s, 2.0F, 0.0F, 0.15F, 0.0F, (1.0F - f) * 0.13F * s));
            }
            hand.addOrReplaceChild(n + "_thumb", CubeListBuilder.create()
                            .addBox(p + "thumb", -0.5F, 0.0F, -0.5F, 1, 4, 1, side == 0 ? 56 : 60, 35),
                    PartPose.offsetAndRotation(1.5F * s, 0.5F, -0.5F, -0.15F, 0.0F, -0.45F * s));
        }
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    // =====================================================================================
    // animation
    // =====================================================================================

    @Override
    public void setupAnim(ChessMonsterRenderState s) {
        super.setupAnim(s);
        // visibility is not part of the pose: reset it every frame (REACHING hides the forearms)
        this.rightArm.forearm.visible = true;
        this.leftArm.forearm.visible = true;
        float blendTicks = blendTicks(s.phase);
        if (s.previousPhase != s.phase && s.phaseTime < blendTicks) {
            applyPhase(s, s.previousPhase, s.previousPhaseTime);
            this.blender.save();
            this.resetPose();
            applyPhase(s, s.phase, s.phaseTime);
            this.blender.blendFromSaved(smooth(s.phaseTime / blendTicks));
        } else {
            applyPhase(s, s.phase, s.phaseTime);
        }
    }

    private static float blendTicks(MonsterPhase phase) {
        return switch (phase) {
            case SCREAMING, FRENZY, BRILLIANT -> 4.0F;
            case HUNTING, FLEEING, COUNTING -> 6.0F;
            case DEFEATED -> 3.0F;
            case PINNED, FALLING -> 4.0F;
            case PETRIFYING -> 5.0F;
            case UNCONSCIOUS -> 12.0F;
            default -> 10.0F;
        };
    }

    private void applyPhase(ChessMonsterRenderState s, MonsterPhase phase, float t) {
        float age = s.ageInTicks;
        switch (phase) {
            case IDLE -> idle(s, age);
            case WATCHING -> watching(s, age, t);
            case FLEEING -> sprint(s, age, 1.25F, 0.55F, SprintStyle.FLEE);
            case OFFERING -> offering(s, age, t);
            case PLAYING -> playing(s, age, t);
            case COUNTING -> counting(s, age, t);
            case HUNTING -> sprint(s, age, 1.0F, 0.45F, SprintStyle.DRAG);
            case STALKING -> stalking(s, age, t);
            case FRENZY -> sprint(s, age, 1.2F, 0.4F, SprintStyle.FLAIL);
            case SCREAMING -> screaming(s, age, t);
            case BRILLIANT -> sprint(s, age, 1.35F, 0.95F, SprintStyle.TRAIL);
            case EMERGING -> emerging(s, age, t);
            case COMMANDING -> commanding(s, age, t);
            case DEFEATED -> defeated(s, age, t);
            case PINNED -> pinned(s, age, t);
            case CLIMBING -> climbing(s, age, t);
            case REACHING -> reaching(s, age, t);
            case FALLING -> falling(s, age, t);
            case UNCONSCIOUS -> unconscious(s, age, t);
            case PETRIFYING -> petrifying(s, t);
        }
    }

    // ------------------------------------------------------------------ shared helpers

    private void look(ChessMonsterRenderState s, float weight) {
        this.head.yRot += Mth.clamp(s.yRot, -75.0F, 75.0F) * DEG * weight;
        this.head.xRot += Mth.clamp(s.xRot, -60.0F, 60.0F) * DEG * weight;
    }

    private void breathe(float age, float amount) {
        float b = Mth.sin(age * 0.06F);
        this.chest.xRot += b * 0.025F * amount;
        this.neck.xRot -= b * 0.02F * amount;
        this.rightArm.arm.zRot += (b * 0.02F + 0.01F) * amount;
        this.leftArm.arm.zRot -= (b * 0.02F + 0.01F) * amount;
    }

    /** Idle finger twitching, as if counting or drumming. */
    private void fingerFidget(float age, float seed, float amount) {
        for (int f = 0; f < 3; f++) {
            this.rightArm.fingers[f].xRot += Math.max(0.0F, noise(age * 0.25F, seed + f * 3.1F)) * 0.6F * amount;
            this.leftArm.fingers[f].xRot += Math.max(0.0F, noise(age * 0.25F, seed + 11.0F + f * 2.3F)) * 0.6F * amount;
        }
    }

    /** Knee bend that keeps the feet on the ground: returns how far (px) the hips drop. */
    private float crouch(float kneeAngle) {
        for (Leg leg : new Leg[] {this.rightLeg, this.leftLeg}) {
            leg.thigh.xRot -= kneeAngle;
            leg.shin.xRot += kneeAngle * 2.0F;
            leg.foot.xRot -= kneeAngle;
        }
        float drop = LEG_LENGTH * (1.0F - Mth.cos(kneeAngle));
        this.hips.y += drop;
        return drop;
    }

    /** Leg/arm walk cycle driven by the vanilla limb swing values. */
    private void walkCycle(ChessMonsterRenderState s, float cadence, float stride, float knee, float armSwing) {
        walkCycle(s, cadence, stride, knee, armSwing, 0.9F);
    }

    /** @param ground 1 = feet stay planted (hips drop when the legs spread), lower = airborne strides */
    private void walkCycle(ChessMonsterRenderState s, float cadence, float stride, float knee, float armSwing, float ground) {
        float speed = Math.min(s.walkAnimationSpeed, 1.0F);
        if (speed < 0.01F) {
            return;
        }
        float phase = s.walkAnimationPos * cadence;
        float swing = Mth.cos(phase) * stride * speed;
        this.rightLeg.thigh.xRot += swing;
        this.leftLeg.thigh.xRot -= swing;
        this.rightLeg.shin.xRot += Math.max(0.0F, Mth.sin(phase)) * knee * speed;
        this.leftLeg.shin.xRot += Math.max(0.0F, -Mth.sin(phase)) * knee * speed;
        this.rightLeg.foot.xRot -= swing * 0.4F;
        this.leftLeg.foot.xRot += swing * 0.4F;
        this.rightArm.arm.xRot -= swing * armSwing;
        this.leftArm.arm.xRot += swing * armSwing;
        this.rightArm.forearm.xRot -= Math.max(0.0F, -swing) * armSwing * 0.6F;
        this.leftArm.forearm.xRot -= Math.max(0.0F, swing) * armSwing * 0.6F;
        // keep the feet on the ground while the legs are spread
        this.hips.y += LEG_LENGTH * (1.0F - Mth.cos(Math.abs(swing))) * ground;
        this.hips.zRot += Mth.sin(phase) * 0.04F * speed;
        this.chest.yRot += Mth.cos(phase) * 0.06F * speed;
    }

    // ------------------------------------------------------------------ phases

    private void idle(ChessMonsterRenderState s, float age) {
        breathe(age, 1.0F);
        this.hips.zRot += Mth.sin(age * 0.035F + s.seed) * 0.025F;
        this.waist.zRot -= Mth.sin(age * 0.035F + s.seed) * 0.03F;
        this.head.zRot += Mth.sin(age * 0.05F + s.seed) * 0.08F;
        fingerFidget(age, s.seed, 0.6F);
        walkCycle(s, 0.45F, 0.75F, 0.9F, 0.35F);
        look(s, 1.0F);
    }

    /** Night 1: half hidden behind a trunk, leaning out sideways with a tilted head. */
    private void watching(ChessMonsterRenderState s, float age, float t) {
        float side = s.side;
        float in = smooth(t / 30.0F);
        // lean the torso out from behind the trunk
        this.waist.zRot += 0.32F * side * in;
        this.chest.zRot += 0.18F * side * in;
        this.hips.x -= 1.2F * side * in;
        this.rightLeg.thigh.zRot += 0.05F * side;
        this.leftLeg.thigh.zRot += 0.05F * side;
        // head: tilted, very slowly rolling; snaps occasionally
        int step = (int) (age / 37.0F);
        float snap = hash(step, s.seed) > 0.72F ? smooth(1.0F - (age - step * 37.0F) / 6.0F) * 0.25F : 0.0F;
        this.head.zRot += (-0.55F * side + Mth.sin(age * 0.021F + s.seed) * 0.08F + snap) * in;
        this.neck.zRot -= 0.15F * side * in;
        // the hand closer to the trunk grips it at head height, long fingers curled around
        Arm grip = side > 0 ? this.leftArm : this.rightArm;
        Arm hang = side > 0 ? this.rightArm : this.leftArm;
        float g = -side;   // grip arm side sign (+1 = right)
        grip.arm.xRot -= 1.75F * in;
        grip.arm.yRot -= 0.35F * g * in;
        grip.forearm.xRot -= 0.9F * in;
        grip.hand.yRot += 1.2F * g * in;
        for (ModelPart finger : grip.fingers) {
            finger.xRot += (0.9F + Mth.sin(age * 0.15F + finger.x) * 0.15F) * in;
        }
        // the other arm hangs limp, fingers slowly tapping
        hang.arm.zRot += 0.08F * (side > 0 ? 1.0F : -1.0F) * in;
        for (int f = 0; f < 3; f++) {
            hang.fingers[f].xRot += Math.max(0.0F, Mth.sin(age * 0.4F - f * 0.9F)) * 0.35F;
        }
        look(s, 1.0F);
    }

    /** Night 2: one long arm extended palm-up, offering a game. */
    private void offering(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 20.0F);
        breathe(age, 0.6F);
        this.chest.xRot += 0.15F * in;   // a slight bow
        this.head.zRot += 0.3F * in;
        Arm a = this.rightArm;
        a.arm.xRot -= 1.3F * in;
        a.arm.zRot -= 0.1F * in;
        a.arm.yRot -= 0.15F * in;
        a.forearm.xRot -= 0.25F * in;
        a.hand.yRot += Mth.PI * in;    // roll the palm up
        float beckon = Math.max(0.0F, Mth.sin(age * 0.12F));
        for (int f = 0; f < 3; f++) {
            a.fingers[f].xRot += (-0.15F + beckon * (0.9F + f * 0.15F)) * in;
            a.fingers[f].zRot *= 1.0F + 1.5F * in;   // fan out
        }
        a.thumb.zRot -= 0.3F * in;
        this.leftArm.arm.zRot -= 0.06F;
        fingerFidget(age, s.seed + 5.0F, 0.3F);
        look(s, 1.0F);
    }

    /** Chess game: crouched over an invisible board, hands hovering. */
    private void playing(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 20.0F);
        crouch(1.05F * in);
        this.waist.xRot += 0.4F * in;
        this.chest.xRot += 0.3F * in;
        this.neck.xRot += 0.2F * in;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float drift = Mth.sin(age * 0.05F + k * 1.7F + s.seed) * 0.12F;
            a.arm.xRot -= (0.95F + drift) * in;
            a.arm.zRot -= 0.2F * k * in;
            a.arm.yRot += (0.25F * k + Mth.sin(age * 0.031F + k) * 0.1F) * in;
            a.forearm.xRot -= 0.55F * in;
            a.hand.xRot += 0.35F * in;
            for (int f = 0; f < 3; f++) {
                a.fingers[f].xRot += (0.25F + Math.max(0.0F, Mth.sin(age * 0.2F + f + k)) * 0.35F) * in;
            }
        }
        // now and then pick up a piece: one hand dips
        float pick = Math.max(0.0F, Mth.sin(age * 0.045F + s.seed));
        this.rightArm.forearm.xRot += pick * pick * 0.35F * in;
        look(s, 0.6F);
        this.head.xRot += 0.35F * in;
    }

    /** "1... 2... 3...": stands still, a hand counts on its fingers, the head twitches per count. */
    private void counting(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 8.0F);
        int shown = Mth.clamp(4 - s.countdown, 1, 3);
        Arm a = this.rightArm;
        a.arm.xRot -= 1.95F * in;
        a.arm.zRot += 0.15F * in;
        a.forearm.xRot -= 0.85F * in;
        a.hand.yRot += Mth.PI * in;
        for (int f = 0; f < 3; f++) {
            boolean up = (2 - f) < shown;   // inner finger first
            a.fingers[f].xRot += (up ? -0.2F : 2.2F) * in;
        }
        a.thumb.zRot += 0.6F * in;
        // twitch: sharp head jerk decaying over ~7 ticks, alternating sides
        float k = s.ticksSinceCount;
        float twitch = k < 8.0F ? (1.0F - k / 8.0F) : 0.0F;
        twitch *= twitch;
        float dir = (s.countdown & 1) == 0 ? 1.0F : -1.0F;
        this.head.zRot += twitch * 0.75F * dir + 0.2F * in;
        this.head.xRot -= twitch * 0.25F;
        this.jaw.xRot += twitch * 0.6F;
        this.neck.zRot -= twitch * 0.2F * dir;
        // between counts: a faint tremble
        float tremble = noise(age * 4.0F, s.seed) * 0.02F;
        this.chest.zRot += tremble;
        this.leftArm.arm.zRot -= 0.05F;
        look(s, 1.0F);
    }

    private enum SprintStyle { FLEE, DRAG, FLAIL, TRAIL }

    /** Chase/escape runs. */
    private void sprint(ChessMonsterRenderState s, float age, float stride, float lean, SprintStyle style) {
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.2F + s.horizontalSpeed * 2.0F);
        float cadence = 0.42F;
        walkCycle(s, cadence, stride, 1.5F, style == SprintStyle.FLAIL ? 0.9F : 0.25F, 0.35F);
        this.waist.xRot += lean * (0.4F + 0.6F * speed);
        this.chest.xRot += lean * 0.25F;
        // keep looking at the prey despite the lean
        this.head.xRot -= lean * 0.95F;
        look(s, 0.8F);
        float phase = s.walkAnimationPos * cadence;
        switch (style) {
            case FLEE -> {
                // gangly escape: arms swing wide, head low
                for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
                    float k = a == this.rightArm ? 1.0F : -1.0F;
                    a.arm.xRot += 0.4F + Mth.cos(phase + (k > 0 ? 0.0F : Mth.PI)) * 0.6F;
                    a.arm.zRot += 0.35F * k;
                    a.forearm.xRot -= 0.3F;
                }
                this.head.xRot += 0.35F;
            }
            case DRAG -> {
                // arms hang back and low, claws scraping the ground
                for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
                    float k = a == this.rightArm ? 1.0F : -1.0F;
                    a.arm.xRot += 0.55F + Mth.sin(phase * 2.0F + k) * 0.08F;
                    a.arm.zRot += 0.12F * k;
                    a.forearm.xRot += 0.1F;
                    for (ModelPart finger : a.fingers) {
                        finger.xRot -= 0.35F;
                    }
                }
                this.jaw.xRot += 0.15F + Math.max(0.0F, Mth.sin(age * 0.3F)) * 0.1F;
            }
            case FLAIL -> {
                // frantic: arms whip around at random, head jerks
                for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
                    float k = a == this.rightArm ? 1.0F : -1.0F;
                    float n1 = noise(age * 0.9F, s.seed + k * 7.0F);
                    float n2 = noise(age * 1.1F, s.seed + k * 13.0F);
                    a.arm.xRot += -0.6F + n1 * 1.6F;
                    a.arm.zRot += (0.6F + n2 * 0.7F) * k;
                    a.forearm.xRot -= 0.5F + Math.abs(n2) * 0.9F;
                    a.hand.zRot += n1 * 0.5F;
                    for (ModelPart finger : a.fingers) {
                        finger.xRot += n2 * 0.8F;
                    }
                }
                int step = (int) (age / 3.0F);
                this.head.zRot += (hash(step, s.seed) - 0.5F) * 0.9F;
                this.head.yRot += (hash(step + 91, s.seed) - 0.5F) * 0.6F;
                this.jaw.xRot += 0.35F + hash(step + 7, s.seed) * 0.4F;
                this.chest.zRot += noise(age * 0.7F, s.seed) * 0.12F;
            }
            case TRAIL -> {
                // fastest run: arms stream straight back, claws open, maw wide
                for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
                    float k = a == this.rightArm ? 1.0F : -1.0F;
                    a.arm.xRot += 1.35F + Mth.sin(phase * 2.0F + k) * 0.06F;
                    a.arm.zRot += 0.22F * k;
                    a.forearm.xRot += 0.15F;
                    a.hand.xRot += 0.2F;
                    for (int f = 0; f < 3; f++) {
                        a.fingers[f].xRot -= 0.3F;
                        a.fingers[f].zRot *= 2.5F;
                    }
                }
                this.jaw.xRot += 0.5F + Mth.sin(age * 0.8F) * 0.08F;
                this.head.xRot -= 0.2F;
            }
        }
    }

    /** Night 3 before the drop: unsettling sway/dance to the music, creeping closer. */
    private void stalking(ChessMonsterRenderState s, float age, float t) {
        // the tempo builds up with the track (drop at ~920 ticks)
        float build = Mth.clamp(t / 920.0F, 0.0F, 1.0F);
        float tempo = 0.11F + build * 0.16F;
        float beat = age * tempo;
        float sway = Mth.sin(beat);
        float amp = 0.6F + build * 0.6F;
        this.hips.zRot += sway * 0.13F * amp;
        this.hips.x += sway * 0.8F * amp;
        this.waist.zRot -= sway * 0.22F * amp;
        this.chest.zRot += Mth.sin(beat - 0.8F) * 0.12F * amp;
        this.chest.yRot += Mth.sin(beat * 0.5F) * 0.25F * amp;
        // head bobs on every beat, rolls like a puppet
        float bob = Math.abs(Mth.sin(beat));
        this.head.xRot += (bob - 0.5F) * 0.35F * amp;
        this.head.zRot += Mth.sin(beat * 0.5F + 1.0F) * 0.45F * amp;
        this.jaw.xRot += Math.max(0.0F, Mth.sin(beat * 2.0F)) * 0.25F * build;
        // marionette arms, fingers flicking to the beat
        this.rightArm.arm.zRot += (0.35F + Mth.sin(beat + 0.4F) * 0.3F) * amp;
        this.leftArm.arm.zRot -= (0.35F + Mth.sin(beat + 0.4F + Mth.PI) * 0.3F) * amp;
        this.rightArm.arm.xRot -= Math.max(0.0F, Mth.sin(beat * 0.5F)) * 0.6F * amp;
        this.leftArm.arm.xRot -= Math.max(0.0F, -Mth.sin(beat * 0.5F)) * 0.6F * amp;
        this.rightArm.forearm.xRot -= (0.5F + Mth.sin(beat * 2.0F) * 0.3F) * amp;
        this.leftArm.forearm.xRot -= (0.5F - Mth.sin(beat * 2.0F) * 0.3F) * amp;
        for (int f = 0; f < 3; f++) {
            this.rightArm.fingers[f].xRot += Math.max(0.0F, Mth.sin(beat * 2.0F + f * 0.7F)) * 0.9F;
            this.leftArm.fingers[f].xRot += Math.max(0.0F, Mth.sin(beat * 2.0F + f * 0.7F + Mth.PI)) * 0.9F;
        }
        // knees bend on the beat; slow creeping steps
        crouch(0.12F + bob * 0.18F * amp);
        walkCycle(s, 0.5F, 0.55F, 0.8F, 0.0F);
        look(s, 0.7F);
    }

    /** Night 4: head thrown back, maw wide open, arms spread, trembling. */
    private void screaming(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 6.0F);
        float shake = (0.6F + 0.4F * smooth(t / 40.0F)) * in;
        float tr = noise(age * 6.0F, s.seed) * 0.06F * shake;
        float tr2 = noise(age * 7.3F, s.seed + 4.0F) * 0.06F * shake;
        this.chest.xRot -= 0.35F * in;
        this.waist.xRot -= 0.15F * in;
        this.neck.xRot -= 0.45F * in;
        this.head.xRot -= 0.85F * in + tr;
        this.head.zRot += tr2 * 2.0F;
        this.jaw.xRot += (1.05F + Mth.sin(age * 2.1F) * 0.06F) * in;
        this.chest.zRot += tr2;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            a.arm.zRot += (1.25F + tr * 2.0F) * k * in;
            a.arm.xRot += (0.25F + tr) * in;
            a.forearm.xRot -= 0.25F * in;
            a.hand.xRot -= 0.2F * in;
            for (int f = 0; f < 3; f++) {
                a.fingers[f].zRot *= 1.0F + 2.5F * in;
                a.fingers[f].xRot -= (0.3F - noise(age * 5.0F, s.seed + f) * 0.25F) * in;
            }
            a.thumb.zRot *= 1.0F + in;
        }
        crouch(0.18F * in);
    }

    /** Night 5: clawing up through the floor (the renderer moves the model up). */
    private void emerging(ChessMonsterRenderState s, float age, float t) {
        float p = s.emergeProgress;
        // first the arms unfold upwards and break through, then they claw at the floor
        float reach = smooth(p / 0.35F);
        float settle = smooth(0.7F, 1.0F, p);
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float claw = Mth.sin(age * 0.5F + k * 1.3F);
            a.arm.xRot -= (1.6F + 1.2F * reach) * (1.0F - settle) + 0.6F * settle;
            a.arm.zRot += (0.25F + 0.15F * claw) * k * (1.0F - settle) + 0.5F * k * settle;
            a.forearm.xRot -= (1.4F * (1.0F - reach) + 0.25F) * (1.0F - settle) + 0.35F * settle;
            a.hand.xRot += 0.3F * claw * (1.0F - settle);
            for (ModelPart finger : a.fingers) {
                finger.xRot += (0.6F + 0.6F * Math.max(0.0F, claw)) * (1.0F - settle) + 0.5F * settle;
            }
        }
        // pulling itself up: twisting torso, head tilted back then snapping down at the prey
        this.waist.yRot += Mth.sin(age * 0.25F) * 0.15F * (1.0F - settle);
        this.chest.zRot += Mth.sin(age * 0.33F) * 0.1F * (1.0F - settle);
        this.head.xRot -= 0.7F * (1.0F - settle);
        this.jaw.xRot += 0.25F + Math.max(0.0F, Mth.sin(age * 0.4F)) * 0.25F * (1.0F - settle);
        look(s, settle);
    }

    /** "CHECK": arms raised, summoning the pieces. */
    private void commanding(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 12.0F);
        float pulse = Mth.sin(age * 0.2F);
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            a.arm.xRot -= (2.6F + pulse * 0.08F) * in;
            a.arm.zRot += 0.45F * k * in;
            a.forearm.xRot -= 0.2F * in;
            for (int f = 0; f < 3; f++) {
                a.fingers[f].zRot *= 1.0F + 2.0F * in;
                a.fingers[f].xRot += (0.5F + Math.max(0.0F, pulse) * 0.5F) * in;
            }
        }
        this.chest.xRot -= 0.2F * in;
        this.head.xRot -= 0.25F * in;
        float speak = t < 30.0F ? Math.max(0.0F, Mth.sin(t * 0.35F)) : 0.1F;
        this.jaw.xRot += speak * 0.7F * in;
        this.hips.y -= (0.5F + pulse * 0.5F) * in;
        look(s, 0.7F);
    }

    /** Checkmated: knees buckle, it folds over and goes limp (renderer sinks and fades it). */
    private void defeated(ChessMonsterRenderState s, float age, float t) {
        float p = s.defeatProgress;
        float buckle = smooth(p / 0.45F);
        float slump = smooth(0.15F, 0.7F, p);
        crouch(1.3F * buckle);
        this.waist.xRot += 0.6F * slump;
        this.chest.xRot += 0.45F * slump;
        this.neck.xRot += 0.4F * slump;
        this.head.xRot += 0.5F * slump;
        this.head.zRot += 0.5F * slump;
        this.jaw.xRot += 0.6F * slump;
        float twitch = (1.0F - p) * noise(age * 3.0F, s.seed) * 0.1F;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            a.arm.xRot -= 0.5F * slump - twitch;
            a.arm.zRot -= 0.1F * k * slump;
            for (ModelPart finger : a.fingers) {
                finger.xRot += 0.6F * slump;
            }
        }
    }

    // ------------------------------------------------------------------ v2 phases

    /** A companion knight rides its back: hunched, clawing over its shoulders, thrashing to throw it off. */
    private void pinned(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 6.0F);
        float th = noise(age * 0.55F, s.seed);
        float th2 = noise(age * 0.8F, s.seed + 5.0F);
        crouch(0.55F * in);
        this.waist.xRot += (0.6F + th2 * 0.12F) * in;
        this.chest.xRot += 0.3F * in;
        this.waist.yRot += th * 0.45F * in;
        this.chest.zRot += th2 * 0.25F * in;
        this.hips.zRot += th * 0.08F * in;
        this.neck.xRot -= 0.25F * in;
        // the head jerks around, maw snapping
        int step = (int) (age / 4.0F);
        this.head.zRot += (hash(step, s.seed) - 0.5F) * 0.9F * in;
        this.head.yRot += (hash(step + 31, s.seed) - 0.5F) * 0.7F * in;
        this.head.xRot -= 0.35F * in;
        this.jaw.xRot += (0.45F + hash(step + 7, s.seed) * 0.5F) * in;
        // both arms bent up over the shoulders, alternately clawing at whatever sits on its back
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float claw = Mth.sin(age * 0.55F + (k > 0 ? 0.0F : Mth.PI));
            a.arm.xRot -= (3.15F + 0.35F * claw) * in;
            a.arm.zRot += (0.35F + 0.15F * th) * k * in;
            a.forearm.xRot -= (0.9F + 0.6F * Math.max(0.0F, claw)) * in;
            a.hand.xRot -= 0.3F * in;
            for (ModelPart finger : a.fingers) {
                finger.xRot += (0.5F + 0.7F * Math.max(0.0F, -claw)) * in;
                finger.zRot *= 1.0F + in;
            }
        }
        // stamping, staggering legs
        float stamp = Mth.sin(age * 0.45F);
        this.rightLeg.thigh.xRot -= Math.max(0.0F, stamp) * 0.35F * in;
        this.leftLeg.thigh.xRot -= Math.max(0.0F, -stamp) * 0.35F * in;
        this.rightLeg.shin.xRot += Math.max(0.0F, stamp) * 0.5F * in;
        this.leftLeg.shin.xRot += Math.max(0.0F, -stamp) * 0.5F * in;
    }

    /** Night 8: spread-eagled on a wall (facing it), alternately reaching up, legs pushing. */
    private void climbing(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 8.0F);
        float cyc = age * 0.16F + s.seed;
        float a = Mth.sin(cyc);
        for (Arm arm : new Arm[] {this.rightArm, this.leftArm}) {
            float k = arm == this.rightArm ? 1.0F : -1.0F;
            float reach = a * k;          // +1: this hand is reaching for the next hold
            arm.arm.xRot -= (2.55F + 0.35F * reach) * in;
            arm.arm.zRot += (0.55F - 0.15F * reach) * k * in;
            arm.forearm.xRot -= (0.55F - 0.45F * reach) * in;
            arm.hand.xRot -= 0.35F * in;
            float grip = Math.max(0.0F, -reach);
            for (ModelPart finger : arm.fingers) {
                finger.xRot += (0.35F + 0.9F * grip) * in;
                finger.zRot *= 1.0F + 1.5F * (1.0F - grip) * in;
            }
        }
        // legs frog-spread on the wall, the opposite leg pushes while a hand reaches (diagonal gait)
        for (Leg leg : new Leg[] {this.rightLeg, this.leftLeg}) {
            float k = leg == this.rightLeg ? 1.0F : -1.0F;
            float push = -a * k;
            leg.thigh.xRot -= (0.75F + 0.45F * push) * in;
            leg.thigh.zRot += 0.4F * k * in;
            leg.shin.xRot += (1.2F + 0.55F * push) * in;
            leg.foot.xRot -= (0.5F + 0.3F * push) * in;
        }
        this.hips.zRot += a * 0.07F * in;
        this.waist.zRot -= a * 0.1F * in;
        this.chest.xRot -= 0.08F * in;
        this.chest.yRot += a * 0.08F * in;
        // head pressed close to the wall, looking up the climb, jaw working
        this.neck.xRot -= 0.35F * in;
        this.head.xRot -= 0.45F * in;
        this.head.zRot += Mth.sin(cyc * 0.5F) * 0.2F * in;
        this.jaw.xRot += Math.max(0.0F, Mth.sin(age * 0.33F)) * 0.25F * in;
    }

    /**
     * Night 8: pressed to the wall beside an opening, both arms pushed forward into it. The real
     * arms are separate monster_arm entities, so the forearms are hidden inside the opening.
     */
    private void reaching(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 10.0F);
        float strain = noise(age * 2.5F, s.seed) * 0.035F;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            a.arm.xRot -= (1.62F + strain) * in;
            a.arm.zRot -= (0.22F + strain) * k * in;   // converging on the opening
            a.arm.yRot += 0.12F * k * in;
            a.forearm.visible = in < 0.6F;
        }
        // shoulders shoved forward, chest flattened against the wall
        this.chest.xRot += 0.28F * in;
        this.waist.xRot += 0.12F * in;
        this.chest.zRot += Mth.sin(age * 0.21F) * 0.06F * in;
        this.neck.xRot -= 0.2F * in;
        this.head.xRot -= 0.25F * in;
        this.head.zRot += (0.35F * s.side + Mth.sin(age * 0.05F) * 0.1F) * in;   // peering in sideways
        this.jaw.xRot += (0.3F + Math.max(0.0F, Mth.sin(age * 0.4F)) * 0.35F) * in;
        // legs braced against the wall below the opening
        for (Leg leg : new Leg[] {this.rightLeg, this.leftLeg}) {
            float k = leg == this.rightLeg ? 1.0F : -1.0F;
            leg.thigh.xRot -= 0.85F * in;
            leg.thigh.zRot += 0.32F * k * in;
            leg.shin.xRot += (1.35F + strain * 4.0F) * in;
            leg.foot.xRot -= 0.55F * in;
        }
    }

    /** Both arms beaten off: falling, flailing (the renderer tilts it upside down). */
    private void falling(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 4.0F);
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float n1 = noise(age * 1.4F, s.seed + k * 7.0F);
            float n2 = noise(age * 1.7F, s.seed + k * 13.0F);
            a.arm.xRot += (-2.2F + n1 * 1.4F) * in;
            a.arm.zRot += (1.1F + n2 * 0.6F) * k * in;
            a.forearm.xRot -= (0.3F + Math.abs(n2) * 0.8F) * in;
            for (ModelPart finger : a.fingers) {
                finger.xRot += n1 * 0.9F * in;
                finger.zRot *= 1.0F + 2.0F * in;
            }
        }
        for (Leg leg : new Leg[] {this.rightLeg, this.leftLeg}) {
            float k = leg == this.rightLeg ? 1.0F : -1.0F;
            float kick = noise(age * 1.2F, s.seed + 20.0F + k * 3.0F);
            leg.thigh.xRot += (-0.5F + kick * 0.8F) * in;
            leg.thigh.zRot += 0.35F * k * in;
            leg.shin.xRot += (0.6F + Math.abs(kick) * 0.8F) * in;
        }
        this.chest.xRot -= 0.3F * in;
        this.head.xRot -= 0.6F * in;
        this.head.zRot += noise(age * 0.9F, s.seed) * 0.4F * in;
        this.jaw.xRot += (0.9F + Mth.sin(age * 1.9F) * 0.1F) * in;
    }

    /** Knocked out: sprawled on its back (the renderer lays the model flat), arms splayed, slow breathing. */
    private void unconscious(ChessMonsterRenderState s, float age, float t) {
        float in = smooth(t / 12.0F);
        float breath = Mth.sin(age * 0.028F);
        this.chest.xRot += (0.04F * breath - 0.12F) * in;
        this.neck.xRot -= (0.03F * breath + 0.1F) * in;
        this.head.zRot += 0.75F * s.side * in;
        this.head.xRot -= 0.25F * in;
        this.jaw.xRot += (0.42F + breath * 0.04F) * in;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            boolean bent = k == s.side;
            a.arm.zRot += (1.25F + (bent ? 0.35F : 0.0F)) * k * in;
            a.arm.xRot -= (bent ? 0.4F : 0.0F) * in;
            a.forearm.xRot -= (bent ? 0.9F : 0.2F) * in;
            a.hand.yRot += 0.8F * k * in;
            for (int f = 0; f < 3; f++) {
                a.fingers[f].xRot += (0.5F + f * 0.15F) * in;
            }
        }
        // one knee up, the other leg flat and turned out
        Leg up = s.side > 0 ? this.leftLeg : this.rightLeg;
        Leg flat = s.side > 0 ? this.rightLeg : this.leftLeg;
        float k = s.side > 0 ? -1.0F : 1.0F;   // side sign of the raised leg
        up.thigh.xRot -= 0.75F * in;
        up.thigh.zRot += 0.35F * k * in;
        up.shin.xRot += 1.3F * in;
        up.foot.xRot -= 0.5F * in;
        flat.thigh.zRot -= 0.3F * k * in;
        flat.foot.zRot -= 0.6F * k * in;
        // a rare finger twitch
        int step = (int) (age / 50.0F);
        if (hash(step, s.seed) > 0.75F) {
            float tw = Math.max(0.0F, Mth.sin((age - step * 50.0F) * 0.6F));
            this.rightArm.fingers[1].xRot += tw * 0.6F * in;
        }
    }

    /**
     * Night 7 secret ending: frozen mid-lunge while stone creeps over it (60 ticks). Depends only on the
     * phase time (never on the age), so the statue block reproduces the exact frozen pose.
     */
    private void petrifying(ChessMonsterRenderState s, float t) {
        float in = smooth(t / 5.0F);
        float stiff = smooth(t / 60.0F);
        float tremble = (1.0F - stiff) * in;
        float n1 = noise(t * 2.3F, s.seed) * 0.07F * tremble;
        float n2 = noise(t * 2.9F, s.seed + 9.0F) * 0.07F * tremble;
        // always lunges with the right arm (the statue block has no per-entity side to copy)
        float side = 1.0F;
        crouch(0.38F * in);
        this.waist.xRot += 0.5F * in;
        this.chest.xRot += 0.2F * in + n1;
        this.chest.zRot += n2;
        this.neck.xRot -= 0.15F * in;
        // the head tips back in despair as the stone climbs, maw opening into a scream
        float despair = smooth(10.0F, 50.0F, t);
        this.head.xRot -= (0.5F + 0.4F * despair) * in + n1;
        this.head.zRot += 0.22F * side * in + n2;
        this.jaw.xRot += (0.45F + 0.6F * despair) * in;
        // lunging arms: the lead arm far forward, claws spread, the other trailing out to the side
        Arm lead = side > 0 ? this.rightArm : this.leftArm;
        Arm trail = side > 0 ? this.leftArm : this.rightArm;
        float lk = side > 0 ? 1.0F : -1.0F;
        lead.arm.xRot -= 1.85F * in + n1;
        lead.arm.zRot -= 0.18F * lk * in;
        lead.forearm.xRot -= 0.15F * in;
        lead.hand.xRot -= 0.25F * in;
        trail.arm.xRot -= 1.05F * in + n2;
        trail.arm.zRot -= 0.55F * lk * in;
        trail.forearm.xRot -= 0.75F * in;
        for (Arm a : new Arm[] {lead, trail}) {
            for (int f = 0; f < 3; f++) {
                a.fingers[f].zRot *= 1.0F + 2.5F * in;
                a.fingers[f].xRot += (0.25F + 0.2F * f) * in + n2 * 3.0F;
            }
            a.thumb.zRot *= 1.0F + in;
        }
        // mid-stride: the lead leg forward, the other pushing off behind
        Leg front = side > 0 ? this.rightLeg : this.leftLeg;
        Leg back = side > 0 ? this.leftLeg : this.rightLeg;
        front.thigh.xRot -= 0.55F * in;
        front.shin.xRot += 0.35F * in;
        back.thigh.xRot += 0.5F * in;
        back.shin.xRot += 0.45F * in;
        back.foot.xRot += 0.4F * in;
    }

    // ------------------------------------------------------------------ part groups

    private static final class Arm {
        final ModelPart arm;
        final ModelPart forearm;
        final ModelPart hand;
        final ModelPart thumb;
        final ModelPart[] fingers = new ModelPart[3];

        Arm(ModelPart chest, String side, float sign) {
            this.arm = chest.getChild(side + "_arm");
            this.forearm = this.arm.getChild(side + "_forearm");
            this.hand = this.forearm.getChild(side + "_hand");
            this.thumb = this.hand.getChild(side + "_thumb");
            for (int i = 0; i < 3; i++) {
                this.fingers[i] = this.hand.getChild(side + "_finger_" + i);
            }
        }
    }

    private static final class Leg {
        final ModelPart thigh;
        final ModelPart shin;
        final ModelPart foot;

        Leg(ModelPart hips, String side) {
            this.thigh = hips.getChild(side + "_leg");
            this.shin = this.thigh.getChild(side + "_shin");
            this.foot = this.shin.getChild(side + "_foot");
        }
    }
}
