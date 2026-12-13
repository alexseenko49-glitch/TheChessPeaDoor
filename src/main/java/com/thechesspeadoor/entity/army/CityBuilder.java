package com.thechesspeadoor.entity.army;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** v9 §60 L5 city building (filled in phase G). */
public final class CityBuilder {
    private CityBuilder() {}

    public record Info(int state, int progress, int[] upgrades, String note) {}

    @org.jetbrains.annotations.Nullable
    public static net.minecraft.core.BlockPos cityCenter(ServerLevel level, java.util.UUID owner) { return null; }

    public static Info info(ServerLevel level, WhiteKingEntity king) { return new Info(0, 0, new int[4], ""); }

    public static String order(ServerPlayer player, WhiteKingEntity king) { return "gui.thechesspeadoor.city.msg.need_l5"; }

    public static String upgrade(ServerPlayer player, WhiteKingEntity king, int which) { return "gui.thechesspeadoor.city.msg.no_city"; }
}
