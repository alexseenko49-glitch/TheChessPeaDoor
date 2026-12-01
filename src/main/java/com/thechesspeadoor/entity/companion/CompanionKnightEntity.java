package com.thechesspeadoor.entity.companion;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * The knight from the lab generator. Captive (energy drained since 1992) until the generator is shut down,
 * then a companion that protects its owner from the Chess Monster.
 *
 * RENDER CONTRACT: {@link #getMood()}, {@link #getMoodTicks()}, {@link #getEnergy()} (0..1).
 */
public class CompanionKnightEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> DATA_MOOD =
            SynchedEntityData.defineId(CompanionKnightEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_ENERGY =
            SynchedEntityData.defineId(CompanionKnightEntity.class, EntityDataSerializers.FLOAT);

    private int moodStartTick;

    public CompanionKnightEntity(EntityType<? extends CompanionKnightEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MOOD, (byte) KnightMood.CAPTIVE_DORMANT.ordinal());
        builder.define(DATA_ENERGY, 0.66F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_MOOD.equals(accessor)) this.moodStartTick = this.tickCount;
    }

    public KnightMood getMood() {
        return KnightMood.byId(this.entityData.get(DATA_MOOD));
    }

    public void setMood(KnightMood mood) {
        if (getMood() != mood) {
            this.entityData.set(DATA_MOOD, (byte) mood.ordinal());
            this.moodStartTick = this.tickCount;
        }
    }

    public int getMoodTicks() {
        return Math.max(0, this.tickCount - this.moodStartTick);
    }

    /** Remaining life energy 0..1 (66% in 2026: 1% lost per year since 1992). */
    public float getEnergy() {
        return this.entityData.get(DATA_ENERGY);
    }

    public void setEnergy(float energy) {
        this.entityData.set(DATA_ENERGY, energy);
    }

    /** The Chess Monster threw the knight off its back. */
    public void onThrownOff() {
        setMood(KnightMood.FREED);
    }
}
