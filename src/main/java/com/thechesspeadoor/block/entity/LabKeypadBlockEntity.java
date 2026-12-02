package com.thechesspeadoor.block.entity;

import com.thechesspeadoor.lab.LabPuzzle;
import com.thechesspeadoor.lab.LabRiddles;
import com.thechesspeadoor.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Lab keypad state: the code (server only), solved flag and the alarm lockout. The staff keypad of a generated lab
 * also knows the lab origin and drives the lab's riddles ({@link LabRiddles}, server ticker).
 */
public class LabKeypadBlockEntity extends BlockEntity {
    public static final String DEFAULT_CODE = LabPuzzle.STAFF_CODE;
    public static final int LOCKOUT_TICKS = 200;

    private String code = DEFAULT_CODE;
    /** The staff-section keypad (its solution authorises the generator switch). */
    private boolean staff = true;
    private boolean solved;
    private long lockoutUntil;
    // ---- lab controller (staff keypad of a generated lab)
    @Nullable
    private BlockPos labOrigin;
    private boolean leverSolved;
    private boolean tourSolved;
    private int tourProgress;
    private int tourLast = -1;

    public LabKeypadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LAB_KEYPAD_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LabKeypadBlockEntity be) {
        if (be.labOrigin != null && level instanceof ServerLevel sl && (level.getGameTime() + pos.hashCode()) % 5 == 0) {
            LabRiddles.tick(sl, be);
        }
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
        setChanged();
    }

    public boolean isStaff() {
        return staff;
    }

    public void setStaff(boolean staff) {
        this.staff = staff;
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

    @Nullable
    public BlockPos getLabOrigin() {
        return labOrigin;
    }

    public void setLabOrigin(@Nullable BlockPos labOrigin) {
        this.labOrigin = labOrigin == null ? null : labOrigin.immutable();
        setChanged();
    }

    public boolean isLeverSolved() {
        return leverSolved;
    }

    public void setLeverSolved(boolean leverSolved) {
        this.leverSolved = leverSolved;
        setChanged();
    }

    public boolean isTourSolved() {
        return tourSolved;
    }

    public void setTourSolved(boolean tourSolved) {
        this.tourSolved = tourSolved;
        setChanged();
    }

    public int getTourProgress() {
        return tourProgress;
    }

    public int getTourLast() {
        return tourLast;
    }

    public void setTour(int progress, int last) {
        this.tourProgress = progress;
        this.tourLast = last;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Code", code);
        output.putBoolean("Staff", staff);
        output.putBoolean("Solved", solved);
        output.putLong("LockoutUntil", lockoutUntil);
        output.storeNullable("LabOrigin", BlockPos.CODEC, labOrigin);
        output.putBoolean("LeverSolved", leverSolved);
        output.putBoolean("TourSolved", tourSolved);
        output.putInt("TourProgress", tourProgress);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        code = input.getStringOr("Code", DEFAULT_CODE);
        staff = input.getBooleanOr("Staff", true);
        solved = input.getBooleanOr("Solved", false);
        lockoutUntil = input.getLongOr("LockoutUntil", 0L);
        labOrigin = input.read("LabOrigin", BlockPos.CODEC).orElse(null);
        leverSolved = input.getBooleanOr("LeverSolved", false);
        tourSolved = input.getBooleanOr("TourSolved", false);
        tourProgress = input.getIntOr("TourProgress", 0);
    }
}
