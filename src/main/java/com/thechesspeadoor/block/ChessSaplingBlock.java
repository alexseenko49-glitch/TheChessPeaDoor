package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v5 sapling of the realm woods (ARCHITECTURE.md section 34): a plain {@link SaplingBlock} (blockstate {@code stage=0|1})
 * that may also be planted on the realm's stony/sandy grounds ({@code #thechesspeadoor:chess_sapling_soil}: rook stone,
 * rook gravel, ivory sand, ebony mud...) besides {@code #minecraft:dirt}.
 */
public class ChessSaplingBlock extends SaplingBlock {
    public static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, TheChessPeaDoor.id("chess_sapling_soil"));
    public static final MapCodec<ChessSaplingBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            TreeGrower.CODEC.fieldOf("tree").forGetter(b -> b.treeGrower), propertiesCodec()).apply(i, ChessSaplingBlock::new));

    public ChessSaplingBlock(TreeGrower grower, Properties properties) {
        super(grower, properties);
    }

    @Override
    public MapCodec<? extends SaplingBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(SOIL) || super.mayPlaceOn(state, level, pos);
    }
}
