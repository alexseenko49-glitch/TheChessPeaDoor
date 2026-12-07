package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v7 rare WHITE chess piece of the Chess Realm (ARCHITECTURE.md §46). Tamed with gold, never attacks a player
 * unless that player hurt it first; obeys the owner's White King army orders (§47). One class for all six kinds;
 * the entity type decides the kind. Stub — the Code side implements AI/taming/orders.
 *
 * RENDER CONTRACT: {@link #getKind()}, {@link #isTame()} (vanilla), {@link #getAction()} / {@link #getActionTicks()}
 * (same {@link PieceAction} animations as the black pieces), {@link #getOrder()} (e.g. small banner/visor tint),
 * main-hand item = the pickaxe/sword the player gave it (render it in the piece's "hand"), {@link #isAggressive()}.
 */
public class WhitePieceEntity extends TamableAnimal {
    private static final EntityDataAccessor<Byte> DATA_ACTION =
            SynchedEntityData.defineId(WhitePieceEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_ORDER =
            SynchedEntityData.defineId(WhitePieceEntity.class, EntityDataSerializers.BYTE);

    private final PieceKind kind;
    private int actionStart;

    public WhitePieceEntity(EntityType<? extends WhitePieceEntity> type, Level level, PieceKind kind) {
        super(type, level);
        this.kind = kind;
    }

    public static AttributeSupplier.Builder createAttributes(PieceKind kind) {
        double hp = switch (kind) { case PAWN -> 20; case KNIGHT -> 30; case BISHOP -> 30; case ROOK -> 50; case QUEEN -> 60; case KING -> 80; };
        double dmg = switch (kind) { case PAWN -> 3; case KNIGHT -> 5; case BISHOP -> 5; case ROOK -> 7; case QUEEN -> 8; case KING -> 6; };
        return TamableAnimal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ATTACK_DAMAGE, dmg)
                .add(Attributes.MOVEMENT_SPEED, kind == PieceKind.KNIGHT ? 0.33 : 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ARMOR, kind == PieceKind.ROOK ? 8.0 : 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, (byte) PieceAction.IDLE.ordinal());
        builder.define(DATA_ORDER, (byte) ArmyOrder.FOLLOW.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) actionStart = tickCount;
    }

    public PieceKind getKind() { return kind; }

    public PieceAction getAction() { return PieceAction.byId(this.entityData.get(DATA_ACTION)); }

    public void setAction(PieceAction a) {
        if (getAction() != a) { this.entityData.set(DATA_ACTION, (byte) a.ordinal()); actionStart = tickCount; }
    }

    public int getActionTicks() { return Math.max(0, tickCount - actionStart); }

    public ArmyOrder getOrder() { return ArmyOrder.byId(this.entityData.get(DATA_ORDER)); }

    public void setOrder(ArmyOrder o) { this.entityData.set(DATA_ORDER, (byte) o.ordinal()); }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
}
