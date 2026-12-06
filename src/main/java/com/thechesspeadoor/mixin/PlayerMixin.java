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
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$heldByBird(CallbackInfoReturnable<Boolean> cir) {
        if (((Player) (Object) this).getVehicle() instanceof DiamondBirdEntity) {
            cir.setReturnValue(false);
        }
    }
}
