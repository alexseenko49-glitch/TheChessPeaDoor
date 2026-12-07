package com.thechesspeadoor.entity.boss;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v5 Giant Chess Monster boss (ARCHITECTURE.md §36). Its waist is at ground level: the lower half of the body is
 * buried in the mines, only torso, head and arms rise above the surface. Entity position = the point on the ground
 * where its body comes out. Stub: the Code side implements the fight.
 *
 * RENDER CONTRACT: {@link #getBossPhase()}, {@link #getPhaseTicks()}, {@link #getEmergeProgress(float)} (0..1),
 * {@link #getTargetYawOffset()} not needed — use the entity yaw / head yaw. {@link #SCALE} = model scale vs the
 * normal Chess Monster model; the renderer draws ChessMonsterModel scaled by SCALE, sunk so the hips are at
 * ground level (legs hidden underground), arms reaching to the ground.
 */
public class GiantChessMonsterEntity extends Monster {
    /** 12 × the 3-block monster = 36 blocks tall; ~18 blocks above ground. */
    public static final float SCALE = 12.0F;
    public static final int EMERGE_TICKS = 100;

    private static final EntityDataAccessor<Byte> DATA_PHASE =
            SynchedEntityData.defineId(GiantChessMonsterEntity.class, EntityDataSerializers.BYTE);
    private int phaseStart;

    public GiantChessMonsterEntity(EntityType<? extends GiantChessMonsterEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 128.0)
                .add(Attributes.MOVEMENT_SPEED, 0.15);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) BossPhase.EMERGING.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) phaseStart = tickCount;
    }

    public BossPhase getBossPhase() { return BossPhase.byId(this.entityData.get(DATA_PHASE)); }

    public void setBossPhase(BossPhase p) {
        if (getBossPhase() != p) this.entityData.set(DATA_PHASE, (byte) p.ordinal());
        phaseStart = tickCount;
    }

    public int getPhaseTicks() { return Math.max(0, tickCount - phaseStart); }

    public float getEmergeProgress(float partial) {
        if (getBossPhase() != BossPhase.EMERGING) return getBossPhase() == BossPhase.DYING ? Math.max(0F, 1F - (getPhaseTicks() + partial) / 100F) : 1.0F;
        return Math.min(1.0F, (getPhaseTicks() + partial) / EMERGE_TICKS);
    }
}
