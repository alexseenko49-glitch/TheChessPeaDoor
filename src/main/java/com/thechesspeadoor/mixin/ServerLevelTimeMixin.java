package com.thechesspeadoor.mixin;

import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.RealmClock;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v6 Chess Realm time writes (ARCHITECTURE.md section 41): {@code setDayTime} ({@code /time set|add}) is mapped back
 * onto the realm clock instead of the (shared, read-only) derived level data, and the all-asleep skip in
 * {@code tick} goes night -> Trian / Trian -> day on the realm clock only. Other levels are untouched.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelTimeMixin {
    @Inject(method = "setDayTime", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$realmSetDayTime(long time, CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (self.dimension() == ChessRealm.REALM) {
            RealmClock.get(self).setTime(RealmClock.fromVanilla(time));
            RealmClock.syncAll(self);
            ci.cancel();
        }
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"))
    private void thechesspeadoor$realmSleepSkip(ServerLevel self, long time) {
        if (self.dimension() == ChessRealm.REALM) {
            RealmClock.onAllSlept(self);
        } else {
            self.setDayTime(time);
        }
    }
}
