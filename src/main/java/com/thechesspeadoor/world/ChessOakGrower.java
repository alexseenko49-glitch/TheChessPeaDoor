package com.thechesspeadoor.world;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import java.util.Optional;

/**
 * v4 Chess Oak tree grower (ARCHITECTURE.md section 29): the sapling grows the data-driven configured feature
 * {@code thechesspeadoor:chess_oak} (or, rarely, {@code thechesspeadoor:chess_oak_tall}); the same features decorate
 * the Chess Realm forests.
 */
public final class ChessOakGrower {
    public static final ResourceKey<ConfiguredFeature<?, ?>> CHESS_OAK_FEATURE =
            ResourceKey.create(Registries.CONFIGURED_FEATURE, TheChessPeaDoor.id("chess_oak"));
    public static final ResourceKey<ConfiguredFeature<?, ?>> CHESS_OAK_TALL_FEATURE =
            ResourceKey.create(Registries.CONFIGURED_FEATURE, TheChessPeaDoor.id("chess_oak_tall"));

    /** Names must be unique among all growers (string codec), hence the mod prefix. */
    public static final TreeGrower CHESS_OAK = new TreeGrower("thechesspeadoor_chess_oak", 0.15F,
            Optional.empty(), Optional.empty(),
            Optional.of(CHESS_OAK_FEATURE), Optional.of(CHESS_OAK_TALL_FEATURE),
            Optional.empty(), Optional.empty());

    private ChessOakGrower() {}
}
