package com.thechesspeadoor.item;

import com.thechesspeadoor.entity.army.BaseManager;
import com.thechesspeadoor.registry.ModComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * v7 raid trophy, v8 (ARCHITECTURE.md §51): right-click a block → the Base Command screen for that spot; right-click
 * one's own White King with a crown that has {@code crown_castle} → that castle becomes the owner's (handled by the
 * king). Crowns that know their castle have the enchantment glint.
 */
public class BlackCrownItem extends Item {
    public BlackCrownItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() == null) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) BaseManager.sendStatus(sp, ctx.getClickedPos().above(), true);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModComponents.CROWN_CASTLE) || super.isFoil(stack);
    }
}
