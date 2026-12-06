package com.thechesspeadoor.client.sound;

import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * v3: the EXTREME_BRILLIANT track ({@code music.extreme_brilliant}). Starts on the {@code grade_music} payload and
 * loops until that chess game ends (stop payload, {@code chess_close}, disconnect). Non-positional, RECORDS category;
 * vanilla music is suppressed while it plays.
 */
public final class ExtremeBrilliantMusic {
    @Nullable
    private static Instance current;
    private static int gameId = -1;

    private ExtremeBrilliantMusic() {}

    public static boolean isPlaying() {
        return current != null && !current.isStopped();
    }

    public static void play(int game) {
        if (isPlaying() && gameId == game) return;
        stopNow();
        Minecraft mc = Minecraft.getInstance();
        mc.getMusicManager().stopPlaying();
        gameId = game;
        current = new Instance();
        mc.getSoundManager().play(current);
    }

    /** Stops (with a short fade) if the music belongs to {@code game}, or always for {@code game < 0}. */
    public static void stop(int game) {
        if (current == null) return;
        if (game >= 0 && game != gameId) return;
        current.fadeOut(30);
    }

    public static void stopNow() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current.kill();
            current = null;
        }
        gameId = -1;
    }

    /** Client tick: restart the loop if the sound engine dropped it (e.g. reloaded), forget faded instances. */
    public static void tick() {
        if (current == null) return;
        if (current.isStopped()) {
            current = null;
            gameId = -1;
            return;
        }
        if (current.age > 40 && !current.fading() && !Minecraft.getInstance().getSoundManager().isActive(current)) {
            int g = gameId;
            current = null;
            play(g);
        }
    }

    private static final class Instance extends AbstractTickableSoundInstance {
        private int fadeTotal = -1;
        private int fadeLeft;
        int age;

        Instance() {
            super(ModSounds.MUSIC_EXTREME_BRILLIANT, SoundSource.RECORDS, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 1.0F;
            this.x = 0;
            this.y = 0;
            this.z = 0;
        }

        boolean fading() {
            return fadeTotal > 0;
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
