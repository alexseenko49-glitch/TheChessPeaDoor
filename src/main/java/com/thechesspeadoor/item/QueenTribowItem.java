package com.thechesspeadoor.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Queen's tribow: a bow that fires three arrows in a spread (-10, 0, +10 degrees) for the price of one arrow.
 * The two extra arrows cannot be picked up.
 */
public class QueenTribowItem extends BowItem {
    public static final float SPREAD_DEGREES = 10.0F;

    public QueenTribowItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean releaseUsing(ItemStack bow, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player)) return false;
        ItemStack ammo = player.getProjectile(bow);
        if (ammo.isEmpty()) return false;
        float power = getPowerForTime(getUseDuration(bow, entity) - remaining);
        if (power < 0.1) return false;
        List<ItemStack> drawn = draw(bow, ammo, player);
        if (drawn.isEmpty()) return false;
        List<ItemStack> arrows = new ArrayList<>(3);
        ItemStack main = drawn.get(0);
        arrows.add(main);
        for (int i = 0; i < 2; i++) {
            ItemStack extra = main.copyWithCount(1);
            extra.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
            arrows.add(extra);
        }
        if (level instanceof ServerLevel sl) {
            shoot(sl, player, player.getUsedItemHand(), bow, arrows, power * 3.0F, 1.0F, power == 1.0F, null);
            bow.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
        player.awardStat(Stats.ITEM_USED.get(this));
        return true;
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle,
                                   @Nullable LivingEntity target) {
        float yawOffset = index == 0 ? 0.0F : (index == 1 ? -SPREAD_DEGREES : SPREAD_DEGREES);
        projectile.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + yawOffset, 0.0F, velocity, inaccuracy);
    }

    @Override
    protected int getDurabilityUse(ItemStack stack) {
        // three arrows wear the bow like one shot
        return 0;
    }
}
