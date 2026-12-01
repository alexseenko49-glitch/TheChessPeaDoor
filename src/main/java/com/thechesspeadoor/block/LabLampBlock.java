package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Old ceiling panel light of the lab. {@code lit} = light 14. Lit lamps flicker now and then (random tick:
 * off for a few ticks, then back on). The generator shutdown switches the lamps around it off for good.
 */
public class LabLampBlock extends Block {
    public static final MapCodec<LabLampBlock> CODEC = simpleCodec(LabLampBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public LabLampBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(LIT);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT) && random.nextInt(6) == 0) {
            // flicker: dark for a moment, the scheduled tick turns it back on
            level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, 2 + random.nextInt(8));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_CLIENTS);
        }
    }
}
