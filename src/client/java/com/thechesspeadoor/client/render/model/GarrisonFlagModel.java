package com.thechesspeadoor.client.render.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/**
 * v8 garrison cue (ARCHITECTURE.md §52/§57): a little white pennant on a gilt staff carried on the back of a white
 * piece whose order is {@code GARRISON}. Two static root parts that the renderer submits separately: the {@code pole}
 * (origin at its foot, 16 px tall with a gold finial) and the {@code flag} (a flat 8x6 swallow-tailed pennant, origin
 * at the hoist's top corner) which the renderer sways around its hoist. Texture
 * {@code textures/entity/white_piece/garrison_flag.png} (32x16).
 */
public final class GarrisonFlagModel {
    public static final int TEXTURE_WIDTH = 32;
    public static final int TEXTURE_HEIGHT = 16;
    /** Height of the staff above its foot, in px; the flag hangs from {@link #FLAG_TOP} px above the foot. */
    public static final float POLE_HEIGHT = 16.0F;
    public static final float FLAG_TOP = 14.0F;

    private final ModelPart pole;
    private final ModelPart flag;

    public GarrisonFlagModel(ModelPart root) {
        this.pole = root.getChild("pole");
        this.flag = root.getChild("flag");
    }

    public ModelPart pole() {
        return this.pole;
    }

    public ModelPart flag() {
        return this.flag;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("pole", CubeListBuilder.create()
                .addBox("staff", -0.5F, -14.0F, -0.5F, 1, 14, 1, 0, 0)
                .addBox("finial", -1.0F, -16.0F, -1.0F, 2, 2, 2, 4, 0),
                PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("flag", CubeListBuilder.create()
                .addBox("pennant", 0.0F, 0.0F, 0.0F, 8, 6, 0, 4, 4),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
