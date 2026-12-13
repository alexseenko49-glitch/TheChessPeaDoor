package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.ChessPieceRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Base of the living chess piece models. Every piece has the same part skeleton:
 * {@code root (feet, y=24) -> body (pivot at the base) -> upper (pivot at the waist/collar) -> head}.
 * Pieces have no legs: they hop/glide, squash and stretch ({@code body.yScale}), lean and tumble.
 * Subclasses add their own geometry and piece-specific flourishes in {@link #animatePiece}.
 */
public abstract class ChessPieceModel<S extends ChessPieceRenderState> extends EntityModel<S> {
    protected static final float DEG = Mth.PI / 180.0F;

    private final ModelPart rootPart;
    protected final ModelPart body;
    protected final ModelPart upper;
    protected final ModelPart head;
    private final PoseBlender blender;

    /** How a piece moves when walking. */
    protected enum Gait {
        /** Small bouncy hops (pawn). */
        HOP,
        /** Heavy thudding hops with a side-to-side rock (rook). */
        STOMP,
        /** Rocking-horse canter (knight). */
        CANTER,
        /** Smooth gliding with a forward lean and bob (bishop, queen). */
        GLIDE,
        /** Slow waddling shuffle (king). */
        SHUFFLE
    }

    protected ChessPieceModel(ModelPart root) {
        super(root);
        this.rootPart = root.getChild("root");
        this.body = this.rootPart.getChild("body");
        this.upper = this.body.getChild("upper");
        this.head = this.upper.getChild("head");
        this.blender = new PoseBlender(this.allParts());
    }

    protected abstract Gait gait();

    /** Moves the pose to the {@code upper} part's pivot (after setupAnim), e.g. to hang a held item on the piece. */
    public void translateToUpper(PoseStack poseStack) {
        this.root().translateAndRotate(poseStack);
        this.rootPart.translateAndRotate(poseStack);
        this.body.translateAndRotate(poseStack);
        this.upper.translateAndRotate(poseStack);
    }

    /**
     * v8: moves the pose to a part of the animated piece (after setupAnim): 0 = body (base pivot), 1 = upper,
     * 2 = head. Used to fit armour plates and the garrison pennant onto the piece.
     */
    public void translateTo(PoseStack poseStack, int level) {
        this.root().translateAndRotate(poseStack);
        this.rootPart.translateAndRotate(poseStack);
        this.body.translateAndRotate(poseStack);
        if (level >= 1) {
            this.upper.translateAndRotate(poseStack);
        }
        if (level >= 2) {
            this.head.translateAndRotate(poseStack);
        }
    }

    /** Piece-specific additions on top of the shared action pose. */
    protected abstract void animatePiece(S state, PieceAction action, float t);

    @Override
    public void setupAnim(S s) {
        super.setupAnim(s);
        float blendTicks = s.action == PieceAction.DASH || s.action == PieceAction.STUNNED ? 2.5F : 6.0F;
        if (s.previousAction != s.action && s.actionTime < blendTicks) {
            applyAction(s, s.previousAction, s.previousActionTime);
            this.blender.save();
            this.resetPose();
            applyAction(s, s.action, s.actionTime);
            this.blender.blendFromSaved(smooth(s.actionTime / blendTicks));
        } else {
            applyAction(s, s.action, s.actionTime);
        }
        if (!PoseBlender.allFinite(this.allParts())) {
            // never hand the renderer NaN/Infinity (garbled geometry, section 38): fall back to the rest pose
            this.resetPose();
        }
    }

    private void applyAction(S s, PieceAction action, float t) {
        float age = s.ageInTicks;
        switch (action) {
            case IDLE, COMMAND, PROMOTE -> idle(s, age, 1.0F);
            case WALK -> idle(s, age, 0.4F);
            case WINDUP -> windup(s, age, t);
            case DASH -> dash(s, age, t);
            case LEAP -> leap(s, t);
            case STUNNED -> stunned(s, age, t);
            case HIDE -> hide(s, age, t);
            case PEEK -> peek(s, age, t);
            case EAT -> eat(s, age, t);
            case BUILD -> build(s, age, t);
            case CRAFT -> craft(s, age, t);
            case THROW -> throwPose(s, age, t);
            case SLEEP -> sleep(s, age, t);
            default -> {
            }
        }
        if (action != PieceAction.DASH && action != PieceAction.LEAP && action != PieceAction.STUNNED
                && action != PieceAction.HIDE && action != PieceAction.SLEEP) {
            walk(s);
        }
        animatePiece(s, action, t);
        if (action != PieceAction.STUNNED && action != PieceAction.SLEEP) {
            look(s, action == PieceAction.HIDE ? 0.3F : 1.0F);
        }
    }

    // ------------------------------------------------------------------ shared poses

    protected void look(S s, float weight) {
        this.head.yRot += Mth.clamp(s.yRot, -80.0F, 80.0F) * DEG * weight;
        this.head.xRot += Mth.clamp(s.xRot, -35.0F, 35.0F) * DEG * 0.6F * weight;
    }

    protected void squash(float yScale) {
        this.body.yScale *= yScale;
        float side = 1.0F / Mth.sqrt(Math.max(yScale, 0.2F));
        this.body.xScale *= side;
        this.body.zScale *= side;
    }

    private void idle(S s, float age, float amount) {
        squash(1.0F + Mth.sin(age * 0.1F + s.seed) * 0.012F * amount);
        this.body.zRot += Mth.sin(age * 0.045F + s.seed) * 0.02F * amount;
        this.upper.zRot += Mth.sin(age * 0.045F + s.seed - 0.6F) * 0.015F * amount;
    }

    /** Locomotion from the vanilla limb swing (works whether or not the server sets WALK). */
    private void walk(S s) {
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        if (speed < 0.01F) {
            return;
        }
        float pos = s.walkAnimationPos;
        switch (gait()) {
            case HOP -> {
                float hop = Math.abs(Mth.sin(pos * 0.75F));
                this.body.y -= hop * 3.0F * speed;
                squash(1.0F + (hop - 0.35F) * 0.22F * speed);
                this.body.xRot += 0.12F * speed;
                this.body.zRot += Mth.cos(pos * 0.75F) * 0.06F * speed;
            }
            case STOMP -> {
                float hop = Math.max(0.0F, Mth.sin(pos * 0.55F));
                float land = Math.max(0.0F, -Mth.sin(pos * 0.55F));
                this.body.y -= hop * 1.6F * speed;
                squash(1.0F - land * 0.1F * speed + hop * 0.04F * speed);
                this.body.zRot += Mth.sin(pos * 0.275F) * 0.08F * speed;
                this.upper.zRot -= Mth.sin(pos * 0.275F) * 0.04F * speed;
            }
            case CANTER -> {
                float c = Mth.sin(pos * 0.6F);
                this.body.xRot += c * 0.22F * speed;
                this.body.y -= Math.max(0.0F, c) * 2.0F * speed;
                this.upper.xRot -= c * 0.12F * speed;
                squash(1.0F + c * 0.05F * speed);
            }
            case GLIDE -> {
                this.body.xRot += 0.16F * speed;
                this.body.y -= (0.8F + Mth.sin(pos * 0.35F) * 0.6F) * speed;
                this.body.zRot += Mth.sin(pos * 0.2F) * 0.05F * speed;
                this.body.zScale *= 1.0F + 0.06F * speed;
            }
            case SHUFFLE -> {
                float w = Mth.sin(pos * 0.45F);
                this.body.zRot += w * 0.11F * speed;
                this.body.y -= Math.abs(w) * 0.8F * speed;
                this.upper.zRot -= w * 0.05F * speed;
            }
        }
    }

    /** Telegraph before a dash/charge/leap: coil down, lean back, shiver. */
    private void windup(S s, float age, float t) {
        float in = smooth(t / 6.0F);
        float shiver = Mth.sin(age * 4.7F) * 0.035F + noise(age * 3.0F, s.seed) * 0.02F;
        this.body.xRot -= 0.26F * in;
        this.body.zRot += shiver * in;
        this.upper.xRot -= 0.08F * in;
        this.upper.zRot -= shiver * 0.8F * in;
        squash(1.0F - 0.11F * in);
        this.head.xRot -= 0.12F * in;
    }

    /** High-speed dash: lean into it and stretch along the travel direction. */
    private void dash(S s, float age, float t) {
        float in = smooth(t / 3.0F);
        this.body.xRot += 0.36F * in;
        this.upper.xRot += 0.08F * in;
        this.body.zScale *= 1.0F + 0.28F * in;
        this.body.xScale *= 1.0F - 0.1F * in;
        this.body.yScale *= 1.0F - 0.04F * in;
        this.body.zRot += Mth.sin(age * 3.1F) * 0.02F * in;
        this.body.y -= 0.6F * in;
    }

    /** Airborne arc: nose up while rising, nose down while falling. */
    private void leap(S s, float t) {
        float tilt = Mth.clamp(-s.verticalSpeed * 1.4F, -0.55F, 0.6F);
        this.body.xRot += s.airborne ? tilt : 0.0F;
        squash(s.verticalSpeed > 0.0F ? 1.12F : 1.04F);
        this.upper.xRot -= tilt * 0.3F;
    }

    /** Knocked back: tumbling wobble that settles; struggling when in water. */
    private void stunned(S s, float age, float t) {
        float decay = (float) Math.exp(-t / 22.0F);
        float knock = (float) Math.exp(-t / 7.0F);
        this.body.xRot += -0.55F * knock + Mth.cos(t * 0.7F) * 0.28F * decay;
        this.body.zRot += Mth.sin(t * 0.95F) * 0.55F * decay;
        this.upper.zRot -= Mth.sin(t * 0.95F - 0.7F) * 0.25F * decay;
        this.head.yRot += Mth.sin(t * 0.45F) * 0.9F * decay;
        this.head.zRot += Mth.sin(t * 0.6F) * 0.3F * decay;
        if (s.isInWater) {
            float thrash = noise(age * 2.5F, s.seed);
            this.body.zRot += thrash * 0.4F;
            this.body.xRot += noise(age * 2.1F, s.seed + 3.0F) * 0.3F;
            this.head.xRot -= 0.4F;
        }
    }

    /** Pressed flat against a trunk, unnaturally still. */
    private void hide(S s, float age, float t) {
        float in = smooth(t / 8.0F);
        this.body.xScale *= 1.0F - 0.14F * in;
        this.body.zScale *= 1.0F - 0.08F * in;
        this.body.yScale *= 1.0F - 0.03F * in + Mth.sin(age * 0.07F) * 0.006F;
        this.body.xRot += 0.06F * in;
        this.head.xRot += 0.12F * in;
    }

    /** Leaning sideways out from cover. */
    private void peek(S s, float age, float t) {
        float in = smooth(t / 7.0F);
        float side = s.side;
        this.body.zRot += 0.4F * side * in;
        this.upper.zRot += 0.14F * side * in;
        this.head.zRot -= 0.3F * side * in;
        this.head.zRot += Mth.sin(age * 0.05F) * 0.04F * in;
    }

    // ------------------------------------------------------------------ v8 white army work poses (§54-§57)

    /** Hammer cycle of BUILD: 0..1 per 10 ticks (2 blocks/s for the army), strikes at 0.62. */
    public static float buildPhase(float t) {
        return (t / 10.0F) % 1.0F;
    }

    /** Raise (0..0.55) -> smash (0.55..0.62) -> rebound: -1 = raised high, +1 = struck down. */
    public static float hammer(float phase) {
        if (phase < 0.55F) {
            return -smooth(phase / 0.55F);
        }
        if (phase < 0.62F) {
            return -1.0F + 2.0F * ((phase - 0.55F) / 0.07F);
        }
        return 1.0F - smooth((phase - 0.62F) / 0.38F);
    }

    /** Throw cycle of THROW: 0..1 per 10 ticks (one stack per 10 ticks, §54). */
    public static float throwPhase(float t) {
        return (t / 10.0F) % 1.0F;
    }

    /** -1 = wound back, +1 = follow-through after the fling. */
    public static float fling(float phase) {
        if (phase < 0.5F) {
            return -smooth(phase / 0.5F);
        }
        if (phase < 0.62F) {
            return -1.0F + 2.0F * ((phase - 0.5F) / 0.12F);
        }
        return 1.0F - smooth((phase - 0.62F) / 0.38F);
    }

    /** Eating: bobbing, head dipped towards the food, fast chewing squash of the head; happy wiggle at the end. */
    private void eat(S s, float age, float t) {
        float in = smooth(t / 5.0F);
        float chew = Mth.sin(t * 1.3F);
        this.body.y += -Math.abs(Mth.sin(t * 0.32F)) * 1.4F * in;
        squash(1.0F + Mth.sin(t * 0.64F) * 0.035F * in);
        this.upper.xRot += 0.18F * in;
        this.head.xRot += (0.32F + 0.06F * chew) * in;
        this.head.yScale *= 1.0F - 0.07F * Math.max(0.0F, chew) * in;
        this.head.xScale *= 1.0F + 0.04F * Math.max(0.0F, chew) * in;
        this.head.zScale *= 1.0F + 0.04F * Math.max(0.0F, chew) * in;
        float happy = smooth((t - 22.0F) / 6.0F);
        this.body.zRot += Mth.sin(t * 0.9F) * 0.09F * happy;
        this.head.zRot += Mth.sin(t * 0.9F + 1.0F) * 0.12F * happy;
    }

    /** Building: leans over the block and hammers it; the whole piece jolts on every strike. */
    private void build(S s, float age, float t) {
        float in = smooth(t / 5.0F);
        float h = hammer(buildPhase(t));
        float impact = Math.max(0.0F, h);
        this.body.xRot += (0.2F + 0.12F * h) * in;
        this.upper.xRot += (0.12F + 0.22F * h) * in;
        this.head.xRot += (0.22F - 0.1F * h) * in;
        this.body.zRot += 0.05F * s.side * in;
        squash(1.0F - 0.06F * impact * impact * in);
        this.body.y += impact * impact * 0.5F * in;
    }

    /** Crafting: busy side-to-side shuffle at the table, peering down, small fidgety hops. */
    private void craft(S s, float age, float t) {
        float in = smooth(t / 6.0F);
        float shuffle = Mth.sin(t * 0.55F);
        this.body.zRot += shuffle * 0.1F * in;
        this.body.yRot += Mth.sin(t * 0.27F + s.seed) * 0.22F * in;
        this.body.y -= Math.abs(Mth.sin(t * 1.1F)) * 0.9F * in;
        this.body.xRot += 0.12F * in;
        this.upper.zRot -= shuffle * 0.06F * in;
        this.head.xRot += (0.35F + Mth.sin(t * 0.8F) * 0.06F) * in;
        this.head.yRot += noise(t * 0.25F, s.seed) * 0.35F * in;
    }

    /** Throwing: leans back with the loot, then flings it forward and recoils. */
    private void throwPose(S s, float age, float t) {
        float in = smooth(t / 3.0F);
        float f = fling(throwPhase(t));
        this.body.xRot += 0.28F * f * in;
        this.upper.xRot += 0.2F * f * in;
        this.upper.yRot += -0.25F * f * s.side * in;
        this.head.xRot += -0.12F * f * in;
        squash(1.0F + 0.06F * Math.max(0.0F, -f) * in - 0.05F * Math.max(0.0F, f) * in);
    }

    // ------------------------------------------------------------------ v9 sleep (§60/§63)

    /** Slow breathing cycle of SLEEP: -1..1, about 5 s per breath. */
    public static float breath(ChessPieceRenderState s) {
        return Mth.sin(s.ageInTicks * 0.065F + s.seed);
    }

    /**
     * Asleep: tips over onto its side (towards {@code s.side}) over ~12 ticks, lifted by its base radius so it rests on
     * the ground and shifted back so it lies across its hitbox; the head rolls onto the "pillow"; the body swells and
     * settles with a slow breath. The closed-eye overlay is a render layer ({@code white_<kind>_sleep.png}).
     */
    private void sleep(S s, float age, float t) {
        float in = smooth(t / 12.0F);
        float side = s.side;
        float b = breath(s);
        this.body.zRot += (1.42F + 0.015F * b) * side * in;
        this.body.y -= 4.5F * in;
        this.body.x -= 5.0F * side * in;
        this.body.xScale *= 1.0F + 0.035F * b * in;
        this.body.zScale *= 1.0F + 0.035F * b * in;
        this.body.yScale *= 1.0F - 0.012F * b * in;
        this.upper.zRot += 0.06F * side * in;
        this.upper.xScale *= 1.0F + 0.02F * b * in;
        this.upper.zScale *= 1.0F + 0.02F * b * in;
        this.head.zRot += -0.22F * side * in;
        this.head.xRot += (0.18F + 0.03F * b) * in;
    }
}
