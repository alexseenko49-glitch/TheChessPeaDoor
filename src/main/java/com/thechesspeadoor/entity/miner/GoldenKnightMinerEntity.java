package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v3 Golden Knight Miner (ARCHITECTURE.md section 21): an all-gold knight with a helmet and a golden pickaxe.
 * Every ~5 s it makes a long ballistic {@link PieceAction#LEAP} toward the player, <em>leading the target</em>: it aims
 * where the player will be when it lands (player velocity, smoothed over the last ticks, times the flight time). On
 * landing: a trampoline "boing" ({@code knight_miner.bonk}), a stomp if it lands next to the player, and it breaks a
 * 3-wide x 1-high strip of blocks in front of it (hardness cap 3 = stone/deepslate, never obsidian).
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks().
 */
public class GoldenKnightMinerEntity extends AbstractMinerEntity {
    public static final int LEAP_INTERVAL = 100;
    public static final double MAX_LEAP = 22.0;
    private static final double GRAVITY = 0.08;

    private int leapCooldown = 40;
    private boolean leaping;
    private int leapTicks;
    private Vec3 smoothedTargetVelocity = Vec3.ZERO;
    private Vec3 lastTargetPos = null;

    public GoldenKnightMinerEntity(EntityType<? extends GoldenKnightMinerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected float hardnessCap() {
        return 3.0F;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null) trackTarget(target);
        if (leaping) {
            tickLeap(level, target);
            return;
        }
        if (leapCooldown > 0) leapCooldown--;
        if (tickMining(level)) return;
        if (target == null) {
            setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
            return;
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        double dist = distanceTo(target);
        if (meleeIfClose(level, target, 1.4, 20)) return;
        if (leapCooldown <= 0 && onGround() && dist > 3.0 && dist < MAX_LEAP + 6.0) {
            startLeap(level, target);
            return;
        }
        if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.85);
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
    }

    private void trackTarget(LivingEntity target) {
        Vec3 pos = target.position();
        if (lastTargetPos != null) {
            Vec3 v = pos.subtract(lastTargetPos);
            if (v.lengthSqr() < 4.0) smoothedTargetVelocity = smoothedTargetVelocity.scale(0.75).add(v.scale(0.25));
        }
        lastTargetPos = pos;
    }

    /** Where to land: the target position extrapolated by its (smoothed) velocity over the flight time. */
    Vec3 predictLanding(LivingEntity target, int flightTicks) {
        Vec3 lead = new Vec3(smoothedTargetVelocity.x, 0.0, smoothedTargetVelocity.z).scale(flightTicks);
        if (lead.length() > 10.0) lead = lead.normalize().scale(10.0);
        return target.position().add(lead);
    }

    private void startLeap(ServerLevel level, LivingEntity target) {
        double d0 = horizontalDistanceTo(target);
        int t = Mth.clamp((int) Math.round(d0 / 0.75), 12, 30);
        Vec3 aim = predictLanding(target, t);
        Vec3 delta = aim.subtract(position());
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horiz > MAX_LEAP) delta = new Vec3(delta.x / horiz * MAX_LEAP, delta.y, delta.z / horiz * MAX_LEAP);
        // vanilla drag: horizontal 0.91 in air -> distance = v * (1 - 0.91^t) / 0.09
        double hScale = (1.0 - Math.pow(0.91, t)) / 0.09;
        double vx = delta.x / hScale, vz = delta.z / hScale;
        double vy = Mth.clamp((delta.y + 0.5 * GRAVITY * t * t * 1.1) / t, 0.45, 1.6);
        getNavigation().stop();
        setDeltaMovement(vx, vy, vz);
        hurtMarked = true;
        faceTowards(aim);
        leaping = true;
        leapTicks = 0;
        leapCooldown = LEAP_INTERVAL + random.nextInt(20);
        setAction(PieceAction.LEAP);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_LEAP, SoundSource.HOSTILE, 1.0F, 1.3F);
    }

    private void tickLeap(ServerLevel level, @Nullable LivingEntity target) {
        leapTicks++;
        if (leapTicks % 4 == 0) {
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.4, getZ(), 1, 0.2, 0.2, 0.2, 0.0);
        }
        if (leapTicks > 3 && (onGround() || isInWater()) || leapTicks > 80) {
            leaping = false;
            land(level, target);
        }
    }

    private void land(ServerLevel level, @Nullable LivingEntity target) {
        level.playSound(null, getX(), getY(), getZ(), ModSounds.KNIGHT_MINER_BONK, SoundSource.HOSTILE, 1.3F, 0.9F + random.nextFloat() * 0.25F);
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.1, getZ(), 12, 0.5, 0.1, 0.5, 0.1);
        // trampoline bounce
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * 0.2, 0.32, v.z * 0.2);
        hurtMarked = true;
        if (target != null && distanceTo(target) < 2.2 && !(target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            target.hurtServer(level, damageSources().mobAttack(this), 7.0F);
            Vec3 dir = target.position().subtract(position());
            shove(target, new Vec3(dir.x, 0, dir.z).normalize(), 0.9, 0.45);
        }
        breakStrip(level);
        setAction(PieceAction.IDLE);
    }

    /**
     * Breaks the 3-wide x 1-high strip in front: at foot level, or at head level when the feet row is already open
     * (a wall face above a step).
     */
    private void breakStrip(ServerLevel level) {
        Direction facing = Direction.fromYRot(getYRot());
        BlockPos front = blockPosition().relative(facing);
        Direction side = facing.getClockWise();
        int row = 0;
        boolean any = false;
        for (int w = -1; w <= 1; w++) any |= MinerBlockBreaking.isObstacle(level, front.relative(side, w));
        if (!any) row = 1;
        for (int w = -1; w <= 1; w++) {
            BlockPos p = front.relative(side, w).above(row);
            if (MinerBlockBreaking.isObstacle(level, p) && MinerBlockBreaking.canBreak(level, p, hardnessCap())) {
                level.destroyBlock(p, true, this);
            }
        }
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.KNIGHT;
    }
}
