package com.thechesspeadoor.entity.city;

import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * v7 gate guard of the Chess City (ARCHITECTURE.md §45): a big armoured WHITE rook with a halberd, two of them
 * stand at the city gate. Attacks hostile mobs; attacks a player only after that player hurt it or a citizen.
 * Stub — the Code side implements AI. RENDER CONTRACT: {@link #getAction()}/{@link #getActionTicks()}
 * (IDLE at post, WALK, DASH = halberd swing), {@link #isAggressive()}.
 */
public class RookGuardEntity extends PathfinderMob {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(RookGuardEntity.class, EntityDataSerializers.BYTE);
    private int actionStart;

    public RookGuardEntity(EntityType<? extends RookGuardEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 120.0).add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ARMOR, 14.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) actionStart = tickCount;
    }

    public PieceAction getAction() { return PieceAction.byId(this.entityData.get(DATA_ACTION)); }

    public void setAction(PieceAction a) {
        if (getAction() != a) { this.entityData.set(DATA_ACTION, (byte) a.ordinal()); actionStart = tickCount; }
    }

    public int getActionTicks() { return Math.max(0, tickCount - actionStart); }

    @org.jetbrains.annotations.Nullable
    private net.minecraft.core.BlockPos post;

    public void setPost(net.minecraft.core.BlockPos pos) { this.post = pos == null ? null : pos.immutable(); }
}
