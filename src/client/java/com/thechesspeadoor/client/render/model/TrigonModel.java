package com.thechesspeadoor.client.render.model;

import com.thechesspeadoor.client.render.state.TrigonRenderState;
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
 * Trigon: a floating green triangle (hitbox 0.8 x 0.8) like the Trian sky emblem, one eye in the middle, three
 * little triangles orbiting it on a tilted ring. Plates are alpha-cut to triangles in the texture.
 *
 * <p>Animations (spin = age): the triangle slowly turns about its vertical axis and bobs, the orbit ring spins the
 * other way, tilted and wobbling, each little triangle tumbling on its own; the eye counter-rotates so it keeps
 * looking at whatever the trigon looks at. {@code fade}: while (dis)appearing everything shrinks to a point and the
 * orbit widens (the triangles fly apart).
 * Geometry: tools/textures/specs/trigon.py (layergen.py writes createBodyLayer below).
 */
public class TrigonModel extends EntityModel<TrigonRenderState> {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 32;
    private static final float DEG = Mth.PI / 180.0F;

    private final ModelPart body;
    private final ModelPart eye;
    private final ModelPart orbit;
    private final ModelPart[] orbs = new ModelPart[3];

    public TrigonModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        ModelPart r = root.getChild("root");
        this.body = r.getChild("body");
        this.eye = this.body.getChild("eye");
        this.orbit = r.getChild("orbit");
        for (int i = 0; i < 3; i++) {
            this.orbs[i] = this.orbit.getChild("orb_" + i);
        }
    }

    // BEGIN GENERATED LAYER (tools/textures/layergen.py trigon; do not edit by hand)
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bodyPart = rootPart.addOrReplaceChild("body", CubeListBuilder.create()
                .addBox("tri", -6.0F, -6.5F, -0.5F, 12, 11, 1, 0, 0),
                PartPose.offset(0.0F, -8.0F, 0.0F));
        PartDefinition eyePart = bodyPart.addOrReplaceChild("eye", CubeListBuilder.create()
                .addBox("eye", -1.5F, -1.5F, -1.0F, 3, 3, 2, 0, 12),
                PartPose.ZERO);
        PartDefinition orbitPart = rootPart.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.offset(0.0F, -8.0F, 0.0F));
        PartDefinition orb0Part = orbitPart.addOrReplaceChild("orb_0", CubeListBuilder.create()
                .addBox("orb_a", -2.5F, -2.5F, -0.5F, 5, 4, 1, 26, 0),
                PartPose.offset(0.0F, 0.0F, -10.0F));
        PartDefinition orb1Part = orbitPart.addOrReplaceChild("orb_1", CubeListBuilder.create()
                .addBox("orb_b", -2.5F, -2.5F, -0.5F, 5, 4, 1, 38, 0),
                PartPose.offset(8.66F, 0.0F, 5.0F));
        PartDefinition orb2Part = orbitPart.addOrReplaceChild("orb_2", CubeListBuilder.create()
                .addBox("orb_c", -2.5F, -2.5F, -0.5F, 5, 4, 1, 50, 0),
                PartPose.offset(-8.66F, 0.0F, 5.0F));
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
    // END GENERATED LAYER

    @Override
    public void setupAnim(TrigonRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed;
        float f = s.fade;
        float bob = Mth.sin(age * 0.11F) * 1.2F;
        this.body.y += bob;
        this.body.yRot = age * 0.045F;
        this.body.zRot = Mth.sin(age * 0.05F) * 0.08F;
        float scale = 0.15F + 0.85F * f;
        this.body.xScale = this.body.yScale = this.body.zScale = scale;
        // the eye keeps looking at its target despite the spin
        this.eye.yRot = -this.body.yRot + Mth.clamp(s.yRot, -60.0F, 60.0F) * DEG;
        this.eye.xRot = Mth.clamp(s.xRot, -40.0F, 40.0F) * DEG;
        this.eye.z = -0.05F;

        this.orbit.y += bob * 0.6F + Mth.sin(age * 0.07F + 1.0F) * 0.6F;
        this.orbit.yRot = -age * 0.11F;
        this.orbit.xRot = 0.35F + Mth.sin(age * 0.03F) * 0.15F;
        this.orbit.zRot = Mth.cos(age * 0.04F) * 0.2F;
        float spread = 1.0F + (1.0F - f) * 1.6F;
        float orbScale = 0.3F + 0.7F * f;
        for (int i = 0; i < 3; i++) {
            ModelPart o = this.orbs[i];
            o.x *= spread;
            o.z *= spread;
            o.yRot = age * 0.2F + i * 2.1F;
            o.zRot = Mth.sin(age * 0.15F + i) * 0.5F;
            o.y += Mth.sin(age * 0.2F + i * 2.1F) * 0.8F;
            o.xScale = o.yScale = o.zScale = orbScale;
        }
    }
}
