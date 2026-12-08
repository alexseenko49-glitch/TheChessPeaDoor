package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v8 (ARCHITECTURE.md §53): during raids / captures a piece holding a pickaxe (either hand) breaks the blocks that
 * block its way to an enemy, a chest or the destination once its path has been stuck for 2 s. Only blocks a player
 * could mine with that pickaxe tier; never bedrock / obsidian / block entities (chests, spawners…) / beds, never doors
 * inside captured territories; respects {@code mobGriefing}. Drops go into the piece's bag.
 */
public final class PathBreaker {
    private static final int STUCK_TICKS = 40;

    private final WhitePieceEntity piece;
    private Vec3 lastPos = Vec3.ZERO;
    private int stuck;
    @Nullable
    private BlockPos breakPos;
    private int breakTicks;
    private int breakNeeded;
    private int lastStage = -1;
    private int lastTick = -100;

    PathBreaker(WhitePieceEntity piece) { this.piece = piece; }

    /** True while a block is being broken (the caller should not re-path meanwhile). */
    public boolean busy() { return breakPos != null; }

    /** Call every tick while the piece walks towards {@code goal}. */
    public void tick(ServerLevel level, Vec3 goal) {
        // called from several places in one tick: only the first counts
        if (piece.tickCount == lastTick) return;
        lastTick = piece.tickCount;
        EquipmentSlot slot = piece.pickaxeSlot();
        if (slot == null || !level.getGameRules().get(GameRules.MOB_GRIEFING)) { clear(); return; }
        ItemStack tool = piece.getItemBySlot(slot);
        if (breakPos != null) {
            continueBreak(level, tool, slot);
            return;
        }
        if (piece.position().distanceToSqr(goal) < 6.25) { stuck = 0; return; }
        if (piece.position().distanceToSqr(lastPos) > 0.09) {
            lastPos = piece.position();
            stuck = 0;
            return;
        }
        if (++stuck < STUCK_TICKS) return;
        stuck = 0;
        BlockPos target = findBlocking(level, goal, tool);
        if (target != null) startBreak(level, target, tool);
    }

    @Nullable
    private BlockPos findBlocking(ServerLevel level, Vec3 goal, ItemStack tool) {
        Vec3 d = goal.subtract(piece.position());
        Direction dir = Direction.getApproximateNearest(d.x, 0, d.z);
        BlockPos feet = piece.blockPosition();
        BlockPos front = feet.relative(dir);
        BlockPos[] candidates;
        if (d.y > 1.5) candidates = new BlockPos[]{feet.above(2), front.above(), front.above(2), front};
        else if (d.y < -1.5) candidates = new BlockPos[]{front, front.above(), front.below()};
        else candidates = new BlockPos[]{front, front.above()};
        for (BlockPos c : candidates) {
            BlockState s = level.getBlockState(c);
            if (s.getCollisionShape(level, c).isEmpty()) continue;
            if (mayBreak(level, c, s, tool)) return c;
        }
        return null;
    }

    /** The §53 rules (tier, protected blocks, captured territories). */
    public static boolean mayBreak(ServerLevel level, BlockPos p, BlockState s, ItemStack tool) {
        if (s.isAir() || !s.getFluidState().isEmpty()) return false;
        if (s.hasBlockEntity() || s.getBlock() instanceof BedBlock) return false;
        if (s.is(Blocks.OBSIDIAN) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.BEDROCK) || s.is(Blocks.RESPAWN_ANCHOR)) return false;
        if (s.getDestroySpeed(level, p) < 0 || s.is(BlockTags.WITHER_IMMUNE)) return false;
        if (s.getBlock() instanceof DoorBlock && Territories.get(level.getServer()).find(level, p) != null) return false;
        return !s.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(s);
    }

    private void startBreak(ServerLevel level, BlockPos p, ItemStack tool) {
        BlockState s = level.getBlockState(p);
        breakPos = p.immutable();
        float speed = Math.max(1.0F, tool.getDestroySpeed(s));
        breakNeeded = Math.max(4, (int) Math.ceil(s.getDestroySpeed(level, p) * 30.0F / speed));
        breakTicks = 0;
        lastStage = -1;
        piece.getNavigation().stop();
    }

    private void continueBreak(ServerLevel level, ItemStack tool, EquipmentSlot slot) {
        BlockPos p = breakPos;
        BlockState s = level.getBlockState(p);
        if (s.isAir() || !mayBreak(level, p, s, tool) || piece.distanceToSqr(Vec3.atCenterOf(p)) > 16.0) { clear(); return; }
        piece.setAction(PieceAction.MINE);
        piece.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        if (breakTicks % 5 == 0) piece.swing(slot == EquipmentSlot.OFFHAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        breakTicks++;
        int stage = Math.min(9, breakTicks * 10 / breakNeeded);
        if (stage != lastStage) { level.destroyBlockProgress(piece.getId(), p, stage); lastStage = stage; }
        if (breakTicks < breakNeeded) return;
        BlockEntity be = level.getBlockEntity(p);
        List<ItemStack> drops = Block.getDrops(s, level, p, be, piece, tool);
        level.levelEvent(2001, p, Block.getId(s));
        level.removeBlock(p, false);
        clear();
        for (ItemStack d : drops) {
            ItemStack rest = piece.bag().addItem(d);
            if (!rest.isEmpty()) piece.spawnAtLocation(level, rest);
        }
        tool.hurtAndBreak(1, piece, slot);
        lastPos = piece.position();
    }

    public void clear() {
        if (breakPos != null && piece.level() instanceof ServerLevel sl) sl.destroyBlockProgress(piece.getId(), breakPos, -1);
        breakPos = null;
        breakTicks = 0;
        lastStage = -1;
    }
}
