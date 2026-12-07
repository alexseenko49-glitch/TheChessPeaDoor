package com.thechesspeadoor.client.sound;

import com.thechesspeadoor.client.RealmSkyState;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * v6 {@code music.trian}: loops (MUSIC category) while the local player is in the Chess Realm during the Trian, fades in
 * over 2 s and out over 5 s when the Trian ends or the player leaves. The boss / night-3 / brilliant tracks win;
 * vanilla background music is suppressed meanwhile ({@code MusicManagerMixin}).
 */
public final class TrianMusic {
    @Nullable
    private static Instance current;

    private TrianMusic() {}

    public static boolean isPlaying() {
        return current != null && !current.isStopped();
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            stopNow();
            return;
        }
        boolean want = RealmSkyState.inRealm && RealmSkyState.inTrian
                && !BossMusic.isPlaying() && !KocmocMusic.isPlaying() && !ExtremeBrilliantMusic.isPlaying();
        if (want) {
            if (current == null || current.isStopped()) {
                mc.getMusicManager().stopPlaying();
                current = new Instance();
                mc.getSoundManager().play(current);
            } else {
                current.fading = false;
            }
        } else if (current != null) {
            current.fading = true;
        }
        if (current != null && current.isStopped()) current = null;
    }

    public static void stopNow() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current = null;
        }
    }

    private static final class Instance extends AbstractTickableSoundInstance {
        boolean fading;

        Instance() {
            super(ModSounds.MUSIC_TRIAN, SoundSource.MUSIC, RandomSource.create());
            this.looping = true;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.05F;
        }

        @Override
        public void tick() {
            if (fading) {
                volume -= 1.0F / 100.0F;
                if (volume <= 0.0F) stop();
            } else if (volume < 1.0F) {
                volume = Math.min(1.0F, volume + 1.0F / 40.0F);
            }
        }
    }
}
