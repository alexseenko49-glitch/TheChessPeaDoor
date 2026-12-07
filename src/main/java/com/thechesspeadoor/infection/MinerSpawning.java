package com.thechesspeadoor.infection;

import com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity;
import com.thechesspeadoor.config.ModConfig;
import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.entity.miner.CopperBishopMinerEntity;
import com.thechesspeadoor.entity.miner.DiamondRookMinerEntity;
import com.thechesspeadoor.entity.miner.GoldenKnightMinerEntity;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * v3: miners (§21) appear in the infected mine tunnels around a chess crystal while a player is near (every 10 s a
 * chance, at most {@link #MAX_MINERS} around one core), at a tunnel point the player cannot see.
 */
public final class MinerSpawning {
    public static final int MAX_MINERS = 4;
    public static final double PLAYER_RANGE = 64.0;
    public static final int MAX_SPIDERS = 3;

    private MinerSpawning() {}

    /** Called by the core every 200 ticks. */
    public static void coreTick(ServerLevel level, ChessCrystalCoreBlockEntity core) {
        if (!ModConfig.get().minerSpawningEnabled || level.getDifficulty() == Difficulty.PEACEFUL) return;
        BlockPos c = core.getBlockPos();
        ServerPlayer near = null;
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.distanceToSqr(c.getX(), c.getY(), c.getZ()) < PLAYER_RANGE * PLAYER_RANGE) {
                near = p;
                break;
            }
        }
        if (near == null) return;
        AABB area = new AABB(c).inflate(PLAYER_RANGE);
        // a Diamond Bird circles the crystal at night
        if (!level.isBrightOutside() && level.random.nextInt(4) == 0
                && level.getEntitiesOfClass(DiamondBirdEntity.class, area, b -> true).isEmpty()) {
            BlockPos sky = c.above(14 + level.random.nextInt(6));
            if (level.isEmptyBlock(sky) && level.isEmptyBlock(sky.above())) {
                DiamondBirdEntity bird = ModEntities.DIAMOND_BIRD.create(level, EntitySpawnReason.EVENT);
                if (bird != null) {
                    bird.snapTo(sky.getX() + 0.5, sky.getY(), sky.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
                    level.addFreshEntity(bird);
                }
            }
        }
        // chess spiders crawl in the infected mine
        if (level.random.nextInt(3) == 0 && level.getEntitiesOfClass(ChessSpiderEntity.class, area, sp -> true).size() < MAX_SPIDERS) {
            List<BlockPos> pts = core.minePoints();
            if (!pts.isEmpty()) {
                BlockPos p = pts.get(level.random.nextInt(pts.size()));
                if (level.isLoaded(p) && near.distanceToSqr(p.getX(), p.getY(), p.getZ()) > 10 * 10) spawn(level, ModEntities.CHESS_SPIDER, p);
            }
        }
        // v4: rarely a golden rook wanders near the crystal (on the surface around it)
        if (level.random.nextInt(12) == 0 && level.getEntitiesOfClass(com.thechesspeadoor.entity.creature.GoldenRookEntity.class,
                area, g -> true).isEmpty()) {
            double ang = level.random.nextDouble() * Math.PI * 2.0;
            int r = 8 + level.random.nextInt(10);
            int x = c.getX() + (int) Math.round(Math.cos(ang) * r), z = c.getZ() + (int) Math.round(Math.sin(ang) * r);
            if (level.isLoaded(new BlockPos(x, c.getY(), z))) {
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                spawn(level, ModEntities.GOLDEN_ROOK, new BlockPos(x, y, z));
            }
        }
        int miners = level.getEntitiesOfClass(AbstractChessPieceEntity.class, area, MinerSpawning::isMiner).size();
        if (miners >= MAX_MINERS || level.random.nextInt(3) != 0) return;
        List<BlockPos> points = core.minePoints();
        if (points.isEmpty()) return;
        for (int attempt = 0; attempt < 4; attempt++) {
            BlockPos p = points.get(level.random.nextInt(points.size()));
            if (!level.isLoaded(p) || near.distanceToSqr(p.getX(), p.getY(), p.getZ()) < 12 * 12) continue;
            if (level.getMaxLocalRawBrightness(p) > 7) continue;
            EntityType<? extends Mob> type = randomType(level);
            if (spawn(level, type, p) != null) return;
        }
    }

    public static boolean isMiner(Object e) {
        return e instanceof DiamondRookMinerEntity || e instanceof GoldenKnightMinerEntity || e instanceof CopperBishopMinerEntity
                || e instanceof com.thechesspeadoor.entity.miner.PawnMinerEntity;
    }

    private static EntityType<? extends Mob> randomType(ServerLevel level) {
        return switch (level.random.nextInt(5)) {
            case 0 -> ModEntities.DIAMOND_ROOK_MINER;
            case 1 -> ModEntities.GOLDEN_KNIGHT_MINER;
            case 2 -> ModEntities.COPPER_BISHOP_MINER;
            default -> ModEntities.PAWN_MINER; // v4: the pawn miners are the most common
        };
    }

    /** Spawns a mob of {@code type} standing at {@code feet} (if there is room). */
    @Nullable
    public static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos feet) {
        if (!WorldHelper.isStandable(level, type, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5)) return null;
        T mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(mob);
        level.sendParticles(ModParticles.INFECTION_SPORE, mob.getX(), mob.getY() + 0.5, mob.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
        return mob;
    }
}
