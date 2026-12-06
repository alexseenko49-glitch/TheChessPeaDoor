package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * v3 {@code chess_crystal_core} (ARCHITECTURE.md section 24): the heart of a chess crystal. Its block entity drives
 * the budgeted spread of the infection; several Chess Cannon hits destroy it.
 */
public class ChessCrystalCoreBlock extends BaseEntityBlock {
    public static final MapCodec<ChessCrystalCoreBlock> CODEC = simpleCodec(ChessCrystalCoreBlock::new);

    public ChessCrystalCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChessCrystalCoreBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide()
                ? createTickerHelper(type, ModBlocks.CHESS_CRYSTAL_CORE_BLOCK_ENTITY, ChessCrystalCoreBlockEntity::clientTick)
                : createTickerHelper(type, ModBlocks.CHESS_CRYSTAL_CORE_BLOCK_ENTITY, ChessCrystalCoreBlockEntity::serverTick);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2.0, r = 0.8 + random.nextDouble() * 1.2;
            level.addParticle(ModParticles.INFECTION_SPORE, pos.getX() + 0.5 + Math.cos(a) * r, pos.getY() + random.nextDouble() * 2.0,
                    pos.getZ() + 0.5 + Math.sin(a) * r, -Math.cos(a) * 0.03, 0.02, -Math.sin(a) * 0.03);
        }
    }
}
