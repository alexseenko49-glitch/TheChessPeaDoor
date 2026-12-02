package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
 * Queen: fast chaser (~7 b/s). When the player is aligned on any of the 8 chess directions
 * (&le; 24 blocks, line of sight): WINDUP 8 ticks, then a dash at 0.7 blocks/tick for up to 24 blocks.
 * Melee 10 damage.
 *
 * <p>v2: "shadow" queens are summoned by the Chess Monster on night 8 when it is hit with a sword
 * (RENDER CONTRACT: {@link #isShadow()}, synced - darker translucent variant with smoke).
 */
public class QueenEntity extends AbstractChessPieceEntity {
    public static final int WINDUP_TICKS = 8;
    public static final double DASH_SPEED = 0.7;
    public static final double DASH_MAX_DISTANCE = 24.0;
    public static final float DASH_DAMAGE = 10.0F;
    /** Speed modifier for ~7 b/s with MOVEMENT_SPEED 0.34. */
    public static final double CHASE_SPEED = 1.17;
    private static final double ALIGN_TOLERANCE = 1.0;

    private static final EntityDataAccessor<Boolean> DATA_SHADOW =
            SynchedEntityData.defineId(QueenEntity.class, EntityDataSerializers.BOOLEAN);

    private enum State { CHASE, WINDUP, DASH }

    private State state = State.CHASE;
    private int stateTicks;
    private int dashCooldown = 30;
    private int repathCooldown;
    @Nullable
    private Vec3 lockedDir;

    public QueenEntity(EntityType<? extends QueenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.QUEEN;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SHADOW, false);
    }

    /** A queen summoned "from the shadows" (night 8). */
    public boolean isShadow() {
        return this.entityData.get(DATA_SHADOW);
    }

    public void setShadow(boolean shadow) {
        this.entityData.set(DATA_SHADOW, shadow);
    }

    @Override
    public void tick() {
        super.tick();
        if (isShadow() && level() instanceof ServerLevel sl && tickCount % 3 == 0) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 0.4, getZ(), 1,
                    getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.0);
        }
    }

    private void setState(State s) {
        state = s;
        stateTicks = 0;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        stateTicks++;
        if (dashCooldown > 0) dashCooldown--;
        if (state == State.DASH) {
            DashResult r = tickDash(level, DASH_DAMAGE, 1.5, 0.45);
            if (r != DashResult.CONTINUE) {
                stopDash();
                dashCooldown = r == DashResult.WALL ? 50 : 40;
                setState(State.CHASE);
                setAction(PieceAction.IDLE);
            }
            return;
        }
        if (state == State.WINDUP) {
            holdStill();
            setAction(PieceAction.WINDUP);
            if (lockedDir != null) faceTowards(position().add(lockedDir));
            if (stateTicks >= WINDUP_TICKS && lockedDir != null) {
                startDash(lockedDir, DASH_SPEED, DASH_MAX_DISTANCE);
                setState(State.DASH);
                level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_DASH, SoundSource.HOSTILE, 1.4F, 1.2F);
            }
            return;
        }
        if (target == null) {
            if (getNavigation().isDone()) setAction(PieceAction.IDLE);
            return;
        }
        if (meleeIfClose(level, target, 1.8, 20)) {
            setAction(PieceAction.IDLE);
            return;
        }
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        Vec3 dir = chessDirection(dx, dz);
        if (dashCooldown == 0 && dir != null && dist >= 3.0 && dist <= DASH_MAX_DISTANCE && hasLineOfSight(target)) {
            lockedDir = dir;
            setState(State.WINDUP);
            holdStill();
            setAction(PieceAction.WINDUP);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_WINDUP, SoundSource.HOSTILE, 1.2F, 1.3F);
            return;
        }
        if (--repathCooldown <= 0) {
            repathCooldown = 5;
            getNavigation().moveTo(target, CHASE_SPEED);
        }
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
    }

    /** The rook/bishop line (one of 8 directions) towards (dx, dz), or null if not aligned. */
    @Nullable
    static Vec3 chessDirection(double dx, double dz) {
        double ax = Math.abs(dx), az = Math.abs(dz);
        if (az < ALIGN_TOLERANCE && ax >= ALIGN_TOLERANCE) return new Vec3(Math.signum(dx), 0, 0);
        if (ax < ALIGN_TOLERANCE && az >= ALIGN_TOLERANCE) return new Vec3(0, 0, Math.signum(dz));
        if (ax >= ALIGN_TOLERANCE && Math.abs(ax - az) < ALIGN_TOLERANCE * 1.2) {
            return new Vec3(Math.signum(dx), 0, Math.signum(dz)).normalize();
        }
        return null;
    }
}
