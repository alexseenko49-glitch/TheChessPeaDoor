package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.RookGuardRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/**
 * Rook guard (hitbox 1.2 x 2.8): a big white-marble armoured rook with gold trim, battlement collar, a visor slit
 * with glowing eyes, pauldrons and gauntlets, a halberd in the right fist.
 *
 * <p>Animations: IDLE at its post — at attention, halberd upright, slow breathing, now and then a glance left and
 * right; WALK a measured march (legs, left arm swing, the halberd bobbing upright); {@code guard} (aggressive): the
 * halberd comes down to a forward guard, stance widened; DASH (halberd swing): raise overhead in 4 ticks, chop down
 * in 4, hold, recover; the vanilla melee swing does the same chop; STUNNED staggers.
 * Geometry: tools/textures/specs/rook_guard.py (layergen.py writes createBodyLayer below).
 */
public class RookGuardModel extends EntityModel<RookGuardRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart upper;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart halberd;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public RookGuardModel(ModelPart root) {
        super(root);
        ModelPart r = root.getChild("root");
        this.body = r.getChild("body");
        this.upper = this.body.getChild("upper");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.halberd = this.rightArm.getChild("halberd");
        this.rightLeg = r.getChild("right_leg");
        this.leftLeg = r.getChild("left_leg");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py rook_guard; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("fauld", -6.5F, -4.0F, -5.5F, 13, 5, 11, 0, 39)
                .addBox("tower", -6.0F, -24.0F, -5.0F, 12, 20, 10, 4, 0),
                PartPose.offset(0.0F, -10.0F, 0.0F));
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("flare", -7.5F, -4.0F, -6.5F, 15, 4, 13, 48, 0),
                PartPose.offset(0.0F, -24.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("merlon_a", -7.5F, -6.0F, -6.5F, 4, 6, 4, 104, 55)
                .addBox("merlon_b", 3.5F, -6.0F, -6.5F, 4, 6, 4, 0, 67)
                .addBox("merlon_c", -7.5F, -6.0F, 2.5F, 4, 6, 4, 16, 67)
                .addBox("merlon_d", 3.5F, -6.0F, 2.5F, 4, 6, 4, 32, 67)
                .addBox("crown_floor", -4.0F, -1.0F, -3.0F, 8, 1, 6, 88, 67),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        PartDefinition rightArmPart = bodyPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_pauldron", -3.5F, -3.0F, -4.0F, 6, 5, 8, 64, 39)
                .addBox("r_arm", -2.0F, 0.0F, -2.0F, 4, 11, 4, 104, 0)
                .addBox("r_gauntlet", -2.5F, 9.0F, -2.5F, 5, 4, 5, 48, 67),
                PartPose.offset(-7.5F, -19.0F, 0.0F));
        PartDefinition halberdPart = rightArmPart.addOrReplaceChild("halberd", CubeListBuilder.create()
                .addBox("pole", -0.5F, -24.0F, -0.5F, 1, 38, 1, 0, 0)
                .addBox("axe_blade", -0.5F, -22.0F, -6.0F, 1, 7, 5, 40, 55)
                .addBox("hook", -0.5F, -20.0F, 0.5F, 1, 2, 3, 120, 0)
                .addBox("spike", -0.5F, -28.0F, -0.5F, 1, 4, 1, 120, 39)
                .addBox("pommel", -1.0F, 14.0F, -1.0F, 2, 2, 2, 120, 55),
                PartPose.offset(0.0F, 11.0F, 0.0F));
        PartDefinition leftArmPart = bodyPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_pauldron", -2.5F, -3.0F, -4.0F, 6, 5, 8, 92, 39)
                .addBox("l_arm", -2.0F, 0.0F, -2.0F, 4, 11, 4, 48, 39)
                .addBox("l_gauntlet", -2.5F, 9.0F, -2.5F, 5, 4, 5, 68, 67),
                PartPose.offset(7.5F, -19.0F, 0.0F));
        PartDefinition rightLegPart = rootPart.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .addBox("r_leg", -2.5F, 0.0F, -2.5F, 5, 7, 5, 0, 55)
                .addBox("r_sabaton", -3.0F, 7.0F, -4.0F, 6, 3, 7, 52, 55),
                PartPose.offset(-3.2F, -10.0F, 0.0F));
        PartDefinition leftLegPart = rootPart.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .addBox("l_leg", -2.5F, 0.0F, -2.5F, 5, 7, 5, 20, 55)
                .addBox("l_sabaton", -3.0F, 7.0F, -4.0F, 6, 3, 7, 78, 55),
                PartPose.offset(3.2F, -10.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(RookGuardRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float t = s.actionTime;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);
        float pos = s.walkAnimationPos;
        float step = Mth.cos(pos * 0.6662F);
        this.rightLeg.xRot = step * 0.75F * speed;
        this.leftLeg.xRot = -step * 0.75F * speed;
        this.body.y -= Math.abs(Mth.sin(pos * 0.6662F)) * 1.0F * speed;
        this.body.zRot = Mth.sin(pos * 0.3331F) * 0.035F * speed;
        this.leftArm.xRot = step * 0.6F * speed;
        // halberd carried upright, forearm raised a little
        this.rightArm.xRot = -0.35F - step * 0.1F * speed;
        this.halberd.xRot = 0.35F;
        float breath = Mth.sin(age * 0.06F);
        this.body.yScale = 1.0F + breath * 0.008F;
        this.rightArm.zRot = 0.08F;
        this.leftArm.zRot = -0.1F - breath * 0.02F;

        // the "head" is the whole battlement crown: it turns to look (glances around at its post)
        float glance = (Math.max(0.0F, Mth.sin(age * 0.013F) - 0.6F) - Math.max(0.0F, -Mth.sin(age * 0.013F) - 0.6F)) * 1.4F;
        this.upper.yRot = Mth.clamp(s.yRot, -50.0F, 50.0F) * DEG * 0.7F + glance * (1.0F - speed);
        this.body.yRot = Mth.clamp(s.yRot, -50.0F, 50.0F) * DEG * 0.3F;

        float g = s.guard;
        if (g > 0.0F) {
            this.rightArm.xRot = Mth.lerp(g, this.rightArm.xRot, -0.9F);
            this.halberd.xRot = Mth.lerp(g, this.halberd.xRot, -0.35F);
            this.rightArm.yRot += 0.15F * g;
            this.leftArm.xRot = Mth.lerp(g, this.leftArm.xRot, -0.7F);
            this.leftArm.yRot -= 0.5F * g;
            this.rightLeg.zRot += 0.08F * g;
            this.leftLeg.zRot -= 0.08F * g;
            this.body.y += 0.8F * g;
        }

        float chop = -1.0F;
        if (s.action == PieceAction.DASH) {
            chop = Mth.clamp(t / 12.0F, 0.0F, 1.0F);
        } else if (s.attackTime > 0.0F) {
            chop = s.attackTime;
        }
        if (chop >= 0.0F) {
            // raise (0..0.33), chop (0.33..0.66), recover
            float raise = smooth(chop / 0.33F);
            float down = smooth((chop - 0.33F) / 0.25F);
            float back = smooth((chop - 0.7F) / 0.3F);
            float arm = Mth.lerp(raise, this.rightArm.xRot, -2.8F);
            arm = Mth.lerp(down, arm, -0.55F);
            arm = Mth.lerp(back, arm, this.rightArm.xRot);
            this.rightArm.xRot = arm;
            this.halberd.xRot = Mth.lerp(down * (1.0F - back), 0.1F, -0.6F);
            this.body.xRot += (0.18F * down - 0.08F * raise) * (1.0F - back);
            this.leftLeg.xRot -= 0.4F * down * (1.0F - back);
        }
        if (s.action == PieceAction.STUNNED) {
            float decay = (float) Math.exp(-t / 20.0F);
            this.body.zRot += Mth.sin(t * 0.7F) * 0.2F * decay;
            this.upper.zRot += Mth.sin(t * 0.5F) * 0.25F * decay;
        }
    }
}
