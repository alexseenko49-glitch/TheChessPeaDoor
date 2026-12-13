package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v9 §60 level-2 behaviours of a white piece that are not part of a job: the iron golem tactic (gather 3 blocks, hit,
 * retreat, pillar 3 up, strike from the top), covering lava next to it, dodging / digging out of falling gravel and
 * sand, and bridging 1-block gaps while walking.
 */
public final class PieceSmarts {
    enum Golem { NONE, GATHER, HIT, RETREAT, PILLAR, FIGHT }

    private final WhitePieceEntity piece;
    private Golem golem = Golem.NONE;
    @Nullable
    private IronGolem golemTarget;
    private int golemTicks;
    private int pillar;
    @Nullable
    private BlockPos gatherPos;

    PieceSmarts(WhitePieceEntity piece) { this.piece = piece; }

    /** While pillaring / fighting from the pillar the piece must not be moved by its goals. */
    public boolean holdsPosition() { return golem == Golem.PILLAR || golem == Golem.FIGHT; }

    /** The golem tactic is running (the melee goal stays off). */
    public boolean golemActive() { return golem != Golem.NONE; }

    void tick(ServerLevel level) {
        if (piece.getIntellect() < 2 || !piece.isTame()) return;
        tickGolem(level);
        if (piece.tickCount % 10 == 0) coverLava(level);
        if (piece.tickCount % 5 == 0) fallingBlocks(level);
        if (piece.tickCount % 20 == 7 && !holdsPosition()) bridge(level);
    }

    // ------------------------------------------------------------------ blocks from the bag

