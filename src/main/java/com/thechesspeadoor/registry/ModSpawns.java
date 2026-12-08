package com.thechesspeadoor.registry;

import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v3 spawning (ARCHITECTURE.md sections 21-23): spawn placements of the five new mobs and their natural spawns.
 * <ul>
 *   <li>Chess Spider: overworld caves (below sea level - 8, dark), weight 12 (vanilla spider: 100), groups of 1-2; also
 *       in the infected mines ({@code MinerSpawning}).</li>
 *   <li>Diamond Bird: mountain biomes, high up (sea level + 40), at night, weight 4, alone; also near a chess crystal
 *       at night ({@code MinerSpawning}).</li>
 *   <li>Miners: only in the infected mines ({@code MinerSpawning}) and from spawn eggs.</li>
 * </ul>
 * Also wires block breaking into the spiders' hearing.
 */
public final class ModSpawns {
    private ModSpawns() {}

    private static boolean natural(net.minecraft.world.entity.EntitySpawnReason reason) {
        return reason == net.minecraft.world.entity.EntitySpawnReason.NATURAL || reason == net.minecraft.world.entity.EntitySpawnReason.CHUNK_GENERATION;
    }

    private static boolean realmOk(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason) {
        return !natural(reason) || com.thechesspeadoor.world.ChessRealm.isRealm(level.getLevel());
    }

    private static boolean solidBelow(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
        var below = level.getBlockState(pos.below());
        return below.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) && below.getFluidState().isEmpty();
    }

    /** v7 realm animals: on solid ground in daylight (raw brightness > 8, like vanilla animals). */
    public static <T extends net.minecraft.world.entity.Mob> boolean checkRealmAnimal(net.minecraft.world.entity.EntityType<T> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!realmOk(level, reason)) return false;
        return solidBelow(level, pos) && (!natural(reason) || level.getRawBrightness(pos, 0) > 8);
    }

    /** v7 white pieces: realm ground, any light. */
    public static <T extends net.minecraft.world.entity.Mob> boolean checkRealmGround(net.minecraft.world.entity.EntityType<T> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        return realmOk(level, reason) && solidBelow(level, pos);
    }

    /** v7 sentinel / wraith: realm, dark like a vanilla monster. */
    public static <T extends Monster> boolean checkRealmMonster(net.minecraft.world.entity.EntityType<T> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        return realmOk(level, reason) && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    /** v7 trian hunter: naturally only in the realm during the Trian (any light). */
    public static <T extends Monster> boolean checkTrianHunter(net.minecraft.world.entity.EntityType<T> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        if (natural(reason) && !com.thechesspeadoor.world.RealmClock.isTrian(level.getLevel())) return false;
        return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL && solidBelow(level, pos);
    }

    /** v7 trigon: naturally only in the realm during the Trian, in open air under the sky, at most 12 above ground. */
    public static boolean checkTrigon(net.minecraft.world.entity.EntityType<com.thechesspeadoor.entity.creature.TrigonEntity> type,
            net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.EntitySpawnReason reason,
            net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!natural(reason)) return true;
        if (!com.thechesspeadoor.world.RealmClock.isTrian(level.getLevel())) return false;
        if (!level.getBlockState(pos).isAir() || !level.canSeeSky(pos)) return false;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return pos.getY() >= ground && pos.getY() <= ground + 12;
    }

    public static void init() {
        SpawnPlacements.register(ModEntities.CHESS_SPIDER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ChessSpiderEntity::checkSpiderSpawnRules);
        SpawnPlacements.register(ModEntities.DIAMOND_BIRD, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                DiamondBirdEntity::checkBirdSpawnRules);
        SpawnPlacements.register(ModEntities.DIAMOND_ROOK_MINER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.GOLDEN_KNIGHT_MINER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.COPPER_BISHOP_MINER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);

        // v4: the chess pieces themselves spawn naturally only in the Chess Realm (its biomes list them)
        SpawnPlacements.register(ModEntities.PAWN, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.KNIGHT, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.BISHOP, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.ROOK, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.QUEEN, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.KING, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);
        SpawnPlacements.register(ModEntities.GOLDEN_ROOK, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.thechesspeadoor.entity.creature.GoldenRookEntity::checkGoldenRookSpawnRules);

        // v4: the pawn miner digs through overworld caves even without infection (dark, below y 40, rare)
        SpawnPlacements.register(ModEntities.PAWN_MINER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.thechesspeadoor.entity.miner.PawnMinerEntity::checkPawnMinerSpawnRules);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, ModEntities.PAWN_MINER, 6, 1, 2);

        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, ModEntities.CHESS_SPIDER, 12, 1, 2);
        BiomeModifications.addSpawn(BiomeSelectors.tag(BiomeTags.IS_MOUNTAIN), MobCategory.MONSTER, ModEntities.DIAMOND_BIRD, 4, 1, 1);

        // v7 (ARCHITECTURE.md sections 42-46): realm-only natural spawns, listed in the realm biome JSONs / Trian lists
        SpawnPlacements.register(ModEntities.CHECKER_BOAR, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkRealmAnimal);
        SpawnPlacements.register(ModEntities.EBONY_HEN, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkRealmAnimal);
        for (var white : new net.minecraft.world.entity.EntityType[]{ModEntities.WHITE_PAWN, ModEntities.WHITE_KNIGHT, ModEntities.WHITE_BISHOP,
                ModEntities.WHITE_ROOK, ModEntities.WHITE_QUEEN, ModEntities.WHITE_KING}) {
            @SuppressWarnings("unchecked")
            net.minecraft.world.entity.EntityType<com.thechesspeadoor.entity.army.WhitePieceEntity> t = white;
            SpawnPlacements.register(t, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ModSpawns::checkRealmGround);
        }
        SpawnPlacements.register(ModEntities.BLACK_SENTINEL, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkRealmMonster);
        SpawnPlacements.register(ModEntities.CHECKER_WRAITH, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkRealmMonster);
        SpawnPlacements.register(ModEntities.TRIAN_HUNTER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkTrianHunter);
        SpawnPlacements.register(ModEntities.TRIGON, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ModSpawns::checkTrigon);

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel sl) ChessSpiderEntity.hearBlockBreak(sl, pos, player);
        });
    }
}
