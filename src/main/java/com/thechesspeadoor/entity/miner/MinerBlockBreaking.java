package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * v3 shared, safe block breaking for the miners (ARCHITECTURE.md section 21). A block may be broken only if
 * <ul>
 *   <li>the {@code mobGriefing} game rule is on;</li>
 *   <li>it is not air/fluid, has no block entity (chests, spawners, signs... are never touched) and its hardness is
 *       between 0 and the miner's cap;</li>
 *   <li>it is not obsidian, crying obsidian, bedrock, reinforced deepslate, an end portal (frame), a barrier, a
 *       command/structure/jigsaw block, respawn anchor, nor any block of the mod's lab, the chess crystal or glue's
 *       protected structures (lab blocks, crystal, crystal core, statue);</li>
 *   <li>it is not inside a generated {@code thechesspeadoor:chess_lab}.</li>
 * </ul>
 */
public final class MinerBlockBreaking {
    public static final ResourceKey<Structure> CHESS_LAB = ResourceKey.create(Registries.STRUCTURE, TheChessPeaDoor.id("chess_lab"));

    private MinerBlockBreaking() {}

    public static boolean griefingAllowed(ServerLevel level) {
        return level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    public static boolean isForbidden(BlockState s) {
        return s.is(Blocks.OBSIDIAN) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.BEDROCK) || s.is(Blocks.REINFORCED_DEEPSLATE)
                || s.is(Blocks.END_PORTAL_FRAME) || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY) || s.is(Blocks.NETHER_PORTAL)
                || s.is(Blocks.BARRIER) || s.is(Blocks.LIGHT) || s.is(Blocks.COMMAND_BLOCK) || s.is(Blocks.CHAIN_COMMAND_BLOCK)
                || s.is(Blocks.REPEATING_COMMAND_BLOCK) || s.is(Blocks.STRUCTURE_BLOCK) || s.is(Blocks.JIGSAW)
                || s.is(Blocks.RESPAWN_ANCHOR) || s.is(Blocks.SPAWNER) || s.is(Blocks.TRIAL_SPAWNER) || s.is(Blocks.VAULT)
                || s.is(BlockTags.WITHER_IMMUNE) || s.is(BlockTags.DRAGON_IMMUNE)
                || s.is(ModBlocks.CHESS_CRYSTAL) || s.is(ModBlocks.CHESS_CRYSTAL_CORE) || s.is(ModBlocks.CHESS_STATUE)
                || s.is(ModBlocks.LAB_WALL) || s.is(ModBlocks.LAB_FLOOR) || s.is(ModBlocks.LAB_GLASS) || s.is(ModBlocks.CRACKED_LAB_GLASS)
                || s.is(ModBlocks.LAB_KEYPAD) || s.is(ModBlocks.LAB_CONSOLE) || s.is(ModBlocks.LAB_LAMP)
                || s.is(ModBlocks.GENERATOR_CASING) || s.is(ModBlocks.GENERATOR_CORE) || s.is(ModBlocks.GENERATOR_HATCH)
                || s.is(ModBlocks.GENERATOR_SWITCH);
    }

    /** Can a miner with hardness cap {@code maxHardness} break the block at {@code pos}? */
    public static boolean canBreak(ServerLevel level, BlockPos pos, float maxHardness) {
        if (!griefingAllowed(level) || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || isForbidden(s)) return false;
        float h = s.getDestroySpeed(level, pos);
        if (h < 0.0F || h > maxHardness) return false;
        return !insideLab(level, pos);
    }

    /** Is there something solid in the way at {@code pos} (worth breaking)? */
    public static boolean isObstacle(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(level, pos).isEmpty();
    }

    public static boolean insideLab(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, h -> h.is(CHESS_LAB)).isValid();
    }

    /** Ticks a miner needs for the block (hardness-based, like a decent pickaxe). */
    public static int breakTicks(ServerLevel level, BlockPos pos, float speedFactor) {
        float h = Math.max(0.0F, level.getBlockState(pos).getDestroySpeed(level, pos));
        return Math.max(6, Math.round((8.0F + h * 14.0F) / Math.max(0.2F, speedFactor)));
    }
}
