package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Old computer terminal with a green CRT screen. Right-click prints one of the old system log lines
 * (the same terminal always starts with the same line and then pages through the log).
 */
public class LabConsoleBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<LabConsoleBlock> CODEC = simpleCodec(LabConsoleBlock::new);
    public static final int LOG_LINES = 10;

    public LabConsoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        int start = Math.floorMod((int) (pos.asLong() ^ (pos.asLong() >>> 21)), LOG_LINES);
        int page = Math.floorMod(start + (int) (level.getGameTime() / 40L), LOG_LINES);
        player.displayClientMessage(Component.literal("> ").append(Component.translatable("block.thechesspeadoor.lab_console.log." + page))
                .withStyle(ChatFormatting.GREEN), false);
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4F, 1.8F);
        return InteractionResult.SUCCESS_SERVER;
    }
}
