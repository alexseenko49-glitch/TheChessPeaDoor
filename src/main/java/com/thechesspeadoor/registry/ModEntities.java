package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterArmEntity;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.entity.creature.GoldenRookEntity;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import com.thechesspeadoor.entity.city.ChessCitizenEntity;
import com.thechesspeadoor.entity.city.RookGuardEntity;
import com.thechesspeadoor.entity.creature.CheckerBoarEntity;
import com.thechesspeadoor.entity.creature.EbonyHenEntity;
import com.thechesspeadoor.entity.creature.TrigonEntity;
import com.thechesspeadoor.entity.hostile.BlackSentinelEntity;
import com.thechesspeadoor.entity.hostile.CheckerWraithEntity;
import com.thechesspeadoor.entity.hostile.TrianHunterEntity;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.entity.miner.PawnMinerEntity;
import com.thechesspeadoor.entity.miner.CopperBishopMinerEntity;
import com.thechesspeadoor.entity.miner.DiamondRookMinerEntity;
import com.thechesspeadoor.entity.miner.GoldenKnightMinerEntity;
import com.thechesspeadoor.entity.projectile.CannonShotEntity;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.entity.piece.BishopEntity;
import com.thechesspeadoor.entity.piece.KingEntity;
import com.thechesspeadoor.entity.piece.KnightEntity;
import com.thechesspeadoor.entity.piece.PawnEntity;
import com.thechesspeadoor.entity.piece.QueenEntity;
import com.thechesspeadoor.entity.piece.RookEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Entity types. Hitbox sizes are part of the model/texture contract (see ARCHITECTURE.md).
 */
public final class ModEntities {
    /**
     * The Chess Monster: thin humanoid, 3 blocks tall (model), very long arms. Its collision box is only
     * 0.6 x 1.9 so it can squeeze through 1-block-wide doorways (the renderer hunches it under low ceilings).
     */
    public static final EntityType<ChessMonsterEntity> CHESS_MONSTER = register("chess_monster",
            EntityType.Builder.of(ChessMonsterEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.9F).eyeHeight(1.75F).clientTrackingRange(16).fireImmune());

    public static final EntityType<PawnEntity> PAWN = register("pawn",
            EntityType.Builder.of(PawnEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.2F).eyeHeight(1.0F).clientTrackingRange(10));

    public static final EntityType<KnightEntity> KNIGHT = register("knight",
            EntityType.Builder.of(KnightEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 1.8F).eyeHeight(1.55F).clientTrackingRange(10));

    public static final EntityType<RookEntity> ROOK = register("rook",
            EntityType.Builder.of(RookEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 2.2F).eyeHeight(1.9F).clientTrackingRange(10));

    /** Bishop: exactly 2 blocks tall and 1 block wide. */
    public static final EntityType<BishopEntity> BISHOP = register("bishop",
            EntityType.Builder.of(BishopEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 2.0F).eyeHeight(1.7F).clientTrackingRange(12));

    public static final EntityType<QueenEntity> QUEEN = register("queen",
            EntityType.Builder.of(QueenEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.6F).eyeHeight(2.3F).clientTrackingRange(10));

    public static final EntityType<KingEntity> KING = register("king",
            EntityType.Builder.of(KingEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 3.0F).eyeHeight(2.6F).clientTrackingRange(10));

    /** v2: the knight from the lab generator (captive, then companion). */
    public static final EntityType<CompanionKnightEntity> COMPANION_KNIGHT = register("companion_knight",
            EntityType.Builder.of(CompanionKnightEntity::new, MobCategory.CREATURE)
                    .sized(0.8F, 1.6F).eyeHeight(1.35F).clientTrackingRange(10));

    /** v2: a Chess Monster arm reaching into the player's base (entity position = the hand). */
    public static final EntityType<MonsterArmEntity> MONSTER_ARM = register("monster_arm",
            EntityType.Builder.of(MonsterArmEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.7F).eyeHeight(0.35F).clientTrackingRange(10).noSummon());

