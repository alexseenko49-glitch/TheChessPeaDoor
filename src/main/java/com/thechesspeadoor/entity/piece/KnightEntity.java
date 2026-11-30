package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.util.WorldHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Knight: moves only by L-shaped leaps (4 + 2 blocks) every ~1.5 s, choosing the landing square
 * closest to the player. The arc clears walls. Landing next to the player stomps (6 dmg + knockback).
 */
public class KnightEntity extends AbstractChessPieceEntity {
    public static final int LEAP_INTERVAL_TICKS = 30;
    public static final int LEAP_FLIGHT_TICKS = 14;
    public static final double LEAP_ARC_HEIGHT = 3.6;
    public static final float STOMP_DAMAGE = 6.0F;
    private static final int[][] L_OFFSETS = {{4, 2}, {4, -2}, {-4, 2}, {-4, -2}, {2, 4}, {2, -4}, {-2, 4}, {-2, -4}};

    private int cooldown = 20;
    private int flightTick = -1;
    @Nullable
    private Vec3 leapFrom;
    @Nullable
    private Vec3 leapTo;

    public KnightEntity(EntityType<? extends KnightEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.KNIGHT;
    }

    /** Leap progress 0..1 while airborne, -1 otherwise (renderer helper). */
    public float getLeapProgress() {
        return getAction() == PieceAction.LEAP ? Math.min(1.0F, getActionTicks() / (float) LEAP_FLIGHT_TICKS) : -1.0F;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        getNavigation().stop(); // the knight never walks
        if (flightTick >= 0) {
            tickFlight(level);
            return;
        }
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
        if (target != null) faceTowards(target.position());
        if (cooldown > 0) {
            cooldown--;
            if (getAction() != PieceAction.IDLE && getActionTicks() > 6) setAction(PieceAction.IDLE);
            return;
        }
        if (target == null || !(onGround() || isInWater())) return;
        Vec3 landing = chooseLanding(level, target);
        if (landing == null) {
            cooldown = 10;
            return;
        }
        leapFrom = position();
        leapTo = landing;
        flightTick = 0;
        setAction(PieceAction.LEAP);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_LEAP, SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    @Nullable
    private Vec3 chooseLanding(ServerLevel level, LivingEntity target) {
        Vec3 best = null;
        double bestDist = Double.MAX_VALUE;
        for (int[] o : L_OFFSETS) {
            double x = Math.floor(getX()) + o[0] + 0.5, z = Math.floor(getZ()) + o[1] + 0.5;
            Vec3 p = WorldHelper.groundAt(level, getType(), x, z, getY(), true);
            if (p == null) continue;
            if (Math.abs(p.y - getY()) > 4.0) continue;
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(p).below()).getFluidState().isEmpty()) continue;
            double d = p.distanceToSqr(target.position());
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    private void tickFlight(ServerLevel level) {
        if (leapFrom == null || leapTo == null) {
            flightTick = -1;
            return;
        }
        flightTick++;
        double s = Math.min(1.0, flightTick / (double) LEAP_FLIGHT_TICKS);
        Vec3 base = leapFrom.lerp(leapTo, s);
        double arc = LEAP_ARC_HEIGHT * 4.0 * s * (1.0 - s);
        Vec3 desired = base.add(0, arc, 0);
        // kinematic arc: move exactly to the next point of the parabola this tick
        setDeltaMovement(desired.subtract(position()));
        faceTowards(leapTo);
        fallDistance = 0;
        if (flightTick >= LEAP_FLIGHT_TICKS) {
            land(level);
        }
    }

    private void land(ServerLevel level) {
        flightTick = -1;
        cooldown = LEAP_INTERVAL_TICKS - LEAP_FLIGHT_TICKS;
        setDeltaMovement(0, -0.1, 0);
        setAction(PieceAction.IDLE);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_STEP, SoundSource.HOSTILE, 1.4F, 0.6F);
        WorldHelper.floorCrack(level, blockPosition(), 0.8, 16);
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.2, getZ(), 6, 0.5, 0.1, 0.5, 0.05);
        AABB stomp = getBoundingBox().inflate(1.3, 0.5, 1.3);
        for (Player p : level.getEntitiesOfClass(Player.class, stomp, pl -> pl.isAlive() && !pl.isSpectator() && !pl.isCreative())) {
            p.hurtServer(level, damageSources().mobAttack(this), STOMP_DAMAGE);
            shove(p, WorldHelper.horizontalDir(position(), p.position()), 1.1, 0.45);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_HIT, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
    }
}
