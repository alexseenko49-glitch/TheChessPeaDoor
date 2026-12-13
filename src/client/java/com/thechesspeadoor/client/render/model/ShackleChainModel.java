package com.thechesspeadoor.client.render.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/**
 * v9 prisoner shackles (ARCHITECTURE.md §60/§63): a short iron chain of three links trailing back from the shackle band
 * round the base of a captured black piece to an iron ball on the ground. Origin = the back of the band at its middle
 * height (the renderer moves there); the ball rests 1.25 px below the origin. Texture
 * {@code textures/entity/piece/shackle_chain.png} (32x16, painted by tools/textures/texlib/v9_render.py; keep the
 * cubes in sync with {@code CHAIN_CUBES} there).
 */
public final class ShackleChainModel {
    public static final int TEXTURE_WIDTH = 32;
    public static final int TEXTURE_HEIGHT = 16;

    private final ModelPart chain;

    public ShackleChainModel(ModelPart root) {
        this.chain = root.getChild("chain");
    }

    public ModelPart chain() {
        return this.chain;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("chain", CubeListBuilder.create()
                .addBox("link_0", -0.5F, -0.5F, 0.0F, 1, 1, 2, 0, 0)
                .addBox("link_1", -0.5F, 0.25F, 1.5F, 1, 1, 2, 0, 3)
                .addBox("link_2", -0.5F, 0.25F, 3.5F, 1, 1, 2, 0, 6)
                .addBox("ball", -1.5F, -1.75F, 5.5F, 3, 3, 3, 8, 0),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
