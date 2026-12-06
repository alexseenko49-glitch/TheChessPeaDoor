package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * v3 miner chess creature (ARCHITECTURE.md §21). Stub: the Code side implements the AI.
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks() (PieceAction.MINE, LEAP, DASH, CRASHED...).
 */
public class CopperBishopMinerEntity extends AbstractChessPieceEntity {
    public CopperBishopMinerEntity(EntityType<? extends CopperBishopMinerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void tickPiece(net.minecraft.server.level.ServerLevel level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity target) {
        // Code Agent: miner AI (ARCHITECTURE.md section 21)
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.BISHOP;
    }
}
