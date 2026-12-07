package com.thechesspeadoor.entity.creature;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * v4 Golden Rook (ARCHITECTURE.md §28): a peaceful golden rook of the Chess Realm that barters for gold
 * (string usually, rarely netherite ingots). Stub: the Code side implements the AI and bartering.
 * RENDER CONTRACT: {@link #isBartering()} (holding/examining gold: shakes, battlements open, gold glints),
 * {@link #getBarterTicks()} (ticks since bartering started, 0 when idle).
 */
public class GoldenRookEntity extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> DATA_BARTERING =
            SynchedEntityData.defineId(GoldenRookEntity.class, EntityDataSerializers.BOOLEAN);
    private int barterStart = -1;

    public GoldenRookEntity(EntityType<? extends GoldenRookEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARTERING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_BARTERING.equals(accessor)) barterStart = isBartering() ? tickCount : -1;
    }

    public boolean isBartering() { return this.entityData.get(DATA_BARTERING); }

    public void setBartering(boolean v) {
        this.entityData.set(DATA_BARTERING, v);
        barterStart = v ? tickCount : -1;
    }

    public int getBarterTicks() { return barterStart < 0 ? 0 : tickCount - barterStart; }
}
