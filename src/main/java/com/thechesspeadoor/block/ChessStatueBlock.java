package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Petrified Chess Monster statue (night-7 secret ending). Stub: the Code side adds facing, shape,
 * pose transfer to/from the item (so it keeps its pose when mined and placed) and placement.
 * Rendered entirely by a BlockEntityRenderer (RenderShape.INVISIBLE).
 */
public class ChessStatueBlock extends BaseEntityBlock {
    public static final MapCodec<ChessStatueBlock> CODEC = simpleCodec(ChessStatueBlock::new);

    public ChessStatueBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChessStatueBlockEntity(pos, state);
    }
}
