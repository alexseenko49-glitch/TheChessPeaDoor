package com.thechesspeadoor.entity.piece;

import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.story.NightEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Pawn: advances on the player along cardinal axes only and never retreats. If it survives
 * {@link #PROMOTE_AFTER_TICKS} near the player it promotes ({@link PieceAction#PROMOTE}) into a Queen.
 */
public class PawnEntity extends AbstractChessPieceEntity {
    public static final int PROMOTE_AFTER_TICKS = 40 * 20;
    public static final int PROMOTE_DURATION_TICKS = 40;
    public static final double NEAR_DISTANCE = 20.0;

    private int nearTicks;
    private int promoteTicks = -1;
    private int moveCooldown;

    public PawnEntity(EntityType<? extends PawnEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // ~3 b/s: 44 * 0.26^2
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.PAWN;
    }

    /** Ticks spent near the player (promotion progress), for status/debug. */
    public int getNearTicks() {
        return nearTicks;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (promoteTicks >= 0) {
            tickPromotion(level);
            return;
        }
        if (target == null) {
            if (getNavigation().isDone()) setAction(PieceAction.IDLE);
            return;
        }
        if (distanceTo(target) <= NEAR_DISTANCE) {
            nearTicks++;
            if (nearTicks >= PROMOTE_AFTER_TICKS && onGround()) {
                startPromotion(level);
                return;
            }
        }
        if (meleeIfClose(level, target, 1.4, 20)) {
            holdStill();
            setAction(PieceAction.IDLE);
            return;
        }
        if (--moveCooldown <= 0 || getNavigation().isDone()) {
            moveCooldown = 10;
            // straight ahead along the dominant axis: every step reduces the distance (never retreats)
            cardinalMove(target, 1.0, 4.0, false);
        }
        setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
    }

    private void startPromotion(ServerLevel level) {
        promoteTicks = 0;
        holdStill();
        setAction(PieceAction.PROMOTE);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_PROMOTE, SoundSource.HOSTILE, 1.5F, 1.0F);
    }

    private void tickPromotion(ServerLevel level) {
        holdStill();
        setAction(PieceAction.PROMOTE);
        promoteTicks++;
        if (promoteTicks % 4 == 0) {
            level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 0.6, getZ(), 3, 0.3, 0.4, 0.3, 0.05);
            level.sendParticles(ModParticles.VOID_MOTE, getX(), getY() + 0.6, getZ(), 2, 0.3, 0.4, 0.3, 0.02);
        }
        if (promoteTicks >= PROMOTE_DURATION_TICKS) {
            promote(level);
        }
    }

    private void promote(ServerLevel level) {
        QueenEntity queen = ModEntities.QUEEN.create(level, EntitySpawnReason.CONVERSION);
        if (queen == null) {
            promoteTicks = -1;
            return;
        }
        queen.snapTo(getX(), getY(), getZ(), getYRot(), getXRot());
        queen.setYHeadRot(getYHeadRot());
        NightEvent ev = getEvent();
        ServerPlayer eventPlayer = getEventTargetId() == null ? null : level.getServer().getPlayerList().getPlayer(getEventTargetId());
        if (eventPlayer != null) {
            queen.setupEvent(ev, eventPlayer);
        } else if (getTarget() != null) {
            queen.setTarget(getTarget());
        }
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 1.0, getZ(), 30, 0.4, 0.8, 0.4, 0.1);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.PIECE_PROMOTE, SoundSource.HOSTILE, 1.5F, 1.4F);
        level.addFreshEntity(queen);
        if (ev != null) {
            ev.pieces.remove(this);
            ev.pieces.add(queen);
        }
        discard();
    }
}
