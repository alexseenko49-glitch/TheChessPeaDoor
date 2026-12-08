package com.thechesspeadoor.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.world.gen.ChessboardChunkGenerator;
import com.thechesspeadoor.world.gen.ChessboardTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

import java.util.Arrays;
import java.util.Optional;

/**
 * v7 {@code thechesspeadoor:realm_structure}: the five programmatic Chess Realm structures (ARCHITECTURE.md section 42/45),
 * JSON {@code {"type": "thechesspeadoor:realm_structure", "kind": "black_castle", ...}}. One piece per structure;
 * {@link RealmBuilder} places it chunk by chunk (and unclipped for {@code /chesspeadoor place}).
 */
public class RealmStructure extends Structure {
    public static final Codec<RealmStructures.Kind> KIND_CODEC = Codec.STRING.comapFlatMap(s -> {
        RealmStructures.Kind k = RealmStructures.Kind.byId(s);
        return k == null ? DataResult.error(() -> "Unknown realm structure kind " + s) : DataResult.success(k);
    }, RealmStructures.Kind::id);

    public static final MapCodec<RealmStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            KIND_CODEC.fieldOf("kind").forGetter(s -> s.kind)
    ).apply(i, RealmStructure::new));

    public static final StructureType<RealmStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
            TheChessPeaDoor.id("realm_structure"), () -> CODEC);
    public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
            TheChessPeaDoor.id("realm_structure"), (StructurePieceType.ContextlessType) Piece::new);

    /** Crypt floor depth under the lowest surface point of its footprint. */
    public static final int CRYPT_DEPTH = 16;

    private final RealmStructures.Kind kind;

    public RealmStructure(StructureSettings settings, RealmStructures.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    public static void init() {
        // class loading registers the type
    }

    public RealmStructures.Kind kind() {
        return kind;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ();
        Ground g = ground(ctx.chunkGenerator(), ctx, x0, z0, kind);
        if (g == null) return Optional.empty();
        int seaLevel = ctx.chunkGenerator().getSeaLevel();
        int floor;
        int entranceTop = g.max;
        if (kind.underground) {
            floor = g.min - CRYPT_DEPTH;
            if (floor < ctx.heightAccessor().getMinY() + 10) return Optional.empty();
            entranceTop = surface(ctx, x0 + RealmBuilder.CRYPT_SHAFT_X, z0 + RealmBuilder.CRYPT_SHAFT_Z);
            if (entranceTop < seaLevel) return Optional.empty();
        } else {
            if (g.max - g.min > maxSlope(kind) || g.median < seaLevel - 2) return Optional.empty();
            if (g.chasms > maxChasms(kind)) return Optional.empty();
            floor = g.median - 1;
        }
        BlockPos origin = new BlockPos(x0, floor, z0);
        int clearTop = Math.max(0, g.max - floor) + 3;
        long seed = ctx.random().nextLong();
        int top = entranceTop;
        return Optional.of(new GenerationStub(origin, b -> b.addPiece(new Piece(kind, origin, clearTop, top, seed))));
    }

    private static int maxSlope(RealmStructures.Kind kind) {
        return switch (kind) {
            case TRIAN_SHRINE, BLACK_OUTPOST -> 14;
            case CHESS_CITY -> 14;
            default -> 22;
        };
    }

    private static int maxChasms(RealmStructures.Kind kind) {
        return switch (kind) {
            case CHESS_CITY, BLACK_CASTLE -> 3;
            default -> 0;
        };
    }

    private static int surface(GenerationContext ctx, int x, int z) {
        return ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
    }

    /** Footprint height statistics (cell heights of the chessboard terrain, ignoring floating islands). */
    record Ground(int min, int max, int median, int chasms) {}

    static Ground ground(ChunkGenerator gen, GenerationContext ctx, int x0, int z0, RealmStructures.Kind kind) {
        int sx = kind.sizeX, sz = kind.sizeZ;
        if (gen instanceof ChessboardChunkGenerator cg) {
            ChessboardTerrain t = cg.terrain();
            int cx0 = ChessboardTerrain.cellOf(x0), cz0 = ChessboardTerrain.cellOf(z0);
            int cx1 = ChessboardTerrain.cellOf(x0 + sx - 1), cz1 = ChessboardTerrain.cellOf(z0 + sz - 1);
            int n = (cx1 - cx0 + 1) * (cz1 - cz0 + 1);
            int[] hs = new int[n];
            int i = 0, chasms = 0;
            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    if (t.kind(cx, cz) == ChessboardTerrain.CHASM) chasms++;
                    hs[i++] = t.height(cx, cz);
                }
            }
            Arrays.sort(hs);
            return new Ground(hs[0], hs[n - 1], hs[n / 2], chasms);
        }
        if (ctx == null) return null;
        int[] hs = new int[9];
        int i = 0;
        for (int a = 0; a <= 2; a++) {
            for (int b = 0; b <= 2; b++) {
                hs[i++] = surface(ctx, x0 + a * (sx - 1) / 2, z0 + b * (sz - 1) / 2);
            }
        }
        Arrays.sort(hs);
        return new Ground(hs[0], hs[8], hs[4], 0);
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    /** The whole structure as one piece. */
    public static class Piece extends StructurePiece {
        private final RealmStructures.Kind kind;
        private final BlockPos origin;
        private final int clearTop;
        private final int entranceTop;
        private final long seed;

        public Piece(RealmStructures.Kind kind, BlockPos origin, int clearTop, int entranceTop, long seed) {
            super(PIECE, 0, RealmBuilder.boundingBox(kind, origin, clearTop, entranceTop));
            this.kind = kind;
            this.origin = origin;
            this.clearTop = clearTop;
            this.entranceTop = entranceTop;
            this.seed = seed;
        }

        public BlockPos origin() { return origin; }

        public RealmStructures.Kind kind() { return kind; }

        public Piece(CompoundTag tag) {
            super(PIECE, tag);
            RealmStructures.Kind k = RealmStructures.Kind.byId(tag.getStringOr("Kind", "black_outpost"));
            this.kind = k == null ? RealmStructures.Kind.BLACK_OUTPOST : k;
            this.origin = tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
            this.clearTop = tag.getIntOr("ClearTop", 8);
            this.entranceTop = tag.getIntOr("EntranceTop", origin.getY() + CRYPT_DEPTH);
            this.seed = tag.getLongOr("Seed", 0L);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.putString("Kind", kind.id());
            tag.store("Origin", BlockPos.CODEC, origin);
            tag.putInt("ClearTop", clearTop);
            tag.putInt("EntranceTop", entranceTop);
            tag.putLong("Seed", seed);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            new RealmBuilder(level, kind, origin, chunkBox, clearTop, entranceTop, seed).build();
        }
    }
}
