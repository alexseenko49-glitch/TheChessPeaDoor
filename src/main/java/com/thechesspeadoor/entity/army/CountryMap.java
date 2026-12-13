package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.network.ModPayloads;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** v9 §62 the King menu map (filled in phase F). */
public final class CountryMap {
    private CountryMap() {}

    public static final int SIZE = 128, SCALE = 8;

    public static byte[] sample(ServerLevel level, BlockPos center) { return new byte[0]; }

    public static List<ModPayloads.MapMarker> markers(ServerLevel level, WhiteKingEntity king) { return List.of(); }
}
