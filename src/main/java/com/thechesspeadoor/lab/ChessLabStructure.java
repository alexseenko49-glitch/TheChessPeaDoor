package com.thechesspeadoor.lab;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.TheChessPeaDoor;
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

import java.util.Optional;

/**
 * {@code thechesspeadoor:chess_lab}: the abandoned 1992 chess lab, ~60x12x60 blocks about 20 blocks under the
 * surface with two ladder shafts up (entrance + emergency exit). One piece; {@link LabBuilder} places it chunk by chunk.
 */
public class ChessLabStructure extends Structure {
    public static final MapCodec<ChessLabStructure> CODEC = simpleCodec(ChessLabStructure::new);
    public static final StructureType<ChessLabStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
            TheChessPeaDoor.id("chess_lab"), () -> CODEC);
    public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
            TheChessPeaDoor.id("chess_lab"), (StructurePieceType.ContextlessType) Piece::new);
    /** How deep the lab floor lies under the lowest surface point of its footprint. */
    public static final int DEPTH = 22;

    public ChessLabStructure(StructureSettings settings) {
        super(settings);
    }

    public static void init() {
        // class loading registers the structure and piece types
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ();
        int lowest = Integer.MAX_VALUE;
        for (int[] o : new int[][]{{0, 0}, {LabLayout.SIZE - 1, 0}, {0, LabLayout.SIZE - 1}, {LabLayout.SIZE - 1, LabLayout.SIZE - 1},
                {LabLayout.SIZE / 2, LabLayout.SIZE / 2}}) {
            lowest = Math.min(lowest, height(ctx, x0 + o[0], z0 + o[1]));
        }
        int y = lowest - DEPTH;
        if (y < ctx.heightAccessor().getMinY() + 8) return Optional.empty();
        int seaLevel = ctx.chunkGenerator().getSeaLevel();
        int mainTop = height(ctx, x0 + LabLayout.MAIN_SHAFT.getX(), z0 + LabLayout.MAIN_SHAFT.getZ());
        int exitTop = height(ctx, x0 + LabLayout.EXIT_SHAFT.getX(), z0 + LabLayout.EXIT_SHAFT.getZ());
        // the shafts must not open under water
        if (mainTop < seaLevel || exitTop < seaLevel) return Optional.empty();
        BlockPos origin = new BlockPos(x0, y, z0);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new Piece(origin, mainTop, exitTop))));
    }

    private static int height(GenerationContext ctx, int x, int z) {
        return ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    /** The whole lab as one structure piece. */
    public static class Piece extends StructurePiece {
        private final BlockPos origin;
        private final int mainTop;
        private final int exitTop;

        public Piece(BlockPos origin, int mainTop, int exitTop) {
            super(PIECE, 0, LabBuilder.boundingBox(origin, mainTop, exitTop));
            this.origin = origin;
            this.mainTop = mainTop;
            this.exitTop = exitTop;
        }

        public Piece(CompoundTag tag) {
            super(PIECE, tag);
            this.origin = tag.read("LabOrigin", BlockPos.CODEC).orElse(BlockPos.ZERO);
            this.mainTop = tag.getIntOr("MainTop", origin.getY() + DEPTH);
            this.exitTop = tag.getIntOr("ExitTop", origin.getY() + DEPTH);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.store("LabOrigin", BlockPos.CODEC, origin);
            tag.putInt("MainTop", mainTop);
            tag.putInt("ExitTop", exitTop);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            new LabBuilder(level, origin, chunkBox, mainTop, exitTop).build();
        }
    }
}
