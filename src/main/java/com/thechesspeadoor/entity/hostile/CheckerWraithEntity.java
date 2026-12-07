package com.thechesspeadoor.entity.hostile;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v7 hostile (ARCHITECTURE.md §42): Клетчатый призрак — the ghost of a captured piece haunting the Fallen
 * Crypts: a translucent hooded shroud with a checkered hem, no legs, hollow glowing eyes, floats and phases through
 * one-block walls, its touch inflicts Weakness. Stub.
 * RENDER CONTRACT: translucent body + emissive eyes; {@link #isCharging()} (arms forward, eyes brighter),
 * bobbing = tickCount.
 */
public class CheckerWraithEntity extends Monster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_CHARGING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(CheckerWraithEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    public CheckerWraithEntity(EntityType<? extends CheckerWraithEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.4).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGING, false);
    }

    public boolean isCharging() { return this.entityData.get(DATA_CHARGING); }

    public void setCharging(boolean b) { this.entityData.set(DATA_CHARGING, b); }
}
