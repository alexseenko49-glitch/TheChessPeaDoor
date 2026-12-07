package com.thechesspeadoor.mixin;

import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v3: a player carried by a Diamond Bird cannot dismount by sneaking (ARCHITECTURE.md section 22). */
@Mixin(Player.class)
public abstract class PlayerMixin {
    /** v5 Extreme Mode: block breaking ×0.6 (client-predicted too, from the synced flag). */
    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
    private void thechesspeadoor$extremeBreakSpeed(net.minecraft.world.level.block.state.BlockState state, CallbackInfoReturnable<Float> cir) {
        Player self = (Player) (Object) this;
        boolean on = self.level().isClientSide() ? com.thechesspeadoor.extreme.ExtremeMode.clientFlag
                : com.thechesspeadoor.extreme.ExtremeMode.isOn(self.level());
        if (on) cir.setReturnValue(cir.getReturnValue() * com.thechesspeadoor.extreme.ExtremeMode.BREAK_SPEED_FACTOR);
    }

    /** v5 Extreme Mode: hunger drains ×2. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float thechesspeadoor$extremeHunger(float amount) {
        Player self = (Player) (Object) this;
        return !self.level().isClientSide() && com.thechesspeadoor.extreme.ExtremeMode.isOn(self.level())
                ? amount * com.thechesspeadoor.extreme.ExtremeMode.EXHAUSTION_FACTOR : amount;
    }

    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$heldByBird(CallbackInfoReturnable<Boolean> cir) {
        if (((Player) (Object) this).getVehicle() instanceof DiamondBirdEntity) {
            cir.setReturnValue(false);
        }
    }
}
