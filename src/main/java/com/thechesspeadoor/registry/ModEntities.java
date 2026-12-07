package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.MonsterArmEntity;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.entity.creature.GoldenRookEntity;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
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
    }
}
