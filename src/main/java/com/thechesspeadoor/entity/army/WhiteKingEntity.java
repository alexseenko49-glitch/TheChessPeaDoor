package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceKind;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * v7 White King (ARCHITECTURE.md §47): very rare; once tamed, Shift + right-click by its owner opens the
 * Army Command screen. Stub — the Code side implements it.
 * RENDER CONTRACT: as {@link WhitePieceEntity}; {@code PieceAction.COMMAND} while an order is being given.
 */
public class WhiteKingEntity extends WhitePieceEntity {
    public WhiteKingEntity(EntityType<? extends WhiteKingEntity> type, Level level) {
        super(type, level, PieceKind.KING);
    }
}
