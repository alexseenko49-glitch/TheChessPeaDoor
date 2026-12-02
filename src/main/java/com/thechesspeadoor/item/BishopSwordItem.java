package com.thechesspeadoor.item;

import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Bishop's sword: 8 attack damage; right-click = a short diagonal dash (~6 blocks) like the bishop moves:
 * forward-right, or forward-left while sneaking. Cooldown 3 s.
 */
public class BishopSwordItem extends Item {
    public static final int DASH_COOLDOWN_TICKS = 60;
    /** Initial horizontal speed (blocks/tick) of the dash; ~6 blocks with the short hop. */
    public static final double DASH_SPEED = 1.15;

    public BishopSwordItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel sl) {
            float yaw = player.getYRot() + (player.isShiftKeyDown() ? -45.0F : 45.0F);
            Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
            player.setDeltaMovement(dir.x * DASH_SPEED, 0.32, dir.z * DASH_SPEED);
            player.hurtMarked = true;
            player.resetFallDistance();
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.PIECE_DASH, SoundSource.PLAYERS, 0.8F, 1.3F);
            sl.sendParticles(ModParticles.VOID_MOTE, player.getX(), player.getY() + 0.8, player.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
            player.getCooldowns().addCooldown(stack, DASH_COOLDOWN_TICKS);
            stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }
}
