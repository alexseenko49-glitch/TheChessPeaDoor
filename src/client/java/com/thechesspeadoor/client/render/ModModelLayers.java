package com.thechesspeadoor.client.render;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Model layer locations of all mod entities (registered in {@link ModRendering}). */
public final class ModModelLayers {
    public static final ModelLayerLocation CHESS_MONSTER = create("chess_monster");
    public static final ModelLayerLocation PAWN = create("pawn");
    public static final ModelLayerLocation KNIGHT = create("knight");
    public static final ModelLayerLocation BISHOP = create("bishop");
    public static final ModelLayerLocation ROOK = create("rook");
    public static final ModelLayerLocation QUEEN = create("queen");
    public static final ModelLayerLocation KING = create("king");

    private ModModelLayers() {}

    private static ModelLayerLocation create(String name) {
        return new ModelLayerLocation(TheChessPeaDoor.id(name), "main");
    }
}
