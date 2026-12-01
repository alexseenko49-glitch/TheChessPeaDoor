package com.thechesspeadoor.block.entity;

import com.thechesspeadoor.entity.MonsterPhase;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The petrified Chess Monster. Stores the exact pose it froze in.
 * RENDER CONTRACT: {@link #getPose()}, {@link #getPoseTime()}, {@link #getHunch()}, {@link #getYaw()}.
 * The renderer draws ChessMonsterModel posed with (pose, poseTime) using the stone texture, never animating.
 */
public class ChessStatueBlockEntity extends BlockEntity {
    private MonsterPhase pose = MonsterPhase.PETRIFYING;
    private float poseTime = 60.0F;
    private float hunch;
    private float yaw;
    private float headPitch;

    public ChessStatueBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CHESS_STATUE_BLOCK_ENTITY, pos, state);
    }

    public MonsterPhase getPose() { return pose; }
    public float getPoseTime() { return poseTime; }
    public float getHunch() { return hunch; }
    /** Body yaw in degrees (world space). */
    public float getYaw() { return yaw; }
    public float getHeadPitch() { return headPitch; }

    public void setPose(MonsterPhase pose, float poseTime, float hunch, float yaw, float headPitch) {
        this.pose = pose;
        this.poseTime = poseTime;
        this.hunch = hunch;
        this.yaw = yaw;
        this.headPitch = headPitch;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putByte("Pose", (byte) pose.ordinal());
        output.putFloat("PoseTime", poseTime);
        output.putFloat("Hunch", hunch);
        output.putFloat("Yaw", yaw);
        output.putFloat("HeadPitch", headPitch);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        pose = MonsterPhase.byId(input.getByteOr("Pose", (byte) MonsterPhase.PETRIFYING.ordinal()));
        poseTime = input.getFloatOr("PoseTime", 60.0F);
        hunch = input.getFloatOr("Hunch", 0.0F);
        yaw = input.getFloatOr("Yaw", 0.0F);
        headPitch = input.getFloatOr("HeadPitch", 0.0F);
    }
}
