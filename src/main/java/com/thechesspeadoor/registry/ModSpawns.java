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

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel sl) ChessSpiderEntity.hearBlockBreak(sl, pos, player);
        });
    }
}
