package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.KnightRenderState;
import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.thechesspeadoor.client.render.model.PoseBlender.hash;
import static com.thechesspeadoor.client.render.model.PoseBlender.smooth;

/** Knight: 28 px tall (hitbox 0.8 x 1.8), plinth + arched horse neck + head with mane, ears and a jaw. */
public class KnightModel extends ChessPieceModel<KnightRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;

    private final ModelPart jaw;

    public KnightModel(ModelPart root) {
        super(root);
        this.jaw = this.head.getChild("jaw");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -6.0F, -3.0F, -6.0F, 12, 3, 12, 0, 19)
                .addBox("base_ring", -5.0F, -5.0F, -5.0F, 10, 2, 10, 0, 34)
                .addBox("plinth", -4.0F, -7.0F, -4.0F, 8, 2, 8, 0, 46),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("neck", -3.5F, -12.0F, -3.5F, 7, 12, 7, 0, 0)
                .addBox("chest_front", -3.0F, -7.0F, -5.5F, 6, 6, 2, 48, 19)
                .addBox("mane", -1.0F, -14.0F, 3.5F, 2, 12, 2, 56, 0),
                PartPose.offsetAndRotation(0.0F, -7.0F, 0.5F, 0.1F, 0.0F, 0.0F));
        PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("skull", -3.0F, -6.0F, -4.0F, 6, 6, 8, 28, 0)
                .addBox("muzzle", -2.0F, -4.0F, -9.0F, 4, 4, 5, 40, 34)
                .addBox("ear_r", -3.0F, -9.0F, 1.0F, 2, 3, 1, 48, 46)
                .addBox("ear_l", 1.0F, -9.0F, 1.0F, 2, 3, 1, 54, 46)
                .addBox("head_mane", -1.0F, -7.0F, 4.0F, 2, 7, 1, 58, 34),
                PartPose.offsetAndRotation(0.0F, -12.0F, -0.5F, 0.28F, 0.0F, 0.0F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .addBox("jaw", -2.0F, 0.0F, -4.0F, 4, 1, 4, 32, 46),
                PartPose.offset(0.0F, 0.0F, -4.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.CANTER;
    }

    @Override
    protected void animatePiece(KnightRenderState s, PieceAction action, float t) {
        float age = s.ageInTicks;
        switch (action) {
            case WINDUP -> {
                // rears up, jaw open, before the L-leap
                float in = smooth(t / 6.0F);
                this.upper.xRot -= 0.38F * in;
                this.head.xRot -= 0.2F * in;
                this.jaw.xRot += 0.5F * in;
            }
            case LEAP -> {
                // neck stretched forward, maw gaping, ready to stomp
                float fall = s.verticalSpeed < 0.0F ? 1.0F : 0.0F;
                this.upper.xRot += 0.15F + 0.25F * fall;
                this.jaw.xRot += 0.6F;
                this.head.xRot -= 0.15F * (1.0F - fall);
                // v9 L-jump (2 + 1): the body corkscrews a quarter turn into the corner of the L at the top of the arc
                // and straightens out for the landing, the head leading the turn
                float arc = Mth.clamp(t / 12.0F, 0.0F, 1.0F);
                float turn = Mth.sin(arc * Mth.PI) * smooth(Mth.clamp(t / 4.0F, 0.0F, 1.0F));
                this.body.yRot += 0.75F * s.side * turn;
                this.body.zRot -= 0.18F * s.side * turn;
                this.head.yRot += 0.35F * s.side * turn;
                squash(1.0F + 0.08F * turn);
            }
            // v9: asleep, snoring with the jaw on every breath
            case SLEEP -> this.jaw.xRot += 0.06F + 0.1F * Math.max(0.0F, ChessPieceModel.breath(s));
            case STUNNED -> this.jaw.xRot += 0.4F;
            // v8: munching (the shared pose bobs and dips the head)
            case EAT -> this.jaw.xRot += Math.max(0.0F, Mth.sin(t * 1.3F)) * 0.45F;
            case THROW -> this.jaw.xRot += Math.max(0.0F, ChessPieceModel.fling(ChessPieceModel.throwPhase(t))) * 0.35F;
            default -> {
                // occasional snort / head toss
                int step = (int) (age / 60.0F);
                float local = age - step * 60.0F;
                if (hash(step, s.seed) > 0.6F && local < 12.0F) {
                    float k = Mth.sin(local / 12.0F * Mth.PI);
                    this.head.xRot -= 0.35F * k;
                    this.jaw.xRot += 0.3F * k;
                }
                this.jaw.xRot += Math.max(0.0F, Mth.sin(age * 0.07F + s.seed)) * 0.06F;
            }
        }
        // landing stomp squash
        if (s.ticksSinceLanding < 8.0F) {
            float k = 1.0F - s.ticksSinceLanding / 8.0F;
            squash(1.0F - 0.2F * k * k);
            this.upper.xRot += 0.15F * k;
        }
    }
}
