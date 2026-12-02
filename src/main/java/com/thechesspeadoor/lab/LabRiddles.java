package com.thechesspeadoor.lab;

import com.thechesspeadoor.block.entity.LabKeypadBlockEntity;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The two mechanical riddles of a generated lab, driven by its staff keypad's block-entity ticker (every 5 ticks,
 * only while a player is near):
 * <ul>
 *   <li>archive cabinet: the five levers must show 16 in binary ({@link LabPuzzle#LEVER_PATTERN});</li>
 *   <li>technicians' locker: step on the plates in knight moves b1-c3-e4-d2-b3-a5; any other plate resets.</li>
 * </ul>
 * Solving opens the hidden chest in the east wall (the two wall blocks in front of it vanish).
 */
public final class LabRiddles {
    private LabRiddles() {}

    public static void tick(ServerLevel level, LabKeypadBlockEntity controller) {
        BlockPos o = controller.getLabOrigin();
        if (o == null) return;
        BlockPos center = o.offset(LabLayout.SIZE / 2, 2, LabLayout.SIZE / 2);
        Player near = level.getNearestPlayer(center.getX(), center.getY(), center.getZ(), 48.0, false);
        if (near == null) return;
        if (!controller.isLeverSolved()) tickLevers(level, o, controller);
        if (!controller.isTourSolved()) tickTour(level, o, controller);
    }

    private static void tickLevers(ServerLevel level, BlockPos o, LabKeypadBlockEntity c) {
        boolean[] want = LabPuzzle.LEVER_PATTERN;
        for (int i = 0; i < LabLayout.LEVERS.size(); i++) {
            BlockPos p = o.offset(LabLayout.LEVERS.get(i));
            if (!level.isLoaded(p)) return;
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof LeverBlock)) return; // the riddle was dismantled
            if (s.getValue(LeverBlock.POWERED) != want[i]) return;
        }
        c.setLeverSolved(true);
        openCabinet(level, o.offset(LabLayout.CABINET_CHEST));
    }

    private static void tickTour(ServerLevel level, BlockPos o, LabKeypadBlockEntity c) {
        String[] path = LabPuzzle.KNIGHT_PATH;
        // which plate (index in path, or -2 for a decoy) is pressed right now?
        int pressed = -1;
        for (int i = 0; i < path.length; i++) {
            if (isPressed(level, o.offset(LabLayout.gridSquare(path[i])))) {
                if (i != c.getTourLast()) {
                    pressed = i;
                    break;
                }
            }
        }
        for (String d : LabPuzzle.KNIGHT_DECOYS) {
            if (isPressed(level, o.offset(LabLayout.gridSquare(d)))) {
                pressed = -2;
                break;
            }
        }
        if (pressed == -1) return;
        int progress = c.getTourProgress();
        BlockPos sound = o.offset(LabLayout.gridSquare("c3"));
        if (pressed >= 0 && pressed == progress) {
            progress++;
            level.playSound(null, sound, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 0.6F + progress * 0.15F);
            if (progress >= path.length) {
                c.setTour(progress, pressed);
                c.setTourSolved(true);
                openCabinet(level, o.offset(LabLayout.LOCKER_CHEST));
                return;
            }
            c.setTour(progress, pressed);
        } else if (pressed == -2) {
            if (progress != 0) level.playSound(null, sound, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
            c.setTour(0, -2);
        } else {
            // a path plate out of order: start again (from it, if it is the first one)
            level.playSound(null, sound, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
            c.setTour(pressed == 0 ? 1 : 0, pressed);
        }
    }

    private static boolean isPressed(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof PressurePlateBlock && s.getValue(PressurePlateBlock.POWERED);
    }

    /** Removes the two wall blocks in front of a hidden chest. */
    private static void openCabinet(ServerLevel level, BlockPos chest) {
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = chest.offset(-1, dy, 0);
            if (level.getBlockState(p).is(ModBlocks.LAB_WALL)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.playSound(null, chest, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0F, 0.6F);
        level.playSound(null, chest, ModSounds.KEYPAD_SUCCESS, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.POOF, chest.getX() - 0.5, chest.getY() + 1.0, chest.getZ() + 0.5, 20, 0.3, 0.6, 0.3, 0.02);
    }
}