    // ---------------------------------------------------------------- v3
    public static final EntityType<DiamondRookMinerEntity> DIAMOND_ROOK_MINER = register("diamond_rook_miner",
            EntityType.Builder.of(DiamondRookMinerEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 2.2F).eyeHeight(1.9F).clientTrackingRange(10));
    public static final EntityType<GoldenKnightMinerEntity> GOLDEN_KNIGHT_MINER = register("golden_knight_miner",
            EntityType.Builder.of(GoldenKnightMinerEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 1.8F).eyeHeight(1.55F).clientTrackingRange(10));
    public static final EntityType<CopperBishopMinerEntity> COPPER_BISHOP_MINER = register("copper_bishop_miner",
            EntityType.Builder.of(CopperBishopMinerEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.95F).eyeHeight(1.7F).clientTrackingRange(12));
    public static final EntityType<DiamondBirdEntity> DIAMOND_BIRD = register("diamond_bird",
            EntityType.Builder.of(DiamondBirdEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 0.9F).eyeHeight(0.5F).clientTrackingRange(12));
    public static final EntityType<ChessSpiderEntity> CHESS_SPIDER = register("chess_spider",
            EntityType.Builder.of(ChessSpiderEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 0.5F).eyeHeight(0.35F).clientTrackingRange(10));
    public static final EntityType<CannonShotEntity> CANNON_SHOT = register("cannon_shot",
            EntityType.Builder.<CannonShotEntity>of(CannonShotEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1));

    // ---------------------------------------------------------------- v4
    public static final EntityType<PawnMinerEntity> PAWN_MINER = register("pawn_miner",
            EntityType.Builder.of(PawnMinerEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.2F).eyeHeight(1.0F).clientTrackingRange(10));
    public static final EntityType<GoldenRookEntity> GOLDEN_ROOK = register("golden_rook",
            EntityType.Builder.of(GoldenRookEntity::new, MobCategory.CREATURE)
                    .sized(1.0F, 1.9F).eyeHeight(1.6F).clientTrackingRange(10));

    // ---------------------------------------------------------------- v5
    /** The giant boss: hitbox covers the part above ground (6 wide, 18 tall). */
    public static final EntityType<GiantChessMonsterEntity> GIANT_CHESS_MONSTER = register("giant_chess_monster",
            EntityType.Builder.of(GiantChessMonsterEntity::new, MobCategory.MONSTER)
                    .sized(6.0F, 18.0F).eyeHeight(16.0F).clientTrackingRange(16).fireImmune());

