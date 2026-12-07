package com.thechesspeadoor.item;

import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v5 Extreme Mode flint knife «Каменный ножик» (ARCHITECTURE.md section 37): using it on a log (or breaking a log while
 * holding it) scrapes off {@code wood_chips} (1-2, 25 % nothing) and costs 1 durability (12; ×0.33 in Extreme Mode).
 */
public class FlintKnifeItem extends Item {
    public static final float NOTHING_CHANCE = 0.25F;

    public FlintKnifeItem(Properties properties) {
        super(properties);
    }

    /** Chips from one scrape: 1-2, or none (25 %). */
    public static ItemStack rollChips(RandomSource random) {
        if (random.nextFloat() < NOTHING_CHANCE) return ItemStack.EMPTY;
        return new ItemStack(ModItems.WOOD_CHIPS, 1 + random.nextInt(2));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.LOGS)) return InteractionResult.PASS;
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        if (level instanceof ServerLevel sl) {
            ItemStack chips = rollChips(sl.getRandom());
            if (!chips.isEmpty()) Block.popResourceFromFace(sl, pos, ctx.getClickedFace(), chips);
            sl.playSound(null, pos, ModSounds.KNIFE_SCRAPE, SoundSource.PLAYERS, 1.0F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
            sl.levelEvent(2001, pos, Block.getId(state));
            if (player != null) {
                stack.hurtAndBreak(1, player, ctx.getHand());
                player.getCooldowns().addCooldown(stack, 10);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
