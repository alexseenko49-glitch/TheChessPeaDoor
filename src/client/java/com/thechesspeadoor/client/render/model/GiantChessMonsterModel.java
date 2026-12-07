package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.GiantChessMonsterRenderState;
import com.thechesspeadoor.entity.boss.BossPhase;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * The Giant Chess Monster boss (ARCHITECTURE.md §36): the very same part tree and texture as
 * {@link ChessMonsterModel} (baked from its layer), rendered x12 and sunk to the waist by the renderer, with its
 * own procedural animation per {@link BossPhase}.
 *
 * <p>Model space as in ChessMonsterModel (y down, front -z, the entity's right side is -x, feet at y = 24). The
 * ground line is at the hips' pivot (y = 3): the legs dangle in the mines, the hands rest on the ground about
 * 28 px (21 blocks at x12) in front of the body. Every phase pose is built on top of the looming stance and
 * holds/loops its end pose, so it works whatever the server's phase durations are; the timings below are the
 * beats the animations are designed around:
 * <ul>
 *   <li>SLAM_LEFT/RIGHT: raise 0-16 t, hover/tremble until 22, smash 22-26, impact shudder, arm stays down.</li>
 *   <li>SWEEP: arm swings out to the side 0-14, sweeps across the front 14-28, follow-through.</li>
 *   <li>ROAR: head thrown back + jaw open in 8 t, shaking; arms spread on the ground.</li>
 *   <li>GRAB: reach 0-12 (open hand), close 12-18, lift to the face 18-40.</li>
 *   <li>SUMMON: both arms up in 14 t, fists trembling, a heavy pump every 20 t.</li>
 *   <li>STAGGER: reels back 0-6, then slumps forward: head low near the ground (vulnerable), arms limp.</li>
 *   <li>EMERGING: arms burst up first and claw at the ground while the renderer raises the body.</li>
 *   <li>DYING: head back, arms clawing at the sky and slowly falling while it sinks.</li>
 * </ul>
 */
public class GiantChessMonsterModel extends EntityModel<GiantChessMonsterRenderState> {
    private static final float DEG = Mth.PI / 180.0F;
    /** Rest pose of the arms (added to the layer's pose): forward-down so the hands lie on the ground. */
    private static final float REST_ARM = -1.42F;
    private static final float REST_FOREARM = -0.12F;
    private static final float REST_HAND = 0.55F;

    private final ModelPart hips;
    private final ModelPart waist;
    private final ModelPart chest;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final Arm rightArm;
    private final Arm leftArm;
    private final ModelPart rightThigh;
    private final ModelPart leftThigh;
    private final PoseBlender blender;

    public GiantChessMonsterModel(ModelPart root) {
        super(root);
        ModelPart body = root.getChild("root");
        this.hips = body.getChild("hips");
        this.waist = this.hips.getChild("waist");
        this.chest = this.waist.getChild("chest");
        this.neck = this.chest.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rightArm = new Arm(this.chest, "right", 1.0F);
        this.leftArm = new Arm(this.chest, "left", -1.0F);
        this.rightThigh = this.hips.getChild("right_leg");
        this.leftThigh = this.hips.getChild("left_leg");
        this.blender = new PoseBlender(this.allParts());
    }

    @Override
    public void setupAnim(GiantChessMonsterRenderState s) {
        super.setupAnim(s);
        float blend = blendTicks(s.phase);
        if (s.previousPhase != s.phase && s.phaseTime < blend) {
            applyPhase(s, s.previousPhase, s.previousPhaseTime);
            this.blender.save();
            this.resetPose();
            applyPhase(s, s.phase, s.phaseTime);
            this.blender.blendFromSaved(smooth(s.phaseTime / blend));
        } else {
            applyPhase(s, s.phase, s.phaseTime);
        }
        if (!PoseBlender.allFinite(this.allParts())) {
            this.resetPose();
        }
    }

    private static float blendTicks(BossPhase phase) {
        return switch (phase) {
            case STAGGER -> 3.0F;
            case SLAM_LEFT, SLAM_RIGHT, SWEEP, GRAB -> 6.0F;
            default -> 10.0F;
        };
    }

    private void applyPhase(GiantChessMonsterRenderState s, BossPhase phase, float t) {
        float age = s.ageInTicks;
        stance(s, age);
        switch (phase) {
            case IDLE -> {
                restArm(this.rightArm, 1.0F, age, s.seed);
                restArm(this.leftArm, -1.0F, age, s.seed + 2.0F);
                look(s, 1.0F);
            }
            case SLAM_LEFT -> slam(s, this.leftArm, this.rightArm, -1.0F, t, age);
            case SLAM_RIGHT -> slam(s, this.rightArm, this.leftArm, 1.0F, t, age);
            case SWEEP -> sweep(s, t, age);
            case ROAR -> roar(s, t, age);
            case GRAB -> grab(s, t, age);
            case SUMMON -> summon(s, t, age);
            case STAGGER -> stagger(s, t, age);
            case EMERGING -> emerging(s, t, age);
            case DYING -> dying(s, t, age);
            // sinking to re-emerge elsewhere: the rising pose played as it goes down (arms clawing at the rim)
            case SINKING -> emerging(s, t, age);
        }
    }

    // ------------------------------------------------------------------ building blocks

    /** Looming stance: leaning over the ground, slow heavy breathing and sway; legs dangling below. */
    private void stance(GiantChessMonsterRenderState s, float age) {
        float breath = Mth.sin(age * 0.06F + s.seed);
        this.waist.xRot += 0.1F + breath * 0.02F;
        this.chest.xRot += 0.08F - breath * 0.03F;
        this.waist.zRot += Mth.sin(age * 0.025F + s.seed) * 0.04F;
        this.chest.zRot -= Mth.sin(age * 0.025F + s.seed - 0.8F) * 0.03F;
        this.neck.xRot += 0.1F;
        this.head.xRot += 0.15F;
        this.jaw.xRot += 0.06F + Math.max(0.0F, breath) * 0.05F;
        // underground: knees bent as if kneeling in the mines (keeps the legs compact under the surface)
        this.rightThigh.xRot -= 0.9F;
        this.leftThigh.xRot -= 0.9F;
    }

    private void look(GiantChessMonsterRenderState s, float w) {
        float yaw = Mth.clamp(s.yRot, -70.0F, 70.0F) * DEG * w;
        float pitch = Mth.clamp(s.xRot, -40.0F, 50.0F) * DEG * w;
        this.neck.yRot += yaw * 0.35F;
        this.head.yRot += yaw * 0.65F;
        this.head.xRot += pitch * 0.7F;
        this.chest.yRot += yaw * 0.15F;
    }

    /** Arm resting on the ground in front of its shoulder, long fingers splayed on the surface. */
    private void restArm(Arm a, float k, float age, float seed) {
        a.arm.xRot += REST_ARM;
        a.arm.zRot += 0.32F * k;
        a.forearm.xRot += REST_FOREARM;
        a.hand.xRot += REST_HAND;
        spread(a, k, 0.6F);
        // fingers drum on the ground now and then
        float p = (age + seed * 13.0F) % 70.0F;
        if (p < 12.0F) {
            for (int f = 0; f < 3; f++) {
                a.fingers[f].xRot -= Math.max(0.0F, Mth.sin((p - f * 2.5F) / 5.0F * Mth.PI)) * 0.5F;
            }
        }
    }

    private void spread(Arm a, float k, float amount) {
        for (int f = 0; f < 3; f++) {
            a.fingers[f].zRot *= 1.0F + 1.6F * amount;
            a.fingers[f].xRot -= 0.5F * amount;
        }
        a.thumb.zRot *= 1.0F + 0.5F * amount;
    }

    private void fist(Arm a, float amount) {
        for (int f = 0; f < 3; f++) {
            a.fingers[f].xRot -= 1.6F * amount;
            a.fingers[f].zRot *= 1.0F - 0.6F * amount;
        }
        a.thumb.xRot -= 1.0F * amount;
        a.thumb.zRot *= 1.0F - 0.5F * amount;
    }

    /** Arm raised high overhead (amount 0..1 from the rest pose). */
    private void raised(Arm a, float k, float amount) {
        a.arm.xRot += REST_ARM + (-3.05F - REST_ARM) * amount;
        a.arm.zRot += 0.32F * k * (1.0F - amount) + 0.2F * k * amount;
        a.forearm.xRot += REST_FOREARM + (-0.55F - REST_FOREARM) * amount;
        a.hand.xRot += REST_HAND * (1.0F - amount);
    }

    // ------------------------------------------------------------------ phases

    private void slam(GiantChessMonsterRenderState s, Arm a, Arm other, float k, float t, float age) {
        restArm(other, -k, age, s.seed);
        // aim: the slamming arm follows where the head looks
        float aim = Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG;
        float up = t < 16.0F ? smooth(t / 16.0F) : t < 22.0F ? 1.0F : 1.0F - smooth((t - 22.0F) / 4.0F);
        float down = t < 22.0F ? 0.0F : smooth((t - 22.0F) / 4.0F);
        float tremble = t > 12.0F && t < 22.0F ? noise(age * 4.0F, s.seed) * 0.05F : 0.0F;
        raised(a, k, up);
        a.arm.xRot += tremble;
        a.arm.yRot += aim * 0.6F * Math.max(up, down);
        fist(a, Math.max(up, down));
        if (down > 0.0F) {
            // smashed down: the arm thrown further forward, straight, the fist on the ground
            a.arm.xRot += -0.3F * down;
            a.forearm.xRot += 0.3F * down;
            a.hand.xRot += -0.65F * down + 0.4F * down;
            float shudder = t > 26.0F ? (float) Math.exp(-(t - 26.0F) / 5.0F) : 0.0F;
            a.arm.xRot += Mth.sin((t - 26.0F) * 1.9F) * 0.05F * shudder;
            this.chest.xRot += 0.06F * down + 0.04F * shudder;
        }
        // the body coils with the raise and throws its weight into the slam
        this.chest.zRot += 0.12F * k * up - 0.08F * k * down;
        this.chest.yRot -= 0.15F * k * up;
        this.waist.xRot -= 0.12F * up;
        this.waist.xRot += 0.06F * down;
        this.jaw.xRot += 0.35F * up + 0.5F * down * (t < 30.0F ? 1.0F : 0.4F);
        look(s, 0.8F);
    }

    private void sweep(GiantChessMonsterRenderState s, float t, float age) {
        // the right arm sweeps from its side across the front to the far side
        Arm a = this.rightArm;
        restArm(this.leftArm, -1.0F, age, s.seed);
        float out = smooth(t / 14.0F);
        float across = smooth((t - 14.0F) / 14.0F);
        // the hand drags along the ground: from far out on its right side across the front to the left side
        a.arm.xRot += REST_ARM;
        float yaw = 1.0F * out - 2.1F * across;
        a.arm.yRot += yaw;
        a.arm.zRot -= (yaw > 0.0F ? 0.6F : 0.3F) * Mth.sin(yaw);       // keep the hand down on the ground when it points sideways
        a.forearm.xRot += REST_FOREARM;
        a.hand.xRot += REST_HAND;
        spread(a, 1.0F, 1.0F);
        this.chest.yRot += 0.35F * out - 0.75F * across;
        this.waist.yRot += 0.1F * out - 0.25F * across;
        this.chest.zRot += 0.1F * out - 0.1F * across;
        this.jaw.xRot += 0.3F * across;
        look(s, 0.5F);
    }

    private void roar(GiantChessMonsterRenderState s, float t, float age) {
        float in = smooth(t / 8.0F);
        float shake = in * (0.7F + 0.3F * smooth(t / 30.0F));
        float tr = noise(age * 5.5F, s.seed) * 0.05F * shake;
        restArm(this.rightArm, 1.0F, age, s.seed);
        restArm(this.leftArm, -1.0F, age, s.seed + 2.0F);
        // arms pushed wide apart, clawing the ground
        this.rightArm.arm.zRot += 0.35F * in;
        this.leftArm.arm.zRot -= 0.35F * in;
        this.rightArm.arm.xRot += 0.8F * in;
        this.leftArm.arm.xRot += 0.8F * in;
        this.chest.xRot -= 0.45F * in;
        this.waist.xRot -= 0.25F * in;
        this.neck.xRot -= 0.4F * in;
        this.head.xRot -= 0.75F * in + tr;
        this.head.zRot += tr * 1.5F;
        this.jaw.xRot += (1.0F + Mth.sin(age * 1.7F) * 0.06F) * in;
        this.chest.zRot += tr;
    }

    private void grab(GiantChessMonsterRenderState s, float t, float age) {
        Arm a = this.rightArm;
        restArm(this.leftArm, -1.0F, age, s.seed);
        float aim = Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG;
        float reach = smooth(t / 12.0F);
        float close = smooth((t - 12.0F) / 6.0F);
        float lift = smooth((t - 18.0F) / 22.0F);
        // reach: the arm stretched far forward along the ground, hand open
        a.arm.xRot += REST_ARM - 0.12F * reach;
        a.arm.zRot += 0.32F - 0.25F * reach;
        a.arm.yRot += aim * 0.7F * reach;
        a.forearm.xRot += -0.3F + 0.3F * reach;
        a.hand.xRot += 0.65F - 0.2F * reach;
        spread(a, 1.0F, reach * (1.0F - close));
        fist(a, close * 0.85F);
        // lift: bring the closed hand up in front of the face
        a.arm.xRot += -1.0F * lift;
        a.forearm.xRot += -1.2F * lift;
        a.arm.zRot += -0.2F * lift;
        a.arm.yRot += -aim * 0.5F * lift + 0.25F * lift;
        a.hand.xRot += -0.5F * lift;
        this.chest.xRot += 0.04F * reach - 0.2F * lift;
        this.chest.yRot += aim * 0.25F * reach;
        this.head.xRot += 0.2F * lift;
        this.jaw.xRot += 0.4F * lift + Mth.sin(age * 0.9F) * 0.05F * lift;
        look(s, 1.0F - lift);
    }

    private void summon(GiantChessMonsterRenderState s, float t, float age) {
        float up = smooth(t / 14.0F);
        float pump = t > 14.0F ? Math.max(0.0F, Mth.sin((t - 14.0F) / 20.0F * Mth.TWO_PI)) : 0.0F;
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            raised(a, k, up * (1.0F - 0.2F * pump));
            a.arm.zRot += 0.35F * k * up;
            a.arm.xRot += noise(age * 3.0F, s.seed + k) * 0.04F * up;
            fist(a, up);
        }
        this.chest.xRot -= 0.3F * up + 0.1F * pump;
        this.head.xRot -= 0.5F * up;
        this.jaw.xRot += 0.6F * up + 0.3F * pump;
        this.waist.xRot += 0.15F * pump;
    }

    private void stagger(GiantChessMonsterRenderState s, float t, float age) {
        float reel = t < 6.0F ? smooth(t / 3.0F) * (1.0F - smooth((t - 3.0F) / 3.0F)) : 0.0F;
        float slump = smooth((t - 3.0F) / 8.0F);
        float wob = (float) Math.exp(-t / 25.0F);
        restArm(this.rightArm, 1.0F, age, s.seed);
        restArm(this.leftArm, -1.0F, age, s.seed + 2.0F);
        // reel back, then slump forward: the head hangs low over the ground, within reach
        this.waist.xRot += -0.4F * reel + 0.45F * slump;
        this.chest.xRot += -0.25F * reel + 0.4F * slump;
        this.neck.xRot += 0.35F * slump;
        this.head.xRot += 0.2F * slump;
        this.head.zRot += Mth.sin(t * 0.35F) * 0.25F * wob + 0.15F * slump;
        this.jaw.xRot += 0.45F * slump;
        // arms go limp, elbows buckle
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            a.arm.xRot += -0.85F * slump;
            a.arm.zRot += 0.25F * k * slump;
            a.forearm.xRot -= 0.45F * slump;
            a.hand.xRot += 0.2F * slump;
        }
        this.chest.zRot += Mth.sin(t * 0.5F) * 0.08F * wob;
    }

    private void emerging(GiantChessMonsterRenderState s, float t, float age) {
        float p = s.emerge;
        float burst = smooth(p / 0.35F);
        float claw = smooth((p - 0.35F) / 0.5F);
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float phase = a == this.rightArm ? 0.0F : 1.7F;
            // first straight up through the surface, then hauling itself out against the ground
            raised(a, k, burst * (1.0F - claw));
            a.arm.xRot += Mth.sin(age * 0.25F + phase) * 0.15F * claw;
            a.forearm.xRot += Mth.sin(age * 0.25F + phase + 0.6F) * 0.2F * claw;
            fist(a, burst * (1.0F - claw));
            spread(a, k, claw);
        }
        this.head.xRot -= 0.5F * (1.0F - claw);
        this.jaw.xRot += 0.7F * (1.0F - claw);
        this.chest.zRot += Mth.sin(age * 0.25F) * 0.1F * claw;
        this.waist.xRot += 0.15F * claw;
    }

    private void dying(GiantChessMonsterRenderState s, float t, float age) {
        float in = smooth(t / 10.0F);
        float fall = smooth((t - 30.0F) / 50.0F);
        for (Arm a : new Arm[] {this.rightArm, this.leftArm}) {
            float k = a == this.rightArm ? 1.0F : -1.0F;
            float phase = a == this.rightArm ? 0.0F : 2.1F;
            raised(a, k, in * (0.85F - 0.6F * fall));
            a.arm.zRot += 0.5F * k * in;
            a.arm.xRot += Mth.sin(age * 0.3F + phase) * 0.2F * in * (1.0F - fall);
            spread(a, k, in);
        }
        this.chest.xRot -= 0.4F * in;
        this.head.xRot -= 0.8F * in;
        this.head.zRot += noise(age * 2.0F, s.seed) * 0.15F * in;
        this.jaw.xRot += 1.0F * in;
    }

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
}
