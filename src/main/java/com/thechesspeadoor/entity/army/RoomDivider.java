package com.thechesspeadoor.entity.army;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** v9 §59 Room Divider logic (filled in phase B). */
public final class RoomDivider {
    private RoomDivider() {}

    public static String select(ServerPlayer player, @Nullable WhitePieceEntity piece) {
        return "gui.thechesspeadoor.rooms.msg.no_divider";
    }
}
