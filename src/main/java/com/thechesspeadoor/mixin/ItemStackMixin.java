package com.thechesspeadoor.mixin;

import com.thechesspeadoor.extreme.ExtremeMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** v5 Extreme Mode: tools/armor lose durability ×3 as fast (= durability ×0.33), after Unbreaking. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At(value = "STORE"), ordinal = 1)
    private int thechesspeadoor$extremeDurability(int damage) {
        return damage > 0 && ExtremeMode.isOn() ? Math.round(damage / ExtremeMode.DURABILITY_FACTOR) : damage;
    }
}
