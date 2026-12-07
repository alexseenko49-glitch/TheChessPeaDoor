package com.thechesspeadoor.mixin;

import com.thechesspeadoor.extreme.ExtremeMode;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v5 Extreme Mode: beds never skip the night. */
@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {
    @Inject(method = {"areEnoughSleeping", "areEnoughDeepSleeping"}, at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$noNightSkip(CallbackInfoReturnable<Boolean> cir) {
        if (ExtremeMode.isOn()) cir.setReturnValue(false);
    }
}
