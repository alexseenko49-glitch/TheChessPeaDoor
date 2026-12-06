package com.thechesspeadoor.item;

import com.thechesspeadoor.entity.creature.ChessSpiderEntity;
import com.thechesspeadoor.entity.projectile.CannonShotEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v3 Chess Cannon (ARCHITECTURE.md section 24): right-click fires a bright {@link CannonShotEntity} (cooldown 1.5 s,
 * 1 durability). The flash alone scares Chess Spiders within 16 blocks.
 */
public class ChessCannonItem extends Item {
    public static final int COOLDOWN_TICKS = 30;
    public static final float SHOT_SPEED = 2.2F;
    public static final double SCARE_RADIUS = 16.0;

    public ChessCannonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel sl) {
            CannonShotEntity shot = new CannonShotEntity(sl, player);
            shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, SHOT_SPEED, 0.2F);
            sl.addFreshEntity(shot);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CANNON_FIRE, SoundSource.PLAYERS, 1.2F,
                    0.9F + sl.random.nextFloat() * 0.2F);
            Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.8));
            sl.sendParticles(ModParticles.CANNON_LIGHT, muzzle.x, muzzle.y - 0.1, muzzle.z, 12, 0.15, 0.15, 0.15, 0.05);
            scareSpiders(sl, player.position(), SCARE_RADIUS);
            player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
            stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }

    /** Every Chess Spider within {@code radius} of {@code from} flees from the light. */
    public static void scareSpiders(ServerLevel level, Vec3 from, double radius) {
        for (ChessSpiderEntity spider : level.getEntitiesOfClass(ChessSpiderEntity.class, new AABB(from, from).inflate(radius),
                s -> s.isAlive() && s.distanceToSqr(from) <= radius * radius)) {
            spider.scare(from);
        }
    }
}
