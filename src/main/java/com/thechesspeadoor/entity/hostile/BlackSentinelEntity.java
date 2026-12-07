package com.thechesspeadoor.entity.hostile;

import com.thechesspeadoor.entity.piece.PieceAction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v7 hostile (ARCHITECTURE.md §42): Чёрный часовой — guard of Black Castles and outposts: a hulking black
 * armoured knight-rook hybrid with a tower shield and a flail; blocks frontal arrows with the shield,
 * shield-bash (DASH) knocks the player back. Stub.
 * RENDER CONTRACT: {@link #getAction()}/{@link #getActionTicks()} (IDLE, WALK, WINDUP raise flail, DASH shield
 * bash, STUNNED), {@link #isShielding()} (shield raised in front).
 */
public class BlackSentinelEntity extends Monster {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(BlackSentinelEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SHIELD =
            SynchedEntityData.defineId(BlackSentinelEntity.class, EntityDataSerializers.BOOLEAN);
    private int actionStart;

    public BlackSentinelEntity(EntityType<? extends BlackSentinelEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60.0).add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ARMOR, 10.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
        builder.define(DATA_SHIELD, false);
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

    public boolean isShielding() { return this.entityData.get(DATA_SHIELD); }

    public void setShielding(boolean b) { this.entityData.set(DATA_SHIELD, b); }
}
