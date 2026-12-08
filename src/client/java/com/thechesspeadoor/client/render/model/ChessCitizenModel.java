package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.ChessCitizenRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Chess citizen (hitbox 0.6 x 1.6): a pawn-shaped townsperson with a porcelain ball head and a friendly face.
 * Outfit parts are shown by trade ({@link ChessCitizenRenderState#trade}): 0 farmer straw hat, 1 smith leather
 * apron, 2 scribe glasses + book, 3 jeweller gold chain + medal (the robe colours come from the texture).
 *
 * <p>Animations: a little pawn waddle (no legs: the body rocks side to side and bobs, arms swing), idle sway and
 * look-around, the scribe reads its book now and then, the vanilla "no" head shake when unhappy.
 * Geometry: tools/textures/specs/chess_citizen.py (layergen.py writes createBodyLayer below).
 */
public class ChessCitizenModel extends EntityModel<ChessCitizenRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart upper;
    private final ModelPart head;
    private final ModelPart hat;
    private final ModelPart glasses;
    private final ModelPart apron;
    private final ModelPart chain;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart book;

    public ChessCitizenModel(ModelPart root) {
        super(root);
        this.body = root.getChild("root").getChild("body");
        this.upper = this.body.getChild("upper");
        this.head = this.upper.getChild("head");
        this.hat = this.head.getChild("hat");
        this.glasses = this.head.getChild("glasses");
        this.apron = this.body.getChild("apron");
        this.chain = this.body.getChild("chain");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.book = this.leftArm.getChild("book");
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py chess_citizen; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -5.0F, -2.0F, -5.0F, 10, 2, 10, 0, 28)
                .addBox("robe", -4.0F, -9.0F, -4.0F, 8, 7, 8, 0, 0)
                .addBox("torso", -3.0F, -16.0F, -2.5F, 6, 7, 5, 40, 28),
                PartPose.ZERO);
        PartDefinition apronPart = bodyPart.addOrReplaceChild("apron", CubeListBuilder.create()
                .addBox("apron", -3.5F, -14.0F, -4.6F, 7, 11, 1, 48, 15),
                PartPose.ZERO);
        PartDefinition chainPart = bodyPart.addOrReplaceChild("chain", CubeListBuilder.create()
                .addBox("chain", -3.5F, -16.5F, -3.2F, 7, 4, 1, 26, 50)
                .addBox("medal", -1.0F, -13.0F, -3.6F, 2, 2, 1, 58, 40),
                PartPose.ZERO);
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("collar", -3.5F, -1.0F, -3.0F, 7, 1, 6, 0, 50),
                PartPose.offset(0.0F, -16.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("head", -3.5F, -7.0F, -3.5F, 7, 7, 7, 32, 0)
                .addBox("nose", -0.5F, -3.0F, -4.5F, 1, 2, 1, 60, 0),
                PartPose.offset(0.0F, -1.0F, 0.0F));
        PartDefinition hatPart = headPart.addOrReplaceChild("hat", CubeListBuilder.create()
                .addBox("hat_brim", -6.0F, -6.0F, -6.0F, 12, 1, 12, 0, 15)
                .addBox("hat_top", -3.5F, -9.0F, -3.5F, 7, 3, 7, 0, 40),
                PartPose.ZERO);
        PartDefinition glassesPart = headPart.addOrReplaceChild("glasses", CubeListBuilder.create()
                .addBox("glasses", -3.5F, -5.0F, -4.2F, 7, 2, 1, 42, 50),
                PartPose.ZERO);
        PartDefinition rightArmPart = bodyPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_arm", -1.5F, 0.0F, -1.5F, 2, 7, 3, 28, 40),
                PartPose.offset(-4.0F, -15.0F, 0.0F));
        PartDefinition leftArmPart = bodyPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_arm", -0.5F, 0.0F, -1.5F, 2, 7, 3, 38, 40),
                PartPose.offset(4.0F, -15.0F, 0.0F));
        PartDefinition bookPart = leftArmPart.addOrReplaceChild("book", CubeListBuilder.create()
                .addBox("book", -2.0F, -1.0F, -3.5F, 4, 5, 1, 48, 40),
                PartPose.offsetAndRotation(0.5F, 6.0F, -1.0F, -0.3F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(ChessCitizenRenderState s) {
        super.setupAnim(s);
        int trade = s.trade;
        this.hat.visible = trade == 0;
        this.apron.visible = trade == 1;
        this.glasses.visible = trade == 2;
        this.book.visible = trade == 2;
        this.chain.visible = trade == 3;

        float age = s.ageInTicks + s.seed;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float pos = s.walkAnimationPos * 0.9F;
        // pawn waddle
        float w = Mth.sin(pos);
        this.body.zRot += w * 0.09F * speed + Mth.sin(age * 0.05F) * 0.015F;
        this.body.y -= Math.abs(w) * 1.2F * speed;
        this.upper.zRot -= w * 0.05F * speed;
        this.rightArm.xRot += Mth.cos(pos) * 0.8F * speed;
        this.leftArm.xRot -= Mth.cos(pos) * 0.8F * speed;
        this.rightArm.zRot += 0.08F + Mth.sin(age * 0.06F) * 0.03F;
        this.leftArm.zRot -= 0.08F + Mth.sin(age * 0.06F) * 0.03F;

        this.head.yRot = Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG;
        this.head.xRot = Mth.clamp(s.xRot, -35.0F, 35.0F) * DEG;
        if (trade == 2) {
            // the scribe holds its book up and glances down into it
            this.leftArm.xRot -= 0.9F * (1.0F - speed * 0.6F);
            this.leftArm.yRot -= 0.35F;
            float read = Math.max(0.0F, Mth.sin(age * 0.03F) - 0.2F) * (1.0F - speed);
            this.head.xRot += read * 0.45F;
            this.head.yRot += read * 0.2F;
        } else if (trade == 1) {
            this.rightArm.xRot -= 0.15F;
        }
        if (s.unhappy) {
            this.head.zRot = 0.3F * Mth.sin(0.45F * s.ageInTicks);
            this.head.xRot = 0.4F;
        }
    }
}
