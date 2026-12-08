package com.thechesspeadoor.item;

import com.thechesspeadoor.registry.ModComponents;
import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.structure.RealmStructures;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * v7 {@code trian_compass} (ARCHITECTURE.md section 43): in the Chess Realm, use switches between the nearest
 * {@code chess_city} and the nearest {@code black_castle} and points the needle there. The target is stored in the
 * vanilla {@code minecraft:lodestone_tracker} component (untracked), so the item model can use the vanilla
 * {@code minecraft:compass} property with {@code "target": "lodestone"}; the mode in {@code thechesspeadoor:compass_target}.
 */
public class TrianCompassItem extends Item {
    public static final int CITY = 0, CASTLE = 1;
    /** Search radius in blocks. */
    public static final int SEARCH_BLOCKS = 3000;

    public TrianCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.LODESTONE_TRACKER);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!ChessRealm.isRealm(sl)) {
            player.displayClientMessage(Component.translatable("item.thechesspeadoor.trian_compass.no_realm").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        Integer cur = stack.get(ModComponents.COMPASS_TARGET);
        int mode = cur == null ? CITY : (cur + 1) % 2;
        stack.set(ModComponents.COMPASS_TARGET, mode);
        RealmStructures.Kind kind = mode == CITY ? RealmStructures.Kind.CHESS_CITY : RealmStructures.Kind.BLACK_CASTLE;
        BlockPos found = RealmStructures.locate(sl, kind.compassTag(), player.blockPosition(), SEARCH_BLOCKS);
        Component name = Component.translatable(kind.translationKey());
        if (found == null) {
            stack.remove(DataComponents.LODESTONE_TRACKER);
            player.displayClientMessage(Component.translatable("item.thechesspeadoor.trian_compass.none", name).withStyle(ChatFormatting.RED), true);
        } else {
            stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(sl.dimension(), found)), false));
            int dist = (int) Math.sqrt(found.distToCenterSqr(player.getX(), found.getY(), player.getZ()));
            player.displayClientMessage(Component.translatable("item.thechesspeadoor.trian_compass.target", name, dist)
                    .withStyle(ChatFormatting.GREEN), true);
        }
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 0.8F, 1.4F);
        return InteractionResult.SUCCESS;
    }
}
