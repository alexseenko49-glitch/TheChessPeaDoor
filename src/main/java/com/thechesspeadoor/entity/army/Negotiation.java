package com.thechesspeadoor.entity.army;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** v9 §60 L4 negotiation hall (filled in phase E). */
public final class Negotiation {
    private Negotiation() {}

    public static String start(ServerPlayer player, WhiteKingEntity king) { return "gui.thechesspeadoor.negotiation.msg.need_l4"; }

    public static int peaceDays(ServerLevel level, @Nullable UUID owner) { return 0; }
}
