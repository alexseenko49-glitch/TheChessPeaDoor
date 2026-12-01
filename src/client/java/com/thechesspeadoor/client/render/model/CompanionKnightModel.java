package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.CompanionKnightRenderState;
import com.thechesspeadoor.entity.companion.KnightMood;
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
 * The generator knight: an old, scuffed cream plastic chess knight (25 px tall, hitbox 0.8 x 1.6) that
 * gained a soul in the 1992 experiment. Separate eye parts sit on the forehead above the muzzle: round
 * eyes whose openness/size follow the mood, and "smiling" upside-down arcs (^ ^) once it is freed.
 * While captive, three cables are plugged into its body and it lies on its side (the renderer tips it
 * over by {@code lie}).
 *
 * <p>Lying on its side, the model's +x side faces the ground: a negative {@code zRot} on the neck
 * lifts the head off the floor and a positive head {@code yRot} turns the muzzle up toward the player.
 *
 * <p>Every cube is named; tools/textures reads this file to paint the 64x64 texture.
 */
public class CompanionKnightModel extends EntityModel<CompanionKnightRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart upper;
    private final ModelPart head;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightEye;
    private final ModelPart leftEye;
    private final ModelPart rightSmile;
    private final ModelPart leftSmile;
    private final ModelPart[] cables;
    private final ModelPart[] cableEnds;
    private final PoseBlender blender;

    public CompanionKnightModel(ModelPart root) {
        super(root);
        this.body = root.getChild("root").getChild("body");
        this.upper = this.body.getChild("upper");
        this.head = this.upper.getChild("head");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightEye = this.head.getChild("right_eye");
        this.leftEye = this.head.getChild("left_eye");
        this.rightSmile = this.head.getChild("right_smile");
        this.leftSmile = this.head.getChild("left_smile");
        this.cables = new ModelPart[] {this.body.getChild("cable_0"), this.body.getChild("cable_1"), this.upper.getChild("cable_2")};
        this.cableEnds = new ModelPart[] {this.cables[0].getChild("cable_0_end"), this.cables[1].getChild("cable_1_end")};
        this.blender = new PoseBlender(this.allParts());
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -5.0F, -2.0F, -5.0F, 10, 2, 10, 0, 13)
                .addBox("base_ring", -4.0F, -4.0F, -4.0F, 8, 2, 8, 0, 25)
                .addBox("chest", -3.0F, -11.0F, -3.0F, 6, 7, 6, 26, 0),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("neck", -2.5F, -6.0F, -2.5F, 5, 6, 5, 40, 13)
                .addBox("mane", -0.5F, -7.0F, 2.0F, 1, 8, 2, 50, 0),
                PartPose.offsetAndRotation(0.0F, -11.0F, 0.0F, 0.12F, 0.0F, 0.0F));
        PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -3.0F, -6.0F, -4.0F, 6, 6, 7, 0, 0)
                .addBox("muzzle", -2.0F, -3.0F, -8.0F, 4, 4, 4, 0, 35)
                .addBox("forelock", -0.5F, -7.0F, -3.0F, 1, 1, 5, 48, 35),
                PartPose.offsetAndRotation(0.0F, -6.0F, -0.5F, -0.12F, 0.0F, 0.0F));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .addBox("ear_r", -0.5F, -2.0F, -0.5F, 1, 2, 1, 60, 13),
                PartPose.offsetAndRotation(-2.0F, -6.0F, 1.0F, -0.15F, 0.0F, 0.2F));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .addBox("ear_l", -0.5F, -2.0F, -0.5F, 1, 2, 1, 60, 35),
                PartPose.offsetAndRotation(2.0F, -6.0F, 1.0F, -0.15F, 0.0F, -0.2F));
        head.addOrReplaceChild("right_eye", CubeListBuilder.create()
                .addBox("r_eye", -1.0F, -1.0F, -0.5F, 2, 2, 1, 0, 43),
                PartPose.offset(-1.6F, -4.5F, -4.0F));
        head.addOrReplaceChild("left_eye", CubeListBuilder.create()
                .addBox("l_eye", -1.0F, -1.0F, -0.5F, 2, 2, 1, 6, 43),
                PartPose.offset(1.6F, -4.5F, -4.0F));
        head.addOrReplaceChild("right_smile", CubeListBuilder.create()
                .addBox("r_smile_a", -1.5F, 0.0F, -0.5F, 1, 1, 1, 38, 43)
                .addBox("r_smile_b", -0.5F, -1.0F, -0.5F, 1, 1, 1, 42, 43)
                .addBox("r_smile_c", 0.5F, 0.0F, -0.5F, 1, 1, 1, 46, 43),
                PartPose.offset(-1.6F, -4.5F, -4.0F));
        head.addOrReplaceChild("left_smile", CubeListBuilder.create()
                .addBox("l_smile_a", -1.5F, 0.0F, -0.5F, 1, 1, 1, 50, 43)
                .addBox("l_smile_b", -0.5F, -1.0F, -0.5F, 1, 1, 1, 54, 43)
                .addBox("l_smile_c", 0.5F, 0.0F, -0.5F, 1, 1, 1, 58, 43),
                PartPose.offset(1.6F, -4.5F, -4.0F));

        // ---- captive: cables plugged into its back, its right flank and its neck
        PartDefinition cable0 = body.addOrReplaceChild("cable_0", CubeListBuilder.create()
                .addBox("plug_0", -1.0F, -1.0F, 0.0F, 2, 2, 1, 12, 43)
                .addBox("cable_0_a", -0.5F, -0.5F, 1.0F, 1, 1, 6, 50, 25),
                PartPose.offsetAndRotation(0.0F, -7.0F, 3.0F, 0.35F, 0.0F, 0.0F));
        cable0.addOrReplaceChild("cable_0_end", CubeListBuilder.create()
                .addBox("cable_0_b", -0.5F, -0.5F, 0.0F, 1, 1, 7, 16, 35),
                PartPose.offsetAndRotation(0.0F, 0.0F, 7.0F, 0.6F, 0.0F, 0.0F));
        PartDefinition cable1 = body.addOrReplaceChild("cable_1", CubeListBuilder.create()
                .addBox("plug_1", -1.0F, -1.0F, -1.0F, 1, 2, 2, 56, 0)
                .addBox("cable_1_a", -7.0F, -0.5F, -0.5F, 6, 1, 1, 24, 43),
                PartPose.offsetAndRotation(-3.0F, -6.0F, 0.5F, 0.0F, -0.3F, 0.25F));
        cable1.addOrReplaceChild("cable_1_end", CubeListBuilder.create()
                .addBox("cable_1_b", -0.5F, -0.5F, 0.0F, 1, 1, 7, 32, 35),
                PartPose.offsetAndRotation(-7.0F, 0.0F, 0.0F, 0.25F, 0.0F, 0.0F));
        upper.addOrReplaceChild("cable_2", CubeListBuilder.create()
                .addBox("plug_2", -1.0F, -1.0F, 0.0F, 2, 2, 1, 18, 43)
                .addBox("cable_2_a", -0.5F, -0.5F, 1.0F, 1, 1, 8, 32, 25),
                PartPose.offsetAndRotation(0.0F, -3.0F, 2.5F, -0.55F, 0.2F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    // =====================================================================================
    // animation
    // =====================================================================================

    @Override
    public void setupAnim(CompanionKnightRenderState s) {
        super.setupAnim(s);
        boolean captive = s.mood.isCaptive();
        for (ModelPart cable : this.cables) {
            cable.visible = captive;
        }
        boolean smiling = s.mood == KnightMood.FREED;
        this.rightSmile.visible = smiling;
        this.leftSmile.visible = smiling;
        this.rightEye.visible = !smiling;
        this.leftEye.visible = !smiling;

        float blendTicks = switch (s.mood) {
            case CAPTIVE_STARTLED, POUNCING -> 2.5F;
            default -> 8.0F;
        };
        if (s.previousMood != s.mood && s.moodTime < blendTicks) {
            applyMood(s, s.previousMood, s.previousMoodTime);
            this.blender.save();
            this.resetPose();
            applyMood(s, s.mood, s.moodTime);
            this.blender.blendFromSaved(smooth(s.moodTime / blendTicks));
        } else {
            applyMood(s, s.mood, s.moodTime);
        }
    }

    private void applyMood(CompanionKnightRenderState s, KnightMood mood, float t) {
        float age = s.ageInTicks;
        switch (mood) {
            case CAPTIVE_DORMANT -> dormant(s, age);
            case CAPTIVE_NOTICE -> notice(s, age, t);
            case CAPTIVE_STARTLED -> startled(s, age, t);
            case CAPTIVE_TWITCH -> twitch(s, age, t);
            case CAPTIVE_APPROACH_FOOD -> approachFood(s, age);
            case CAPTIVE_EATING -> eating(s, age);
            case CAPTIVE_REST -> rest(s, age, t);
            case CAPTIVE_BUMP -> bump(s, age, t);
            case FREED -> freed(s, age, t);
            case POUNCING -> pouncing(s, age, t);
            case PINNING -> pinning(s, age, t);
        }
        if (mood.isCaptive()) {
            cableSway(age, s.seed);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Round eyes: openness (vertical squash, 0 = shut) and overall size. */
    private void eyes(float open, float size) {
        float o = Math.max(0.08F, open);
        this.rightEye.xScale = size;
        this.leftEye.xScale = size;
        this.rightEye.yScale = size * o;
        this.leftEye.yScale = size * o;
        this.rightEye.zScale = 1.0F;
        this.leftEye.zScale = 1.0F;
    }

    /** Smiling arcs (^ ^) of the given size. */
    private void smile(float size) {
        this.rightSmile.xScale = size;
        this.rightSmile.yScale = size;
        this.leftSmile.xScale = size;
        this.leftSmile.yScale = size;
    }

    /** A blink every few seconds: multiplies the openness. */
    private static float blink(float age, float seed) {
        float p = (age + seed * 3.0F) % 97.0F;
        return p < 4.0F ? Math.abs(p - 2.0F) / 2.0F : 1.0F;
    }

    private void breathe(float age, float amount) {
        float b = Mth.sin(age * 0.05F);
        this.upper.zRot += b * 0.015F * amount;
        this.body.xScale = 1.0F + b * 0.012F * amount;
        this.body.zScale = 1.0F + b * 0.012F * amount;
    }

    private void cableSway(float age, float seed) {
        this.cables[0].xRot += Mth.sin(age * 0.04F + seed) * 0.04F;
        this.cables[1].yRot += Mth.sin(age * 0.035F + seed + 1.0F) * 0.05F;
        this.cables[2].xRot += Mth.sin(age * 0.045F + seed + 2.0F) * 0.04F;
        this.cableEnds[0].xRot += Mth.sin(age * 0.05F + seed + 3.0F) * 0.06F;
        this.cableEnds[1].xRot += Mth.sin(age * 0.05F + seed + 4.0F) * 0.06F;
    }

    private void look(CompanionKnightRenderState s, float weight) {
        this.head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG * weight;
        this.head.xRot += Mth.clamp(s.xRot, -40.0F, 40.0F) * DEG * weight;
    }

    // ------------------------------------------------------------------ captive moods (lying on the side)

    /** Asleep in the chamber: eyes all but shut, the faintest breathing. */
    private void dormant(CompanionKnightRenderState s, float age) {
        breathe(age, 1.0F);
        eyes(0.12F, 1.0F);
    }

    /** Noticed the player: eyes open a little, lifts its head, looks up at them, then lowers its gaze. */
    private void notice(CompanionKnightRenderState s, float age, float t) {
        breathe(age, 0.7F);
        float lower = smooth(70.0F, 95.0F, t);
        float open = 0.12F + 0.38F * smooth(t / 12.0F) - 0.18F * lower;
        eyes(open * blink(age, s.seed), 1.05F);
        float lift = smooth(8.0F, 25.0F, t) * (1.0F - 0.7F * lower);
        this.upper.zRot -= 0.3F * lift;
        this.head.zRot -= 0.12F * lift;
        float look = smooth(15.0F, 30.0F, t);
        this.head.yRot += 0.45F * look * (1.0F - lower) - 0.25F * lower;
        // it tries to make a sound: the muzzle quivers
        if (t > 32.0F && t < 48.0F) {
            this.head.xRot += Mth.sin(t * 2.2F) * 0.035F;
        }
    }

    /** An arrow hit the glass: jolts, recoils, eyes wide and trembling. */
    private void startled(CompanionKnightRenderState s, float age, float t) {
        float jolt = t < 8.0F ? Mth.sin(t / 8.0F * Mth.PI) : 0.0F;
        float tremble = 1.0F - smooth(t / 80.0F);
        this.body.y -= 2.5F * jolt;
        this.upper.zRot -= 0.5F * jolt + 0.1F;
        this.body.z += 2.0F * smooth(t / 6.0F);
        this.body.x += noise(age * 5.0F, s.seed) * 0.45F * tremble;
        this.upper.zRot += noise(age * 4.0F, s.seed + 3.0F) * 0.07F * tremble;
        this.head.yRot += 0.2F + noise(age * 3.0F, s.seed + 6.0F) * 0.1F * tremble;
        eyes(1.0F - 0.15F * smooth(40.0F, 80.0F, t), 1.4F);
    }

    /** The player lingered: now and then a barely visible shiver of a few pixels. */
    private void twitch(CompanionKnightRenderState s, float age, float t) {
        breathe(age, 1.0F);
        eyes(0.2F * blink(age, s.seed), 1.0F);
        float p = t % 45.0F;
        if (p < 6.0F) {
            float shiver = Mth.sin(p / 6.0F * Mth.PI);
            this.body.x += noise(age * 9.0F, s.seed) * 0.35F * shiver;
            this.upper.zRot += noise(age * 7.0F, s.seed + 2.0F) * 0.05F * shiver;
            this.head.yRot += 0.05F * shiver;
        }
    }

    /** Food dropped through the hatch: eyes wide, it shuffles over on its side. */
    private void approachFood(CompanionKnightRenderState s, float age) {
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 3.0F);
        float wig = Mth.sin(s.walkAnimationPos * 1.2F);
        this.upper.zRot -= 0.12F + 0.08F * wig * speed;
        this.body.z -= Math.max(0.0F, wig) * 0.8F * speed;
        this.body.zRot += wig * 0.04F * speed;
        this.head.yRot -= 0.1F;
        breathe(age, 0.6F);
        eyes(blink(age, s.seed), 1.25F);
    }

    /** Eating: propped up, the head bobs down to the food. */
    private void eating(CompanionKnightRenderState s, float age) {
        float bob = Math.max(0.0F, Mth.sin(age * 0.45F));
        this.upper.zRot -= 0.12F;
        this.head.yRot -= 0.15F + 0.35F * bob;
        this.head.zRot += Mth.sin(age * 0.9F) * 0.04F;
        eyes(0.75F * blink(age, s.seed), 1.1F);
    }

    /** Lying down again after eating: eyes slowly closing, deep slow breaths. */
    private void rest(CompanionKnightRenderState s, float age, float t) {
        float settle = smooth(t / 60.0F);
        this.upper.zRot += Mth.sin(age * 0.04F) * 0.03F;
        breathe(age * 0.8F, 1.6F);
        eyes(0.6F - 0.42F * settle, 1.05F);
        this.head.yRot -= 0.08F * settle;
    }

    /** Pushes against the glass on the player's side, bumping it with its body. */
    private void bump(CompanionKnightRenderState s, float age, float t) {
        float p = (t % 30.0F) / 30.0F;
        float lurch = p < 0.2F ? smooth(p / 0.2F) : 1.0F - smooth((p - 0.2F) / 0.3F);
        this.body.z -= 2.5F * lurch;
        this.upper.zRot -= 0.15F + 0.1F * lurch;
        this.head.yRot += 0.15F;
        // squashes on impact
        float impact = p > 0.18F && p < 0.3F ? Mth.sin((p - 0.18F) / 0.12F * Mth.PI) : 0.0F;
        this.body.zScale = 1.0F - 0.08F * impact;
        eyes(0.9F * blink(age, s.seed), 1.2F);
    }

    // ------------------------------------------------------------------ freed moods (upright)

    /** Free and happy: smiling eyes, hops when it walks, a happy wiggle now and then, looks at you. */
    private void freed(CompanionKnightRenderState s, float age, float t) {
        smile(1.3F + 0.05F * Mth.sin(age * 0.1F));
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float ph = s.walkAnimationPos * 0.9F;
        float hop = Math.abs(Mth.sin(ph));
        this.body.y -= hop * 3.0F * speed;
        this.body.xRot += 0.12F * speed;
        this.body.yScale = 1.0F + (hop - 0.5F) * 0.12F * speed;
        this.body.zRot += Mth.cos(ph) * 0.06F * speed;
        // idle: a happy wiggle with a little hop every few seconds
        float p = (age + s.seed) % 110.0F;
        if (p < 24.0F) {
            float env = Mth.sin(p / 24.0F * Mth.PI) * (1.0F - speed);
            float w = Mth.sin(p * 0.8F);
            this.body.zRot += 0.15F * w * env;
            this.head.zRot -= 0.2F * w * env;
            this.body.y -= 1.5F * env * Math.abs(Mth.sin(p * 0.4F));
        }
        this.rightEar.xRot += Mth.sin(age * 0.2F) * 0.1F;
        this.leftEar.xRot += Mth.sin(age * 0.2F + 1.3F) * 0.1F;
        this.upper.xRot += Mth.sin(age * 0.08F) * 0.03F;
        look(s, 1.0F);
    }

    /** Leaping onto the Chess Monster: coil, then stretch out nose first, ears flat. */
    private void pouncing(CompanionKnightRenderState s, float age, float t) {
        float coil = t < 5.0F ? smooth(t / 5.0F) : 1.0F - smooth((t - 5.0F) / 3.0F);
        float stretch = smooth(5.0F, 9.0F, t);
        this.body.yScale = 1.0F - 0.16F * coil + 0.12F * stretch;
        this.upper.xRot += 0.35F * coil;
        this.body.xRot += 0.75F * stretch;
        this.head.xRot -= 0.25F * stretch;
        this.rightEar.xRot += 0.8F * stretch;
        this.leftEar.xRot += 0.8F * stretch;
        eyes(1.0F, 1.4F);
    }

    /** Riding the monster, pressing it down: leaning in, rocking with its thrashing, eyes narrowed. */
    private void pinning(CompanionKnightRenderState s, float age, float t) {
        this.body.xRot += 0.45F + noise(age * 0.5F, s.seed) * 0.15F;
        this.body.zRot += noise(age * 0.6F, s.seed + 4.0F) * 0.3F;
        this.head.xRot += 0.35F;
        this.upper.xRot += 0.15F;
        this.body.yScale = 0.94F;
        this.rightEar.xRot += 0.6F;
        this.leftEar.xRot += 0.6F;
        eyes(0.55F, 1.25F);
    }
}
