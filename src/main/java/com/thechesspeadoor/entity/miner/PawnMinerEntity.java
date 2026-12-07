package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * v4 Pawn Miner (ARCHITECTURE.md §27): a pawn with a glowing "??" on its back that spawns in mines/caves even
 * without infection and digs toward the player VERY fast. Stub: the Code side implements the AI.
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks() (MINE while digging).
 */
public class PawnMinerEntity extends AbstractMinerEntity {
    public PawnMinerEntity(EntityType<? extends PawnMinerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected float hardnessCap() {
        return 3.5F;
    }

    @Override
    protected float digSpeed() {
        return 6.0F;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        // Code Agent: fast tunnelling AI (section 27)
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.PAWN;
    }
}
