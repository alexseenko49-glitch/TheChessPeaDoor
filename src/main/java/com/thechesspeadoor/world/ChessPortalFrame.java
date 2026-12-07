package com.thechesspeadoor.world;

import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * v4 the Chess Realm portal frame (ARCHITECTURE.md section 28): a horizontal 4x4 square ring of oak logs
 * ({@code #minecraft:oak_logs}: oak log/wood and their stripped variants; 12 logs incl. the corners) around a 2x2
 * hole on the same layer. When all 4 hole cells hold water, the water turns into {@code chess_portal} blocks.
 * Detection: {@code LiquidBlockMixin} calls {@link #onWaterPlaced} whenever a water block (source or flowing) is
 * placed - bucket, dispenser or spreading water - so one bucket in the hole is enough.
 * Hole layout: {@code min} is the north-west hole cell; the hole is {@code min .. min+(1,0,1)}, the ring spans
 * {@code min-(1,0,1) .. min+(2,0,2)}.
 */
public final class ChessPortalFrame {
    private ChessPortalFrame() {}

    public static boolean isFrameLog(BlockState s) {
        return s.is(BlockTags.OAK_LOGS);
    }

    public static boolean isWater(BlockState s) {
        return s.is(Blocks.WATER);
    }

    public static boolean isPortal(BlockState s) {
        return s.is(ModBlocks.CHESS_PORTAL);
    }

    /** All 12 ring logs around the hole whose north-west cell is {@code min}. */
    public static boolean ringIntact(BlockGetter level, BlockPos min) {
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean inner = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                if (inner) continue;
                if (!isFrameLog(level.getBlockState(min.offset(dx, 0, dz)))) return false;
            }
        }
        return true;
    }

    public static boolean holeMatches(BlockGetter level, BlockPos min, Predicate<BlockState> cell) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                if (!cell.test(level.getBlockState(min.offset(dx, 0, dz)))) return false;
            }
        }
        return true;
    }

    /** The north-west hole cell of a valid frame containing {@code cellPos} whose hole cells all match, or null. */
    @Nullable
    public static BlockPos findFrame(BlockGetter level, BlockPos cellPos, Predicate<BlockState> cell) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                BlockPos min = cellPos.offset(-dx, 0, -dz);
                if (holeMatches(level, min, cell) && ringIntact(level, min)) return min;
            }
        }
        return null;
    }

    /** Hook: a water block was placed at {@code pos} (server side). */
    public static void onWaterPlaced(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel sl) || !isWater(state)) return;
        // cheap early-out: a hole cell always touches two ring logs horizontally
        int logs = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (isFrameLog(level.getBlockState(pos.relative(d)))) logs++;
        }
        if (logs < 2) return;
        BlockPos min = findFrame(level, pos, ChessPortalFrame::isWater);
        if (min != null) light(sl, min);
    }

    /** Turns the hole into portal blocks (no neighbour shape updates while converting). */
    public static void light(ServerLevel level, BlockPos min) {
        BlockState portal = ModBlocks.CHESS_PORTAL.defaultBlockState();
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                level.setBlock(min.offset(dx, 0, dz), portal, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                level.scheduleTick(min.offset(dx, 0, dz), ModBlocks.CHESS_PORTAL, com.thechesspeadoor.block.ChessPortalBlock.CHECK_INTERVAL);
            }
        }
        double cx = min.getX() + 1.0, cy = min.getY() + 0.8, cz = min.getZ() + 1.0;
        level.playSound(null, cx, cy, cz, ModSounds.PORTAL_OPEN, SoundSource.BLOCKS, 1.2F, 1.0F);
        level.sendParticles(ModParticles.VOID_MOTE, cx, cy, cz, 40, 0.8, 0.3, 0.8, 0.05);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, cx, cy, cz, 60, 0.8, 0.2, 0.8, 0.1);
    }

    /** North-west hole cell of the portal containing {@code portalPos} (walks over adjacent portal blocks). */
    public static BlockPos holeMin(BlockGetter level, BlockPos portalPos) {
        BlockPos p = portalPos;
        if (isPortal(level.getBlockState(p.west()))) p = p.west();
        if (isPortal(level.getBlockState(p.north()))) p = p.north();
        return p;
    }

    /** Is the portal at {@code portalPos} still framed? (hole cells may be portal or water during conversion) */
    public static boolean isIntact(BlockGetter level, BlockPos portalPos) {
        return findFrame(level, portalPos, s -> isPortal(s) || isWater(s)) != null;
    }

    /** Builds a complete portal on a chess-tile platform; {@code min} = north-west hole cell, platform at y-1. */
    public static void build(ServerLevel level, BlockPos min) {
        BlockState tiles = ModBlocks.CHESS_TILES.defaultBlockState();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        for (int dx = -3; dx <= 4; dx++) {
            for (int dz = -3; dz <= 4; dz++) {
                level.setBlock(min.offset(dx, -1, dz), tiles, Block.UPDATE_ALL);
                for (int dy = 0; dy <= 3; dy++) {
                    BlockPos p = min.offset(dx, dy, dz);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean inner = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                if (!inner) level.setBlock(min.offset(dx, 0, dz), log, Block.UPDATE_ALL);
            }
        }
        light(level, min);
    }
}
