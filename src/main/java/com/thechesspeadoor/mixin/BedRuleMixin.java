package com.thechesspeadoor.mixin;

import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.RealmClock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v6 in the Chess Realm a "when_dark" bed works at night AND during the Trian (whose mapped vanilla time is the
 * brightening dawn), never by day (ARCHITECTURE.md section 41).
 */
@Mixin(BedRule.class)
public abstract class BedRuleMixin {
    @Inject(method = "canSleep(Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$realmSleep(Level level, CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof ServerLevel server && server.dimension() == ChessRealm.REALM
                && ((BedRule) (Object) this).canSleep() == BedRule.Rule.WHEN_DARK) {
            cir.setReturnValue(RealmClock.get(server).phase() != RealmClock.Phase.DAY);
        }
    }
}
