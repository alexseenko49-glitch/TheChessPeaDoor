package com.thechesspeadoor.mixin.client.render;

import com.thechesspeadoor.client.render.sky.TrianSky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v6 Trian (§41): pale-mint fog / horizon / clear colour in the Chess Realm during Trian (air only, not water/lava). */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class AtmosphericFogEnvironmentMixin {
    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void thechesspeadoor$trianFog(ClientLevel level, Camera camera, int renderDistance, float partialTick,
                                         CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(TrianSky.tintFog(level, cir.getReturnValue()));
    }
}