    static boolean isBuildBlock(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem bi)) return false;
        Block b = bi.getBlock();
        BlockState st = b.defaultBlockState();
        return !st.hasBlockEntity() && !(b instanceof FallingBlock) && st.isSolid() && st.getFluidState().isEmpty()
                && (st.is(BlockTags.DIRT) || st.is(BlockTags.BASE_STONE_OVERWORLD) || b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE
                || st.is(BlockTags.PLANKS) || b == Blocks.NETHERRACK || st.is(BlockTags.LOGS) || b == Blocks.STONE_BRICKS);
    }

    int buildBlocks() {
        int n = 0;
        for (int i = 0; i < piece.bag().getContainerSize(); i++) if (isBuildBlock(piece.bag().getItem(i))) n += piece.bag().getItem(i).getCount();
        return n;
    }

    /** Takes one building block from the bag; null if there is none. */
    @Nullable
    BlockState takeBlock() {
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().getItem(i);
            if (isBuildBlock(s)) {
                BlockState st = ((BlockItem) s.getItem()).getBlock().defaultBlockState();
                s.shrink(1);
                return st;
            }
        }
        return null;
    }

    private void place(ServerLevel level, BlockPos p, BlockState st) {
        level.setBlockAndUpdate(p, st);
        level.playSound(null, p, st.getSoundType().getPlaceSound(), SoundSource.NEUTRAL, 0.8F, 1.0F);
        piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    // ------------------------------------------------------------------ lava, gravel, gaps

    private void coverLava(ServerLevel level) {
        BlockPos feet = piece.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1))) {
            if (!level.getFluidState(p).is(FluidTags.LAVA)) continue;
            if (p.getX() == feet.getX() && p.getZ() == feet.getZ() && p.getY() >= feet.getY()) continue; // standing in it: just leave
            BlockState st = takeBlock();
            if (st == null) st = Blocks.COBBLESTONE.defaultBlockState();
            place(level, p.immutable(), st);
            level.playSound(null, p, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
            return;
        }
    }

    private void fallingBlocks(ServerLevel level) {
        // buried: dig out the block at the head
        if (piece.isInWall()) {
            BlockPos head = BlockPos.containing(piece.getEyePosition());
            BlockState s = level.getBlockState(head);
            if (s.getDestroySpeed(level, head) >= 0 && !s.hasBlockEntity()) {
                for (ItemStack d : Block.getDrops(s, level, head, null, piece, piece.getMainHandItem())) piece.bag().addItem(d);
                level.destroyBlock(head, false, piece);
                piece.holdAction(PieceAction.MINE, 10);
            }
            return;
        }
        // something falling onto it: step aside
        if (!level.getEntitiesOfClass(FallingBlockEntity.class, piece.getBoundingBox().expandTowards(0, 5, 0).inflate(0.3)).isEmpty()) {
            for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(piece.getRandom())) {
                BlockPos to = piece.blockPosition().relative(d);
                if (level.getBlockState(to).getCollisionShape(level, to).isEmpty()
                        && level.getBlockState(to.above()).getCollisionShape(level, to.above()).isEmpty()) {
                    piece.setDeltaMovement(d.getStepX() * 0.35, piece.onGround() ? 0.2 : piece.getDeltaMovement().y, d.getStepZ() * 0.35);
                    piece.hurtMarked = true;
                    return;
                }
            }
        }
    }

    /** A 1-block gap in front while walking: put a block into it (slowly, once a second). */
    private void bridge(ServerLevel level) {
        if (!piece.onGround() || piece.getNavigation().isDone()) return;
        Vec3 v = piece.getDeltaMovement();
        if (v.horizontalDistanceSqr() < 0.001) return;
        Direction d = Direction.getApproximateNearest(v.x, 0, v.z);
        BlockPos below = piece.blockPosition().below();
        BlockPos gap = below.relative(d);
        BlockPos after = gap.relative(d);
        if (!level.getBlockState(gap).canBeReplaced() || !level.getFluidState(gap).isEmpty()) return;
        if (!level.getBlockState(gap.below()).canBeReplaced()) return; // only a step down, not a hole
        if (level.getBlockState(after).getCollisionShape(level, after).isEmpty()) return; // not a 1-block gap
        BlockState st = takeBlock();
        if (st == null) return;
        place(level, gap, st);
        piece.holdAction(PieceAction.BUILD, 8);
    }

    // ------------------------------------------------------------------ golem tactic

    private void setGolem(Golem g) {
        golem = g;
        golemTicks = 0;
    }

    private void tickGolem(ServerLevel level) {
        LivingEntity t = piece.getTarget();
        if (golem == Golem.NONE) {
            if (t instanceof IronGolem g && g.isAlive()) {
                golemTarget = g;
                pillar = 0;
                setGolem(buildBlocks() >= 3 ? Golem.HIT : Golem.GATHER);
            }
            return;
        }
        IronGolem g = golemTarget;
        golemTicks++;
        if (g == null || !g.isAlive() || g.distanceToSqr(piece) > 32 * 32) {
            setGolem(Golem.NONE);
            golemTarget = null;
            return;
        }
        switch (golem) {
            case GATHER -> {
                if (buildBlocks() >= 3 || golemTicks > 200) { setGolem(Golem.HIT); return; }
                if (gatherPos == null || !level.getBlockState(gatherPos).is(BlockTags.DIRT)) gatherPos = findDirt(level);
                if (gatherPos == null) { setGolem(Golem.HIT); return; }
                if (piece.distanceToSqr(Vec3.atCenterOf(gatherPos)) < 9) {
                    BlockState s = level.getBlockState(gatherPos);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), gatherPos.getX() + 0.5, gatherPos.getY() + 0.8,
                            gatherPos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.05);
                    level.destroyBlock(gatherPos, false, piece);
                    piece.bag().addItem(new ItemStack(Blocks.DIRT));
                    piece.holdAction(PieceAction.MINE, 6);
                    gatherPos = null;
                } else if (golemTicks % 10 == 1) {
                    piece.getNavigation().moveTo(gatherPos.getX() + 0.5, gatherPos.getY() + 1, gatherPos.getZ() + 0.5, 1.2);
                }
            }
            case HIT -> {
                if (piece.distanceToSqr(g) < 6.0) {
                    piece.doHurtTarget(level, g);
                    piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    setGolem(Golem.RETREAT);
                } else if (golemTicks % 10 == 1) {
                    piece.getNavigation().moveTo(g, 1.3);
                }
                if (golemTicks > 200) setGolem(Golem.RETREAT);
            }
            case RETREAT -> {
                Vec3 away = piece.position().subtract(g.position()).multiply(1, 0, 1).normalize().scale(7);
                if (golemTicks % 10 == 1) piece.getNavigation().moveTo(piece.getX() + away.x, piece.getY(), piece.getZ() + away.z, 1.4);
                if (golemTicks > 40 || piece.distanceToSqr(g) > 36) setGolem(Golem.PILLAR);
            }
            case PILLAR -> {
                piece.getNavigation().stop();
                if (pillar >= 3) { setGolem(Golem.FIGHT); return; }
                if (golemTicks % 8 != 0 || !piece.onGround()) return;
                BlockPos feet = piece.blockPosition();
                if (!level.getBlockState(feet.above(2)).getCollisionShape(level, feet.above(2)).isEmpty()) { setGolem(Golem.FIGHT); return; }
                BlockState st = takeBlock();
                if (st == null) { setGolem(pillar > 0 ? Golem.FIGHT : Golem.NONE); return; }
                piece.snapTo(feet.getX() + 0.5, feet.getY() + 1.0, feet.getZ() + 0.5, piece.getYRot(), piece.getXRot());
                place(level, feet, st);
                piece.holdAction(PieceAction.BUILD, 6);
                pillar++;
            }
            case FIGHT -> {
                piece.getNavigation().stop();
                piece.getLookControl().setLookAt(g);
                if (golemTicks % 20 == 0 && piece.distanceToSqr(g) < 4.8 * 4.8) {
                    piece.doHurtTarget(level, g);
                    piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                if (golemTicks > 900 || pillar > 0 && piece.onGround() && piece.getY() < g.getY() + 1.5) {
                    // knocked off the pillar or took too long: back to normal fighting
                    setGolem(Golem.NONE);
                    golemTarget = null;
                }
            }
            default -> {}
        }
    }

    @Nullable
    private BlockPos findDirt(ServerLevel level) {
        BlockPos at = piece.blockPosition();
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, -2, -6), at.offset(6, 1, 6))) {
            if (!level.getBlockState(p).is(BlockTags.DIRT) || !level.getBlockState(p.above()).canBeReplaced()) continue;
            double d = p.distSqr(at);
            if (d < bd) { bd = d; best = p.immutable(); }
        }
        return best;
    }

    /** For tests: is the golem tactic in its pillar / fight stage? */
    public String golemState() { return golem.name(); }
}
