package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v3 Copper Bishop Miner (ARCHITECTURE.md section 21): a copper bishop with a headlamp helmet.
 * <ul>
 *   <li>Senses the nearest survival player within {@link #SENSE_RANGE} blocks <em>through walls</em> (no line of
 *       sight needed) and plays {@code bishop_miner.alert} when it locks on.</li>
 *   <li>Follows existing tunnels (pathfinding) or digs its own toward the player (hardness cap 3.5, never obsidian).</li>
 *   <li>With a straight line to the player (line of sight, same level) it charges ({@link PieceAction#WINDUP} then
 *       {@link PieceAction#DASH} at 0.55 b/t).</li>
 *   <li>Charging in a 1x2 tunnel into two blocks placed in its path (feet + head blocked, both sides walled) it
 *       crashes ({@code bishop_miner.crash}): {@link PieceAction#CRASHED} for ~5 s, 10 % chance to die from the impact.</li>
 * </ul>
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks().
 */
public class CopperBishopMinerEntity extends AbstractMinerEntity {
    public static final double SENSE_RANGE = 70.0;
    public static final double CHARGE_SPEED = 0.55;
    public static final int CRASH_TICKS = 100;
    public static final float CRASH_DEATH_CHANCE = 0.1F;

    private int windup;
    private int crashed;
    private int chargeCooldown = 40;
    @Nullable
    private java.util.UUID sensed;
    /** v5 (ARCHITECTURE.md section 38): true while it hunts a living target; cleared (with all charge state) when it is lost. */
    private boolean hunting;

    public CopperBishopMinerEntity(EntityType<? extends CopperBishopMinerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected float hardnessCap() {
        return 3.5F;
    }

    @Override
    protected float digSpeed() {
        return 1.15F;
    }

    public boolean isCrashed() {
        return crashed > 0;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (crashed > 0) {
            holdStill();
            setAction(PieceAction.CRASHED);
            if (--crashed == 0) setAction(PieceAction.IDLE);
            return;
        }
        if (tickCount % 20 == 0) target = sense(level, target);
        if (target == null || !target.isAlive()) {
            // v5 fix: the target died (e.g. we just killed the player) or left - drop every bit of hunt/charge state so
            // nothing keeps pointing at a removed entity (stale WINDUP/DASH action, dash direction, look target, lock-on)
            if (hunting || dashDir != null || windup > 0) resetHunt(level);
            target = null;
        } else {
            hunting = true;
        }
        if (chargeCooldown > 0) chargeCooldown--;
        if (dashDir != null) {
            tickCharge(level);
            return;
        }
        if (windup > 0) {
            holdStill();
            if (target != null) faceTowards(target.position());
            if (--windup == 0 && target != null) {
                Vec3 d = target.position().subtract(position());
                startDash(d, CHARGE_SPEED, 40.0);
                level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_DASH, SoundSource.HOSTILE, 1.0F, 1.2F);
            }
            return;
        }
        if (target == null) {
            if (!tickMining(level)) setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
            return;
        }
        if (meleeIfClose(level, target, 1.3, 20)) return;
        double dist = distanceTo(target);
        if (!isMining() && chargeCooldown <= 0 && dist > 3.0 && dist < 32.0 && Math.abs(target.getY() - getY()) < 1.5
                && hasLineOfSight(target)) {
            windup = 10;
            chargeCooldown = 60;
            setAction(PieceAction.WINDUP);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_WINDUP, SoundSource.HOSTILE, 1.0F, 1.2F);
            return;
        }
        chaseOrDig(level, target, 1.1);
    }

    /** Forgets the target and every charge-related state (back to IDLE, facing where it stands). */
    private void resetHunt(ServerLevel level) {
        hunting = false;
        windup = 0;
        if (dashDir != null) stopDash();
        dashDir = null;
        dashTraveled = 0;
        dashTicks = 0;
        sensed = null;
        chargeCooldown = Math.max(chargeCooldown, 40);
        setTarget(null);
        getNavigation().stop();
        getLookControl().setLookAt(getX() + Math.cos(Math.toRadians(getYRot() + 90.0F)), getEyeY(),
                getZ() + Math.sin(Math.toRadians(getYRot() + 90.0F)));
        setXRot(0.0F);
        setYHeadRot(getYRot());
        setAction(PieceAction.IDLE);
    }

    /** Locks on to the nearest survival player within {@link #SENSE_RANGE} (through walls). */
    @Nullable
    private LivingEntity sense(ServerLevel level, @Nullable LivingEntity current) {
        ServerPlayer best = null;
        double bestD = SENSE_RANGE * SENSE_RANGE;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
            double d = p.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best == null) return current;
        if (!best.getUUID().equals(sensed)) {
            sensed = best.getUUID();
            level.playSound(null, getX(), getY(), getZ(), ModSounds.BISHOP_MINER_ALERT, SoundSource.HOSTILE, 1.4F, 1.0F);
            level.sendParticles(ModParticles.VOID_MOTE, getX(), getY() + getBbHeight() + 0.3, getZ(), 6, 0.2, 0.1, 0.2, 0.01);
        }
        setTarget(best);
        return best;
    }

    private void tickCharge(ServerLevel level) {
        if (dashDir == null) return;
        Direction dir = Direction.getApproximateNearest(dashDir.x, 0.0, dashDir.z);
        // look one step ahead: a 1x2 tunnel blocked by two blocks -> crash
        if (horizontalCollision && dashTicks > 1) {
            stopDash();
            BlockPos feet = blockPosition();
            BlockPos front = feet.relative(dir);
            boolean blocked = MinerBlockBreaking.isObstacle(level, front) && MinerBlockBreaking.isObstacle(level, front.above());
            Direction l = dir.getClockWise(), r = dir.getCounterClockWise();
            boolean narrow = MinerBlockBreaking.isObstacle(level, feet.relative(l)) && MinerBlockBreaking.isObstacle(level, feet.relative(r))
                    && MinerBlockBreaking.isObstacle(level, feet.above(2));
            if (blocked && narrow) {
                crash(level, dir);
            } else {
                setAction(PieceAction.IDLE);
                LivingEntity t = getTarget();
                if (t != null) digToward(level, t.position());
            }
            return;
        }
        DashResult r = tickDash(level, 7.0F, 1.0, 0.3);
        if (r != DashResult.CONTINUE) {
            stopDash();
            setAction(PieceAction.IDLE);
        }
    }

    private void crash(ServerLevel level, Direction dir) {
        crashed = CRASH_TICKS;
        cancelMining(level);
        setAction(PieceAction.CRASHED);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.BISHOP_MINER_CRASH, SoundSource.HOSTILE, 1.5F, 1.0F);
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 1.0, getZ(), 25, 0.4, 0.5, 0.4, 0.15);
        Vec3 back = new Vec3(-dir.getStepX() * 0.3, 0.0, -dir.getStepZ() * 0.3);
        setDeltaMovement(back.x, 0.2, back.z);
        if (random.nextFloat() < CRASH_DEATH_CHANCE) {
            hurtServer(level, damageSources().flyIntoWall(), getMaxHealth() * 4.0F);
        } else {
            hurtServer(level, damageSources().flyIntoWall(), 4.0F);
        }
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.BISHOP;
    }
}
