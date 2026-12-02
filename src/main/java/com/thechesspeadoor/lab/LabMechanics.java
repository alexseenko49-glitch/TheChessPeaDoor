package com.thechesspeadoor.lab;

import com.thechesspeadoor.block.GeneratorCoreBlock;
import com.thechesspeadoor.block.GeneratorSwitchBlock;
import com.thechesspeadoor.block.LabLampBlock;
import com.thechesspeadoor.block.entity.LabKeypadBlockEntity;
import com.thechesspeadoor.entity.companion.CompanionKnightEntity;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Server logic of the lab fixtures: the staff keypad (code check, alarm + lockout, door) and the generator
 * switch (shutdown: core off, blackout, chamber glass removed, knight freed). Server thread only.
 */
public final class LabMechanics {
    private LabMechanics() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.KeypadCode.TYPE, (payload, ctx) -> onKeypadCode(ctx.player(), payload));
    }

    // ------------------------------------------------------------------ keypad

    public static void openKeypad(ServerPlayer player, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof LabKeypadBlockEntity be)) return;
        long now = player.level().getGameTime();
        int locked = (int) Math.max(0L, be.getLockoutUntil() - now);
        if (ServerPlayNetworking.canSend(player, ModPayloads.KeypadOpen.TYPE)) {
            ServerPlayNetworking.send(player, new ModPayloads.KeypadOpen(pos, locked, be.isSolved()));
        }
    }

    public static void onKeypadCode(ServerPlayer player, ModPayloads.KeypadCode msg) {
        ServerLevel level = player.level();
        BlockPos pos = msg.pos();
        if (!level.isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 8.0 * 8.0) return;
        if (!(level.getBlockEntity(pos) instanceof LabKeypadBlockEntity be)) return;
        String code = msg.code() == null ? "" : msg.code().replaceAll("[^0-9]", "");
        if (code.length() > 8) code = code.substring(0, 8);
        long now = level.getGameTime();
        if (be.isSolved()) {
            reply(player, pos, ModPayloads.KeypadResult.ACCEPTED, 0);
            openDoors(level, pos);
            return;
        }
        if (now < be.getLockoutUntil()) {
            reply(player, pos, ModPayloads.KeypadResult.LOCKED, (int) (be.getLockoutUntil() - now));
            return;
        }
        if (code.equals(be.getCode())) {
            be.setSolved(true);
            level.playSound(null, pos, ModSounds.KEYPAD_SUCCESS, SoundSource.BLOCKS, 1.0F, 1.0F);
            openDoors(level, pos);
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.lab_keypad.granted")
                    .withStyle(ChatFormatting.GREEN), true);
            reply(player, pos, ModPayloads.KeypadResult.ACCEPTED, 0);
        } else {
            be.setLockoutUntil(now + LabKeypadBlockEntity.LOCKOUT_TICKS);
            level.playSound(null, pos, ModSounds.KEYPAD_ERROR, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.playSound(null, pos, ModSounds.LAB_ALARM, SoundSource.BLOCKS, 4.0F, 1.0F);
            alarmLights(level, pos);
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.lab_keypad.denied")
                    .withStyle(ChatFormatting.RED), true);
            reply(player, pos, ModPayloads.KeypadResult.WRONG, LabKeypadBlockEntity.LOCKOUT_TICKS);
        }
    }

    private static void reply(ServerPlayer player, BlockPos pos, int result, int locked) {
        if (ServerPlayNetworking.canSend(player, ModPayloads.KeypadResult.TYPE)) {
            ServerPlayNetworking.send(player, new ModPayloads.KeypadResult(pos, result, locked));
        }
    }

    /** Opens every (iron) door within 4 blocks of the keypad. */
    private static void openDoors(ServerLevel level, BlockPos keypad) {
        for (BlockPos p : BlockPos.betweenClosed(keypad.offset(-4, -2, -4), keypad.offset(4, 2, 4))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof DoorBlock door && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && !s.getValue(DoorBlock.OPEN)) {
                door.setOpen(null, level, s, p.immutable(), true);
            }
        }
    }

    /** The alarm: every lit lab lamp around flickers off for a moment. */
    private static void alarmLights(ServerLevel level, BlockPos center) {
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-12, -4, -12), center.offset(12, 6, 12))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.LAB_LAMP) && s.getValue(LabLampBlock.LIT)) {
                level.setBlock(p, s.setValue(LabLampBlock.LIT, false), Block.UPDATE_CLIENTS);
                level.scheduleTick(p.immutable(), ModBlocks.LAB_LAMP, 10 + level.getRandom().nextInt(30));
            }
        }
    }

    /** True if a solved lab keypad is loaded within {@code radius} blocks. */
    public static boolean isKeypadSolvedNear(ServerLevel level, BlockPos pos, int radius) {
        int r = SectionPos.blockToSectionCoord(radius) + 1;
        int cx = SectionPos.blockToSectionCoord(pos.getX()), cz = SectionPos.blockToSectionCoord(pos.getZ());
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof LabKeypadBlockEntity k && k.isStaff() && k.isSolved() && k.getBlockPos().closerThan(pos, radius)) return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ generator switch

    public static void pullSwitch(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.level();
        if (state.getValue(GeneratorSwitchBlock.POWERED)) {
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.generator_switch.off")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!isKeypadSolvedNear(level, pos, 96)) {
            level.playSound(null, pos, ModSounds.KEYPAD_ERROR, SoundSource.BLOCKS, 1.0F, 0.7F);
            player.displayClientMessage(Component.translatable("block.thechesspeadoor.generator_switch.locked")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        level.setBlock(pos, state.setValue(GeneratorSwitchBlock.POWERED, true), Block.UPDATE_ALL);
        shutdown(level, pos, player);
    }

    /** Generator off: cores inactive, lamps dark, the knight's chamber opens and the knight is freed. */
    public static void shutdown(ServerLevel level, BlockPos switchPos, ServerPlayer player) {
        level.playSound(null, switchPos, ModSounds.GENERATOR_SHUTDOWN, SoundSource.BLOCKS, 4.0F, 1.0F);
        for (BlockPos p : BlockPos.betweenClosed(switchPos.offset(-24, -8, -24), switchPos.offset(24, 12, 24))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.GENERATOR_CORE) && s.getValue(GeneratorCoreBlock.ACTIVE)) {
                level.setBlock(p, s.setValue(GeneratorCoreBlock.ACTIVE, false), Block.UPDATE_ALL);
            } else if (s.is(ModBlocks.LAB_LAMP) && s.getValue(LabLampBlock.LIT) && level.getRandom().nextInt(3) != 0) {
                level.setBlock(p, s.setValue(LabLampBlock.LIT, false), Block.UPDATE_CLIENTS);
            }
        }
        List<CompanionKnightEntity> knights = level.getEntitiesOfClass(CompanionKnightEntity.class,
                new AABB(switchPos).inflate(32.0), k -> k.isAlive() && k.getMood().isCaptive());
        for (CompanionKnightEntity knight : knights) {
            BlockPos min = knight.getChamberMin(), max = knight.getChamberMax();
            if (min != null && max != null) {
                for (BlockPos p : BlockPos.betweenClosed(min.offset(-1, -1, -1), max.offset(1, 1, 1))) {
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModBlocks.LAB_GLASS) || s.is(ModBlocks.CRACKED_LAB_GLASS)) {
                        level.destroyBlock(p, false);
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
            knight.free(player);
        }
        player.displayClientMessage(Component.translatable("block.thechesspeadoor.generator_switch.shutdown")
                .withStyle(ChatFormatting.AQUA), false);
    }
}
