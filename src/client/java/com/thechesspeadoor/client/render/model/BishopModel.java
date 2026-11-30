package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.BishopRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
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
 * Bishop: exactly 32 x 16 px (hitbox 1.0 x 2.0). Wide base, tapering stem, flared collar and a
 * mitre head with a diagonal slit. Two thin black arms ending in hooked blades hang folded along
 * the stem; they grip the tree while peeking, rise like a mantis on wind-up and trail on the dash.
 */
public class BishopModel extends ChessPieceModel<BishopRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private final Limb right;
    private final Limb left;

    public BishopModel(ModelPart root) {
        super(root);
        this.right = new Limb(this.upper, "right");
        this.left = new Limb(this.upper, "left");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 0, 0)
                .addBox("base_ring", -6.0F, -5.0F, -6.0F, 12, 2, 12, 56, 0)
                .addBox("stem", -4.0F, -11.0F, -4.0F, 8, 6, 8, 0, 17),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("stem_upper", -3.0F, -7.0F, -3.0F, 6, 7, 6, 104, 0)
                .addBox("collar", -5.0F, -9.0F, -5.0F, 10, 2, 10, 32, 17)
                .addBox("collar_top", -4.0F, -10.0F, -4.0F, 8, 1, 8, 28, 31),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("mitre_low", -3.5F, -3.0F, -3.5F, 7, 3, 7, 0, 31)
                .addBox("mitre_mid", -4.0F, -7.0F, -4.0F, 8, 4, 8, 72, 17)
                .addBox("mitre_tip", -3.0F, -9.0F, -3.0F, 6, 2, 6, 60, 31)
                .addBox("mitre_top", -2.0F, -10.0F, -2.0F, 4, 1, 4, 84, 31)
                .addBox("knob", -1.0F, -11.0F, -1.0F, 2, 1, 2, 100, 31),
                PartPose.offset(0.0F, -10.0F, 0.0F));
        for (int side = 0; side < 2; side++) {
            String n = side == 0 ? "right" : "left";
            String p = side == 0 ? "r_" : "l_";
            float s = side == 0 ? 1.0F : -1.0F;
            PartDefinition arm = upper.addOrReplaceChild(n + "_arm", CubeListBuilder.create()
                    .addBox(p + "arm", -0.5F, 0.0F, -0.5F, 1, 8, 1, side == 0 ? 104 : 108, 17),
                    PartPose.offsetAndRotation(-4.5F * s, -8.5F, 0.0F, 0.08F, 0.0F, 0.06F * s));
            arm.addOrReplaceChild(n + "_blade", CubeListBuilder.create()
                    .addBox(p + "blade", -0.5F, 0.0F, -1.0F, 1, 6, 2, side == 0 ? 112 : 118, 17)
                    .addBox(p + "hook", -0.5F, 5.0F, -3.0F, 1, 1, 2, side == 0 ? 108 : 114, 31),
                    PartPose.offsetAndRotation(0.0F, 8.0F, 0.0F, -0.12F, 0.0F, -0.04F * s));
        }
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.GLIDE;
    }

    @Override
    protected void animatePiece(BishopRenderState s, PieceAction action, float t) {
        float age = s.ageInTicks;
        switch (action) {
            case HIDE -> {
                // pressed against the trunk, blades folded across the front
                float in = smooth(t / 8.0F);
                for (Limb l : new Limb[] {this.right, this.left}) {
                    l.arm.xRot -= 0.55F * in;
                    l.arm.yRot += 0.55F * l.sign * -1.0F * in;
                    l.blade.xRot -= 0.9F * in;
                }
            }
            case PEEK -> {
                // the arm on the lean side reaches out and hooks the bark; the other stays hidden
                float in = smooth(t / 7.0F);
                Limb grip = s.side > 0 ? this.left : this.right;
                Limb hidden = s.side > 0 ? this.right : this.left;
                float g = grip.sign;
                float tap = Math.max(0.0F, Mth.sin(age * 0.22F));
                grip.arm.xRot -= 1.25F * in;
                grip.arm.zRot += 0.75F * g * in;
                grip.blade.xRot -= (0.95F + tap * 0.25F) * in;
                hidden.arm.xRot -= 0.3F * in;
                hidden.arm.yRot -= 0.4F * hidden.sign * in;
                hidden.blade.xRot -= 0.6F * in;
            }
            case WINDUP -> {
                // mantis: both blades rise high, quivering
                float in = smooth(t / 5.0F);
                float q = Mth.sin(age * 5.3F) * 0.06F;
                for (Limb l : new Limb[] {this.right, this.left}) {
                    l.arm.xRot -= (2.3F + q) * in;
                    l.arm.zRot += 0.45F * l.sign * in;
                    l.blade.xRot -= (1.1F - q) * in;
                }
            }
            case DASH -> {
                // blades stream behind like a cloak
                float in = smooth(t / 3.0F);
                for (Limb l : new Limb[] {this.right, this.left}) {
                    l.arm.xRot += 1.35F * in;
                    l.arm.zRot += 0.3F * l.sign * in;
                    l.blade.xRot += 0.5F * in + Mth.sin(age * 2.0F + l.sign) * 0.08F;
                }
                this.head.xRot -= 0.25F * in;
            }
            case STUNNED -> {
                float decay = (float) Math.exp(-t / 20.0F);
                for (Limb l : new Limb[] {this.right, this.left}) {
                    l.arm.xRot += noise(age * 1.3F, s.seed + l.sign * 5.0F) * 1.4F * decay - 0.4F;
                    l.arm.zRot += (0.6F + noise(age * 1.1F, s.seed + l.sign) * 0.5F) * l.sign * decay;
                    l.blade.xRot += noise(age * 1.7F, s.seed - l.sign) * 0.8F;
                }
            }
            default -> {
                // folded; a blade twitches now and then (unless it is being stared at)
                float stillness = 1.0F - s.watched;
                float twitch = Math.max(0.0F, Mth.sin(age * 0.13F + s.seed)) ;
                this.right.blade.xRot -= twitch * twitch * 0.35F * stillness;
                this.left.blade.xRot -= Math.max(0.0F, Mth.sin(age * 0.11F + s.seed + 2.0F)) * 0.2F * stillness;
            }
        }
        if (s.watched > 0.0F && (action == PieceAction.IDLE || action == PieceAction.HIDE)) {
            // frozen like a statue while stared at
            float k = 1.0F - s.watched;
            this.body.zRot *= k;
            this.upper.zRot *= k;
            this.body.yScale = Mth.lerp(s.watched, this.body.yScale, 1.0F);
        }
    }

    private static final class Limb {
        final ModelPart arm;
        final ModelPart blade;
        /** +1 = right (-x), -1 = left (+x). */
        final float sign;

        Limb(ModelPart upper, String side) {
            this.arm = upper.getChild(side + "_arm");
            this.blade = this.arm.getChild(side + "_blade");
            this.sign = side.equals("right") ? 1.0F : -1.0F;
        }
    }
}
