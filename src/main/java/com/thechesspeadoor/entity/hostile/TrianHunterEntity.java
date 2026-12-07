package com.thechesspeadoor.entity.hostile;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v7 Trian hostile (ARCHITECTURE.md §43): Трианский охотник — a gaunt four-legged stalker with a green
 * triangular mask for a face (three glowing triangle eyes), spawns ONLY during Trian, invisible while standing still
 * (shimmer only), pounces. Burns away to green ash when Trian ends. Stub.
 * RENDER CONTRACT: {@link #isCloaked()} (render almost transparent shimmer), {@link #isPouncing()},
 * emissive mask.
 */
public class TrianHunterEntity extends Monster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> DATA_FLAGS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(TrianHunterEntity.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);

    public TrianHunterEntity(EntityType<? extends TrianHunterEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FLAGS, (byte) 0);
    }

    public boolean isCloaked() { return (this.entityData.get(DATA_FLAGS) & 1) != 0; }

    public boolean isPouncing() { return (this.entityData.get(DATA_FLAGS) & 2) != 0; }

    public void setFlags(boolean cloaked, boolean pouncing) {
        this.entityData.set(DATA_FLAGS, (byte) ((cloaked ? 1 : 0) | (pouncing ? 2 : 0)));
    }
}
