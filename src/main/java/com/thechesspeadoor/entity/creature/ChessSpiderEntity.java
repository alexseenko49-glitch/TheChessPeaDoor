package com.thechesspeadoor.entity.creature;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v3 Chess Spider: a rook body on bishop legs, 1 x 0.5 blocks (ARCHITECTURE.md §23).
 * RENDER CONTRACT: {@link #getClingFace()} = the block face it walks on (DOWN = floor, UP = ceiling,
 * horizontal = wall; renderer rotates the model so its feet touch that face), {@link #isScared()},
 * {@link #isDropping()} (falling onto the player).
 */
public class ChessSpiderEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_FACE =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SCARED =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DROPPING =
            SynchedEntityData.defineId(ChessSpiderEntity.class, EntityDataSerializers.BOOLEAN);

    public ChessSpiderEntity(EntityType<? extends ChessSpiderEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FACE, (byte) Direction.DOWN.get3DDataValue());
        builder.define(DATA_SCARED, false);
        builder.define(DATA_DROPPING, false);
    }

    public Direction getClingFace() { return Direction.from3DDataValue(this.entityData.get(DATA_FACE)); }
    public void setClingFace(Direction d) { this.entityData.set(DATA_FACE, (byte) d.get3DDataValue()); }
    public boolean isScared() { return this.entityData.get(DATA_SCARED); }
    public void setScared(boolean v) { this.entityData.set(DATA_SCARED, v); }
    public boolean isDropping() { return this.entityData.get(DATA_DROPPING); }
    public void setDropping(boolean v) { this.entityData.set(DATA_DROPPING, v); }

    /** Chess Cannon light seen at {@code from}: flee. */
    public void scare(net.minecraft.world.phys.Vec3 from) {
        setScared(true);
    }
}
