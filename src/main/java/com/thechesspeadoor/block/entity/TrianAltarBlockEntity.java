package com.thechesspeadoor.block.entity;

import com.thechesspeadoor.block.TrianAltarBlock;
import com.thechesspeadoor.entity.creature.TrigonEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.world.RealmClock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v7 Trian altar: once a second sets the altar's {@code lit} from the realm clock; during the Trian, every 5 s, calls
 * the Trigons within 32 blocks to gather around it.
 */
public class TrianAltarBlockEntity extends BlockEntity {
    public static final double GATHER_RANGE = 32.0;

    public TrianAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.TRIAN_ALTAR_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TrianAltarBlockEntity be) {
        long t = level.getGameTime() + pos.asLong();
        if (t % 20 != 0) return;
        boolean trian = RealmClock.isTrian(level);
        if (state.getValue(TrianAltarBlock.LIT) != trian) {
            level.setBlock(pos, state.setValue(TrianAltarBlock.LIT, trian), Block.UPDATE_ALL);
        }
        if (trian && t % 100 == 0) {
            for (TrigonEntity trigon : level.getEntitiesOfClass(TrigonEntity.class, new AABB(pos).inflate(GATHER_RANGE))) {
                trigon.setAltar(pos);
            }
        }
    }
}
