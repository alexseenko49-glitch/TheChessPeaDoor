package com.thechesspeadoor.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Night 8 siege: one long arm of the Chess Monster pushed through an opening of the player's base.
 * The entity position is the HAND (claw); the arm extends backwards (opposite to the entity's yaw)
 * for {@link #getReach()} blocks towards the outside where the monster clings to the wall.
 *
 * RENDER CONTRACT: {@link #isLeft()}, {@link #getReach()} (blocks, synced), {@link #isGrabbing()}, {@link #getHits()}.
 */
public class MonsterArmEntity extends Mob {
    private static final EntityDataAccessor<Boolean> DATA_LEFT =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_REACH =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GRABBING =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_HITS =
            SynchedEntityData.defineId(MonsterArmEntity.class, EntityDataSerializers.BYTE);

    public MonsterArmEntity(EntityType<? extends MonsterArmEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEFT, false);
        builder.define(DATA_REACH, 2.0F);
        builder.define(DATA_GRABBING, false);
        builder.define(DATA_HITS, (byte) 0);
    }

    public boolean isLeft() { return this.entityData.get(DATA_LEFT); }
    public void setLeft(boolean left) { this.entityData.set(DATA_LEFT, left); }
    /** Visible arm length behind the hand, in blocks (0.5 .. 6). */
    public float getReach() { return this.entityData.get(DATA_REACH); }
    public void setReach(float reach) { this.entityData.set(DATA_REACH, reach); }
    /** Claw closed around the player. */
    public boolean isGrabbing() { return this.entityData.get(DATA_GRABBING); }
    public void setGrabbing(boolean grabbing) { this.entityData.set(DATA_GRABBING, grabbing); }
    /** Times the player beat this arm (0..3); renderer shows bruises/cracks. */
    public int getHits() { return this.entityData.get(DATA_HITS); }
    public void setHits(int hits) { this.entityData.set(DATA_HITS, (byte) hits); }
}
