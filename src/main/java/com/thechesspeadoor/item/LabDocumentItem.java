package com.thechesspeadoor.item;

import com.thechesspeadoor.registry.ModComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A readable lab document: right-click opens it like a written book (pages are translated client side). */
public class LabDocumentItem extends Item {
    public LabDocumentItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(DataComponents.WRITTEN_BOOK_CONTENT)) {
            LabDocuments.apply(stack, stack.getOrDefault(ModComponents.LAB_DOCUMENT, LabDocuments.PROJECT_HISTORY));
        }
        if (player instanceof ServerPlayer sp) {
            sp.openItemGui(stack, hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }
}
