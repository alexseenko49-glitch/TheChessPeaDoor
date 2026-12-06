package com.thechesspeadoor.infection;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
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
 * {@code thechesspeadoor:chess_crystal}: a rare chess crystal on the surface with the infected mine under it
 * (ARCHITECTURE.md section 24). One piece; {@link CrystalBuilder} places it chunk by chunk. Never on water.
 */
public class ChessCrystalStructure extends Structure {
    public static final MapCodec<ChessCrystalStructure> CODEC = simpleCodec(ChessCrystalStructure::new);
    public static final StructureType<ChessCrystalStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
            TheChessPeaDoor.id("chess_crystal"), () -> CODEC);
    public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
            TheChessPeaDoor.id("chess_crystal"), (StructurePieceType.ContextlessType) Piece::new);

    public ChessCrystalStructure(StructureSettings settings) {
        super(settings);
    }

    public static void init() {
        // class loading registers the structure and piece types
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        int top = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        int sea = ctx.chunkGenerator().getSeaLevel();
        if (top <= sea) return Optional.empty();
        if (top - CrystalBuilder.DEPTH < ctx.heightAccessor().getMinY() + 8) return Optional.empty();
        NoiseColumn column = ctx.chunkGenerator().getBaseColumn(x, z, ctx.heightAccessor(), ctx.randomState());
        if (!column.getBlock(top - 1).getFluidState().isEmpty()) return Optional.empty();
        // reject steep cliffs: the mine shaft must reach a sane surface too
        int shaft = ctx.chunkGenerator().getFirstOccupiedHeight(x + CrystalBuilder.RING, z - CrystalBuilder.RING + 2,
                Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        if (shaft <= sea || Math.abs(shaft - top) > 12) return Optional.empty();
        BlockPos center = new BlockPos(x, top - 1, z);
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new Piece(center))));
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    public static class Piece extends StructurePiece {
        private final BlockPos center;

        public Piece(BlockPos center) {
            super(PIECE, 0, CrystalBuilder.boundingBox(center));
            this.center = center;
        }

        public Piece(CompoundTag tag) {
            super(PIECE, tag);
            this.center = tag.read("CrystalCenter", BlockPos.CODEC).orElse(BlockPos.ZERO);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
            tag.store("CrystalCenter", BlockPos.CODEC, center);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            new CrystalBuilder(level, center, chunkBox, true).build();
        }
    }
}
