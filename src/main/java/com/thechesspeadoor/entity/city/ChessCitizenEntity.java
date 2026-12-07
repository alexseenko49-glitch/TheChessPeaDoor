package com.thechesspeadoor.entity.city;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;

/**
 * v7 inhabitant of the Chess City (ARCHITECTURE.md §45): a pawn-shaped townsperson that trades.
 * Stub — the Code side implements trades/AI.
 * RENDER CONTRACT: {@link #getTrade()} 0..3 = 0 farmer (straw hat), 1 smith (apron), 2 scribe (glasses/book),
 * 3 jeweller (gold chain); {@link #isUnhappy()} (head shake, vanilla) ; trading = {@link #isTrading()} (vanilla).
 */
public class ChessCitizenEntity extends AbstractVillager {
    public static final int TRADES = 4;
    private static final EntityDataAccessor<Byte> DATA_TRADE =
            SynchedEntityData.defineId(ChessCitizenEntity.class, EntityDataSerializers.BYTE);

    public ChessCitizenEntity(EntityType<? extends ChessCitizenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADE, (byte) 0);
    }

    public int getTrade() { return Math.floorMod(this.entityData.get(DATA_TRADE), TRADES); }

    public void setTrade(int t) { this.entityData.set(DATA_TRADE, (byte) Math.floorMod(t, TRADES)); }

    public boolean isUnhappy() { return getUnhappyCounter() > 0; }

    @org.jetbrains.annotations.Nullable
    private net.minecraft.core.BlockPos home;

    public void setHome(net.minecraft.core.BlockPos pos) { this.home = pos == null ? null : pos.immutable(); }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {}

    @Override
    protected void updateTrades(ServerLevel level) {}

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
}
