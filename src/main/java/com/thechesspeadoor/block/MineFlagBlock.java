package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import com.thechesspeadoor.block.entity.MineFlagBlockEntity;
import com.thechesspeadoor.entity.army.ArmyData;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * v8 Mine flag (ARCHITECTURE.md §50): a short post with a pennant. {@link #FACING} = the placer's look direction; the
 * block entity stores the owner. One flag per owner (a new one replaces the old one, which drops). The owner's army
 * miners start their tunnels here, heading {@link #FACING}.
 */
public class MineFlagBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<MineFlagBlock> CODEC = simpleCodec(MineFlagBlock::new);
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 16.0, 12.0);

    public MineFlagBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MineFlagBlockEntity(pos, state); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel sl) || !(placer instanceof ServerPlayer player)) return;
        if (sl.getBlockEntity(pos) instanceof MineFlagBlockEntity be) be.setOwner(player.getUUID());
        ArmyData data = ArmyData.get(sl.getServer());
        ArmyData.Flag flag = new ArmyData.Flag(sl.dimension(), pos.immutable(), state.getValue(FACING));
        ArmyData.Flag old = data.setFlag(player.getUUID(), flag);
        if (old != null && !(old.dimension() == sl.dimension() && old.pos().equals(pos))) {
            ServerLevel ol = sl.getServer().getLevel(old.dimension());
            if (ol != null) {
                ol.getChunk(old.pos()); // loads it if needed so that the old flag drops
                if (ol.getBlockState(old.pos()).getBlock() instanceof MineFlagBlock) ol.destroyBlock(old.pos(), true);
            }
            data.setFlag(player.getUUID(), flag); // the old block's removal cleared nothing (different pos), but be safe
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.mine_flag.moved", pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.GOLD), true);
        } else {
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.mine_flag.placed", pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.GOLD), true);
        }
        sl.playSound(null, pos, ModSounds.MINE_FLAG_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