    // ---------------------------------------------------------------- v7 (ARCHITECTURE.md §42–§47)
    public static final EntityType<BlackSentinelEntity> BLACK_SENTINEL = register("black_sentinel",
            EntityType.Builder.of(BlackSentinelEntity::new, MobCategory.MONSTER)
                    .sized(1.1F, 2.4F).eyeHeight(2.1F).clientTrackingRange(10));
    public static final EntityType<CheckerWraithEntity> CHECKER_WRAITH = register("checker_wraith",
            EntityType.Builder.of(CheckerWraithEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.9F).eyeHeight(1.6F).clientTrackingRange(10));
    public static final EntityType<TrianHunterEntity> TRIAN_HUNTER = register("trian_hunter",
            EntityType.Builder.of(TrianHunterEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.3F).eyeHeight(1.0F).clientTrackingRange(10));
    public static final EntityType<TrigonEntity> TRIGON = register("trigon",
            EntityType.Builder.of(TrigonEntity::new, MobCategory.AMBIENT)
                    .sized(0.8F, 0.8F).eyeHeight(0.4F).clientTrackingRange(10));
    public static final EntityType<CheckerBoarEntity> CHECKER_BOAR = register("checker_boar",
            EntityType.Builder.of(CheckerBoarEntity::new, MobCategory.CREATURE)
                    .sized(0.95F, 0.9F).eyeHeight(0.7F).clientTrackingRange(10));
    public static final EntityType<EbonyHenEntity> EBONY_HEN = register("ebony_hen",
            EntityType.Builder.of(EbonyHenEntity::new, MobCategory.CREATURE)
                    .sized(0.45F, 0.75F).eyeHeight(0.65F).clientTrackingRange(10));
    public static final EntityType<ChessCitizenEntity> CHESS_CITIZEN = register("chess_citizen",
            EntityType.Builder.of(ChessCitizenEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.6F).eyeHeight(1.4F).clientTrackingRange(10));
    public static final EntityType<RookGuardEntity> ROOK_GUARD = register("rook_guard",
            EntityType.Builder.of(RookGuardEntity::new, MobCategory.MISC)
                    .sized(1.2F, 2.8F).eyeHeight(2.4F).clientTrackingRange(10));
    public static final EntityType<WhitePieceEntity> WHITE_PAWN = register("white_pawn",
            EntityType.Builder.<WhitePieceEntity>of((t, l) -> new WhitePieceEntity(t, l, PieceKind.PAWN), MobCategory.CREATURE)
                    .sized(0.7F, 1.2F).eyeHeight(1.0F).clientTrackingRange(10));
    public static final EntityType<WhitePieceEntity> WHITE_KNIGHT = register("white_knight",
            EntityType.Builder.<WhitePieceEntity>of((t, l) -> new WhitePieceEntity(t, l, PieceKind.KNIGHT), MobCategory.CREATURE)
                    .sized(0.8F, 1.8F).eyeHeight(1.6F).clientTrackingRange(10));
    public static final EntityType<WhitePieceEntity> WHITE_BISHOP = register("white_bishop",
            EntityType.Builder.<WhitePieceEntity>of((t, l) -> new WhitePieceEntity(t, l, PieceKind.BISHOP), MobCategory.CREATURE)
                    .sized(1.0F, 2.0F).eyeHeight(1.8F).clientTrackingRange(10));
    public static final EntityType<WhitePieceEntity> WHITE_ROOK = register("white_rook",
            EntityType.Builder.<WhitePieceEntity>of((t, l) -> new WhitePieceEntity(t, l, PieceKind.ROOK), MobCategory.CREATURE)
                    .sized(1.0F, 2.2F).eyeHeight(2.0F).clientTrackingRange(10));
    public static final EntityType<WhitePieceEntity> WHITE_QUEEN = register("white_queen",
            EntityType.Builder.<WhitePieceEntity>of((t, l) -> new WhitePieceEntity(t, l, PieceKind.QUEEN), MobCategory.CREATURE)
                    .sized(0.9F, 2.6F).eyeHeight(2.4F).clientTrackingRange(10));
    public static final EntityType<WhiteKingEntity> WHITE_KING = register("white_king",
            EntityType.Builder.of(WhiteKingEntity::new, MobCategory.CREATURE)
                    .sized(1.0F, 3.0F).eyeHeight(2.7F).clientTrackingRange(10));

    private ModEntities() {}

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, TheChessPeaDoor.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(CHESS_MONSTER, ChessMonsterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PAWN, PawnEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(KNIGHT, KnightEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ROOK, RookEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BISHOP, BishopEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(QUEEN, QueenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(KING, KingEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(COMPANION_KNIGHT, CompanionKnightEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MONSTER_ARM, MonsterArmEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DIAMOND_ROOK_MINER, DiamondRookMinerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLDEN_KNIGHT_MINER, GoldenKnightMinerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(COPPER_BISHOP_MINER, CopperBishopMinerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DIAMOND_BIRD, DiamondBirdEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHESS_SPIDER, ChessSpiderEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PAWN_MINER, PawnMinerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLDEN_ROOK, GoldenRookEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GIANT_CHESS_MONSTER, GiantChessMonsterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BLACK_SENTINEL, BlackSentinelEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHECKER_WRAITH, CheckerWraithEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TRIAN_HUNTER, TrianHunterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TRIGON, TrigonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHECKER_BOAR, CheckerBoarEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(EBONY_HEN, EbonyHenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHESS_CITIZEN, ChessCitizenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ROOK_GUARD, RookGuardEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WHITE_PAWN, WhitePieceEntity.createAttributes(PieceKind.PAWN));
        FabricDefaultAttributeRegistry.register(WHITE_KNIGHT, WhitePieceEntity.createAttributes(PieceKind.KNIGHT));
        FabricDefaultAttributeRegistry.register(WHITE_BISHOP, WhitePieceEntity.createAttributes(PieceKind.BISHOP));
        FabricDefaultAttributeRegistry.register(WHITE_ROOK, WhitePieceEntity.createAttributes(PieceKind.ROOK));
        FabricDefaultAttributeRegistry.register(WHITE_QUEEN, WhitePieceEntity.createAttributes(PieceKind.QUEEN));
        FabricDefaultAttributeRegistry.register(WHITE_KING, WhitePieceEntity.createAttributes(PieceKind.KING));
    }
}
