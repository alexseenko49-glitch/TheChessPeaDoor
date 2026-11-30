package com.thechesspeadoor.entity.piece;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * Base class of the living chess pieces (summoned by the Chess Monster on night 5).
 *
 * RENDER CONTRACT: {@link #getKind()}, {@link #getAction()}, {@link #getActionTicks()}.
 */
public abstract class AbstractChessPieceEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(AbstractChessPieceEntity.class, EntityDataSerializers.BYTE);

    private int actionStartTick;

    protected AbstractChessPieceEntity(EntityType<? extends AbstractChessPieceEntity> type, Level level) {
        super(type, level);
    }

    public abstract PieceKind getKind();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) {
            this.actionStartTick = this.tickCount;
        }
    }

    public PieceAction getAction() {
        return PieceAction.byId(this.entityData.get(DATA_ACTION));
    }

    /** Server side: set the current action (resets {@link #getActionTicks()} on both sides). */
    public void setAction(PieceAction action) {
        if (getAction() != action) {
            this.entityData.set(DATA_ACTION, (byte) action.ordinal());
            this.actionStartTick = this.tickCount;
        }
    }

    public int getActionTicks() {
        return Math.max(0, this.tickCount - this.actionStartTick);
    }
}
