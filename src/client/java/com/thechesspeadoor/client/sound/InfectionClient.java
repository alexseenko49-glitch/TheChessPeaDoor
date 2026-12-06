package com.thechesspeadoor.client.sound;

import com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity;
import com.thechesspeadoor.client.ClientHorrorState;
import com.thechesspeadoor.infection.Infection;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;

/**
 * v3 client side of the Chess Infection (ARCHITECTURE.md section 24): computes
 * {@link ClientHorrorState#infectionLevel} (cheap block scan around the player every 4 ticks, smoothed every tick),
 * plays the {@code infection.ambient} loop scaled by it and the positional {@code crystal.hum} loop near a crystal core.
 */
public final class InfectionClient {
    private static final int SCAN_RADIUS = 6;
    private static final double HUM_START = 24.0, HUM_STOP = 32.0;

    private static float target;
    @Nullable
    private static Loop ambient;
    @Nullable
    private static Loop hum;
    @Nullable
    private static BlockPos humPos;
    @Nullable
    private static ClientLevel lastLevel;

    private InfectionClient() {}

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            reset();
            return;
        }
        if (level != lastLevel) {
            reset();
            lastLevel = level;
        }
        if (player.tickCount % 4 == 0) target = scan(level, player);
        ClientHorrorState.infectionLevel += (target - ClientHorrorState.infectionLevel) * 0.15F;
        if (ClientHorrorState.infectionLevel < 0.005F) ClientHorrorState.infectionLevel = 0.0F;
        updateAmbient(mc);
        if (player.tickCount % 10 == 0) updateHum(mc, level, player);
    }

    public static void reset() {
        target = 0.0F;
        ClientHorrorState.infectionLevel = 0.0F;
        stop(ambient);
        stop(hum);
        ambient = null;
        hum = null;
        humPos = null;
        ChessCrystalCoreBlockEntity.CLIENT_CORES.clear();
        lastLevel = null;
    }

    /** 1 while standing in the infection, otherwise falling off with the distance to the nearest infected block. */
    private static float scan(ClientLevel level, LocalPlayer player) {
        if (player.isSpectator()) return 0.0F;
        if (Infection.isInInfection(player)) return 1.0F;
        BlockPos c = player.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double best = Double.MAX_VALUE;
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                    p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (Infection.isInfected(level.getBlockState(p))) {
                        double d = Math.sqrt(dx * dx + dy * dy * 2.0 + dz * dz);
                        if (d < best) best = d;
                    }
                }
            }
        }
        if (best == Double.MAX_VALUE) return 0.0F;
        return (float) Math.max(0.0, 0.75 * (1.0 - best / (SCAN_RADIUS + 1.0)));
    }

    private static void updateAmbient(Minecraft mc) {
        float lvl = ClientHorrorState.infectionLevel;
        if (lvl > 0.04F) {
            if (ambient == null || ambient.isStopped()) {
                ambient = new Loop(ModSounds.INFECTION_AMBIENT, null);
                mc.getSoundManager().play(ambient);
            }
            ambient.targetVolume = Math.min(1.0F, 0.25F + lvl);
        } else if (ambient != null) {
            ambient.targetVolume = 0.0F;
            if (ambient.isStopped()) ambient = null;
        }
    }

    private static void updateHum(Minecraft mc, ClientLevel level, LocalPlayer player) {
        long now = level.getGameTime();
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (Iterator<Map.Entry<BlockPos, Long>> it = ChessCrystalCoreBlockEntity.CLIENT_CORES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (now - e.getValue() > 60 || !(level.getBlockEntity(e.getKey()) instanceof ChessCrystalCoreBlockEntity)) {
                it.remove();
                continue;
            }
            double d = Math.sqrt(player.distanceToSqr(e.getKey().getCenter()));
            if (d < best) {
                best = d;
                nearest = e.getKey();
            }
        }
        boolean playing = hum != null && !hum.isStopped();
        if (nearest != null && best <= HUM_START && (!playing || !nearest.equals(humPos))) {
            stop(hum);
            humPos = nearest;
            hum = new Loop(ModSounds.CRYSTAL_HUM, nearest);
            hum.targetVolume = 1.0F;
            mc.getSoundManager().play(hum);
        } else if (playing && (nearest == null || best > HUM_STOP)) {
            hum.targetVolume = 0.0F;
        }
    }

    private static void stop(@Nullable Loop loop) {
        if (loop != null) {
            Minecraft.getInstance().getSoundManager().stop(loop);
            loop.finish();
        }
    }

    /** Looping sound with a smoothed volume; positional when {@code pos} is given, else relative (non-positional). */
    private static final class Loop extends AbstractTickableSoundInstance {
        float targetVolume;
        private int silentTicks;

        Loop(SoundEvent sound, @Nullable BlockPos pos) {
            super(sound, pos == null ? SoundSource.AMBIENT : SoundSource.BLOCKS, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            if (pos == null) {
                this.relative = true;
                this.attenuation = SoundInstance.Attenuation.NONE;
                this.x = 0;
                this.y = 0;
                this.z = 0;
            } else {
                this.relative = false;
                this.attenuation = SoundInstance.Attenuation.LINEAR;
                this.x = pos.getX() + 0.5;
                this.y = pos.getY() + 0.5;
                this.z = pos.getZ() + 0.5;
            }
        }

        void finish() {
            stop();
        }

        @Override
        public void tick() {
            volume += (targetVolume - volume) * 0.08F;
            if (targetVolume <= 0.0F && volume < 0.02F) {
                if (++silentTicks > 10) stop();
            } else {
                silentTicks = 0;
            }
        }
    }
}
