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
    public static final ModelLayerLocation MONSTER_ARM = create("monster_arm");
    public static final ModelLayerLocation COMPANION_KNIGHT = create("companion_knight");
    public static final ModelLayerLocation DIAMOND_ROOK_MINER = create("diamond_rook_miner");
    public static final ModelLayerLocation GOLDEN_KNIGHT_MINER = create("golden_knight_miner");
    public static final ModelLayerLocation COPPER_BISHOP_MINER = create("copper_bishop_miner");
    public static final ModelLayerLocation DIAMOND_BIRD = create("diamond_bird");
    public static final ModelLayerLocation CHESS_SPIDER = create("chess_spider");
    public static final ModelLayerLocation PAWN_MINER = create("pawn_miner");
    public static final ModelLayerLocation GOLDEN_ROOK = create("golden_rook");
    // v7
    public static final ModelLayerLocation BLACK_SENTINEL = create("black_sentinel");
    public static final ModelLayerLocation CHECKER_WRAITH = create("checker_wraith");
    public static final ModelLayerLocation TRIAN_HUNTER = create("trian_hunter");
    public static final ModelLayerLocation TRIGON = create("trigon");
    public static final ModelLayerLocation CHECKER_BOAR = create("checker_boar");
    public static final ModelLayerLocation EBONY_HEN = create("ebony_hen");
    public static final ModelLayerLocation CHESS_CITIZEN = create("chess_citizen");
    public static final ModelLayerLocation ROOK_GUARD = create("rook_guard");
    // v8: armour fitted to the white pieces, garrison pennant
    public static final ModelLayerLocation WHITE_ARMOR_PAWN = create("white_armor_pawn");
    public static final ModelLayerLocation WHITE_ARMOR_KNIGHT = create("white_armor_knight");
    public static final ModelLayerLocation WHITE_ARMOR_BISHOP = create("white_armor_bishop");
    public static final ModelLayerLocation WHITE_ARMOR_ROOK = create("white_armor_rook");
    public static final ModelLayerLocation WHITE_ARMOR_QUEEN = create("white_armor_queen");
    public static final ModelLayerLocation WHITE_ARMOR_KING = create("white_armor_king");
    public static final ModelLayerLocation GARRISON_FLAG = create("garrison_flag");
    // v9: prisoner shackle chain of captured black pieces
    public static final ModelLayerLocation SHACKLE_CHAIN = create("shackle_chain");

    private ModModelLayers() {}

    private static ModelLayerLocation create(String name) {
        return new ModelLayerLocation(TheChessPeaDoor.id(name), "main");
    }
}
