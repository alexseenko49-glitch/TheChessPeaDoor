package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.MinerRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Base of the three v3 miners: a living chess piece (shared skeleton and actions of {@link ChessPieceModel})
 * with stubby arms, a pickaxe in the right hand and a hard hat with a headlamp.
 *
 * <p>Arm/pickaxe poses: carried at the ready while idle/walking (arms swing with the gait), a full overhead
 * swing for {@code MINE} (wind-up, fast strike with a body lunge, recoil), arms flung up for {@code LEAP}
 * (plus a trampoline "boing" squash on landing), swept back for {@code DASH}, flailing when {@code STUNNED},
 * limp for {@code CRASHED}. The pickaxe hangs along the arm, so rotating the arm swings the whole tool.
 */
public abstract class MinerModel<S extends MinerRenderState> extends ChessPieceModel<S> {
    protected final ModelPart rightArm;
    protected final ModelPart leftArm;
    protected final ModelPart pickaxe;
    protected final ModelPart helmet;

    protected MinerModel(ModelPart root) {
        super(root);
        Function<String, ModelPart> part = root.createPartLookup();
        this.rightArm = part.apply("right_arm");
        this.leftArm = part.apply("left_arm");
        this.pickaxe = part.apply("pickaxe");
        this.helmet = part.apply("helmet");
    }

    /** Length of one pickaxe swing in ticks. */
    protected float swingPeriod() {
        return 12.0F;
    }

    @Override
    protected void animatePiece(S s, PieceAction action, float t) {
        float age = s.ageInTicks;
        // the ready pose: pick held out front, the free arm slightly forward
        this.rightArm.xRot -= 0.45F;
        this.pickaxe.xRot -= 0.95F;
        this.leftArm.xRot -= 0.25F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        if (speed > 0.01F && action != PieceAction.MINE) {
            float sw = Mth.sin(s.walkAnimationPos * 0.6F);
            this.rightArm.xRot += sw * 0.35F * speed;
            this.leftArm.xRot -= sw * 0.5F * speed;
            this.pickaxe.xRot += sw * 0.15F * speed;
        }
        // breathing / restless grip
        this.rightArm.zRot += Mth.sin(age * 0.08F + s.seed) * 0.03F;
        this.leftArm.zRot -= Mth.sin(age * 0.08F + s.seed + 1.0F) * 0.03F;
        switch (action) {
            case MINE -> mine(s, age, t);
            case LEAP -> leapArms(s, t);
            case DASH -> {
                float in = smooth(t / 3.0F);
                this.rightArm.xRot += 1.1F * in;
                this.leftArm.xRot += 1.2F * in;
                this.pickaxe.xRot += 0.6F * in;
                this.rightArm.zRot -= 0.25F * in;
                this.leftArm.zRot += 0.25F * in;
            }
            case WINDUP -> {
                float in = smooth(t / 6.0F);
                this.rightArm.xRot -= 1.4F * in;
                this.pickaxe.xRot += 0.4F * in;
                this.leftArm.xRot -= 0.6F * in;
                this.rightArm.zRot += noise(age * 3.0F, s.seed) * 0.08F * in;
            }
            case STUNNED -> {
                float decay = (float) Math.exp(-t / 18.0F);
                this.rightArm.xRot += Mth.sin(t * 0.9F) * 1.1F * decay;
                this.leftArm.xRot -= Mth.sin(t * 0.8F + 1.0F) * 1.1F * decay;
                this.rightArm.zRot -= 0.5F * decay;
                this.leftArm.zRot += 0.5F * decay;
                this.pickaxe.xRot += Mth.sin(t * 1.3F) * 0.6F * decay;
            }
            case CRASHED -> {
                // out cold: arms flopped, the pick dropped flat, a dazed twitch now and then
                this.rightArm.xRot += 0.35F;
                this.rightArm.zRot -= 0.9F;
                this.leftArm.zRot += 0.7F;
                this.leftArm.xRot += 0.25F;
                this.pickaxe.xRot += 0.9F;
                float p = (t + s.seed) % 40.0F;
                if (p < 4.0F) {
                    this.head.zRot += Mth.sin(p / 4.0F * Mth.PI) * 0.12F;
                    this.leftArm.zRot += Mth.sin(p / 4.0F * Mth.PI) * 0.2F;
                }
                this.head.yRot += Mth.sin(age * 0.12F) * 0.25F;
            }
            case IDLE -> {
                // now and then it taps the pickaxe against the ground
                float p = (age + s.seed * 5.0F) % 90.0F;
                if (p < 10.0F) {
                    float tap = Mth.sin(p / 10.0F * Mth.PI);
                    this.rightArm.xRot -= 0.5F * tap;
                    this.pickaxe.xRot += 0.4F * tap;
                }
            }
            default -> {
            }
        }
        land(s);
    }

    /** Overhead pickaxe swing: wind up behind the head, fast strike forward-down with a lunge, recoil. */
    private void mine(S s, float age, float t) {
        float period = swingPeriod();
        float p = ((t + s.seed) % period) / period;
        float arm;
        float pick;
        float lunge;
        if (p < 0.5F) {               // wind-up
            float k = smooth(p / 0.5F);
            arm = Mth.lerp(k, -0.9F, -2.95F);
            pick = Mth.lerp(k, -0.6F, 0.15F);
            lunge = -0.12F * k;
        } else if (p < 0.64F) {       // strike
            float k = (p - 0.5F) / 0.14F;
            k = k * k;
            arm = Mth.lerp(k, -2.95F, -0.55F);
            pick = Mth.lerp(k, 0.15F, -0.55F);
            lunge = Mth.lerp(k, -0.12F, 0.2F);
        } else {                      // impact shudder and recover
            float k = smooth((p - 0.64F) / 0.36F);
            float shudder = (1.0F - k) * Mth.sin((p - 0.64F) * 90.0F) * 0.06F;
            arm = Mth.lerp(k, -0.55F, -0.9F) + shudder;
            pick = Mth.lerp(k, -0.55F, -0.6F);
            lunge = Mth.lerp(k, 0.2F, 0.0F);
        }
        // undo the ready pose, then apply the swing
        this.rightArm.xRot += 0.45F + arm;
        this.pickaxe.xRot += 0.95F + pick;
        this.leftArm.xRot += 0.25F + arm * 0.55F;       // both hands help
        this.leftArm.zRot -= 0.25F;
        this.rightArm.zRot += 0.15F;
        this.body.xRot += lunge;
        this.upper.xRot += lunge * 0.6F;
        this.upper.yRot += -lunge * 0.5F;
    }

    private void leapArms(S s, float t) {
        float up = s.airborne ? smooth(t / 4.0F) : 0.0F;
        this.rightArm.xRot -= 2.2F * up;
        this.leftArm.xRot -= 2.4F * up;
        this.rightArm.zRot -= 0.45F * up;
        this.leftArm.zRot += 0.45F * up;
        this.pickaxe.xRot += 0.4F * up;
    }

    /** Trampoline landing: a deep squash that bounces back and wobbles out ("boing"). */
    private void land(S s) {
        float k = s.sinceLand;
        if (k >= 0.0F && k < 14.0F && !s.airborne) {
            float decay = (float) Math.exp(-k / 4.0F);
            float wobble = Mth.cos(k * 1.3F) * decay;
            squash(1.0F - 0.28F * wobble);
            this.head.y += 1.5F * wobble;
            this.rightArm.zRot -= 0.3F * wobble;
            this.leftArm.zRot += 0.3F * wobble;
        }
    }
}
