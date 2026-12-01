package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.MonsterArmRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.noise;

/**
 * One long Chess Monster arm reaching through an opening (night 8). The entity position is the HAND;
 * the arm runs backwards (+z, the model faces -z) for {@code reach} blocks: a thin forearm, a bony elbow
 * and a slightly thicker upper arm, both stretched with {@link ModelPart#zScale} so any reach fits.
 * The clawed hand (three two-jointed fingers and a thumb) gropes open or clenches shut while grabbing.
 *
 * <p>Every cube is named; tools/textures reads this file to paint the 64x64 texture.
 */
public class MonsterArmModel extends EntityModel<MonsterArmRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    /** Hand height above the entity position (centre of its 0.7 high hitbox), in model px. */
    public static final float HAND_HEIGHT = 5.6F;
    private static final float SEGMENT = 16.0F;

    private final ModelPart armRoot;
    private final ModelPart hand;
    private final ModelPart forearm;
    private final ModelPart elbow;
    private final ModelPart upper;
    private final ModelPart thumb;
    private final ModelPart thumbClaw;
    private final ModelPart[] fingers = new ModelPart[3];
    private final ModelPart[] claws = new ModelPart[3];

    public MonsterArmModel(ModelPart root) {
        super(root);
        this.armRoot = root.getChild("arm_root");
        this.hand = this.armRoot.getChild("hand");
        this.forearm = this.armRoot.getChild("forearm");
        this.elbow = this.armRoot.getChild("elbow");
        this.upper = this.armRoot.getChild("upper");
        this.thumb = this.hand.getChild("thumb");
        this.thumbClaw = this.thumb.getChild("thumb_claw");
        for (int i = 0; i < 3; i++) {
            this.fingers[i] = this.hand.getChild("finger_" + i);
            this.claws[i] = this.fingers[i].getChild("claw_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("arm_root", CubeListBuilder.create(),
                PartPose.offset(0.0F, 24.0F - HAND_HEIGHT, 0.0F));
        PartDefinition hand = root.addOrReplaceChild("hand", CubeListBuilder.create()
                .addBox("wrist", -1.5F, -1.0F, -1.0F, 3, 2, 2, 20, 37)
                .addBox("palm", -2.0F, -1.0F, -5.0F, 4, 2, 4, 36, 19),
                PartPose.ZERO);
        PartDefinition f0 = hand.addOrReplaceChild("finger_0", CubeListBuilder.create()
                .addBox("finger_0", -0.5F, -0.5F, -4.0F, 1, 1, 4, 52, 19),
                PartPose.offset(-1.5F, 0.0F, -5.0F));
        f0.addOrReplaceChild("claw_0", CubeListBuilder.create()
                .addBox("claw_0", -0.5F, -0.5F, -3.0F, 1, 1, 3, 30, 37),
                PartPose.offset(0.0F, 0.0F, -4.0F));
        PartDefinition f1 = hand.addOrReplaceChild("finger_1", CubeListBuilder.create()
                .addBox("finger_1", -0.5F, -0.5F, -4.0F, 1, 1, 4, 0, 37),
                PartPose.offset(0.0F, 0.0F, -5.0F));
        f1.addOrReplaceChild("claw_1", CubeListBuilder.create()
                .addBox("claw_1", -0.5F, -0.5F, -3.0F, 1, 1, 3, 38, 37),
                PartPose.offset(0.0F, 0.0F, -4.0F));
        PartDefinition f2 = hand.addOrReplaceChild("finger_2", CubeListBuilder.create()
                .addBox("finger_2", -0.5F, -0.5F, -4.0F, 1, 1, 4, 10, 37),
                PartPose.offset(1.5F, 0.0F, -5.0F));
        f2.addOrReplaceChild("claw_2", CubeListBuilder.create()
                .addBox("claw_2", -0.5F, -0.5F, -3.0F, 1, 1, 3, 46, 37),
                PartPose.offset(0.0F, 0.0F, -4.0F));
        PartDefinition thumb = hand.addOrReplaceChild("thumb", CubeListBuilder.create()
                .addBox("thumb", -0.5F, -0.5F, -3.0F, 1, 1, 3, 54, 37),
                PartPose.offset(2.0F, 0.3F, -2.5F));
        thumb.addOrReplaceChild("thumb_claw", CubeListBuilder.create()
                .addBox("thumb_claw", -0.5F, -0.5F, -2.0F, 1, 1, 2, 0, 42),
                PartPose.offset(0.0F, 0.0F, -3.0F));
        root.addOrReplaceChild("forearm", CubeListBuilder.create()
                .addBox("forearm", -1.0F, -1.0F, 0.0F, 2, 2, 16, 0, 19),
                PartPose.ZERO);
        root.addOrReplaceChild("elbow", CubeListBuilder.create()
                .addBox("elbow", -1.5F, -1.5F, -1.5F, 3, 3, 3, 52, 0),
                PartPose.offset(0.0F, 0.0F, SEGMENT));
        root.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("upper", -1.5F, -1.5F, 0.0F, 3, 3, 16, 0, 0),
                PartPose.offset(0.0F, 0.0F, SEGMENT));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    public void setupAnim(MonsterArmRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float reach = Math.max(0.5F, s.reach);
        float side = s.left ? -1.0F : 1.0F;
        float grab = s.grab;
        float open = 1.0F - grab;

        // aim (the entity's pitch) and a slow serpentine writhing that calms down while grabbing
        this.armRoot.xRot = s.armPitch * Mth.DEG_TO_RAD;
        float sway = 0.35F + 0.65F * open;
        float a = (Mth.sin(age * 0.17F + s.seed) * 0.05F + noise(age * 0.05F, s.seed) * 0.04F) * sway;
        float b = (Mth.sin(age * 0.13F + s.seed * 1.7F) * 0.08F) * sway;
        float tremble = grab * noise(age * 3.0F, s.seed) * 0.03F;

        // forearm (55 %) and upper arm (45 %) of the visible length
        float foreLen = reach * 0.55F * SEGMENT;
        float upperLen = reach * 0.45F * SEGMENT;
        this.forearm.xRot = a + tremble;
        this.forearm.yRot = b;
        this.forearm.zScale = foreLen / SEGMENT;
        float ex = foreLen * Mth.cos(this.forearm.xRot) * Mth.sin(b);
        float ey = -foreLen * Mth.sin(this.forearm.xRot);
        float ez = foreLen * Mth.cos(this.forearm.xRot) * Mth.cos(b);
        this.elbow.x = ex;
        this.elbow.y = ey;
        this.elbow.z = ez;
        this.elbow.xRot = this.forearm.xRot;
        this.elbow.yRot = b;
        this.upper.x = ex;
        this.upper.y = ey;
        this.upper.z = ez;
        // the upper arm climbs back towards the shoulder outside, bending at the elbow against the sway
        this.upper.xRot = a * 0.5F - 0.12F;
        this.upper.yRot = -b * 0.6F + 0.05F * side;
        this.upper.zScale = upperLen / SEGMENT;

        // the hand: turns with the sway, rears back on a hit
        float hurt = s.hasRedOverlay ? 1.0F : 0.0F;
        this.hand.yRot = -b * 1.6F;
        this.hand.xRot = Mth.sin(age * 0.21F) * 0.1F * open - 0.35F * hurt + tremble * 2.0F;
        this.hand.zRot = side * (0.12F + 0.1F * grab);

        for (int i = 0; i < 3; i++) {
            float grope = Math.max(0.0F, Mth.sin(age * 0.33F + i * 0.7F + s.seed));
            float spread = (i - 1) * (0.28F * open + 0.08F * grab + 0.25F * hurt);
            this.fingers[i].yRot = spread;
            this.fingers[i].xRot = (0.12F + 0.3F * grope) * open + 1.2F * grab - 0.3F * hurt;
            this.claws[i].xRot = (0.3F + 0.25F * grope) * open + 1.35F * grab;
        }
        this.thumb.x = 2.0F * side;
        this.thumb.yRot = side * (-0.55F * open + 0.65F * grab);
        this.thumb.xRot = 0.15F * open + 0.6F * grab;
        this.thumbClaw.xRot = 0.3F + 0.8F * grab;
    }
}
