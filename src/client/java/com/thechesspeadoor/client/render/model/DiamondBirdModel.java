package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.DiamondBirdRenderState;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Diamond Bird: a faceted diamond raptor (hitbox 1.2 x 0.9, wingspan ~2.25 blocks). Two-segment wings flap
 * with the tips lagging behind the inner wing (a whip-like stroke); in a stoop ({@code dive}) the wings fold
 * back along the body and only shiver; the tail fans and steers; the legs hang tucked back in flight, swing
 * forward with talons spread when it strikes and clench shut around a carried player ({@code carry}).
 * Geometry: tools/textures/specs/diamond_bird.py (layergen.py writes createBodyLayer below).
 */
public class DiamondBirdModel extends EntityModel<DiamondBirdRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart rightTip;
    private final ModelPart leftTip;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart rightFoot;
    private final ModelPart leftFoot;
    private final ModelPart rightHallux;
    private final ModelPart leftHallux;

    public DiamondBirdModel(ModelPart root) {
        // translucent: the wing membranes and primaries are crystal you can half see through
        super(root, RenderTypes::entityTranslucent);
        Function<String, ModelPart> part = root.createPartLookup();
        this.body = part.apply("body");
        this.neck = part.apply("neck");
        this.head = part.apply("head");
        this.tail = part.apply("tail");
        this.rightWing = part.apply("right_wing");
        this.leftWing = part.apply("left_wing");
        this.rightTip = part.apply("right_wing_tip");
        this.leftTip = part.apply("left_wing_tip");
        this.rightLeg = part.apply("right_leg");
        this.leftLeg = part.apply("left_leg");
        this.rightFoot = part.apply("right_foot");
        this.leftFoot = part.apply("left_foot");
        this.rightHallux = part.apply("right_hallux");
        this.leftHallux = part.apply("left_hallux");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py diamond_bird; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("torso", -3.0F, -3.0F, -6.0F, 6, 6, 12, 0, 0)
                .addBox("keel", -2.0F, 2.0F, -5.0F, 4, 2, 7, 80, 0)
                .addBox("spine", -1.0F, -4.0F, -4.0F, 2, 1, 9, 36, 0),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        PartDefinition neckPart = bodyPart.addOrReplaceChild("neck", CubeListBuilder.create()
                .addBox("neck", -1.5F, -2.0F, -4.0F, 3, 3, 4, 24, 26),
                PartPose.offsetAndRotation(0.0F, -1.0F, -6.0F, -0.35F, 0.0F, 0.0F));
        PartDefinition headPart = neckPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -2.0F, -3.0F, -4.0F, 4, 4, 5, 102, 0)
                .addBox("brow", -2.5F, -3.5F, -4.0F, 5, 1, 2, 74, 33)
                .addBox("beak", -1.0F, -1.5F, -8.0F, 2, 2, 4, 116, 18)
                .addBox("beak_hook", -0.5F, 0.5F, -8.0F, 1, 1, 1, 60, 37)
                .addBox("crest_0", -0.5F, -6.0F, -1.0F, 1, 3, 1, 30, 33)
                .addBox("crest_1", -0.5F, -5.0F, 0.0F, 1, 2, 2, 24, 33),
                PartPose.offsetAndRotation(0.0F, -0.5F, -4.0F, 0.35F, 0.0F, 0.0F));
        PartDefinition tailPart = bodyPart.addOrReplaceChild("tail", CubeListBuilder.create()
                .addBox("tail_base", -2.0F, -1.0F, -1.0F, 4, 2, 3, 74, 26)
                .addBox("tail_c", -1.0F, -0.5F, 1.0F, 2, 1, 9, 58, 0)
                .addBox("tail_r", -3.5F, -0.5F, 1.0F, 2, 1, 7, 56, 18)
                .addBox("tail_l", 1.5F, -0.5F, 1.0F, 2, 1, 7, 74, 18),
                PartPose.offsetAndRotation(0.0F, -1.0F, 6.0F, -0.1F, 0.0F, 0.0F));
        PartDefinition rightWingPart = bodyPart.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .addBox("r_wing_inner", -7.0F, -0.5F, -1.0F, 7, 1, 7, 0, 18)
                .addBox("r_wing_bone", -7.0F, -1.5F, -2.0F, 7, 2, 1, 42, 33)
                .addBox("r_covert", -5.0F, -1.0F, 0.0F, 5, 1, 4, 38, 26),
                PartPose.offset(-3.0F, -2.0F, -2.5F));
        PartDefinition rightWingTipPart = rightWingPart.addOrReplaceChild("right_wing_tip", CubeListBuilder.create()
                .addBox("r_wing_outer", -6.0F, -0.5F, -1.5F, 6, 1, 6, 92, 18)
                .addBox("r_tip_bone", -6.0F, -1.0F, -2.0F, 6, 1, 1, 32, 37)
                .addBox("r_primary_0", -8.0F, -0.5F, -1.5F, 3, 1, 2, 88, 33)
                .addBox("r_primary_1", -7.0F, -0.5F, 0.5F, 3, 1, 2, 98, 33)
                .addBox("r_primary_2", -6.0F, -0.5F, 2.5F, 3, 1, 3, 96, 26)
                .addBox("r_primary_3", -4.0F, -0.5F, 4.5F, 3, 1, 2, 108, 33),
                PartPose.offset(-7.0F, 0.0F, 0.0F));
        PartDefinition leftWingPart = bodyPart.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .addBox("l_wing_inner", -0.0F, -0.5F, -1.0F, 7, 1, 7, 28, 18)
                .addBox("l_wing_bone", -0.0F, -1.5F, -2.0F, 7, 2, 1, 58, 33)
                .addBox("l_covert", 0.0F, -1.0F, 0.0F, 5, 1, 4, 56, 26),
                PartPose.offset(3.0F, -2.0F, -2.5F));
        PartDefinition leftWingTipPart = leftWingPart.addOrReplaceChild("left_wing_tip", CubeListBuilder.create()
                .addBox("l_wing_outer", -0.0F, -0.5F, -1.5F, 6, 1, 6, 0, 26)
                .addBox("l_tip_bone", -0.0F, -1.0F, -2.0F, 6, 1, 1, 46, 37)
                .addBox("l_primary_0", 5.0F, -0.5F, -1.5F, 3, 1, 2, 118, 33)
                .addBox("l_primary_1", 4.0F, -0.5F, 0.5F, 3, 1, 2, 0, 37)
                .addBox("l_primary_2", 3.0F, -0.5F, 2.5F, 3, 1, 3, 108, 26)
                .addBox("l_primary_3", 1.0F, -0.5F, 4.5F, 3, 1, 2, 10, 37),
                PartPose.offset(7.0F, 0.0F, 0.0F));
        PartDefinition rightLegPart = bodyPart.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .addBox("r_thigh", -1.0F, -0.5F, -1.0F, 2, 3, 2, 120, 0)
                .addBox("r_shank", -0.5F, 2.5F, -0.5F, 1, 3, 1, 34, 33),
                PartPose.offsetAndRotation(-1.5F, 2.5F, 1.0F, 0.9F, 0.0F, 0.0F));
        PartDefinition rightFootPart = rightLegPart.addOrReplaceChild("right_foot", CubeListBuilder.create()
                .addBox("r_toe_in", 0.0F, 0.0F, -3.0F, 1, 1, 3, 120, 26)
                .addBox("r_toe_out", -1.0F, 0.0F, -3.0F, 1, 1, 3, 0, 33)
                .addBox("r_talon_in", 0.0F, 1.0F, -3.0F, 1, 1, 1, 64, 37)
                .addBox("r_talon_out", -1.0F, 1.0F, -3.0F, 1, 1, 1, 68, 37),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        PartDefinition rightHalluxPart = rightLegPart.addOrReplaceChild("right_hallux", CubeListBuilder.create()
                .addBox("r_toe_back", -0.5F, 0.0F, 0.0F, 1, 1, 2, 20, 37)
                .addBox("r_talon_back", -0.5F, 1.0F, 1.0F, 1, 1, 1, 72, 37),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        PartDefinition leftLegPart = bodyPart.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .addBox("l_thigh", -1.0F, -0.5F, -1.0F, 2, 3, 2, 88, 26)
                .addBox("l_shank", -0.5F, 2.5F, -0.5F, 1, 3, 1, 38, 33),
                PartPose.offsetAndRotation(1.5F, 2.5F, 1.0F, 0.9F, 0.0F, 0.0F));
        PartDefinition leftFootPart = leftLegPart.addOrReplaceChild("left_foot", CubeListBuilder.create()
                .addBox("l_toe_in", -1.0F, 0.0F, -3.0F, 1, 1, 3, 8, 33)
                .addBox("l_toe_out", 0.0F, 0.0F, -3.0F, 1, 1, 3, 16, 33)
                .addBox("l_talon_in", -1.0F, 1.0F, -3.0F, 1, 1, 1, 76, 37)
                .addBox("l_talon_out", 0.0F, 1.0F, -3.0F, 1, 1, 1, 80, 37),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        PartDefinition leftHalluxPart = leftLegPart.addOrReplaceChild("left_hallux", CubeListBuilder.create()
                .addBox("l_toe_back", -0.5F, 0.0F, 0.0F, 1, 1, 2, 26, 37)
                .addBox("l_talon_back", -0.5F, 1.0F, 1.0F, 1, 1, 1, 84, 37),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(DiamondBirdRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float dive = s.dive;
        float carry = s.carry;
        float flap = 1.0F - 0.85F * dive;

        // ---- wings: powerful down-stroke, tips lag behind (whip), folded back in a dive
        float ph = s.flapPhase;
        float stroke = Mth.sin(ph);
        float tipStroke = Mth.sin(ph - 0.9F);
        float amp = 0.95F * flap;
        this.rightWing.zRot += (0.12F + stroke * amp);
        this.leftWing.zRot -= (0.12F + stroke * amp);
        this.rightTip.zRot += tipStroke * 0.55F * flap + 0.05F;
        this.leftTip.zRot -= tipStroke * 0.55F * flap + 0.05F;
        // feathers rotate a little on the up-stroke (wings slice up, push down)
        this.rightWing.xRot += Mth.cos(ph) * 0.12F * flap;
        this.leftWing.xRot += Mth.cos(ph) * 0.12F * flap;
        // stoop: wings swept back along the body, tips tucked, a nervous shiver
        float shiver = Mth.sin(age * 2.7F) * 0.03F * dive;
        this.rightWing.yRot += 1.05F * dive;
        this.leftWing.yRot -= 1.05F * dive;
        this.rightWing.zRot += -0.1F * dive + shiver;
        this.leftWing.zRot -= -0.1F * dive + shiver;
        this.rightTip.yRot += 0.55F * dive;
        this.leftTip.yRot -= 0.55F * dive;

        // ---- body bob against the wing beat
        this.body.y += Mth.cos(ph) * 0.9F * flap;

        // ---- neck/head: hunting stare, stretched forward in a dive, looking down when carrying
        this.neck.xRot += 0.1F * dive - 0.12F * carry;
        this.head.xRot += Mth.clamp(s.xRot, -40.0F, 40.0F) * DEG * 0.5F + 0.25F * carry - 0.25F * dive;
        this.head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG * 0.6F;
        this.head.zRot += Mth.sin(age * 0.11F + s.seed) * 0.05F;

        // ---- tail: fans and steers with the roll, flattens in a dive
        this.tail.xRot += -0.25F * Mth.sin(ph + 0.6F) * 0.2F * flap + 0.15F * dive;
        this.tail.yRot += s.roll * 0.4F;
        this.tail.xScale = 1.0F + 0.25F * (1.0F - dive);

        // ---- legs: tucked back in flight, thrown forward to strike, hanging down around prey
        float strike = dive * (1.0F - carry);
        this.rightLeg.xRot += -0.7F * strike - 0.85F * carry + Mth.sin(ph) * 0.06F * flap;
        this.leftLeg.xRot += -0.7F * strike - 0.85F * carry + Mth.sin(ph + 0.4F) * 0.06F * flap;
        this.rightLeg.zRot += 0.15F * carry;
        this.leftLeg.zRot -= 0.15F * carry;
        // talons: spread wide before the grab, clenched while carrying, relaxed otherwise
        float open = strike;
        this.rightFoot.xRot += -0.6F * open + 1.25F * carry + 0.25F;
        this.leftFoot.xRot += -0.6F * open + 1.25F * carry + 0.25F;
        this.rightHallux.xRot += 0.5F * open - 1.1F * carry - 0.2F;
        this.leftHallux.xRot += 0.5F * open - 1.1F * carry - 0.2F;
        this.rightFoot.yRot += 0.25F * open;
        this.leftFoot.yRot -= 0.25F * open;
    }
}
