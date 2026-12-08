package com.thechesspeadoor.block.entity;

import com.thechesspeadoor.entity.army.ArmyData;
import com.thechesspeadoor.registry.ModBlocks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/** v8 mine flag block entity (§50): the owner's UUID. Removing the block unregisters the owner's flag. */
public class MineFlagBlockEntity extends BlockEntity {
    @Nullable
    private UUID owner;

    public MineFlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MINE_FLAG_BLOCK_ENTITY, pos, state);
    }

    @Nullable
    public UUID getOwner() { return owner; }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.storeNullable("Owner", UUIDUtil.CODEC, owner);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("Owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (owner != null && level instanceof ServerLevel sl) ArmyData.get(sl.getServer()).clearFlag(owner, sl.dimension(), pos);
    }
}
