package com.thechesspeadoor.world;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** v4 the Chess Realm dimension (ARCHITECTURE.md section 28). */
public final class ChessRealm {
    public static final ResourceKey<Level> REALM = ResourceKey.create(Registries.DIMENSION, TheChessPeaDoor.id("chess_realm"));

    private ChessRealm() {}

    public static boolean isRealm(Level level) {
        return level != null && level.dimension() == REALM;
    }
}
