package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The glowing energy core of the lab generator ({@code active} = running, light 15, humming). */
public class GeneratorCoreBlock extends Block {
    public static final MapCodec<GeneratorCoreBlock> CODEC = simpleCodec(GeneratorCoreBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public GeneratorCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;
        if (random.nextInt(4) == 0) {
            level.addParticle(ModParticles.VOID_MOTE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0.0, 0.02, 0.0);
        }
        if (random.nextInt(30) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ModSounds.GENERATOR_HUM, SoundSource.BLOCKS,
                    0.8F, 0.9F + random.nextFloat() * 0.2F, false);
        }
    }
}
