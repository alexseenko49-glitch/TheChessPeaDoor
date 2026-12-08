package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.CheckerWraithRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;

/**
 * Checker wraith: a hooded translucent shroud (hitbox 0.7 x 1.9) with a checkered hem and ragged tatters
 * instead of legs, long sleeves ending in bony claws, two hollow glowing eyes in the dark of the hood.
 *
 * <p>Animations: it never touches the ground: slow bobbing hover (body rises and sinks, ~0.6 s phase per
 * entity), the skirt and tatters trail behind with a lag and flutter faster when it moves, sleeves drift; the
 * head tilts unnervingly. {@code charge} (isCharging) thrusts both claws forward, leans the whole shroud into
 * the dive and snaps the hood forward.
 * Geometry: tools/textures/specs/checker_wraith.py (layergen.py writes createBodyLayer below).
 */
public class CheckerWraithModel extends EntityModel<CheckerWraithRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart skirt;
    private final ModelPart tatters;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public CheckerWraithModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.body = root.getChild("root").getChild("body");
        this.skirt = this.body.getChild("skirt");
        this.tatters = this.skirt.getChild("tatters");
        this.head = this.body.getChild("head");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py checker_wraith; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("robe", -4.0F, -10.0F, -2.5F, 8, 10, 5, 32, 0)
                .addBox("shoulders", -5.0F, -12.0F, -3.0F, 10, 3, 6, 0, 37),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        PartDefinition skirtPart = bodyPart.addOrReplaceChild("skirt", CubeListBuilder.create()
                .addBox("skirt_upper", -4.5F, 0.0F, -3.0F, 9, 5, 6, 34, 15)
                .addBox("hem", -5.0F, 5.0F, -3.5F, 10, 3, 7, 24, 26),
                PartPose.ZERO);
        PartDefinition tattersPart = skirtPart.addOrReplaceChild("tatters", CubeListBuilder.create()
                .addBox("tatter", -5.0F, 0.0F, -3.5F, 10, 4, 7, 0, 15),
                PartPose.offset(0.0F, 8.0F, 0.0F));
        PartDefinition headPart = bodyPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("hood", -4.0F, -7.0F, -4.0F, 8, 7, 8, 0, 0)
                .addBox("hood_peak", -2.0F, -9.0F, -0.5F, 4, 2, 4, 0, 46)
                .addBox("hood_brim", -4.5F, -7.5F, -4.5F, 9, 1, 2, 32, 46),
                PartPose.offset(0.0F, -12.0F, 0.0F));
        PartDefinition rightArmPart = bodyPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_sleeve", -1.5F, -1.0F, -1.5F, 3, 8, 3, 0, 26)
                .addBox("r_cuff", -2.0F, 6.0F, -2.0F, 4, 3, 4, 32, 37)
                .addBox("r_claw", -1.0F, 9.0F, -1.0F, 2, 3, 2, 16, 46),
                PartPose.offsetAndRotation(-5.0F, -10.0F, 0.0F, 0.12F, 0.0F, 0.1F));
        PartDefinition leftArmPart = bodyPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_sleeve", -1.5F, -1.0F, -1.5F, 3, 8, 3, 12, 26)
                .addBox("l_cuff", -2.0F, 6.0F, -2.0F, 4, 3, 4, 48, 37)
                .addBox("l_claw", -1.0F, 9.0F, -1.0F, 2, 3, 2, 24, 46),
                PartPose.offsetAndRotation(5.0F, -10.0F, 0.0F, 0.12F, 0.0F, -0.1F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(CheckerWraithRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 2.0F);
        float c = s.charge;
        // hover: never touches the ground
        this.body.y += -3.0F + Mth.sin(age * 0.09F) * 1.4F;
        this.body.xRot += 0.18F * speed + 0.35F * c;
        this.body.zRot += Mth.sin(age * 0.05F) * 0.04F;
        // the hem trails and flutters
        this.skirt.xRot += 0.12F * speed + Mth.sin(age * 0.12F) * 0.06F + 0.15F * c;
        this.tatters.xRot += 0.2F * speed + Mth.sin(age * 0.21F - 0.7F) * (0.1F + 0.15F * speed);
        this.tatters.zRot += Mth.sin(age * 0.17F) * 0.06F;
        // the head: looks at its target, with a slow unsettling tilt
        this.head.yRot = Mth.clamp(s.yRot, -70.0F, 70.0F) * DEG;
        this.head.xRot = Mth.clamp(s.xRot, -40.0F, 40.0F) * DEG - 0.2F * c;
        this.head.zRot = noise(age * 0.02F, 3.0F) * 0.35F * (1.0F - c);
        // sleeves drift, or reach out for the touch
        float drift = Mth.sin(age * 0.08F);
        this.rightArm.xRot += Mth.lerp(c, drift * 0.12F - 0.1F * speed, -1.55F + Mth.sin(age * 0.6F) * 0.08F);
        this.leftArm.xRot += Mth.lerp(c, -drift * 0.12F - 0.1F * speed, -1.55F + Mth.cos(age * 0.6F) * 0.08F);
        this.rightArm.zRot += Mth.lerp(c, 0.05F + drift * 0.05F, -0.15F);
        this.leftArm.zRot += Mth.lerp(c, -0.05F - drift * 0.05F, 0.15F);
    }
}
