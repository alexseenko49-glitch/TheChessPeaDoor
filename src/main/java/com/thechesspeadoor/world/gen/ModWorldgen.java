package com.thechesspeadoor.world.gen;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** v5 worldgen registrations: the chessboard chunk generator + biome source codecs and the chess spire feature. */
public final class ModWorldgen {
    public static final ChessSpireFeature CHESS_SPIRE = Registry.register(BuiltInRegistries.FEATURE,
            TheChessPeaDoor.id("chess_spire"), new ChessSpireFeature());

    private ModWorldgen() {}

    public static void init() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, TheChessPeaDoor.id("chessboard"), ChessboardChunkGenerator.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, TheChessPeaDoor.id("chessboard"), ChessboardBiomeSource.CODEC);
    }
}
