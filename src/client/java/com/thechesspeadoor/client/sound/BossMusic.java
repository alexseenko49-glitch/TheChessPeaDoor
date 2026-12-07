package com.thechesspeadoor.client.sound;

import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * v5 {@code music.boss}: loops while a living Giant Chess Monster is within {@link #RANGE} blocks of the local player
 * (checked client-side every 10 ticks, no packets), fades out over 3 s when it is gone. Vanilla music is suppressed
 * meanwhile ({@code MusicManagerMixin}).
 */
public final class BossMusic {
    public static final double RANGE = 80.0;
    @Nullable
    private static Instance current;

    private BossMusic() {}

    public static boolean isPlaying() {
        return current != null && !current.isStopped();
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            stopNow();
            return;
        }
        if (mc.level.getGameTime() % 10 != 0) return;
        boolean near = !mc.level.getEntitiesOfClass(GiantChessMonsterEntity.class,
                new AABB(mc.player.blockPosition()).inflate(RANGE), e -> e.isAlive()).isEmpty();
        if (near) {
            if (current == null || current.isStopped() || current.fading) {
                stopNow();
                mc.getMusicManager().stopPlaying();
                current = new Instance();
                mc.getSoundManager().play(current);
            }
        } else if (current != null && !current.fading) {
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
            super(ModSounds.MUSIC_BOSS, SoundSource.RECORDS, RandomSource.create());
            this.looping = true;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 1.0F;
        }

        @Override
        public void tick() {
            if (fading) {
                volume -= 1.0F / 60.0F;
                if (volume <= 0.0F) stop();
            }
        }
    }
}
