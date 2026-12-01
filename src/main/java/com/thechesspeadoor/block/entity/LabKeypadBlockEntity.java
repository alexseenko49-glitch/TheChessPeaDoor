package com.thechesspeadoor.block.entity;

import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Lab keypad state: the code (server only), solved flag and the alarm lockout. */
public class LabKeypadBlockEntity extends BlockEntity {
    public static final String DEFAULT_CODE = "4941";
    public static final int LOCKOUT_TICKS = 200;

    private String code = DEFAULT_CODE;
    private boolean solved;
    private long lockoutUntil;

    public LabKeypadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LAB_KEYPAD_BLOCK_ENTITY, pos, state);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
        setChanged();
    }

    public boolean isSolved() {
        return solved;
    }

    public void setSolved(boolean solved) {
        this.solved = solved;
        setChanged();
    }

    public long getLockoutUntil() {
        return lockoutUntil;
    }

    public void setLockoutUntil(long lockoutUntil) {
        this.lockoutUntil = lockoutUntil;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Code", code);
        output.putBoolean("Solved", solved);
        output.putLong("LockoutUntil", lockoutUntil);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        code = input.getStringOr("Code", DEFAULT_CODE);
        solved = input.getBooleanOr("Solved", false);
        lockoutUntil = input.getLongOr("LockoutUntil", 0L);
    }
}
