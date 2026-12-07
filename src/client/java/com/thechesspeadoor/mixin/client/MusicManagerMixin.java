package com.thechesspeadoor.mixin.client;

import com.thechesspeadoor.client.sound.KocmocMusic;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla background music stays silent while the night-3 track plays. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void thechesspeadoor$suppressDuringKocmoc(CallbackInfo ci) {
        if (KocmocMusic.isPlaying() || com.thechesspeadoor.client.sound.ExtremeBrilliantMusic.isPlaying()
                || com.thechesspeadoor.client.sound.BossMusic.isPlaying()
                || com.thechesspeadoor.client.sound.TrianMusic.isPlaying()) {
            ci.cancel();
        }
    }
}
