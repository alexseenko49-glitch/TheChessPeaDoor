package com.thechesspeadoor.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Chess Monster. A thin humanoid, 3 blocks tall, with very long arms.
 *
 * RENDER CONTRACT (used by client renderers; keep these signatures stable):
 * <ul>
 *   <li>{@link #getPhase()} - current {@link MonsterPhase} (synced)</li>
 *   <li>{@link #getPhaseTicks()} - ticks since the phase last changed (works on both sides)</li>
 *   <li>{@link #getEmergeProgress(float)} - 0..1 while {@link MonsterPhase#EMERGING}, 1 otherwise</li>
 *   <li>{@link #getCountdown()} - 3,2,1 while {@link MonsterPhase#COUNTING}, else 0 (synced)</li>
 * </ul>
 */
public class ChessMonsterEntity extends Monster {
    public static final int EMERGE_DURATION_TICKS = 60;
    public static final int SCREAM_DURATION_TICKS = 60;

    private static final EntityDataAccessor<Byte> DATA_PHASE =
            SynchedEntityData.defineId(ChessMonsterEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_COUNTDOWN =
            SynchedEntityData.defineId(ChessMonsterEntity.class, EntityDataSerializers.BYTE);

    private int phaseStartTick;

    public ChessMonsterEntity(EntityType<? extends ChessMonsterEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ARMOR, 8.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) MonsterPhase.IDLE.ordinal());
        builder.define(DATA_COUNTDOWN, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) {
            this.phaseStartTick = this.tickCount;
        }
    }

    // ---------------------------------------------------------------- render contract

    public MonsterPhase getPhase() {
        return MonsterPhase.byId(this.entityData.get(DATA_PHASE));
    }

    /** Server side: change phase (resets {@link #getPhaseTicks()} on both sides). */
    public void setPhase(MonsterPhase phase) {
        if (getPhase() != phase) {
            this.entityData.set(DATA_PHASE, (byte) phase.ordinal());
        }
        this.phaseStartTick = this.tickCount;
    }

    public int getPhaseTicks() {
        return Math.max(0, this.tickCount - this.phaseStartTick);
    }

    public float getEmergeProgress(float partialTick) {
        if (getPhase() != MonsterPhase.EMERGING) {
            return 1.0F;
        }
        return Mth.clamp((getPhaseTicks() + partialTick) / EMERGE_DURATION_TICKS, 0.0F, 1.0F);
    }

    public int getCountdown() {
        return this.entityData.get(DATA_COUNTDOWN);
    }

    public void setCountdown(int value) {
        this.entityData.set(DATA_COUNTDOWN, (byte) value);
    }

    // ---------------------------------------------------------------- persistence

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putByte("ChessPhase", (byte) getPhase().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setPhase(MonsterPhase.byId(input.getByteOr("ChessPhase", (byte) 0)));
    }
}
