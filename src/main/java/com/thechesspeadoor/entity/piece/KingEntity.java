package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * King: keeps away from the player in single slow steps. Every 10 s it COMMANDs: pieces within 24 blocks
 * get Speed I + Strength I (8 s) and retarget the King's attacker. Its death is checkmate (handled by
 * the night director).
 */
public class KingEntity extends AbstractChessPieceEntity {
    public static final int COMMAND_INTERVAL_TICKS = 200;
    public static final int COMMAND_DURATION_TICKS = 20;
    public static final double COMMAND_RANGE = 24.0;
    public static final int BUFF_TICKS = 160;
    public static final double KEEP_AWAY_DISTANCE = 14.0;
    public static final int STEP_INTERVAL_TICKS = 24;
    /** ~1.5 b/s with MOVEMENT_SPEED 0.18. */
    public static final double STEP_SPEED = 1.03;

    private int commandTimer = 60;
    private int commandTicks = -1;
    private int stepCooldown;

    public KingEntity(EntityType<? extends KingEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.KING;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        commandTimer++;
        if (commandTicks >= 0) {
            commandTicks++;
            holdStill();
            setAction(PieceAction.COMMAND);
            if (commandTicks == 6) applyCommand(level, target);
            if (commandTicks >= COMMAND_DURATION_TICKS) {
                commandTicks = -1;
                setAction(PieceAction.IDLE);
            }
            return;
        }
        if (target == null) {
            if (getNavigation().isDone()) setAction(PieceAction.IDLE);
            return;
        }
        if (commandTimer >= COMMAND_INTERVAL_TICKS && distanceTo(target) < 48.0) {
            commandTimer = 0;
            commandTicks = 0;
            setAction(PieceAction.COMMAND);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_PROMOTE, SoundSource.HOSTILE, 1.6F, 0.55F);
            return;
        }
        meleeIfClose(level, target, 1.7, 30);
        if (--stepCooldown <= 0 && getNavigation().isDone()) {
            stepCooldown = STEP_INTERVAL_TICKS;
            if (distanceTo(target) < KEEP_AWAY_DISTANCE) {
                BlockPos step = bestStepAway(level, target);
                if (step != null) getNavigation().moveTo(step.getX() + 0.5, step.getY(), step.getZ() + 0.5, STEP_SPEED);
            }
        }
        if (getNavigation().isInProgress()) {
            setAction(PieceAction.WALK);
        } else {
            setAction(PieceAction.IDLE);
            faceTowards(target.position());
        }
    }

    /** One king step: the neighbouring square farthest from the player. */
    @Nullable
    private BlockPos bestStepAway(ServerLevel level, LivingEntity target) {
        BlockPos here = blockPosition();
        BlockPos best = null;
        double bestDist = here.distToCenterSqr(target.position());
        for (int[] d : EIGHT_DIRS) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos p = here.offset(d[0], dy, d[1]);
                if (!isSafeGround(level, p)) continue;
                double dist = p.distToCenterSqr(target.position());
                if (dist > bestDist + 0.5) {
                    bestDist = dist;
                    best = p;
                }
                break;
            }
        }
        return best;
    }

    private void applyCommand(ServerLevel level, @Nullable LivingEntity target) {
        LivingEntity attacker = getLastHurtByMob();
        if (attacker == null || !attacker.isAlive() || tickCount - getLastHurtByMobTimestamp() > 400) attacker = target;
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 3.0, getZ(), 16, 0.4, 0.2, 0.4, 0.06);
        level.sendParticles(ModParticles.VOID_MOTE, getX(), getY() + 1.5, getZ(), 30, 2.0, 1.0, 2.0, 0.02);
        for (AbstractChessPieceEntity piece : level.getEntitiesOfClass(AbstractChessPieceEntity.class,
                getBoundingBox().inflate(COMMAND_RANGE), e -> e != this && e.isAlive())) {
            piece.addEffect(new MobEffectInstance(MobEffects.SPEED, BUFF_TICKS, 0), this);
            piece.addEffect(new MobEffectInstance(MobEffects.STRENGTH, BUFF_TICKS, 0), this);
            if (attacker != null && !(attacker instanceof AbstractChessPieceEntity)) piece.setTarget(attacker);
            level.sendParticles(ModParticles.VOID_MOTE, piece.getX(), piece.getY() + piece.getBbHeight(), piece.getZ(), 4,
                    0.3, 0.2, 0.3, 0.01);
        }
    }

    /** Ticks until the next COMMAND (status/debug). */
    public int getTicksUntilCommand() {
        return Math.max(0, COMMAND_INTERVAL_TICKS - commandTimer);
    }
}
