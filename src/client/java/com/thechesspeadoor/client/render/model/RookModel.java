package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.RookRenderState;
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
 * Rook: 34 px tall (hitbox 1.0 x 2.2), a squat stone tower with arrow-slit eyes, a flared
 * parapet and four corner merlons (the "head" part, which rattles when it charges or crashes).
 */
public class RookModel extends ChessPieceModel<RookRenderState> {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    public RookModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("base", -7.0F, -3.0F, -7.0F, 14, 3, 14, 40, 0)
                .addBox("base_ring", -6.0F, -5.0F, -6.0F, 12, 2, 12, 48, 29)
                .addBox("tower", -5.0F, -24.0F, -5.0F, 10, 19, 10, 0, 0),
                PartPose.ZERO);
        PartDefinition upper = body.addOrReplaceChild("upper", CubeListBuilder.create()
                .addBox("flare", -6.0F, -4.0F, -6.0F, 12, 4, 12, 0, 29),
                PartPose.offset(0.0F, -24.0F, 0.0F));
        upper.addOrReplaceChild("head", CubeListBuilder.create()
                .addBox("merlon_0", -6.0F, -6.0F, -6.0F, 4, 6, 4, 96, 0)
                .addBox("merlon_1", 2.0F, -6.0F, -6.0F, 4, 6, 4, 112, 0)
                .addBox("merlon_2", -6.0F, -6.0F, 2.0F, 4, 6, 4, 96, 29)
                .addBox("merlon_3", 2.0F, -6.0F, 2.0F, 4, 6, 4, 112, 29),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    @Override
    protected Gait gait() {
        return Gait.STOMP;
    }

    @Override
    protected void look(RookRenderState s, float weight) {
        // a tower does not turn its battlements; the arrow-slit eyes face where the body faces
    }

    @Override
    protected void animatePiece(RookRenderState s, PieceAction action, float t) {
        float age = s.ageInTicks;
        switch (action) {
            case WINDUP -> {
                // lowers itself like a bull and scrapes, instead of leaning back
                float in = smooth(t / 8.0F);
                this.body.xRot += 0.5F * in;
                this.body.zRot += Mth.sin(age * 0.9F) * 0.05F * in;
                this.head.y += Mth.abs(Mth.sin(age * 2.5F)) * 0.5F * in;
            }
            case DASH -> {
                // battering ram: hard lean, battlements rattling
                float c = 0.4F + 0.6F * s.chargeSpeed;
                this.body.xRot += 0.18F * c;
                this.head.y -= Math.abs(noise(age * 3.0F, s.seed)) * 1.2F * c;
                this.head.zRot += noise(age * 2.7F, s.seed + 2.0F) * 0.06F * c;
                this.head.xRot += noise(age * 2.2F, s.seed + 5.0F) * 0.05F * c;
            }
            case STUNNED -> {
                // crashed into a wall: the top keeps ringing
                float decay = (float) Math.exp(-t / 15.0F);
                this.head.y -= Math.abs(Mth.sin(t * 1.6F)) * 1.5F * decay;
                this.head.zRot += Mth.sin(t * 1.3F) * 0.18F * decay;
                this.upper.xRot += Mth.sin(t * 0.9F) * 0.1F * decay;
            }
            default -> {
            }
        }
    }
}
