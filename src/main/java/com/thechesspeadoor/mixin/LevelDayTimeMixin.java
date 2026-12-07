package com.thechesspeadoor.mixin;

import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.RealmClock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * v6 the server-side Chess Realm level reports its own clock mapped to vanilla time of day (ARCHITECTURE.md section 41).
 * Everything reads the time through here: timelines / environment attributes (sky light, {@code isDarkOutside}),
 * spawning, beds, loot time checks and the vanilla {@code ClientboundSetTimePacket}.
 */
@Mixin(Level.class)
public abstract class LevelDayTimeMixin {
    @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$realmDayTime(CallbackInfoReturnable<Long> cir) {
        if ((Object) this instanceof ServerLevel level && level.dimension() == ChessRealm.REALM) {
            cir.setReturnValue(RealmClock.get(level).vanillaTime());
        }
    }
}
