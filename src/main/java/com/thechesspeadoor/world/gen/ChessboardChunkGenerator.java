package com.thechesspeadoor.world.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * v5 {@code thechesspeadoor:chessboard} chunk generator of the Chess Realm (ARCHITECTURE.md section 34): the broken giant
 * chessboard of {@link ChessboardTerrain}, turned into blocks per biome (light / dark cell top blocks, sub-surface, chess
 * stone, bedrock floor, infected chasm bottoms, Presensky pools). Biomes come from the biome source, so features, ores,
 * structures and spawns per biome work through the normal {@code applyBiomeDecoration}.
 * JSON: {@code {"type": "thechesspeadoor:chessboard", "biome_source": {...}}}.
 */
public class ChessboardChunkGenerator extends ChunkGenerator {
    public static final MapCodec<ChessboardChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(i, i.stable(ChessboardChunkGenerator::new)));

    public static final int MIN_Y = -64;
    public static final int HEIGHT = 384;

    private volatile ChessboardTerrain terrain = new ChessboardTerrain(0L);
    private BlockState[] topLight, topDark, under;
    private BlockState stone, bedrock, water, abyss, poolBed;

    public ChessboardChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    private void states() {
        if (stone != null) return;
        topLight = new BlockState[]{ModBlocks.CHESS_GRASS_BLOCK.defaultBlockState(), ModBlocks.ROOK_STONE.defaultBlockState(),
                ModBlocks.IVORY_SAND.defaultBlockState(), ModBlocks.EBONY_MUD.defaultBlockState()};
        topDark = new BlockState[]{ModBlocks.CHESS_DIRT.defaultBlockState(), ModBlocks.ROOK_GRAVEL.defaultBlockState(),
                ModBlocks.IVORY_GRASS_BLOCK.defaultBlockState(), ModBlocks.EBONY_MOSS.defaultBlockState()};
        under = new BlockState[]{ModBlocks.CHESS_DIRT.defaultBlockState(), ModBlocks.ROOK_STONE.defaultBlockState(),
                ModBlocks.IVORY_SAND.defaultBlockState(), ModBlocks.EBONY_MUD.defaultBlockState()};
        poolBed = ModBlocks.EBONY_MUD.defaultBlockState();
        abyss = ModBlocks.INFECTED_STONE.defaultBlockState();
        water = Blocks.WATER.defaultBlockState();
        bedrock = Blocks.BEDROCK.defaultBlockState();
        stone = ModBlocks.CHESS_STONE.defaultBlockState();
    }

    public ChessboardTerrain terrain() {
        return terrain;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> lookup, RandomState randomState, long seed) {
        ChessboardTerrain t = new ChessboardTerrain(seed);
        this.terrain = t;
        if (biomeSource instanceof ChessboardBiomeSource s) s.setTerrain(t);
        return super.createState(lookup, randomState, seed);
    }

    private BlockState state(byte code, int biome, boolean light) {
        return switch (code) {
            case ChessboardTerrain.STONE -> stone;
            case ChessboardTerrain.TOP -> light ? topLight[biome] : topDark[biome];
            case ChessboardTerrain.UNDER -> under[biome];
            case ChessboardTerrain.BEDROCK -> bedrock;
            case ChessboardTerrain.WATER -> water;
            case ChessboardTerrain.ABYSS -> abyss;
            case ChessboardTerrain.POOL_BED -> poolBed;
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager,
                                                        ChunkAccess chunk) {
        states();
        ChessboardTerrain t = terrain;
        int minY = chunk.getMinY();
        int height = chunk.getHeight();
        byte[] col = new byte[height];
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        ChunkPos cp = chunk.getPos();
        LevelChunkSection[] sections = chunk.getSections();
        for (LevelChunkSection s : sections) s.acquire();
        try {
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int x = cp.getMinBlockX() + lx, z = cp.getMinBlockZ() + lz;
                    int cx = ChessboardTerrain.cellOf(x), cz = ChessboardTerrain.cellOf(z);
                    int biome = t.biome(cx, cz);
                    boolean light = ChessboardTerrain.light(cx, cz);
                    t.fillColumn(x, z, minY, col, true);
                    boolean surfDone = false, oceanDone = false;
                    for (int i = height - 1; i >= 0; i--) {
                        byte c = col[i];
                        if (c == ChessboardTerrain.AIR) continue;
                        BlockState st = state(c, biome, light);
                        int y = minY + i;
                        sections[chunk.getSectionIndex(y)].setBlockState(lx, y & 15, lz, st, false);
                        if (!surfDone) {
                            surface.update(lx, y, lz, st);
                            surfDone = true;
                        }
                        if (!oceanDone && Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(st)) {
                            ocean.update(lx, y, lz, st);
                            oceanDone = true;
                        }
                    }
                }
            }
        } finally {
            for (LevelChunkSection s : sections) s.release();
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
        states();
        int minY = heightAccessor.getMinY();
        byte[] col = new byte[heightAccessor.getHeight()];
        terrain.fillColumn(x, z, minY, col, false);
        int cx = ChessboardTerrain.cellOf(x), cz = ChessboardTerrain.cellOf(z);
        int biome = terrain.biome(cx, cz);
        boolean light = ChessboardTerrain.light(cx, cz);
        for (int i = col.length - 1; i >= 0; i--) {
            if (col[i] == ChessboardTerrain.AIR) continue;
            if (type.isOpaque().test(state(col[i], biome, light))) return minY + i + 1;
        }
        return minY;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
        states();
        int minY = heightAccessor.getMinY();
        byte[] col = new byte[heightAccessor.getHeight()];
        terrain.fillColumn(x, z, minY, col, true);
        int cx = ChessboardTerrain.cellOf(x), cz = ChessboardTerrain.cellOf(z);
        int biome = terrain.biome(cx, cz);
        boolean light = ChessboardTerrain.light(cx, cz);
        BlockState[] out = new BlockState[col.length];
        for (int i = 0; i < col.length; i++) out[i] = state(col[i], biome, light);
        return new NoiseColumn(minY, out);
    }

    @Override
    public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos pos) {
        int cx = ChessboardTerrain.cellOf(pos.getX()), cz = ChessboardTerrain.cellOf(pos.getZ());
        list.add("Chessboard cell " + cx + "," + cz + " h=" + terrain.height(cx, cz) + " kind=" + terrain.kind(cx, cz)
                + " biome=" + terrain.biome(cx, cz));
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
                             StructureManager structureManager, ChunkAccess chunk) {
        // caves come from the terrain's own 3D noise
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
        // surface blocks are placed by fillFromNoise
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos chunkPos = region.getCenter();
        Holder<Biome> biome = region.getBiome(chunkPos.getWorldPosition().atY(region.getMaxY()));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, biome, chunkPos, random);
    }

    /**
     * v7 Trian spawns (ARCHITECTURE.md section 43): while the realm is in its Trian, the natural spawner gets the Trian lists
     * ({@link com.thechesspeadoor.world.TrianLife#trianMobs}) instead of the biome's; structure spawn overrides (e.g. no
     * monsters inside a chess city) still win.
     */
    @Override
    public net.minecraft.util.random.WeightedList<net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData> getMobsAt(
            Holder<Biome> biome, StructureManager structureManager, net.minecraft.world.entity.MobCategory category, BlockPos pos) {
        var base = super.getMobsAt(biome, structureManager, category, pos);
        if (!com.thechesspeadoor.world.RealmClock.trianActive()) return base;
        if (base != biome.value().getMobSettings().getMobs(category)) return base; // a structure override applies
        return com.thechesspeadoor.world.TrianLife.trianMobs(category);
    }

    @Override
    public int getGenDepth() {
        return HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return 63;
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    /**
     * A safe arrival spot near (x, z) without generating anything: the centre of the nearest solid, non-pool cell
     * (spiral search over cells). Returns the column's surface (first air above the plateau), cell-aligned so that the
     * 8x8 portal platform covers exactly one cell. {@code null} if nothing found (never in practice).
     */
    public BlockPos safeCellSpot(int x, int z) {
        ChessboardTerrain t = terrain;
        int cx0 = ChessboardTerrain.cellOf(x), cz0 = ChessboardTerrain.cellOf(z);
        for (int r = 0; r <= 12; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int cx = cx0 + dx, cz = cz0 + dz;
                    if (t.kind(cx, cz) != ChessboardTerrain.NORMAL) continue;
                    // avoid cells whose neighbours are chasms (do not arrive at the brink)
                    boolean brink = false;
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        if (t.kind(cx + d[0], cz + d[1]) == ChessboardTerrain.CHASM) brink = true;
                    }
                    if (brink && r < 12) continue;
                    int island = t.islandTop(cx, cz);
                    int h = t.height(cx, cz);
                    if (island != ChessboardTerrain.NO_ISLAND && island - 8 - h < 5) continue;
                    return new BlockPos(cx * ChessboardTerrain.CELL + 3, h, cz * ChessboardTerrain.CELL + 3);
                }
            }
        }
        return null;
    }
}
