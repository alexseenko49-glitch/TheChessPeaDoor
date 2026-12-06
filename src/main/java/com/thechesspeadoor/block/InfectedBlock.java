package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v3 {@code infected_ground} / {@code infected_stone} (ARCHITECTURE.md section 24): the Chess Monster's infection.
 * Lethal to stand on (handled cheaply per entity by {@code com.thechesspeadoor.infection.Infection}, not per block);
 * this class only emits the violet {@code infection_spore} particles from exposed faces.
 */
public class InfectedBlock extends Block {
    public static final MapCodec<InfectedBlock> CODEC = simpleCodec(InfectedBlock::new);

    public InfectedBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) != 0) return;
        BlockPos above = pos.above();
        if (level.getBlockState(above).isSolidRender()) return;
        level.addParticle(ModParticles.INFECTION_SPORE, pos.getX() + random.nextDouble(), pos.getY() + 1.02,
                pos.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * 0.01, 0.015 + random.nextDouble() * 0.02,
                (random.nextDouble() - 0.5) * 0.01);
    }
}
