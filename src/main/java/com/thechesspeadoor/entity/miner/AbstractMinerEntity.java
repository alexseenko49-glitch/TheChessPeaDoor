package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * v3 shared miner logic (ARCHITECTURE.md section 21): timed, hardness-based block breaking with crack animation and
 * {@code miner.dig} sounds (action {@link PieceAction#MINE}), and "dig toward the target when the path is blocked".
 * All breaking goes through {@link MinerBlockBreaking}.
 */
public abstract class AbstractMinerEntity extends AbstractChessPieceEntity {
    @Nullable
    private BlockPos miningPos;
    private int miningTicks;
    private int miningTotal;
    /** Queue of blocks to break (e.g. a 2-3 block high column in front). */
    private final List<BlockPos> digQueue = new ArrayList<>();
    private Vec3 lastProgressPos = Vec3.ZERO;
    private int stuckTicks;
    /** v4: spawned by the natural spawner (caves, the Chess Realm) - such miners despawn like normal monsters. */
    private boolean naturalSpawn;

    protected AbstractMinerEntity(EntityType<? extends AbstractMinerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    /** Maximum hardness this miner breaks (obsidian is forbidden anyway). */
    protected abstract float hardnessCap();

    /** Break speed multiplier (1 = base). */
    protected float digSpeed() {
        return 1.0F;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(8, new RandomStrollGoal(this, 0.7));
    }

    /** Sound of one pickaxe hit (v4: the pawn miner has its own). */
    protected net.minecraft.sounds.SoundEvent digSound() {
        return ModSounds.MINER_DIG;
    }

    /** Ticks without progress (path unreachable / stuck) before the miner starts digging. */
    protected int digPatienceUnreachable() {
        return 20;
    }

    protected int digPatienceStuck() {
        return 40;
    }

    public boolean isMining() {
        return miningPos != null || !digQueue.isEmpty();
    }

    /** Advances the current dig. Returns true while the miner is busy digging. */
    protected boolean tickMining(ServerLevel level) {
        if (miningPos == null) {
            while (!digQueue.isEmpty()) {
                BlockPos next = digQueue.remove(0);
                if (MinerBlockBreaking.isObstacle(level, next) && MinerBlockBreaking.canBreak(level, next, hardnessCap())) {
                    miningPos = next;
                    miningTicks = 0;
                    miningTotal = MinerBlockBreaking.breakTicks(level, next, digSpeed());
                    break;
                }
            }
            if (miningPos == null) return false;
        }
        BlockPos p = miningPos;
        if (!MinerBlockBreaking.isObstacle(level, p) || !MinerBlockBreaking.canBreak(level, p, hardnessCap())
                || distanceToSqr(Vec3.atCenterOf(p)) > 16.0) {
            level.destroyBlockProgress(getId(), p, -1);
            miningPos = null;
            return !digQueue.isEmpty();
        }
        holdStill();
        setAction(PieceAction.MINE);
        faceTowards(Vec3.atCenterOf(p));
        getLookControl().setLookAt(Vec3.atCenterOf(p));
        miningTicks++;
        if (miningTicks % 7 == 1) {
            swing(InteractionHand.MAIN_HAND);
            level.playSound(null, p, digSound(), SoundSource.HOSTILE, 0.9F, 0.85F + random.nextFloat() * 0.3F);
        }
        int stage = Mth.clamp(miningTicks * 10 / Math.max(1, miningTotal), 0, 9);
        level.destroyBlockProgress(getId(), p, stage);
        if (miningTicks >= miningTotal) {
            level.destroyBlockProgress(getId(), p, -1);
            level.destroyBlock(p, true, this);
            miningPos = null;
            onBlockMined(level, p);
        }
        return true;
    }

    protected void onBlockMined(ServerLevel level, BlockPos pos) {
    }

    protected void cancelMining(ServerLevel level) {
        if (miningPos != null) level.destroyBlockProgress(getId(), miningPos, -1);
        miningPos = null;
        digQueue.clear();
    }

    protected void queueDig(BlockPos p) {
        if (!digQueue.contains(p)) digQueue.add(p.immutable());
    }

    /**
     * Queues the blocks that stand between the miner and {@code target}: the column in front (body height), plus a
     * step up / down when the target is above / below.
     * @return true if something was queued
     */
    protected boolean digToward(ServerLevel level, Vec3 target) {
        Vec3 d = target.subtract(position());
        Direction dir = Math.abs(d.x) >= Math.abs(d.z) ? (d.x > 0 ? Direction.EAST : Direction.WEST) : (d.z > 0 ? Direction.SOUTH : Direction.NORTH);
        net.minecraft.world.phys.AABB box = getBoundingBox().deflate(0.01);
        net.minecraft.world.phys.AABB moved = box.move(dir.getStepX() * 0.8, 0.0, dir.getStepZ() * 0.8);
        if (d.y > 1.5) {
            // tunnel up: the block above the head and a step in front
            moved = moved.expandTowards(0.0, 1.0, 0.0);
            BlockPos head = BlockPos.containing(getX(), box.maxY + 0.5, getZ());
            queueDig(head);
        } else if (d.y < -1.5 && Math.sqrt(d.x * d.x + d.z * d.z) < 6.0) {
            // tunnel down: the floor in front
            moved = moved.expandTowards(0.0, -1.0, 0.0);
        }
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(moved.minX), Mth.floor(moved.minY), Mth.floor(moved.minZ),
                Mth.floor(moved.maxX), Mth.floor(moved.maxY), Mth.floor(moved.maxZ))) {
            net.minecraft.world.phys.AABB block = new net.minecraft.world.phys.AABB(p);
            if (block.intersects(box) && !(d.y < -1.5 && p.getY() < box.minY)) continue;
            if (MinerBlockBreaking.isObstacle(level, p)) found.add(p.immutable());
        }
        // top first so the miner does not bury itself
        found.sort((x, y) -> Integer.compare(y.getY(), x.getY()));
        for (BlockPos p : found) queueDig(p);
        if (found.isEmpty() && !isMining()) {
            // the path ended short of the wall (nothing to dig yet): walk straight at the target until we bump into it
            getNavigation().stop();
            getMoveControl().setWantedPosition(target.x, getY(), target.z, 1.0);
        }
        return isMining();
    }

    /**
     * Walks toward {@code target}; if the path cannot reach it or the miner makes no progress for a while, digs.
     * @return true while digging
     */
    protected boolean chaseOrDig(ServerLevel level, LivingEntity target, double speed) {
        if (tickMining(level)) return true;
        if (tickCount % 10 == 0) {
            Path path = getNavigation().createPath(target, 0);
            boolean reachable = path != null && path.canReach();
            if (reachable) {
                getNavigation().moveTo(path, speed);
            } else if (path != null) {
                getNavigation().moveTo(path, speed);
            }
            double moved = position().distanceTo(lastProgressPos);
            lastProgressPos = position();
            if (moved < 0.25 && distanceTo(target) > 2.0) stuckTicks += 10;
            else stuckTicks = 0;
            if (!reachable && stuckTicks >= digPatienceUnreachable() || stuckTicks >= digPatienceStuck()) {
                stuckTicks = 0;
                if (digToward(level, target.position())) return true;
            }
        }
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (miningPos != null && level() instanceof ServerLevel sl) sl.destroyBlockProgress(getId(), miningPos, -1);
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return naturalSpawn && super.removeWhenFarAway(distSqr);
    }

    public boolean isNaturalSpawn() {
        return naturalSpawn;
    }

    @Override
    @Nullable
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.EntitySpawnReason reason,
            @Nullable net.minecraft.world.entity.SpawnGroupData data) {
        if (reason == net.minecraft.world.entity.EntitySpawnReason.NATURAL || reason == net.minecraft.world.entity.EntitySpawnReason.CHUNK_GENERATION) {
            naturalSpawn = true;
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("NaturalSpawn", naturalSpawn);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        naturalSpawn = input.getBooleanOr("NaturalSpawn", false);
    }
}
