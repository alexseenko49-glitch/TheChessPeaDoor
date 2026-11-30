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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Rook: moves only along cardinal axes, trying to line up with the player. When aligned on X or Z
 * (&le; 24 blocks, line of sight): WINDUP 15 ticks, then a straight charge at ~14 b/s along the axis
 * (9 dmg + huge knockback). Hitting a wall stuns it for 40 ticks. Castling: swaps places with a hurt
 * King (cooldown 30 s). Knockback-immune.
 */
public class RookEntity extends AbstractChessPieceEntity {
    public static final int WINDUP_TICKS = 15;
    /** 0.7 blocks/tick = 14 blocks/s. */
    public static final double CHARGE_SPEED = 0.7;
    public static final double CHARGE_MAX_DISTANCE = 28.0;
    public static final float CHARGE_DAMAGE = 9.0F;
    public static final int WALL_STUN_TICKS = 40;
    public static final int CASTLING_COOLDOWN_TICKS = 30 * 20;
    public static final double CHARGE_RANGE = 24.0;
    private static final double ALIGN_TOLERANCE = 0.9;

    private enum State { MOVE, WINDUP, CHARGE, STUNNED }

    private State state = State.MOVE;
    private int stateTicks;
    private int stunTicks;
    private int chargeCooldown = 40;
    private int castlingCooldown;
    private int moveCooldown;
    @Nullable
    private Vec3 axisDir;

    public RookEntity(EntityType<? extends RookEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // ~2 b/s: 44 * (0.2 * 1.07)^2
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.ROOK;
    }

    private void setState(State s) {
        state = s;
        stateTicks = 0;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        stateTicks++;
        if (chargeCooldown > 0) chargeCooldown--;
        if (castlingCooldown > 0) castlingCooldown--;
        if (stunTicks > 0) {
            stunTicks--;
            holdStill();
            setAction(PieceAction.STUNNED);
            if (stunTicks == 0) setState(State.MOVE);
            return;
        }
        if (state == State.CHARGE) {
            tickCharge(level);
            return;
        }
        if (castlingCooldown == 0 && tickCount % 20 == 0 && tryCastling(level)) {
            return;
        }
        if (state == State.WINDUP) {
            holdStill();
            setAction(PieceAction.WINDUP);
            if (axisDir != null) faceTowards(position().add(axisDir));
            if (stateTicks >= WINDUP_TICKS && axisDir != null) {
                startDash(axisDir, CHARGE_SPEED, CHARGE_MAX_DISTANCE);
                setState(State.CHARGE);
                level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_CHARGE, SoundSource.HOSTILE, 1.6F, 1.0F);
            }
            return;
        }
        if (target == null) {
            if (getNavigation().isDone()) setAction(PieceAction.IDLE);
            return;
        }
        if (meleeIfClose(level, target, 1.6, 25)) {
            holdStill();
            return;
        }
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        boolean alignedX = Math.abs(dz) < ALIGN_TOLERANCE; // same Z: charge along X
        boolean alignedZ = Math.abs(dx) < ALIGN_TOLERANCE;
        if (chargeCooldown == 0 && dist >= 3.0 && dist <= CHARGE_RANGE && (alignedX || alignedZ) && hasLineOfSight(target)) {
            axisDir = alignedX ? new Vec3(Math.signum(dx), 0, 0) : new Vec3(0, 0, Math.signum(dz));
            setState(State.WINDUP);
            holdStill();
            setAction(PieceAction.WINDUP);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_WINDUP, SoundSource.HOSTILE, 1.3F, 0.7F);
            return;
        }
        if (--moveCooldown <= 0 || getNavigation().isDone()) {
            moveCooldown = 15;
            // move along the axis with the smaller offset to line up with the player
            cardinalMove(target, 1.07, 6.0, true);
        }
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
    }

    private void tickCharge(ServerLevel level) {
        DashResult r = tickDash(level, CHARGE_DAMAGE, 2.6, 0.6);
        switch (r) {
            case CONTINUE -> { }
            case WALL -> {
                stopDash();
                stunTicks = WALL_STUN_TICKS;
                setState(State.STUNNED);
                setAction(PieceAction.STUNNED);
                chargeCooldown = 60;
                level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_HIT, SoundSource.HOSTILE, 1.6F, 0.5F);
                WorldHelper.floorCrack(level, blockPosition(), 0.8, 20);
            }
            case HIT, DONE -> {
                stopDash();
                chargeCooldown = 50;
                setState(State.MOVE);
                setAction(PieceAction.IDLE);
            }
        }
    }

    /** Castling: swap places with a recently hurt King nearby. */
    private boolean tryCastling(ServerLevel level) {
        for (KingEntity king : level.getEntitiesOfClass(KingEntity.class, getBoundingBox().inflate(24.0), LivingEntity::isAlive)) {
            boolean hurtRecently = king.hurtTime > 0 || king.tickCount - king.getLastHurtByMobTimestamp() < 60;
            if (!hurtRecently || king.getHealth() >= king.getMaxHealth()) continue;
            Vec3 rookPos = position(), kingPos = king.position();
            level.sendParticles(ModParticles.CHESS_SHARD, rookPos.x, rookPos.y + 1.0, rookPos.z, 20, 0.4, 0.8, 0.4, 0.08);
            level.sendParticles(ModParticles.CHESS_SHARD, kingPos.x, kingPos.y + 1.2, kingPos.z, 20, 0.4, 1.0, 0.4, 0.08);
            level.sendParticles(ModParticles.VOID_MOTE, rookPos.x, rookPos.y + 1.0, rookPos.z, 12, 0.4, 0.8, 0.4, 0.02);
            level.sendParticles(ModParticles.VOID_MOTE, kingPos.x, kingPos.y + 1.2, kingPos.z, 12, 0.4, 1.0, 0.4, 0.02);
            getNavigation().stop();
            king.getNavigation().stop();
            teleportTo(kingPos.x, kingPos.y, kingPos.z);
            king.teleportTo(rookPos.x, rookPos.y, rookPos.z);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_CHARGE, SoundSource.HOSTILE, 1.4F, 1.4F);
            castlingCooldown = CASTLING_COOLDOWN_TICKS;
            if (king.getLastHurtByMob() != null) setTarget(king.getLastHurtByMob());
            setState(State.MOVE);
            return true;
        }
        return false;
    }
}
