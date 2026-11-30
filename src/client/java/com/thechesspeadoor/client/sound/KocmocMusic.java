package com.thechesspeadoor.client.sound;

import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * Night-3 track: non-positional, RECORDS category, with fade-out. While it plays, vanilla music is
 * suppressed ({@code MusicManagerMixin}).
 */
public final class KocmocMusic {
    @Nullable
    private static Instance current;

    private KocmocMusic() {}

    public static boolean isPlaying() {
        return current != null && !current.isStopped();
    }

    public static void play() {
        Minecraft mc = Minecraft.getInstance();
        stopNow();
        mc.getMusicManager().stopPlaying();
        current = new Instance();
        mc.getSoundManager().play(current);
    }

    /** Fades out over {@code fadeTicks} (0 = immediately). */
    public static void stop(int fadeTicks) {
        if (current == null) return;
        if (fadeTicks <= 0) {
            stopNow();
        } else {
            current.fadeOut(fadeTicks);
        }
    }

    public static void stopNow() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current.kill();
            current = null;
        }
    }

    /** Client tick: forget finished instances. */
    public static void tick() {
        if (current != null && (current.isStopped() || !Minecraft.getInstance().getSoundManager().isActive(current))
                && current.age > 40) {
            current = null;
        }
    }

    private static final class Instance extends AbstractTickableSoundInstance {
        private int fadeTotal = -1;
        private int fadeLeft;
        int age;

        Instance() {
            super(ModSounds.MUSIC_KOCMOC, SoundSource.RECORDS, RandomSource.create());
            this.looping = false;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 1.0F;
            this.x = 0;
            this.y = 0;
            this.z = 0;
        }

        void fadeOut(int ticks) {
            if (fadeTotal < 0) {
                fadeTotal = ticks;
                fadeLeft = ticks;
            }
        }

        void kill() {
            stop();
        }

        @Override
        public void tick() {
            age++;
            if (fadeTotal > 0) {
                fadeLeft--;
                volume = Math.max(0.0F, fadeLeft / (float) fadeTotal);
                if (fadeLeft <= 0) stop();
            }
        }
    }
}
