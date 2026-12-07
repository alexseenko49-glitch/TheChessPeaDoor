package com.thechesspeadoor.mixin;

import com.thechesspeadoor.extreme.ExtremeMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * v5 Extreme Mode: no slow natural regeneration (the hunger-bar heal); healing only comes from the saturation boost
 * (full food bar with saturation) or potions.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @ModifyArg(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;heal(F)V", ordinal = 1))
    private float thechesspeadoor$noSlowRegen(float amount) {
        return ExtremeMode.isOn() ? 0.0F : amount;
    }
}
