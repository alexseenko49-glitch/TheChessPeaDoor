package com.thechesspeadoor.world.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.stream.Stream;

/**
 * v5 biome source of the Chess Realm (ARCHITECTURE.md section 34): one biome per 8x8 chessboard cell, chosen by the
 * seeded {@link ChessboardTerrain} (the realm uses no climate noise, so the vanilla multi-noise source cannot be used with
 * the custom generator). {@code /locate biome} and per-biome features/spawns work as usual.
 * JSON: {@code {"type": "thechesspeadoor:chessboard", "zashakhmatye": ..., "ladvosye": ..., "posland": ..., "presensky": ...}}.
 */
public class ChessboardBiomeSource extends BiomeSource {
    public static final MapCodec<ChessboardBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("zashakhmatye").forGetter(s -> s.biomes.get(ChessboardTerrain.ZASHAKHMATYE)),
            Biome.CODEC.fieldOf("ladvosye").forGetter(s -> s.biomes.get(ChessboardTerrain.LADVOSYE)),
            Biome.CODEC.fieldOf("posland").forGetter(s -> s.biomes.get(ChessboardTerrain.POSLAND)),
            Biome.CODEC.fieldOf("presensky").forGetter(s -> s.biomes.get(ChessboardTerrain.PRESENSKY))
    ).apply(i, ChessboardBiomeSource::new));

    private final List<Holder<Biome>> biomes;
    private volatile ChessboardTerrain terrain = new ChessboardTerrain(0L);

    public ChessboardBiomeSource(Holder<Biome> zashakhmatye, Holder<Biome> ladvosye, Holder<Biome> posland, Holder<Biome> presensky) {
        this.biomes = List.of(zashakhmatye, ladvosye, posland, presensky);
    }

    /** Called by the generator once the world seed is known. */
    public void setTerrain(ChessboardTerrain terrain) {
        this.terrain = terrain;
    }

    public ChessboardTerrain terrain() {
        return terrain;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        int cx = ChessboardTerrain.cellOf(QuartPos.toBlock(qx) + 2);
        int cz = ChessboardTerrain.cellOf(QuartPos.toBlock(qz) + 2);
        return biomes.get(terrain.biome(cx, cz));
    }
}
