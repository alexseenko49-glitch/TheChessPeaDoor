package com.thechesspeadoor.entity.creature;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v3 Diamond Bird: flying monster that snatches the player and carries them off (ARCHITECTURE.md §22).
 * RENDER CONTRACT: {@link #isCarrying()} (talons closed around a player), {@link #isDiving()}.
 * Wing flap is animated from tickCount on the client.
 */
public class DiamondBirdEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(DiamondBirdEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DIVING =
            SynchedEntityData.defineId(DiamondBirdEntity.class, EntityDataSerializers.BOOLEAN);

    public DiamondBirdEntity(EntityType<? extends DiamondBirdEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CARRYING, false);
        builder.define(DATA_DIVING, false);
    }

    public boolean isCarrying() { return this.entityData.get(DATA_CARRYING); }
    public void setCarrying(boolean v) { this.entityData.set(DATA_CARRYING, v); }
    public boolean isDiving() { return this.entityData.get(DATA_DIVING); }
    public void setDiving(boolean v) { this.entityData.set(DATA_DIVING, v); }

    /** Hit by a Chess Cannon shot: lets the carried player go. */
    public void onCannonHit(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity shot) {
        ejectPassengers();
        setCarrying(false);
    }
}
