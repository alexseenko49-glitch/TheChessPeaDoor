package com.thechesspeadoor.block;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v9 §62 country flag ({@code thechesspeadoor:country_flag}): a tall flag pole on a plinth placed at the centre of every
 * country's structure. CONTRACT: property {@link #OWNER} = white (the player's army) | black (castles, outposts) |
 * grey (villages).
 */
public class CountryFlagBlock extends Block {
    public enum Owner implements StringRepresentable {
        WHITE, BLACK, GREY;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final MapCodec<CountryFlagBlock> CODEC = simpleCodec(CountryFlagBlock::new);
    public static final EnumProperty<Owner> OWNER = EnumProperty.create("owner", Owner.class);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0), Block.box(4.0, 0.0, 4.0, 12.0, 2.0, 12.0));

    public CountryFlagBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(OWNER, Owner.WHITE));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OWNER);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
}
