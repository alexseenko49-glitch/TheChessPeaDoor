package com.thechesspeadoor.item;

import com.thechesspeadoor.entity.army.RoomDivider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * v9 §59 Room Divider: carries {@code thechesspeadoor:room_target} (written from the King menu «Комнаты»). Right-click a
 * block = corner A, again = corner B → the piece's room; Shift+right-click clears the room.
 */
public class RoomDividerItem extends Item {
    public RoomDividerItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() == null) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) RoomDivider.use(sp, ctx.getItemInHand(), ctx.getClickedPos(), sp.isShiftKeyDown());
        return InteractionResult.SUCCESS_SERVER;
    }
}
