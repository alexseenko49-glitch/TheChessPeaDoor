package com.thechesspeadoor.item;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Specials of the chess gear that need events: the knight armour full-set bonus (Jump Boost II and -50% fall
 * damage, checked every 10 ticks) and the King's pickaxe 3x3 mining while sneaking.
 */
public final class GearEvents {
    public static final Identifier KNIGHT_FALL_ID = TheChessPeaDoor.id("knight_set_fall");
    private static boolean breakingArea;

    private GearEvents() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(GearEvents::tick);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) afterBreak(sl, sp, pos, state);
        });
    }

    public static boolean wearsKnightSet(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.KNIGHT_HELMET)
                && p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.KNIGHT_CHESTPLATE)
                && p.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.KNIGHT_LEGGINGS)
                && p.getItemBySlot(EquipmentSlot.FEET).is(ModItems.KNIGHT_BOOTS);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean full = wearsKnightSet(p);
            AttributeInstance fall = p.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
            if (full) {
                MobEffectInstance jump = p.getEffect(MobEffects.JUMP_BOOST);
                if (jump == null || (jump.getAmplifier() <= 1 && jump.getDuration() < 30)) {
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 60, 1, true, false, true));
                }
                if (fall != null && fall.getModifier(KNIGHT_FALL_ID) == null) {
                    fall.addTransientModifier(new AttributeModifier(KNIGHT_FALL_ID, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else if (fall != null && fall.getModifier(KNIGHT_FALL_ID) != null) {
                fall.removeModifier(KNIGHT_FALL_ID);
            }
        }
    }

    /** King's pickaxe: while sneaking, also mines the 8 blocks around in the plane facing the player. */
    private static void afterBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        if (breakingArea || !player.isShiftKeyDown()) return;
        ItemStack tool = player.getMainHandItem();
        if (!tool.is(ModItems.KING_PICKAXE) || !tool.isCorrectToolForDrops(state)) return;
        float pitch = player.getXRot();
        Direction.Axis normal = Math.abs(pitch) > 50.0F ? Direction.Axis.Y : player.getDirection().getAxis();
        breakingArea = true;
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    BlockPos t = switch (normal) {
                        case Y -> pos.offset(a, 0, b);
                        case X -> pos.offset(0, a, b);
                        case Z -> pos.offset(a, b, 0);
                    };
                    BlockState ts = level.getBlockState(t);
                    if (ts.isAir() || ts.getDestroySpeed(level, t) < 0.0F || !tool.isCorrectToolForDrops(ts)) continue;
                    if (player.getMainHandItem().isEmpty() || !player.getMainHandItem().is(ModItems.KING_PICKAXE)) return;
                    if (!level.mayInteract(player, t)) continue;
                    player.gameMode.destroyBlock(t);
                }
            }
        } finally {
            breakingArea = false;
        }
    }

    @SuppressWarnings("unused")
    private static boolean sameLevel(Level a, Level b) {
        return a == b;
    }
}
