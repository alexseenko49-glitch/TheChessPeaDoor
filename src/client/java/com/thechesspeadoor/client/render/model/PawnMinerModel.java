package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.MinerRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.hash;
import static com.thechesspeadoor.client.render.model.PoseBlender.noise;

/**
 * Pawn miner: 19 px tall (hitbox 0.7 x 1.2). A black lacquer pawn with a hard hat + headlamp on its ball head,
 * stubby arms and a small steel pickaxe; a slate tablet strapped to its back carries the glowing "??".
 * MINE is a frantic, very fast chopping (half the swing period of the other miners, jittering body, the hat
 * bouncing on its head); WALK is a busy little hop; IDLE glances around and taps the pick; STUNNED knocks the
 * hat askew while the shared tumble plays.
 * Geometry: tools/textures/specs/pawn_miner.py (layergen.py writes createBodyLayer below).
 */
public class PawnMinerModel extends MinerModel<MinerRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    public PawnMinerModel(ModelPart root) {
        super(root);
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py pawn_miner; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -5.0F, -2.0F, -5.0F, 10, 2, 10, 0, 0)
                .addBox("base_ring", -4.0F, -4.0F, -4.0F, 8, 2, 8, 36, 12)
                .addBox("stem", -3.0F, -9.0F, -3.0F, 6, 5, 6, 96, 0)
                .addBox("stem_top", -2.5F, -11.0F, -2.5F, 5, 2, 5, 56, 22)
                .addBox("pack", -4.0F, -11.0F, 3.0F, 8, 7, 2, 0, 22)
                .addBox("strap", -3.5F, -11.0F, -3.5F, 7, 1, 7, 20, 22),
                PartPose.ZERO);
        PartDefinition upperPart = bodyPart.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("collar", -4.0F, -1.0F, -4.0F, 8, 1, 8, 96, 12),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        PartDefinition headPart = upperPart.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("ball", -3.0F, -6.0F, -3.0F, 6, 6, 6, 40, 0)
                .addBox("ball_wide", -3.5F, -5.0F, -3.5F, 7, 4, 7, 68, 0),
                PartPose.offset(0.0F, -1.0F, 0.0F));
        PartDefinition helmetPart = headPart.addOrReplaceChild("helmet", CubeListBuilder.create()
                .addBox("helmet_brim", -4.5F, -1.0F, -5.0F, 9, 1, 9, 0, 12)
                .addBox("helmet_dome", -3.5F, -4.0F, -3.5F, 7, 3, 7, 68, 12)
                .addBox("helmet_ridge", -1.0F, -5.0F, -3.0F, 2, 1, 6, 76, 22)
                .addBox("lamp_housing", -1.5F, -3.5F, -4.5F, 3, 3, 1, 34, 31)
                .addBox("lamp_lens", -1.0F, -3.0F, -5.0F, 2, 2, 1, 50, 31),
                PartPose.offsetAndRotation(0.0F, -5.5F, 0.0F, 0.06F, 0.0F, 0.05F));
        PartDefinition rightArmPart = upperPart.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .addBox("r_arm", -1.0F, -0.5F, -1.0F, 2, 6, 2, 120, 0)
                .addBox("r_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 92, 22)
                .addBox("r_fist", -1.5F, 4.5F, -1.5F, 3, 2, 3, 10, 31),
                PartPose.offsetAndRotation(-4.5F, 0.5F, 0.0F, 0.0F, 0.0F, 0.08F));
        PartDefinition leftArmPart = upperPart.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .addBox("l_arm", -1.0F, -0.5F, -1.0F, 2, 6, 2, 48, 22)
                .addBox("l_pauldron", -1.5F, -2.0F, -1.5F, 3, 3, 3, 104, 22)
                .addBox("l_fist", -1.5F, 4.5F, -1.5F, 3, 2, 3, 22, 31),
                PartPose.offsetAndRotation(4.5F, 0.5F, 0.0F, 0.0F, 0.0F, -0.08F));
        PartDefinition pickaxePart = rightArmPart.addOrReplaceChild("pickaxe", CubeListBuilder.create()
                .addBox("pick_handle", -0.5F, -2.0F, -0.5F, 1, 11, 1, 64, 0)
                .addBox("pick_socket", -1.0F, 7.5F, -1.0F, 2, 2, 2, 42, 31)
                .addBox("pick_blade_f", -0.5F, 7.5F, -5.0F, 1, 2, 4, 116, 22)
                .addBox("pick_tip_f", -0.5F, 8.5F, -7.0F, 1, 1, 2, 56, 31)
                .addBox("pick_blade_b", -0.5F, 7.5F, 1.0F, 1, 2, 4, 0, 31)
                .addBox("pick_tip_b", -0.5F, 8.5F, 5.0F, 1, 1, 2, 62, 31),
                PartPose.offset(0.0F, 5.5F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    protected Gait gait() {
        return Gait.HOP;
    }

    @Override
    protected float swingPeriod() {
        return 6.0F;    // frantic: twice as fast as any other miner
    }

    @Override
    protected void animatePiece(MinerRenderState s, PieceAction action, float t) {
        super.animatePiece(s, action, t);
        float age = s.ageInTicks;
        switch (action) {
            case MINE -> {
                // the whole pawn shakes with the effort, the hat bounces, the head ducks into every blow
                float p = ((t + s.seed) % swingPeriod()) / swingPeriod();
                float hit = p > 0.5F && p < 0.8F ? Mth.sin((p - 0.5F) / 0.3F * Mth.PI) : 0.0F;
                this.body.zRot += noise(age * 5.0F, s.seed) * 0.06F;
                this.body.y += hit * 0.6F;
                this.head.xRot += 0.25F + hit * 0.2F;
                this.helmet.y -= hit * 0.9F;
                this.helmet.xRot -= hit * 0.15F;
                this.helmet.zRot += noise(age * 4.0F, s.seed + 3.0F) * 0.12F;
                this.leftArm.zRot -= 0.2F;
            }
            case WALK -> {
                // eager scurry: the hat wobbles with each hop
                float hop = Mth.sin(s.walkAnimationPos * 0.75F);
                this.helmet.zRot += hop * 0.08F * Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
            }
            case IDLE -> {
                // glances left and right now and then, like it heard something in the walls
                float step = (age + s.seed * 3.0F) / 50.0F;
                int k = Mth.floor(step);
                float f = step - k;
                float from = (hash(k, s.seed) - 0.5F) * 1.4F;
                float to = (hash(k + 1, s.seed) - 0.5F) * 1.4F;
                float ease = f < 0.8F ? 0.0F : PoseBlender.smooth((f - 0.8F) / 0.2F);
                this.head.yRot += Mth.lerp(ease, from, to) * 0.6F;
            }
            case STUNNED -> {
                float decay = (float) Math.exp(-t / 20.0F);
                this.helmet.zRot += 0.55F * decay + Mth.sin(t * 0.8F) * 0.2F * decay;
                this.helmet.x += 1.2F * decay;
                this.helmet.y += 0.6F * decay;
            }
            default -> {
            }
        }
    }
}
